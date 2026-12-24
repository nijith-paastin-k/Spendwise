package com.example.finvault.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finvault.R
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.NumberGroupingStyle
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.PaymentMethodType
import com.example.finvault.domain.model.SupportedCurrency
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.InfoBanner
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.tabular
import java.math.BigDecimal

internal fun NotificationCategory.titleRes(): Int = when (this) {
    NotificationCategory.INBOX -> R.string.notification_inbox
    NotificationCategory.SENT -> R.string.notification_sent
    NotificationCategory.SPAM -> R.string.notification_spam
    NotificationCategory.TRASH -> R.string.notification_trash
    NotificationCategory.DRAFT -> R.string.notification_draft
    NotificationCategory.SCHEDULED -> R.string.notification_scheduled
}

internal fun NotificationCategory.descriptionRes(): Int = when (this) {
    NotificationCategory.INBOX -> R.string.notification_inbox_desc
    NotificationCategory.SENT -> R.string.notification_sent_desc
    NotificationCategory.SPAM -> R.string.notification_spam_desc
    NotificationCategory.TRASH -> R.string.notification_trash_desc
    NotificationCategory.DRAFT -> R.string.notification_draft_desc
    NotificationCategory.SCHEDULED -> R.string.notification_scheduled_desc
}

@Composable
internal fun NotificationsSheet(
    preferences: NotificationPreferences,
    onPreferencesChange: (NotificationPreferences) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SettingEntry.NOTIFICATIONS.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notifications_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.notifications_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                NotificationCategory.entries.forEachIndexed { index, category ->
                    val enabled = category in preferences.enabledCategories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPreferencesChange(preferences.toggle(category)) }
                            .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(FinVaultDimensions.sectionIconBadge + FinVaultSpacing.xs)
                                .clip(FinVaultShapes.badge)
                                .background(
                                    if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = category.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(category.titleRes()),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (enabled) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(category.descriptionRes()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                onPreferencesChange(preferences.toggle(category))
                            }
                        )
                    }
                    if (index != NotificationCategory.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            InfoBanner(
                message = stringResource(R.string.notifications_local_note),
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm)
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight)
            ) {
                Text(
                    text = stringResource(R.string.done_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

internal fun PaymentMethodType.titleRes(): Int = when (this) {
    PaymentMethodType.CREDIT_CARD -> R.string.payment_method_credit_card
    PaymentMethodType.DEBIT_CARD -> R.string.payment_method_debit_card
    PaymentMethodType.UPI -> R.string.payment_method_upi
}

internal fun PaymentMethodType.descriptionRes(): Int = when (this) {
    PaymentMethodType.CREDIT_CARD -> R.string.payment_method_credit_card_desc
    PaymentMethodType.DEBIT_CARD -> R.string.payment_method_debit_card_desc
    PaymentMethodType.UPI -> R.string.payment_method_upi_desc
}

@Composable
internal fun PaymentMethodsSheet(
    preferences: PaymentMethodPreferences,
    onPreferencesChange: (PaymentMethodPreferences) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SettingEntry.PAYMENT_METHODS.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.payment_methods_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.payment_methods_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                PaymentMethodType.entries.forEachIndexed { index, method ->
                    val enabled = method in preferences.enabledMethods
                    val isDefault = method == preferences.defaultMethod
                    val canToggleOff = !enabled || preferences.enabledMethods.size > 1
                    PaymentMethodRow(
                        method = method,
                        enabled = enabled,
                        isDefault = isDefault,
                        canToggleOff = canToggleOff,
                        onToggle = {
                            onPreferencesChange(preferences.toggleMethod(method))
                        },
                        onSelectDefault = {
                            onPreferencesChange(preferences.selectDefault(method))
                        }
                    )
                    if (index != PaymentMethodType.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            InfoBanner(
                message = stringResource(R.string.payment_methods_local_note),
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm)
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight)
            ) {
                Text(
                    text = stringResource(R.string.done_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PaymentMethodRow(
    method: PaymentMethodType,
    enabled: Boolean,
    isDefault: Boolean,
    canToggleOff: Boolean,
    onToggle: () -> Unit,
    onSelectDefault: () -> Unit
) {
    val badgeBackground = when {
        isDefault -> MaterialTheme.colorScheme.primary
        enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeTint = when {
        isDefault -> MaterialTheme.colorScheme.onPrimary
        enabled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelectDefault)
            .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.rowIconCompact)
                .clip(FinVaultShapes.input)
                .background(badgeBackground),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = method.shortCode,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeTint,
                maxLines = 1
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                text = stringResource(method.titleRes()),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isDefault) FontWeight.SemiBold else FontWeight.Medium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(method.descriptionRes()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = FinVaultShapes.badge,
                color = if (isDefault) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier
                    .clip(FinVaultShapes.badge)
                    .clickable(onClick = onSelectDefault)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = FinVaultSpacing.xs,
                        vertical = FinVaultSpacing.xxs
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                ) {
                    if (isDefault) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FinVaultDimensions.iconXxs)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isDefault) R.string.payment_method_default_badge
                            else R.string.payment_method_set_default
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDefault) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        Switch(
            checked = enabled,
            onCheckedChange = { onToggle() },
            enabled = canToggleOff
        )
    }
}

@Composable
internal fun CurrencySettingsSheet(
    preferences: CurrencyPreferences,
    summary: ImportedSummary,
    onPreferencesChange: (CurrencyPreferences) -> Unit,
    isRefreshingRates: Boolean,
    onRefreshRates: () -> Unit,
    onDone: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showBaseCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    val filteredCurrencies = remember(searchQuery) {
        SupportedCurrency.search(searchQuery)
    }
    val rows = remember(filteredCurrencies) { filteredCurrencies.chunked(2) }
    val totalCount = SupportedCurrency.entries.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                val activeSymbol = preferences.currency.symbol
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeSymbol,
                        style = when {
                            activeSymbol.length >= 4 -> MaterialTheme.typography.labelSmall
                            activeSymbol.length == 3 -> MaterialTheme.typography.labelMedium
                            else -> MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.currency_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.currency_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CurrencyLivePreviewCard(
                preferences = preferences,
                summary = summary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = stringResource(R.string.currency_select_label),
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        text = if (searchQuery.isBlank()) {
                            stringResource(R.string.currency_count_total, totalCount)
                        } else {
                            stringResource(
                                R.string.currency_count_filtered,
                                filteredCurrencies.size,
                                totalCount
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = FinVaultShapes.input,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.currency_search_clear)
                                )
                            }
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.currency_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )

                if (filteredCurrencies.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.currency_search_empty, searchQuery.trim()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.lg)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                    ) {
                        items(
                            items = rows,
                            key = { pair -> pair.first().code }
                        ) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                            ) {
                                pair.forEach { currency ->
                                    CurrencyOptionTile(
                                        currency = currency,
                                        selected = currency == preferences.currency,
                                        onClick = {
                                            onPreferencesChange(
                                                preferences.copy(
                                                    currency = currency,
                                                    groupingStyle = currency.defaultGrouping
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                SectionHeader(stringResource(R.string.currency_conversion_section))
                FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                    FormatToggleRow(
                        title = stringResource(R.string.currency_convert_amounts_title),
                        description = stringResource(R.string.currency_convert_amounts_desc),
                        checked = preferences.convertAmounts,
                        onCheckedChange = { convert ->
                            onPreferencesChange(preferences.copy(convertAmounts = convert))
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                        ) {
                            Text(
                                text = stringResource(R.string.currency_base_currency_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    R.string.currency_summary_format,
                                    preferences.baseCurrency.displayName,
                                    preferences.baseCurrency.code,
                                    preferences.baseCurrency.symbol
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { showBaseCurrencyPicker = true }) {
                            Text(
                                text = stringResource(R.string.currency_change_action),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                        ) {
                            val updatedMillis = preferences.ratesUpdatedAtMillis
                            Text(
                                text = if (updatedMillis != null) {
                                    stringResource(
                                        R.string.currency_rates_updated_format,
                                        FinVaultDateFormatter.formatDateTime(updatedMillis)
                                    )
                                } else {
                                    stringResource(R.string.currency_rates_not_loaded)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            val rate = preferences.activeExchangeRate
                            if (preferences.isConversionActive && rate != null) {
                                Text(
                                    text = stringResource(
                                        R.string.currency_rate_line_format,
                                        preferences.baseCurrency.code,
                                        CurrencyFormatter.formatExchangeRate(rate),
                                        preferences.currency.code
                                    ),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRefreshRates,
                            enabled = !isRefreshingRates,
                            shape = FinVaultShapes.input,
                            contentPadding = PaddingValues(
                                horizontal = FinVaultSpacing.sm,
                                vertical = FinVaultSpacing.xs
                            )
                        ) {
                            if (isRefreshingRates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(FinVaultDimensions.iconSm),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(FinVaultSpacing.xxs))
                                Text(
                                    text = stringResource(R.string.currency_refreshing_rates_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.currency_refresh_rates_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                SectionHeader(stringResource(R.string.currency_format_section))
                FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                    FormatToggleRow(
                        title = stringResource(R.string.currency_indian_grouping_title),
                        description = stringResource(R.string.currency_indian_grouping_desc),
                        checked = preferences.groupingStyle == NumberGroupingStyle.INDIAN,
                        onCheckedChange = { useIndian ->
                            onPreferencesChange(
                                preferences.copy(
                                    groupingStyle = if (useIndian) {
                                        NumberGroupingStyle.INDIAN
                                    } else {
                                        NumberGroupingStyle.INTERNATIONAL
                                    }
                                )
                            )
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                    FormatToggleRow(
                        title = stringResource(R.string.currency_decimals_title),
                        description = stringResource(R.string.currency_decimals_desc),
                        checked = preferences.showDecimals,
                        onCheckedChange = { showDecimals ->
                            onPreferencesChange(preferences.copy(showDecimals = showDecimals))
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                    FormatToggleRow(
                        title = stringResource(R.string.currency_compact_title),
                        description = stringResource(R.string.currency_compact_desc),
                        checked = preferences.compactSummaries,
                        onCheckedChange = { compact ->
                            onPreferencesChange(preferences.copy(compactSummaries = compact))
                        }
                    )
                }
            }

            val noteMessage = when {
                !preferences.convertAmounts -> stringResource(R.string.currency_no_fx_note)
                preferences.isMissingRate -> stringResource(
                    R.string.currency_missing_rate_note,
                    preferences.currency.code
                )
                else -> stringResource(
                    R.string.currency_converted_note,
                    preferences.baseCurrency.code
                )
            }
            InfoBanner(
                message = noteMessage,
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm)
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight)
            ) {
                Text(
                    text = stringResource(R.string.done_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showBaseCurrencyPicker) {
        BaseCurrencyPickerDialog(
            selected = preferences.baseCurrency,
            onSelect = { newBase ->
                showBaseCurrencyPicker = false
                if (newBase != preferences.baseCurrency) {
                    onPreferencesChange(preferences.copy(baseCurrency = newBase))
                }
            },
            onDismiss = { showBaseCurrencyPicker = false }
        )
    }
}

@Composable
private fun BaseCurrencyPickerDialog(
    selected: SupportedCurrency,
    onSelect: (SupportedCurrency) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val currencies = remember(query) { SupportedCurrency.search(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.currency_base_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Text(
                    text = stringResource(R.string.currency_base_currency_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = FinVaultShapes.input,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.currency_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    items(items = currencies, key = { it.code }) { currency ->
                        CurrencyOptionTile(
                            currency = currency,
                            selected = currency == selected,
                            onClick = { onSelect(currency) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel_action))
            }
        }
    )
}

@Composable
private fun CurrencyLivePreviewCard(
    preferences: CurrencyPreferences,
    summary: ImportedSummary,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = FinVaultShapes.input,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.currency_preview_label),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (preferences.isMissingRate) {
                        StatusPill(
                            text = stringResource(R.string.currency_rate_unavailable_pill),
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    }
                    StatusPill(
                        text = preferences.currency.pillLabel,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = if (summary.hasData) {
                    CurrencyFormatter.formatSigned(
                        amount = summary.netMovement,
                        preferences = preferences,
                        allowCompact = true
                    )
                } else {
                    CurrencyFormatter.format(
                        amount = BigDecimal.ZERO,
                        preferences = preferences,
                        allowCompact = true
                    )
                },
                style = MaterialTheme.typography.headlineSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val rate = preferences.activeExchangeRate
            if (preferences.isConversionActive && rate != null) {
                Text(
                    text = stringResource(
                        R.string.currency_rate_line_format,
                        preferences.baseCurrency.code,
                        CurrencyFormatter.formatExchangeRate(rate),
                        preferences.currency.code
                    ),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (summary.hasData) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    StatusPill(
                        text = CurrencyFormatter.formatSigned(
                            amount = summary.totalIncome,
                            preferences = preferences,
                            allowCompact = false
                        ),
                        containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.tertiary,
                        tabular = true
                    )
                    StatusPill(
                        text = CurrencyFormatter.formatSigned(
                            amount = summary.totalExpense.negate(),
                            preferences = preferences,
                            allowCompact = false
                        ),
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error,
                        tabular = true
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.currency_preview_empty_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun CurrencyOptionTile(
    currency: SupportedCurrency,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(FinVaultShapes.input)
            .clickable(onClick = onClick),
        shape = FinVaultShapes.input,
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (selected) FinVaultDimensions.strokeWidth else FinVaultDimensions.hairline,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .height(FinVaultDimensions.sectionIconBadge + FinVaultSpacing.xxs)
                    .widthIn(min = FinVaultDimensions.sectionIconBadge + FinVaultSpacing.xxs)
                    .clip(FinVaultShapes.badge)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = FinVaultSpacing.xxs),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currency.symbol,
                    style = if (currency.symbol.length >= 3) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currency.code,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = currency.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(FinVaultDimensions.iconSm)
                )
            }
        }
    }
}

@Composable
private fun FormatToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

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
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SettingEntry.CATEGORIES.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg),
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

            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.categories_custom_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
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
                                modifier = Modifier.size(FinVaultDimensions.iconMd),
                            )
                            Text(
                                text = stringResource(R.string.categories_add_action),
                                modifier = Modifier.padding(start = FinVaultSpacing.xxs),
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
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
                                            modifier = Modifier.size(FinVaultDimensions.iconMd),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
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
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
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
                                        modifier = Modifier.size(FinVaultDimensions.iconMd),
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
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm),
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight),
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
