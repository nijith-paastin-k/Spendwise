package com.example.spendwise.ui.emi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.example.spendwise.R
import com.example.spendwise.domain.emi.EmiPayoffPlanner
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.PayoffStrategy
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal

@Composable
fun EmiPayoffPlannerCard(
    plans: List<EmiPlan>,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
) {
    var strategy by rememberSaveable { mutableStateOf(PayoffStrategy.AVALANCHE) }
    var extraInput by rememberSaveable { mutableStateOf("") }
    val extraAmount = extraInput.trim().toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO)
        ?: BigDecimal.ZERO
    val simulation = remember(plans, strategy, extraAmount) {
        EmiPayoffPlanner.simulate(
            plans = plans,
            strategy = strategy,
            extraMonthlyPayment = extraAmount,
        )
    } ?: return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.emi_planner_title))
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                    FilterChip(
                        selected = strategy == PayoffStrategy.AVALANCHE,
                        onClick = { strategy = PayoffStrategy.AVALANCHE },
                        label = { Text(stringResource(R.string.emi_planner_avalanche)) },
                    )
                    FilterChip(
                        selected = strategy == PayoffStrategy.SNOWBALL,
                        onClick = { strategy = PayoffStrategy.SNOWBALL },
                        label = { Text(stringResource(R.string.emi_planner_snowball)) },
                    )
                }
                Text(
                    text = stringResource(
                        if (strategy == PayoffStrategy.AVALANCHE) {
                            R.string.emi_planner_avalanche_hint
                        } else {
                            R.string.emi_planner_snowball_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedTextField(
                    value = extraInput,
                    onValueChange = { input ->
                        extraInput = input.filter { it.isDigit() || it == '.' }
                    },
                    label = { Text(stringResource(R.string.emi_planner_extra_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = stringResource(
                        R.string.emi_planner_payoff_summary,
                        simulation.totalMonths,
                        CurrencyFormatter.format(simulation.totalInterestPaid, currencyPreferences),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (simulation.monthsSaved > 0 || simulation.interestSaved > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(
                            R.string.emi_planner_savings,
                            simulation.monthsSaved,
                            CurrencyFormatter.format(simulation.interestSaved, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                simulation.orderedPlans.forEachIndexed { index, item ->
                    Text(
                        text = stringResource(
                            R.string.emi_planner_order_item,
                            index + 1,
                            item.name,
                            item.payoffMonth,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
