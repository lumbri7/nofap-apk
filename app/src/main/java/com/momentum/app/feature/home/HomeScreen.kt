package com.momentum.app.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.LocalReduceMotion
import com.momentum.app.core.design.LiveStreakTimer
import com.momentum.app.core.design.MilestoneBadge
import com.momentum.app.core.design.MomentumAvatar
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumPrimaryButton
import com.momentum.app.core.design.MomentumSecondaryButton
import com.momentum.app.core.design.MomentumStatTile
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.core.design.ProgressBar
import com.momentum.app.core.design.PulsingLiveDot
import com.momentum.app.core.design.SyncStatusChip
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.usecase.MilestoneEngine
import com.momentum.app.domain.usecase.StreakStatsCalculator
import com.momentum.app.feature.app.AppUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    state: AppUiState,
    now: Instant,
    onRelapse: () -> Unit,
    onStartNew: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val profile = state.profile
    val zone = profile?.zoneId ?: ZoneId.systemDefault()
    val active = state.activeAttempt
    val stats = remember(state.history, now) {
        StreakStatsCalculator.calculate(state.history, now)
    }
    val evaluation = remember(state.history, state.milestoneUnlocks, now) {
        MilestoneEngine.evaluate(state.history, now, state.milestoneUnlocks)
    }
    val currentRank = evaluation.currentRank
    val nextRank = currentRank.nextMilestone
    val greeting = greetingFor(profile)
    val dailyNote = remember(now.atZone(zone).dayOfYear) { dailyNotes[now.atZone(zone).dayOfYear % dailyNotes.size] }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screen.home"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
                            .format(now.atZone(zone)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                MomentumAvatar(
                    name = profile?.displayName ?: "M",
                    size = 44.dp,
                    modifier = Modifier.clickable(onClick = onOpenProfile),
                )
            }
        }

        if (state.isOffline) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.warning.copy(alpha = 0.09f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Info, null, tint = colors.warning, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.isDemo) {
                            "Demo clock — data is temporary and never synced."
                        } else {
                            "Showing saved history. The live timer continues from the original timestamp; cloud time is unavailable."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        if (active != null) {
            item {
                MomentumCard(accentGlow = true, contentPadding = PaddingValues(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MomentumEyebrow("Current chapter")
                        Spacer(Modifier.weight(1f))
                        SyncStatusChip(
                            source = state.timeSync.source,
                            isSynchronized = state.timeSync.isSynchronized,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingLiveDot()
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 1.6.sp,
                            ),
                            color = colors.accent,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LiveStreakTimer(
                        startedAt = active.startedAt,
                        now = now,
                        showMilliseconds = state.settings.showMilliseconds,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Began ${TimeFormatters.date(active.startedAt, zone)} · " +
                            TimeFormatters.clockTime(
                                active.startedAt,
                                active.startZone,
                                com.momentum.app.core.time.ClockDisplayStyle(state.settings.clockFormat),
                            ) +
                            " · ${active.startTimezone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.outlineSoft)
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StreakPill(
                            label = "Today",
                            value = "Still here",
                            tint = colors.accent,
                            modifier = Modifier.weight(1f),
                        )
                        StreakPill(
                            label = "Elapsed",
                            value = TimeFormatters.durationCompact(java.time.Duration.ofMillis(
                                com.momentum.app.core.time.StreakTimerEngine.elapsed(active.startedAt, now).totalMillis
                            )),
                            tint = colors.secondaryAccent,
                            modifier = Modifier.weight(1f),
                        )
                        StreakPill(
                            label = "Rank",
                            value = currentRank.definition?.displayName ?: "Unranked",
                            tint = colors.achievementGold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    MomentumSecondaryButton(
                        text = "I need to reset",
                        onClick = onRelapse,
                        modifier = Modifier.testTag("home.reset"),
                    )
                }
            }

            item {
                val rankDefinition = currentRank.definition ?: MilestoneCatalog.all.first()
                val rankAccent = androidx.compose.ui.graphics.Color(rankDefinition.accentArgb)
                val reduceMotion = LocalReduceMotion.current
                val animatedProgress by animateFloatAsState(
                    targetValue = currentRank.progress,
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 650),
                    label = "homeRankProgress",
                )
                MomentumCard(
                    onClick = onOpenAchievements,
                    accentGlow = true,
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.testTag("home.current-rank"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MilestoneBadge(
                            definition = rankDefinition,
                            unlocked = currentRank.definition != null,
                            progress = currentRank.progress,
                            modifier = Modifier.size(62.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "CURRENT RANK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = rankAccent,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = currentRank.definition?.displayName ?: "First rank ahead",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.testTag("home.rank-name"),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    currentRank.definition == null ->
                                        "LEVEL 1 unlocks after 1 completed day"
                                    currentRank.isFinal ->
                                        "${currentRank.completedDays} completed days · highest rank reached"
                                    else ->
                                        "${currentRank.completedDays} completed days · ${nextRank?.displayName} in ${currentRank.remainingWholeDays} ${if (currentRank.remainingWholeDays == 1L) "day" else "days"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open ranks",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    ProgressBar(progress = animatedProgress, color = rankAccent)
                }
            }
        } else {
            item {
                MomentumCard(accentGlow = true, contentPadding = PaddingValues(22.dp)) {
                    MomentumEyebrow("A new chapter")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "You’re here.\nThat counts.",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (state.history.attempts.isEmpty()) {
                            "No streak is running yet. Begin when you’re ready — not because a counter is shouting at you."
                        } else {
                            "No streak is running right now. Your ${state.history.attempts.size} previous " +
                                "${if (state.history.attempts.size == 1) "chapter is" else "chapters are"} still here, with every note and timestamp."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    MomentumPrimaryButton(
                        text = "Begin a new chapter",
                        onClick = onStartNew,
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        modifier = Modifier.testTag("home.start"),
                    )
                    Spacer(Modifier.height(8.dp))
                    MomentumTextAction(
                        text = "Review your journey",
                        onClick = onOpenJourney,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            Column {
                MomentumEyebrow("The long view")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MomentumStatTile(
                        label = "Longest",
                        value = TimeFormatters.durationCompact(stats.longestStreak),
                        caption = "one chapter",
                        modifier = Modifier.weight(1f),
                    )
                    MomentumStatTile(
                        label = "Chapters",
                        value = stats.totalAttempts.toString(),
                        caption = "${stats.totalRelapses} ${if (stats.totalRelapses == 1) "reset" else "resets"}",
                        modifier = Modifier.weight(1f),
                        accent = colors.secondaryAccent,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MomentumStatTile(
                        label = "Recorded time",
                        value = TimeFormatters.durationCompact(stats.totalRecordedStreakTime),
                        caption = "time lived forward",
                        modifier = Modifier.weight(1f),
                        accent = colors.achievementGold,
                    )
                    MomentumStatTile(
                        label = "Ranks",
                        value = "${evaluation.unlockedCount}",
                        caption = "of ${MilestoneCatalog.all.size}",
                        modifier = Modifier.weight(1f),
                        accent = colors.achievementViolet,
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.surfaceElevated.copy(alpha = 0.8f),
                                colors.surface.copy(alpha = 0.6f),
                            )
                        )
                    )
                    .padding(20.dp),
            ) {
                Column {
                    MomentumEyebrow("A note to carry")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = dailyNote,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                        lineHeight = 27.sp,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Your data stays yours. No ads. No feed. No shame.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun StreakPill(
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceHighest.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.9.sp),
            color = colors.textMuted,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

private fun greetingFor(profile: UserProfile?): String {
    val name = profile?.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "there"
    val hour = java.time.LocalTime.now(profile?.zoneId ?: ZoneId.systemDefault()).hour
    return when (hour) {
        in 0..4 -> "Still awake, $name?"
        in 5..11 -> "Good morning, $name"
        in 12..16 -> "Good afternoon, $name"
        else -> "Good evening, $name"
    }
}

private val dailyNotes = listOf(
    "You don’t have to feel motivated to keep a promise to yourself. You only have to make the next ordinary choice.",
    "A streak is not proof that you are good. It is proof that you kept showing up anyway.",
    "The days you barely notice are doing quiet work. Let them.",
    "You are allowed to be proud of something no one else can see.",
    "Progress is not a straight line. It is a direction you keep choosing.",
    "Discomfort is not a verdict. It is weather, and weather moves.",
    "You don’t need to win the whole future today. Just this next moment.",
)
