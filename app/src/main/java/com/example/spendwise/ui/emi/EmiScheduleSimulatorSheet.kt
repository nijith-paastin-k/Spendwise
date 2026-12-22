package com.example.spendwise.ui.emi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.emi.AmortizationInstallment
import com.example.spendwise.domain.emi.EmiAmortizationCalculator
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun EmiScheduleSimulatorSheet(
    plan: EmiPlan,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
) {
    val schedule = remember(plan) {
        EmiAmortizationCalculator.generateSchedule(plan)
    }
    var extraMonthlyInput by remember(plan.id) { mutableStateOf("") }
    var lumpSumInput by remember(plan.id) { mutableStateOf("") }

    val extraMonthly = extraMonthlyInput.toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO) ?: BigDecimal.ZERO
    val lumpSum = lumpSumInput.toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO) ?: BigDecimal.ZERO

    val simulation = remember(plan, extraMonthly, lumpSum) {
        EmiAmortizationCalculator.simulatePrepayment(
            plan = plan,
            extraMonthlyAmount = extraMonthly,
            lumpSumAmount = lumpSum,
        )
    }
    val totalPrincipal = remember(schedule) {
        schedule.fold(BigDecimal.ZERO) { acc, row -> acc + row.principal }
    }
    val totalInterest = remember(schedule) {
        schedule.fold(BigDecimal.ZERO) { acc, row -> acc + row.interest }
    }
    val totalPayable = totalPrincipal.add(totalInterest)
    val principalRatio = if (totalPayable > BigDecimal.ZERO) {
        totalPrincipal.divide(totalPayable, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    } else {
        1f
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SpendwiseSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
                Text(
                    text = stringResource(R.string.emi_schedule_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                val sourceLabel = when {
                    plan.hasDocumentSchedule && plan.scheduleDocumentName.isNotBlank() ->
                        stringResource(R.string.emi_schedule_source_document, plan.scheduleDocumentName)
                    plan.hasDocumentSchedule ->
                        stringResource(R.string.emi_schedule_source_document_generic)
                    else ->
                        stringResource(R.string.emi_schedule_source_estimated)
                }
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plan.hasDocumentSchedule) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                )
            }
        }

        if (schedule.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.emi_schedule_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(vertical = SpendwiseSpacing.lg),
                )
            }
        } else {
            item {
                SpendwiseCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SpendwiseSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.emi_schedule_principal_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = CurrencyFormatter.format(totalPrincipal, currencyPreferences, allowCompact = false),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.emi_schedule_total_interest_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = CurrencyFormatter.format(totalInterest, currencyPreferences, allowCompact = false),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(SpendwiseShapes.badge)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (principalRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(principalRatio.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                            val interestRatio = (1f - principalRatio).coerceAtLeast(0f)
                            if (interestRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(interestRatio.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.error),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SpendwiseCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SpendwiseSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.emi_sim_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (simulation.baselineMonthsRemaining == 0) {
                            Text(
                                text = stringResource(R.string.emi_sim_completed_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                            ) {
                                OutlinedTextField(
                                    value = extraMonthlyInput,
                                    onValueChange = { extraMonthlyInput = filterAmountInput(it) },
                                    label = { Text(stringResource(R.string.emi_sim_extra_monthly)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = lumpSumInput,
                                    onValueChange = { lumpSumInput = filterAmountInput(it) },
                                    label = { Text(stringResource(R.string.emi_sim_lump_sum)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = stringResource(
                                    R.string.emi_sim_remaining_months,
                                    simulation.baselineMonthsRemaining,
                                    simulation.simulatedMonthsRemaining,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.emi_sim_months_saved, simulation.monthsSaved),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.emi_sim_interest_saved,
                                        CurrencyFormatter.format(
                                            simulation.interestSaved,
                                            currencyPreferences,
                                            allowCompact = false,
                                        ),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.emi_schedule_table_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            items(schedule, key = { "amort_${it.number}" }) { installment ->
                ScheduleInstallmentRow(
                    installment = installment,
                    currencyPreferences = currencyPreferences,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }

            item {
                Box(modifier = Modifier.height(SpendwiseSpacing.lg))
            }
        }
    }
}

@Composable
private fun ScheduleInstallmentRow(
    installment: AmortizationInstallment,
    currencyPreferences: CurrencyPreferences,
) {
    val background = if (installment.isPaid) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(vertical = SpendwiseSpacing.sm, horizontal = SpendwiseSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
            ) {
                Text(
                    text = "${stringResource(R.string.emi_schedule_col_month)}${installment.number}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (installment.isPaid) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    text = installment.dueDate.ifBlank { "-" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (installment.isPaid) {
                    Text(
                        text = stringResource(R.string.emi_schedule_row_paid),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Text(
                text = "${stringResource(R.string.emi_schedule_col_payment)} ${
                    CurrencyFormatter.format(installment.payment, currencyPreferences, allowCompact = false)
                }",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
        ) {
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_principal),
                value = CurrencyFormatter.format(installment.principal, currencyPreferences, allowCompact = false),
                alignment = Alignment.Start,
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_interest),
                value = CurrencyFormatter.format(installment.interest, currencyPreferences, allowCompact = false),
                alignment = Alignment.CenterHorizontally,
                valueColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_balance),
                value = CurrencyFormatter.format(
                    installment.remainingBalance,
                    currencyPreferences,
                    allowCompact = false,
                ),
                alignment = Alignment.End,
                valueColor = MaterialTheme.colorScheme.onSurface,
                bold = true,
                modifier = Modifier.weight(1.15f),
            )
        }
    }
}

@Composable
private fun ScheduleAmountCell(
    label: String,
    value: String,
    alignment: Alignment.Horizontal,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = valueColor,
            textAlign = when (alignment) {
                Alignment.End -> TextAlign.End
                Alignment.CenterHorizontally -> TextAlign.Center
                else -> TextAlign.Start
            },
            maxLines = 1,
        )
    }
}

private fun filterAmountInput(raw: String): String {
    var seenDot = false
    return buildString {
        raw.forEach { ch ->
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
