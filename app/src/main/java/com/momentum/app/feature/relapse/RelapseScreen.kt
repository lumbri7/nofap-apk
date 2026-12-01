package com.momentum.app.feature.relapse

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackTopBar
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumErrorNotice
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumMark
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPrimaryButton
import com.momentum.app.core.design.MomentumSecondaryButton
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.core.design.PulsingLiveDot
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.ClockFormat
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.usecase.StreakTimeValidation
import com.momentum.app.domain.usecase.StreakTimeValidator
import com.momentum.app.feature.app.AppUiState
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
fun RelapseScreen(
    app: AppViewModel,
    container: AppContainer,
    onClose: () -> Unit,
    onRecorded: (RelapseEvent) -> Unit,
) {
    val state by app.state.collectAsStateWithLifecycle()
    val viewModel: RelapseViewModel = viewModel(
        factory = simpleViewModelFactory { RelapseViewModel(container, app) },
    )
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current
    val active = state.activeAttempt
    val now by produceState(initialValue = app.now()) {
        while (true) {
            value = app.now()
            delay(1_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 22.dp)
            .testTag("screen.relapse"),
    ) {
        MomentumBackTopBar(title = "", onBack = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(12.dp))
            MomentumEyebrow("Ending a chapter")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "A reset is\ninformation,\nnot a verdict.",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp,
                ),
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "You don’t owe anyone a performance of perfection. Recording this honestly is how the record stays true — and how you learn what you need next.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(22.dp))

            if (active == null) {
                MomentumNotice(
                    title = "No active chapter",
                    message = "There is no running streak to end right now. Your history is still intact.",
                    tone = colors.secondaryAccent,
                    icon = Icons.Outlined.Info,
                )
                Spacer(Modifier.height(18.dp))
                MomentumSecondaryButton(text = "Return home", onClick = onClose)
            } else {
                MomentumCard(accentGlow = true, contentPadding = PaddingValues(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MomentumEyebrow("You are ending")
                        Spacer(Modifier.weight(1f))
                        PulsingLiveDot()
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.3.sp),
                            color = colors.accent,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = TimeFormatters.durationNarrative(active.duration(now)),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Began ${TimeFormatters.date(active.startedAt, active.startZone)} · ${active.startTimezone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                Spacer(Modifier.height(18.dp))

                Text(
                    "When did it happen?",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated.copy(alpha = 0.62f))
                        .padding(3.dp),
                ) {
                    RelapseTimeOption(
                        label = "Just now",
                        selected = uiState.useNow,
                        onClick = { viewModel.setUseNow(true) },
                        modifier = Modifier.weight(1f),
                    )
                    RelapseTimeOption(
                        label = "Choose a time",
                        selected = !uiState.useNow,
                        onClick = { viewModel.setUseNow(false) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!uiState.useNow) {
                    Spacer(Modifier.height(10.dp))
                    RelapseDateTimePickers(
                        viewModel = viewModel,
                        uiState = uiState,
                        clockFormat = state.settings.clockFormat,
                        activeStart = active.startedAt,
                        now = now,
                    )
                }
                Spacer(Modifier.height(18.dp))

                Text(
                    "A note for yourself (optional)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                RelapseNoteField(
                    value = uiState.note,
                    onValueChange = viewModel::updateNote,
                )
                Spacer(Modifier.height(18.dp))

                MomentumNotice(
                    title = "What happens next",
                    message = "This ends the current chapter. Every timestamp already recorded stays in Journey, and this note is saved with it. No new streak is started automatically.",
                    tone = colors.secondaryAccent,
                    icon = Icons.Outlined.Info,
                )
                Spacer(Modifier.height(14.dp))

                var acknowledged by remember(active.id) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { acknowledged = !acknowledged }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = acknowledged,
                        onCheckedChange = { acknowledged = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.accent,
                            uncheckedColor = colors.outline,
                            checkmarkColor = colors.onAccent,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "I understand this ends my current chapter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                MomentumErrorNotice(uiState.error ?: uiState.fieldError)
                Spacer(Modifier.height(8.dp))
                MomentumPrimaryButton(
                    text = "End this chapter honestly",
                    enabled = acknowledged,
                    loading = uiState.busy,
                    onClick = {
                        viewModel.submit(active, now) { event -> onRecorded(event) }
                    },
                    modifier = Modifier.testTag("relapse.confirm"),
                )
                Spacer(Modifier.height(10.dp))
                MomentumTextAction(
                    text = "Keep going instead",
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun RelapseTimeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.accent else colors.textMuted,
        )
    }
}

@Composable
private fun RelapseDateTimePickers(
    viewModel: RelapseViewModel,
    uiState: RelapseUiState,
    clockFormat: ClockFormat,
    activeStart: Instant,
    now: Instant,
) {
    val colors = LocalMomentumColors.current
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val zone = viewModel.zone
    val occurredAt = uiState.customDate.atTime(uiState.customTime).atZone(zone).toInstant()
    val validation = StreakTimeValidator.validateRelapse(activeStart, occurredAt, now)

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PickerButton(
            label = "Date",
            value = DateTimeFormatter.ofPattern("MMM d, yyyy", locale).format(uiState.customDate),
            modifier = Modifier.weight(1f),
            onClick = {
                val dialog = DatePickerDialog(
                    context,
                    { _, year, month, day -> viewModel.setDate(LocalDate.of(year, month + 1, day)) },
                    uiState.customDate.year,
                    uiState.customDate.monthValue - 1,
                    uiState.customDate.dayOfMonth,
                )
                dialog.datePicker.maxDate = System.currentTimeMillis()
                dialog.show()
            },
        )
        PickerButton(
            label = "Time",
            value = uiState.customTime.format(
                DateTimeFormatter.ofPattern(if (clockFormat == ClockFormat.H24) "HH:mm" else "h:mm a", locale)
            ),
            modifier = Modifier.weight(1f),
            onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> viewModel.setTime(LocalTime.of(hour, minute)) },
                    uiState.customTime.hour,
                    uiState.customTime.minute,
                    clockFormat == ClockFormat.H24,
                ).show()
            },
        )
    }
    if (validation is StreakTimeValidation.Invalid) {
        Spacer(Modifier.height(6.dp))
        Text(
            validation.message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.error,
        )
    }
}

@Composable
private fun PickerButton(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.62f))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.sp),
            color = colors.textMuted,
        )
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
    }
}

@Composable
private fun RelapseNoteField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val colors = LocalMomentumColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("relapse.note"),
        placeholder = {
            Text(
                "What was happening? What might help next time?",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
            )
        },
        supportingText = {
            Text(
                "${value.length} / ${StreakTimeValidator.MAX_NOTE_LENGTH} · visible only to you",
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            )
        },
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Default),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface.copy(alpha = 0.7f),
            unfocusedContainerColor = colors.surface.copy(alpha = 0.5f),
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.outline,
            cursorColor = colors.accent,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
        ),
    )
}

@Composable
fun RecoveryScreen(
    state: AppUiState,
    onHome: () -> Unit,
    onBeginNew: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val attempt = remember(state.history, state.lastRelapseAttemptId) {
        state.history.attempts.firstOrNull { it.id == state.lastRelapseAttemptId }
            ?: state.history.completedAttempts.maxByOrNull { it.endedAt ?: Instant.EPOCH }
    }
    val relapse = remember(state.history, attempt) {
        attempt?.let { state.history.relapseFor(it.id) }
    }
    val endedAt = attempt?.endedAt ?: state.history.relapseEvents.maxByOrNull { it.occurredAt }?.occurredAt

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp)
            .verticalScroll(rememberScrollState())
            .testTag("screen.recovery"),
    ) {
        Spacer(Modifier.height(36.dp))
        MomentumMark(modifier = Modifier.size(54.dp), animate = true)
        Spacer(Modifier.height(22.dp))
        MomentumEyebrow("You’re still here")
        Spacer(Modifier.height(12.dp))
        Text(
            text = "The chapter\nended. You\ndidn’t.",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 46.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.6).sp,
            ),
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "A reset is a fact, not a failure. The days you already lived still happened, and they still belong to you.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(24.dp))

        if (attempt != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.accent.copy(alpha = 0.12f),
                                colors.surfaceElevated.copy(alpha = 0.75f),
                            )
                        )
                    )
                    .padding(22.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Timer, null, tint = colors.accent, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "This chapter",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = TimeFormatters.durationNarrative(attempt.duration(endedAt ?: Instant.now())),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(TimeFormatters.date(attempt.startedAt, attempt.startZone))
                            append(" → ")
                            append(endedAt?.let { TimeFormatters.date(it, attempt.startZone) } ?: "today")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    if (!relapse?.note.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.outlineSoft)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "“${relapse.note}”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Your note is saved with this chapter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RecoveryPoint(
                number = "01",
                title = "Nothing was erased",
                body = "Every chapter, reset, and note is still in Journey, with its original timestamps and timezone.",
            )
            RecoveryPoint(
                number = "02",
                title = "No new countdown started",
                body = "MOMENTUM never begins a streak automatically. You decide if and when the next chapter starts.",
            )
            RecoveryPoint(
                number = "03",
                title = "The next moment is enough",
                body = "You don’t have to earn your way back. When you’re ready, choose a start moment honestly.",
            )
        }
        Spacer(Modifier.height(26.dp))
        MomentumPrimaryButton(
            text = "Begin a new chapter",
            onClick = onBeginNew,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            modifier = Modifier.testTag("recovery.start"),
        )
        Spacer(Modifier.height(10.dp))
        MomentumSecondaryButton(
            text = "Return home for now",
            onClick = onHome,
            modifier = Modifier.testTag("recovery.home"),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "There is no timer on your worth. Take the time you need.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun RecoveryPoint(
    number: String,
    title: String,
    body: String,
) {
    val colors = LocalMomentumColors.current
    Row {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.surfaceElevated.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                color = colors.accent,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}
