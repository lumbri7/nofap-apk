package com.momentum.app.feature.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackground
import com.momentum.app.core.design.MomentumMark
import com.momentum.app.core.design.MomentumTheme
import com.momentum.app.core.design.PulsingLiveDot
import com.momentum.app.di.AppContainer
import com.momentum.app.feature.auth.AuthFlow
import com.momentum.app.feature.auth.ResetPasswordRoute
import com.momentum.app.feature.main.MainScaffold
import com.momentum.app.feature.onboarding.OnboardingScreen
import com.momentum.app.feature.relapse.RecoveryScreen
import com.momentum.app.feature.relapse.RelapseScreen
import com.momentum.app.feature.setup.StreakSetupScreen

private object RootRoutes {
    const val LOADING = "loading"
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val SETUP = "setup"
    const val MAIN = "main"
    const val RELAPSE = "relapse"
    const val RECOVERY = "recovery"
    const val RESET_PASSWORD = "reset-password"
}

@Composable
fun MomentumApp(
    container: AppContainer,
    deepLink: String? = null,
) {
    val app: AppViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = simpleViewModelFactory { AppViewModel(container) },
    )
    val state by app.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        app.onResume()
    }

    if (deepLink != null) {
        LaunchedEffect(deepLink) {
            app.handleDeepLink(deepLink)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.dataError) {
        val message = state.dataError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        app.clearError()
    }

    MomentumTheme(settings = state.settings) {
        MomentumBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                RootNavigation(
                    app = app,
                    container = container,
                    state = state,
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun RootNavigation(
    app: AppViewModel,
    container: AppContainer,
    state: AppUiState,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    val activity = LocalContext.current as? Activity

    val goToMain: () -> Unit = {
        navController.navigate(RootRoutes.MAIN) {
            popUpTo(RootRoutes.LOADING) { inclusive = false }
            launchSingleTop = true
        }
    }

    val targetRoute = when {
        state.passwordRecovery -> RootRoutes.RESET_PASSWORD
        state.phase == AppPhase.LOADING -> RootRoutes.LOADING
        state.phase == AppPhase.SIGNED_OUT -> RootRoutes.AUTH
        state.phase == AppPhase.ONBOARDING -> RootRoutes.ONBOARDING
        state.phase == AppPhase.NEEDS_SETUP -> RootRoutes.SETUP
        else -> RootRoutes.MAIN
    }

    LaunchedEffect(targetRoute) {
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                // Keep the loading destination as a stable root so phase changes never stack
                // auth/onboarding/setup screens underneath the main experience.
                popUpTo(RootRoutes.LOADING) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = RootRoutes.LOADING,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(RootRoutes.LOADING) {
            // The loading destination is a stable phase anchor, not a screen to return to.
            BackHandler { activity?.finish() }
            LoadingScreen()
        }
        composable(RootRoutes.AUTH) {
            // AuthFlow registers its own back handling for login/sign-up/recovery sub-screens;
            // this fallback only applies to the welcome screen, where back leaves the app.
            BackHandler { activity?.finish() }
            AuthFlow(
                app = app,
                container = container,
                onEnterDemo = { scenario -> app.enterDemo(scenario) },
            )
        }
        composable(RootRoutes.ONBOARDING) {
            BackHandler { activity?.finish() }
            OnboardingScreen(
                app = app,
                container = container,
                onFinished = { },
            )
        }
        composable(RootRoutes.SETUP) {
            BackHandler {
                if (!navController.popBackStack(RootRoutes.MAIN, inclusive = false)) {
                    activity?.finish()
                }
            }
            StreakSetupScreen(
                app = app,
                container = container,
                onBack = {
                    if (!navController.popBackStack(RootRoutes.MAIN, inclusive = false)) {
                        activity?.finish()
                    }
                },
                onStarted = {
                    goToMain()
                },
            )
        }
        composable(RootRoutes.MAIN) {
            MainScaffold(
                app = app,
                container = container,
                appState = state,
                onRelapse = { navController.navigate(RootRoutes.RELAPSE) },
                onStartNew = { navController.navigate(RootRoutes.SETUP) },
            )
        }
        composable(RootRoutes.RELAPSE) {
            RelapseScreen(
                app = app,
                container = container,
                onClose = { navController.popBackStack() },
                onRecorded = {
                    navController.navigate(RootRoutes.RECOVERY) {
                        popUpTo(RootRoutes.RELAPSE) { inclusive = true }
                    }
                },
            )
        }
        composable(RootRoutes.RECOVERY) {
            RecoveryScreen(
                state = state,
                onHome = {
                    goToMain()
                },
                onBeginNew = { navController.navigate(RootRoutes.SETUP) },
            )
        }
        composable(RootRoutes.RESET_PASSWORD) {
            BackHandler { app.clearPasswordRecovery() }
            ResetPasswordRoute(
                app = app,
                container = container,
                onFinished = { },
            )
        }
    }
}

@Composable
private fun LoadingScreen() {
    val colors = LocalMomentumColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MomentumMark(modifier = Modifier.height(104.dp).fillMaxWidth(0.34f), animate = true)
        Spacer(Modifier.height(24.dp))
        Text(
            text = "MOMENTUM",
            style = MaterialTheme.typography.titleLarge.copy(
                letterSpacing = 5.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            ),
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "One moment at a time.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
        Spacer(Modifier.height(30.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PulsingLiveDot()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Gathering your moments…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
