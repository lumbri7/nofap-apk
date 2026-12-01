package com.momentum.app.feature.achievements

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.core.design.AchievementBadge
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.LockedBadgeOverlay
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.ProgressBar
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.AchievementCatalog
import com.momentum.app.domain.model.AchievementCategory
import com.momentum.app.domain.model.AchievementDefinition
import com.momentum.app.domain.model.AchievementRecord
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.usecase.AchievementEngine
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun AchievementsScreen(
    history: StreakHistory,
    now: Instant,
    zone: ZoneId,
) {
    val viewModel: AchievementsViewModel = viewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current
    val evaluation = remember(history, now.epochSecond / 30) {
        AchievementEngine.evaluate(history, now)
    }
    val displayed = remember(evaluation.records, uiState.filter) {
        if (uiState.filter == null) evaluation.records
        else evaluation.records.filter { it.definition.category == uiState.filter }
    }
    val selectedRecord = evaluation.records.firstOrNull {
        it.definition.id == uiState.selectedAchievementId
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screen.achievements"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = "Achievements",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Milestones drawn from real elapsed time — daily, calendar monthly, and yearly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            MomentumCard(accentGlow = true, contentPadding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(colors.achievementGold.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.EmojiEvents,
                            contentDescription = null,
                            tint = colors.achievementGold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${evaluation.unlockedCount} of ${AchievementCatalog.all.size}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "milestones earned across every chapter",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Text(
                        text = "${(evaluation.unlockedCount * 100) / AchievementCatalog.all.size}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.achievementGold,
                    )
                }
                Spacer(Modifier.height(14.dp))
                ProgressBar(
                    progress = evaluation.unlockedCount.toFloat() / AchievementCatalog.all.size,
                    color = colors.achievementGold,
                )
                val next = evaluation.nextMilestone
                if (next != null) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Next: ${next.definition.name} · ${TimeFormatters.remainingNarrative(next.remaining)} remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AchievementFilterChip(
                    label = "All",
                    selected = uiState.filter == null,
                    onClick = { viewModel.setFilter(null) },
                )
                AchievementCategory.entries.forEach { category ->
                    AchievementFilterChip(
                        label = category.label,
                        selected = uiState.filter == category,
                        onClick = { viewModel.setFilter(category) },
                    )
                }
            }
        }

        items(displayed, key = { it.definition.id }) { record ->
            AchievementGridCard(
                record = record,
                onClick = { viewModel.selectAchievement(record.definition.id) },
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Daily milestones use 24-hour periods. Monthly and yearly milestones follow the calendar in the timezone where each chapter began, including leap days and month-end dates.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
    }

    if (selectedRecord != null) {
        AchievementDetailDialog(
            record = selectedRecord,
            now = now,
            zone = zone,
            onDismiss = { viewModel.selectAchievement(null) },
        )
    }
}

@Composable
private fun AchievementFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surfaceElevated.copy(alpha = 0.65f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("achievements.filter.${label.lowercase()}"),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onAccent else colors.textSecondary,
        )
    }
}

@Composable
private fun AchievementGridCard(
    record: AchievementRecord,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val unlocked = record.isUnlocked
    MomentumCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("achievement.${record.definition.id}"),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AchievementBadge(
                definition = record.definition,
                unlocked = unlocked,
                progress = record.progress,
                modifier = Modifier.size(88.dp),
            )
            if (!unlocked) {
                LockedBadgeOverlay(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 1.dp, end = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = record.definition.name,
            style = MaterialTheme.typography.titleSmall,
            color = if (unlocked) colors.textPrimary else colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 2,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = record.definition.category.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.1.sp),
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        if (unlocked) {
            Text(
                text = "Earned",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = colors.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            ProgressBar(
                progress = record.progress,
                modifier = Modifier.fillMaxWidth(),
                height = 4.dp,
                color = colors.textMuted.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${(record.progress * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AchievementDetailDialog(
    record: AchievementRecord,
    now: Instant,
    zone: ZoneId,
    onDismiss: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val locale = Locale.getDefault()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MomentumEyebrow(record.definition.category.label)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.textSecondary,
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AchievementBadge(
                        definition = record.definition,
                        unlocked = record.isUnlocked,
                        progress = record.progress,
                        modifier = Modifier.size(136.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = record.definition.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = record.definition.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                DetailRow("Condition", record.definition.condition)
                Spacer(Modifier.height(8.dp))
                DetailRow(
                    "Status",
                    if (record.isUnlocked) "Earned in ${record.wins.size} ${if (record.wins.size == 1) "chapter" else "chapters"}"
                    else "In progress",
                )
                if (record.isUnlocked) {
                    val latest = record.mostRecentWin
                    if (latest != null) {
                        Spacer(Modifier.height(8.dp))
                        DetailRow(
                            "First earned",
                            "${TimeFormatters.date(record.wins.minOf { it.unlockedAt }, zone)} · ${record.wins.minOf { it.unlockedAt }.atZone(zone).year}",
                        )
                        Spacer(Modifier.height(8.dp))
                        DetailRow(
                            "Most recent",
                            TimeFormatters.dateTime(
                                latest.unlockedAt,
                                zone,
                                com.momentum.app.core.time.ClockDisplayStyle(
                                    com.momentum.app.domain.model.ClockFormat.H24,
                                    locale,
                                ),
                            ),
                        )
                        Spacer(Modifier.height(8.dp))
                        DetailRow("Original timezone", latest.attemptTimezone)
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    ProgressBar(progress = record.progress)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = record.remaining?.let {
                            "${TimeFormatters.remainingNarrative(it)} remaining in the current chapter"
                        } ?: "Begin a chapter to make progress here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accent.copy(alpha = 0.10f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Close",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = LocalMomentumColors.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.width(112.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}
