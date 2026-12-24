package com.example.finvault.presentation.screens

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finvault.R
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.domain.model.AnalysisDateRange
import com.example.finvault.domain.model.AnalysisFilter
import com.example.finvault.domain.model.BudgetAlertLevel
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.BudgetStatus
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.billKey
import com.example.finvault.domain.usecase.CategoryBreakdownItem
import com.example.finvault.domain.usecase.DailyBreakdown
import com.example.finvault.domain.usecase.DescriptionSummary
import com.example.finvault.domain.usecase.ExpenseChangeDirection
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import com.example.finvault.domain.usecase.MonthComparison
import com.example.finvault.domain.usecase.PeriodSummary
import com.example.finvault.domain.usecase.RecurringBill
import com.example.finvault.domain.usecase.RecurringBillsDetector
import com.example.finvault.domain.usecase.RecurringCadence
import com.example.finvault.presentation.utils.CategorySummaryRow
import com.example.finvault.presentation.utils.EmptyState
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultGlassPill
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.FinVaultTopBar
import com.example.finvault.presentation.utils.isFinVaultDarkSurface
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.tabular
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val INITIAL_DAILY_LIMIT = 10

@Composable
fun AnalysisScreen(
    summary: ImportedSummary,
    emiPlans: List<EmiPlan> = emptyList(),
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    transactions: List<ImportedTransaction> = emptyList(),
    budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    categoryPreferences: CategoryPreferences = CategoryPreferences.DEFAULT,
    onBudgetPreferencesChange: (BudgetPreferences) -> Unit = {},
    savingsGoals: List<SavingsGoal> = emptyList(),
    onSaveGoal: (SavingsGoal) -> Unit = {},
    onContributeGoal: ((String, BigDecimal) -> Unit)? = null,
    onDeleteGoal: (String) -> Unit = {},
    trackedBillStates: Map<String, TrackedBillState> = emptyMap(),
    onSetBillStatus: ((String, TrackedBillStatus) -> Unit)? = null,
    onDrillDownCategory: ((String) -> Unit)? = null,
) {
    var selectedRange by rememberSaveable { mutableStateOf(AnalysisDateRange.ALL) }
    var customStartDate by rememberSaveable { mutableStateOf("") }
    var customEndDate by rememberSaveable { mutableStateOf("") }
    val filteredTransactions = remember(transactions, selectedRange, customStartDate, customEndDate) {
        AnalysisFilter.filterByDateRange(
            transactions = transactions,
            range = selectedRange,
            customStartDate = customStartDate,
            customEndDate = customEndDate,
        )
    }
    val activeSummary = remember(filteredTransactions, transactions, summary, currencyPreferences) {
        if (transactions.isNotEmpty() && selectedRange != AnalysisDateRange.ALL) {
            ImportedTransactionAnalytics.summarize(filteredTransactions, currencyPreferences)
        } else {
            summary
        }
    }
    val recurringBills = remember(transactions) {
        RecurringBillsDetector.detect(transactions)
    }

    val hasAnyStatementData = summary.hasData && summary.latestMonth != null
    val hasStatementData = activeSummary.hasData && activeSummary.latestMonth != null
    val hasEmiData = emiPlans.isNotEmpty()
    val defaultExpandedMonth = activeSummary.latestMonth?.key
    var expandedMonthKey by rememberSaveable(defaultExpandedMonth) {
        mutableStateOf(defaultExpandedMonth)
    }
    var showAllDays by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = FinVaultSpacing.screen,
            vertical = FinVaultSpacing.lg,
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.lg),
    ) {
        item {
            FinVaultTopBar(
                title = stringResource(R.string.nav_analysis),
            )
        }

        if (!hasAnyStatementData && !hasEmiData) {
            item {
                EmptyState(
                    title = stringResource(R.string.analysis_empty_title),
                    message = stringResource(R.string.analysis_empty_message),
                    icon = FinVaultGlyphs.analysis,
                )
            }
        } else {
            if (hasAnyStatementData) {
                if (transactions.isNotEmpty()) {
                    item(key = "analysis-range-filters") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                        ) {
                            AnalysisDateRange.entries.forEach { range ->
                                FilterChip(
                                    selected = selectedRange == range,
                                    onClick = { selectedRange = range },
                                    label = { Text(stringResource(range.labelRes)) },
                                )
                            }
                        }
                    }
                    if (selectedRange == AnalysisDateRange.CUSTOM) {
                        item(key = "analysis-custom-range-inputs") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                            ) {
                                OutlinedTextField(
                                    value = customStartDate,
                                    onValueChange = { customStartDate = it.take(10) },
                                    label = { Text(stringResource(R.string.analysis_custom_start_label)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = customEndDate,
                                    onValueChange = { customEndDate = it.take(10) },
                                    label = { Text(stringResource(R.string.analysis_custom_end_label)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                item(key = "analysis-budgets") {
                    BudgetsSectionCard(
                        latestMonth = summary.latestMonth,
                        budgetPreferences = budgetPreferences,
                        categoryPreferences = categoryPreferences,
                        currencyPreferences = currencyPreferences,
                        onBudgetPreferencesChange = onBudgetPreferencesChange,
                        onCategoryClick = onDrillDownCategory,
                    )
                }

                item(key = "analysis-savings-goals") {
                    SavingsGoalsCard(
                        goals = savingsGoals,
                        currencyPreferences = currencyPreferences,
                        onSaveGoal = onSaveGoal,
                        onContribute = onContributeGoal,
                        onDeleteGoal = onDeleteGoal,
                    )
                }

                if (hasStatementData) {
                    item {
                        OverallSummarySection(summary = activeSummary)
                    }

                    if (activeSummary.monthlySummaries.isNotEmpty()) {
                        item(key = "analysis-trend-chart") {
                            MonthlyIncomeExpenseBarChart(
                                monthlySummaries = activeSummary.monthlySummaries,
                            )
                        }
                    }

                    if (activeSummary.overallCategoryBreakdown.isNotEmpty()) {
                        item(key = "analysis-donut-chart") {
                            CategoryDonutChart(
                                categories = activeSummary.overallCategoryBreakdown,
                                totalExpense = activeSummary.totalExpense,
                                currencyPreferences = currencyPreferences,
                            )
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                                SectionHeader(stringResource(R.string.analysis_overall_categories))
                                CategoryBreakdownCard(
                                    categories = activeSummary.overallCategoryBreakdown,
                                    onCategoryClick = onDrillDownCategory,
                                )
                            }
                        }
                    }
                } else {
                    item {
                        EmptyState(
                            title = stringResource(R.string.analysis_statement_empty_title),
                            message = stringResource(R.string.analysis_statement_empty_message),
                        )
                    }
                }

                if (recurringBills.isNotEmpty()) {
                    item(key = "analysis-recurring-bills") {
                        RecurringBillsCard(
                            bills = recurringBills,
                            currencyPreferences = currencyPreferences,
                            trackedStates = trackedBillStates,
                            onSetBillStatus = onSetBillStatus,
                        )
                    }
                }

                if (hasStatementData && activeSummary.monthlySummaries.isNotEmpty()) {
                    item {
                        SectionHeader(stringResource(R.string.analysis_monthly_section))
                    }
                    activeSummary.monthlySummaries.forEach { month ->
                        item(key = "month-card-${month.key}") {
                            MonthlyBreakdownCard(
                                month = month,
                                isExpanded = expandedMonthKey == month.key,
                                onToggle = {
                                    expandedMonthKey = if (expandedMonthKey == month.key) null else month.key
                                }
                            )
                        }
                    }
                }

                if (hasStatementData) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                            SectionHeader(stringResource(R.string.month_on_month))
                            val comparison = activeSummary.monthComparison
                        FinVaultCard {
                            Column(
                                Modifier.fillMaxWidth().padding(FinVaultSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                            ) {
                                if (comparison != null) {
                                    Text(
                                        stringResource(
                                            R.string.month_comparison,
                                            comparison.latestLabel,
                                            comparison.previousLabel,
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        comparisonSummaryText(comparison),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        stringResource(
                                            R.string.comparison_values,
                                            comparison.previousLabel,
                                            comparison.previousExpenseFormatted,
                                            comparison.latestLabel,
                                            comparison.latestExpenseFormatted,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                } else {
                                    Text(
                                        stringResource(R.string.analysis_need_two_months),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                    }
                }

                if (hasStatementData && activeSummary.dailySummaries.isNotEmpty()) {
                    val visibleDays = if (showAllDays) {
                        activeSummary.dailySummaries
                    } else {
                        activeSummary.dailySummaries.take(INITIAL_DAILY_LIMIT)
                    }
                    item {
                        SectionHeader(stringResource(R.string.analysis_daily_section))
                    }
                    item(key = "daily-breakdown-card") {
                        FinVaultCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(FinVaultSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
                            ) {
                                visibleDays.forEachIndexed { index, day ->
                                    DailyBreakdownRow(day = day)
                                    if (index != visibleDays.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    }
                                }
                                if (activeSummary.dailySummaries.size > INITIAL_DAILY_LIMIT) {
                                    TextButton(
                                        onClick = { showAllDays = !showAllDays },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(
                                            if (showAllDays) {
                                                stringResource(R.string.analysis_show_fewer_days)
                                            } else {
                                                stringResource(
                                                    R.string.analysis_show_all_days,
                                                    activeSummary.dailySummaries.size
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (hasEmiData) {
                item {
                    EmiAnalysisSection(
                        plans = emiPlans,
                        currencyPreferences = currencyPreferences,
                    )
                }
            }

            if (!hasAnyStatementData) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        SectionHeader(stringResource(R.string.analysis_statement_section))
                        EmptyState(
                            title = stringResource(R.string.analysis_statement_empty_title),
                            message = stringResource(R.string.analysis_statement_empty_message),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallSummarySection(summary: ImportedSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
        SectionHeader(stringResource(R.string.analysis_overall_section))
        FinVaultCard {
            Column(
                Modifier.fillMaxWidth().padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                AnalysisMetric(
                    label = stringResource(R.string.analysis_overall_spent),
                    amount = summary.totalExpenseFormatted,
                    isIncome = false,
                )
                AnalysisMetric(
                    label = stringResource(R.string.analysis_overall_received),
                    amount = summary.totalIncomeFormatted,
                    isIncome = true,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    stringResource(R.string.analysis_overall_net),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    summary.netMovementFormatted,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    pluralStringResource(
                        R.plurals.analysis_span_summary,
                        summary.monthCount,
                        summary.monthCount,
                        summary.dayCount,
                        summary.transactionCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    categories: List<CategoryBreakdownItem>,
    onCategoryClick: ((String) -> Unit)? = null,
) {
    FinVaultCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
        ) {
            categories.forEachIndexed { index, item ->
                Column(
                    modifier = if (onCategoryClick != null) {
                        Modifier.fillMaxWidth().clickable { onCategoryClick(item.category) }
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                ) {
                    CategorySummaryRow(
                        category = item.category,
                        amount = item.amountFormatted,
                        progress = item.share
                    )
                    if (item.items.isNotEmpty()) {
                        ItemChipsRow(items = item.items.take(4))
                    }
                }
                if (index != categories.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun MonthlyBreakdownCard(
    month: PeriodSummary,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    FinVaultCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(FinVaultSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                ) {
                    Text(
                        text = month.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        Text(
                            text = stringResource(R.string.analysis_month_spent_label, month.expenseFormatted),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        if (month.income > BigDecimal.ZERO) {
                            Text(
                                text = stringResource(R.string.analysis_month_received_label, month.incomeFormatted),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            }

            if (isExpanded) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                    color = MaterialTheme.colorScheme.outline
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.expense_entries,
                            month.expenseCount,
                            month.expenseCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.analysis_net_inline, month.netMovementFormatted),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (month.categoryBreakdown.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.analysis_month_categories_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        month.categoryBreakdown.forEach { cat ->
                            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                                CategorySummaryRow(
                                    category = cat.category,
                                    amount = cat.amountFormatted,
                                    progress = cat.share
                                )
                                if (cat.items.isNotEmpty()) {
                                    ItemChipsRow(items = cat.items.take(4))
                                }
                            }
                        }
                    }
                }

                if (month.itemBreakdown.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = stringResource(R.string.analysis_month_items_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    ItemSummaryList(items = month.itemBreakdown)
                }
                }
            }
        }
    }
}

@Composable
private fun DailyBreakdownRow(day: DailyBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = day.dateLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                if (day.income > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(R.string.analysis_day_received_label, day.incomeFormatted),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (day.expense > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(R.string.analysis_day_spent_label, day.expenseFormatted),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (day.categoryBreakdown.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                day.categoryBreakdown.forEach { cat ->
                    EmiSummaryRow(label = cat.category, value = cat.amountFormatted)
                }
            }
        }
        if (day.itemBreakdown.isNotEmpty()) {
            Text(
                text = stringResource(R.string.analysis_day_items_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            ItemSummaryList(items = day.itemBreakdown)
        }
    }
}

@Composable
private fun ItemSummaryList(items: List<DescriptionSummary>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FinVaultShapes.compact)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        items.forEachIndexed { index, item ->
            val lineText = if (item.count > 1) {
                stringResource(R.string.item_summary_multi_row, item.description, item.count, item.amount)
            } else {
                stringResource(R.string.item_summary_single_row, item.description, item.amount)
            }
            Text(
                text = lineText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (index != items.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun ItemChipsRow(items: List<DescriptionSummary>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        items.forEach { item ->
            val label = if (item.count > 1) {
                stringResource(R.string.analysis_item_count_label, item.description, item.count)
            } else {
                item.description
            }
            Box(
                modifier = Modifier
                    .clip(FinVaultShapes.badge)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(
                        horizontal = FinVaultSpacing.xs,
                        vertical = FinVaultSpacing.xxs
                    )
            ) {
                Text(
                    text = stringResource(R.string.analysis_item_amount_label, label, item.amount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmiAnalysisSection(
    plans: List<EmiPlan>,
    currencyPreferences: CurrencyPreferences,
) {
    val activePlans = plans.filterNot { it.isCompleted }
    val monthlyCommitment = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
    val totalRemaining = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.remainingAmount }
    val totalPrincipal = plans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.totalLoanAmount }
    val totalOutstanding = plans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.currentOutstanding }
    val totalPaidInstallments = plans.sumOf { it.paidInstallments }
    val totalInstallments = plans.sumOf { it.totalInstallments }
    val overallProgress = if (totalInstallments > 0) {
        (totalPaidInstallments.toFloat() / totalInstallments.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
        SectionHeader(stringResource(R.string.analysis_emi_section))
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.analysis_monthly_commitment_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FinVaultGlassPill(
                            label = pluralStringResource(
                                R.plurals.analysis_active_emi_count,
                                activePlans.size,
                                activePlans.size,
                            ),
                            dotColor = if (activePlans.isNotEmpty()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            accentColor = if (activePlans.isNotEmpty()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                null
                            },
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.emi_per_month,
                            CurrencyFormatter.format(monthlyCommitment, currencyPreferences, allowCompact = true),
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                    EmiSummaryRow(
                        label = stringResource(R.string.analysis_emi_total_loan),
                        value = CurrencyFormatter.format(totalPrincipal, currencyPreferences, allowCompact = true),
                    )
                    EmiSummaryRow(
                        label = stringResource(R.string.analysis_emi_principal_outstanding),
                        value = CurrencyFormatter.format(totalOutstanding, currencyPreferences, allowCompact = true),
                    )
                    EmiSummaryRow(
                        label = stringResource(R.string.analysis_emi_remaining_with_interest),
                        value = CurrencyFormatter.format(totalRemaining, currencyPreferences, allowCompact = true),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                    EmiSummaryRow(
                        label = stringResource(R.string.analysis_emi_progress_label),
                        value = stringResource(
                            R.string.emi_progress_label,
                            totalPaidInstallments,
                            totalInstallments,
                        ),
                    )
                    LinearProgressIndicator(
                        progress = { overallProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(FinVaultDimensions.progressHeight)
                            .clip(FinVaultShapes.badge),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }

        if (activePlans.isNotEmpty() && monthlyCommitment > BigDecimal.ZERO) {
            SectionHeader(stringResource(R.string.analysis_emi_breakdown_title))
            FinVaultCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.lg),
                ) {
                    activePlans.forEach { plan ->
                        val share = plan.monthlyAmount
                            .divide(monthlyCommitment, 4, RoundingMode.HALF_UP)
                            .toFloat()
                        CategorySummaryRow(
                            category = plan.name,
                            amount = stringResource(
                                R.string.emi_per_month,
                                CurrencyFormatter.format(plan.monthlyAmount, currencyPreferences),
                            ),
                            progress = share,
                            accent = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmiSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun comparisonSummaryText(comparison: MonthComparison): String = when (comparison.direction) {
    ExpenseChangeDirection.LOWER -> if (comparison.percentText != null) {
        stringResource(
            R.string.debits_lower_comparison_pct,
            comparison.differenceFormatted,
            comparison.latestLabel,
            comparison.percentText,
        )
    } else {
        stringResource(
            R.string.debits_lower_comparison_no_pct,
            comparison.differenceFormatted,
            comparison.latestLabel,
        )
    }
    ExpenseChangeDirection.HIGHER -> if (comparison.percentText != null) {
        stringResource(
            R.string.debits_higher_comparison_pct,
            comparison.differenceFormatted,
            comparison.latestLabel,
            comparison.percentText,
        )
    } else {
        stringResource(
            R.string.debits_higher_comparison_no_pct,
            comparison.differenceFormatted,
            comparison.latestLabel,
        )
    }
    ExpenseChangeDirection.SAME -> stringResource(
        R.string.debits_same_comparison,
        comparison.previousLabel,
        comparison.latestLabel,
    )
}

@Composable
private fun AnalysisMetric(label: String, amount: String, isIncome: Boolean) {
    val tint = if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = amount,
            color = tint,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_chart_trend_title))
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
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
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                ) {
                    months.forEach { month ->
                        val isSelected = month.key == selectedMonth.key
                        val shortLabel = month.label.substringBefore(' ').take(3)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(FinVaultShapes.badge)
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
                                .padding(vertical = FinVaultSpacing.xxs),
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

    val isDark = isFinVaultDarkSurface()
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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_chart_donut_title))
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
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
                            modifier = Modifier.padding(horizontal = FinVaultSpacing.xl),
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
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    slices.forEachIndexed { index, slice ->
                        val isSelected = selectedIndex == index
                        val dotColor = palette[index % palette.size]
                        val pct = (slice.share * 100f).roundToInt()
                        Row(
                            modifier = Modifier
                                .clip(FinVaultShapes.badge)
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
                                    horizontal = FinVaultSpacing.sm,
                                    vertical = FinVaultSpacing.xxs,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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

private val AMBER_WARNING_COLOR = Color(0xFFD97706)

@Composable
fun BudgetsSectionCard(
    latestMonth: PeriodSummary?,
    budgetPreferences: BudgetPreferences,
    categoryPreferences: CategoryPreferences,
    currencyPreferences: CurrencyPreferences,
    onBudgetPreferencesChange: (BudgetPreferences) -> Unit,
    modifier: Modifier = Modifier,
    onCategoryClick: ((String) -> Unit)? = null,
) {
    var showEditDialog by remember { mutableStateOf(false) }

    val overallLabel = stringResource(R.string.analysis_budgets_overall_label)
    val statuses = remember(latestMonth, budgetPreferences, overallLabel) {
        buildList {
            budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }?.let { limit ->
                add(
                    BudgetPreferences.evaluate(
                        label = overallLabel,
                        spent = latestMonth?.expense ?: BigDecimal.ZERO,
                        limit = limit,
                    ),
                )
            }
            val spentByCategory = latestMonth?.categoryBreakdown
                ?.associate { it.category.lowercase() to it.amount }
                .orEmpty()
            budgetPreferences.categoryBudgets.entries
                .sortedBy { it.key.lowercase() }
                .forEach { [category, limit] ->
                    if (limit > BigDecimal.ZERO) {
                        add(
                            BudgetPreferences.evaluate(
                                label = category,
                                spent = spentByCategory[category.lowercase()] ?: BigDecimal.ZERO,
                                limit = limit,
                            ),
                        )
                    }
                }
        }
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
                title = stringResource(R.string.analysis_budgets_title),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showEditDialog = true }) {
                Text(stringResource(R.string.analysis_budgets_edit_action))
            }
        }

        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                if (statuses.isEmpty()) {
                    Text(
                        text = stringResource(R.string.analysis_budgets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    if (latestMonth != null) {
                        Text(
                            text = latestMonth.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    statuses.forEachIndexed { index, status ->
                        val isCategoryRow = status.label != overallLabel
                        BudgetProgressRow(
                            status = status,
                            currencyPreferences = currencyPreferences,
                            onClick = if (isCategoryRow && onCategoryClick != null) {
                                { onCategoryClick(status.label) }
                            } else {
                                null
                            },
                        )
                        if (index != statuses.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val categories = remember(categoryPreferences, latestMonth, budgetPreferences) {
            (categoryPreferences.allDebitCategories() +
                latestMonth?.categoryBreakdown.orEmpty().map { it.category } +
                budgetPreferences.categoryBudgets.keys)
                .distinctBy { it.lowercase() }
        }
        EditBudgetsDialog(
            current = budgetPreferences,
            categories = categories,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onBudgetPreferencesChange(updated)
                showEditDialog = false
            },
        )
    }
}

@Composable
private fun BudgetProgressRow(
    status: BudgetStatus,
    currencyPreferences: CurrencyPreferences,
    onClick: (() -> Unit)? = null,
) {
    val barColor = when (status.alertLevel) {
        BudgetAlertLevel.EXCEEDED_100 -> MaterialTheme.colorScheme.error
        BudgetAlertLevel.WARNING_80 -> AMBER_WARNING_COLOR
        BudgetAlertLevel.NORMAL -> MaterialTheme.colorScheme.primary
    }
    val spentText = CurrencyFormatter.format(status.spent, currencyPreferences, allowCompact = true)
    val limitText = CurrencyFormatter.format(status.limit, currencyPreferences, allowCompact = true)

    Column(
        modifier = if (onClick != null) {
            Modifier.fillMaxWidth().clickable(onClick = onClick)
        } else {
            Modifier.fillMaxWidth()
        },
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = status.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when (status.alertLevel) {
                BudgetAlertLevel.EXCEEDED_100 -> FinVaultGlassPill(
                    label = stringResource(R.string.analysis_budgets_exceeded_100),
                    dotColor = MaterialTheme.colorScheme.error,
                    accentColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.error,
                )
                BudgetAlertLevel.WARNING_80 -> FinVaultGlassPill(
                    label = stringResource(R.string.analysis_budgets_warning_80),
                    dotColor = AMBER_WARNING_COLOR,
                    accentColor = AMBER_WARNING_COLOR,
                    contentColor = AMBER_WARNING_COLOR,
                )
                BudgetAlertLevel.NORMAL -> Unit
            }
        }
        Text(
            text = stringResource(
                R.string.analysis_budgets_progress_format,
                spentText,
                limitText,
                status.percentUsed,
            ),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.secondary,
        )
        LinearProgressIndicator(
            progress = { status.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.progressHeight)
                .clip(FinVaultShapes.badge),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun EditBudgetsDialog(
    current: BudgetPreferences,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (BudgetPreferences) -> Unit,
) {
    var overallInput by remember(current) {
        mutableStateOf(current.monthlyOverallBudget?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    var cycleDayInput by remember(current) {
        mutableStateOf(current.normalizedCycleStartDay.toString())
    }
    val categoryInputs = remember(current, categories) {
        mutableStateMapOf<String, String>().apply {
            categories.forEach { category ->
                val value = current.categoryBudgets.entries
                    .firstOrNull { it.key.equals(category, ignoreCase = true) }
                    ?.value
                put(category, value?.stripTrailingZeros()?.toPlainString().orEmpty())
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.analysis_budgets_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                OutlinedTextField(
                    value = overallInput,
                    onValueChange = { input ->
                        overallInput = sanitizeDecimalInput(input)
                    },
                    label = { Text(stringResource(R.string.analysis_budgets_overall_input)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cycleDayInput,
                    onValueChange = { input ->
                        cycleDayInput = input.filter { it.isDigit() }.take(2)
                    },
                    label = { Text(stringResource(R.string.analysis_budgets_cycle_day_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.analysis_budgets_category_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                categories.forEach { category ->
                    OutlinedTextField(
                        value = categoryInputs[category].orEmpty(),
                        onValueChange = { input ->
                            categoryInputs[category] = sanitizeDecimalInput(input)
                        },
                        label = { Text(category) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val overall = parsePositiveDecimal(overallInput)
                    val categoryMap = buildMap {
                        categories.forEach { category ->
                            val parsed = parsePositiveDecimal(categoryInputs[category].orEmpty())
                            if (parsed != null) {
                                put(category, parsed)
                            }
                        }
                    }
                    val parsedCycleDay = cycleDayInput.toIntOrNull()
                        ?.coerceIn(BudgetPreferences.MIN_CYCLE_DAY, BudgetPreferences.MAX_CYCLE_DAY)
                        ?: current.normalizedCycleStartDay
                    onSave(
                        BudgetPreferences(
                            monthlyOverallBudget = overall,
                            categoryBudgets = categoryMap,
                            cycleStartDay = parsedCycleDay,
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

private fun sanitizeDecimalInput(input: String): String {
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

private fun parsePositiveDecimal(value: String): BigDecimal? =
    value.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

@Composable
fun RecurringBillsCard(
    bills: List<RecurringBill>,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
    trackedStates: Map<String, TrackedBillState> = emptyMap(),
    onSetBillStatus: ((String, TrackedBillStatus) -> Unit)? = null,
) {
    val visibleBills = remember(bills, trackedStates) {
        bills.filter { bill ->
            trackedStates[bill.billKey()]?.status != TrackedBillStatus.DISMISSED
        }
    }
    if (visibleBills.isEmpty()) return

    val totalAnnual = remember(visibleBills) {
        visibleBills.fold(BigDecimal.ZERO) { acc, bill -> acc + bill.estimatedAnnualCost }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_recurring_title))
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                Text(
                    text = stringResource(
                        R.string.analysis_recurring_summary,
                        visibleBills.size,
                        CurrencyFormatter.format(totalAnnual, currencyPreferences, allowCompact = true),
                    ),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.secondary,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                visibleBills.forEachIndexed { index, bill ->
                    val status = trackedStates[bill.billKey()]?.status ?: TrackedBillStatus.ACTIVE
                    RecurringBillRow(
                        bill = bill,
                        status = status,
                        currencyPreferences = currencyPreferences,
                        onSetStatus = if (onSetBillStatus != null) {
                            { newStatus -> onSetBillStatus(bill.billKey(), newStatus) }
                        } else {
                            null
                        },
                    )
                    if (index != visibleBills.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringBillRow(
    bill: RecurringBill,
    status: TrackedBillStatus,
    currencyPreferences: CurrencyPreferences,
    onSetStatus: ((TrackedBillStatus) -> Unit)?,
) {
    val cadenceLabel = when (bill.cadence) {
        RecurringCadence.WEEKLY -> stringResource(R.string.analysis_recurring_cadence_weekly)
        RecurringCadence.MONTHLY -> stringResource(R.string.analysis_recurring_cadence_monthly)
        RecurringCadence.QUARTERLY -> stringResource(R.string.analysis_recurring_cadence_quarterly)
    }
    val nextDueLabel = remember(bill.nextExpectedDate) {
        FinVaultDateFormatter.formatIsoDate(bill.nextExpectedDate)
    }
    val annualLabel = CurrencyFormatter.format(
        amount = bill.estimatedAnnualCost,
        preferences = currencyPreferences,
        allowCompact = true,
    )

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = bill.merchantName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = CurrencyFormatter.format(bill.averageAmount, currencyPreferences),
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                softWrap = false,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.analysis_recurring_next_due,
                    nextDueLabel,
                    annualLabel,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                if (status == TrackedBillStatus.PAID) {
                    FinVaultGlassPill(
                        label = stringResource(R.string.recurring_status_paid),
                        dotColor = MaterialTheme.colorScheme.tertiary,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    )
                } else if (status == TrackedBillStatus.SKIPPED) {
                    FinVaultGlassPill(
                        label = stringResource(R.string.recurring_status_skipped),
                        dotColor = MaterialTheme.colorScheme.secondary,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
                FinVaultGlassPill(
                    label = cadenceLabel,
                    dotColor = MaterialTheme.colorScheme.primary,
                    accentColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (onSetStatus != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                TextButton(onClick = { onSetStatus(TrackedBillStatus.PAID) }) {
                    Text(stringResource(R.string.recurring_mark_paid))
                }
                TextButton(onClick = { onSetStatus(TrackedBillStatus.SKIPPED) }) {
                    Text(stringResource(R.string.recurring_skip))
                }
                TextButton(onClick = { onSetStatus(TrackedBillStatus.DISMISSED) }) {
                    Text(
                        text = stringResource(R.string.recurring_dismiss),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
fun SavingsGoalsCard(
    goals: List<SavingsGoal>,
    currencyPreferences: CurrencyPreferences,
    onSaveGoal: (SavingsGoal) -> Unit,
    onContribute: ((String, BigDecimal) -> Unit)?,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    val today = remember { AnalysisFilter.todayIsoDate() }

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
                title = stringResource(R.string.savings_goals_title),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.savings_goals_add_action))
            }
        }

        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                if (goals.isEmpty()) {
                    Text(
                        text = stringResource(R.string.savings_goals_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    goals.forEachIndexed { index, goal ->
                        SavingsGoalRow(
                            goal = goal,
                            today = today,
                            currencyPreferences = currencyPreferences,
                            onContributeClick = if (onContribute != null) {
                                { contributingGoal = goal }
                            } else {
                                null
                            },
                            onDeleteClick = { onDeleteGoal(goal.id) },
                        )
                        if (index != goals.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSavingsGoalDialog(
            onDismiss = { showAddDialog = false },
            onSave = { goal ->
                onSaveGoal(goal)
                showAddDialog = false
            },
        )
    }

    val activeContributionGoal = contributingGoal
    if (activeContributionGoal != null && onContribute != null) {
        ContributeGoalDialog(
            goal = activeContributionGoal,
            onDismiss = { contributingGoal = null },
            onConfirm = { amount ->
                onContribute(activeContributionGoal.id, amount)
                contributingGoal = null
            },
        )
    }
}

@Composable
private fun SavingsGoalRow(
    goal: SavingsGoal,
    today: String,
    currencyPreferences: CurrencyPreferences,
    onContributeClick: (() -> Unit)?,
    onDeleteClick: () -> Unit,
) {
    val savedText = CurrencyFormatter.format(goal.savedAmount, currencyPreferences, allowCompact = true)
    val targetText = CurrencyFormatter.format(goal.targetAmount, currencyPreferences, allowCompact = true)
    val suggested = remember(goal, today) { goal.suggestedMonthlyContribution(today) }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = goal.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (goal.isCompleted) {
                FinVaultGlassPill(
                    label = stringResource(R.string.savings_goals_completed),
                    dotColor = MaterialTheme.colorScheme.tertiary,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        Text(
            text = stringResource(R.string.savings_goals_progress, savedText, targetText),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.secondary,
        )
        LinearProgressIndicator(
            progress = { goal.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.progressHeight)
                .clip(FinVaultShapes.badge),
            color = if (goal.isCompleted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        if (suggested != null && !goal.isCompleted) {
            Text(
                text = stringResource(
                    R.string.savings_goals_monthly_hint,
                    CurrencyFormatter.format(suggested, currencyPreferences),
                ),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!goal.isCompleted && onContributeClick != null) {
                TextButton(onClick = onContributeClick) {
                    Text(stringResource(R.string.savings_goals_contribute_action))
                }
            }
            TextButton(onClick = onDeleteClick) {
                Text(
                    text = stringResource(R.string.emi_delete_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AddSavingsGoalDialog(
    onDismiss: () -> Unit,
    onSave: (SavingsGoal) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var targetInput by remember { mutableStateOf("") }
    var savedInput by remember { mutableStateOf("") }
    var dateInput by remember { mutableStateOf("") }
    val targetValue = targetInput.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    val canSave = name.isNotBlank() && targetValue != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.savings_goals_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.savings_goals_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = filterDecimal(it) },
                    label = { Text(stringResource(R.string.savings_goals_target_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = savedInput,
                    onValueChange = { savedInput = filterDecimal(it) },
                    label = { Text(stringResource(R.string.savings_goals_saved_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it.take(10) },
                    label = { Text(stringResource(R.string.savings_goals_date_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val target = targetValue ?: return@Button
                    val saved = savedInput.trim().toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO)
                        ?: BigDecimal.ZERO
                    onSave(
                        SavingsGoal(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            targetAmount = target,
                            savedAmount = saved,
                            targetDate = dateInput.trim(),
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

@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onConfirm: (BigDecimal) -> Unit,
) {
    var amountInput by remember { mutableStateOf("") }
    val amount = amountInput.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.savings_goals_contribute_title, goal.name)) },
        text = {
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = filterDecimal(it) },
                label = { Text(stringResource(R.string.savings_goals_amount_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                enabled = amount != null,
                onClick = {
                    val value = amount ?: return@Button
                    onConfirm(value)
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

private fun filterDecimal(input: String): String {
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
