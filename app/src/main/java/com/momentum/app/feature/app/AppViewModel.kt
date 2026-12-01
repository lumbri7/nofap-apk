package com.momentum.app.feature.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.TimeSyncState
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.AuthUser
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.usecase.AchievementEngine
import java.time.Instant
import java.time.ZoneId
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
    val isDemo: Boolean = false,
    val cloudConfigured: Boolean = false,
    val timeSync: TimeSyncState = TimeSyncState(),
    val syncingTime: Boolean = false,
    val dataError: String? = null,
    val initialLoadFailed: Boolean = false,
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
            _state.update { it.copy(phase = AppPhase.LOADING, initialLoadFailed = false) }
        }
        _state.update {
            it.copy(
                isDemo = container.isDemo,
                cloudConfigured = container.isCloudConfigured,
            )
        }

        val user = runCatching { container.authRepository.restoreSession() }.getOrNull()
        authenticatedUser = user
        if (user == null) {
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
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
                    runCatching { container.authRepository.signOut() }
                    authenticatedUser = null
                    _state.update {
                        it.copy(
                            phase = AppPhase.SIGNED_OUT,
                            profile = null,
                            history = StreakHistory(),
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
        _state.update {
            it.copy(
                phase = phase,
                profile = profile,
                history = history,
                isDemo = container.isDemo,
                cloudConfigured = container.isCloudConfigured,
                timeSync = container.timeProvider.currentState(),
                initialLoadFailed = false,
            )
        }
        bootstrapped = true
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
        if (!container.enterDemo(scenario)) return
        viewModelScope.launch {
            _state.update { it.copy(phase = AppPhase.LOADING, isDemo = true) }
            container.timeProvider.synchronize()
            val history = container.streakRepository.getHistory().getOrNull() ?: StreakHistory()
            val now = container.now()
            // Seeded demo history is treated as already celebrated; new milestones still celebrate.
            val keys = AchievementEngine.winKeys(history, now)
            if (keys.isNotEmpty()) container.settingsRepository.markCelebrationsSeen(keys)
            bootstrap(showLoading = false)
        }
    }

    fun exitDemo(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { container.authRepository.signOut() }
            container.exitDemo()
            container.timeProvider.reset()
            authenticatedUser = null
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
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
        viewModelScope.launch {
            container.authRepository.signOut()
            container.timeProvider.reset()
            authenticatedUser = null
            _state.update {
                it.copy(
                    phase = AppPhase.SIGNED_OUT,
                    profile = null,
                    history = StreakHistory(),
                    dataError = null,
                    timeSync = container.timeProvider.currentState(),
                )
            }
            onDone()
        }
    }

    fun deleteAccount(onResult: (Outcome<Unit>) -> Unit) {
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
            val result = container.authRepository.deleteAccount()
            if (result is Outcome.Success) {
                container.timeProvider.reset()
                _state.update {
                    it.copy(
                        phase = AppPhase.SIGNED_OUT,
                        profile = null,
                        history = StreakHistory(),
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
