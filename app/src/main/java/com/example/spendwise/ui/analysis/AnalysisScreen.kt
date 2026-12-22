package com.example.spendwise.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.workbook.AnalysisDateRange
import com.example.spendwise.domain.workbook.AnalysisFilter
import com.example.spendwise.domain.workbook.CategoryBreakdownItem
import com.example.spendwise.domain.workbook.DailyBreakdown
import com.example.spendwise.domain.workbook.DescriptionSummary
import com.example.spendwise.domain.workbook.ExpenseChangeDirection
import com.example.spendwise.domain.workbook.ImportedSummary
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionAnalytics
import com.example.spendwise.domain.workbook.MonthComparison
import com.example.spendwise.domain.workbook.PeriodSummary
import com.example.spendwise.domain.workbook.RecurringBillsDetector
import com.example.spendwise.domain.workbook.TrackedBillState
import com.example.spendwise.domain.workbook.TrackedBillStatus
import com.example.spendwise.ui.designsystem.CategorySummaryRow
import com.example.spendwise.ui.designsystem.EmptyState
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.designsystem.SpendwiseGlyphs
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.designsystem.SpendwiseTopBar
import java.math.BigDecimal
import java.math.RoundingMode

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
            horizontal = SpendwiseSpacing.screen,
            vertical = SpendwiseSpacing.lg,
        ),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.lg),
    ) {
        item {
            SpendwiseTopBar(
                title = stringResource(R.string.nav_analysis),
            )
        }

        if (!hasAnyStatementData && !hasEmiData) {
            item {
                EmptyState(
                    title = stringResource(R.string.analysis_empty_title),
                    message = stringResource(R.string.analysis_empty_message),
                    icon = SpendwiseGlyphs.analysis,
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
                            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
                                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
                            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
                        Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                            SectionHeader(stringResource(R.string.month_on_month))
                            val comparison = activeSummary.monthComparison
                        SpendwiseCard {
                            Column(
                                Modifier.fillMaxWidth().padding(SpendwiseSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
                        SpendwiseCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SpendwiseSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
        SectionHeader(stringResource(R.string.analysis_overall_section))
        SpendwiseCard {
            Column(
                Modifier.fillMaxWidth().padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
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
    SpendwiseCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
        ) {
            categories.forEachIndexed { index, item ->
                Column(
                    modifier = if (onCategoryClick != null) {
                        Modifier.fillMaxWidth().clickable { onCategoryClick(item.category) }
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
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
    SpendwiseCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
                ) {
                    Text(
                        text = month.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                        month.categoryBreakdown.forEach { cat ->
                            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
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

@Composable
private fun DailyBreakdownRow(day: DailyBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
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
            .clip(SpendwiseShapes.compact)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = SpendwiseSpacing.sm, vertical = SpendwiseSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
    ) {
        items.forEach { item ->
            val label = if (item.count > 1) {
                stringResource(R.string.analysis_item_count_label, item.description, item.count)
            } else {
                item.description
            }
            Box(
                modifier = Modifier
                    .clip(SpendwiseShapes.badge)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(
                        horizontal = SpendwiseSpacing.xs,
                        vertical = SpendwiseSpacing.xxs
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

    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
        SectionHeader(stringResource(R.string.analysis_emi_section))
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.analysis_monthly_commitment_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        SpendwiseGlassPill(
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
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
                            .height(SpendwiseDimensions.progressHeight)
                            .clip(SpendwiseShapes.badge),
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
            SpendwiseCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpendwiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.lg),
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
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
            style = MaterialTheme.typography.bodySmall,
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
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
