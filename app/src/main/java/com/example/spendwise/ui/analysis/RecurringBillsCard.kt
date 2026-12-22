package com.example.spendwise.ui.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.RecurringBill
import com.example.spendwise.domain.workbook.RecurringCadence
import com.example.spendwise.domain.workbook.TrackedBillState
import com.example.spendwise.domain.workbook.TrackedBillStatus
import com.example.spendwise.domain.workbook.billKey
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal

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
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.analysis_recurring_title))
        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
            ) {
                Text(
                    text = stringResource(
                        R.string.analysis_recurring_summary,
                        visibleBills.size,
                        CurrencyFormatter.format(totalAnnual, currencyPreferences, allowCompact = true),
                    ),
                    style = MaterialTheme.typography.labelMedium,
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
        SpendwiseDateFormatter.formatIsoDate(bill.nextExpectedDate)
    }
    val annualLabel = CurrencyFormatter.format(
        amount = bill.estimatedAnnualCost,
        preferences = currencyPreferences,
        allowCompact = true,
    )

    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
                style = MaterialTheme.typography.titleSmall,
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
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                if (status == TrackedBillStatus.PAID) {
                    SpendwiseGlassPill(
                        label = stringResource(R.string.recurring_status_paid),
                        dotColor = MaterialTheme.colorScheme.tertiary,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    )
                } else if (status == TrackedBillStatus.SKIPPED) {
                    SpendwiseGlassPill(
                        label = stringResource(R.string.recurring_status_skipped),
                        dotColor = MaterialTheme.colorScheme.secondary,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
                SpendwiseGlassPill(
                    label = cadenceLabel,
                    dotColor = MaterialTheme.colorScheme.primary,
                    accentColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (onSetStatus != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
