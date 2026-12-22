package com.example.spendwise.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.theme.tabular
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun SafeToSpendCard(
    transactions: List<ImportedTransaction>,
    emiPlans: List<EmiPlan>,
    budgetPreferences: BudgetPreferences,
    currencyPreferences: CurrencyPreferences,
    onOpenAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSpendwiseDarkSurface()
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
    val budgetLimit = budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }
    val rawFraction = if (budgetLimit != null) {
        snapshot.spentInCycle
            .divide(budgetLimit, 4, RoundingMode.HALF_UP)
            .toFloat()
            .coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "safe-to-spend-progress",
    )
    val warningColor = colorResource(if (isDark) R.color.warning_dark else R.color.warning_light)
    val targetBarColor = when {
        snapshot.isOverBudget -> MaterialTheme.colorScheme.error
        rawFraction >= 0.8f -> warningColor
        else -> MaterialTheme.colorScheme.tertiary
    }
    val barColor by animateColorAsState(
        targetValue = targetBarColor,
        label = "safe-to-spend-color",
    )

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
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
                            style = MaterialTheme.typography.titleLarge.tabular(),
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
                            dotColor = targetBarColor,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    ) {
                        if (animatedProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(barColor),
                            )
                        }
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
                        style = MaterialTheme.typography.titleMedium.tabular(),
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
