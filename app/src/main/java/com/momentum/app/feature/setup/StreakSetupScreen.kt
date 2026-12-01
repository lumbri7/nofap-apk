package com.momentum.app.feature.setup

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.BuildConfig
import com.momentum.app.core.design.DemoModeBanner
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackTopBar
import com.momentum.app.core.design.MomentumErrorNotice
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumLogo
import com.momentum.app.core.design.MomentumMark
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPrimaryButton
import com.momentum.app.core.design.SyncStatusChip
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.ClockFormat
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.usecase.StreakTimeValidation
import com.momentum.app.domain.usecase.StreakTimeValidator
import com.momentum.app.feature.app.AppViewModel
import com.momentum.app.feature.app.simpleViewModelFactory
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun StreakSetupScreen(
    app: AppViewModel,
    container: AppContainer,
    onBack: (() -> Unit)?,
    onStarted: (StreakAttempt) -> Unit,
) {
    val viewModel: StreakSetupViewModel = viewModel(
        factory = simpleViewModelFactory { StreakSetupViewModel(container, app) },
    )
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val appState by app.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val zone = viewModel.zone
    val activeAttempt = appState.activeAttempt

    val now by produceState(initialValue = app.now()) {
        while (true) {
            value = app.now()
            delay(1_000)
        }
    }

    val customInstant: Instant = remember(uiState.customDate, uiState.customTime) {
        uiState.customDate.atTime(uiState.customTime).atZone(zone).toInstant()
    }
    val selectedInstant = if (uiState.useNow) now else customInstant
    val validation = StreakTimeValidator.validateStart(selectedInstant, now)
    val inlineFutureError = (validation as? StreakTimeValidation.Invalid)?.message

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .testTag("screen.setup"),
    ) {
        if (onBack != null) {
            MomentumBackTopBar(title = "", onBack = onBack)
        } else {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MomentumLogo(markSize = 30.dp)
                Spacer(Modifier.weight(1f))
                SyncStatusChip(source = appState.timeSync.source, isSynchronized = appState.timeSync.isSynchronized)
            }
        }

        if (BuildConfig.DEBUG) {
            Spacer(Modifier.height(8.dp))
            DemoModeBanner()
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(22.dp))
            MomentumEyebrow("New chapter")
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Begin where\nyou are.",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 44.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.6).sp,
                ),
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Choose the real moment this chapter begins. The live timer will be calculated from this timestamp — through restarts, reboots, and time zone changes.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(24.dp))

            if (activeAttempt != null) {
                MomentumNotice(
                    title = "A chapter is already running",
                    message = "You already have an active streak. Return to it from Home; MOMENTUM only allows one active chapter at a time.",
                    tone = colors.warning,
                    icon = Icons.Outlined.Info,
                )
                Spacer(Modifier.height(18.dp))
            }

            StartOptions(
                useNow = uiState.useNow,
                onSelectNow = { viewModel.setUseNow(true) },
                onSelectCustom = { viewModel.setUseNow(false) },
            )
            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface.copy(alpha = 0.82f))
                    .padding(18.dp),
            ) {
                if (uiState.useNow) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Timer,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "This moment",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = TimeFormatters.clockTimeWithSeconds(
                                now,
                                zone,
                                clockStyle(appState.settings.clockFormat, locale),
                            ),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 40.sp,
                                lineHeight = 44.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colors.accent,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale).format(now.atZone(zone)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                } else {
                    Column {
                        Text(
                            "When did this chapter begin?",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PickerField(
                                icon = Icons.Outlined.CalendarMonth,
                                label = "Date",
                                value = DateTimeFormatter.ofPattern("MMM d, yyyy", locale).format(uiState.customDate),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val dialog = DatePickerDialog(
                                        context,
                                        { _, year, month, day ->
                                            viewModel.setDate(LocalDate.of(year, month + 1, day))
                                        },
                                        uiState.customDate.year,
                                        uiState.customDate.monthValue - 1,
                                        uiState.customDate.dayOfMonth,
                                    )
                                    dialog.datePicker.maxDate = System.currentTimeMillis()
                                    dialog.show()
                                },
                            )
                            PickerField(
                                icon = Icons.Outlined.Schedule,
                                label = "Time",
                                value = uiState.customTime.format(
                                    DateTimeFormatter.ofPattern(
                                        if (appState.settings.clockFormat == ClockFormat.H24) "HH:mm" else "h:mm a",
                                        locale,
                                    )
                                ),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            viewModel.setTime(LocalTime.of(hour, minute))
                                        },
                                        uiState.customTime.hour,
                                        uiState.customTime.minute,
                                        appState.settings.clockFormat == ClockFormat.H24,
                                    ).show()
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "${TimeFormatters.timezoneLabel(zone)} · saved as UTC",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            MomentumNotice(
                title = "About backdating",
                message = "Backdating is a personal entry. It records the moment you say this chapter began — not the moment you opened the app. Use it honestly. Future times are rejected, and your original timezone is always preserved.",
                tone = colors.secondaryAccent,
                icon = Icons.Outlined.Info,
            )
            Spacer(Modifier.height(12.dp))
            MomentumNotice(
                title = "One active chapter",
                message = "You can only have one active streak. When a chapter ends, nothing is deleted: every attempt and every note remains in your Journey.",
                tone = colors.accent,
                icon = Icons.Outlined.Timer,
            )
            Spacer(Modifier.height(22.dp))
        }

        MomentumErrorNotice(uiState.error ?: uiState.fieldError ?: (inlineFutureError.takeIf { uiState.useNow.not() }))
        Spacer(Modifier.height(10.dp))
        MomentumPrimaryButton(
            text = if (activeAttempt != null) "Return to your chapter" else "Begin this chapter",
            onClick = {
                if (activeAttempt != null) {
                    onBack?.invoke()
                } else {
                    viewModel.start(now, onStarted)
                }
            },
            enabled = activeAttempt != null || uiState.useNow || inlineFutureError == null,
            loading = uiState.busy,
            modifier = Modifier.testTag("setup.start"),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Your streak is not a score. It is simply where you are now.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun StartOptions(
    useNow: Boolean,
    onSelectNow: () -> Unit,
    onSelectCustom: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.62f))
            .padding(4.dp),
    ) {
        StartOption(
            label = "Now",
            selected = useNow,
            onClick = onSelectNow,
            modifier = Modifier.weight(1f).testTag("setup.use-now"),
        )
        StartOption(
            label = "Choose a moment",
            selected = !useNow,
            onClick = onSelectCustom,
            modifier = Modifier.weight(1f).testTag("setup.use-custom"),
        )
    }
}

@Composable
private fun StartOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.accent else colors.textMuted,
        )
    }
}

@Composable
private fun PickerField(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.68f))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.sp),
                color = colors.textMuted,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
    }
}

private fun clockStyle(format: ClockFormat, locale: Locale) =
    com.momentum.app.core.time.ClockDisplayStyle(clockFormat = format, locale = locale)
