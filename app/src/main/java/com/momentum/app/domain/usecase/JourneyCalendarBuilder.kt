package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

data class JourneyDay(
    val date: LocalDate,
    val isInActiveAttempt: Boolean,
    val isInPastAttempt: Boolean,
    val relapseCount: Int,
    val isToday: Boolean,
    val isInRecordedAttempt: Boolean = isInActiveAttempt || isInPastAttempt,
) {
    val hasRelapse: Boolean
        get() = relapseCount > 0
}

data class JourneyCalendar(
    val month: YearMonth,
    val firstDayOfWeek: DayOfWeek,
    val cells: List<JourneyDay?>,
) {
    val dayHeaders: List<DayOfWeek>
        get() = (0..6).map { firstDayOfWeek.plus(it.toLong()) }
}

object JourneyCalendarBuilder {

    fun build(
        month: YearMonth,
        attempts: List<StreakAttempt>,
        relapses: List<RelapseEvent>,
        zone: ZoneId,
        today: LocalDate = LocalDate.now(zone),
        locale: Locale = Locale.getDefault(),
    ): JourneyCalendar {
        val firstDay = WeekFields.of(locale).firstDayOfWeek
        val firstOfMonth = month.atDay(1)
        val offset = (firstOfMonth.dayOfWeek.value - firstDay.value + 7) % 7
        val leading = List(offset) { null }

        val days = (1..month.lengthOfMonth()).map { dayNumber ->
            val date = month.atDay(dayNumber)
            val inActive = attempts.any { it.isActive && covers(it, date, zone, today) }
            val inPast = attempts.any { !it.isActive && covers(it, date, zone, today) }
            val relapseCount = relapses.count { event ->
                event.occurredAt.atZone(zone).toLocalDate() == date
            }
            JourneyDay(
                date = date,
                isInActiveAttempt = inActive,
                isInPastAttempt = inPast,
                relapseCount = relapseCount,
                isToday = date == today,
            )
        }

        val trailingCount = (7 - ((leading.size + days.size) % 7)) % 7
        return JourneyCalendar(
            month = month,
            firstDayOfWeek = firstDay,
            cells = leading + days + List(trailingCount) { null },
        )
    }

    private fun covers(attempt: StreakAttempt, date: LocalDate, zone: ZoneId, today: LocalDate): Boolean {
        val startDate = attempt.startedAt.atZone(zone).toLocalDate()
        if (date.isBefore(startDate)) return false
        if (attempt.isActive) return !date.isAfter(today)
        val endDate = attempt.endedAt?.atZone(zone)?.toLocalDate() ?: return false
        return !date.isAfter(endDate)
    }

    fun attemptsForDate(
        date: LocalDate,
        history: StreakHistory,
        zone: ZoneId,
        today: LocalDate = LocalDate.now(zone),
    ): List<StreakAttempt> = history.attempts.filter { attempt ->
        val start = attempt.startedAt.atZone(zone).toLocalDate()
        if (date.isBefore(start)) return@filter false
        if (attempt.isActive) return@filter !date.isAfter(today)
        val end = attempt.endedAt?.atZone(zone)?.toLocalDate() ?: return@filter false
        !date.isAfter(end)
    }

    fun relapsesForDate(
        date: LocalDate,
        history: StreakHistory,
        zone: ZoneId,
    ): List<RelapseEvent> = history.relapseEvents.filter {
        it.occurredAt.atZone(zone).toLocalDate() == date
    }

    fun currentMonth(zone: ZoneId): YearMonth = YearMonth.now(zone)

    fun earliestRecordedMonth(
        history: StreakHistory,
        zone: ZoneId,
        fallback: YearMonth,
    ): YearMonth = history.attempts.minOfOrNull { YearMonth.from(it.startedAt.atZone(zone)) } ?: fallback
}
