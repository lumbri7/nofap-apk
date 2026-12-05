package com.momentum.app.feature.main

import android.app.Activity
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.momentum.app.core.design.DemoModeBanner
import com.momentum.app.core.design.LocalHapticsEnabled
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.LocalReduceMotion
import com.momentum.app.core.design.MilestoneBadge
import com.momentum.app.core.design.rememberTrustedNow
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.MilestoneDefinition
import com.momentum.app.domain.model.MilestoneWin
import com.momentum.app.domain.usecase.MilestoneEngine
import com.momentum.app.feature.achievements.AchievementsScreen
import com.momentum.app.feature.app.AppUiState
import com.momentum.app.feature.app.AppViewModel
import com.momentum.app.feature.home.HomeScreen
import com.momentum.app.feature.journey.JourneyScreen
import com.momentum.app.feature.profile.ProfileScreen
import com.momentum.app.feature.settings.PrivacyScreen
import com.momentum.app.feature.settings.SettingsScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private object MainRoutes {
    const val HOME = "home"
    const val JOURNEY = "journey"
    const val ACHIEVEMENTS = "achievements"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
}

private enum class Tab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    HOME(MainRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    JOURNEY(MainRoutes.JOURNEY, "Journey", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    ACHIEVEMENTS(MainRoutes.ACHIEVEMENTS, "Ranks", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
    PROFILE(MainRoutes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person),
}

@Composable
fun MainScaffold(
    app: AppViewModel,
    container: AppContainer,
    appState: AppUiState,
    onRelapse: () -> Unit,
    onStartNew: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = Tab.entries.any { it.route == currentRoute } || currentRoute == null
    val now by rememberTrustedNow(container.timeProvider, appState.settings.showMilliseconds)
    val colors = LocalMomentumColors.current
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    // The timer host is the single live recalculation point. Each tick is a cheap pure evaluation;
    // persistence only happens when a new threshold has actually been crossed.
    LaunchedEffect(appState.activeAttempt?.id, now) {
        app.ensureMilestonesRecorded(now)
    }

    // At a top-level tab, back must leave the app rather than revealing the boot destination.
    // When Settings/Privacy is open, this handler is disabled and the inner NavHost handles back.
    BackHandler(enabled = showBottomBar) {
        if (currentRoute == null || currentRoute == MainRoutes.HOME) {
            activity?.finish()
        } else if (!navController.popBackStack()) {
            activity?.finish()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                MomentumBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp)
                        .navigationBarsPadding(),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (appState.isDemo) {
                DemoModeBanner(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 6.dp, bottom = 2.dp),
                )
            }
            NavHost(
                navController = navController,
                startDestination = MainRoutes.HOME,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
            ) {
                composable(MainRoutes.HOME) {
                    HomeScreen(
                        state = appState,
                        now = now,
                        onRelapse = onRelapse,
                        onStartNew = onStartNew,
                        onOpenJourney = {
                            navController.navigate(MainRoutes.JOURNEY) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAchievements = {
                            navController.navigate(MainRoutes.ACHIEVEMENTS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenProfile = {
                            navController.navigate(MainRoutes.PROFILE) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(MainRoutes.JOURNEY) {
                    JourneyScreen(
                        history = appState.history,
                        now = now,
                        zone = appState.profile?.zoneId ?: java.time.ZoneId.systemDefault(),
                        onViewAchievements = {
                            navController.navigate(MainRoutes.ACHIEVEMENTS) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(MainRoutes.ACHIEVEMENTS) {
                    AchievementsScreen(
                        history = appState.history,
                        now = now,
                        zone = appState.profile?.zoneId ?: java.time.ZoneId.systemDefault(),
                        unlocks = appState.milestoneUnlocks,
                        previewEnabled = appState.isDemo && com.momentum.app.BuildConfig.DEBUG,
                        onPreviewMilestone = app::enterMilestonePreview,
                    )
                }
                composable(MainRoutes.PROFILE) {
                    ProfileScreen(
                        state = appState,
                        now = now,
                        app = app,
                        onOpenSettings = { navController.navigate(MainRoutes.SETTINGS) },
                        onOpenPrivacy = { navController.navigate(MainRoutes.PRIVACY) },
                        onOpenAchievements = {
                            navController.navigate(MainRoutes.ACHIEVEMENTS) {
                                launchSingleTop = true
                            }
                        },
                        onRelapse = onRelapse,
                        onStartNew = onStartNew,
                        onSignOut = { app.signOut() },
                    )
                }
                composable(MainRoutes.SETTINGS) {
                    SettingsScreen(
                        state = appState,
                        app = app,
                        onBack = { navController.popBackStack() },
                        onOpenPrivacy = { navController.navigate(MainRoutes.PRIVACY) },
                    )
                }
                composable(MainRoutes.PRIVACY) {
                    PrivacyScreen(
                        state = appState,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }

    CelebrationHost(
        app = app,
        container = container,
        state = appState,
        now = now,
        onDismiss = { key -> scope.launch { container.settingsRepository.markCelebrationSeen(key) } },
    )
}

@Composable
private fun MomentumBottomBar(
    currentRoute: String?,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.97f))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelect(tab) }
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .width(38.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Box(
                            Modifier
                                .size(width = 34.dp, height = 24.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.13f))
                        )
                    }
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) colors.accent else colors.textMuted,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.2.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) colors.accent else colors.textMuted,
                )
            }
        }
    }
}

/**
 * Shows one calm, one-time celebration per newly earned rank in the active chapter. Unlocks from
 * previous chapters remain visible in Achievements but never interrupt a new chapter. Old local
 * seen-keys are harmless because the new stable ids never collide with the retired catalog.
 */
@Composable
private fun CelebrationHost(
    app: AppViewModel,
    container: AppContainer,
    state: AppUiState,
    now: java.time.Instant,
    onDismiss: (String) -> Unit,
) {
    val seen by container.settingsRepository.seenCelebrations.collectAsStateWithLifecycle(initialValue = emptySet())
    val evaluation = remember(state.history, state.milestoneUnlocks, seen, now) {
        MilestoneEngine.evaluate(state.history, now, state.milestoneUnlocks, seen)
    }
    val activeId = state.activeAttempt?.id
    val candidate = remember(evaluation, activeId, seen) {
        evaluation.records
            .flatMap { record -> record.wins }
            .filter { win -> win.isCurrentAttempt && win.key !in seen }
            .sortedWith(compareBy({ it.unlockedAt }, { it.definition.order }))
            .firstOrNull()
    }
    var dismissedKey by remember { mutableStateOf<String?>(null) }

    if (candidate != null && candidate.key != dismissedKey) {
        MilestoneCelebrationDialog(
            definition = candidate.definition,
            win = candidate,
            onDismiss = {
                dismissedKey = candidate.key
                onDismiss(candidate.key)
            },
        )
    }
}

@Composable
private fun MilestoneCelebrationDialog(
    definition: MilestoneDefinition,
    win: MilestoneWin,
    onDismiss: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    val accent = Color(definition.accentArgb)
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    var entered by remember(win.key) { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (entered || reduceMotion) 1f else 0.84f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 520),
        label = "rankCelebrationScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered || reduceMotion) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 360),
        label = "rankCelebrationAlpha",
    )

    LaunchedEffect(win.key) {
        entered = true
        if (!hapticsEnabled) return@LaunchedEffect
        val feedback = when {
            definition.order >= 9 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                HapticFeedbackConstants.CONFIRM
            definition.order >= 6 -> HapticFeedbackConstants.LONG_PRESS
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(feedback)
    }

    val particleCount = when {
        definition.order >= 9 -> 18
        definition.order >= 6 -> 12
        else -> 8
    }
    val badgeSize = when {
        definition.order >= 9 -> 164.dp
        definition.order >= 6 -> 150.dp
        else -> 136.dp
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (definition.order >= 9) 0.26f else 0.17f),
                            colors.surface,
                            colors.surface,
                        ),
                    )
                )
                .padding(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            CelebrationParticles(
                tint = accent,
                count = particleCount,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(alpha)
                    .scale(scale),
            ) {
                MilestoneBadge(
                    definition = definition,
                    unlocked = true,
                    progress = 1f,
                    modifier = Modifier
                        .size(badgeSize)
                        .testTag("celebration.badge"),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (definition.order == 10) "CONQUEROR REACHED" else "RANK UNLOCKED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 1.8.sp,
                    ),
                    color = accent,
                    modifier = Modifier.testTag("celebration.label"),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = definition.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.testTag("celebration.rank-name"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = definition.condition,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = definition.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Earned ${com.momentum.app.core.time.TimeFormatters.date(
                        win.unlockedAt,
                        com.momentum.app.domain.model.zoneOrSystem(win.attemptTimezone),
                    )}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
                Spacer(Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 14.dp)
                        .testTag("celebration.dismiss"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Keep going",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun CelebrationParticles(
    tint: Color,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val rotation = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "rankCelebrationParticles")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_000),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rankCelebrationParticleRotation",
        )
        animated
    }
    Canvas(modifier = modifier) {
        val centerPoint = center
        val orbit = size.minDimension * 0.33f
        repeat(count) { index ->
            val angle = (index * 360f / count + rotation + index * 17f) * PI / 180.0
            val distance = orbit * (0.92f + (index % 3) * 0.11f)
            drawCircle(
                color = tint.copy(alpha = 0.20f + (index % 4) * 0.07f),
                radius = size.minDimension * (0.006f + (index % 3) * 0.003f),
                center = Offset(
                    centerPoint.x + (cos(angle) * distance).toFloat(),
                    centerPoint.y + (sin(angle) * distance).toFloat(),
                ),
            )
        }
    }
}
