package com.example.finvault.presentation.utils

import android.content.Context
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletCalculations
import com.example.finvault.domain.model.WalletSummary
import com.example.finvault.domain.model.WalletType
import com.example.finvault.domain.usecase.DisplayTransaction
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

@Composable
fun VisibilityGlyph(
    visible: Boolean,
    modifier: Modifier = Modifier,
    tint: Color
) {
    Canvas(modifier = modifier.size(FinVaultDimensions.icon)) {
        val scale = size.width / 24f
        val eye = Path().apply {
            moveTo(2.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 3f * scale, 21.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 21f * scale, 2.5f * scale, 12f * scale)
        }
        drawPath(
            path = eye,
            color = tint,
            style = Stroke(width = FinVaultDimensions.eyeStroke.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = tint,
            radius = 3f * scale,
            center = Offset(12f * scale, 12f * scale),
            style = Stroke(width = FinVaultDimensions.eyeStroke.toPx())
        )
        if (!visible) {
            drawLine(
                color = tint,
                start = Offset(4f * scale, 20f * scale),
                end = Offset(20f * scale, 4f * scale),
                strokeWidth = FinVaultDimensions.eyeStroke.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun isFinVaultDarkSurface(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < FinVaultGlassDefaults.DARK_BACKGROUND_LUMINANCE_THRESHOLD

@Composable
fun finvaultGlassBorder(
    isDark: Boolean = isFinVaultDarkSurface(),
    accentColor: Color? = null
): Brush {
    val highlight = if (isDark) {
        Color.White.copy(alpha = FinVaultGlassDefaults.BORDER_DARK_HIGHLIGHT_ALPHA)
    } else {
        Color.White.copy(alpha = FinVaultGlassDefaults.BORDER_LIGHT_HIGHLIGHT_ALPHA)
    }
    val mid = accentColor?.copy(alpha = if (isDark) 0.28f else 0.24f)
        ?: if (isDark) {
            MaterialTheme.colorScheme.primary.copy(alpha = FinVaultGlassDefaults.BORDER_DARK_MID_ALPHA)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = FinVaultGlassDefaults.BORDER_LIGHT_MID_ALPHA)
        }
    val edge = if (isDark) {
        Color.White.copy(alpha = FinVaultGlassDefaults.BORDER_DARK_EDGE_ALPHA)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = FinVaultGlassDefaults.BORDER_LIGHT_EDGE_ALPHA)
    }
    return Brush.linearGradient(
        colorStops = arrayOf(
            0f to highlight,
            0.48f to mid,
            1f to edge
        )
    )
}

@Composable
fun finvaultGlassSurfaceBrush(
    isDark: Boolean = isFinVaultDarkSurface(),
    topAlpha: Float = if (isDark) FinVaultGlassDefaults.CARD_DARK_TOP_ALPHA else FinVaultGlassDefaults.CARD_LIGHT_TOP_ALPHA,
    bottomAlpha: Float = if (isDark) FinVaultGlassDefaults.CARD_DARK_BOTTOM_ALPHA else FinVaultGlassDefaults.CARD_LIGHT_BOTTOM_ALPHA,
    tint: Color = MaterialTheme.colorScheme.surface
): Brush {
    val top = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = topAlpha)
    } else {
        tint.copy(alpha = topAlpha)
    }
    val bottom = tint.copy(alpha = bottomAlpha)
    return Brush.verticalGradient(listOf(top, bottom))
}

@Composable
fun finvaultGlassSheen(isDark: Boolean = isFinVaultDarkSurface()): Brush {
    val sheenColor = Color.White.copy(
        alpha = if (isDark) FinVaultGlassDefaults.SHEEN_DARK_ALPHA else FinVaultGlassDefaults.SHEEN_LIGHT_ALPHA
    )
    return Brush.linearGradient(
        colorStops = arrayOf(
            0f to sheenColor,
            0.42f to Color.Transparent,
            1f to Color.Transparent
        )
    )
}

@Composable
fun FinVaultLiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val baseColor = MaterialTheme.colorScheme.background
    val primaryOrb = colorResource(
        if (isDark) R.color.brand_container_dark else R.color.brand_container_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.ORB_DARK_PRIMARY_ALPHA else FinVaultGlassDefaults.ORB_LIGHT_PRIMARY_ALPHA
    )
    val infoOrb = colorResource(
        if (isDark) R.color.information_dark else R.color.information_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.ORB_DARK_INFO_ALPHA else FinVaultGlassDefaults.ORB_LIGHT_INFO_ALPHA
    )
    val incomeOrb = colorResource(
        if (isDark) R.color.income_dark else R.color.income_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.ORB_DARK_INCOME_ALPHA else FinVaultGlassDefaults.ORB_LIGHT_INCOME_ALPHA
    )
    val secondaryOrb = colorResource(
        if (isDark) R.color.brand_dark else R.color.brand_container_light
    ).copy(alpha = if (isDark) 0.16f else 0.36f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb, primaryOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.88f, h * 0.10f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.88f, h * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(infoOrb, infoOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.10f, h * 0.38f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.10f, h * 0.38f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(incomeOrb, incomeOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.92f, h * 0.76f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.92f, h * 0.76f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb, secondaryOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.22f, h * 0.96f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.22f, h * 0.96f)
            )
        }
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            content()
        }
    }
}

@Composable
fun FinVaultCard(
    modifier: Modifier = Modifier,
    shape: Shape = FinVaultShapes.card,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val glassFill = finvaultGlassSurfaceBrush(isDark = isDark)
    val glassBorder = finvaultGlassBorder(isDark = isDark)
    val glassSheen = finvaultGlassSheen(isDark = isDark)

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFill)
            .background(glassSheen)
            .border(FinVaultDimensions.hairline, glassBorder, shape)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            Column(content = content)
        }
    }
}

val LocalOpenDrawer = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun FinVaultGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val isDark = isFinVaultDarkSurface()
    Surface(
        onClick = onClick,
        modifier = modifier.size(FinVaultDimensions.avatar),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.56f else 0.72f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark)
        )
    ) {
        Box(
            modifier = Modifier.background(finvaultGlassSheen(isDark = isDark)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(FinVaultDimensions.iconLg)
            )
        }
    }
}

@Composable
fun FinVaultGlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    accentColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val isDark = isFinVaultDarkSurface()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = (accentColor ?: MaterialTheme.colorScheme.surface).copy(
            alpha = if (isDark) {
                if (accentColor != null) 0.16f else 0.52f
            } else {
                if (accentColor != null) 0.12f else 0.68f
            }
        ),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark, accentColor = accentColor)
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = FinVaultSpacing.sm,
                vertical = FinVaultSpacing.xxs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.xsDot)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(FinVaultDimensions.iconXxs),
                    tint = accentColor ?: contentColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FinVaultTopBar(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val openDrawer = LocalOpenDrawer.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        if (openDrawer != null) {
            FinVaultGlassIconButton(
                onClick = openDrawer,
                icon = Icons.Filled.Menu,
                contentDescription = stringResource(R.string.drawer_menu_accessibility),
                modifier = Modifier.testTag("drawer-menu-button")
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun InfoBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = FinVaultGlyphs.shieldLock
) {
    val isDark = isFinVaultDarkSurface()
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surface.copy(
                    alpha = if (isDark) FinVaultGlassDefaults.BANNER_DARK_ALPHA else FinVaultGlassDefaults.BANNER_LIGHT_ALPHA
                )
            )
            .background(finvaultGlassSheen(isDark = isDark))
            .border(
                FinVaultDimensions.hairline,
                finvaultGlassBorder(isDark = isDark),
                CircleShape
            )
            .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.iconLg)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconXxs),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = FinVaultDimensions.touchTarget)
            ) {
                Text(actionLabel)
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(FinVaultDimensions.iconMd)
                )
            }
        }
    }
}

@Composable
fun FinancialSummaryCard(
    title: String,
    amount: String,
    supportingText: String,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    val color =
        if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    FinVaultCard(modifier) {
        Column(
            Modifier.padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.sectionIconBadge)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f))
                        .border(
                            FinVaultDimensions.hairline,
                            color.copy(alpha = 0.28f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isIncome) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(FinVaultDimensions.iconSm)
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                amount,
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = color,
                maxLines = 1
            )
            Text(
                supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary
    )
}

@Composable
fun TransactionRow(
    transaction: DisplayTransaction,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selected: Boolean = false,
    horizontalPadding: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val isCredit = transaction.isCredit
    val tint = if (isCredit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val selectedBackground = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }
    val rowShape = if (horizontalPadding > 0.dp) RectangleShape else FinVaultShapes.input
    val rowModifier = when {
        onClick != null && onLongClick != null -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
        onClick != null -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
        else -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
    }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) FinVaultDimensions.rowIconCompact else FinVaultDimensions.rowIcon)
                .clip(FinVaultShapes.input)
                .background(tint.copy(alpha = 0.14f))
                .border(
                    FinVaultDimensions.hairline,
                    tint.copy(alpha = 0.24f),
                    FinVaultShapes.input
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isCredit) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                contentDescription = stringResource(if (isCredit) R.string.credit_accessibility else R.string.debit_accessibility),
                tint = tint,
                modifier = Modifier.size(FinVaultDimensions.iconLg)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                transaction.description,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            val typeLabel =
                stringResource(if (isCredit) R.string.credit_accessibility else R.string.debit_accessibility).lowercase()
            Text(
                if (transaction.category.isNotBlank()) {
                    stringResource(
                        R.string.workbook_record_category_type,
                        transaction.category,
                        typeLabel
                    )
                } else {
                    stringResource(R.string.workbook_record_type, typeLabel)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                stringResource(
                    if (isCredit) R.string.positive_amount_prefix else R.string.negative_amount_prefix,
                    transaction.amount
                ),
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = tint,
                maxLines = 1
            )
            Text(
                transaction.date,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun CategorySummaryRow(
    category: String,
    amount: String,
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                category,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(amount, style = MaterialTheme.typography.labelLarge.tabular())
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.progressHeight)
                .clip(CircleShape),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = FinVaultDimensions.buttonHeight),
        enabled = enabled,
        shape = FinVaultShapes.compact,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            Color.White.copy(alpha = if (enabled) 0.24f else 0.08f)
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(FinVaultDimensions.iconMd))
        Spacer(Modifier.width(FinVaultSpacing.xs))
        Text(text)
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDark = isFinVaultDarkSurface()
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = FinVaultDimensions.buttonHeight),
        enabled = enabled,
        shape = FinVaultShapes.compact,
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = if (isDark) 0.45f else 0.62f
            )
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(FinVaultDimensions.iconMd))
        Spacer(Modifier.width(FinVaultSpacing.xs))
        Text(text)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Filled.List
) {
    val isDark = isFinVaultDarkSurface()
    FinVaultCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.buttonHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.65f)
                            )
                        )
                    )
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(
                            isDark = isDark,
                            accentColor = MaterialTheme.colorScheme.primary
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(FinVaultDimensions.icon)
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            if (message.isNotBlank()) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FinVaultCard {
        Column(Modifier.padding(vertical = FinVaultSpacing.xs)) {
            ThemeMode.entries.forEach { mode ->
                val modeLabel = stringResource(mode.labelRes)
                val appearanceDescription =
                    stringResource(R.string.appearance_accessibility, modeLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FinVaultDimensions.touchTarget)
                        .semantics { contentDescription = appearanceDescription }
                        .padding(horizontal = FinVaultSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        modifier = Modifier.testTag("theme-option-${mode.name.lowercase()}"),
                        selected = selected == mode,
                        onClick = { onSelect(mode) }
                    )
                    Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
fun FinVaultBrandLogo(
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
    showBorder: Boolean = true,
    elevation: Dp = 0.dp
) {
    val isDark = isFinVaultDarkSurface()
    val logoModifier = modifier
        .size(size)
        .let { if (elevation > 0.dp) it.shadow(elevation, shape) else it }
        .clip(shape)
        .background(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF0B0F14),
                    0.55f to Color(0xFF111827),
                    1.0f to Color(0xFF1F2937)
                )
            )
        )
        .drawWithCache {
            val glow = Brush.radialGradient(
                colors = listOf(Color(0x38C6FF3D), Color(0x00C6FF3D)),
                center = Offset(this.size.width * 0.78f, this.size.height * 0.20f),
                radius = this.size.minDimension * 0.52f
            )
            onDrawBehind { drawRect(glow) }
        }
        .let {
            if (showBorder) {
                it.border(
                    FinVaultDimensions.hairline,
                    finvaultGlassBorder(isDark = isDark),
                    shape
                )
            } else {
                it
            }
        }
    Box(
        modifier = logoModifier,
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_finvault_foreground),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ComponentsPreview() {
    FinVaultTheme(ThemeMode.DARK) {
        FinVaultLiquidBackdrop {
            Column(
                Modifier.padding(FinVaultSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                FinVaultBrandLogo(
                    size = 96.dp,
                    shape = FinVaultShapes.card
                )
                EmptyState(
                    title = stringResource(R.string.entries_no_data_title),
                    message = stringResource(R.string.entries_no_data_message),
                    icon = FinVaultGlyphs.fileDoc
                )
                ThemeSelector(ThemeMode.SYSTEM) {}
            }
        }
    }
}

@Composable
fun AppLockOverlay(
    useBiometric: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    canResetWithPassword: Boolean = false,
    onResetWithPassword: (suspend (String) -> Boolean)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val pinState = remember { TextFieldState() }
    var showError by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockedUntilMillis by remember { mutableLongStateOf(0L) }
    var remainingLockoutSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedUntilMillis) {
        if (lockedUntilMillis <= 0L) {
            remainingLockoutSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val remaining = AppLockPreferences.remainingLockoutSeconds(
                lockedUntilMillis = lockedUntilMillis,
                nowMillis = System.currentTimeMillis(),
            )
            remainingLockoutSeconds = remaining
            if (remaining <= 0) {
                lockedUntilMillis = 0L
                failedAttempts = 0
                showError = false
                break
            }
            delay(1.seconds)
        }
    }

    val isLockedOut = remainingLockoutSeconds > 0

    val biometricAvailable = remember(context) {
        canUseStrongBiometric(context)
    }
    val canPromptBiometric = useBiometric && biometricAvailable

    val launchBiometric: () -> Unit = remember(context, onUnlocked) {
        {
            val activity = context as? FragmentActivity
            if (activity != null) {
                showBiometricPrompt(
                    activity = activity,
                    onSuccess = onUnlocked,
                )
            }
        }
    }

    LaunchedEffect(canPromptBiometric) {
        if (canPromptBiometric) {
            launchBiometric()
        }
    }

    val isDark = isFinVaultDarkSurface()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(FinVaultSpacing.screen)
            .testTag("app-lock-overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.splashLogo)
                    .clip(FinVaultShapes.splashLogo)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(isDark = isDark),
                        FinVaultShapes.splashLogo,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }

            Text(
                text = stringResource(R.string.app_lock_unlock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_lock_unlock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            OutlinedSecureTextField(
                state = pinState,
                label = { Text(stringResource(R.string.app_lock_pin_label)) },
                isError = showError || isLockedOut,
                enabled = !isLockedOut,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-pin-input"),
            )

            Button(
                onClick = {
                    val candidate = pinState.text.toString().trim()
                    if (onVerifyPin(candidate)) {
                        showError = false
                        failedAttempts = 0
                        lockedUntilMillis = 0L
                        pinState.clearText()
                        onUnlocked()
                    } else {
                        val nextAttempts = failedAttempts + 1
                        failedAttempts = nextAttempts
                        showError = true
                        if (nextAttempts >= AppLockPreferences.LOCKOUT_MAX_ATTEMPTS) {
                            lockedUntilMillis = System.currentTimeMillis() +
                                AppLockPreferences.LOCKOUT_DURATION_SECONDS * 1_000L
                            remainingLockoutSeconds = AppLockPreferences.LOCKOUT_DURATION_SECONDS
                            pinState.clearText()
                            AppToast.showError(
                                message = resources.getString(
                                    R.string.app_lock_error_lockout,
                                    AppLockPreferences.LOCKOUT_DURATION_SECONDS
                                )
                            )
                        } else {
                            AppToast.showError(messageRes = R.string.app_lock_error_wrong_pin)
                        }
                    }
                },
                enabled = !isLockedOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-unlock-button"),
            ) {
                Text(stringResource(R.string.app_lock_unlock_action))
            }

            if (canPromptBiometric) {
                Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
                OutlinedButton(
                    onClick = launchBiometric,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.app_lock_use_biometric_action))
                }
            }

            if (canResetWithPassword && onResetWithPassword != null) {
                TextButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("app-lock-forgot-pin-button"),
                ) {
                    Text(stringResource(R.string.app_lock_forgot_pin_action))
                }
            }
        }
    }

    if (showResetDialog && onResetWithPassword != null) {
        val passwordState = remember { TextFieldState() }
        var resetError by remember { mutableStateOf(false) }
        var isResetting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            title = { Text(stringResource(R.string.app_lock_reset_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.app_lock_reset_message),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedSecureTextField(
                        state = passwordState,
                        label = { Text(stringResource(R.string.app_lock_reset_password_label)) },
                        isError = resetError,
                        enabled = !isResetting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app-lock-reset-password-input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val candidate = passwordState.text.toString()
                        isResetting = true
                        resetError = false
                        scope.launch {
                            val resetSucceeded = onResetWithPassword(candidate)
                            isResetting = false
                            if (resetSucceeded) {
                                passwordState.clearText()
                                showResetDialog = false
                                onUnlocked()
                            } else {
                                resetError = true
                                AppToast.showError(
                                    messageRes = R.string.app_lock_reset_error_wrong_password
                                )
                            }
                        }
                    },
                    enabled = !isResetting,
                    modifier = Modifier.testTag("app-lock-reset-confirm-button"),
                ) {
                    Text(stringResource(R.string.app_lock_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    enabled = !isResetting,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

fun canUseStrongBiometric(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun showBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(activity.getString(R.string.app_lock_biometric_prompt_title))
        .setSubtitle(activity.getString(R.string.app_lock_biometric_prompt_subtitle))
        .setNegativeButtonText(activity.getString(R.string.app_lock_biometric_prompt_negative))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

object FinVaultToastDefaults {
    val alignment: Alignment = Alignment.BottomCenter
    val successDuration = 2_600.milliseconds
    val infoDuration = 3_000.milliseconds
    val warningDuration = 3_500.milliseconds
    val errorDuration = 4_000.milliseconds
    const val MAX_LINES = 3
    const val BORDER_ALPHA = 0.45f
    const val DISMISS_ICON_ALPHA = 0.7f
    const val INFO_DARK_CONTAINER_ALPHA = 0.22f
    const val INFO_LIGHT_CONTAINER_ALPHA = 0.16f
    const val WARNING_DARK_CONTAINER_ALPHA = 0.22f
    const val WARNING_LIGHT_CONTAINER_ALPHA = 0.16f
    const val DARK_BACKGROUND_LUMINANCE_THRESHOLD = 0.5f
    const val GLASS_SURFACE_DARK_ALPHA = 0.80f
    const val GLASS_SURFACE_LIGHT_ALPHA = 0.86f
    const val SUCCESS_TEST_TAG = "app-toast-success"
    const val INFO_TEST_TAG = "app-toast-info"
    const val WARNING_TEST_TAG = "app-toast-warning"
    const val ERROR_TEST_TAG = "app-toast-error"
    const val BOTTOM_OFFSET_ANIMATION_LABEL = "toast-bottom-offset"
}

enum class AppToastType {
    SUCCESS,
    INFO,
    WARNING,
    ERROR
}

data class AppToastMessage(
    val type: AppToastType,
    val message: String? = null,
    @StringRes val messageRes: Int? = null,
    @StringRes val argumentRes: Int? = null
)

object AppToast {
    private val _events = MutableSharedFlow<AppToastMessage>(extraBufferCapacity = 16)
    val events: SharedFlow<AppToastMessage> = _events.asSharedFlow()

    fun showSuccess(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.SUCCESS, message, messageRes, argumentRes)

    fun showInfo(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.INFO, message, messageRes, argumentRes)

    fun showWarning(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.WARNING, message, messageRes, argumentRes)

    fun showError(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.ERROR, message, messageRes, argumentRes)

    private fun emit(
        type: AppToastType,
        message: String?,
        @StringRes messageRes: Int?,
        @StringRes argumentRes: Int?
    ) {
        _events.tryEmit(
            AppToastMessage(
                type = type,
                message = message?.takeIf(String::isNotBlank),
                messageRes = messageRes,
                argumentRes = argumentRes
            )
        )
    }
}

private data class ToastStyle(
    val containerColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun FinVaultToastHost(
    modifier: Modifier = Modifier,
    bottomOffset: Dp = 0.dp
) {
    val resources = LocalResources.current
    val isDark = MaterialTheme.colorScheme.background.luminance() <
        FinVaultToastDefaults.DARK_BACKGROUND_LUMINANCE_THRESHOLD
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var activeToast by remember { mutableStateOf<Pair<AppToastMessage, String>?>(null) }
    val animatedBottomOffset by animateDpAsState(
        targetValue = if (isImeVisible) 0.dp else bottomOffset,
        label = FinVaultToastDefaults.BOTTOM_OFFSET_ANIMATION_LABEL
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
            AppToastType.SUCCESS -> FinVaultToastDefaults.successDuration
            AppToastType.INFO -> FinVaultToastDefaults.infoDuration
            AppToastType.WARNING -> FinVaultToastDefaults.warningDuration
            AppToastType.ERROR -> FinVaultToastDefaults.errorDuration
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
                start = FinVaultSpacing.md,
                end = FinVaultSpacing.md,
                top = FinVaultSpacing.sm,
                bottom = animatedBottomOffset + FinVaultSpacing.sm
            ),
        contentAlignment = FinVaultToastDefaults.alignment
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
                    FinVaultToastDefaults.GLASS_SURFACE_DARK_ALPHA
                } else {
                    FinVaultToastDefaults.GLASS_SURFACE_LIGHT_ALPHA
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(FinVaultDimensions.navElevation, FinVaultShapes.input)
                        .clip(FinVaultShapes.input)
                        .background(style.containerColor.copy(alpha = glassAlpha))
                        .background(finvaultGlassSheen(isDark = isDark))
                        .border(
                            FinVaultDimensions.hairline,
                            finvaultGlassBorder(isDark = isDark, accentColor = style.accentColor),
                            FinVaultShapes.input
                        )
                        .testTag(style.testTag)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .clickable { activeToast = null }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = FinVaultSpacing.md,
                                vertical = FinVaultSpacing.sm
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(FinVaultDimensions.sectionIconBadge)
                                .clip(CircleShape)
                                .background(style.accentColor.copy(alpha = 0.18f))
                                .border(
                                    FinVaultDimensions.hairline,
                                    style.accentColor.copy(alpha = FinVaultToastDefaults.BORDER_ALPHA),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                tint = style.accentColor,
                                modifier = Modifier.size(FinVaultDimensions.iconSm)
                            )
                        }
                        Text(
                            text = text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FinVaultFontWeights.medium,
                            color = style.contentColor,
                            maxLines = FinVaultToastDefaults.MAX_LINES,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.toast_dismiss_accessibility),
                            tint = style.contentColor.copy(
                                alpha = FinVaultToastDefaults.DISMISS_ICON_ALPHA
                            ),
                            modifier = Modifier.size(FinVaultDimensions.iconSm)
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
        FinVaultToastDefaults.DARK_BACKGROUND_LUMINANCE_THRESHOLD
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    return when (type) {
        AppToastType.SUCCESS -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            accentColor = MaterialTheme.colorScheme.tertiary,
            icon = Icons.Filled.CheckCircle,
            testTag = FinVaultToastDefaults.SUCCESS_TEST_TAG
        )
        AppToastType.INFO -> {
            val accent = colorResource(
                if (isDark) R.color.information_dark else R.color.information_light
            )
            val alpha = if (isDark) {
                FinVaultToastDefaults.INFO_DARK_CONTAINER_ALPHA
            } else {
                FinVaultToastDefaults.INFO_LIGHT_CONTAINER_ALPHA
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Info,
                testTag = FinVaultToastDefaults.INFO_TEST_TAG
            )
        }
        AppToastType.WARNING -> {
            val accent = colorResource(
                if (isDark) R.color.warning_dark else R.color.warning_light
            )
            val alpha = if (isDark) {
                FinVaultToastDefaults.WARNING_DARK_CONTAINER_ALPHA
            } else {
                FinVaultToastDefaults.WARNING_LIGHT_CONTAINER_ALPHA
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Warning,
                testTag = FinVaultToastDefaults.WARNING_TEST_TAG
            )
        }
        AppToastType.ERROR -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            accentColor = MaterialTheme.colorScheme.error,
            icon = FinVaultGlyphs.errorCircle,
            testTag = FinVaultToastDefaults.ERROR_TEST_TAG
        )
    }
}

@Composable
fun WalletsSummaryCard(
    wallets: List<Wallet>,
    transactions: List<ImportedTransaction>,
    currencyPreferences: CurrencyPreferences,
    onSaveWallet: (Wallet) -> Unit,
    onDeleteWallet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val summaries = remember(wallets, transactions) {
        WalletCalculations.summarize(wallets, transactions)
    }
    val netBalance = remember(summaries) {
        WalletCalculations.totalNetBalance(summaries)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(
                title = stringResource(R.string.wallets_title),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.wallets_add_action))
            }
        }

        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                if (summaries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.wallets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.wallets_net_balance,
                            CurrencyFormatter.format(netBalance, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    summaries.forEachIndexed { index, summary ->
                        WalletSummaryRow(
                            summary = summary,
                            currencyPreferences = currencyPreferences,
                            onDelete = { onDeleteWallet(summary.wallet.id) },
                        )
                        if (index != summaries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddWalletDialog(
            onDismiss = { showAddDialog = false },
            onSave = { wallet ->
                onSaveWallet(wallet)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun WalletSummaryRow(
    summary: WalletSummary,
    currencyPreferences: CurrencyPreferences,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FinVaultGlassPill(
                    label = summary.wallet.type.label,
                    dotColor = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = CurrencyFormatter.format(summary.currentBalance, currencyPreferences),
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (summary.wallet.type == WalletType.CREDIT_CARD) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        val utilization = summary.creditUtilizationPercent
        if (utilization != null) {
            LinearProgressIndicator(
                progress = { (utilization / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.progressHeight)
                    .clip(FinVaultShapes.badge),
                color = if (utilization >= 80) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append(stringResource(R.string.wallets_tx_count, summary.transactionCount))
                    if (utilization != null) {
                        append(" · ")
                        append(stringResource(R.string.wallets_utilization, utilization))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            TextButton(onClick = onDelete) {
                Text(
                    text = stringResource(R.string.emi_delete_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AddWalletDialog(
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(WalletType.BANK) }
    var openingBalanceInput by remember { mutableStateOf("") }
    var creditLimitInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallets_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.wallets_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.wallets_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    WalletType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = openingBalanceInput,
                    onValueChange = { openingBalanceInput = sanitizeWalletDecimal(it) },
                    label = { Text(stringResource(R.string.wallets_opening_balance_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedType == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitInput,
                        onValueChange = { creditLimitInput = sanitizeWalletDecimal(it) },
                        label = { Text(stringResource(R.string.wallets_credit_limit_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val opening = openingBalanceInput.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                    val limit = if (selectedType == WalletType.CREDIT_CARD) {
                        creditLimitInput.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                    } else {
                        null
                    }
                    onSave(
                        Wallet(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            type = selectedType,
                            openingBalance = opening,
                            creditLimit = limit,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.emi_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

private fun sanitizeWalletDecimal(input: String): String {
    var seenDot = false
    return buildString {
        input.forEach { ch ->
            when {
                ch.isDigit() -> append(ch)
                ch == '.' && !seenDot -> {
                    seenDot = true
                    append(ch)
                }
            }
        }
    }
}
