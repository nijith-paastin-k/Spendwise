package com.example.spendwise.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.ui.theme.AppToastMessage
import com.example.spendwise.ui.theme.AppToastType
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseFontWeights
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.theme.SpendwiseToastDefaults
import kotlinx.coroutines.delay

private data class ToastStyle(
    val containerColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun SpendwiseToastHost(
    modifier: Modifier = Modifier,
    bottomOffset: Dp = 0.dp
) {
    val resources = LocalResources.current
    val isDark = MaterialTheme.colorScheme.background.luminance() <
        SpendwiseToastDefaults.darkBackgroundLuminanceThreshold
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var activeToast by remember { mutableStateOf<Pair<AppToastMessage, String>?>(null) }
    val animatedBottomOffset by animateDpAsState(
        targetValue = if (isImeVisible) 0.dp else bottomOffset,
        label = SpendwiseToastDefaults.bottomOffsetAnimationLabel
    )

    LaunchedEffect(Unit) {
        AppToast.events.collect { event ->
            val resolvedText = event.message?.takeIf(String::isNotBlank)
                ?: event.messageRes?.let { res ->
                    event.argumentRes?.let { arg ->
                        resources.getString(res, resources.getString(arg))
                    } ?: resources.getString(res)
                }
            if (!resolvedText.isNullOrBlank()) {
                activeToast = event to resolvedText
            }
        }
    }

    LaunchedEffect(activeToast) {
        val current = activeToast ?: return@LaunchedEffect
        val duration = when (current.first.type) {
            AppToastType.SUCCESS -> SpendwiseToastDefaults.successDuration
            AppToastType.INFO -> SpendwiseToastDefaults.infoDuration
            AppToastType.WARNING -> SpendwiseToastDefaults.warningDuration
            AppToastType.ERROR -> SpendwiseToastDefaults.errorDuration
        }
        delay(duration)
        activeToast = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(
                start = SpendwiseSpacing.md,
                end = SpendwiseSpacing.md,
                top = SpendwiseSpacing.sm,
                bottom = animatedBottomOffset + SpendwiseSpacing.sm
            ),
        contentAlignment = SpendwiseToastDefaults.alignment
    ) {
        val current = activeToast
        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            if (current != null) {
                val event = current.first
                val text = current.second
                val style = rememberToastStyle(event.type)
                val glassAlpha = if (isDark) {
                    SpendwiseToastDefaults.glassSurfaceDarkAlpha
                } else {
                    SpendwiseToastDefaults.glassSurfaceLightAlpha
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(SpendwiseDimensions.navElevation, SpendwiseShapes.input)
                        .clip(SpendwiseShapes.input)
                        .background(style.containerColor.copy(alpha = glassAlpha))
                        .background(spendwiseGlassSheen(isDark = isDark))
                        .border(
                            SpendwiseDimensions.hairline,
                            spendwiseGlassBorder(isDark = isDark, accentColor = style.accentColor),
                            SpendwiseShapes.input
                        )
                        .testTag(style.testTag)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .clickable { activeToast = null }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = SpendwiseSpacing.md,
                                vertical = SpendwiseSpacing.sm
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(SpendwiseDimensions.sectionIconBadge)
                                .clip(CircleShape)
                                .background(style.accentColor.copy(alpha = 0.18f))
                                .border(
                                    SpendwiseDimensions.hairline,
                                    style.accentColor.copy(alpha = SpendwiseToastDefaults.borderAlpha),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                tint = style.accentColor,
                                modifier = Modifier.size(SpendwiseDimensions.iconSm)
                            )
                        }
                        Text(
                            text = text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = SpendwiseFontWeights.medium,
                            color = style.contentColor,
                            maxLines = SpendwiseToastDefaults.maxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.toast_dismiss_accessibility),
                            tint = style.contentColor.copy(
                                alpha = SpendwiseToastDefaults.dismissIconAlpha
                            ),
                            modifier = Modifier.size(SpendwiseDimensions.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberToastStyle(type: AppToastType): ToastStyle {
    val isDark = MaterialTheme.colorScheme.background.luminance() <
        SpendwiseToastDefaults.darkBackgroundLuminanceThreshold
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    return when (type) {
        AppToastType.SUCCESS -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            accentColor = MaterialTheme.colorScheme.tertiary,
            icon = Icons.Filled.CheckCircle,
            testTag = SpendwiseToastDefaults.successTestTag
        )
        AppToastType.INFO -> {
            val accent = colorResource(
                if (isDark) R.color.information_dark else R.color.information_light
            )
            val alpha = if (isDark) {
                SpendwiseToastDefaults.infoDarkContainerAlpha
            } else {
                SpendwiseToastDefaults.infoLightContainerAlpha
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Info,
                testTag = SpendwiseToastDefaults.infoTestTag
            )
        }
        AppToastType.WARNING -> {
            val accent = colorResource(
                if (isDark) R.color.warning_dark else R.color.warning_light
            )
            val alpha = if (isDark) {
                SpendwiseToastDefaults.warningDarkContainerAlpha
            } else {
                SpendwiseToastDefaults.warningLightContainerAlpha
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Warning,
                testTag = SpendwiseToastDefaults.warningTestTag
            )
        }
        AppToastType.ERROR -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            accentColor = MaterialTheme.colorScheme.error,
            icon = SpendwiseGlyphs.errorCircle,
            testTag = SpendwiseToastDefaults.errorTestTag
        )
    }
}
