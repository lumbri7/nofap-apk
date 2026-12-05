package com.momentum.app.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.momentum.app.domain.model.MilestoneDefinition
import com.momentum.app.domain.model.MilestoneIcon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The MOMENTUM rank emblem collection. Every rank has original Compose Canvas artwork rather than
 * a stock icon: a sprout, flame, shield, mountain, star, crown, three ace cards, and a final trophy.
 * The shared plaque, rim ticks, and metallic gradients keep the set visually consistent.
 */
@Composable
fun MilestoneBadge(
    definition: MilestoneDefinition,
    unlocked: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val colors = LocalMomentumColors.current
    val basePrimary = Color(definition.accentArgb)
    val baseSecondary = Color(definition.secondaryArgb)
    val primary = if (unlocked) basePrimary else lerp(basePrimary, colors.textMuted, 0.62f)
    val secondary = if (unlocked) baseSecondary else lerp(baseSecondary, colors.textMuted, 0.62f)
    val alpha = if (unlocked) 1f else 0.62f
    val animatedProgress by animateFloatAsState(
        targetValue = if (unlocked) 1f else progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (LocalReduceMotion.current || !animate) 0 else 900,
        ),
        label = "rankBadgeProgress",
    )

    Canvas(
        modifier = modifier.semantics {
            contentDescription = buildString {
                append(definition.displayName)
                append(if (unlocked) ", unlocked" else ", locked")
                if (!unlocked) append(", ${(progress * 100).toInt()} percent")
            }
        },
    ) {
        val radius = size.minDimension / 2f
        val centerPoint = center
        val ringWidth = size.minDimension * 0.034f
        val highTier = definition.order >= 6

        if (unlocked) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (highTier) 0.30f else 0.20f),
                        Color.Transparent,
                    ),
                    center = centerPoint,
                    radius = radius * 1.22f,
                ),
                radius = radius * 1.22f,
            )
        }

        // Deep metallic plaque.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.22f * alpha + 0.035f),
                    colors.surfaceElevated.copy(alpha = 0.96f),
                    colors.surface.copy(alpha = 0.98f),
                ),
                center = Offset(centerPoint.x, centerPoint.y * 0.72f),
                radius = radius * 1.38f,
            ),
            radius = radius * 0.93f,
        )
        drawCircle(
            color = primary.copy(alpha = 0.18f * alpha),
            radius = radius * 0.93f,
            style = Stroke(width = ringWidth),
        )
        if (unlocked && highTier) {
            drawCircle(
                color = secondary.copy(alpha = 0.20f),
                radius = radius * 0.86f,
                style = Stroke(width = ringWidth * 0.55f),
            )
        }

        // Progress or completion ring.
        drawArc(
            brush = Brush.sweepGradient(
                listOf(primary, secondary, primary),
                center = centerPoint,
            ),
            startAngle = -90f,
            sweepAngle = 360f * animatedProgress,
            useCenter = false,
            topLeft = Offset(centerPoint.x - radius * 0.86f, centerPoint.y - radius * 0.86f),
            size = Size(radius * 1.72f, radius * 1.72f),
            style = Stroke(width = ringWidth * 1.18f, cap = StrokeCap.Round),
            alpha = alpha,
        )
        // A soft highlight along the upper-left rim gives the plaque depth.
        drawArc(
            brush = Brush.sweepGradient(
                listOf(Color.White.copy(alpha = 0.38f * alpha), Color.Transparent, Color.Transparent),
                center = centerPoint,
            ),
            startAngle = 155f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(centerPoint.x - radius * 0.90f, centerPoint.y - radius * 0.90f),
            size = Size(radius * 1.80f, radius * 1.80f),
            style = Stroke(width = ringWidth * 0.55f, cap = StrokeCap.Round),
        )

        drawMilestoneArt(
            icon = definition.icon,
            center = centerPoint,
            radius = radius,
            primary = primary,
            secondary = secondary,
            alpha = alpha,
        )

        // Shared rim ticks. Higher ranks receive more elaborate tick work.
        val ticks = if (highTier) 24 else 16
        rotate(definition.order * 7.5f, centerPoint) {
            repeat(ticks) { index ->
                val angle = (index.toFloat() / ticks) * 360f
                val radians = angle * PI / 180.0
                val inner = radius * 0.735f
                val outer = radius * if (index % 4 == 0) 0.785f else 0.765f
                drawLine(
                    color = primary.copy(alpha = 0.34f * alpha),
                    start = Offset(
                        centerPoint.x + (cos(radians) * inner).toFloat(),
                        centerPoint.y + (sin(radians) * inner).toFloat(),
                    ),
                    end = Offset(
                        centerPoint.x + (cos(radians) * outer).toFloat(),
                        centerPoint.y + (sin(radians) * outer).toFloat(),
                    ),
                    strokeWidth = if (index % 4 == 0) ringWidth * 0.55f else ringWidth * 0.30f,
                    cap = StrokeCap.Round,
                )
            }
        }

        if (unlocked && highTier) {
            repeat(3) { index ->
                val angle = (definition.order * 41f + index * 120f) * PI / 180.0
                val orbit = radius * 0.63f
                drawCircle(
                    color = primary.copy(alpha = 0.55f),
                    radius = radius * 0.018f,
                    center = Offset(
                        centerPoint.x + (cos(angle) * orbit).toFloat(),
                        centerPoint.y + (sin(angle) * orbit).toFloat(),
                    ),
                )
            }
        }
    }
}

private fun DrawScope.drawMilestoneArt(
    icon: MilestoneIcon,
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    when (icon) {
        MilestoneIcon.SPROUT -> drawSprout(center, radius, primary, secondary, alpha)
        MilestoneIcon.FLAME -> drawFlame(center, radius, primary, secondary, alpha)
        MilestoneIcon.SHIELD -> drawShield(center, radius, primary, secondary, alpha)
        MilestoneIcon.MOUNTAIN -> drawMountain(center, radius, primary, secondary, alpha)
        MilestoneIcon.STAR -> drawStarEmblem(center, radius, primary, secondary, alpha)
        MilestoneIcon.CROWN -> drawCrown(center, radius, primary, secondary, alpha)
        MilestoneIcon.ACE -> drawAce(center, radius, primary, secondary, alpha, master = false, dominator = false)
        MilestoneIcon.ACE_MASTER -> drawAce(center, radius, primary, secondary, alpha, master = true, dominator = false)
        MilestoneIcon.ACE_DOMINATOR -> drawAce(center, radius, primary, secondary, alpha, master = false, dominator = true)
        MilestoneIcon.CONQUEROR -> drawConqueror(center, radius, primary, secondary, alpha)
    }
}

private fun DrawScope.drawSprout(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val stem = Path().apply {
        moveTo(center.x, center.y + radius * 0.38f)
        cubicTo(
            center.x - radius * 0.03f, center.y + radius * 0.14f,
            center.x + radius * 0.03f, center.y - radius * 0.02f,
            center.x, center.y - radius * 0.20f,
        )
    }
    drawPath(
        path = stem,
        brush = Brush.linearGradient(listOf(secondary, primary)),
        style = Stroke(width = radius * 0.052f, cap = StrokeCap.Round),
        alpha = alpha,
    )

    val leftLeaf = Path().apply {
        moveTo(center.x, center.y + radius * 0.08f)
        cubicTo(
            center.x - radius * 0.08f, center.y - radius * 0.01f,
            center.x - radius * 0.34f, center.y - radius * 0.04f,
            center.x - radius * 0.30f, center.y - radius * 0.18f,
        )
        cubicTo(
            center.x - radius * 0.25f, center.y - radius * 0.32f,
            center.x - radius * 0.07f, center.y - radius * 0.18f,
            center.x, center.y + radius * 0.08f,
        )
        close()
    }
    drawPath(
        path = leftLeaf,
        brush = Brush.linearGradient(
            listOf(primary, secondary),
            start = Offset(center.x - radius * 0.32f, center.y - radius * 0.22f),
            end = Offset(center.x, center.y + radius * 0.08f),
        ),
        alpha = alpha,
    )

    val rightLeaf = Path().apply {
        moveTo(center.x, center.y - radius * 0.03f)
        cubicTo(
            center.x + radius * 0.09f, center.y - radius * 0.10f,
            center.x + radius * 0.34f, center.y - radius * 0.12f,
            center.x + radius * 0.29f, center.y - radius * 0.26f,
        )
        cubicTo(
            center.x + radius * 0.23f, center.y - radius * 0.38f,
            center.x + radius * 0.06f, center.y - radius * 0.24f,
            center.x, center.y - radius * 0.03f,
        )
        close()
    }
    drawPath(
        path = rightLeaf,
        brush = Brush.linearGradient(
            listOf(secondary, primary),
            start = Offset(center.x, center.y - radius * 0.05f),
            end = Offset(center.x + radius * 0.32f, center.y - radius * 0.30f),
        ),
        alpha = alpha,
    )

    // Seed and soil line.
    drawArc(
        color = secondary.copy(alpha = alpha * 0.72f),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.27f, center.y + radius * 0.24f),
        size = Size(radius * 0.54f, radius * 0.26f),
        style = Stroke(width = radius * 0.026f, cap = StrokeCap.Round),
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.45f),
        radius = radius * 0.035f,
        center = Offset(center.x - radius * 0.10f, center.y - radius * 0.14f),
    )
}

private fun DrawScope.drawFlame(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val outer = Path().apply {
        moveTo(center.x, center.y - radius * 0.40f)
        cubicTo(
            center.x + radius * 0.16f, center.y - radius * 0.18f,
            center.x + radius * 0.34f, center.y + radius * 0.02f,
            center.x + radius * 0.24f, center.y + radius * 0.22f,
        )
        cubicTo(
            center.x + radius * 0.14f, center.y + radius * 0.40f,
            center.x - radius * 0.18f, center.y + radius * 0.40f,
            center.x - radius * 0.25f, center.y + radius * 0.20f,
        )
        cubicTo(
            center.x - radius * 0.34f, center.y - radius * 0.02f,
            center.x - radius * 0.10f, center.y - radius * 0.16f,
            center.x, center.y - radius * 0.40f,
        )
        close()
    }
    drawPath(
        path = outer,
        brush = Brush.linearGradient(
            listOf(primary, secondary),
            start = Offset(center.x, center.y - radius * 0.40f),
            end = Offset(center.x, center.y + radius * 0.40f),
        ),
        alpha = alpha,
    )
    drawPath(
        path = outer,
        color = Color.White.copy(alpha = alpha * 0.16f),
        style = Stroke(width = radius * 0.018f),
    )

    val inner = Path().apply {
        moveTo(center.x, center.y - radius * 0.14f)
        cubicTo(
            center.x + radius * 0.11f, center.y + radius * 0.01f,
            center.x + radius * 0.16f, center.y + radius * 0.10f,
            center.x + radius * 0.08f, center.y + radius * 0.22f,
        )
        cubicTo(
            center.x, center.y + radius * 0.30f,
            center.x - radius * 0.13f, center.y + radius * 0.23f,
            center.x - radius * 0.11f, center.y + radius * 0.10f,
        )
        cubicTo(
            center.x - radius * 0.10f, center.y + radius * 0.01f,
            center.x - radius * 0.04f, center.y - radius * 0.05f,
            center.x, center.y - radius * 0.14f,
        )
        close()
    }
    drawPath(
        path = inner,
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF0C2), secondary),
            center = Offset(center.x, center.y + radius * 0.10f),
            radius = radius * 0.26f,
        ),
        alpha = alpha,
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.55f),
        radius = radius * 0.030f,
        center = Offset(center.x - radius * 0.10f, center.y + radius * 0.17f),
    )
}

private fun DrawScope.drawShield(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val shield = Path().apply {
        moveTo(center.x - radius * 0.30f, center.y - radius * 0.31f)
        lineTo(center.x + radius * 0.30f, center.y - radius * 0.31f)
        lineTo(center.x + radius * 0.30f, center.y + radius * 0.02f)
        cubicTo(
            center.x + radius * 0.30f, center.y + radius * 0.24f,
            center.x + radius * 0.12f, center.y + radius * 0.36f,
            center.x, center.y + radius * 0.43f,
        )
        cubicTo(
            center.x - radius * 0.12f, center.y + radius * 0.36f,
            center.x - radius * 0.30f, center.y + radius * 0.24f,
            center.x - radius * 0.30f, center.y + radius * 0.02f,
        )
        close()
    }
    drawPath(
        path = shield,
        brush = Brush.linearGradient(
            listOf(primary, secondary),
            start = Offset(center.x - radius * 0.30f, center.y - radius * 0.31f),
            end = Offset(center.x + radius * 0.30f, center.y + radius * 0.43f),
        ),
        alpha = alpha,
    )
    drawPath(
        path = shield,
        color = Color.White.copy(alpha = alpha * 0.22f),
        style = Stroke(width = radius * 0.020f),
    )
    drawPath(
        path = Path().apply {
            moveTo(center.x - radius * 0.22f, center.y - radius * 0.22f)
            lineTo(center.x + radius * 0.22f, center.y - radius * 0.22f)
            lineTo(center.x + radius * 0.22f, center.y + radius * 0.01f)
            cubicTo(
                center.x + radius * 0.22f, center.y + radius * 0.17f,
                center.x + radius * 0.09f, center.y + radius * 0.27f,
                center.x, center.y + radius * 0.33f,
            )
            cubicTo(
                center.x - radius * 0.09f, center.y + radius * 0.27f,
                center.x - radius * 0.22f, center.y + radius * 0.17f,
                center.x - radius * 0.22f, center.y + radius * 0.01f,
            )
            close()
        },
        color = Color.White.copy(alpha = alpha * 0.10f),
        style = Stroke(width = radius * 0.012f),
    )

    val check = Path().apply {
        moveTo(center.x - radius * 0.13f, center.y + radius * 0.01f)
        lineTo(center.x - radius * 0.02f, center.y + radius * 0.13f)
        lineTo(center.x + radius * 0.17f, center.y - radius * 0.13f)
    }
    drawPath(
        path = check,
        brush = Brush.linearGradient(listOf(Color.White, primary)),
        style = Stroke(width = radius * 0.055f, cap = StrokeCap.Round),
        alpha = alpha,
    )
}

private fun DrawScope.drawMountain(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val back = Path().apply {
        moveTo(center.x - radius * 0.44f, center.y + radius * 0.32f)
        lineTo(center.x - radius * 0.10f, center.y - radius * 0.22f)
        lineTo(center.x + radius * 0.18f, center.y + radius * 0.32f)
        close()
    }
    drawPath(
        path = back,
        brush = Brush.linearGradient(
            listOf(secondary.copy(alpha = 0.80f * alpha), secondary.copy(alpha = 0.45f * alpha)),
            start = Offset(center.x - radius * 0.10f, center.y - radius * 0.22f),
            end = Offset(center.x - radius * 0.10f, center.y + radius * 0.32f),
        ),
    )
    val front = Path().apply {
        moveTo(center.x - radius * 0.08f, center.y + radius * 0.34f)
        lineTo(center.x + radius * 0.23f, center.y - radius * 0.31f)
        lineTo(center.x + radius * 0.47f, center.y + radius * 0.34f)
        close()
    }
    drawPath(
        path = front,
        brush = Brush.linearGradient(
            listOf(primary, secondary),
            start = Offset(center.x + radius * 0.23f, center.y - radius * 0.31f),
            end = Offset(center.x + radius * 0.23f, center.y + radius * 0.34f),
        ),
        alpha = alpha,
    )
    // Snow caps.
    drawPath(
        path = Path().apply {
            moveTo(center.x + radius * 0.23f, center.y - radius * 0.31f)
            lineTo(center.x + radius * 0.14f, center.y - radius * 0.10f)
            lineTo(center.x + radius * 0.22f, center.y - radius * 0.14f)
            lineTo(center.x + radius * 0.29f, center.y - radius * 0.07f)
            lineTo(center.x + radius * 0.33f, center.y - radius * 0.16f)
            close()
        },
        color = Color.White.copy(alpha = alpha * 0.72f),
    )
    drawPath(
        path = Path().apply {
            moveTo(center.x - radius * 0.10f, center.y - radius * 0.22f)
            lineTo(center.x - radius * 0.16f, center.y - radius * 0.07f)
            lineTo(center.x - radius * 0.09f, center.y - radius * 0.11f)
            lineTo(center.x - radius * 0.04f, center.y - radius * 0.06f)
            close()
        },
        color = Color.White.copy(alpha = alpha * 0.48f),
    )
    drawCircle(
        color = primary.copy(alpha = alpha * 0.55f),
        radius = radius * 0.055f,
        center = Offset(center.x - radius * 0.30f, center.y - radius * 0.24f),
    )
    // Upward path dots.
    repeat(3) { index ->
        val fraction = index / 3f
        drawCircle(
            color = Color.White.copy(alpha = alpha * (0.55f - fraction * 0.12f)),
            radius = radius * (0.018f - fraction * 0.003f),
            center = Offset(
                center.x + radius * (0.04f + fraction * 0.10f),
                center.y + radius * (0.22f - fraction * 0.30f),
            ),
        )
    }
}

private fun DrawScope.drawStarEmblem(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val outer = starPath(center, radius * 0.40f, radius * 0.18f)
    drawPath(
        path = outer,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF3C4), primary, secondary),
            start = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f),
            end = Offset(center.x + radius * 0.34f, center.y + radius * 0.34f),
        ),
        alpha = alpha,
    )
    drawPath(
        path = starPath(center, radius * 0.26f, radius * 0.11f),
        color = Color.White.copy(alpha = alpha * 0.30f),
        style = Stroke(width = radius * 0.012f),
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.58f),
        radius = radius * 0.035f,
        center = Offset(center.x - radius * 0.07f, center.y - radius * 0.09f),
    )
    repeat(3) { index ->
        val angle = (-35f + index * 55f) * PI / 180.0
        drawCircle(
            color = primary.copy(alpha = alpha * 0.50f),
            radius = radius * 0.018f,
            center = Offset(
                center.x + (cos(angle) * radius * 0.52f).toFloat(),
                center.y + (sin(angle) * radius * 0.52f).toFloat(),
            ),
        )
    }
}

private fun DrawScope.drawCrown(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    drawCrownMotif(center, radius * 0.92f, primary, secondary, alpha)
}

private fun DrawScope.drawCrownMotif(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    val crown = Path().apply {
        moveTo(center.x - radius * 0.36f, center.y + radius * 0.25f)
        lineTo(center.x - radius * 0.40f, center.y - radius * 0.18f)
        lineTo(center.x - radius * 0.18f, center.y + radius * 0.02f)
        lineTo(center.x, center.y - radius * 0.31f)
        lineTo(center.x + radius * 0.18f, center.y + radius * 0.02f)
        lineTo(center.x + radius * 0.40f, center.y - radius * 0.18f)
        lineTo(center.x + radius * 0.36f, center.y + radius * 0.25f)
        close()
    }
    drawPath(
        path = crown,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF1B8), primary, secondary),
            start = Offset(center.x - radius * 0.38f, center.y - radius * 0.30f),
            end = Offset(center.x + radius * 0.38f, center.y + radius * 0.26f),
        ),
        alpha = alpha,
    )
    drawPath(
        path = crown,
        color = Color.White.copy(alpha = alpha * 0.30f),
        style = Stroke(width = radius * 0.016f),
    )
    // Base band.
    drawRoundRect(
        brush = Brush.linearGradient(listOf(secondary, primary)),
        topLeft = Offset(center.x - radius * 0.34f, center.y + radius * 0.21f),
        size = Size(radius * 0.68f, radius * 0.12f),
        cornerRadius = CornerRadius(radius * 0.035f),
        alpha = alpha,
    )
    // Jewels.
    listOf(
        Offset(center.x - radius * 0.40f, center.y - radius * 0.18f),
        Offset(center.x, center.y - radius * 0.31f),
        Offset(center.x + radius * 0.40f, center.y - radius * 0.18f),
        Offset(center.x, center.y + radius * 0.26f),
    ).forEach { jewel ->
        drawCircle(color = secondary.copy(alpha = alpha * 0.95f), radius = radius * 0.036f, center = jewel)
        drawCircle(
            color = Color.White.copy(alpha = alpha * 0.62f),
            radius = radius * 0.013f,
            center = Offset(jewel.x - radius * 0.010f, jewel.y - radius * 0.012f),
        )
    }
    drawLine(
        color = Color.White.copy(alpha = alpha * 0.38f),
        start = Offset(center.x - radius * 0.26f, center.y + radius * 0.16f),
        end = Offset(center.x - radius * 0.20f, center.y + radius * 0.26f),
        strokeWidth = radius * 0.014f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawAce(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
    master: Boolean,
    dominator: Boolean,
) {
    if (master) {
        drawLaurel(center, radius * 0.60f, secondary, alpha * 0.72f)
    }
    if (dominator) {
        // A controlled lightning motif behind the card.
        val bolt = Path().apply {
            moveTo(center.x + radius * 0.18f, center.y - radius * 0.48f)
            lineTo(center.x - radius * 0.08f, center.y - radius * 0.06f)
            lineTo(center.x + radius * 0.06f, center.y - radius * 0.06f)
            lineTo(center.x - radius * 0.18f, center.y + radius * 0.44f)
            lineTo(center.x + radius * 0.05f, center.y + radius * 0.10f)
            lineTo(center.x - radius * 0.08f, center.y + radius * 0.10f)
            close()
        }
        drawPath(
            path = bolt,
            brush = Brush.linearGradient(listOf(secondary, primary)),
            alpha = alpha * 0.78f,
        )
    }

    rotate(-7f, center) {
        val cardWidth = radius * 0.52f
        val cardHeight = radius * 0.72f
        val topLeft = Offset(center.x - cardWidth / 2f, center.y - cardHeight / 2f)
        val cardSize = Size(cardWidth, cardHeight)
        val corner = CornerRadius(radius * 0.065f)

        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF1B2432), Color(0xFF0B1119)),
                start = topLeft,
                end = Offset(topLeft.x + cardWidth, topLeft.y + cardHeight),
            ),
            topLeft = topLeft,
            size = cardSize,
            cornerRadius = corner,
        )
        drawRoundRect(
            color = primary.copy(alpha = alpha * 0.90f),
            topLeft = topLeft,
            size = cardSize,
            cornerRadius = corner,
            style = Stroke(width = radius * 0.024f),
        )
        if (master || dominator) {
            drawRoundRect(
                color = secondary.copy(alpha = alpha * 0.65f),
                topLeft = Offset(topLeft.x + radius * 0.045f, topLeft.y + radius * 0.045f),
                size = Size(cardWidth - radius * 0.09f, cardHeight - radius * 0.09f),
                cornerRadius = CornerRadius(radius * 0.045f),
                style = Stroke(width = radius * 0.010f),
            )
        }

        // Corner pips.
        drawCircle(
            color = primary.copy(alpha = alpha * 0.80f),
            radius = radius * 0.018f,
            center = Offset(topLeft.x + cardWidth * 0.20f, topLeft.y + cardHeight * 0.15f),
        )
        drawCircle(
            color = primary.copy(alpha = alpha * 0.80f),
            radius = radius * 0.018f,
            center = Offset(topLeft.x + cardWidth * 0.80f, topLeft.y + cardHeight * 0.85f),
        )

        drawLetterA(
            center = Offset(center.x, center.y - cardHeight * 0.16f),
            size = cardWidth * 0.38f,
            color = Color.White.copy(alpha = alpha * 0.94f),
            strokeWidth = radius * 0.030f,
        )
        drawSpade(
            center = Offset(center.x, center.y + cardHeight * 0.18f),
            size = cardWidth * 0.40f,
            color = secondary,
            alpha = alpha,
        )
    }

    if (master) {
        drawStarEmblem(
            center = Offset(center.x, center.y - radius * 0.50f),
            radius = radius * 0.30f,
            primary = primary,
            secondary = secondary,
            alpha = alpha,
        )
    }
    if (dominator) {
        drawCrownMotif(
            center = Offset(center.x, center.y - radius * 0.49f),
            radius = radius * 0.42f,
            primary = primary,
            secondary = secondary,
            alpha = alpha,
        )
    }
}

private fun DrawScope.drawConqueror(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
) {
    drawLaurel(center, radius * 0.62f, secondary, alpha * 0.66f)

    // Trophy cup.
    val cup = Path().apply {
        moveTo(center.x - radius * 0.30f, center.y - radius * 0.28f)
        lineTo(center.x + radius * 0.30f, center.y - radius * 0.28f)
        lineTo(center.x + radius * 0.25f, center.y + radius * 0.04f)
        cubicTo(
            center.x + radius * 0.20f, center.y + radius * 0.24f,
            center.x + radius * 0.08f, center.y + radius * 0.30f,
            center.x, center.y + radius * 0.31f,
        )
        cubicTo(
            center.x - radius * 0.08f, center.y + radius * 0.30f,
            center.x - radius * 0.20f, center.y + radius * 0.24f,
            center.x - radius * 0.25f, center.y + radius * 0.04f,
        )
        close()
    }
    drawPath(
        path = cup,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF3C7), primary, secondary),
            start = Offset(center.x - radius * 0.30f, center.y - radius * 0.28f),
            end = Offset(center.x + radius * 0.30f, center.y + radius * 0.31f),
        ),
        alpha = alpha,
    )
    drawPath(
        path = cup,
        color = Color.White.copy(alpha = alpha * 0.32f),
        style = Stroke(width = radius * 0.016f),
    )
    // Handles.
    repeat(2) { side ->
        val sign = if (side == 0) -1f else 1f
        drawArc(
            color = primary.copy(alpha = alpha * 0.92f),
            startAngle = if (side == 0) 100f else -80f,
            sweepAngle = if (side == 0) 150f else -150f,
            useCenter = false,
            topLeft = Offset(
                center.x + sign * radius * 0.22f - radius * 0.16f,
                center.y - radius * 0.18f,
            ),
            size = Size(radius * 0.32f, radius * 0.34f),
            style = Stroke(width = radius * 0.035f, cap = StrokeCap.Round),
        )
    }
    // Stem and base.
    drawRoundRect(
        brush = Brush.linearGradient(listOf(primary, secondary)),
        topLeft = Offset(center.x - radius * 0.055f, center.y + radius * 0.29f),
        size = Size(radius * 0.11f, radius * 0.16f),
        cornerRadius = CornerRadius(radius * 0.03f),
        alpha = alpha,
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(secondary, primary)),
        topLeft = Offset(center.x - radius * 0.26f, center.y + radius * 0.42f),
        size = Size(radius * 0.52f, radius * 0.10f),
        cornerRadius = CornerRadius(radius * 0.04f),
        alpha = alpha,
    )
    drawPath(
        path = starPath(Offset(center.x, center.y - radius * 0.02f), radius * 0.15f, radius * 0.07f),
        color = Color.White.copy(alpha = alpha * 0.86f),
    )
    // Summit marks behind the trophy base.
    repeat(3) { index ->
        val peakX = center.x + radius * (-0.34f + index * 0.34f)
        drawPath(
            path = Path().apply {
                moveTo(peakX - radius * 0.10f, center.y + radius * 0.50f)
                lineTo(peakX, center.y + radius * 0.34f)
                lineTo(peakX + radius * 0.10f, center.y + radius * 0.50f)
                close()
            },
            color = primary.copy(alpha = alpha * (0.42f - index * 0.05f)),
        )
    }
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.62f),
        radius = radius * 0.030f,
        center = Offset(center.x - radius * 0.12f, center.y - radius * 0.18f),
    )
}

private fun DrawScope.drawLaurel(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
) {
    repeat(2) { side ->
        val sign = if (side == 0) -1f else 1f
        drawArc(
            color = color.copy(alpha = alpha * 0.78f),
            startAngle = if (side == 0) 100f else -80f,
            sweepAngle = if (side == 0) 130f else -130f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = radius * 0.035f, cap = StrokeCap.Round),
        )
        repeat(4) { index ->
            val angle = if (side == 0) {
                (128f + index * 18f)
            } else {
                (52f - index * 18f)
            } * PI / 180.0
            val leafCenter = Offset(
                center.x + (cos(angle) * radius).toFloat(),
                center.y + (sin(angle) * radius).toFloat(),
            )
            rotate(if (side == 0) -35f else 35f, leafCenter) {
                drawOval(
                    color = color.copy(alpha = alpha * (0.82f - index * 0.08f)),
                    topLeft = Offset(leafCenter.x - radius * 0.055f, leafCenter.y - radius * 0.022f),
                    size = Size(radius * 0.11f, radius * 0.044f),
                )
            }
        }
    }
}

private fun DrawScope.drawLetterA(
    center: Offset,
    size: Float,
    color: Color,
    strokeWidth: Float,
) {
    val half = size / 2f
    drawLine(
        color = color,
        start = Offset(center.x - half, center.y + half),
        end = Offset(center.x, center.y - half),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - half),
        end = Offset(center.x + half, center.y + half),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x - half * 0.52f, center.y + size * 0.12f),
        end = Offset(center.x + half * 0.52f, center.y + size * 0.12f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSpade(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float,
) {
    val spade = Path().apply {
        moveTo(center.x, center.y - size * 0.56f)
        cubicTo(
            center.x + size * 0.56f, center.y - size * 0.16f,
            center.x + size * 0.46f, center.y + size * 0.22f,
            center.x + size * 0.13f, center.y + size * 0.12f,
        )
        cubicTo(
            center.x + size * 0.10f, center.y + size * 0.30f,
            center.x + size * 0.18f, center.y + size * 0.34f,
            center.x + size * 0.18f, center.y + size * 0.40f,
        )
        lineTo(center.x - size * 0.18f, center.y + size * 0.40f)
        cubicTo(
            center.x - size * 0.18f, center.y + size * 0.34f,
            center.x - size * 0.10f, center.y + size * 0.30f,
            center.x - size * 0.13f, center.y + size * 0.12f,
        )
        cubicTo(
            center.x - size * 0.46f, center.y + size * 0.22f,
            center.x - size * 0.56f, center.y - size * 0.16f,
            center.x, center.y - size * 0.56f,
        )
        close()
    }
    drawPath(path = spade, color = color, alpha = alpha)
}

private fun starPath(center: Offset, outer: Float, inner: Float, points: Int = 5): Path = Path().apply {
    repeat(points * 2) { index ->
        val angle = (index * PI / points - PI / 2).toFloat()
        val magnitude = if (index % 2 == 0) outer else inner
        val x = center.x + cos(angle) * magnitude
        val y = center.y + sin(angle) * magnitude
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
