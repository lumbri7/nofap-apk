package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.CurrentRank
import com.momentum.app.domain.model.MILESTONE_DAY_MILLIS
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.model.MilestoneDefinition
import com.momentum.app.domain.model.MilestoneEvaluation
import com.momentum.app.domain.model.MilestoneRecord
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.MilestoneWin
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.coerceAtLeastZero
import java.time.Duration
import java.time.Instant

/**
 * Rank progression is derived from elapsed wall time, never from calendar days or an incrementing
 * counter. One completed day is exactly 86,400,000 milliseconds; anything less does not count.
 *
 * The engine is deliberately pure. Callers provide the trusted "now" instant, which keeps every
 * boundary testable and lets the UI recalculate on each timer tick, app open, and foreground.
 */
object MilestoneEngine {

    fun completedDays(attempt: StreakAttempt, now: Instant): Long {
        val reference = attempt.endedAt?.let { minOf(it, now) } ?: now
        val elapsed = Duration.between(attempt.startedAt, reference).toMillis()
        return elapsed.coerceAtLeast(0L) / MILESTONE_DAY_MILLIS
    }

    fun evaluate(
        history: StreakHistory,
        now: Instant,
        persistedUnlocks: List<MilestoneUnlock> = emptyList(),
        seenKeys: Set<String> = emptySet(),
    ): MilestoneEvaluation {
        val active = history.activeAttempt
        val persistedByKey = persistedUnlocks.associateBy { it.key }
        val winsByDefinition = mutableMapOf<String, MutableList<MilestoneWin>>()

        history.attempts.forEach { attempt ->
            val completedDays = completedDays(attempt, now)
            val isCurrent = attempt.id == active?.id
            MilestoneCatalog.all.forEach { definition ->
                if (definition.requiredDays.toLong() > completedDays) return@forEach

                val derivedUnlockAt = definition.unlockAt(attempt)
                val persistedUnlockAt = persistedByKey["${attempt.id}:${definition.id}"]
                    ?.unlockedAt
                    ?.takeIf { instant ->
                        val end = attempt.endedAt ?: now
                        !instant.isBefore(attempt.startedAt) && !instant.isAfter(end)
                    }
                winsByDefinition.getOrPut(definition.id) { mutableListOf() }.add(
                    MilestoneWin(
                        definition = definition,
                        attemptId = attempt.id,
                        attemptStartedAt = attempt.startedAt,
                        attemptTimezone = attempt.startTimezone,
                        unlockedAt = persistedUnlockAt ?: derivedUnlockAt,
                        isCurrentAttempt = isCurrent,
                    )
                )
            }
        }

        val currentRank = currentRank(history, now)
        val records = MilestoneCatalog.all.map { definition ->
            val wins = winsByDefinition[definition.id]
                .orEmpty()
                .distinctBy { it.attemptId }
                .sortedByDescending { it.unlockedAt }
            val currentUnlocked = wins.any { it.isCurrentAttempt }
            val progress = when {
                active == null -> if (wins.isEmpty()) 0f else 1f
                currentUnlocked -> 1f
                else -> progressWithinAttempt(definition, active, now)
            }
            MilestoneRecord(
                definition = definition,
                wins = wins,
                progress = progress.coerceIn(0f, 1f),
                remaining = if (active != null && !currentUnlocked) {
                    Duration.between(now, definition.unlockAt(active)).coerceAtLeastZero()
                } else {
                    null
                },
                nextUnlockAt = if (active != null && !currentUnlocked) {
                    definition.unlockAt(active)
                } else {
                    null
                },
                isCurrentRank = currentRank.definition?.id == definition.id,
            )
        }

        // Oldest first, so a user who crossed several ranks while away sees them in order.
        val unseenWins = records
            .flatMap { record -> record.wins }
            .distinctBy { it.key }
            .filter { it.key !in seenKeys }
            .sortedWith(compareBy({ it.unlockedAt }, { it.definition.order }))

        return MilestoneEvaluation(
            records = records,
            currentRank = currentRank,
            unseenWins = unseenWins,
        )
    }

    fun currentRank(history: StreakHistory, now: Instant): CurrentRank {
        val active = history.activeAttempt
            ?: return CurrentRank(
                definition = null,
                completedDays = 0,
                nextMilestone = null,
                progress = 0f,
                remaining = null,
                nextUnlockAt = null,
                activeAttemptId = null,
            )

        val completedDays = completedDays(active, now)
        val definition = MilestoneCatalog.forCompletedDays(completedDays)
        val next = MilestoneCatalog.nextAfterCompletedDays(completedDays)
        if (next == null) {
            return CurrentRank(
                definition = definition,
                completedDays = completedDays,
                nextMilestone = null,
                progress = 1f,
                remaining = null,
                nextUnlockAt = null,
                activeAttemptId = active.id,
            )
        }

        val elapsedMillis = Duration.between(active.startedAt, now).toMillis().coerceAtLeast(0L)
        val lowerMillis = (definition?.requiredDays?.toLong() ?: 0L) * MILESTONE_DAY_MILLIS
        val upperMillis = next.requiredDays.toLong() * MILESTONE_DAY_MILLIS
        val span = (upperMillis - lowerMillis).coerceAtLeast(1L)
        val progress = ((elapsedMillis - lowerMillis).coerceIn(0L, span)).toFloat() / span.toFloat()
        val remainingMillis = (upperMillis - elapsedMillis).coerceAtLeast(0L)

        return CurrentRank(
            definition = definition,
            completedDays = completedDays,
            nextMilestone = next,
            progress = progress.coerceIn(0f, 1f),
            remaining = Duration.ofMillis(remainingMillis),
            nextUnlockAt = next.unlockAt(active),
            activeAttemptId = active.id,
        )
    }

    fun recordFor(
        definition: MilestoneDefinition,
        history: StreakHistory,
        now: Instant,
        persistedUnlocks: List<MilestoneUnlock> = emptyList(),
    ): MilestoneRecord = evaluate(history, now, persistedUnlocks)
        .records
        .first { it.definition.id == definition.id }

    fun winKeys(
        history: StreakHistory,
        now: Instant,
        persistedUnlocks: List<MilestoneUnlock> = emptyList(),
    ): Set<String> = evaluate(history, now, persistedUnlocks)
        .records
        .flatMap { record -> record.wins }
        .map { it.key }
        .toSet()

    fun achievedCount(
        history: StreakHistory,
        now: Instant,
        persistedUnlocks: List<MilestoneUnlock> = emptyList(),
    ): Int = evaluate(history, now, persistedUnlocks).unlockedCount

    /**
     * Every derived win that does not yet have a persisted row. Recording these on app open is what
     * makes unlocks survive restarts, relapses, reinstall/cloud restore, and time spent offline.
     */
    fun missingUnlocks(
        history: StreakHistory,
        now: Instant,
        persistedUnlocks: List<MilestoneUnlock> = emptyList(),
    ): List<MilestoneUnlock> {
        val persistedKeys = persistedUnlocks.map { it.key }.toSet()
        return evaluate(history, now, persistedUnlocks)
            .records
            .flatMap { record -> record.wins }
            .distinctBy { it.key }
            .filter { it.key !in persistedKeys }
            .map { win ->
                MilestoneUnlock(
                    id = "",
                    attemptId = win.attemptId,
                    milestoneId = win.definition.id,
                    unlockedAt = win.unlockedAt,
                )
            }
            .sortedWith(compareBy({ it.unlockedAt }, { MilestoneCatalog.definition(it.milestoneId)?.order ?: 0 }))
    }

    private fun progressWithinAttempt(
        definition: MilestoneDefinition,
        attempt: StreakAttempt,
        now: Instant,
    ): Float {
        val reference = attempt.endedAt?.let { minOf(it, now) } ?: now
        val elapsedMillis = Duration.between(attempt.startedAt, reference).toMillis().coerceAtLeast(0L)
        val previous = MilestoneCatalog.all.firstOrNull { it.order == definition.order - 1 }
        val lowerMillis = (previous?.requiredDays?.toLong() ?: 0L) * MILESTONE_DAY_MILLIS
        val upperMillis = definition.requiredDays.toLong() * MILESTONE_DAY_MILLIS
        val span = (upperMillis - lowerMillis).coerceAtLeast(1L)
        return ((elapsedMillis - lowerMillis).coerceIn(0L, span)).toFloat() / span.toFloat()
    }
}
