package com.momentum.app.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.momentum.app.BuildConfig
import com.momentum.app.core.design.DemoModeBanner
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackTopBar
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumLogo
import com.momentum.app.core.design.MomentumMark
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPrimaryButton
import com.momentum.app.core.design.MomentumSecondaryButton
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.core.design.MomentumTextField
import com.momentum.app.core.design.MomentumErrorNotice
import com.momentum.app.core.design.MomentumSuccessNotice
import com.momentum.app.core.design.PulsingLiveDot
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.feature.app.AppViewModel
import com.momentum.app.feature.app.simpleViewModelFactory

private object AuthRoutes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val SIGN_UP = "signup"
    const val FORGOT = "forgot"
}

@Composable
fun AuthFlow(
    app: AppViewModel,
    container: AppContainer,
    onEnterDemo: (DemoScenario) -> Unit,
) {
    val viewModel: AuthViewModel = viewModel(
        factory = simpleViewModelFactory { AuthViewModel(container, app) },
    )
    val navController = rememberNavController()
    val state by viewModel.state.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = AuthRoutes.WELCOME,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
    ) {
        composable(AuthRoutes.WELCOME) {
            WelcomeScreen(
                cloudConfigured = viewModel.isCloudConfigured,
                onSignUp = {
                    viewModel.clearMessages()
                    navController.navigate(AuthRoutes.SIGN_UP)
                },
                onLogIn = {
                    viewModel.clearMessages()
                    navController.navigate(AuthRoutes.LOGIN)
                },
                onForgot = {
                    viewModel.clearMessages()
                    navController.navigate(AuthRoutes.FORGOT)
                },
                onEnterDemo = onEnterDemo,
            )
        }
        composable(AuthRoutes.LOGIN) {
            LoginScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSignIn = { email, password ->
                    viewModel.signIn(email, password) { }
                },
                onForgot = {
                    viewModel.clearMessages()
                    navController.navigate(AuthRoutes.FORGOT)
                },
                onSignUp = {
                    viewModel.clearMessages()
                    navController.navigate(AuthRoutes.SIGN_UP)
                },
            )
        }
        composable(AuthRoutes.SIGN_UP) {
            SignUpScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSignUp = { email, password, confirmation ->
                    viewModel.signUp(email, password, confirmation) { }
                },
                onLogIn = {
                    viewModel.clearMessages()
                    navController.popBackStack(AuthRoutes.WELCOME, inclusive = false)
                    navController.navigate(AuthRoutes.LOGIN)
                },
            )
        }
        composable(AuthRoutes.FORGOT) {
            ForgotPasswordScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSend = viewModel::sendPasswordReset,
                onLogIn = {
                    viewModel.clearMessages()
                    navController.popBackStack(AuthRoutes.WELCOME, inclusive = false)
                    navController.navigate(AuthRoutes.LOGIN)
                },
            )
        }
    }
}

@Composable
fun ResetPasswordRoute(
    app: AppViewModel,
    container: AppContainer,
    onFinished: () -> Unit,
) {
    val viewModel: AuthViewModel = viewModel(
        factory = simpleViewModelFactory { AuthViewModel(container, app) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    ResetPasswordScreen(
        state = state,
        onBack = {
            app.clearPasswordRecovery()
            onFinished()
        },
        onUpdate = { password, confirmation ->
            viewModel.updatePassword(password, confirmation) {
                onFinished()
            }
        },
    )
}

@Composable
private fun WelcomeScreen(
    cloudConfigured: Boolean,
    onSignUp: () -> Unit,
    onLogIn: () -> Unit,
    onForgot: () -> Unit,
    onEnterDemo: (DemoScenario) -> Unit,
) {
    val colors = LocalMomentumColors.current
    var showDemoChooser by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp)
            .testTag("screen.welcome"),
    ) {
        Spacer(Modifier.height(22.dp))
        MomentumLogo(markSize = 40.dp, animateMark = true, showTagline = true)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(34.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulsingLiveDot()
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "A PRIVATE SPACE TO KEEP GOING",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = 1.4.sp,
                        ),
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Your progress,\nmeasured honestly.",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 44.sp,
                    lineHeight = 49.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.6).sp,
                ),
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "No scores to chase. No shame spirals. Just a timestamp-true record of the moments you choose to keep going.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(28.dp))

            FeatureRow(
                icon = {
                    Icon(Icons.Outlined.Timer, null, tint = colors.accent, modifier = Modifier.size(19.dp))
                },
                title = "A timer you can trust",
                body = "Your streak is calculated from time, not taps. Close the app, restart your phone — the truth stays the same.",
            )
            Spacer(Modifier.height(18.dp))
            FeatureRow(
                icon = {
                    Icon(Icons.Outlined.History, null, tint = colors.secondaryAccent, modifier = Modifier.size(19.dp))
                },
                title = "A record without judgment",
                body = "Every chapter is kept. A reset ends a streak; it never erases the person who lived it.",
            )
            Spacer(Modifier.height(18.dp))
            FeatureRow(
                icon = {
                    Icon(Icons.Outlined.Lock, null, tint = colors.achievementGold, modifier = Modifier.size(19.dp))
                },
                title = "Yours, quietly",
                body = "No feeds, no followers, no ads. Session tokens are encrypted on device and protected by row-level security in the cloud.",
            )

            if (!cloudConfigured) {
                Spacer(Modifier.height(24.dp))
                MomentumNotice(
                    title = "Cloud sync isn’t configured in this build",
                    message = if (BuildConfig.DEBUG) {
                        "You can still explore every screen with temporary demo data. Real accounts require SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY. See the README for setup."
                    } else {
                        "Real accounts require a Supabase project. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY, then rebuild. See the README."
                    },
                    tone = colors.warning,
                    icon = Icons.Outlined.CloudOff,
                )
            }
            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(12.dp))
                DemoModeBanner()
                Spacer(Modifier.height(10.dp))
                MomentumSecondaryButton(
                    text = "Explore demo mode",
                    onClick = { showDemoChooser = true },
                    icon = Icons.Outlined.Science,
                )
            }
            Spacer(Modifier.height(28.dp))
        }

        Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
            MomentumPrimaryButton(
                text = "Create a private account",
                onClick = onSignUp,
                icon = Icons.Rounded.ArrowForward,
                modifier = Modifier.testTag("welcome.signup"),
            )
            Spacer(Modifier.height(10.dp))
            MomentumSecondaryButton(
                text = "I already have an account",
                onClick = onLogIn,
                modifier = Modifier.testTag("welcome.login"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MomentumTextAction(text = "Forgot password?", onClick = onForgot)
            }
        }
    }

    if (showDemoChooser) {
        DemoChooserDialog(
            onDismiss = { showDemoChooser = false },
            onSelect = { scenario ->
                showDemoChooser = false
                onEnterDemo(scenario)
            },
        )
    }
}

@Composable
private fun FeatureRow(
    icon: @Composable () -> Unit,
    title: String,
    body: String,
) {
    val colors = LocalMomentumColors.current
    Row {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.82f)),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}

@Composable
private fun DemoChooserDialog(
    onDismiss: () -> Unit,
    onSelect: (DemoScenario) -> Unit,
) {
    val colors = LocalMomentumColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(Icons.Outlined.Science, contentDescription = null, tint = colors.secondaryAccent)
        },
        title = {
            Text("Explore MOMENTUM", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column {
                Text(
                    "Choose where to begin. Demo data lives only in memory — it is never uploaded and disappears when you leave demo mode or close the app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(16.dp))
                DemoChoiceRow(
                    title = "Full journey",
                    body = "A 23-day streak, months of history, and achievements.",
                    onClick = { onSelect(DemoScenario.Full) },
                )
                Spacer(Modifier.height(10.dp))
                DemoChoiceRow(
                    title = "Onboarding",
                    body = "Start from the welcome flow as a new person.",
                    onClick = { onSelect(DemoScenario.Onboarding) },
                )
                Spacer(Modifier.height(10.dp))
                DemoChoiceRow(
                    title = "Streak setup",
                    body = "Try starting a streak with now or a backdated moment.",
                    onClick = { onSelect(DemoScenario.StreakSetup) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DemoChoiceRow(
    title: String,
    body: String,
    onClick: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .testTag("demo.${title.lowercase().replace(' ', '-')}")
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        TextButton(onClick = onClick) { Text("Open") }
    }
}

@Composable
private fun AuthHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    MomentumBackTopBar(title = "", onBack = onBack)
    Spacer(Modifier.height(12.dp))
    MomentumMark(modifier = Modifier.size(42.dp), animate = false)
    Spacer(Modifier.height(18.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineLarge,
        color = colors.textPrimary,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
    )
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun LoginScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onForgot: () -> Unit,
    onSignUp: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .testTag("screen.login"),
    ) {
        AuthHeader(
            title = "Welcome back",
            subtitle = "Your chapter is exactly where you left it. Sign in to keep going.",
            onBack = onBack,
        )
        MomentumTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            keyboardType = KeyboardType.Email,
            isError = state.validation.emailError != null,
            supportingText = state.validation.emailError,
            testTag = "auth.email",
        )
        Spacer(Modifier.height(14.dp))
        MomentumTextField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = { onSignIn(email, password) },
            isError = state.validation.passwordError != null,
            supportingText = state.validation.passwordError,
            testTag = "auth.password",
        )
        Spacer(Modifier.height(14.dp))
        MomentumErrorNotice(state.error)
        MomentumSuccessNotice(state.info)
        Spacer(Modifier.height(18.dp))
        MomentumPrimaryButton(
            text = "Sign in",
            onClick = { onSignIn(email, password) },
            loading = state.busy,
            modifier = Modifier.testTag("auth.signin"),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MomentumTextAction(text = "Forgot password?", onClick = onForgot)
            MomentumTextAction(text = "Create account", onClick = onSignUp)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SignUpScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onSignUp: (String, String, String) -> Unit,
    onLogIn: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .testTag("screen.signup"),
    ) {
        AuthHeader(
            title = "Begin quietly",
            subtitle = "One private account, one honest record. We never post, share, or sell your progress.",
            onBack = onBack,
        )
        MomentumTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            keyboardType = KeyboardType.Email,
            isError = state.validation.emailError != null,
            supportingText = state.validation.emailError,
            testTag = "auth.email",
        )
        Spacer(Modifier.height(14.dp))
        MomentumTextField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            isError = state.validation.passwordError != null,
            supportingText = state.validation.passwordError ?: "At least 8 characters, with a letter and a number.",
            testTag = "auth.password",
        )
        Spacer(Modifier.height(14.dp))
        MomentumTextField(
            value = confirmation,
            onValueChange = { confirmation = it },
            label = "Confirm password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = { onSignUp(email, password, confirmation) },
            isError = state.validation.confirmPasswordError != null,
            supportingText = state.validation.confirmPasswordError,
            testTag = "auth.confirm",
        )
        Spacer(Modifier.height(14.dp))
        MomentumErrorNotice(state.error)
        if (state.confirmationSentTo != null) {
            MomentumNotice(
                title = "Check your inbox",
                message = state.info ?: "",
                tone = LocalMomentumColors.current.accent,
                icon = Icons.Outlined.Email,
            )
            Spacer(Modifier.height(12.dp))
        }
        MomentumPrimaryButton(
            text = "Create account",
            onClick = { onSignUp(email, password, confirmation) },
            loading = state.busy,
            modifier = Modifier.testTag("auth.create"),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            MomentumTextAction(text = "Already have an account? Sign in", onClick = onLogIn)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ForgotPasswordScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onLogIn: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    var email by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .testTag("screen.forgot"),
    ) {
        AuthHeader(
            title = "Find your way back",
            subtitle = "We’ll send a one-time link so you can choose a new password. Your history stays untouched.",
            onBack = onBack,
        )
        MomentumTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done,
            onImeAction = { onSend(email) },
            isError = state.validation.emailError != null,
            supportingText = state.validation.emailError,
            testTag = "auth.email",
        )
        Spacer(Modifier.height(14.dp))
        MomentumErrorNotice(state.error)
        AnimatedVisibility(visible = state.info != null) {
            MomentumNotice(
                title = "Link requested",
                message = state.info.orEmpty(),
                tone = colors.accent,
                icon = Icons.Outlined.Email,
            )
        }
        Spacer(Modifier.height(18.dp))
        MomentumPrimaryButton(
            text = "Send reset link",
            onClick = { onSend(email) },
            loading = state.busy,
            modifier = Modifier.testTag("auth.send-reset"),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            MomentumTextAction(text = "Back to sign in", onClick = onLogIn)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ResetPasswordScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onUpdate: (String, String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .testTag("screen.reset-password"),
    ) {
        AuthHeader(
            title = "Choose a new password",
            subtitle = "You’re signed in through a secure recovery link. Set a password you’ll remember.",
            onBack = onBack,
        )
        MomentumTextField(
            value = password,
            onValueChange = { password = it },
            label = "New password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            isError = state.validation.passwordError != null,
            supportingText = state.validation.passwordError,
        )
        Spacer(Modifier.height(14.dp))
        MomentumTextField(
            value = confirmation,
            onValueChange = { confirmation = it },
            label = "Confirm new password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = { onUpdate(password, confirmation) },
            isError = state.validation.confirmPasswordError != null,
            supportingText = state.validation.confirmPasswordError,
        )
        Spacer(Modifier.height(14.dp))
        MomentumErrorNotice(state.error)
        Spacer(Modifier.height(18.dp))
        MomentumPrimaryButton(
            text = "Save new password",
            onClick = { onUpdate(password, confirmation) },
            loading = state.busy,
        )
        Spacer(Modifier.height(24.dp))
    }
}
