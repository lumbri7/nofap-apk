package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Duration
import java.time.Instant

data class StreakStatistics(
    val currentStreak: Duration = Duration.ZERO,
    val longestStreak: Duration = Duration.ZERO,
    val totalRecordedStreakTime: Duration = Duration.ZERO,
    val totalAttempts: Int = 0,
    val totalRelapses: Int = 0,
    val lastStartedAt: Instant? = null,
    val currentStartedAt: Instant? = null,
    val longestAttemptId: String? = null,
    val unlockedAchievements: Int = 0,
    val totalAchievements: Int = com.momentum.app.domain.model.AchievementCatalog.all.size,
)

object StreakStatsCalculator {
    fun calculate(
        history: StreakHistory,
        now: Instant,
        unlockedAchievements: Int = 0,
    ): StreakStatistics {
        val safeAttempts = history.attempts.filter { attempt ->
            val ended = attempt.endedAt
            ended == null || !ended.isBefore(attempt.startedAt)
        }
        val durations = safeAttempts.associateWith { attempt ->
            val end = attempt.endedAt ?: now
            if (end.isBefore(attempt.startedAt)) Duration.ZERO else Duration.between(attempt.startedAt, end)
        }
        val active = history.activeAttempt
        val longest = durations.maxByOrNull { it.value }
        val total = durations.values.fold(Duration.ZERO) { acc, duration -> acc.plus(duration) }

        return StreakStatistics(
            currentStreak = active?.let { durations[it] } ?: Duration.ZERO,
            longestStreak = longest?.value ?: Duration.ZERO,
            totalRecordedStreakTime = total,
            totalAttempts = safeAttempts.size,
            totalRelapses = history.relapseEvents.size,
            lastStartedAt = safeAttempts.maxByOrNull { it.startedAt }?.startedAt,
            currentStartedAt = active?.startedAt,
            longestAttemptId = longest?.key?.id,
            unlockedAchievements = unlockedAchievements,
        )
    }

    fun durationFor(attempt: StreakAttempt, now: Instant): Duration =
        attempt.duration(now)
}
