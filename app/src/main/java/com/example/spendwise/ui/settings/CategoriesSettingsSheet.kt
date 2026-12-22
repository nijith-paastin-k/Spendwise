package com.example.spendwise.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing

@Composable
fun CategoriesSettingsSheet(
    preferences: CategoryPreferences,
    onPreferencesChange: (CategoryPreferences) -> Unit,
    onDone: () -> Unit,
) {
    var selectedType by rememberSaveable { mutableStateOf(ImportedTransactionType.DEBIT) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }
    var ruleKeyword by rememberSaveable { mutableStateOf("") }
    val allCategories = remember(preferences, selectedType) {
        preferences.allCategoriesFor(selectedType)
    }
    var selectedRuleCategory by remember(selectedType, allCategories) {
        mutableStateOf(allCategories.firstOrNull().orEmpty())
    }
    val customCategories = if (selectedType == ImportedTransactionType.CREDIT) {
        preferences.customCreditCategories
    } else {
        preferences.customDebitCategories
    }
    val rulesForType = preferences.merchantRules.filter { it.type == selectedType }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SpendwiseSpacing.lg)
                .padding(bottom = SpendwiseSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.rowIconCompact)
                        .clip(SpendwiseShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SettingEntry.CATEGORIES.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SpendwiseDimensions.iconLg),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.categories_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.categories_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                FilterChip(
                    selected = selectedType == ImportedTransactionType.DEBIT,
                    onClick = { selectedType = ImportedTransactionType.DEBIT },
                    label = { Text(stringResource(R.string.filter_debit)) },
                )
                FilterChip(
                    selected = selectedType == ImportedTransactionType.CREDIT,
                    onClick = { selectedType = ImportedTransactionType.CREDIT },
                    label = { Text(stringResource(R.string.filter_credit)) },
                )
            }

            SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpendwiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.categories_custom_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text(stringResource(R.string.categories_new_name_label)) },
                        )
                        FilledTonalButton(
                            onClick = {
                                val updated = preferences.addCustomCategory(newCategoryName, selectedType)
                                if (updated != preferences) {
                                    onPreferencesChange(updated)
                                    selectedRuleCategory = newCategoryName.trim()
                                    newCategoryName = ""
                                }
                            },
                            enabled = newCategoryName.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            )
                            Text(
                                text = stringResource(R.string.categories_add_action),
                                modifier = Modifier.padding(start = SpendwiseSpacing.xxs),
                            )
                        }
                    }
                    if (customCategories.isEmpty()) {
                        Text(
                            text = stringResource(R.string.categories_empty_custom),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                        ) {
                            customCategories.forEach { category ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        onPreferencesChange(
                                            preferences.removeCustomCategory(category, selectedType),
                                        )
                                    },
                                    label = { Text(category) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.categories_remove_cd, category),
                                            modifier = Modifier.size(SpendwiseDimensions.iconMd),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpendwiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.categories_rules_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = ruleKeyword,
                        onValueChange = { ruleKeyword = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.categories_rule_keyword_label)) },
                    )
                    Text(
                        text = stringResource(R.string.categories_rule_category_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                    ) {
                        allCategories.forEach { category ->
                            FilterChip(
                                selected = selectedRuleCategory == category,
                                onClick = { selectedRuleCategory = category },
                                label = { Text(category) },
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            val updated = preferences.addOrUpdateRule(
                                keyword = ruleKeyword,
                                category = selectedRuleCategory,
                                type = selectedType,
                            )
                            if (updated != preferences) {
                                onPreferencesChange(updated)
                                ruleKeyword = ""
                            }
                        },
                        enabled = ruleKeyword.isNotBlank() && selectedRuleCategory.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.categories_add_rule_action))
                    }
                    if (rulesForType.isEmpty()) {
                        Text(
                            text = stringResource(R.string.categories_empty_rules),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        rulesForType.forEachIndexed { index, rule ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.categories_rule_preview,
                                        rule.keyword,
                                        rule.category,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        onPreferencesChange(preferences.removeRule(rule))
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.categories_remove_cd, rule.keyword),
                                        modifier = Modifier.size(SpendwiseDimensions.iconMd),
                                    )
                                }
                            }
                            if (index != rulesForType.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendwiseSpacing.lg, vertical = SpendwiseSpacing.sm),
        ) {
            Button(
                onClick = onDone,
                shape = SpendwiseShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpendwiseDimensions.buttonHeight),
            ) {
                Text(
                    text = stringResource(R.string.done_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
