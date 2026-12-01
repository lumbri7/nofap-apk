package com.momentum.app.core.time

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakTimerEngineTest {

    @Test
    fun `elapsed breaks a duration into days hours minutes seconds and milliseconds`() {
        val start = Instant.parse("2026-01-01T00:00:00Z")
        val now = start
            .plus(Duration.ofDays(2))
            .plus(Duration.ofHours(3))
            .plus(Duration.ofMinutes(4))
            .plus(Duration.ofSeconds(5))
            .plus(Duration.ofMillis(6))

        val elapsed = StreakTimerEngine.elapsed(start, now)

        assertEquals(2L, elapsed.days)
        assertEquals(3, elapsed.hours)
        assertEquals(4, elapsed.minutes)
        assertEquals(5, elapsed.seconds)
        assertEquals(6, elapsed.milliseconds)
        assertEquals(2L, elapsed.completedDays)
        assertEquals(2 * 86_400_000L + 3 * 3_600_000L + 4 * 60_000L + 5_000L + 6L, elapsed.totalMillis)
    }

    @Test
    fun `negative elapsed time is clamped to zero instead of counting backwards`() {
        val elapsed = StreakTimerEngine.elapsed(
            startedAt = Instant.parse("2026-01-02T00:00:00Z"),
            now = Instant.parse("2026-01-01T00:00:00Z"),
        )

        assertEquals(0L, elapsed.totalMillis)
        assertEquals(0L, elapsed.completedDays)
        assertEquals(0, elapsed.seconds)
    }

    @Test
    fun `completed days only count whole 24 hour periods`() {
        assertEquals(0L, StreakTimerEngine.fromMillis(86_399_999L).completedDays)
        assertEquals(1L, StreakTimerEngine.fromMillis(86_400_000L).completedDays)
        assertEquals(2L, StreakTimerEngine.fromMillis(172_800_000L).completedDays)
    }

    @Test
    fun `clock formatting pads values and respects twelve hour time`() {
        assertEquals("00", TimeFormatters.timerDigits(0))
        assertEquals("09", TimeFormatters.timerDigits(9))
        assertEquals("007", TimeFormatters.milliseconds(7))
        assertEquals("14:05", TimeFormatters.clockTime(
            Instant.parse("2026-01-01T14:05:00Z"),
            ZoneId.of("UTC"),
            ClockDisplayStyle(com.momentum.app.domain.model.ClockFormat.H24, Locale.US),
        ))
        assertEquals("2:05 PM", TimeFormatters.clockTime(
            Instant.parse("2026-01-01T14:05:00Z"),
            ZoneId.of("UTC"),
            ClockDisplayStyle(com.momentum.app.domain.model.ClockFormat.H12, Locale.US),
        ))
    }

    @Test
    fun `duration formatting never returns negative values`() {
        assertEquals("Less than a minute", TimeFormatters.durationNarrative(Duration.ofSeconds(-40)))
        assertEquals("0m", TimeFormatters.durationCompact(Duration.ofSeconds(-40)))
        assertEquals("2d 3h", TimeFormatters.durationCompact(Duration.ofHours(51)))
        assertTrue(TimeFormatters.durationNarrative(Duration.ofDays(1).plusHours(2)).startsWith("1 day"))
    }

    @Test
    fun `same instant formats differently in different timezones`() {
        val instant = Instant.parse("2026-01-01T23:30:00Z")
        val utc = TimeFormatters.clockTime(
            instant,
            ZoneId.of("UTC"),
            ClockDisplayStyle(com.momentum.app.domain.model.ClockFormat.H24, Locale.US),
        )
        val tokyo = TimeFormatters.clockTime(
            instant,
            ZoneId.of("Asia/Tokyo"),
            ClockDisplayStyle(com.momentum.app.domain.model.ClockFormat.H24, Locale.US),
        )
        assertEquals("23:30", utc)
        assertEquals("08:30", tokyo)
    }
}
