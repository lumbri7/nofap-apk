package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.AchievementCatalog
import com.momentum.app.domain.model.AchievementDefinition
import com.momentum.app.domain.model.AchievementRecord
import com.momentum.app.domain.model.AchievementWin
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Duration
import java.time.Instant

data class NextMilestone(
    val definition: AchievementDefinition,
    val progress: Float,
    val remaining: Duration,
    val unlockAt: Instant,
)

data class AchievementEvaluation(
    val records: List<AchievementRecord>,
    val nextMilestone: NextMilestone?,
    val unseenWin: AchievementWin? = null,
) {
    val unlockedCount: Int
        get() = records.count { it.isUnlocked }
}

object AchievementEngine {

    fun evaluate(
        history: StreakHistory,
        now: Instant,
        seenKeys: Set<String> = emptySet(),
    ): AchievementEvaluation {
        val active = history.activeAttempt
        val progressAttempt = active ?: history.attempts.maxByOrNull { it.startedAt }

        val records = AchievementCatalog.all.map { definition ->
            val wins = history.attempts.mapNotNull { attempt ->
                winFor(definition, attempt, now)
            }.sortedByDescending { it.unlockedAt }

            val progress = if (wins.isEmpty() && progressAttempt != null) {
                progressWithinAttempt(definition, progressAttempt, now)
            } else if (wins.isNotEmpty()) {
                1f
            } else {
                0f
            }

            val remaining = if (wins.isEmpty() && active != null) {
                val unlock = definition.unlockInstant(active)
                Duration.between(now, unlock).coerceAtLeastZero()
            } else {
                null
            }

            AchievementRecord(
                definition = definition,
                wins = wins,
                progress = progress.coerceIn(0f, 1f),
                remaining = remaining,
                progressAttemptId = if (wins.isEmpty()) progressAttempt?.id else wins.first().attemptId,
            )
        }

        val nextMilestone = active?.let { attempt ->
            val future = AchievementCatalog.all.map { definition ->
                definition to definition.unlockInstant(attempt)
            }
                .filter { (_, unlock) -> unlock.isAfter(now) }
                .minByOrNull { (_, unlock) -> unlock }
                ?.let { (definition, unlock) ->
                    NextMilestone(
                        definition = definition,
                        progress = progressWithinAttempt(definition, attempt, now),
                        remaining = Duration.between(now, unlock).coerceAtLeastZero(),
                        unlockAt = unlock,
                    )
                }
            future
        }

        // Only one celebration is shown at a time. The newest unseen win wins.
        val unseenWin = records
            .flatMap { record -> record.wins.map { win -> record.definition to win } }
            .filter { (definition, win) -> "${win.attemptId}:${definition.id}" !in seenKeys }
            .maxByOrNull { (_, win) -> win.unlockedAt }
            ?.second

        return AchievementEvaluation(
            records = records,
            nextMilestone = nextMilestone,
            unseenWin = unseenWin,
        )
    }

    fun recordFor(
        definition: AchievementDefinition,
        history: StreakHistory,
        now: Instant,
    ): AchievementRecord = evaluate(history, now).records.first { it.definition.id == definition.id }

    fun winKeys(history: StreakHistory, now: Instant): Set<String> {
        val evaluation = evaluate(history, now)
        return evaluation.records
            .flatMap { record -> record.wins.map { "${it.attemptId}:${record.definition.id}" } }
            .toSet()
    }

    fun achievedCount(history: StreakHistory, now: Instant): Int =
        evaluate(history, now).unlockedCount

    private fun winFor(
        definition: AchievementDefinition,
        attempt: StreakAttempt,
        now: Instant,
    ): AchievementWin? {
        val unlock = definition.unlockInstant(attempt)
        if (unlock.isAfter(now)) return null
        val endedAt = attempt.endedAt
        if (endedAt != null && unlock.isAfter(endedAt)) return null
        return AchievementWin(
            attemptId = attempt.id,
            attemptStartedAt = attempt.startedAt,
            unlockedAt = unlock,
            attemptTimezone = attempt.startTimezone,
        )
    }

    private fun progressWithinAttempt(
        definition: AchievementDefinition,
        attempt: StreakAttempt,
        now: Instant,
    ): Float {
        val target = definition.unlockInstant(attempt)
        val reference = when {
            attempt.endedAt != null -> attempt.endedAt
            target.isBefore(now) -> target
            else -> now
        }
        val total = Duration.between(attempt.startedAt, target).toMillis().coerceAtLeast(1L)
        val elapsed = Duration.between(attempt.startedAt, reference).toMillis().coerceIn(0L, total)
        return elapsed.toFloat() / total.toFloat()
    }
}

private fun Duration.coerceAtLeastZero(): Duration = if (isNegative) Duration.ZERO else this
