package com.momentum.app.domain.model

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class AuthUser(
    val id: String,
    val email: String?,
    val displayName: String? = null,
)

data class UserProfile(
    val id: String,
    val email: String?,
    val displayName: String,
    val timezone: String,
    val onboardingCompleted: Boolean,
    val createdAt: Instant?,
) {
    val zoneId: ZoneId
        get() = ZoneId.of(timezone).safeOrSystem()
}

fun ZoneId.safeOrSystem(): ZoneId = runCatching { this }.getOrElse { ZoneId.systemDefault() }

fun zoneOrSystem(id: String?): ZoneId =
    id?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

enum class EndReason {
    RELAPSE,
    OTHER,
}

data class StreakAttempt(
    val id: String,
    val startedAt: Instant,
    val startTimezone: String,
    val endedAt: Instant? = null,
    val endReason: EndReason? = null,
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null,
) {
    val isActive: Boolean
        get() = endedAt == null

    val startZone: ZoneId
        get() = zoneOrSystem(startTimezone)

    fun duration(now: Instant): Duration {
        val end = endedAt ?: now
        return Duration.between(startedAt, end).coerceAtLeastZero()
    }

    fun startedAtIn(zone: ZoneId): ZonedDateTime = startedAt.atZone(zone)

    fun endedAtIn(zone: ZoneId): ZonedDateTime? = endedAt?.atZone(zone)
}

fun Duration.coerceAtLeastZero(): Duration = if (isNegative) Duration.ZERO else this

data class RelapseEvent(
    val id: String,
    val attemptId: String,
    val occurredAt: Instant,
    val reportedAt: Instant,
    val note: String? = null,
)

data class StreakHistory(
    val attempts: List<StreakAttempt> = emptyList(),
    val relapseEvents: List<RelapseEvent> = emptyList(),
    val isStale: Boolean = false,
) {
    val activeAttempt: StreakAttempt?
        get() = attempts.firstOrNull { it.isActive }

    val completedAttempts: List<StreakAttempt>
        get() = attempts.filterNot { it.isActive }

    fun sortedAttempts(): List<StreakAttempt> = attempts.sortedByDescending { it.startedAt }

    fun relapseFor(attemptId: String): RelapseEvent? =
        relapseEvents.firstOrNull { it.attemptId == attemptId }

    fun withActive(attempt: StreakAttempt): StreakHistory = copy(
        attempts = (attempts.filterNot { it.id == attempt.id } + attempt).sortedByDescending { it.startedAt },
    )
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AccentTheme(val label: String) {
    MOMENTUM("Momentum"),
    TIDE("Tide"),
    IRIS("Iris"),
    EMBER("Ember"),
}

enum class ClockFormat {
    H24,
    H12,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.MOMENTUM,
    val clockFormat: ClockFormat = ClockFormat.H24,
    val showMilliseconds: Boolean = false,
    val hapticsEnabled: Boolean = true,
) {
    companion object {
        val Default = AppSettings()
    }
}

data class DemoScenario(
    val includeHistory: Boolean,
    val onboardingCompleted: Boolean,
    val displayName: String = "Alex",
    /** Debug-only rank preview. Production scenarios always leave this null. */
    val preview: MilestonePreview? = null,
) {
    companion object {
        val Full = DemoScenario(includeHistory = true, onboardingCompleted = true)
        val Onboarding = DemoScenario(includeHistory = false, onboardingCompleted = false)
        val StreakSetup = DemoScenario(includeHistory = false, onboardingCompleted = true)

        fun preview(preview: MilestonePreview): DemoScenario = DemoScenario(
            includeHistory = true,
            onboardingCompleted = true,
            preview = preview,
        )
    }
}
