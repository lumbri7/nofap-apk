package com.momentum.app.feature.journey

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEmptyState
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumStatTile
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.usecase.JourneyCalendarBuilder
import com.momentum.app.domain.usecase.JourneyDay
import com.momentum.app.domain.usecase.StreakStatsCalculator
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun JourneyScreen(
    history: StreakHistory,
    now: Instant,
    zone: ZoneId,
    onViewAchievements: () -> Unit,
) {
    val viewModel: JourneyViewModel = viewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current
    val locale = Locale.getDefault()
    val today = now.atZone(zone).toLocalDate()
    val calendar = remember(uiState.month, history, today, zone, locale) {
        JourneyCalendarBuilder.build(
            month = uiState.month,
            attempts = history.attempts,
            relapses = history.relapseEvents,
            zone = zone,
            today = today,
            locale = locale,
        )
    }
    val stats = remember(history, now.minusSeconds(now.epochSecond % 30)) {
        StreakStatsCalculator.calculate(history, now)
    }
    val selectedDate = uiState.selectedDate
    val selectedAttempts = remember(selectedDate, history, zone, today) {
        selectedDate?.let { JourneyCalendarBuilder.attemptsForDate(it, history, zone, today) }.orEmpty()
    }
    val selectedRelapses = remember(selectedDate, history, zone) {
        selectedDate?.let { JourneyCalendarBuilder.relapsesForDate(it, history, zone) }.orEmpty()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screen.journey"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Journey",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Every chapter you’ve lived, exactly as it happened.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
                MomentumTextAction(
                    text = "Today",
                    onClick = viewModel::showToday,
                    modifier = Modifier.testTag("journey.today"),
                )
            }
        }

        item {
            MomentumCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = viewModel::previousMonth,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Outlined.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = colors.textSecondary,
                        )
                    }
                    Text(
                        text = TimeFormatters.monthTitle(uiState.month, locale),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { viewModel.nextMonth() },
                        enabled = uiState.month.isBefore(YearMonth.now(zone)),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = "Next month",
                            tint = if (uiState.month.isBefore(YearMonth.now(zone))) colors.textSecondary else colors.textMuted.copy(alpha = 0.3f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    calendar.dayHeaders.forEach { dayOfWeek ->
                        Text(
                            text = dayOfWeek.getDisplayName(TextStyle.NARROW, locale).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp,
                            ),
                            color = colors.textMuted,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                calendar.cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            if (day == null) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                CalendarDayCell(
                                    day = day,
                                    today = today,
                                    selected = uiState.selectedDate == day.date,
                                    onClick = { viewModel.selectDate(day.date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CalendarLegend(colors.accent, "Current", Modifier.weight(1f))
                    CalendarLegend(colors.secondaryAccent, "Earlier", Modifier.weight(1f))
                    CalendarLegend(colors.achievementGold, "Reset mark", Modifier.weight(1f))
                }
            }
        }

        item {
            AnimatedVisibility(
                visible = selectedDate != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                if (selectedDate != null) {
                    SelectedDayCard(
                        date = selectedDate,
                        attempts = selectedAttempts,
                        relapses = selectedRelapses,
                        now = now,
                        zone = zone,
                    )
                }
            }
        }

        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MomentumEyebrow("Insights")
                    Spacer(Modifier.weight(1f))
                    MomentumTextAction(text = "Achievements", onClick = onViewAchievements)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MomentumStatTile(
                        label = "Longest",
                        value = TimeFormatters.durationCompact(stats.longestStreak),
                        modifier = Modifier.weight(1f),
                    )
                    MomentumStatTile(
                        label = "Chapters",
                        value = stats.totalAttempts.toString(),
                        modifier = Modifier.weight(1f),
                        accent = colors.secondaryAccent,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MomentumStatTile(
                        label = "Recorded time",
                        value = TimeFormatters.durationCompact(stats.totalRecordedStreakTime),
                        modifier = Modifier.weight(1f),
                        accent = colors.achievementGold,
                    )
                    MomentumStatTile(
                        label = "Resets",
                        value = stats.totalRelapses.toString(),
                        modifier = Modifier.weight(1f),
                        accent = colors.achievementViolet,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Time between chapters is not counted as streak time. Nothing is estimated or filled in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MomentumEyebrow("Chapters")
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${history.attempts.size} recorded",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }

        if (history.attempts.isEmpty()) {
            item {
                MomentumEmptyState(
                    icon = Icons.Outlined.History,
                    title = "The first page is blank",
                    message = "When you begin a chapter, its dates and duration will live here. Nothing about your past will be invented.",
                )
            }
        } else {
            items(history.sortedAttempts(), key = { it.id }) { attempt ->
                ChapterCard(
                    attempt = attempt,
                    relapse = history.relapseFor(attempt.id),
                    now = now,
                    zone = zone,
                )
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun CalendarDayCell(
    day: JourneyDay,
    today: LocalDate,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    val isFuture = day.date.isAfter(today)
    val shape = RoundedCornerShape(11.dp)
    val background = when {
        selected -> colors.accent.copy(alpha = 0.18f)
        day.isInActiveAttempt -> colors.accent.copy(alpha = 0.075f)
        day.isInPastAttempt -> colors.surfaceElevated.copy(alpha = 0.42f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(shape)
            .background(background)
            .then(
                if (day.isToday) Modifier.border(1.dp, colors.accent.copy(alpha = 0.7f), shape)
                else if (selected) Modifier.border(1.dp, colors.accent.copy(alpha = 0.5f), shape)
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (day.isToday || day.isInActiveAttempt) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 12.5.sp,
                ),
                color = when {
                    isFuture -> colors.textMuted.copy(alpha = 0.35f)
                    day.isInActiveAttempt || day.isInPastAttempt -> colors.textPrimary
                    else -> colors.textMuted
                },
            )
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (day.isInRecordedAttempt) {
                    Box(
                        Modifier
                            .size(3.dp)
                            .background(
                                if (day.isInActiveAttempt) colors.accent else colors.secondaryAccent.copy(alpha = 0.7f),
                                CircleShape,
                            )
                    )
                }
                if (day.hasRelapse) {
                    Box(
                        Modifier
                            .size(3.dp)
                            .background(colors.achievementGold, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(color: Color, label: String, modifier: Modifier = Modifier) {
    val colors = LocalMomentumColors.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = colors.textMuted)
    }
}

@Composable
private fun SelectedDayCard(
    date: LocalDate,
    attempts: List<StreakAttempt>,
    relapses: List<RelapseEvent>,
    now: Instant,
    zone: ZoneId,
) {
    val colors = LocalMomentumColors.current
    MomentumCard(contentPadding = PaddingValues(18.dp)) {
        MomentumEyebrow("Selected day")
        Spacer(Modifier.height(5.dp))
        Text(
            TimeFormatters.fullDate(date),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))
        if (attempts.isEmpty() && relapses.isEmpty()) {
            Text(
                "No chapter was recorded on this day. Gaps are part of the record too.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        } else {
            attempts.forEach { attempt ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = if (attempt.isActive) colors.accent else colors.secondaryAccent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (attempt.isActive) "Current chapter" else "Chapter",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        TimeFormatters.durationCompact(attempt.duration(now)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            relapses.forEach { event ->
                Text(
                    text = buildString {
                        append("Reset recorded at ")
                        append(
                            TimeFormatters.clockTime(
                                event.occurredAt,
                                zone,
                                com.momentum.app.core.time.ClockDisplayStyle(
                                    com.momentum.app.domain.model.ClockFormat.H24
                                ),
                            )
                        )
                        if (!event.note.isNullOrBlank()) {
                            append("\n“${event.note}”")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.achievementGold,
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    attempt: StreakAttempt,
    relapse: RelapseEvent?,
    now: Instant,
    zone: ZoneId,
) {
    val colors = LocalMomentumColors.current
    MomentumCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (attempt.isActive) colors.accent.copy(alpha = 0.12f)
                        else colors.surfaceHighest.copy(alpha = 0.55f)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = if (attempt.isActive) colors.accent else colors.textMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (attempt.isActive) "Active chapter" else "Chapter",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = "${TimeFormatters.date(attempt.startedAt, attempt.startZone)} · " +
                        TimeFormatters.clockTime(
                            attempt.startedAt,
                            attempt.startZone,
                            com.momentum.app.core.time.ClockDisplayStyle(
                                com.momentum.app.domain.model.ClockFormat.H24
                            ),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TimeFormatters.durationCompact(attempt.duration(now)),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (attempt.isActive) colors.accent else colors.textPrimary,
                )
                if (attempt.isActive) {
                    Text(
                        "running",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.8.sp),
                        color = colors.accent,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = buildString {
                append("Started in ${attempt.startTimezone}")
                attempt.endedAt?.let { ended ->
                    val reason = if (attempt.endReason == EndReason.RELAPSE) "reset" else "closed"
                    append(" · ended ")
                    append(TimeFormatters.date(ended, zone))
                    append(" (")
                    append(reason)
                    append(")")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
        if (!relapse?.note.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceHighest.copy(alpha = 0.45f))
                    .padding(12.dp),
            ) {
                Text(
                    text = "“${relapse.note}”",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}
