package com.example.spendwise.ui.wallet

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.wallet.Wallet
import com.example.spendwise.domain.wallet.WalletCalculations
import com.example.spendwise.domain.wallet.WalletSummary
import com.example.spendwise.domain.wallet.WalletType
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal
import java.util.UUID

@Composable
fun WalletsSummaryCard(
    wallets: List<Wallet>,
    transactions: List<ImportedTransaction>,
    currencyPreferences: CurrencyPreferences,
    onSaveWallet: (Wallet) -> Unit,
    onDeleteWallet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val summaries = remember(wallets, transactions) {
        WalletCalculations.summarize(wallets, transactions)
    }
    val netBalance = remember(summaries) {
        WalletCalculations.totalNetBalance(summaries)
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
            SectionHeader(stringResource(R.string.wallets_title))
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.wallets_add_action))
            }
        }

        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
            ) {
                if (summaries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.wallets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.wallets_net_balance,
                            CurrencyFormatter.format(netBalance, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    summaries.forEachIndexed { index, summary ->
                        WalletSummaryRow(
                            summary = summary,
                            currencyPreferences = currencyPreferences,
                            onDelete = { onDeleteWallet(summary.wallet.id) },
                        )
                        if (index != summaries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddWalletDialog(
            onDismiss = { showAddDialog = false },
            onSave = { wallet ->
                onSaveWallet(wallet)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun WalletSummaryRow(
    summary: WalletSummary,
    currencyPreferences: CurrencyPreferences,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SpendwiseGlassPill(
                    label = summary.wallet.type.label,
                    dotColor = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = CurrencyFormatter.format(summary.currentBalance, currencyPreferences),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (summary.wallet.type == WalletType.CREDIT_CARD) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        val utilization = summary.creditUtilizationPercent
        if (utilization != null) {
            LinearProgressIndicator(
                progress = { (utilization / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpendwiseDimensions.progressHeight)
                    .clip(SpendwiseShapes.badge),
                color = if (utilization >= 80) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append(stringResource(R.string.wallets_tx_count, summary.transactionCount))
                    if (utilization != null) {
                        append(" · ")
                        append(stringResource(R.string.wallets_utilization, utilization))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            TextButton(onClick = onDelete) {
                Text(
                    text = stringResource(R.string.emi_delete_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AddWalletDialog(
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(WalletType.BANK) }
    var openingBalanceInput by remember { mutableStateOf("") }
    var creditLimitInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallets_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.wallets_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.wallets_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                ) {
                    WalletType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = openingBalanceInput,
                    onValueChange = { openingBalanceInput = sanitizeWalletDecimal(it) },
                    label = { Text(stringResource(R.string.wallets_opening_balance_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedType == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitInput,
                        onValueChange = { creditLimitInput = sanitizeWalletDecimal(it) },
                        label = { Text(stringResource(R.string.wallets_credit_limit_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val opening = openingBalanceInput.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                    val limit = if (selectedType == WalletType.CREDIT_CARD) {
                        creditLimitInput.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                    } else {
                        null
                    }
                    onSave(
                        Wallet(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            type = selectedType,
                            openingBalance = opening,
                            creditLimit = limit,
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

private fun sanitizeWalletDecimal(input: String): String {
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
