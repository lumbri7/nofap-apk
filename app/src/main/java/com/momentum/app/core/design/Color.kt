package com.momentum.app.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.momentum.app.domain.model.AccentTheme

@Immutable
data class MomentumColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighest: Color,
    val outline: Color,
    val outlineSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentDeep: Color,
    val secondaryAccent: Color,
    val achievementViolet: Color,
    val achievementGold: Color,
    val onAccent: Color,
    val error: Color,
    val warning: Color,
    val success: Color,
    val isDark: Boolean,
) {
    val accentGradient: List<Color>
        get() = listOf(accent, secondaryAccent)

    val backgroundGradient: List<Color>
        get() = if (isDark) {
            listOf(background, Color(0xFF0A1118), background)
        } else {
            listOf(background, Color(0xFFEDF3F6), background)
        }
}

private val DarkBackground = Color(0xFF080C12)
private val DarkSurface = Color(0xFF111922)
private val DarkSurfaceElevated = Color(0xFF18232D)
private val DarkSurfaceHighest = Color(0xFF1E2B37)
private val DarkOutline = Color(0xFF2B3B48)
private val DarkOutlineSoft = Color(0xFF1E2C38)
private val DarkTextPrimary = Color(0xFFF5F7FA)
private val DarkTextSecondary = Color(0xFFA1ADB9)
private val DarkTextMuted = Color(0xFF687887)
private val Mint = Color(0xFF55E6BD)
private val Sky = Color(0xFF65C9F5)
private val Violet = Color(0xFF9885FF)
private val Gold = Color(0xFFE7B75D)
private val Coral = Color(0xFFFF9D7A)
private val ErrorRed = Color(0xFFFF7A8A)

private fun accentPair(accent: AccentTheme, dark: Boolean): Pair<Color, Color> = when (accent) {
    AccentTheme.MOMENTUM -> if (dark) Mint to Sky else Color(0xFF0B8F6E) to Color(0xFF1E88B3)
    AccentTheme.TIDE -> if (dark) Sky to Color(0xFF55E6BD) else Color(0xFF147FA8) to Color(0xFF0B8F6E)
    AccentTheme.IRIS -> if (dark) Violet to Sky else Color(0xFF6552D0) to Color(0xFF147FA8)
    AccentTheme.EMBER -> if (dark) Gold to Coral else Color(0xFFA66A12) to Color(0xFFB04D2A)
}

fun momentumColors(dark: Boolean, accentTheme: AccentTheme): MomentumColors {
    val (accent, secondary) = accentPair(accentTheme, dark)
    return if (dark) {
        MomentumColors(
            background = DarkBackground,
            surface = DarkSurface,
            surfaceElevated = DarkSurfaceElevated,
            surfaceHighest = DarkSurfaceHighest,
            outline = DarkOutline,
            outlineSoft = DarkOutlineSoft,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textMuted = DarkTextMuted,
            accent = accent,
            accentDeep = accent.copy(alpha = 0.16f),
            secondaryAccent = secondary,
            achievementViolet = if (accentTheme == AccentTheme.IRIS) Violet else Violet,
            achievementGold = Gold,
            onAccent = Color(0xFF04140F),
            error = ErrorRed,
            warning = Gold,
            success = Mint,
            isDark = true,
        )
    } else {
        MomentumColors(
            background = Color(0xFFF4F7F9),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEAF0F4),
            surfaceHighest = Color(0xFFDFE9EF),
            outline = Color(0xFFC8D5DE),
            outlineSoft = Color(0xFFE2EAF0),
            textPrimary = Color(0xFF0A141C),
            textSecondary = Color(0xFF4A5C6A),
            textMuted = Color(0xFF71828F),
            accent = accent,
            accentDeep = accent.copy(alpha = 0.12f),
            secondaryAccent = secondary,
            achievementViolet = Color(0xFF6552D0),
            achievementGold = Color(0xFFA66A12),
            onAccent = Color(0xFFFFFFFF),
            error = Color(0xFFC33B50),
            warning = Color(0xFF9A610A),
            success = Color(0xFF087A5D),
            isDark = false,
        )
    }
}

val LocalMomentumColors = staticCompositionLocalOf {
    momentumColors(dark = true, accentTheme = AccentTheme.MOMENTUM)
}

object MomentumBrand {
    const val NAME = "MOMENTUM"
    const val TAGLINE = "One moment at a time."
    const val DEMO_EMAIL = "alex.morgan@demo.momentum.app"
}
