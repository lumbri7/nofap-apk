package com.momentum.app.feature.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momentum.app.BuildConfig
import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.TimeSyncState
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.AuthUser
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.domain.model.MilestonePreview
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.usecase.MilestoneEngine
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppPhase {
    LOADING,
    SIGNED_OUT,
    ONBOARDING,
    NEEDS_SETUP,
    READY,
}

data class AppUiState(
    val phase: AppPhase = AppPhase.LOADING,
    val settings: AppSettings = AppSettings.Default,
    val profile: UserProfile? = null,
    val history: StreakHistory = StreakHistory(),
    val milestoneUnlocks: List<MilestoneUnlock> = emptyList(),
    val isDemo: Boolean = false,
    val cloudConfigured: Boolean = false,
    val timeSync: TimeSyncState = TimeSyncState(),
    val syncingTime: Boolean = false,
    val dataError: String? = null,
    val passwordRecovery: Boolean = false,
    val lastRelapseAttemptId: String? = null,
) {
    val activeAttempt: StreakAttempt?
        get() = history.activeAttempt

    val email: String?
        get() = profile?.email

    val isOffline: Boolean
        get() = history.isStale || (!timeSync.isSynchronized && !isDemo)
}

class AppViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AppUiState(
            isDemo = container.isDemo,
            cloudConfigured = container.isCloudConfigured,
            timeSync = container.timeProvider.currentState(),
        )
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var bootstrapped = false
    private var authenticatedUser: AuthUser? = null
    private var milestoneSyncJob: Job? = null
    private var milestoneSyncFailedAt: Instant? = null

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collectLatest { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            bootstrap(showLoading = true)
        }
    }

    suspend fun bootstrap(showLoading: Boolean) {
        if (showLoading) {
            _state.update { it.copy(phase = AppPhase.LOADING) }
        }
        _state.update {
            it.copy(
                isDemo = container.isDemo,
                cloudConfigured = container.isCloudConfigured,
            )
        }

        val user = try {
            container.authRepository.restoreSession()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }
        authenticatedUser = user
        if (user == null) {
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
                    milestoneUnlocks = emptyList(),
                    isDemo = container.isDemo,
                    timeSync = container.timeProvider.currentState(),
                )
            }
            bootstrapped = true
            return
        }

        val profileResult = container.profileRepository.getProfile()
        val profile = when (profileResult) {
            is Outcome.Success -> profileResult.value
            is Outcome.Failure -> {
                if (profileResult.error.kind == ErrorKind.Unauthorized) {
                    resetMilestoneSync()
                    container.authRepository.signOut()
                    authenticatedUser = null
                    _state.update {
                        it.copy(
                            phase = AppPhase.SIGNED_OUT,
                            profile = null,
                            history = StreakHistory(),
                            milestoneUnlocks = emptyList(),
                            dataError = profileResult.error.message,
                        )
                    }
                    bootstrapped = true
                    return
                }
                _state.update { it.copy(dataError = profileResult.error.message) }
                fallbackProfile(user)
            }
        }

        if (!profile.onboardingCompleted) {
            _state.update {
                it.copy(
                    phase = AppPhase.ONBOARDING,
                    profile = profile,
                    history = StreakHistory(),
                    milestoneUnlocks = emptyList(),
                    timeSync = container.timeProvider.currentState(),
                )
            }
            bootstrapped = true
            return
        }

        val historyResult = container.streakRepository.getHistory()
        val history = when (historyResult) {
            is Outcome.Success -> historyResult.value
            is Outcome.Failure -> {
                _state.update { it.copy(dataError = historyResult.error.message) }
                StreakHistory()
            }
        }
        val phase = if (history.activeAttempt == null && history.attempts.isEmpty()) {
            AppPhase.NEEDS_SETUP
        } else {
            AppPhase.READY
        }
        val milestoneUnlocks = reconcileMilestoneUnlocks(history, container.now())
        _state.update {
            it.copy(
                phase = phase,
                profile = profile,
                history = history,
                milestoneUnlocks = milestoneUnlocks,
                isDemo = container.isDemo,
                cloudConfigured = container.isCloudConfigured,
                timeSync = container.timeProvider.currentState(),
            )
        }
        bootstrapped = true
    }

    /**
     * Loads persisted unlocks and backfills any rank reached by existing chapters. This single
     * reconciliation path covers app open, foreground, restart, login, and cloud restore.
     */
    private suspend fun reconcileMilestoneUnlocks(
        history: StreakHistory,
        now: Instant,
    ): List<MilestoneUnlock> {
        if (history.attempts.isEmpty()) return emptyList()
        val loaded = container.milestoneRepository.getUnlocks().getOrNull().orEmpty()
        val missing = MilestoneEngine.missingUnlocks(history, now, loaded)
        if (missing.isEmpty()) return loaded
        return when (container.milestoneRepository.recordUnlocks(missing)) {
            is Outcome.Success -> mergeUnlocks(loaded, missing)
            is Outcome.Failure -> loaded
        }
    }

    /**
     * Called from the live timer host. It records newly reached ranks while the app is open without
     * issuing a network write on every tick: the missing set is empty after the first success, and a
     * failure is retried at most every 30 seconds.
     */
    fun ensureMilestonesRecorded(now: Instant) {
        if (milestoneSyncJob?.isActive == true) return
        val snapshot = _state.value
        if (snapshot.history.attempts.isEmpty()) return
        val missing = MilestoneEngine.missingUnlocks(
            history = snapshot.history,
            now = now,
            persistedUnlocks = snapshot.milestoneUnlocks,
        )
        if (missing.isEmpty()) return
        val failedAt = milestoneSyncFailedAt
        if (failedAt != null && now.isBefore(failedAt.plusSeconds(30))) return
        milestoneSyncJob = viewModelScope.launch {
            when (container.milestoneRepository.recordUnlocks(missing)) {
                is Outcome.Success -> {
                    milestoneSyncFailedAt = null
                    _state.update { current ->
                        current.copy(
                            milestoneUnlocks = mergeUnlocks(current.milestoneUnlocks, missing),
                        )
                    }
                }

                is Outcome.Failure -> {
                    // Derived rank UI stays correct offline; retry when the app is next foregrounded
                    // or after the cooldown while the timer is still visible.
                    milestoneSyncFailedAt = now
                }
            }
        }
    }

    private fun mergeUnlocks(
        existing: List<MilestoneUnlock>,
        added: List<MilestoneUnlock>,
    ): List<MilestoneUnlock> = (existing + added)
        .distinctBy { it.key }
        .sortedBy { it.unlockedAt }

    /** Prevents an in-flight cloud write from leaking unlocks into a different session or demo. */
    private fun resetMilestoneSync() {
        milestoneSyncJob?.cancel()
        milestoneSyncJob = null
        milestoneSyncFailedAt = null
    }

    /** Called after a successful sign-in or sign-up. */
    suspend fun onAuthenticated() {
        bootstrap(showLoading = false)
    }

    /** Re-reads profile and history without flashing the loading screen. */
    fun refresh() {
        viewModelScope.launch { bootstrap(showLoading = false) }
    }

    fun onResume() {
        syncTime()
        if (bootstrapped && _state.value.phase == AppPhase.READY) {
            refresh()
        }
    }

    fun syncTime() {
        viewModelScope.launch {
            _state.update { it.copy(syncingTime = true) }
            container.timeProvider.synchronize()
            _state.update {
                it.copy(
                    syncingTime = false,
                    timeSync = container.timeProvider.currentState(),
                )
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(dataError = null) }
    }

    fun enterDemo(scenario: DemoScenario) {
        resetMilestoneSync()
        if (!container.enterDemo(scenario)) return
        viewModelScope.launch {
            _state.update { it.copy(phase = AppPhase.LOADING, isDemo = true) }
            container.timeProvider.synchronize()
            val history = container.streakRepository.getHistory().getOrNull() ?: StreakHistory()
            val now = container.now()
            // Seeded demo history is treated as already celebrated; ranks earned after entry still
            // celebrate normally.
            val keys = MilestoneEngine.winKeys(history, now)
            if (keys.isNotEmpty()) container.settingsRepository.markCelebrationsSeen(keys)
            bootstrap(showLoading = false)
        }
    }

    /** Debug-only: jump the demo world to a specific rank threshold. Never available in release. */
    fun enterMilestonePreview(preview: MilestonePreview) {
        if (!BuildConfig.DEBUG || !container.isDemo) return
        enterDemo(DemoScenario.preview(preview))
    }

    fun exitDemo(onDone: () -> Unit = {}) {
        resetMilestoneSync()
        viewModelScope.launch {
            container.authRepository.signOut()
            container.exitDemo()
            container.timeProvider.reset()
            authenticatedUser = null
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
                    milestoneUnlocks = emptyList(),
                    isDemo = false,
                    timeSync = container.timeProvider.currentState(),
                    dataError = null,
                )
            }
            onDone()
        }
    }

    fun signOut(onDone: () -> Unit = {}) {
        if (container.isDemo) {
            exitDemo(onDone)
            return
        }
        resetMilestoneSync()
        viewModelScope.launch {
            val userId = authenticatedUser?.id
            container.authRepository.signOut()
            // Remove the unencrypted offline copy when the user explicitly signs out.
            userId?.let(container.localCache::clear)
            container.timeProvider.reset()
            authenticatedUser = null
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
                    milestoneUnlocks = emptyList(),
                    dataError = null,
                    timeSync = container.timeProvider.currentState(),
                )
            }
            onDone()
        }
    }

    fun deleteAccount(onResult: (Outcome<Unit>) -> Unit) {
        resetMilestoneSync()
        viewModelScope.launch {
            if (!container.isCloudConfigured) {
                onResult(
                    Outcome.Failure(
                        AppError(
                            ErrorKind.Unavailable,
                            "Account deletion needs cloud sync. It isn’t configured in this build, and no cloud account exists to delete.",
                        )
                    )
                )
                return@launch
            }
            val userId = authenticatedUser?.id
            val result = container.authRepository.deleteAccount()
            if (result is Outcome.Success) {
                // The account is gone; remove any offline copy left on this device.
                userId?.let(container.localCache::clear)
                authenticatedUser = null
                container.timeProvider.reset()
                _state.update {
                    it.copy(
                        phase = AppPhase.SIGNED_OUT,
                        profile = null,
                        history = StreakHistory(),
                        milestoneUnlocks = emptyList(),
                        dataError = null,
                    )
                }
            }
            onResult(result)
        }
    }

    fun completeOnboarding(
        displayName: String,
        onResult: (Outcome<UserProfile>) -> Unit,
    ) {
        viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val named = container.profileRepository.updateDisplayName(displayName)
            if (named is Outcome.Failure) {
                onResult(named)
                return@launch
            }
            val zoned = container.profileRepository.updateTimezone(zone)
            if (zoned is Outcome.Failure) {
                onResult(zoned)
                return@launch
            }
            val result = container.profileRepository.markOnboardingComplete(displayName)
            if (result is Outcome.Success) {
                _state.update {
                    it.copy(
                        phase = AppPhase.NEEDS_SETUP,
                        profile = result.value,
                    )
                }
            }
            onResult(result)
        }
    }

    fun startStreak(
        startedAt: Instant,
        zone: ZoneId,
        onResult: (Outcome<StreakAttempt>) -> Unit,
    ) {
        viewModelScope.launch {
            // Re-anchor trusted time immediately before a timestamp mutation so a stale display
            // clock cannot influence validation of what gets written.
            _state.update { it.copy(syncingTime = true) }
            container.timeProvider.synchronize()
            val result = container.streakRepository.startStreak(startedAt, zone)
            _state.update {
                it.copy(
                    syncingTime = false,
                    timeSync = container.timeProvider.currentState(),
                )
            }
            if (result is Outcome.Success) {
                bootstrap(showLoading = false)
            }
            onResult(result)
        }
    }

    fun recordRelapse(
        attemptId: String,
        occurredAt: Instant,
        note: String?,
        onResult: (Outcome<RelapseEvent>) -> Unit,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(syncingTime = true) }
            container.timeProvider.synchronize()
            val result = container.streakRepository.recordRelapse(attemptId, occurredAt, note)
            _state.update {
                it.copy(
                    syncingTime = false,
                    timeSync = container.timeProvider.currentState(),
                )
            }
            if (result is Outcome.Success) {
                _state.update { it.copy(lastRelapseAttemptId = attemptId) }
                bootstrap(showLoading = false)
            }
            onResult(result)
        }
    }

    fun handleDeepLink(url: String) {
        viewModelScope.launch {
            val result = container.authRepository.handleDeepLink(url)
            when (result) {
                is Outcome.Success -> {
                    val recovery = url.contains("type=recovery", ignoreCase = true)
                    _state.update { it.copy(passwordRecovery = recovery, dataError = null) }
                    bootstrap(showLoading = false)
                }

                is Outcome.Failure -> _state.update { it.copy(dataError = result.error.message) }
            }
        }
    }

    fun clearPasswordRecovery() {
        _state.update { it.copy(passwordRecovery = false) }
        viewModelScope.launch { bootstrap(showLoading = false) }
    }

    fun updateDisplayName(name: String, onResult: (Outcome<UserProfile>) -> Unit) {
        viewModelScope.launch {
            val result = container.profileRepository.updateDisplayName(name)
            if (result is Outcome.Success) {
                _state.update { it.copy(profile = result.value) }
            }
            onResult(result)
        }
    }

    fun updateTimezone(zone: ZoneId) {
        viewModelScope.launch {
            val result = container.profileRepository.updateTimezone(zone)
            if (result is Outcome.Success) {
                _state.update { it.copy(profile = result.value) }
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settingsRepository.updateSettings(transform)
        }
    }

    fun export(format: com.momentum.app.domain.repository.ExportFormat, destination: android.net.Uri) {
        viewModelScope.launch {
            _state.update { it.copy(dataError = null) }
            val result = container.exportData(format, destination)
            if (result is Outcome.Failure) {
                _state.update { it.copy(dataError = result.error.message) }
            }
        }
    }

    fun exportWithResult(
        format: com.momentum.app.domain.repository.ExportFormat,
        destination: android.net.Uri,
        onResult: (Outcome<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = container.exportData(format, destination)
            onResult(result)
        }
    }

    fun exportFileName(format: com.momentum.app.domain.repository.ExportFormat): String =
        container.exportFileName(format)

    fun showMessage(message: String) {
        _state.update { it.copy(dataError = message) }
    }

    fun now(): Instant = container.now()

    private fun fallbackProfile(user: AuthUser): UserProfile = UserProfile(
        id = user.id,
        email = user.email,
        displayName = user.displayName
            ?: user.email?.substringBefore('@')?.replaceFirstChar { it.titlecase() }
            ?: "Friend",
        timezone = ZoneId.systemDefault().id,
        onboardingCompleted = false,
        createdAt = container.now(),
    )
}

fun <T : ViewModel> simpleViewModelFactory(create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
    }
