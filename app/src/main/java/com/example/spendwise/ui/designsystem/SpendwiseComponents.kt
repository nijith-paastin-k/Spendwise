package com.example.spendwise.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.workbook.DisplayTransaction
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseGlassDefaults
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.theme.SpendwiseTheme
import com.example.spendwise.ui.theme.ThemeMode
import com.example.spendwise.ui.theme.labelRes
import com.example.spendwise.ui.theme.tabular

@Composable
fun isSpendwiseDarkSurface(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < SpendwiseGlassDefaults.darkBackgroundLuminanceThreshold

@Composable
fun spendwiseGlassBorder(
    isDark: Boolean = isSpendwiseDarkSurface(),
    accentColor: Color? = null
): Brush {
    val highlight = if (isDark) {
        Color.White.copy(alpha = SpendwiseGlassDefaults.borderDarkHighlightAlpha)
    } else {
        Color.White.copy(alpha = SpendwiseGlassDefaults.borderLightHighlightAlpha)
    }
    val mid = accentColor?.copy(alpha = if (isDark) 0.28f else 0.24f)
        ?: if (isDark) {
            MaterialTheme.colorScheme.primary.copy(alpha = SpendwiseGlassDefaults.borderDarkMidAlpha)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = SpendwiseGlassDefaults.borderLightMidAlpha)
        }
    val edge = if (isDark) {
        Color.White.copy(alpha = SpendwiseGlassDefaults.borderDarkEdgeAlpha)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = SpendwiseGlassDefaults.borderLightEdgeAlpha)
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
fun spendwiseGlassSurfaceBrush(
    isDark: Boolean = isSpendwiseDarkSurface(),
    topAlpha: Float = if (isDark) SpendwiseGlassDefaults.cardDarkTopAlpha else SpendwiseGlassDefaults.cardLightTopAlpha,
    bottomAlpha: Float = if (isDark) SpendwiseGlassDefaults.cardDarkBottomAlpha else SpendwiseGlassDefaults.cardLightBottomAlpha,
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
fun spendwiseGlassSheen(isDark: Boolean = isSpendwiseDarkSurface()): Brush {
    val sheenColor = Color.White.copy(
        alpha = if (isDark) SpendwiseGlassDefaults.sheenDarkAlpha else SpendwiseGlassDefaults.sheenLightAlpha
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
fun SpendwiseLiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isSpendwiseDarkSurface()
    val baseColor = MaterialTheme.colorScheme.background
    val primaryOrb = colorResource(
        if (isDark) R.color.brand_container_dark else R.color.brand_container_light
    ).copy(
        alpha = if (isDark) SpendwiseGlassDefaults.orbDarkPrimaryAlpha else SpendwiseGlassDefaults.orbLightPrimaryAlpha
    )
    val infoOrb = colorResource(
        if (isDark) R.color.information_dark else R.color.information_light
    ).copy(
        alpha = if (isDark) SpendwiseGlassDefaults.orbDarkInfoAlpha else SpendwiseGlassDefaults.orbLightInfoAlpha
    )
    val incomeOrb = colorResource(
        if (isDark) R.color.income_dark else R.color.income_light
    ).copy(
        alpha = if (isDark) SpendwiseGlassDefaults.orbDarkIncomeAlpha else SpendwiseGlassDefaults.orbLightIncomeAlpha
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
fun SpendwiseCard(
    modifier: Modifier = Modifier,
    shape: Shape = SpendwiseShapes.card,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isSpendwiseDarkSurface()
    val glassFill = spendwiseGlassSurfaceBrush(isDark = isDark)
    val glassBorder = spendwiseGlassBorder(isDark = isDark)
    val glassSheen = spendwiseGlassSheen(isDark = isDark)

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFill)
            .background(glassSheen)
            .border(SpendwiseDimensions.hairline, glassBorder, shape)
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
fun SpendwiseGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val isDark = isSpendwiseDarkSurface()
    Surface(
        onClick = onClick,
        modifier = modifier.size(SpendwiseDimensions.avatar),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.56f else 0.72f),
        border = BorderStroke(
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(isDark = isDark)
        )
    ) {
        Box(
            modifier = Modifier.background(spendwiseGlassSheen(isDark = isDark)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(SpendwiseDimensions.iconLg)
            )
        }
    }
}

@Composable
fun SpendwiseGlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    accentColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val isDark = isSpendwiseDarkSurface()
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
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(isDark = isDark, accentColor = accentColor)
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = SpendwiseSpacing.sm,
                vertical = SpendwiseSpacing.xxs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.xsDot)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(SpendwiseDimensions.iconXxs),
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
fun SpendwiseTopBar(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val openDrawer = LocalOpenDrawer.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
    ) {
        if (openDrawer != null) {
            SpendwiseGlassIconButton(
                onClick = openDrawer,
                icon = Icons.Filled.Menu,
                contentDescription = stringResource(R.string.drawer_menu_accessibility),
                modifier = Modifier.testTag("drawer-menu-button")
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
    icon: ImageVector = SpendwiseGlyphs.shieldLock
) {
    val isDark = isSpendwiseDarkSurface()
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surface.copy(
                    alpha = if (isDark) SpendwiseGlassDefaults.bannerDarkAlpha else SpendwiseGlassDefaults.bannerLightAlpha
                )
            )
            .background(spendwiseGlassSheen(isDark = isDark))
            .border(
                SpendwiseDimensions.hairline,
                spendwiseGlassBorder(isDark = isDark),
                CircleShape
            )
            .padding(horizontal = SpendwiseSpacing.sm, vertical = SpendwiseSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(SpendwiseDimensions.iconLg)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(SpendwiseDimensions.iconXxs),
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
                modifier = Modifier.defaultMinSize(minHeight = SpendwiseDimensions.touchTarget)
            ) {
                Text(actionLabel)
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(SpendwiseDimensions.iconMd)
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
    SpendwiseCard(modifier) {
        Column(
            Modifier.padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.sectionIconBadge)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f))
                        .border(
                            SpendwiseDimensions.hairline,
                            color.copy(alpha = 0.28f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isIncome) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(SpendwiseDimensions.iconSm)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRow(
    transaction: DisplayTransaction,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selected: Boolean = false,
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
    val rowModifier = when {
        onClick != null && onLongClick != null -> modifier
            .fillMaxWidth()
            .background(selectedBackground, SpendwiseShapes.input)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .defaultMinSize(minHeight = if (compact) SpendwiseDimensions.rowCompact else SpendwiseDimensions.row)
            .padding(vertical = SpendwiseSpacing.xs)
        onClick != null -> modifier
            .fillMaxWidth()
            .background(selectedBackground, SpendwiseShapes.input)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = if (compact) SpendwiseDimensions.rowCompact else SpendwiseDimensions.row)
            .padding(vertical = SpendwiseSpacing.xs)
        else -> modifier
            .fillMaxWidth()
            .background(selectedBackground, SpendwiseShapes.input)
            .defaultMinSize(minHeight = if (compact) SpendwiseDimensions.rowCompact else SpendwiseDimensions.row)
            .padding(vertical = SpendwiseSpacing.xs)
    }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) SpendwiseDimensions.rowIconCompact else SpendwiseDimensions.rowIcon)
                .clip(SpendwiseShapes.input)
                .background(tint.copy(alpha = 0.14f))
                .border(
                    SpendwiseDimensions.hairline,
                    tint.copy(alpha = 0.24f),
                    SpendwiseShapes.input
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isCredit) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                contentDescription = stringResource(if (isCredit) R.string.credit_accessibility else R.string.debit_accessibility),
                tint = tint,
                modifier = Modifier.size(SpendwiseDimensions.iconLg)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                category,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(amount, style = MaterialTheme.typography.labelLarge)
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendwiseDimensions.progressHeight)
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
        modifier = modifier.defaultMinSize(minHeight = SpendwiseDimensions.buttonHeight),
        enabled = enabled,
        shape = SpendwiseShapes.compact,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(
            SpendwiseDimensions.hairline,
            Color.White.copy(alpha = if (enabled) 0.24f else 0.08f)
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(SpendwiseDimensions.iconMd))
        Spacer(Modifier.width(SpendwiseSpacing.xs))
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
    val isDark = isSpendwiseDarkSurface()
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = SpendwiseDimensions.buttonHeight),
        enabled = enabled,
        shape = SpendwiseShapes.compact,
        border = BorderStroke(
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(isDark = isDark)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = if (isDark) 0.45f else 0.62f
            )
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(SpendwiseDimensions.iconMd))
        Spacer(Modifier.width(SpendwiseSpacing.xs))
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
    val isDark = isSpendwiseDarkSurface()
    SpendwiseCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.buttonHeight)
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
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(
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
                    modifier = Modifier.size(SpendwiseDimensions.icon)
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
    SpendwiseCard {
        Column(Modifier.padding(vertical = SpendwiseSpacing.xs)) {
            ThemeMode.entries.forEach { mode ->
                val modeLabel = stringResource(mode.labelRes)
                val appearanceDescription =
                    stringResource(R.string.appearance_accessibility, modeLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = SpendwiseDimensions.touchTarget)
                        .semantics { contentDescription = appearanceDescription }
                        .padding(horizontal = SpendwiseSpacing.sm),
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

@Preview(showBackground = true)
@Composable
private fun ComponentsPreview() {
    SpendwiseTheme(ThemeMode.DARK) {
        SpendwiseLiquidBackdrop {
            Column(
                Modifier.padding(SpendwiseSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
            ) {
                EmptyState(
                    title = stringResource(R.string.entries_no_data_title),
                    message = stringResource(R.string.entries_no_data_message),
                    icon = SpendwiseGlyphs.fileDoc
                )
                ThemeSelector(ThemeMode.SYSTEM) {}
            }
        }
    }
}
