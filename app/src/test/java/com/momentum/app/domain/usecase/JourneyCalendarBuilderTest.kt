package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyCalendarBuilderTest {

    private val zone = ZoneId.of("UTC")
    private val locale = Locale.US
    private val today = LocalDate.parse("2024-02-10")

    private val active = StreakAttempt(
        id = "active",
        startedAt = Instant.parse("2024-01-30T12:00:00Z"),
        startTimezone = "UTC",
    )
    private val previous = StreakAttempt(
        id = "previous",
        startedAt = Instant.parse("2024-01-25T12:00:00Z"),
        startTimezone = "UTC",
        endedAt = Instant.parse("2024-02-03T12:00:00Z"),
    )
    private val relapse = RelapseEvent(
        id = "relapse",
        attemptId = "previous",
        occurredAt = Instant.parse("2024-02-03T09:00:00Z"),
        reportedAt = Instant.parse("2024-02-03T09:05:00Z"),
        note = "Travel",
    )
    private val history = StreakHistory(
        attempts = listOf(active, previous),
        relapseEvents = listOf(relapse),
    )

    @Test
    fun `february in a leap year lays out all twenty nine days with locale week start`() {
        val calendar = JourneyCalendarBuilder.build(
            month = YearMonth.of(2024, 2),
            attempts = history.attempts,
            relapses = history.relapseEvents,
            zone = zone,
            today = today,
            locale = locale,
        )

        assertEquals(29, calendar.cells.count { it != null })
        assertEquals(35, calendar.cells.size)
        assertEquals(java.time.DayOfWeek.SUNDAY, calendar.firstDayOfWeek)
        assertEquals(java.time.DayOfWeek.SUNDAY, calendar.dayHeaders.first())
        assertEquals(LocalDate.parse("2024-02-01"), calendar.cells[4]?.date)
        assertNull(calendar.cells[0])
    }

    @Test
    fun `active chapters only mark days that have actually elapsed`() {
        val calendar = JourneyCalendarBuilder.build(
            month = YearMonth.of(2024, 2),
            attempts = history.attempts,
            relapses = history.relapseEvents,
            zone = zone,
            today = today,
            locale = locale,
        )
        val days = calendar.cells.filterNotNull().associateBy { it.date }

        assertTrue(days.getValue(LocalDate.parse("2024-02-01")).isInActiveAttempt)
        assertTrue(days.getValue(LocalDate.parse("2024-02-10")).isInActiveAttempt)
        assertTrue(days.getValue(LocalDate.parse("2024-02-10")).isToday)
        assertFalse(days.getValue(LocalDate.parse("2024-02-11")).isInActiveAttempt)
        assertFalse(days.getValue(LocalDate.parse("2024-02-29")).isInActiveAttempt)
    }

    @Test
    fun `past chapters and relapse marks are preserved independently`() {
        val calendar = JourneyCalendarBuilder.build(
            month = YearMonth.of(2024, 2),
            attempts = history.attempts,
            relapses = history.relapseEvents,
            zone = zone,
            today = today,
            locale = locale,
        )
        val days = calendar.cells.filterNotNull().associateBy { it.date }

        assertTrue(days.getValue(LocalDate.parse("2024-02-01")).isInPastAttempt)
        assertTrue(days.getValue(LocalDate.parse("2024-02-03")).isInPastAttempt)
        assertFalse(days.getValue(LocalDate.parse("2024-02-04")).isInPastAttempt)
        assertEquals(1, days.getValue(LocalDate.parse("2024-02-03")).relapseCount)
        assertTrue(days.getValue(LocalDate.parse("2024-02-03")).hasRelapse)
        assertEquals(0, days.getValue(LocalDate.parse("2024-02-04")).relapseCount)
    }

    @Test
    fun `date lookup includes only chapters that genuinely cover the day`() {
        val currentDay = JourneyCalendarBuilder.attemptsForDate(
            LocalDate.parse("2024-02-10"), history, zone, today,
        )
        val futureDay = JourneyCalendarBuilder.attemptsForDate(
            LocalDate.parse("2024-02-11"), history, zone, today,
        )
        val pastDay = JourneyCalendarBuilder.attemptsForDate(
            LocalDate.parse("2024-02-02"), history, zone, today,
        )

        assertEquals(listOf("active"), currentDay.map { it.id })
        assertTrue(futureDay.isEmpty())
        assertEquals(listOf("active", "previous"), pastDay.map { it.id })
        assertEquals(1, JourneyCalendarBuilder.relapsesForDate(LocalDate.parse("2024-02-03"), history, zone).size)
    }

    @Test
    fun `timezone decides which local day a timestamp belongs to`() {
        val attempt = StreakAttempt(
            id = "tz",
            startedAt = Instant.parse("2024-02-01T00:00:00Z"),
            startTimezone = "Asia/Tokyo",
            endedAt = Instant.parse("2024-02-01T23:30:00Z"),
            endReason = com.momentum.app.domain.model.EndReason.RELAPSE,
        )
        val tokyoHistory = StreakHistory(listOf(attempt))
        val tokyoDay = JourneyCalendarBuilder.attemptsForDate(
            LocalDate.parse("2024-02-02"), tokyoHistory, ZoneId.of("Asia/Tokyo"), today,
        )
        val utcDay = JourneyCalendarBuilder.attemptsForDate(
            LocalDate.parse("2024-02-02"), tokyoHistory, ZoneId.of("UTC"), today,
        )

        assertEquals(1, tokyoDay.size)
        assertTrue(utcDay.isEmpty())
    }
}
