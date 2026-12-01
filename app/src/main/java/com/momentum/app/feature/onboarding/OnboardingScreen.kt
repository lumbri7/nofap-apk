package com.momentum.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momentum.app.BuildConfig
import com.momentum.app.core.design.DemoModeBanner
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumErrorNotice
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumLogo
import com.momentum.app.core.design.MomentumMark
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.core.design.MomentumPrimaryButton
import com.momentum.app.core.design.MomentumTextField
import com.momentum.app.core.design.MomentumTextAction
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.zoneOrSystem
import com.momentum.app.feature.app.AppViewModel
import com.momentum.app.feature.app.simpleViewModelFactory
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun OnboardingScreen(
    app: AppViewModel,
    container: AppContainer,
    onFinished: () -> Unit,
) {
    val viewModel: OnboardingViewModel = viewModel(
        factory = simpleViewModelFactory { OnboardingViewModel(container, app) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalMomentumColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 24.dp)
            .testTag("screen.onboarding"),
    ) {
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MomentumLogo(markSize = 30.dp)
            Spacer(Modifier.weight(1f))
            StepDots(step = state.step, total = state.totalSteps)
        }

        AnimatedContent(
            targetState = state.step,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            modifier = Modifier.weight(1f),
            label = "onboardingStep",
        ) { step ->
            if (step == 0) {
                OnboardingValues()
            } else {
                OnboardingIdentity(
                    name = state.displayName,
                    onNameChange = viewModel::updateName,
                    error = state.error,
                )
            }
        }

        if (BuildConfig.DEBUG) {
            DemoModeBanner()
            Spacer(Modifier.height(10.dp))
        }

        MomentumErrorNotice(state.error.takeIf { state.step == 1 })
        if (state.step == 0) {
            MomentumPrimaryButton(
                text = "Continue",
                onClick = viewModel::next,
                modifier = Modifier.testTag("onboarding.continue"),
            )
            Spacer(Modifier.height(8.dp))
        } else {
            MomentumPrimaryButton(
                text = "Enter MOMENTUM",
                onClick = { viewModel.finish(onFinished) },
                loading = state.busy,
                modifier = Modifier.testTag("onboarding.finish"),
            )
            Spacer(Modifier.height(4.dp))
            MomentumTextAction(
                text = "Back",
                onClick = viewModel::back,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun StepDots(step: Int, total: Int) {
    val colors = LocalMomentumColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .size(width = if (index == step) 22.dp else 7.dp, height = 7.dp)
                    .clip(CircleShape)
                    .background(if (index <= step) colors.accent else colors.surfaceHighest)
                    .animateContentSize(),
            )
        }
    }
}

@Composable
private fun OnboardingValues() {
    val colors = LocalMomentumColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 28.dp),
    ) {
        MomentumEyebrow("A quiet beginning")
        Spacer(Modifier.height(14.dp))
        Text(
            text = "This is not a\npunishment.",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 46.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.6).sp,
            ),
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "It’s a place to return to.",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.accent,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "MOMENTUM keeps an honest record of the chapters you choose to live without the thing that was taking from you. The timer counts real time. The history holds every chapter, not only the wins.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(30.dp))
        ValueRow(
            icon = Icons.Outlined.History,
            title = "Keep the whole story",
            body = "A reset ends a streak. It does not erase a single day you already lived. Your history stays intact.",
            tint = colors.secondaryAccent,
        )
        Spacer(Modifier.height(20.dp))
        ValueRow(
            icon = Icons.Outlined.Spa,
            title = "No shame, ever",
            body = "No red warnings, no streak-loss threats. Just a clear next moment and the freedom to begin again.",
            tint = colors.accent,
        )
        Spacer(Modifier.height(20.dp))
        ValueRow(
            icon = Icons.Outlined.Lock,
            title = "Private by design",
            body = "This is not a social network. There is no feed, no sharing, and no third-party analytics.",
            tint = colors.achievementGold,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ValueRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    val colors = LocalMomentumColors.current
    Row {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(tint.copy(alpha = 0.16f), colors.surfaceElevated.copy(alpha = 0.7f))
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}

@Composable
private fun OnboardingIdentity(
    name: String,
    onNameChange: (String) -> Unit,
    error: String?,
) {
    val colors = LocalMomentumColors.current
    val zone = ZoneId.systemDefault()
    val zoneLabel = "${zone.getDisplayName(TextStyle.FULL, Locale.getDefault())} · ${zone.id}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 28.dp),
    ) {
        MomentumMark(modifier = Modifier.size(58.dp), animate = true)
        Spacer(Modifier.height(24.dp))
        MomentumEyebrow("One last thing")
        Spacer(Modifier.height(12.dp))
        Text(
            text = "What should we\ncall you?",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.4).sp,
            ),
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "A first name or a chosen name is perfect. It appears only on your own device and in your private account.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(26.dp))
        MomentumTextField(
            value = name,
            onValueChange = onNameChange,
            label = "Display name",
            placeholder = "Alex",
            isError = error != null,
            supportingText = error,
            testTag = "onboarding.name",
        )
        Spacer(Modifier.height(22.dp))
        MomentumNotice(
            title = "Your timezone",
            message = "$zoneLabel\n\nEvery streak saves the IANA timezone it began in, so month and year milestones stay accurate when you travel, move, or the clocks change.",
            tone = colors.secondaryAccent,
            icon = Icons.Outlined.History,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "You can change your current timezone later in Settings. Saved chapters keep the timezone they began in.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
        Spacer(Modifier.height(26.dp))
    }
}
