package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.CurrentRank
import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.MILESTONE_DAY_MILLIS
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.model.MilestonePreview
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneEngineTest {

    private val start = Instant.parse("2026-01-01T00:00:00Z")

    private fun attempt(
        id: String = "active",
        startedAt: Instant = start,
        endedAt: Instant? = null,
        timezone: String = "UTC",
    ) = StreakAttempt(
        id = id,
        startedAt = startedAt,
        startTimezone = timezone,
        endedAt = endedAt,
        endReason = if (endedAt != null) EndReason.RELAPSE else null,
    )

    private fun atDays(days: Long, extraMillis: Long = 0L): Instant =
        start.plusMillis(days * MILESTONE_DAY_MILLIS + extraMillis)

    private fun activeHistory(id: String = "active"): StreakHistory =
        StreakHistory(attempts = listOf(attempt(id = id)))

    @Test
    fun `catalog contains exactly the ten stable rank ids in order`() {
        assertEquals(
            listOf(
                "LEVEL_1", "LEVEL_2", "LEVEL_3", "LEVEL_4", "LEVEL_5",
                "CROWN", "ACE", "ACE_MASTER", "ACE_DOMINATOR", "CONQUEROR",
            ),
            MilestoneCatalog.all.map { it.id },
        )
        assertEquals(
            listOf(1, 3, 7, 15, 21, 30, 45, 60, 120, 365),
            MilestoneCatalog.all.map { it.requiredDays },
        )
        assertEquals((1..10).toList(), MilestoneCatalog.all.map { it.order })
        assertEquals(10, MilestoneCatalog.all.map { it.id }.toSet().size)
        assertEquals(10, MilestoneCatalog.all.map { it.displayName }.toSet().size)
    }

    @Test
    fun `before the first completed day there is a first milestone but no invented rank`() {
        val history = StreakHistory(attempts = listOf(attempt()))
        val now = start.plus(Duration.ofHours(23)).plus(Duration.ofMinutes(59)).plusSeconds(59)
        val evaluation = MilestoneEngine.evaluate(history, now)
        val rank = evaluation.currentRank

        assertEquals(0L, rank.completedDays)
        assertNull(rank.definition)
        assertFalse(rank.isFinal)
        assertTrue(rank.hasActiveChapter)
        assertEquals("LEVEL_1", rank.nextMilestone?.id)
        assertEquals(Duration.ofSeconds(1), rank.remaining)
        assertEquals(23f * 3600f + 59f * 60f + 59f, rank.progress * 86_400f, 0.01f)
        assertFalse(evaluation.records.first { it.definition.id == "LEVEL_1" }.isUnlocked)
        assertTrue(evaluation.records.first { it.definition.id == "LEVEL_1" }.progress > 0.99f)
        assertEquals(0, evaluation.unlockedCount)
    }

    @Test
    fun `one completed day is exactly twenty four hours and not a calendar date`() {
        val history = activeHistory()

        val oneMillisecondEarly = MilestoneEngine.currentRank(
            history,
            start.plusMillis(MILESTONE_DAY_MILLIS - 1),
        )
        assertNull(oneMillisecondEarly.definition)
        assertEquals(0L, oneMillisecondEarly.completedDays)

        val exact = MilestoneEngine.currentRank(history, atDays(1))
        assertEquals("LEVEL_1", exact.definition?.id)
        assertEquals(1L, exact.completedDays)

        val after = MilestoneEngine.currentRank(history, atDays(1, extraMillis = 1))
        assertEquals("LEVEL_1", after.definition?.id)
        assertEquals(1L, after.completedDays)
        assertEquals(Duration.ofMillis(MILESTONE_DAY_MILLIS * 2 - 1), after.remaining)
    }

    @Test
    fun `every threshold flips exactly at its millisecond and not one millisecond early`() {
        val history = activeHistory()

        MilestoneCatalog.all.forEachIndexed { index, definition ->
            val exact = atDays(definition.requiredDays.toLong())
            val before = exact.minusMillis(1)
            val after = exact.plusMillis(1)
            val expectedBefore = MilestoneCatalog.all.getOrNull(index - 1)

            assertEquals(
                "before ${definition.id}",
                expectedBefore?.id,
                MilestoneEngine.currentRank(history, before).definition?.id,
            )
            assertEquals(
                "exact ${definition.id}",
                definition.id,
                MilestoneEngine.currentRank(history, exact).definition?.id,
            )
            assertEquals(
                "after ${definition.id}",
                definition.id,
                MilestoneEngine.currentRank(history, after).definition?.id,
            )
            assertEquals(
                "completed days at ${definition.id}",
                definition.requiredDays.toLong(),
                MilestoneEngine.currentRank(history, exact).completedDays,
            )

            val record = MilestoneEngine.recordFor(definition, history, exact)
            assertTrue("${definition.id} should unlock at threshold", record.isUnlocked)
            assertEquals(exact, record.wins.single().unlockedAt)
            assertEquals(definition, record.wins.single().definition)
        }
    }

    @Test
    fun `progress moves from the current rank toward the next one`() {
        val history = activeHistory()
        val twoDays = MilestoneEngine.currentRank(history, atDays(2))
        assertEquals("LEVEL_1", twoDays.definition?.id)
        assertEquals("LEVEL_2", twoDays.nextMilestone?.id)
        assertEquals(0.5f, twoDays.progress, 0.0001f)
        assertEquals(Duration.ofDays(1), twoDays.remaining)

        val rank = MilestoneEngine.currentRank(history, atDays(4))

        assertEquals("LEVEL_2", rank.definition?.id)
        assertEquals("LEVEL_3", rank.nextMilestone?.id)
        assertEquals(4L, rank.completedDays)
        assertEquals(0.25f, rank.progress, 0.0001f)
        assertEquals(Duration.ofDays(3), rank.remaining)
        assertEquals(3L, rank.remainingWholeDays)
        assertEquals(atDays(7), rank.nextUnlockAt)
    }

    @Test
    fun `conqueror is final with no next rank and no infinite progress`() {
        val history = activeHistory()
        val exact = MilestoneEngine.currentRank(history, atDays(365))
        val later = MilestoneEngine.currentRank(history, atDays(500))

        assertEquals("CONQUEROR", exact.definition?.id)
        assertTrue(exact.isFinal)
        assertNull(exact.nextMilestone)
        assertNull(exact.remaining)
        assertNull(exact.nextUnlockAt)
        assertEquals(1f, exact.progress, 0f)
        assertEquals("CONQUEROR", later.definition?.id)
        assertTrue(later.isFinal)
        assertEquals(1f, later.progress, 0f)
    }

    @Test
    fun `ranks crossed while the app was closed are all revealed oldest first`() {
        val history = StreakHistory(
            attempts = listOf(
                attempt(
                    id = "closed",
                    startedAt = start,
                    endedAt = atDays(60),
                )
            )
        )
        val now = atDays(100)
        val missing = MilestoneEngine.missingUnlocks(history, now)

        assertEquals(
            listOf(
                "LEVEL_1", "LEVEL_2", "LEVEL_3", "LEVEL_4", "LEVEL_5",
                "CROWN", "ACE", "ACE_MASTER",
            ),
            missing.map { it.milestoneId },
        )
        assertEquals(missing.sortedBy { it.unlockedAt }, missing)
        assertEquals(missing.map { it.key }.toSet().size, missing.size)
        assertEquals(atDays(1), missing.first().unlockedAt)
        assertEquals(atDays(60), missing.last().unlockedAt)
        assertFalse(MilestoneEngine.evaluate(history, now).records.first { it.definition.id == "ACE_DOMINATOR" }.isUnlocked)
    }

    @Test
    fun `a reset starts a new chapter at zero while every historical unlock stays`() {
        val old = attempt(id = "old", startedAt = start, endedAt = atDays(30))
        val newStart = atDays(50)
        val current = attempt(id = "current", startedAt = newStart)
        val history = StreakHistory(attempts = listOf(current, old))
        val now = newStart.plus(Duration.ofDays(2))
        val evaluation = MilestoneEngine.evaluate(history, now)

        assertEquals("LEVEL_1", evaluation.currentRank.definition?.id)
        assertEquals(2L, evaluation.currentRank.completedDays)
        assertEquals(6, evaluation.unlockedCount)
        assertTrue(evaluation.records.first { it.definition.id == "CROWN" }.isUnlocked)
        assertFalse(evaluation.records.first { it.definition.id == "CROWN" }.isUnlockedInCurrentAttempt)

        val levelOne = evaluation.records.first { it.definition.id == "LEVEL_1" }
        assertTrue(levelOne.isUnlockedInCurrentAttempt)
        assertEquals(setOf("old", "current"), levelOne.wins.map { it.attemptId }.toSet())
        assertEquals(1, evaluation.currentChapterUnlockedCount)
    }

    @Test
    fun `a chapter that ended before the threshold never claims the rank`() {
        val history = StreakHistory(
            attempts = listOf(
                attempt(
                    id = "short",
                    startedAt = start,
                    endedAt = start.plusMillis(7 * MILESTONE_DAY_MILLIS - 1),
                )
            )
        )
        val evaluation = MilestoneEngine.evaluate(history, atDays(100))

        assertTrue(evaluation.records.first { it.definition.id == "LEVEL_2" }.isUnlocked)
        assertFalse(evaluation.records.first { it.definition.id == "LEVEL_3" }.isUnlocked)
        assertNull(evaluation.currentRank.definition)
        assertFalse(evaluation.currentRank.hasActiveChapter)
    }

    @Test
    fun `persisted unlocks keep their recorded timestamp and suppress duplicate writes`() {
        val history = StreakHistory(
            attempts = listOf(attempt(id = "old", startedAt = start, endedAt = atDays(7)))
        )
        val recordedAt = atDays(1).plusSeconds(17)
        val persisted = listOf(
            MilestoneUnlock(
                id = "unlock-1",
                attemptId = "old",
                milestoneId = "LEVEL_1",
                unlockedAt = recordedAt,
            )
        )

        val record = MilestoneEngine.recordFor(
            MilestoneCatalog.all.first(),
            history,
            atDays(10),
            persisted,
        )
        assertEquals(recordedAt, record.mostRecentWin?.unlockedAt)
        assertEquals(
            listOf("LEVEL_2", "LEVEL_3"),
            MilestoneEngine.missingUnlocks(history, atDays(10), persisted).map { it.milestoneId }.distinct(),
        )

        val allKeys = MilestoneEngine.winKeys(history, atDays(10), persisted)
        val everything = allKeys.map { key ->
            val parts = key.split(":")
            MilestoneUnlock("", parts[0], parts[1], atDays(1))
        }
        assertTrue(MilestoneEngine.missingUnlocks(history, atDays(10), everything).isEmpty())
    }

    @Test
    fun `duplicate persisted rows never duplicate wins or missing rows`() {
        val history = StreakHistory(
            attempts = listOf(attempt(id = "closed", startedAt = start, endedAt = atDays(7)))
        )
        val duplicate = MilestoneUnlock(
            id = "first",
            attemptId = "closed",
            milestoneId = "LEVEL_1",
            unlockedAt = atDays(1),
        )
        val evaluation = MilestoneEngine.evaluate(history, atDays(10), listOf(duplicate, duplicate.copy(id = "second")))

        assertEquals(1, evaluation.records.first { it.definition.id == "LEVEL_1" }.wins.size)
        assertEquals(
            listOf("LEVEL_2", "LEVEL_3"),
            MilestoneEngine.missingUnlocks(history, atDays(10), listOf(duplicate, duplicate)).map { it.milestoneId },
        )
    }

    @Test
    fun `newly crossed ranks are revealed once and seen keys suppress repeats`() {
        val history = activeHistory()
        val now = atDays(4)
        val first = MilestoneEngine.evaluate(history, now)

        assertEquals(listOf("LEVEL_1", "LEVEL_2"), first.unseenWins.map { it.definition.id })
        assertTrue(first.unseenWins.all { it.isCurrentAttempt })
        assertTrue(first.unseenWins.all { it.attemptId == "active" })

        val seen = MilestoneEngine.winKeys(history, now)
        val second = MilestoneEngine.evaluate(history, now, seenKeys = seen)
        assertTrue(second.unseenWins.isEmpty())
        assertEquals(2, second.unlockedCount)
    }

    @Test
    fun `no active chapter and no history is an honest empty state`() {
        val evaluation = MilestoneEngine.evaluate(StreakHistory(), atDays(50))

        assertEquals(10, evaluation.records.size)
        assertTrue(evaluation.records.none { it.isUnlocked })
        assertTrue(evaluation.records.all { it.progress == 0f })
        assertEquals(0, evaluation.unlockedCount)
        assertNull(evaluation.currentRank.definition)
        assertNull(evaluation.currentRank.nextMilestone)
        assertFalse(evaluation.currentRank.hasActiveChapter)
        assertTrue(MilestoneEngine.missingUnlocks(StreakHistory(), atDays(50)).isEmpty())
    }

    @Test
    fun `preview states map to the catalog without touching production history`() {
        assertEquals(11, MilestonePreview.entries.size)
        assertNull(MilestonePreview.NO_RANK.requiredDays)
        MilestonePreview.entries.filterNot { it == MilestonePreview.NO_RANK }.forEach { preview ->
            assertNotNull(MilestoneCatalog.definition(preview.milestoneId))
            assertEquals(
                MilestoneCatalog.definition(preview.milestoneId)?.requiredDays,
                preview.requiredDays,
            )
        }
    }

    @Test
    fun `future starts make no progress`() {
        val history = StreakHistory(attempts = listOf(attempt(startedAt = start.plusSeconds(3_600))))
        val rank: CurrentRank = MilestoneEngine.currentRank(history, start)

        assertEquals(0L, rank.completedDays)
        assertNull(rank.definition)
        assertEquals("LEVEL_1", rank.nextMilestone?.id)
        assertEquals(0f, rank.progress, 0f)
        assertEquals(Duration.ofDays(1), rank.remaining)
    }
}
