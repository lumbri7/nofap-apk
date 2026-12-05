package com.momentum.app.feature.profile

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
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentum.app.BuildConfig
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumAvatar
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumErrorNotice
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPill
import com.momentum.app.core.design.MomentumStatTile
import com.momentum.app.core.design.MomentumTextField
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.MilestoneCatalog
import com.momentum.app.domain.usecase.MilestoneEngine
import com.momentum.app.domain.usecase.StreakStatsCalculator
import com.momentum.app.feature.app.AppUiState
import com.momentum.app.feature.app.AppViewModel
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProfileScreen(
    state: AppUiState,
    now: Instant,
    app: AppViewModel,
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAchievements: () -> Unit,
    onRelapse: () -> Unit,
    onStartNew: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val profile = state.profile
    val stats = remember(state.history, now.minusSeconds(now.epochSecond % 30)) {
        StreakStatsCalculator.calculate(state.history, now)
    }
    val achievements = remember(state.history, state.milestoneUnlocks, now.minusSeconds(now.epochSecond % 30)) {
        MilestoneEngine.achievedCount(state.history, now, state.milestoneUnlocks)
    }
    var showEditName by remember { mutableStateOf(false) }
    var showSignOut by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screen.profile"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
            )
        }

        item {
            MomentumCard(accentGlow = true, contentPadding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MomentumAvatar(name = profile?.displayName ?: "M", size = 68.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile?.displayName ?: "Friend",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.textPrimary,
                            )
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { showEditName = true },
                                modifier = Modifier.size(32.dp).testTag("profile.edit-name"),
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit display name",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = profile?.email ?: "No email on this account",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MomentumPill(
                                text = if (state.isDemo) "Demo account" else "Private account",
                                color = if (state.isDemo) colors.secondaryAccent else colors.accent,
                                icon = if (state.isDemo) Icons.Outlined.Science else Icons.Outlined.Shield,
                            )
                            profile?.createdAt?.let {
                                MomentumPill(
                                    text = "Since ${DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()).format(it.atZone(profile.zoneId))}",
                                    color = colors.textMuted,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileMiniStat(
                        value = TimeFormatters.durationCompact(stats.longestStreak),
                        label = "longest",
                        modifier = Modifier.weight(1f),
                    )
                    ProfileMiniStat(
                        value = TimeFormatters.durationCompact(stats.totalRecordedStreakTime),
                        label = "recorded",
                        modifier = Modifier.weight(1f),
                    )
                    ProfileMiniStat(
                        value = "$achievements / ${MilestoneCatalog.all.size}",
                        label = "ranks",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Column {
                MomentumEyebrow("Your space")
                Spacer(Modifier.height(8.dp))
                MomentumCard(contentPadding = PaddingValues(0.dp)) {
                    ProfileRow(
                        icon = Icons.Outlined.Tune,
                        title = "Settings",
                        caption = "Appearance, clock precision, timezone, export",
                        onClick = onOpenSettings,
                        testTag = "profile.settings",
                    )
                    RowDivider()
                    ProfileRow(
                        icon = Icons.Outlined.Shield,
                        title = "Privacy & data",
                        caption = "What is stored, where it lives, and your controls",
                        onClick = onOpenPrivacy,
                        testTag = "profile.privacy",
                    )
                    RowDivider()
                    ProfileRow(
                        icon = Icons.Outlined.History,
                        title = "Timezone",
                        caption = "${profile?.timezone ?: "Device timezone"} · saved chapters keep their origin",
                        onClick = onOpenSettings,
                    )
                }
            }
        }

        item {
            Column {
                MomentumEyebrow("Support")
                Spacer(Modifier.height(8.dp))
                MomentumCard(contentPadding = PaddingValues(0.dp)) {
                    if (state.activeAttempt != null) {
                        ProfileRow(
                            icon = Icons.Rounded.RestartAlt,
                            title = "I need to reset",
                            caption = "End this chapter honestly. Nothing is erased.",
                            onClick = onRelapse,
                            tint = colors.achievementGold,
                            testTag = "profile.reset",
                        )
                    } else {
                        ProfileRow(
                            icon = Icons.Outlined.Timer,
                            title = "Begin a new chapter",
                            caption = "Start again when you are ready. No countdown.",
                            onClick = onStartNew,
                            tint = colors.accent,
                            testTag = "profile.start",
                        )
                    }
                    RowDivider()
                    ProfileRow(
                        icon = Icons.Outlined.EmojiEvents,
                        title = "Rank progression",
                        caption = "$achievements of ${MilestoneCatalog.all.size} ranks earned across ${stats.totalAttempts} chapters",
                        onClick = onOpenAchievements,
                        tint = colors.achievementViolet,
                    )
                }
            }
        }

        item {
            Column {
                MomentumEyebrow("Account")
                Spacer(Modifier.height(8.dp))
                MomentumCard(contentPadding = PaddingValues(0.dp)) {
                    ProfileRow(
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        title = "Sign out",
                        caption = if (state.isDemo) "Leave demo mode and clear temporary data" else "Your history stays safe on the server",
                        onClick = { showSignOut = true },
                        testTag = "profile.signout",
                    )
                    RowDivider()
                    ProfileRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "Delete account",
                        caption = if (state.cloudConfigured) {
                            "Permanently remove your account and all history"
                        } else {
                            "Unavailable — cloud sync is not configured"
                        },
                        onClick = { showDelete = true },
                        tint = if (state.cloudConfigured) colors.error else colors.textMuted,
                        enabled = true,
                        testTag = "profile.delete",
                    )
                }
            }
        }

        if (!state.cloudConfigured && !state.isDemo) {
            item {
                MomentumNotice(
                    title = "Cloud sync is not configured",
                    message = "No Supabase credentials are present in this build. Account deletion and multi-device sync are intentionally unavailable rather than simulated.",
                    tone = colors.warning,
                    icon = Icons.Outlined.CloudOff,
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "MOMENTUM ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "One moment at a time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showEditName) {
        EditNameDialog(
            initial = profile?.displayName.orEmpty(),
            onDismiss = { showEditName = false },
            onSave = { name, finish ->
                app.updateDisplayName(name) { result ->
                    if (result is Outcome.Success) {
                        showEditName = false
                        finish(null)
                    } else if (result is Outcome.Failure) {
                        finish(result.error.message)
                    }
                }
            },
        )
    }

    if (showSignOut) {
        AlertDialog(
            onDismissRequest = { showSignOut = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (state.isDemo) "Leave demo mode?" else "Sign out?") },
            text = {
                Text(
                    if (state.isDemo) {
                        "Temporary demo data will be cleared. Nothing was uploaded, so there is nothing to keep in the cloud."
                    } else {
                        "You can sign back in any time. Your chapters and notes stay safe in your private account."
                    },
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOut = false
                    onSignOut()
                }) { Text(if (state.isDemo) "Leave demo" else "Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOut = false }) { Text("Stay") }
            },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { if (!deleteBusy) showDelete = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = colors.error)
            },
            title = { Text("Delete your account?") },
            text = {
                Column {
                    Text(
                        if (!state.cloudConfigured) {
                            "Account deletion requires a configured Supabase project and its deployed delete-account function. This build has no cloud credentials, so there is no server-side account to delete. Nothing was simulated."
                        } else {
                            "This permanently removes your account, every chapter, and every note from the server. It cannot be undone. Consider exporting your data first."
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    MomentumErrorNotice(deleteError)
                    if (deleteBusy) {
                        Spacer(Modifier.height(10.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.error,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            },
            confirmButton = {
                if (state.cloudConfigured) {
                    TextButton(
                        enabled = !deleteBusy,
                        onClick = {
                            deleteBusy = true
                            deleteError = null
                            app.deleteAccount { result ->
                                deleteBusy = false
                                when (result) {
                                    is Outcome.Success -> showDelete = false
                                    is Outcome.Failure -> deleteError = result.error.message
                                }
                            }
                        },
                    ) {
                        Text("Delete permanently", color = colors.error)
                    }
                } else {
                    TextButton(onClick = { showDelete = false }) { Text("Close") }
                }
            },
            dismissButton = {
                if (state.cloudConfigured) {
                    TextButton(onClick = { showDelete = false }) { Text("Keep my account") }
                }
            },
        )
    }
}

@Composable
private fun ProfileMiniStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surfaceHighest.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.8.sp),
            color = colors.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun RowDivider() {
    val colors = LocalMomentumColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 58.dp)
            .height(1.dp)
            .background(colors.outlineSoft.copy(alpha = 0.7f))
    )
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalMomentumColors.current.textSecondary,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) colors.textPrimary else colors.textMuted,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = colors.textMuted,
            )
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun EditNameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String, (String?) -> Unit) -> Unit,
) {
    val colors = LocalMomentumColors.current
    var name by remember { mutableStateOf(initial) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colors.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Display name") },
        text = {
            Column {
                Text(
                    "This appears only in your own account and on your profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                MomentumTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(50)
                        error = null
                    },
                    label = "Display name",
                    enabled = !busy,
                    isError = error != null,
                    supportingText = error,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && name.isNotBlank(),
                onClick = {
                    busy = true
                    onSave(name) { message ->
                        busy = false
                        error = message
                    }
                },
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        },
    )
}
