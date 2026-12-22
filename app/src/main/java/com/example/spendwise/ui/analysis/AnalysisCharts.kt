package com.example.spendwise.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

private const val MAX_TREND_MONTHS = 6
private const val MAX_DONUT_SLICES = 6

private val DONUT_PALETTE = listOf(
    Color(0xFF2563EB),
    Color(0xFF059669),
    Color(0xFFD97706),
    Color(0xFFDC2626),
    Color(0xFF7C3AED),
    Color(0xFF0891B2),
    Color(0xFF64748B),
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

    var selectedKey by remember(months) {
        mutableStateOf(months.lastOrNull()?.key)
    }
    val selectedMonth = months.firstOrNull { it.key == selectedKey } ?: months.last()

    val maxAmount = remember(months) {
        months.maxOfOrNull { maxOf(it.income, it.expense) }
            ?.takeIf { it > BigDecimal.ZERO }
            ?: BigDecimal.ONE
    }
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val expenseColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val selectedHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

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
                        .height(168.dp),
                ) {
                    val slotWidth = size.width / months.size
                    val chartBottom = size.height - 8.dp.toPx()
                    val usableHeight = (chartBottom - 8.dp.toPx()).coerceAtLeast(1f)
                    val barCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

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
                        if (month.key == selectedMonth.key) {
                            drawRoundRect(
                                color = selectedHighlightColor,
                                topLeft = Offset(slotLeft + 4.dp.toPx(), 0f),
                                size = Size(slotWidth - 8.dp.toPx(), chartBottom),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            )
                        }
                        val barWidth = (slotWidth * 0.28f).coerceIn(6.dp.toPx(), 20.dp.toPx())
                        val gap = 3.dp.toPx()
                        val groupWidth = barWidth * 2f + gap
                        val groupStart = slotLeft + (slotWidth - groupWidth) / 2f

                        val incomeRatio = month.income
                            .divide(maxAmount, 4, RoundingMode.HALF_UP)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        val incomeHeight = (usableHeight * incomeRatio)
                            .coerceAtLeast(if (month.income > BigDecimal.ZERO) 3.dp.toPx() else 0f)
                        if (incomeHeight > 0f) {
                            drawRoundRect(
                                color = if (month.key == selectedMonth.key) incomeColor else incomeColor.copy(alpha = 0.7f),
                                topLeft = Offset(groupStart, chartBottom - incomeHeight),
                                size = Size(barWidth, incomeHeight),
                                cornerRadius = barCorner,
                            )
                        }

                        val expenseRatio = month.expense
                            .divide(maxAmount, 4, RoundingMode.HALF_UP)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        val expenseHeight = (usableHeight * expenseRatio)
                            .coerceAtLeast(if (month.expense > BigDecimal.ZERO) 3.dp.toPx() else 0f)
                        if (expenseHeight > 0f) {
                            drawRoundRect(
                                color = if (month.key == selectedMonth.key) expenseColor else expenseColor.copy(alpha = 0.7f),
                                topLeft = Offset(groupStart + barWidth + gap, chartBottom - expenseHeight),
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
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable { selectedKey = month.key }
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = stringResource(
                        R.string.analysis_chart_selected_month,
                        selectedMonth.label,
                        selectedMonth.incomeFormatted,
                        selectedMonth.expenseFormatted,
                        selectedMonth.netMovementFormatted,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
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

    val slices = remember(categories) {
        val top = categories.take(MAX_DONUT_SLICES)
        val remainder = categories.drop(MAX_DONUT_SLICES)
        if (remainder.isEmpty()) {
            top
        } else {
            val otherAmount = remainder.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            val otherShare = remainder.sumOf { it.share.toDouble() }.toFloat().coerceIn(0f, 1f)
            top + CategoryBreakdownItem(
                category = "Other",
                amount = otherAmount,
                amountFormatted = CurrencyFormatter.format(otherAmount, currencyPreferences),
                share = otherShare,
                count = remainder.sumOf { it.count },
            )
        }
    }

    var selectedIndex by remember(slices) { mutableStateOf<Int?>(null) }
    val selectedSlice = selectedIndex?.let { slices.getOrNull(it) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val totalFormatted = remember(totalExpense, currencyPreferences) {
        CurrencyFormatter.format(totalExpense, currencyPreferences, allowCompact = true)
    }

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
                    modifier = Modifier.size(184.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(172.dp)) {
                        val strokeWidth = 24.dp.toPx()
                        val arcInset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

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
                        slices.forEachIndexed { index, slice ->
                            val sweep = (slice.share * 360f).coerceAtLeast(0f)
                            val color = DONUT_PALETTE[index % DONUT_PALETTE.size]
                            val isSelected = selectedIndex == null || selectedIndex == index
                            if (sweep > 0.5f) {
                                drawArc(
                                    color = if (isSelected) color else color.copy(alpha = 0.3f),
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                                    useCenter = false,
                                    topLeft = Offset(arcInset, arcInset),
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (selectedIndex == index) strokeWidth + 4.dp.toPx() else strokeWidth,
                                        cap = StrokeCap.Butt,
                                    ),
                                )
                            }
                            startAngle += sweep
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = SpendwiseSpacing.xl),
                    ) {
                        Text(
                            text = selectedSlice?.category ?: stringResource(R.string.analysis_chart_donut_total),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = selectedSlice?.amountFormatted ?: totalFormatted,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        selectedSlice?.let { slice ->
                            Text(
                                text = "${(slice.share * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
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
                        val dotColor = DONUT_PALETTE[index % DONUT_PALETTE.size]
                        val pct = (slice.share * 100f).roundToInt()
                        Row(
                            modifier = Modifier
                                .clip(SpendwiseShapes.badge)
                                .background(
                                    if (isSelected) {
                                        dotColor.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                )
                                .clickable {
                                    selectedIndex = if (isSelected) null else index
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
                                style = MaterialTheme.typography.labelSmall,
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
