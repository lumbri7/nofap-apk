package com.momentum.app.data.repository

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.MonotonicClock
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.model.MilestonePreview
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.repository.AuthRepository
import com.momentum.app.domain.repository.MilestoneRepository
import com.momentum.app.domain.repository.ProfileRepository
import com.momentum.app.domain.repository.SignUpResult
import com.momentum.app.domain.repository.StreakRepository
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory, intentionally ephemeral demonstration world. It never claims to be cloud-backed.
 */
class DemoWorld(
    private val clock: MonotonicClock,
) {
    private val mutex = Mutex()
    private val _profile = MutableStateFlow(seedProfile(DemoScenario.Full))
    private val _history = MutableStateFlow(seedHistory(DemoScenario.Full))
    private val _milestoneUnlocks = MutableStateFlow<List<MilestoneUnlock>>(emptyList())

    val profile: StateFlow<UserProfile> = _profile.asStateFlow()
    val history: StateFlow<StreakHistory> = _history.asStateFlow()
    val milestoneUnlocks: StateFlow<List<MilestoneUnlock>> = _milestoneUnlocks.asStateFlow()

    fun reset(scenario: DemoScenario) {
        _profile.value = seedProfile(scenario)
        _history.value = seedHistory(scenario)
        _milestoneUnlocks.value = emptyList()
    }

    fun now(): Instant = Instant.ofEpochMilli(clock.wallClockMillis())

    suspend fun updateProfile(transform: (UserProfile) -> UserProfile): UserProfile = mutex.withLock {
        val updated = transform(_profile.value)
        _profile.value = updated
        updated
    }

    suspend fun startStreak(startedAt: Instant, timezone: ZoneId): Outcome<StreakAttempt> = mutex.withLock {
        if (_history.value.activeAttempt != null) {
            return Outcome.Failure(AppError.conflict("An active streak already exists."))
        }
        if (startedAt.isAfter(now())) {
            return Outcome.Failure(AppError.validation("A streak can’t start in the future."))
        }
        val attempt = StreakAttempt(
            id = "demo-${UUID.randomUUID()}",
            startedAt = startedAt,
            startTimezone = timezone.id,
            createdAt = now(),
            updatedAt = now(),
        )
        _history.value = _history.value.copy(
            attempts = listOf(attempt) + _history.value.attempts,
            isStale = false,
        )
        Outcome.Success(attempt)
    }

    suspend fun recordRelapse(
        attemptId: String,
        occurredAt: Instant,
        note: String?,
    ): Outcome<RelapseEvent> = mutex.withLock {
        val active = _history.value.activeAttempt
            ?: return Outcome.Failure(AppError.conflict("There is no active streak to end."))
        if (active.id != attemptId) {
            return Outcome.Failure(AppError.conflict("That streak is no longer active."))
        }
        if (occurredAt.isBefore(active.startedAt)) {
            return Outcome.Failure(AppError.validation("The relapse time can’t be before this streak began."))
        }
        if (occurredAt.isAfter(now())) {
            return Outcome.Failure(AppError.validation("The relapse time can’t be in the future."))
        }
        if ((note?.length ?: 0) > 500) {
            return Outcome.Failure(AppError.validation("Keep your note under 500 characters."))
        }

        val ended = active.copy(
            endedAt = occurredAt,
            endReason = com.momentum.app.domain.model.EndReason.RELAPSE,
            updatedAt = now(),
        )
        val event = RelapseEvent(
            id = "demo-relapse-${UUID.randomUUID()}",
            attemptId = attemptId,
            occurredAt = occurredAt,
            reportedAt = now(),
            note = note?.trim()?.takeIf { it.isNotEmpty() },
        )
        _history.value = _history.value.copy(
            attempts = _history.value.attempts.map { if (it.id == ended.id) ended else it },
            relapseEvents = listOf(event) + _history.value.relapseEvents,
            isStale = false,
        )
        Outcome.Success(event)
    }

    suspend fun recordMilestoneUnlocks(
        unlocks: List<MilestoneUnlock>,
    ): List<MilestoneUnlock> = mutex.withLock {
        val knownAttempts = _history.value.attempts.map { it.id }.toSet()
        val merged = _milestoneUnlocks.value.associateBy { it.key }.toMutableMap()
        unlocks.forEach { unlock ->
            if (unlock.attemptId !in knownAttempts) return@forEach
            if (MilestoneCatalog.definition(unlock.milestoneId) == null) return@forEach
            if (merged.containsKey(unlock.key)) return@forEach
            merged[unlock.key] = unlock.copy(
                id = "demo-unlock-${unlock.attemptId}-${unlock.milestoneId}",
                createdAt = now(),
            )
        }
        _milestoneUnlocks.value = merged.values.sortedBy { it.unlockedAt }
        _milestoneUnlocks.value
    }

    private fun seedProfile(scenario: DemoScenario): UserProfile = UserProfile(
        id = DEMO_USER_ID,
        email = "alex.morgan@demo.momentum.app",
        displayName = scenario.displayName,
        timezone = ZoneId.systemDefault().id,
        onboardingCompleted = scenario.onboardingCompleted,
        createdAt = now().minus(Duration.ofDays(387)),
    )

    private fun seedHistory(scenario: DemoScenario): StreakHistory {
        if (!scenario.includeHistory) return StreakHistory()
        scenario.preview?.let { preview -> return seedPreviewHistory(preview) }

        val zone = ZoneId.systemDefault()
        val now = now()
        val currentStart = now.minus(Duration.ofDays(23))
            .minus(Duration.ofHours(7))
            .minus(Duration.ofMinutes(42))
            .minus(Duration.ofSeconds(18))

        val attempts = listOf(
            StreakAttempt(
                id = "demo-current-attempt",
                startedAt = currentStart,
                startTimezone = zone.id,
                createdAt = currentStart,
                updatedAt = currentStart,
            ),
            attempt(
                id = "demo-attempt-2",
                start = now.minus(Duration.ofDays(135)),
                end = now.minus(Duration.ofDays(41)),
                zone = zone,
            ),
            attempt(
                id = "demo-attempt-3",
                start = now.minus(Duration.ofDays(166)),
                end = now.minus(Duration.ofDays(143)),
                zone = zone,
            ),
            attempt(
                id = "demo-attempt-4",
                start = now.minus(Duration.ofDays(268)),
                end = now.minus(Duration.ofDays(200)),
                zone = zone,
            ),
            attempt(
                id = "demo-attempt-5",
                start = now.minus(Duration.ofDays(345)),
                end = now.minus(Duration.ofDays(330)),
                zone = zone,
            ),
        )

        val relapses = listOf(
            relapse("demo-relapse-2", "demo-attempt-2", now.minus(Duration.ofDays(41)), "A difficult week. I’m learning what my triggers are.", now),
            relapse("demo-relapse-3", "demo-attempt-3", now.minus(Duration.ofDays(143)), null, now),
            relapse("demo-relapse-4", "demo-attempt-4", now.minus(Duration.ofDays(200)), "Travel and disrupted routines.", now),
            relapse("demo-relapse-5", "demo-attempt-5", now.minus(Duration.ofDays(330)), null, now),
        )

        return StreakHistory(attempts = attempts, relapseEvents = relapses)
    }

    /**
     * A single in-memory chapter positioned just past the requested threshold. The extra half-day
     * keeps every preview stable while still showing real progress toward the next rank.
     */
    private fun seedPreviewHistory(preview: MilestonePreview): StreakHistory {
        val zone = ZoneId.systemDefault()
        val now = now()
        val elapsed = preview.requiredDays
            ?.let { Duration.ofDays(it.toLong()).plusHours(12) }
            ?: Duration.ofHours(12)
        val start = now.minus(elapsed)
        return StreakHistory(
            attempts = listOf(
                StreakAttempt(
                    id = "demo-preview-${preview.name.lowercase()}",
                    startedAt = start,
                    startTimezone = zone.id,
                    createdAt = start,
                    updatedAt = start,
                )
            ),
        )
    }

    private fun attempt(id: String, start: Instant, end: Instant, zone: ZoneId) = StreakAttempt(
        id = id,
        startedAt = start,
        startTimezone = zone.id,
        endedAt = end,
        endReason = com.momentum.app.domain.model.EndReason.RELAPSE,
        createdAt = start,
        updatedAt = end,
    )

    private fun relapse(
        id: String,
        attemptId: String,
        occurredAt: Instant,
        note: String?,
        reportedAt: Instant,
    ) = RelapseEvent(
        id = id,
        attemptId = attemptId,
        occurredAt = occurredAt,
        reportedAt = reportedAt,
        note = note,
    )

    companion object {
        const val DEMO_USER_ID = "demo-user-alex"
        const val DEMO_EMAIL = "alex.morgan@demo.momentum.app"
    }
}

class DemoAuthRepository(
    private val world: DemoWorld,
) : AuthRepository {
    override val isCloudConfigured: Boolean = false
    override val isDemo: Boolean = true

    private val user = com.momentum.app.domain.model.AuthUser(
        id = DemoWorld.DEMO_USER_ID,
        email = DemoWorld.DEMO_EMAIL,
        displayName = world.profile.value.displayName,
    )

    override suspend fun restoreSession(): com.momentum.app.domain.model.AuthUser = user

    override suspend fun signIn(email: String, password: String): Outcome<com.momentum.app.domain.model.AuthUser> =
        Outcome.Success(user)

    override suspend fun signUp(email: String, password: String): Outcome<SignUpResult> =
        Outcome.Failure(AppError.validation("Account creation isn’t available in demo mode."))

    override suspend fun signOut(): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun sendPasswordReset(email: String): Outcome<Unit> =
        Outcome.Failure(AppError.validation("Password recovery isn’t available in demo mode."))

    override suspend fun updatePassword(password: String): Outcome<Unit> =
        Outcome.Failure(AppError.validation("Password changes aren’t available in demo mode."))

    override suspend fun deleteAccount(): Outcome<Unit> =
        Outcome.Failure(
            AppError(
                com.momentum.app.core.common.ErrorKind.Unavailable,
                "Account deletion isn’t available in demo mode. Demo data is temporary and never synced.",
            )
        )

    override suspend fun handleDeepLink(url: String): Outcome<Unit> =
        Outcome.Failure(AppError.validation("Authentication links aren’t available in demo mode."))
}

class DemoProfileRepository(
    private val world: DemoWorld,
) : ProfileRepository {
    override suspend fun getProfile(): Outcome<UserProfile> =
        Outcome.Success(world.profile.first())

    override suspend fun updateDisplayName(name: String): Outcome<UserProfile> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return Outcome.Failure(AppError.validation("Enter a display name."))
        return Outcome.Success(world.updateProfile { it.copy(displayName = trimmed.take(50)) })
    }

    override suspend fun updateTimezone(zoneId: ZoneId): Outcome<UserProfile> =
        Outcome.Success(world.updateProfile { it.copy(timezone = zoneId.id) })

    override suspend fun markOnboardingComplete(displayName: String?): Outcome<UserProfile> =
        Outcome.Success(
            world.updateProfile {
                it.copy(
                    onboardingCompleted = true,
                    displayName = displayName?.trim()?.takeIf(String::isNotEmpty) ?: it.displayName,
                )
            }
        )
}

class DemoStreakRepository(
    private val world: DemoWorld,
) : StreakRepository {
    override suspend fun getHistory(): Outcome<StreakHistory> = Outcome.Success(world.history.first())

    override suspend fun getActiveAttempt(): Outcome<StreakAttempt?> =
        Outcome.Success(world.history.first().activeAttempt)

    override suspend fun startStreak(startedAt: Instant, timezone: ZoneId): Outcome<StreakAttempt> =
        world.startStreak(startedAt, timezone)

    override suspend fun recordRelapse(
        attemptId: String,
        occurredAt: Instant,
        note: String?,
    ): Outcome<RelapseEvent> = world.recordRelapse(attemptId, occurredAt, note)
}

class DemoMilestoneRepository(
    private val world: DemoWorld,
) : MilestoneRepository {
    override suspend fun getUnlocks(): Outcome<List<MilestoneUnlock>> =
        Outcome.Success(world.milestoneUnlocks.first())

    override suspend fun recordUnlocks(unlocks: List<MilestoneUnlock>): Outcome<Unit> {
        world.recordMilestoneUnlocks(unlocks)
        return Outcome.Success(Unit)
    }
}
