package com.momentum.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentum.app.BuildConfig
import com.momentum.app.core.design.LocalMomentumColors
import com.momentum.app.core.design.MomentumBackTopBar
import com.momentum.app.core.design.MomentumCard
import com.momentum.app.core.design.MomentumEyebrow
import com.momentum.app.core.design.MomentumNotice
import com.momentum.app.feature.app.AppUiState

@Composable
fun PrivacyScreen(
    state: AppUiState,
    onBack: () -> Unit,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .testTag("screen.privacy"),
    ) {
        MomentumBackTopBar(title = "Privacy & data", onBack = onBack)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Your record belongs to you.",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "MOMENTUM is a private record, not a social product. This page explains exactly what the app stores, where it lives, and what you can do with it.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(22.dp))

        PrivacySection(
            icon = Icons.Outlined.Visibility,
            title = "What is stored",
            tint = colors.secondaryAccent,
        ) {
            PrivacyLine("Your email address, for sign-in and account recovery.")
            PrivacyLine("A display name and current timezone.")
            PrivacyLine("Every chapter: start time in UTC, original IANA timezone, end time, and end reason.")
            PrivacyLine("Every reset: when it happened, when you recorded it, and any note you chose to add.")
            PrivacyLine("Your theme, clock, precision, and haptics settings, stored on this device.")
        }
        Spacer(Modifier.height(14.dp))

        PrivacySection(
            icon = Icons.Outlined.Lock,
            title = "Where it lives",
            tint = colors.accent,
        ) {
            PrivacyLine(
                if (state.isDemo) {
                    "Right now you are in demo mode. Everything is held in memory on this device, is never uploaded, and disappears when you leave or close the app."
                } else if (state.cloudConfigured) {
                    "Your account and history are stored in your Supabase project (Auth and Postgres). Requests use your user ID from the signed-in session; the app never sends a user ID to prove who it is."
                } else {
                    "Cloud sync is not configured in this build. No account data is uploaded anywhere. Session storage and offline cache remain app-private on this device."
                }
            )
            PrivacyLine("Supabase access and refresh tokens are encrypted with an AES/GCM key in the Android Keystore. Plain-text tokens are never written to disk.")
            PrivacyLine("A private offline cache keeps your last history and profile readable without a network. It is excluded from Android cloud backups.")
            PrivacyLine("The Android app contains only a publishable Supabase key. A service-role key must never be shipped in an app.")
        }
        Spacer(Modifier.height(14.dp))

        PrivacySection(
            icon = Icons.Outlined.Shield,
            title = "How the cloud is protected",
            tint = colors.achievementViolet,
        ) {
            PrivacyLine("Row-level security limits reads and writes to the signed-in account. Policies derive identity from auth.uid(), never from a client-supplied user ID.")
            PrivacyLine("Streak mutations run through restricted SECURITY DEFINER functions with explicit search_path settings. One active chapter is enforced by a partial unique index as well as the function.")
            PrivacyLine("Account deletion runs through a server-side edge function so the account is removed from Auth and data is removed by database policy. If that function is not deployed, the app reports deletion as unavailable rather than pretending it succeeded.")
        }
        Spacer(Modifier.height(14.dp))

        PrivacySection(
            icon = Icons.Outlined.CloudOff,
            title = "What MOMENTUM never does",
            tint = colors.achievementGold,
        ) {
            PrivacyLine("No feed, followers, likes, leaderboards, or public profiles.")
            PrivacyLine("No ad networks, behavioural trackers, or selling of personal data.")
            PrivacyLine("No shaming notifications, streak-loss threats, or invented progress.")
            PrivacyLine("No auto-starting a new chase after a reset.")
        }
        Spacer(Modifier.height(14.dp))

        PrivacySection(
            icon = Icons.Outlined.FileDownload,
            title = "Your controls",
            tint = colors.accent,
        ) {
            PrivacyLine("Export every chapter and note as JSON or CSV through Android’s system document picker. MOMENTUM does not choose the destination or upload the file.")
            PrivacyLine("Sign out at any time. Signing out does not delete your server history.")
            PrivacyLine("Delete your account in Profile. Deletion is permanent and server-side; an unconfigured build shows an unavailable state.")
            PrivacyLine("Backdating is disclosed wherever it is offered. You decide the honest start moment; future times are rejected.")
        }
        Spacer(Modifier.height(14.dp))

        if (state.isDemo) {
            MomentumNotice(
                title = "Demo data is temporary",
                message = "You are exploring a local demonstration. Nothing here syncs, and closing the app or leaving demo mode resets it. No fake cloud success is shown.",
                tone = colors.secondaryAccent,
            )
            Spacer(Modifier.height(14.dp))
        }

        MomentumCard(contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surfaceHighest.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Shield, null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        "Plain-language summary",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        "MOMENTUM ${BuildConfig.VERSION_NAME} · No third-party analytics or ads",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = colors.textMuted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "This screen is a product-level privacy summary, not a jurisdiction-specific legal policy. If you publish MOMENTUM to a store, add your own privacy policy URL and complete the store’s data-safety disclosures.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun PrivacySection(
    icon: ImageVector,
    title: String,
    tint: androidx.compose.ui.graphics.Color,
    content: @Composable () -> Unit,
) {
    val colors = LocalMomentumColors.current
    MomentumCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tint.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(9.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        }
        Spacer(Modifier.height(11.dp))
        content()
    }
}

@Composable
private fun PrivacyLine(text: String) {
    val colors = LocalMomentumColors.current
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            "•",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.accent,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            lineHeight = 19.sp,
        )
    }
}
