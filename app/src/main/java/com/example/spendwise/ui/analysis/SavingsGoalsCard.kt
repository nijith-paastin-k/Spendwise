package com.example.spendwise.ui.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.workbook.AnalysisFilter
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.math.BigDecimal
import java.util.UUID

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
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(stringResource(R.string.savings_goals_title))
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.savings_goals_add_action))
            }
        }

        SpendwiseCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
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

    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
                SpendwiseGlassPill(
                    label = stringResource(R.string.savings_goals_completed),
                    dotColor = MaterialTheme.colorScheme.tertiary,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        Text(
            text = stringResource(R.string.savings_goals_progress, savedText, targetText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        LinearProgressIndicator(
            progress = { goal.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendwiseDimensions.progressHeight)
                .clip(SpendwiseShapes.badge),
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
                style = MaterialTheme.typography.labelSmall,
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
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
