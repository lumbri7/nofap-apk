package com.momentum.app.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun momentumMarkPath(): Path = Path().apply {
    moveTo(22f, 70f)
    cubicTo(22f, 44f, 36f, 26f, 54f, 26f)
    cubicTo(70f, 26f, 78f, 38f, 78f, 52f)
    cubicTo(78f, 68f, 66f, 76f, 54f, 76f)
    cubicTo(42f, 76f, 34f, 68f, 34f, 58f)
    cubicTo(34f, 48f, 42f, 42f, 50f, 42f)
}

@Composable
fun MomentumMark(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    contentDescription: String? = "Momentum logo",
) {
    val colors = LocalMomentumColors.current
    var started by remember { mutableStateOf(!animate) }
    LaunchedEffect(animate) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = if (LocalReduceMotion.current) 0 else 1200),
        label = "logoProgress",
    )

    Canvas(
        modifier = modifier
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
    ) {
        val scale = size.minDimension / 100f
        val path = momentumMarkPath()
        val pathMeasure = PathMeasure().apply { setPath(path, false) }
        val trimmed = Path()
        pathMeasure.getSegment(0f, pathMeasure.length * progress.coerceIn(0f, 1f), trimmed, true)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.6f,
            ),
            radius = size.minDimension * 0.6f,
        )

        withTransform({ scale(scale, scale, Offset.Zero) }) {
            drawPath(
                path = path,
                color = colors.accent.copy(alpha = 0.22f),
                style = Stroke(width = 8f, cap = StrokeCap.Round),
            )
            drawPath(
                path = trimmed,
                brush = Brush.linearGradient(
                    colors = listOf(colors.accent, colors.secondaryAccent),
                    start = Offset(20f, 70f),
                    end = Offset(80f, 30f),
                ),
                style = Stroke(width = 8f, cap = StrokeCap.Round),
            )
            if (progress > 0.75f) {
                val dotAlpha = ((progress - 0.75f) / 0.25f).coerceIn(0f, 1f)
                drawCircle(
                    color = colors.secondaryAccent.copy(alpha = dotAlpha),
                    radius = 6.2f,
                    center = Offset(50f, 42f),
                )
                drawCircle(
                    color = colors.accent.copy(alpha = 0.18f * dotAlpha),
                    radius = 13f,
                    center = Offset(50f, 42f),
                )
            }
        }
    }
}

@Composable
fun MomentumLogo(
    modifier: Modifier = Modifier,
    markSize: Dp = 34.dp,
    showTagline: Boolean = false,
    animateMark: Boolean = false,
) {
    val colors = LocalMomentumColors.current
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MomentumMark(modifier = Modifier.size(markSize), animate = animateMark)
            Spacer(Modifier.width(10.dp))
            Text(
                text = MomentumBrand.NAME,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.6.sp,
                ),
                color = colors.textPrimary,
            )
        }
        if (showTagline) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = MomentumBrand.TAGLINE,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
    }
}

@Composable
fun MomentumAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val colors = LocalMomentumColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
    Box(
        modifier = modifier
            .size(size)
            .background(
                brush = Brush.linearGradient(listOf(colors.accent, colors.secondaryAccent)),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onAccent,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun MomentumGlowDot(
    modifier: Modifier = Modifier,
    color: Color = LocalMomentumColors.current.accent,
    size: Dp = 8.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size / 2)
                .background(color, CircleShape)
        )
    }
}
