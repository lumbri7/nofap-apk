package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.AchievementCatalog
import com.momentum.app.domain.model.AchievementCategory
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementEngineTest {

    private fun attempt(
        id: String,
        start: String,
        end: String? = null,
        timezone: String = "UTC",
    ) = StreakAttempt(
        id = id,
        startedAt = Instant.parse(start),
        startTimezone = timezone,
        endedAt = end?.let(Instant::parse),
        endReason = if (end != null) com.momentum.app.domain.model.EndReason.RELAPSE else null,
    )

    @Test
    fun `catalog contains every required daily monthly and yearly milestone`() {
        assertEquals(8, AchievementCatalog.daily.size)
        assertEquals(8, AchievementCatalog.monthly.size)
        assertEquals(3, AchievementCatalog.yearly.size)
        assertEquals(19, AchievementCatalog.all.size)
        assertEquals(
            listOf(1, 2, 3, 7, 10, 14, 21, 30),
            AchievementCatalog.daily.map { it.threshold },
        )
        assertEquals(
            listOf(1, 2, 3, 4, 6, 9, 11, 12),
            AchievementCatalog.monthly.map { it.threshold },
        )
        assertEquals(
            listOf(1, 2, 3),
            AchievementCatalog.yearly.map { it.threshold },
        )
        assertEquals(19, AchievementCatalog.all.map { it.id }.toSet().size)
        assertEquals(19, AchievementCatalog.all.map { it.artSeed }.toSet().size)
    }

    @Test
    fun `daily milestones are exactly twenty four hour periods`() {
        val start = Instant.parse("2026-03-01T08:30:00Z")
        val definition = AchievementCatalog.byId("day_3")!!
        val unlocked = definition.unlockInstant(attempt("a", start.toString()))

        assertEquals(AchievementCategory.DAILY, definition.category)
        assertEquals(start.plus(Duration.ofDays(3)), unlocked)
    }

    @Test
    fun `monthly milestones use the original timezone and respect DST`() {
        // 07:00 in New York on 8 March is 12:00 UTC. One calendar month later the same
        // local time is 07:00 EDT, which is 11:00 UTC — not 12:00 UTC.
        val start = Instant.parse("2025-03-08T12:00:00Z")
        val definition = AchievementCatalog.byId("month_1")!!
        val unlocked = definition.unlockInstant(
            attempt("dst", start.toString(), timezone = "America/New_York")
        )

        assertEquals(Instant.parse("2025-04-08T11:00:00Z"), unlocked)
    }

    @Test
    fun `month end and leap day arithmetic never rolls into the next month`() {
        val monthOne = AchievementCatalog.byId("month_1")!!
        val leapMonth = monthOne.unlockInstant(
            attempt("leap", "2024-01-31T12:00:00Z")
        )
        val regularMonth = monthOne.unlockInstant(
            attempt("regular", "2025-01-31T12:00:00Z")
        )
        val leapYear = AchievementCatalog.byId("year_1")!!.unlockInstant(
            attempt("leap-year", "2024-02-29T00:00:00Z")
        )

        assertEquals(Instant.parse("2024-02-29T12:00:00Z"), leapMonth)
        assertEquals(Instant.parse("2025-02-28T12:00:00Z"), regularMonth)
        assertEquals(Instant.parse("2025-02-28T00:00:00Z"), leapYear)
        assertEquals(2, Instant.parse("2024-02-29T12:00:00Z").atZone(ZoneId.of("UTC")).monthValue)
    }

    @Test
    fun `a win is only granted when the chapter was still alive at the unlock instant`() {
        val history = StreakHistory(
            attempts = listOf(
                attempt("exact", "2026-01-01T00:00:00Z", "2026-01-08T00:00:00Z"),
                attempt("early", "2026-02-01T00:00:00Z", "2026-02-07T23:59:00Z"),
            ),
            relapseEvents = emptyList(),
        )
        val record = AchievementEngine.recordFor(
            AchievementCatalog.byId("day_7")!!,
            history,
            Instant.parse("2026-03-01T00:00:00Z"),
        )

        assertTrue(record.isUnlocked)
        assertEquals(listOf("exact"), record.wins.map { it.attemptId })
    }

    @Test
    fun `evaluation reports progress next milestone and unseen celebrations`() {
        val history = StreakHistory(
            attempts = listOf(
                attempt("active", "2026-01-01T10:00:00Z"),
                attempt("older", "2025-12-01T00:00:00Z", "2025-12-09T00:00:00Z"),
            ),
        )
        val now = Instant.parse("2026-01-24T10:00:00Z")

        val evaluation = AchievementEngine.evaluate(history, now)

        assertEquals(7, evaluation.unlockedCount)
        val next = evaluation.nextMilestone!!
        assertEquals("day_30", next.definition.id)
        assertEquals(Duration.ofDays(7), next.remaining)
        assertEquals(23f / 30f, next.progress, 0.001f)
        assertEquals("active", evaluation.unseenWin?.attemptId)

        val seen = AchievementEngine.winKeys(history, now)
        assertTrue(seen.contains("active:day_21"))
        assertNull(AchievementEngine.evaluate(history, now, seen).unseenWin)
        assertEquals(7, AchievementEngine.achievedCount(history, now))
    }

    @Test
    fun `a completed chapter keeps its wins after a reset and a new chapter begins`() {
        val ended = attempt(
            id = "finished",
            start = "2025-10-01T00:00:00Z",
            end = "2025-10-16T00:00:00Z",
        )
        val current = attempt("current", "2026-01-01T00:00:00Z")
        val history = StreakHistory(attempts = listOf(current, ended))
        val records = AchievementEngine.evaluate(
            history,
            Instant.parse("2026-01-05T00:00:00Z"),
        ).records

        val fourteenDays = records.first { it.definition.id == "day_14" }
        assertEquals(listOf("finished"), fourteenDays.wins.map { it.attemptId })
        assertFalse(records.first { it.definition.id == "day_30" }.isUnlocked)
    }

    @Test
    fun `no milestone is claimed by a chapter that ended before it`() {
        val history = StreakHistory(
            attempts = listOf(attempt("short", "2026-01-01T00:00:00Z", "2026-01-02T00:00:00Z")),
        )
        val evaluation = AchievementEngine.evaluate(
            history,
            Instant.parse("2026-02-01T00:00:00Z"),
        )

        assertTrue(evaluation.records.first { it.definition.id == "day_1" }.isUnlocked)
        assertFalse(evaluation.records.first { it.definition.id == "day_2" }.isUnlocked)
        assertNull(evaluation.nextMilestone)
    }
}
