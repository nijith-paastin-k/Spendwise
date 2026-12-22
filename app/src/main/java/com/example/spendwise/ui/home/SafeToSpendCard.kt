package com.example.spendwise.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.CashFlowForecast
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal

@Composable
fun SafeToSpendCard(
    transactions: List<ImportedTransaction>,
    emiPlans: List<EmiPlan>,
    budgetPreferences: BudgetPreferences,
    currencyPreferences: CurrencyPreferences,
    onOpenAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeMonthlyEmi = remember(emiPlans) {
        emiPlans
            .filterNot { it.isCompleted }
            .fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
    }
    val snapshot = remember(transactions, budgetPreferences, activeMonthlyEmi) {
        CashFlowForecast.calculate(
            transactions = transactions,
            budgetPreferences = budgetPreferences,
            activeMonthlyEmi = activeMonthlyEmi,
        )
    }
    val startLabel = remember(snapshot.cycleWindow.startDate) {
        SpendwiseDateFormatter.formatIsoDate(snapshot.cycleWindow.startDate)
    }
    val endLabel = remember(snapshot.cycleWindow.endDate) {
        SpendwiseDateFormatter.formatIsoDate(snapshot.cycleWindow.endDate)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        SectionHeader(
            title = stringResource(R.string.home_forecast_title),
            actionLabel = stringResource(R.string.see_analysis),
            onAction = onOpenAnalysis,
        )
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
            ) {
                Text(
                    text = stringResource(
                        R.string.home_forecast_cycle,
                        startLabel,
                        endLabel,
                        snapshot.cycleWindow.daysRemaining,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (snapshot.hasBudget && snapshot.remainingBudget != null && snapshot.safePerDay != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val headline = if (snapshot.isOverBudget) {
                            stringResource(
                                R.string.home_forecast_over_budget,
                                CurrencyFormatter.format(snapshot.remainingBudget.abs(), currencyPreferences),
                            )
                        } else {
                            stringResource(
                                R.string.home_forecast_safe_per_day,
                                CurrencyFormatter.format(snapshot.safePerDay, currencyPreferences),
                            )
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (snapshot.isOverBudget) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                        SpendwiseGlassPill(
                            label = stringResource(
                                R.string.home_forecast_projected,
                                CurrencyFormatter.format(
                                    snapshot.projectedEndOfCycleSpend,
                                    currencyPreferences,
                                    allowCompact = true,
                                ),
                            ),
                            dotColor = if (snapshot.isOverBudget) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                        )
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.home_forecast_projected,
                            CurrencyFormatter.format(
                                snapshot.projectedEndOfCycleSpend,
                                currencyPreferences,
                            ),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.home_forecast_no_budget_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
