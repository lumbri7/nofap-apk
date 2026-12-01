package com.momentum.app.core.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momentum.app.core.time.TimeSource

@Composable
fun MomentumPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val colors = LocalMomentumColors.current
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "primaryButtonScale",
    )

    Button(
        onClick = {
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (enabled) Modifier.shadow(
                    elevation = 16.dp,
                    shape = shape,
                    ambientColor = colors.accent.copy(alpha = 0.35f),
                    spotColor = colors.accent.copy(alpha = 0.35f),
                ).background(Brush.horizontalGradient(colors.accentGradient), shape)
                else Modifier.background(colors.surfaceHighest, shape)
            )
            .semantics {
                contentDescription?.let { this.contentDescription = it }
                role = Role.Button
            },
        enabled = enabled && !loading,
        shape = shape,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = colors.onAccent,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 15.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.onAccent,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(12.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
fun MomentumSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
) {
    val colors = LocalMomentumColors.current
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val shape = RoundedCornerShape(18.dp)
    OutlinedButton(
        onClick = {
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
        enabled = enabled && !loading,
        shape = shape,
        border = BorderStroke(1.dp, colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface.copy(alpha = 0.52f),
            contentColor = colors.textPrimary,
            disabledContentColor = colors.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 15.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.textSecondary, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun MomentumTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalMomentumColors.current.accent,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun MomentumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentGlow: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalMomentumColors.current
    val shape = RoundedCornerShape(24.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.surface.copy(alpha = if (colors.isDark) 0.94f else 1f),
                        colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.82f else 0.78f),
                    )
                )
            )
            .then(
                if (accentGlow) Modifier.background(
                    Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(200f, -40f),
                        radius = 520f,
                    )
                ) else Modifier
            )
            .then(clickableModifier)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun MomentumSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = LocalMomentumColors.current.textPrimary,
        )
        action?.invoke()
    }
}

@Composable
fun MomentumEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalMomentumColors.current.textMuted,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
        color = color,
    )
}

@Composable
fun MomentumPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalMomentumColors.current.accent,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = if (LocalMomentumColors.current.isDark) 0.12f else 0.10f))
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
            color = color,
        )
    }
}

@Composable
fun MomentumTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    supportingText: String? = null,
    enabled: Boolean = true,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val colors = LocalMomentumColors.current
    var passwordVisible = remember { androidx.compose.runtime.mutableStateOf(false) }
    val visualTransformation: VisualTransformation =
        if (isPassword && !passwordVisible.value) PasswordVisualTransformation() else VisualTransformation.None

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = colors.textMuted) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = colors.textMuted) } },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible.value = !passwordVisible.value }) {
                    Icon(
                        imageVector = if (passwordVisible.value) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (passwordVisible.value) "Hide password" else "Show password",
                        tint = colors.textMuted,
                    )
                }
            }
        } else {
            null
        },
        isError = isError,
        supportingText = supportingText?.let {
            { Text(it, color = if (isError) colors.error else colors.textMuted) }
        },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onDone = { onImeAction?.invoke() },
            onNext = { onImeAction?.invoke() },
            onGo = { onImeAction?.invoke() },
            onSend = { onImeAction?.invoke() },
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface.copy(alpha = 0.75f),
            unfocusedContainerColor = colors.surface.copy(alpha = 0.52f),
            disabledContainerColor = colors.surface.copy(alpha = 0.4f),
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.outline,
            errorBorderColor = colors.error,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textMuted,
            cursorColor = colors.accent,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
        ),
    )
}

@Composable
fun MomentumBackTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = LocalMomentumColors.current.textPrimary,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = LocalMomentumColors.current.textPrimary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun MomentumScreenTitle(
    eyebrow: String?,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (eyebrow != null) {
            MomentumEyebrow(eyebrow)
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = LocalMomentumColors.current.textPrimary,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMomentumColors.current.textSecondary,
            )
        }
    }
}

@Composable
fun DemoModeBanner(modifier: Modifier = Modifier) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Science,
            contentDescription = null,
            tint = colors.secondaryAccent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Demo Mode · Cloud sync not configured · Temporary device-only data",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun SyncStatusChip(
    source: TimeSource,
    isSynchronized: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    val (label, icon, tint) = when {
        source == TimeSource.SERVER && isSynchronized ->
            Triple("Cloud-time synced", Icons.Outlined.CloudDone, colors.accent)
        source == TimeSource.DEMO ->
            Triple("Demo clock · not cloud-synced", Icons.Outlined.Science, colors.secondaryAccent)
        else ->
            Triple("Device clock · cloud time unavailable", Icons.Outlined.CloudOff, colors.warning)
    }
    MomentumPill(text = label, icon = icon, color = tint, modifier = modifier)
}

@Composable
fun MomentumNotice(
    title: String?,
    message: String,
    modifier: Modifier = Modifier,
    tone: Color = LocalMomentumColors.current.secondaryAccent,
    icon: ImageVector = Icons.Outlined.Info,
) {
    val colors = LocalMomentumColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tone.copy(alpha = if (colors.isDark) 0.09f else 0.07f))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(3.dp))
            }
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}

@Composable
fun MomentumErrorNotice(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically(),
    ) {
        if (message != null) {
            MomentumNotice(
                title = null,
                message = message,
                modifier = modifier,
                tone = LocalMomentumColors.current.error,
                icon = Icons.Outlined.Info,
            )
        }
    }
}

@Composable
fun MomentumSuccessNotice(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically(),
    ) {
        if (message != null) {
            MomentumNotice(
                title = null,
                message = message,
                modifier = modifier,
                tone = LocalMomentumColors.current.accent,
                icon = Icons.Outlined.CheckCircle,
            )
        }
    }
}

@Composable
fun MomentumStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    accent: Color = LocalMomentumColors.current.accent,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceElevated.copy(alpha = 0.68f))
            .padding(horizontal = 15.dp, vertical = 14.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp, fontSize = 9.5.sp),
            color = colors.textMuted,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            maxLines = 1,
        )
        if (caption != null) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
            )
        }
    }
}

@Composable
fun MomentumEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface.copy(alpha = 0.6f))
            .padding(horizontal = 22.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(colors.accent.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

@Composable
fun LockedBadgeOverlay(modifier: Modifier = Modifier) {
    val colors = LocalMomentumColors.current
    Box(
        modifier = modifier
            .size(28.dp)
            .background(colors.surface.copy(alpha = 0.92f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Lock,
            contentDescription = "Locked",
            tint = colors.textMuted,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
fun MomentumLoadingState(
    label: String = "Gathering your moments…",
    modifier: Modifier = Modifier,
) {
    val colors = LocalMomentumColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = colors.accent,
            strokeWidth = 2.5.dp,
        )
        Spacer(Modifier.height(14.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
    }
}
