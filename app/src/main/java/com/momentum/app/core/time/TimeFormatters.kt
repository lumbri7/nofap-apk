package com.momentum.app.core.time

import com.momentum.app.core.common.Outcome
import com.momentum.app.domain.model.StreakAttempt
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

interface ServerTimeRepository {
    suspend fun fetchServerTime(): Outcome<ServerTimeSample>
}

object ServerTimeRepositoryUnavailable : ServerTimeRepository {
    override suspend fun fetchServerTime(): Outcome<ServerTimeSample> =
        Outcome.Failure(com.momentum.app.core.common.AppError.cloudNotConfigured())
}

data class ClockDisplayStyle(
    val clockFormat: com.momentum.app.domain.model.ClockFormat,
    val locale: Locale = Locale.getDefault(),
)

object TimeFormatters {
    fun timerDigits(value: Int): String = value.toString().padStart(2, '0')

    fun milliseconds(value: Int): String = value.toString().padStart(3, '0')

    fun clockTime(instant: Instant, zone: ZoneId, style: ClockDisplayStyle): String {
        val pattern = when (style.clockFormat) {
            com.momentum.app.domain.model.ClockFormat.H24 -> "HH:mm"
            com.momentum.app.domain.model.ClockFormat.H12 -> "h:mm a"
        }
        return DateTimeFormatter.ofPattern(pattern, style.locale)
            .withZone(zone)
            .format(instant)
    }

    fun clockTimeWithSeconds(instant: Instant, zone: ZoneId, style: ClockDisplayStyle): String {
        val pattern = when (style.clockFormat) {
            com.momentum.app.domain.model.ClockFormat.H24 -> "HH:mm:ss"
            com.momentum.app.domain.model.ClockFormat.H12 -> "h:mm:ss a"
        }
        return DateTimeFormatter.ofPattern(pattern, style.locale)
            .withZone(zone)
            .format(instant)
    }

    fun date(instant: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .withZone(zone)
            .format(instant)

    fun dateTime(instant: Instant, zone: ZoneId, style: ClockDisplayStyle, withSeconds: Boolean = false): String =
        "${date(instant, zone, style.locale)} · ${if (withSeconds) clockTimeWithSeconds(instant, zone, style) else clockTime(instant, zone, style)}"

    fun fullDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)

    fun monthTitle(month: YearMonth, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(month)

    fun shortMonthDay(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("MMM d", locale).format(date)

    fun year(date: LocalDate): String = date.year.toString()

    fun timezoneLabel(zone: ZoneId): String {
        val name = zone.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
        return "$name · ${zone.id}"
    }

    fun durationNarrative(duration: Duration): String {
        val totalMinutes = duration.toMinutes().coerceAtLeast(0)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 && hours > 0 -> "$days ${plural(days, "day")} · $hours ${plural(hours, "hour")}"
            days > 0 -> "$days ${plural(days, "day")}"
            hours > 0 && minutes > 0 -> "$hours ${plural(hours, "hour")} · $minutes ${plural(minutes, "minute")}"
            hours > 0 -> "$hours ${plural(hours, "hour")}"
            minutes > 0 -> "$minutes ${plural(minutes, "minute")}"
            else -> "Less than a minute"
        }
    }

    fun durationCompact(duration: Duration): String {
        val totalMinutes = duration.toMinutes().coerceAtLeast(0)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${totalMinutes % 60}m"
            else -> "${totalMinutes}m"
        }
    }

    fun remainingNarrative(duration: Duration): String {
        val days = duration.toDays()
        val hours = duration.minusDays(days).toHours()
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h"
            else -> "${duration.toMinutes().coerceAtLeast(1)}m"
        }
    }

    private fun plural(value: Long, noun: String) = if (value == 1L) noun else "${noun}s"
}

fun LocalDate.toStartOfDay(zone: ZoneId): Instant = atStartOfDay(zone).toInstant()

fun combineLocalDateTime(date: LocalDate, time: LocalTime, zone: ZoneId): Instant =
    LocalDateTime.of(date, time).atZone(zone).toInstant()

fun StreakAttempt.localStartDate(zone: ZoneId = startZone): LocalDate = startedAt.atZone(zone).toLocalDate()
