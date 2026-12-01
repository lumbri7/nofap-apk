package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakStatsCalculatorTest {

    private val now = Instant.parse("2026-01-31T00:00:00Z")

    private fun attempt(
        id: String,
        start: String,
        end: String? = null,
    ) = StreakAttempt(
        id = id,
        startedAt = Instant.parse(start),
        startTimezone = "UTC",
        endedAt = end?.let(Instant::parse),
    )

    @Test
    fun `statistics include the active chapter and exclude gaps between chapters`() {
        val active = attempt("active", "2026-01-21T00:00:00Z")
        val completed = attempt("completed", "2025-12-01T00:00:00Z", "2025-12-31T00:00:00Z")
        val short = attempt("short", "2025-11-01T00:00:00Z", "2025-11-02T00:00:00Z")
        val history = StreakHistory(attempts = listOf(active, completed, short))

        val stats = StreakStatsCalculator.calculate(history, now)

        assertEquals(Duration.ofDays(30), stats.longestStreak)
        assertEquals(Duration.ofDays(10), stats.currentStreak)
        // 30 + 10 + 1 days. The 20-day gap between November and December is not counted.
        assertEquals(Duration.ofDays(41), stats.totalRecordedStreakTime)
        assertEquals(3, stats.totalAttempts)
        assertEquals("completed", stats.longestAttemptId)
        assertEquals(active.startedAt, stats.currentStartedAt)
        assertEquals(active.startedAt, stats.lastStartedAt)
    }

    @Test
    fun `an empty history returns honest zeroes`() {
        val stats = StreakStatsCalculator.calculate(StreakHistory(), now)

        assertEquals(Duration.ZERO, stats.longestStreak)
        assertEquals(Duration.ZERO, stats.currentStreak)
        assertEquals(Duration.ZERO, stats.totalRecordedStreakTime)
        assertEquals(0, stats.totalAttempts)
        assertEquals(0, stats.totalRelapses)
        assertNull(stats.lastStartedAt)
        assertNull(stats.longestAttemptId)
    }

    @Test
    fun `relapses are counted from the recorded events even after a new chapter starts`() {
        val first = attempt("first", "2025-12-01T00:00:00Z", "2025-12-10T00:00:00Z")
        val second = attempt("second", "2025-12-11T00:00:00Z", "2025-12-19T00:00:00Z")
        val firstEnd = requireNotNull(first.endedAt)
        val secondEnd = requireNotNull(second.endedAt)
        val history = StreakHistory(
            attempts = listOf(first, second),
            relapseEvents = listOf(
                RelapseEvent("r1", "first", firstEnd, firstEnd, "note"),
                RelapseEvent("r2", "second", secondEnd, secondEnd, null),
            ),
        )

        val stats = StreakStatsCalculator.calculate(history, now)

        assertEquals(2, stats.totalRelapses)
        assertEquals(Duration.ofDays(9), stats.longestStreak)
        assertEquals(Duration.ofDays(17), stats.totalRecordedStreakTime)
    }

    @Test
    fun `a malformed chapter that ends before it starts is ignored`() {
        val good = attempt("good", "2026-01-01T00:00:00Z", "2026-01-05T00:00:00Z")
        val malformed = attempt("malformed", "2026-01-10T00:00:00Z", "2026-01-09T00:00:00Z")
        val stats = StreakStatsCalculator.calculate(StreakHistory(listOf(good, malformed)), now)

        assertEquals(1, stats.totalAttempts)
        assertEquals(Duration.ofDays(4), stats.totalRecordedStreakTime)
    }
}
