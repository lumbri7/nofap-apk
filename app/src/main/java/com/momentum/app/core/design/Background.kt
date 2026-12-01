package com.momentum.app.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

@Composable
fun MomentumBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.background,
                        if (colors.isDark) Color(0xFF0A1118) else Color(0xFFF0F5F7),
                        colors.background,
                    )
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawGlow(
                center = Offset(size.width * 0.86f, size.height * 0.08f),
                radius = size.minDimension * 0.76f,
                color = colors.secondaryAccent.copy(alpha = if (colors.isDark) 0.10f else 0.08f),
            )
            drawGlow(
                center = Offset(size.width * 0.05f, size.height * 0.42f),
                radius = size.minDimension * 0.66f,
                color = colors.accent.copy(alpha = if (colors.isDark) 0.075f else 0.06f),
            )
            drawStaticStars(
                color = colors.textPrimary.copy(alpha = if (colors.isDark) 0.055f else 0.04f),
                accent = colors.accent.copy(alpha = if (colors.isDark) 0.12f else 0.08f),
            )
        }
        content()
    }
}

private fun DrawScope.drawGlow(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawStaticStars(color: Color, accent: Color) {
    val points = listOf(
        0.11f to 0.14f, 0.28f to 0.07f, 0.47f to 0.19f, 0.73f to 0.11f, 0.93f to 0.24f,
        0.06f to 0.52f, 0.39f to 0.61f, 0.82f to 0.48f, 0.21f to 0.78f, 0.61f to 0.86f,
        0.90f to 0.72f, 0.51f to 0.42f,
    )
    points.forEachIndexed { index, (x, y) ->
        val twinkle = (sin((index * 1.7).toDouble()).toFloat() + 1f) / 2f
        val radius = if (index % 4 == 0) 1.6f else 1.1f
        drawCircle(
            color = if (index % 5 == 0) accent.copy(alpha = 0.16f + twinkle * 0.10f) else color,
            radius = radius,
            center = Offset(size.width * x, size.height * y),
        )
    }
}
