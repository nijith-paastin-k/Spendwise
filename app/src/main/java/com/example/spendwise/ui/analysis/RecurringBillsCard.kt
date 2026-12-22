package com.example.spendwise.ui.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
) {
    if (bills.isEmpty()) return

    val totalAnnual = remember(bills) {
        bills.fold(BigDecimal.ZERO) { acc, bill -> acc + bill.estimatedAnnualCost }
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
                        bills.size,
                        CurrencyFormatter.format(totalAnnual, currencyPreferences, allowCompact = true),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                bills.forEachIndexed { index, bill ->
                    RecurringBillRow(
                        bill = bill,
                        currencyPreferences = currencyPreferences,
                    )
                    if (index != bills.lastIndex) {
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
    currencyPreferences: CurrencyPreferences,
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
            SpendwiseGlassPill(
                label = cadenceLabel,
                dotColor = MaterialTheme.colorScheme.primary,
                accentColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
