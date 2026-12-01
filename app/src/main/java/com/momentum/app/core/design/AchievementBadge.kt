package com.momentum.app.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.momentum.app.domain.model.AchievementCategory
import com.momentum.app.domain.model.AchievementDefinition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original, procedurally drawn achievement art. Each badge is derived from its category and a
 * stable art seed, so no two milestones look identical while sharing one visual language.
 */
@Composable
fun AchievementBadge(
    definition: AchievementDefinition,
    unlocked: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val colors = LocalMomentumColors.current
    val categoryColor = when (definition.category) {
        AchievementCategory.DAILY -> colors.accent
        AchievementCategory.MONTHLY -> colors.secondaryAccent
        AchievementCategory.YEARLY -> colors.achievementGold
    }
    val secondary = when (definition.category) {
        AchievementCategory.DAILY -> colors.secondaryAccent
        AchievementCategory.MONTHLY -> colors.achievementViolet
        AchievementCategory.YEARLY -> colors.secondaryAccent
    }
    val animatedProgress by animateFloatAsState(
        targetValue = if (unlocked) 1f else progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (LocalReduceMotion.current || !animate) 0 else 900),
        label = "badgeProgress",
    )
    val alpha = if (unlocked) 1f else 0.55f

    Canvas(
        modifier = modifier.semantics {
            contentDescription = buildString {
                append(definition.name)
                append(if (unlocked) ", unlocked" else ", locked")
                if (!unlocked) append(", ${(progress * 100).toInt()} percent")
            }
        },
    ) {
        val radius = size.minDimension / 2f
        val centerPoint = center
        val ringWidth = size.minDimension * 0.035f

        // Deep inner plaque.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    categoryColor.copy(alpha = 0.24f * alpha + 0.04f),
                    colors.surfaceElevated.copy(alpha = 0.92f),
                ),
                center = Offset(centerPoint.x, centerPoint.y * 0.78f),
                radius = radius * 1.3f,
            ),
            radius = radius * 0.93f,
        )
        drawCircle(
            color = categoryColor.copy(alpha = 0.16f * alpha),
            radius = radius * 0.93f,
            style = Stroke(width = ringWidth),
        )

        // Progress or completion ring.
        drawArc(
            brush = Brush.sweepGradient(
                listOf(categoryColor, secondary, categoryColor),
            ),
            startAngle = -90f,
            sweepAngle = 360f * animatedProgress,
            useCenter = false,
            topLeft = Offset(centerPoint.x - radius * 0.86f, centerPoint.y - radius * 0.86f),
            size = Size(radius * 1.72f, radius * 1.72f),
            style = Stroke(width = ringWidth * 1.15f, cap = StrokeCap.Round),
            alpha = alpha,
        )

        when (definition.category) {
            AchievementCategory.DAILY -> drawDailyArt(
                center = centerPoint,
                radius = radius,
                seed = definition.artSeed,
                primary = categoryColor,
                secondary = secondary,
                alpha = alpha,
            )

            AchievementCategory.MONTHLY -> drawMonthlyArt(
                center = centerPoint,
                radius = radius,
                seed = definition.artSeed,
                primary = categoryColor,
                secondary = secondary,
                alpha = alpha,
            )

            AchievementCategory.YEARLY -> drawYearlyArt(
                center = centerPoint,
                radius = radius,
                seed = definition.artSeed,
                primary = categoryColor,
                secondary = secondary,
                alpha = alpha,
            )
        }

        // Stable seed marker: tiny tick marks around the rim.
        val ticks = 12 + definition.artSeed % 6
        rotate(definition.artSeed * 11f, centerPoint) {
            repeat(ticks) { index ->
                val angle = (index.toFloat() / ticks) * 360f
                val radians = angle * PI / 180.0
                val inner = radius * 0.70f
                val outer = radius * 0.755f
                drawLine(
                    color = categoryColor.copy(alpha = 0.30f * alpha),
                    start = Offset(
                        centerPoint.x + (cos(radians) * inner).toFloat(),
                        centerPoint.y + (sin(radians) * inner).toFloat(),
                    ),
                    end = Offset(
                        centerPoint.x + (cos(radians) * outer).toFloat(),
                        centerPoint.y + (sin(radians) * outer).toFloat(),
                    ),
                    strokeWidth = if (index % 3 == 0) 2.5f else 1.4f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun DrawScope.drawDailyArt(
    center: Offset,
    radius: Float,
    seed: Int,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val rays = 8 + seed % 5
    val rayRadius = radius * 0.30f
    repeat(rays) { index ->
        val angle = ((index.toFloat() / rays) * 360f + seed * 17f) * PI / 180.0
        drawLine(
            brush = Brush.linearGradient(listOf(primary, secondary)),
            start = Offset(
                center.x + (cos(angle) * rayRadius * 0.55f).toFloat(),
                center.y + (sin(angle) * rayRadius * 0.55f).toFloat(),
            ),
            end = Offset(
                center.x + (cos(angle) * rayRadius * 1.32f).toFloat(),
                center.y + (sin(angle) * rayRadius * 1.32f).toFloat(),
            ),
            strokeWidth = radius * 0.035f,
            cap = StrokeCap.Round,
            alpha = alpha * 0.85f,
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(primary.copy(alpha = alpha), secondary.copy(alpha = alpha * 0.9f)),
            center = Offset(center.x - radius * 0.06f, center.y - radius * 0.08f),
            radius = rayRadius,
        ),
        radius = rayRadius * 0.66f,
        center = center,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.42f * alpha),
        radius = radius * 0.055f,
        center = Offset(center.x - radius * 0.10f, center.y - radius * 0.12f),
    )
}

private fun DrawScope.drawMonthlyArt(
    center: Offset,
    radius: Float,
    seed: Int,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    // A crescent built from two arcs, orbited by seed-derived moons.
    val moonRadius = radius * 0.30f
    val crescent = Path().apply {
        val rect = Rect(center.x - moonRadius, center.y - moonRadius, center.x + moonRadius, center.y + moonRadius)
        arcTo(rect, startAngleDegrees = 50f, sweepAngleDegrees = 250f, forceMoveTo = false)
        val shadowRect = Rect(
            center.x - moonRadius * 0.62f,
            center.y - moonRadius * 0.98f,
            center.x + moonRadius * 1.38f,
            center.y + moonRadius * 0.98f,
        )
        arcTo(shadowRect, startAngleDegrees = 110f, sweepAngleDegrees = -235f, forceMoveTo = false)
        close()
    }
    drawPath(
        path = crescent,
        brush = Brush.linearGradient(
            listOf(primary.copy(alpha = alpha), secondary.copy(alpha = alpha)),
            start = Offset(center.x - moonRadius, center.y + moonRadius),
            end = Offset(center.x + moonRadius, center.y - moonRadius),
        ),
    )

    val orbitCount = 3 + seed % 3
    repeat(orbitCount) { index ->
        val angle = ((index.toFloat() / orbitCount) * 360f + seed * 29f) * PI / 180.0
        val orbit = radius * (0.50f + (index % 2) * 0.08f)
        val dot = radius * (0.030f + (index % 3) * 0.007f)
        drawCircle(
            color = secondary.copy(alpha = alpha * 0.9f),
            radius = dot,
            center = Offset(
                center.x + (cos(angle) * orbit).toFloat(),
                center.y + (sin(angle) * orbit).toFloat(),
            ),
        )
    }
    drawCircle(
        color = primary.copy(alpha = 0.22f * alpha),
        radius = radius * 0.52f,
        style = Stroke(width = radius * 0.012f),
    )
}

private fun DrawScope.drawYearlyArt(
    center: Offset,
    radius: Float,
    seed: Int,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val starRadius = radius * 0.31f
    val points = 5 + seed % 2
    val star = Path()
    repeat(points * 2) { index ->
        val angle = (index * PI / points - PI / 2).toFloat()
        val magnitude = if (index % 2 == 0) starRadius else starRadius * 0.43f
        val x = center.x + cos(angle) * magnitude
        val y = center.y + sin(angle) * magnitude
        if (index == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(
        path = star,
        brush = Brush.linearGradient(
            listOf(primary.copy(alpha = alpha), secondary.copy(alpha = alpha)),
            start = Offset(center.x - starRadius, center.y - starRadius),
            end = Offset(center.x + starRadius, center.y + starRadius),
        ),
    )

    // Laurel arcs.
    repeat(2) { side ->
        drawArc(
            color = primary.copy(alpha = alpha * 0.55f),
            startAngle = if (side == 0) 118f else -62f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.58f, center.y - radius * 0.58f),
            size = Size(radius * 1.16f, radius * 1.16f),
            style = Stroke(width = radius * 0.022f, cap = StrokeCap.Round),
        )
    }
    repeat(3) { index ->
        val angle = (210f + index * 28f) * PI / 180.0
        val orbit = radius * 0.54f
        drawCircle(
            color = secondary.copy(alpha = alpha * 0.82f),
            radius = radius * 0.024f,
            center = Offset(
                center.x + (cos(angle) * orbit).toFloat(),
                center.y + (sin(angle) * orbit).toFloat(),
            ),
        )
    }
}
