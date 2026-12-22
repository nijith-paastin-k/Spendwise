package com.example.spendwise.ui.analysis

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.BudgetAlertLevel
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.BudgetStatus
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.PeriodSummary
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal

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
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(stringResource(R.string.analysis_budgets_title))
            TextButton(onClick = { showEditDialog = true }) {
                Text(stringResource(R.string.analysis_budgets_edit_action))
            }
        }

        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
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
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
                BudgetAlertLevel.EXCEEDED_100 -> SpendwiseGlassPill(
                    label = stringResource(R.string.analysis_budgets_exceeded_100),
                    dotColor = MaterialTheme.colorScheme.error,
                    accentColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.error,
                )
                BudgetAlertLevel.WARNING_80 -> SpendwiseGlassPill(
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        LinearProgressIndicator(
            progress = { status.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendwiseDimensions.progressHeight)
                .clip(SpendwiseShapes.badge),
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
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
