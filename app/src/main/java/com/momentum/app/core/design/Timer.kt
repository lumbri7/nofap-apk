package com.momentum.app.core.design

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentum.app.core.time.ElapsedTime
import com.momentum.app.core.time.StreakTimerEngine
import com.momentum.app.core.time.TimeFormatters
import com.momentum.app.core.time.TrustedTimeProvider
import java.time.Instant
import kotlinx.coroutines.delay

/**
 * Drives the live display from the trusted monotonic anchor, never from a mutable counter.
 */
@Composable
fun rememberTrustedNow(
    provider: TrustedTimeProvider,
    precisionMillis: Boolean,
): State<Instant> = produceState(
    initialValue = provider.now(),
    key1 = provider,
    key2 = precisionMillis,
) {
    val interval = if (precisionMillis) 100L else 1_000L
    while (true) {
        value = provider.now()
        delay(interval)
    }
}

@Composable
fun LiveStreakTimer(
    startedAt: Instant,
    now: Instant,
    modifier: Modifier = Modifier,
    showMilliseconds: Boolean = false,
    compact: Boolean = false,
    textColor: Color = LocalMomentumColors.current.textPrimary,
) {
    val colors = LocalMomentumColors.current
    val elapsed = StreakTimerEngine.elapsed(startedAt, now)
    val days = elapsed.days
    val clock = buildClock(elapsed)
    val millis = TimeFormatters.milliseconds(elapsed.milliseconds)

    val timerStyle: TextStyle = TimerDigitStyle.copy(
        fontSize = if (compact) 30.sp else 48.sp,
        lineHeight = if (compact) 34.sp else 54.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.4).sp,
    )

    Column(
        modifier = modifier.semantics {
            contentDescription = "Current streak: ${elapsed.days} days, $clock"
        },
    ) {
        if (days > 0) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = days.toString(),
                    style = if (compact) {
                        MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                    } else {
                        MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum")
                    },
                    color = textColor,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (days == 1L) "day" else "days",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(bottom = if (compact) 4.dp else 10.dp),
                )
            }
            Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = clock,
                style = timerStyle,
                color = textColor,
                maxLines = 1,
            )
            if (showMilliseconds) {
                Text(
                    text = ".$millis",
                    style = timerStyle.copy(fontSize = if (compact) 18.sp else 24.sp),
                    color = colors.textMuted,
                    modifier = Modifier.padding(bottom = if (compact) 3.dp else 7.dp),
                )
            }
        }
    }
}

fun buildClock(elapsed: ElapsedTime): String = buildString {
    append(TimeFormatters.timerDigits(elapsed.hours))
    append(':')
    append(TimeFormatters.timerDigits(elapsed.minutes))
    append(':')
    append(TimeFormatters.timerDigits(elapsed.seconds))
}

@Composable
fun PulsingLiveDot(
    modifier: Modifier = Modifier,
    color: Color = LocalMomentumColors.current.accent,
) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liveDotPulse",
    )
    Box(
        modifier = modifier.size(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(color.copy(alpha = 0.20f * pulse), CircleShape)
        )
        Box(
            Modifier
                .size(5.dp)
                .background(color.copy(alpha = 0.55f + 0.45f * pulse), CircleShape)
        )
    }
}

@Composable
fun TimerBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (accent) colors.accent.copy(alpha = 0.10f) else colors.surfaceElevated.copy(alpha = 0.55f)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = if (accent) colors.accent else colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.sp),
            color = colors.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StreakAtAGlance(
    elapsed: ElapsedTime,
    doneToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TimerBadge("this week", "7 / 7", accent = doneToday)
        TimerBadge("longest", TimeFormatters.durationCompact(java.time.Duration.ofMillis(elapsed.totalMillis)))
        TimerBadge("today", if (doneToday) "Kept" else "In progress")
    }
}

@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = LocalMomentumColors.current.accent,
) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(colors.surfaceHighest),
    ) {
        Box(
            Modifier
                .fillMaxWidthFraction(progress)
                .height(height)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(color, colors.secondaryAccent)),
                )
        )
    }
}

private fun Modifier.fillMaxWidthFraction(fraction: Float): Modifier =
    this.fillMaxWidth(fraction.coerceIn(0f, 1f))
