package com.momentum.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackTopBar
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPill
import com.momentum.app.core.design.MomentumSecondaryButton
import com.momentum.app.core.design.MomentumSuccessNotice
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.core.design.SyncStatusChip
import com.momentum.app.core.design.momentumColors
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.domain.model.AccentTheme
import com.momentum.app.domain.model.ClockFormat
import com.momentum.app.domain.model.ThemeMode
import com.momentum.app.domain.repository.ExportFormat
import com.momentum.app.feature.app.AppUiState
import com.momentum.app.feature.app.AppViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun SettingsScreen(
    state: AppUiState,
    app: AppViewModel,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val settings = state.settings
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    val zone = state.profile?.zoneId ?: ZoneId.systemDefault()

    fun handleExport(result: Outcome<Unit>, format: ExportFormat) {
        when (result) {
            is Outcome.Success -> {
                exportFailed = false
                exportMessage = "Your ${format.name.lowercase()} export is ready in the location you chose."
            }

            is Outcome.Failure -> {
                exportFailed = true
                exportMessage = result.error.message
            }
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            app.exportWithResult(ExportFormat.JSON, uri) { result -> handleExport(result, ExportFormat.JSON) }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            app.exportWithResult(ExportFormat.CSV, uri) { result -> handleExport(result, ExportFormat.CSV) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .testTag("screen.settings"),
    ) {
        MomentumBackTopBar(title = "Settings", onBack = onBack)
        Spacer(Modifier.height(4.dp))

        SettingsSection(title = "Appearance") {
            MomentumCard(contentPadding = PaddingValues(18.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                SegmentedOptions(
                    options = listOf("Dark", "Light", "System"),
                    selectedIndex = when (settings.themeMode) {
                        ThemeMode.DARK -> 0
                        ThemeMode.LIGHT -> 1
                        ThemeMode.SYSTEM -> 2
                    },
                    onSelect = { index ->
                        app.updateSettings {
                            it.copy(
                                themeMode = when (index) {
                                    0 -> ThemeMode.DARK
                                    1 -> ThemeMode.LIGHT
                                    else -> ThemeMode.SYSTEM
                                }
                            )
                        }
                    },
                )
                Spacer(Modifier.height(18.dp))
                Text("Accent", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccentTheme.entries.forEach { accent ->
                        val accentColors = momentumColors(dark = colors.isDark, accentTheme = accent)
                        AccentSwatch(
                            label = accent.label,
                            primary = accentColors.accent,
                            secondary = accentColors.secondaryAccent,
                            selected = settings.accentTheme == accent,
                            onClick = {
                                app.updateSettings { it.copy(accentTheme = accent) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Accent themes recolor controls, badges, and timer highlights. Dark remains the default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }

        SettingsSection(title = "Timer & feel") {
            MomentumCard(contentPadding = PaddingValues(18.dp)) {
                Text("Clock format", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                SegmentedOptions(
                    options = listOf("24-hour", "12-hour"),
                    selectedIndex = if (settings.clockFormat == ClockFormat.H24) 0 else 1,
                    onSelect = { index ->
                        app.updateSettings {
                            it.copy(clockFormat = if (index == 0) ClockFormat.H24 else ClockFormat.H12)
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "Millisecond precision",
                    caption = "Update the live display about ten times a second. The stored timestamp is always the source of truth.",
                    checked = settings.showMilliseconds,
                    onCheckedChange = { enabled ->
                        app.updateSettings { it.copy(showMilliseconds = enabled) }
                    },
                )
                SettingSwitchRow(
                    title = "Haptics",
                    caption = "A light touch when you confirm an action.",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { enabled ->
                        app.updateSettings { it.copy(hapticsEnabled = enabled) }
                    },
                )
            }
        }

        SettingsSection(title = "Time & timezone") {
            MomentumCard(contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Watch, null, tint = colors.secondaryAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            TimeFormatters.timezoneLabel(zone),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            "Current profile timezone",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                MomentumSecondaryButton(
                    text = "Use this device’s timezone",
                    onClick = { app.updateTimezone(ZoneId.systemDefault()) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "A timezone is saved with every new chapter. Changing it now does not rewrite old chapters — those keep the timezone where they began.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Cloud time",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    SyncStatusChip(
                        source = state.timeSync.source,
                        isSynchronized = state.timeSync.isSynchronized,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        state.isDemo -> "Demo mode uses this device’s clock. No cloud time is requested."
                        state.timeSync.isSynchronized -> "The live timer is anchored to the last trusted server sample and advances monotonically. It re-syncs on launch and resume."
                        state.cloudConfigured -> "Server time is unavailable right now. The timer falls back to the device clock, with no invented sync."
                        else -> "Cloud sync is not configured. The timer runs honestly from this device’s clock."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                state.timeSync.lastSyncedAtMillis?.let { millis ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Last sync ${TimeFormatters.dateTime(Instant.ofEpochMilli(millis), zone, com.momentum.app.core.time.ClockDisplayStyle(settings.clockFormat))}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = colors.textMuted,
                    )
                }
                if (!state.isDemo) {
                    Spacer(Modifier.height(12.dp))
                    MomentumTextAction(
                        text = if (state.syncingTime) "Syncing…" else "Sync now",
                        onClick = { if (!state.syncingTime) app.syncTime() },
                    )
                }
            }
        }

        SettingsSection(title = "Data & export") {
            MomentumCard(contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FileDownload, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Take your record with you",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            "Created with Android’s document picker. Nothing is uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MomentumSecondaryButton(
                        text = "Export JSON",
                        onClick = { jsonLauncher.launch(app.exportFileName(ExportFormat.JSON)) },
                        modifier = Modifier.weight(1f).testTag("settings.export-json"),
                    )
                    MomentumSecondaryButton(
                        text = "Export CSV",
                        onClick = { csvLauncher.launch(app.exportFileName(ExportFormat.CSV)) },
                        modifier = Modifier.weight(1f).testTag("settings.export-csv"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (exportFailed) {
                    MomentumNotice(
                        title = null,
                        message = exportMessage.orEmpty(),
                        tone = colors.error,
                        icon = Icons.Outlined.Info,
                    )
                } else {
                    MomentumSuccessNotice(exportMessage)
                }
                Spacer(Modifier.height(8.dp))
                MomentumTextAction(
                    text = "Privacy & data controls",
                    onClick = onOpenPrivacy,
                    modifier = Modifier.testTag("settings.privacy"),
                )
            }
        }

        SettingsSection(title = "Account") {
            MomentumCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    state.profile?.email ?: "No email on this account",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (state.isDemo) "Temporary demo account · not synced" else "Private account · row-level security",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                if (!state.cloudConfigured && !state.isDemo) {
                    Spacer(Modifier.height(10.dp))
                    MomentumPill(
                        text = "Cloud sync unconfigured",
                        color = colors.warning,
                        icon = Icons.Outlined.CloudOff,
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        MomentumEyebrow(title)
        Spacer(Modifier.height(8.dp))
        content()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SegmentedOptions(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.62f))
            .padding(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (index == selectedIndex) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index == selectedIndex) colors.accent else colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun AccentSwatch(
    label: String,
    primary: Color,
    secondary: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(primary, secondary)))
                .then(
                    if (selected) Modifier.border(2.dp, colors.textPrimary, CircleShape) else Modifier
                ),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 0.4.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) colors.textPrimary else colors.textMuted,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    caption: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(caption, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = colors.textMuted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textMuted,
                uncheckedTrackColor = colors.surfaceHighest,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}
