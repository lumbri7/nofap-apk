package com.momentum.app.feature.achievements

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.LockedBadgeOverlay
import com.momentum.app.core.design.MilestoneBadge
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumPill
import com.momentum.app.core.design.ProgressBar
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.model.MilestonePreview
import com.momentum.app.domain.model.MilestoneRecord
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.usecase.MilestoneEngine
import java.time.Instant
import java.time.ZoneId

@Composable
fun AchievementsScreen(
    history: StreakHistory,
    now: Instant,
    zone: ZoneId,
    unlocks: List<MilestoneUnlock> = emptyList(),
    previewEnabled: Boolean = false,
    onPreviewMilestone: (MilestonePreview) -> Unit = {},
) {
    val viewModel: AchievementsViewModel = viewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current
    val evaluation = remember(history, unlocks, now) {
        MilestoneEngine.evaluate(history, now, unlocks)
    }
    val currentRank = evaluation.currentRank
    val selectedRecord = evaluation.records.firstOrNull {
        it.definition.id == uiState.selectedMilestoneId
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screen.achievements"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Achievements",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Ten ranks, earned only from completed days in a chapter. One day is exactly 24 hours.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        item {
            RankSummaryCard(
                unlockedCount = evaluation.unlockedCount,
                totalCount = MilestoneCatalog.all.size,
            )
        }

        if (currentRank.hasActiveChapter) {
            item {
                CurrentRankCard(
                    rank = currentRank,
                    modifier = Modifier.testTag("achievements.current-rank"),
                )
            }
        } else if (evaluation.unlockedCount == 0) {
            item {
                EmptyRankCard(modifier = Modifier.testTag("achievements.empty"))
            }
        }

        if (previewEnabled) {
            item {
                MilestonePreviewPanel(onPreviewMilestone = onPreviewMilestone)
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            MomentumEyebrow("Rank progression")
        }

        items(evaluation.records, key = { it.definition.id }) { record ->
            MilestoneCard(
                record = record,
                zone = zone,
                onClick = { viewModel.selectMilestone(record.definition.id) },
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Ranks belong to the chapter that earned them. A reset starts a new chapter at zero, but every unlock already earned stays in your history forever.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
    }

    if (selectedRecord != null) {
        MilestoneDetailDialog(
            record = selectedRecord,
            zone = zone,
            onDismiss = { viewModel.selectMilestone(null) },
        )
    }
}

@Composable
private fun RankSummaryCard(
    unlockedCount: Int,
    totalCount: Int,
) {
    val colors = LocalMomentumColors.current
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
                    text = "$unlockedCount of $totalCount",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("achievements.summary"),
                )
                Text(
                    text = "ranks earned across every chapter",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Text(
                text = "${(unlockedCount * 100) / totalCount}%",
                style = MaterialTheme.typography.titleLarge,
                color = colors.achievementGold,
            )
        }
        Spacer(Modifier.height(14.dp))
        ProgressBar(
            progress = unlockedCount.toFloat() / totalCount.toFloat(),
            color = colors.achievementGold,
        )
    }
}

@Composable
private fun CurrentRankCard(
    rank: com.momentum.app.domain.model.CurrentRank,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    val definition = rank.definition
    val accent = definition?.let { Color(it.accentArgb) } ?: colors.accent
    val next = rank.nextMilestone
    MomentumCard(
        modifier = modifier,
        accentGlow = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val badgeDefinition = definition ?: MilestoneCatalog.all.first()
            MilestoneBadge(
                definition = badgeDefinition,
                unlocked = definition != null,
                progress = rank.progress,
                modifier = Modifier.size(66.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                MomentumEyebrow("Current rank", color = accent)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = definition?.displayName ?: "First rank ahead",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("achievements.rank-name"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        definition == null -> "LEVEL 1 unlocks after 1 completed day."
                        rank.isFinal -> "${rank.completedDays} completed days · highest rank reached"
                        else -> "${rank.completedDays} completed days · ${next?.displayName} in ${rank.remainingWholeDays} ${if (rank.remainingWholeDays == 1L) "day" else "days"}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        ProgressBar(progress = rank.progress, color = accent)
    }
}

@Composable
private fun EmptyRankCard(modifier: Modifier = Modifier) {
    val colors = LocalMomentumColors.current
    MomentumCard(modifier = modifier, contentPadding = PaddingValues(20.dp)) {
        MilestoneBadge(
            definition = MilestoneCatalog.all.first(),
            unlocked = false,
            progress = 0f,
            modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Your first rank is one completed day away.",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Begin a chapter and the first 24 hours will start the climb. No rank is invented before the time is real.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun MilestonePreviewPanel(
    onPreviewMilestone: (MilestonePreview) -> Unit,
) {
    val colors = LocalMomentumColors.current
    MomentumCard(
        modifier = Modifier.testTag("achievements.preview-panel"),
        contentPadding = PaddingValues(16.dp),
    ) {
        MomentumEyebrow("Demo preview · debug only", color = colors.secondaryAccent)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Jump the temporary demo world to any rank state. Production history is never modified.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MilestonePreview.entries.forEach { preview ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceHighest.copy(alpha = 0.7f))
                        .clickable { onPreviewMilestone(preview) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("achievement.preview.${preview.name.lowercase()}"),
                ) {
                    Text(
                        text = preview.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestoneCard(
    record: MilestoneRecord,
    zone: ZoneId,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val definition = record.definition
    val accent = Color(definition.accentArgb)
    val unlocked = record.isUnlocked
    val current = record.isCurrentRank
    MomentumCard(
        onClick = onClick,
        accentGlow = current,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .testTag("achievement.${definition.id}")
            .then(
                if (current) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = accent.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(24.dp),
                    )
                } else {
                    Modifier
                }
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                MilestoneBadge(
                    definition = definition,
                    unlocked = unlocked,
                    progress = record.progress,
                    modifier = Modifier.size(82.dp),
                )
                if (!unlocked) {
                    LockedBadgeOverlay(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 1.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = definition.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (unlocked) colors.textPrimary else colors.textSecondary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (current) {
                        Spacer(Modifier.width(6.dp))
                        MomentumPill(text = "Current", color = accent)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = definition.condition,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(6.dp))
                when {
                    unlocked -> {
                        val first = record.firstUnlockedAt
                        Text(
                            text = if (first != null) {
                                "Earned ${TimeFormatters.date(first, zone)}"
                            } else {
                                "Earned"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = accent,
                        )
                        if (record.isUnlockedInCurrentAttempt && !current) {
                            Text(
                                text = "Also earned in this chapter",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = colors.textMuted,
                            )
                        }
                    }

                    record.progress > 0f -> {
                        ProgressBar(
                            progress = record.progress,
                            modifier = Modifier.fillMaxWidth(),
                            height = 4.dp,
                            color = colors.textMuted.copy(alpha = 0.7f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${(record.progress * 100).toInt()}% through this chapter",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = colors.textMuted,
                        )
                    }

                    else -> Text(
                        text = "Locked",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestoneDetailDialog(
    record: MilestoneRecord,
    zone: ZoneId,
    onDismiss: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val definition = record.definition
    val accent = Color(definition.accentArgb)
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
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MomentumEyebrow("Rank ${definition.order} of ${MilestoneCatalog.all.size}")
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.textSecondary,
                        )
                    }
                }
                MilestoneBadge(
                    definition = definition,
                    unlocked = record.isUnlocked,
                    progress = record.progress,
                    modifier = Modifier.size(136.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = definition.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = definition.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                DetailRow("Requirement", definition.condition)
                Spacer(Modifier.height(8.dp))
                DetailRow(
                    "Status",
                    when {
                        record.isCurrentRank -> "Current rank"
                        record.isUnlockedInCurrentAttempt -> "Earned in this chapter"
                        record.isUnlocked -> "Earned in a previous chapter"
                        else -> "Locked"
                    },
                )
                if (record.isUnlocked) {
                    record.firstUnlockedAt?.let { first ->
                        Spacer(Modifier.height(8.dp))
                        DetailRow("First earned", TimeFormatters.date(first, zone))
                    }
                    record.mostRecentWin?.let { win ->
                        Spacer(Modifier.height(8.dp))
                        DetailRow("Most recent", TimeFormatters.date(win.unlockedAt, zone))
                        Spacer(Modifier.height(8.dp))
                        DetailRow("Original timezone", win.attemptTimezone)
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    ProgressBar(progress = record.progress, modifier = Modifier.fillMaxWidth(), color = accent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = record.remaining?.let {
                            "${TimeFormatters.remainingNarrative(it)} remaining in the current chapter"
                        } ?: "Begin a chapter to make progress here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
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
