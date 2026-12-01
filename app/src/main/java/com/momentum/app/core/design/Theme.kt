package com.momentum.app.core.design

import android.app.Activity
import android.animation.ValueAnimator
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.ThemeMode

val LocalMomentumSettings = staticCompositionLocalOf { AppSettings.Default }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalReduceMotion = staticCompositionLocalOf { false }

private val MomentumShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun MomentumTheme(
    settings: AppSettings = AppSettings.Default,
    content: @Composable () -> Unit,
) {
    val dark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = remember(dark, settings.accentTheme) {
        momentumColors(dark = dark, accentTheme = settings.accentTheme)
    }
    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentDeep,
                onPrimaryContainer = palette.accent,
                secondary = palette.secondaryAccent,
                onSecondary = palette.onAccent,
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.achievementViolet,
                onTertiary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.outline,
                outlineVariant = palette.outlineSoft,
                error = palette.error,
                onError = Color(0xFF22060A),
                errorContainer = palette.error.copy(alpha = 0.16f),
                onErrorContainer = palette.error,
                scrim = Color.Black,
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentDeep,
                onPrimaryContainer = palette.accent,
                secondary = palette.secondaryAccent,
                onSecondary = palette.onAccent,
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.achievementViolet,
                onTertiary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.outline,
                outlineVariant = palette.outlineSoft,
                error = palette.error,
                onError = Color.White,
                errorContainer = palette.error.copy(alpha = 0.12f),
                onErrorContainer = palette.error,
                scrim = Color.Black,
            )
        }
    }

    val view = LocalView.current
    val reduceMotion = remember { !ValueAnimator.areAnimatorsEnabled() }
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalMomentumColors provides palette,
        LocalMomentumSettings provides settings,
        LocalHapticsEnabled provides settings.hapticsEnabled,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MomentumTypography,
            shapes = MomentumShapes,
            content = content,
        )
    }
}
