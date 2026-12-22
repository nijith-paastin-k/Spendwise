package com.example.spendwise.ui.analysis

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.CategoryBreakdownItem
import com.example.spendwise.domain.workbook.PeriodSummary
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.theme.tabular
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val MAX_TREND_MONTHS = 6
private const val MAX_DONUT_SLICES = 6

private val DONUT_PALETTE_LIGHT = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF047857),
    Color(0xFFB45309),
    Color(0xFFB91C1C),
    Color(0xFF6D28D9),
    Color(0xFF0E7490),
    Color(0xFF475569),
)

private val DONUT_PALETTE_DARK = listOf(
    Color(0xFF7EB4FF),
    Color(0xFF6EE7B7),
    Color(0xFFFCD34D),
    Color(0xFFFCA5A5),
    Color(0xFFC4B5FD),
    Color(0xFF67E8F9),
    Color(0xFF94A3B8),
)

@Composable
fun MonthlyIncomeExpenseBarChart(
    monthlySummaries: List<PeriodSummary>,
    modifier: Modifier = Modifier,
) {
    val months = remember(monthlySummaries) {
        monthlySummaries
            .sortedBy { it.key }
            .takeLast(MAX_TREND_MONTHS)
    }
    if (months.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    var selectedKey by remember(months) {
        mutableStateOf(months.lastOrNull()?.key)
    }
    val selectedMonth = months.firstOrNull { it.key == selectedKey } ?: months.last()

    val revealProgress = remember(months) { Animatable(0f) }
    LaunchedEffect(months) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        )
    }

    val maxAmount = remember(months) {
        months.maxOfOrNull { maxOf(it.income, it.expense) }
            ?.takeIf { it > BigDecimal.ZERO }
            ?: BigDecimal.ONE
    }
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val expenseColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)
    val selectedHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

    fun selectMonthAtX(x: Float, width: Float) {
        if (width <= 0f || months.isEmpty()) return
        val index = (x / (width / months.size)).toInt().coerceIn(0, months.lastIndex)
        val candidateKey = months[index].key
        if (candidateKey != selectedKey) {
            selectedKey = candidateKey
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_chart_trend_title))
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)) {
                        ChartLegendDot(
                            color = incomeColor,
                            label = stringResource(R.string.analysis_chart_income),
                        )
                        ChartLegendDot(
                            color = expenseColor,
                            label = stringResource(R.string.analysis_chart_expense),
                        )
                    }
                    Text(
                        text = stringResource(R.string.analysis_chart_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .pointerInput(months) {
                            detectTapGestures { offset ->
                                selectMonthAtX(offset.x, size.width.toFloat())
                            }
                        }
                        .pointerInput(months) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                selectMonthAtX(change.position.x, size.width.toFloat())
                            }
                        },
                ) {
                    val slotWidth = size.width / months.size
                    val chartBottom = size.height - 8.dp.toPx()
                    val usableHeight = (chartBottom - 8.dp.toPx()).coerceAtLeast(1f)
                    val barCorner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    val anim = revealProgress.value

                    listOf(0.25f, 0.5f, 0.75f, 1f).forEach { step ->
                        val y = chartBottom - usableHeight * step
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    months.forEachIndexed { index, month ->
                        val slotLeft = index * slotWidth
                        val isSelected = month.key == selectedMonth.key
                        if (isSelected) {
                            drawRoundRect(
                                color = selectedHighlightColor,
                                topLeft = Offset(slotLeft + 4.dp.toPx(), 0f),
                                size = Size(slotWidth - 8.dp.toPx(), chartBottom),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            )
                        }
                        val barWidth = (slotWidth * 0.28f).coerceIn(7.dp.toPx(), 20.dp.toPx())
                        val gap = 4.dp.toPx()
                        val groupWidth = barWidth * 2f + gap
                        val groupStart = slotLeft + (slotWidth - groupWidth) / 2f

                        val incomeRatio = month.income
                            .divide(maxAmount, 4, RoundingMode.HALF_UP)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        val incomeHeight = (usableHeight * incomeRatio * anim)
                            .coerceAtLeast(if (month.income > BigDecimal.ZERO && anim > 0.05f) 3.dp.toPx() else 0f)
                        if (incomeHeight > 0f) {
                            val topY = chartBottom - incomeHeight
                            val alpha = if (isSelected) 1f else 0.58f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        incomeColor.copy(alpha = alpha),
                                        incomeColor.copy(alpha = alpha * 0.45f),
                                    ),
                                    startY = topY,
                                    endY = chartBottom,
                                ),
                                topLeft = Offset(groupStart, topY),
                                size = Size(barWidth, incomeHeight),
                                cornerRadius = barCorner,
                            )
                        }

                        val expenseRatio = month.expense
                            .divide(maxAmount, 4, RoundingMode.HALF_UP)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        val expenseHeight = (usableHeight * expenseRatio * anim)
                            .coerceAtLeast(if (month.expense > BigDecimal.ZERO && anim > 0.05f) 3.dp.toPx() else 0f)
                        if (expenseHeight > 0f) {
                            val topY = chartBottom - expenseHeight
                            val alpha = if (isSelected) 1f else 0.58f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        expenseColor.copy(alpha = alpha),
                                        expenseColor.copy(alpha = alpha * 0.45f),
                                    ),
                                    startY = topY,
                                    endY = chartBottom,
                                ),
                                topLeft = Offset(groupStart + barWidth + gap, topY),
                                size = Size(barWidth, expenseHeight),
                                cornerRadius = barCorner,
                            )
                        }
                    }

                    drawLine(
                        color = gridColor,
                        start = Offset(0f, chartBottom),
                        end = Offset(size.width, chartBottom),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                ) {
                    months.forEach { month ->
                        val isSelected = month.key == selectedMonth.key
                        val shortLabel = month.label.substringBefore(' ').take(3)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(SpendwiseShapes.badge)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable {
                                    if (selectedKey != month.key) {
                                        selectedKey = month.key
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                .padding(vertical = SpendwiseSpacing.xxs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                AnimatedContent(
                    targetState = selectedMonth,
                    transitionSpec = {
                        fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                    },
                    label = "trend-selected-month",
                ) { month ->
                    Text(
                        text = stringResource(
                            R.string.analysis_chart_selected_month,
                            month.label,
                            month.incomeFormatted,
                            month.expenseFormatted,
                            month.netMovementFormatted,
                        ),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    categories: List<CategoryBreakdownItem>,
    totalExpense: BigDecimal,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
) {
    if (categories.isEmpty() || totalExpense <= BigDecimal.ZERO) return

    val isDark = isSpendwiseDarkSurface()
    val palette = if (isDark) DONUT_PALETTE_DARK else DONUT_PALETTE_LIGHT
    val otherLabel = stringResource(R.string.analysis_chart_other)
    val haptic = LocalHapticFeedback.current

    val slices = remember(categories, otherLabel, currencyPreferences) {
        val top = categories.take(MAX_DONUT_SLICES)
        val remainder = categories.drop(MAX_DONUT_SLICES)
        if (remainder.isEmpty()) {
            top
        } else {
            val otherAmount = remainder.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            val otherShare = remainder.sumOf { it.share.toDouble() }.toFloat().coerceIn(0f, 1f)
            top + CategoryBreakdownItem(
                category = otherLabel,
                amount = otherAmount,
                amountFormatted = CurrencyFormatter.format(otherAmount, currencyPreferences),
                share = otherShare,
                count = remainder.sumOf { it.count },
            )
        }
    }

    var selectedIndex by remember(slices) { mutableStateOf<Int?>(null) }
    val selectedSlice = selectedIndex?.let { slices.getOrNull(it) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val totalFormatted = remember(totalExpense, currencyPreferences) {
        CurrencyFormatter.format(totalExpense, currencyPreferences, allowCompact = true)
    }

    val sweepReveal = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) {
        sweepReveal.snapTo(0f)
        sweepReveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        )
    }

    val selectedStrokeExtra by animateFloatAsState(
        targetValue = if (selectedIndex != null) 5f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "donut-slice-expansion",
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_chart_donut_title))
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(192.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(176.dp)
                            .pointerInput(slices) {
                                detectTapGestures { offset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - center.x
                                    val dy = offset.y - center.y
                                    val distance = hypot(dx, dy)
                                    val outerRadius = size.width / 2f
                                    val innerRadius = outerRadius - 40.dp.toPx()
                                    if (distance in innerRadius..outerRadius) {
                                        val angleDeg = ((atan2(dy, dx) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                                        var cumulative = 0.0
                                        val hit = slices.indexOfFirst { slice ->
                                            cumulative += slice.share * 360.0
                                            angleDeg <= cumulative
                                        }
                                        if (hit >= 0) {
                                            selectedIndex = if (selectedIndex == hit) null else hit
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    } else if (selectedIndex != null) {
                                        selectedIndex = null
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                    ) {
                        val strokeWidth = 24.dp.toPx()
                        val arcInset = strokeWidth / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(arcInset, arcInset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth),
                        )

                        var startAngle = -90f
                        val reveal = sweepReveal.value
                        slices.forEachIndexed { index, slice ->
                            val rawSweep = (slice.share * 360f).coerceAtLeast(0f) * reveal
                            val color = palette[index % palette.size]
                            val isActive = selectedIndex == null || selectedIndex == index
                            val isFocused = selectedIndex == index
                            if (rawSweep > 0.5f) {
                                drawArc(
                                    color = if (isActive) color else color.copy(alpha = 0.28f),
                                    startAngle = startAngle,
                                    sweepAngle = (rawSweep - 1.8f).coerceAtLeast(0.5f),
                                    useCenter = false,
                                    topLeft = Offset(arcInset, arcInset),
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (isFocused) {
                                            strokeWidth + selectedStrokeExtra.dp.toPx()
                                        } else {
                                            strokeWidth
                                        },
                                        cap = StrokeCap.Butt,
                                    ),
                                )
                            }
                            startAngle += slice.share * 360f * reveal
                        }
                    }

                    AnimatedContent(
                        targetState = selectedSlice,
                        transitionSpec = {
                            fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                        },
                        label = "donut-center-metric",
                    ) { slice ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = SpendwiseSpacing.xl),
                        ) {
                            Text(
                                text = slice?.category ?: stringResource(R.string.analysis_chart_donut_total),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = slice?.amountFormatted ?: totalFormatted,
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                            slice?.let { active ->
                                Text(
                                    text = "${(active.share * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                ) {
                    slices.forEachIndexed { index, slice ->
                        val isSelected = selectedIndex == index
                        val dotColor = palette[index % palette.size]
                        val pct = (slice.share * 100f).roundToInt()
                        Row(
                            modifier = Modifier
                                .clip(SpendwiseShapes.badge)
                                .background(
                                    if (isSelected) {
                                        dotColor.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                )
                                .clickable {
                                    selectedIndex = if (isSelected) null else index
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                .padding(
                                    horizontal = SpendwiseSpacing.sm,
                                    vertical = SpendwiseSpacing.xxs,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Text(
                                text = "${slice.category} ($pct%)",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}
