package com.example.finvault.presentation.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.example.finvault.R
import com.example.finvault.presentation.utils.FinVaultDateFormatter
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.PasswordHasher
import com.example.finvault.presentation.utils.BackupErrorReason
import com.example.finvault.presentation.utils.FinVaultBackupException
import com.example.finvault.presentation.utils.FinVaultBackupManager
import com.example.finvault.presentation.utils.canUseStrongBiometric
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppLockTimeout
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CurrencyFormatter
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.presentation.utils.NumberGroupingStyle
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.PaymentMethodType
import com.example.finvault.presentation.utils.SupportedCurrency
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.presentation.utils.WalletsSummaryCard
import com.example.finvault.presentation.utils.InfoBanner
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.FinVaultBrandLogo
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.FinVaultTopBar
import com.example.finvault.presentation.utils.ThemeSelector
import com.example.finvault.presentation.utils.FinVaultTheme
import com.example.finvault.presentation.utils.ThemeMode
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SettingEntry(
    @StringRes val titleRes: Int,
    @StringRes val supportingTextRes: Int,
    val icon: ImageVector? = null,
    val iconText: String? = null
) {
    CURRENCY(R.string.currency, R.string.currency_summary, iconText = "₹"),
    CATEGORIES(
        R.string.categories,
        R.string.categories_summary,
        icon = Icons.AutoMirrored.Filled.List
    ),
    PAYMENT_METHODS(
        R.string.payment_methods,
        R.string.payment_methods_summary,
        icon = Icons.Filled.ShoppingCart
    ),
    NOTIFICATIONS(
        R.string.notifications,
        R.string.notifications_summary,
        icon = Icons.Filled.Notifications
    ),
    EXPORT(
        R.string.export_data,
        R.string.export_summary,
        icon = Icons.Filled.Share
    ),
    BACKUP(
        R.string.local_backup,
        R.string.backup_summary,
        icon = Icons.Filled.Refresh
    ),
    PRIVACY(
        R.string.privacy,
        R.string.privacy_summary,
        icon = Icons.Filled.Lock
    ),
    ABOUT(
        R.string.about_finvault,
        R.string.about_summary,
        icon = Icons.Filled.Info
    ),
    ACCOUNT(
        R.string.account_access_title,
        R.string.account_access_summary,
        icon = Icons.Filled.Lock
    ),
    APP_LOCK(
        R.string.app_lock_title,
        R.string.app_lock_summary,
        icon = Icons.Filled.Lock
    )
}

private fun SettingEntry.isPlanned(): Boolean = false

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    onCurrencyPreferencesChange: (CurrencyPreferences) -> Unit = {},
    isRefreshingRates: Boolean = false,
    onRefreshRates: () -> Unit = {},
    appLockPreferences: AppLockPreferences = AppLockPreferences.DEFAULT,
    onAppLockPreferencesChange: (AppLockPreferences) -> Unit = {},
    categoryPreferences: CategoryPreferences = CategoryPreferences.DEFAULT,
    onCategoryPreferencesChange: (CategoryPreferences) -> Unit = {},
    paymentMethodPreferences: PaymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
    onPaymentMethodPreferencesChange: (PaymentMethodPreferences) -> Unit = {},
    notificationPreferences: NotificationPreferences = NotificationPreferences.DEFAULT,
    onNotificationPreferencesChange: (NotificationPreferences) -> Unit = {},
    entryCount: Int = summary.transactionCount,
    emiCount: Int = 0,
    onBuildTransactionsCsv: suspend () -> String = { "" },
    onBuildEmiCsv: suspend () -> String = { "" },
    onWritePdfReport: suspend (OutputStream) -> Unit = {},
    onCreateBackup: suspend (String) -> String = { "" },
    onRestoreBackup: suspend (String, String, Boolean) -> Pair<Int, Int> = { _, _, _ -> 0 to 0 },
    onOpenAccount: () -> Unit = {},
    signedInAccountName: String? = null,
    summary: ImportedSummary = ImportedSummary.EMPTY,
    wallets: List<Wallet> = emptyList(),
    transactions: List<ImportedTransaction> = emptyList(),
    onSaveWallet: (Wallet) -> Unit = {},
    onDeleteWallet: (String) -> Unit = {},
) {
    var selectedEntry by rememberSaveable { mutableStateOf<SettingEntry?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = FinVaultSpacing.screen,
            vertical = FinVaultSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.lg)
    ) {
        item {
            FinVaultTopBar(
                title = stringResource(R.string.nav_settings),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                SectionHeader(stringResource(R.string.appearance))
                ThemeSelector(themeMode, onThemeModeChange)
            }
        }
        item(key = "settings-wallets") {
            WalletsSummaryCard(
                wallets = wallets,
                transactions = transactions,
                currencyPreferences = currencyPreferences,
                onSaveWallet = onSaveWallet,
                onDeleteWallet = onDeleteWallet,
            )
        }
        item {
            SettingSection(
                title = stringResource(R.string.account),
                entries = listOf(SettingEntry.ACCOUNT, SettingEntry.APP_LOCK),
                currencyPreferences = currencyPreferences,
                appLockPreferences = appLockPreferences,
                categoryPreferences = categoryPreferences,
                paymentMethodPreferences = paymentMethodPreferences,
                notificationPreferences = notificationPreferences,
                onEntrySelected = { selectedEntry = it },
                onOpenAccount = onOpenAccount,
                signedInAccountName = signedInAccountName
            )
        }
        item {
            SettingSection(
                title = stringResource(R.string.preferences),
                entries = listOf(
                    SettingEntry.CURRENCY,
                    SettingEntry.CATEGORIES,
                    SettingEntry.PAYMENT_METHODS,
                    SettingEntry.NOTIFICATIONS
                ),
                currencyPreferences = currencyPreferences,
                appLockPreferences = appLockPreferences,
                categoryPreferences = categoryPreferences,
                paymentMethodPreferences = paymentMethodPreferences,
                notificationPreferences = notificationPreferences,
                onEntrySelected = { selectedEntry = it },
                onOpenAccount = onOpenAccount
            )
        }
        item {
            SettingSection(
                title = stringResource(R.string.your_data),
                entries = listOf(SettingEntry.EXPORT, SettingEntry.BACKUP),
                currencyPreferences = currencyPreferences,
                appLockPreferences = appLockPreferences,
                categoryPreferences = categoryPreferences,
                paymentMethodPreferences = paymentMethodPreferences,
                notificationPreferences = notificationPreferences,
                onEntrySelected = { selectedEntry = it },
                onOpenAccount = onOpenAccount
            )
        }
        item {
            SettingSection(
                title = stringResource(R.string.privacy_about),
                entries = listOf(SettingEntry.PRIVACY, SettingEntry.ABOUT),
                currencyPreferences = currencyPreferences,
                appLockPreferences = appLockPreferences,
                categoryPreferences = categoryPreferences,
                paymentMethodPreferences = paymentMethodPreferences,
                notificationPreferences = notificationPreferences,
                onEntrySelected = { selectedEntry = it },
                onOpenAccount = onOpenAccount
            )
        }
    }

    selectedEntry?.let { entry ->
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        val dismiss: () -> Unit = { selectedEntry = null }
        val maxSheetHeight = with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height.toDp() * 0.72f
        }
        ModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(
                topStart = FinVaultDimensions.navRadius,
                topEnd = FinVaultDimensions.navRadius
            ),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
            ) {
                when (entry) {
                    SettingEntry.APP_LOCK -> AppLockSettingsSheet(
                        preferences = appLockPreferences,
                        onPreferencesChange = onAppLockPreferencesChange,
                        onDone = dismiss
                    )
                    SettingEntry.CURRENCY -> CurrencySettingsSheet(
                        preferences = currencyPreferences,
                        summary = summary,
                        onPreferencesChange = onCurrencyPreferencesChange,
                        isRefreshingRates = isRefreshingRates,
                        onRefreshRates = onRefreshRates,
                        onDone = dismiss
                    )
                    SettingEntry.CATEGORIES -> CategoriesSettingsSheet(
                        preferences = categoryPreferences,
                        onPreferencesChange = onCategoryPreferencesChange,
                        onDone = dismiss
                    )
                    SettingEntry.PAYMENT_METHODS -> PaymentMethodsSheet(
                        preferences = paymentMethodPreferences,
                        onPreferencesChange = onPaymentMethodPreferencesChange,
                        onDone = dismiss
                    )
                    SettingEntry.NOTIFICATIONS -> NotificationsSheet(
                        preferences = notificationPreferences,
                        onPreferencesChange = onNotificationPreferencesChange,
                        onDone = dismiss
                    )
                    SettingEntry.EXPORT -> ExportDataSheet(
                        entryCount = entryCount,
                        emiCount = emiCount,
                        onBuildTransactionsCsv = onBuildTransactionsCsv,
                        onBuildEmiCsv = onBuildEmiCsv,
                        onWritePdfReport = onWritePdfReport,
                        onDone = dismiss
                    )
                    SettingEntry.BACKUP -> BackupRestoreSheet(
                        hasExistingData = entryCount > 0 || emiCount > 0,
                        onCreateBackup = onCreateBackup,
                        onRestoreBackup = onRestoreBackup,
                        onDone = dismiss
                    )
                    SettingEntry.PRIVACY -> PrivacyPolicySheet(onDismiss = dismiss)
                    SettingEntry.ABOUT -> AboutFinVaultSheet(
                        currencySymbol = currencyPreferences.currency.symbol,
                        onDismiss = dismiss
                    )
                    else -> PlannedFeatureSheet(
                        entry = entry,
                        onDismiss = dismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSection(
    title: String,
    entries: List<SettingEntry>,
    currencyPreferences: CurrencyPreferences,
    appLockPreferences: AppLockPreferences = AppLockPreferences.DEFAULT,
    categoryPreferences: CategoryPreferences,
    paymentMethodPreferences: PaymentMethodPreferences,
    notificationPreferences: NotificationPreferences,
    onEntrySelected: (SettingEntry) -> Unit,
    onOpenAccount: () -> Unit,
    signedInAccountName: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
        SectionHeader(title)
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            entries.forEachIndexed { index, entry ->
                val supportingText = when (entry) {
                    SettingEntry.ACCOUNT if !signedInAccountName.isNullOrBlank() ->
                        stringResource(R.string.account_signed_in_as, signedInAccountName)

                    SettingEntry.APP_LOCK -> if (appLockPreferences.isActive) {
                        val timeoutLabel = when (appLockPreferences.timeout) {
                            AppLockTimeout.IMMEDIATE -> stringResource(R.string.app_lock_timeout_immediate)
                            AppLockTimeout.ONE_MINUTE -> stringResource(R.string.app_lock_timeout_1m)
                            AppLockTimeout.FIVE_MINUTES -> stringResource(R.string.app_lock_timeout_5m)
                        }
                        stringResource(R.string.app_lock_enabled_summary, timeoutLabel)
                    } else {
                        stringResource(R.string.app_lock_disabled_summary)
                    }

                    SettingEntry.CURRENCY ->
                        stringResource(
                            R.string.currency_summary_format,
                            currencyPreferences.currency.displayName,
                            currencyPreferences.currency.code,
                            currencyPreferences.currency.symbol
                        )

                    SettingEntry.CATEGORIES -> {
                        val customCount = categoryPreferences.customDebitCategories.size +
                            categoryPreferences.customCreditCategories.size
                        val ruleCount = categoryPreferences.merchantRules.size
                        if (customCount == 0 && ruleCount == 0) {
                            stringResource(entry.supportingTextRes)
                        } else {
                            stringResource(
                                R.string.categories_summary_format,
                                customCount,
                                ruleCount
                            )
                        }
                    }

                    SettingEntry.PAYMENT_METHODS ->
                        stringResource(
                            R.string.payment_methods_summary_format,
                            stringResource(paymentMethodPreferences.defaultMethod.titleRes()),
                            paymentMethodPreferences.enabledMethods.size
                        )

                    SettingEntry.NOTIFICATIONS -> {
                        val activeCount = notificationPreferences.enabledCategories.size
                        if (activeCount == 0) {
                            stringResource(R.string.notifications_summary_none)
                        } else {
                            stringResource(
                                R.string.notifications_summary_format,
                                activeCount,
                                NotificationCategory.entries.size
                            )
                        }
                    }

                    else -> stringResource(entry.supportingTextRes)
                }
                SettingRow(
                    entry = entry,
                    supportingText = supportingText,
                    currencyPreferences = currencyPreferences,
                    paymentMethodPreferences = paymentMethodPreferences,
                    notificationPreferences = notificationPreferences,
                    onClick = {
                        if (entry == SettingEntry.ACCOUNT) onOpenAccount()
                        else onEntrySelected(entry)
                    }
                )
                if (index != entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    entry: SettingEntry,
    supportingText: String,
    currencyPreferences: CurrencyPreferences,
    paymentMethodPreferences: PaymentMethodPreferences,
    notificationPreferences: NotificationPreferences,
    onClick: () -> Unit
) {
    val isPlanned = entry.isPlanned()
    val badgeTint = if (isPlanned) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    val badgeBackground = if (isPlanned) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
            if (entry == SettingEntry.CURRENCY) {
                val symbol = currencyPreferences.currency.symbol
                Text(
                    text = symbol,
                    color = badgeTint,
                    style = when {
                        symbol.length >= 4 -> MaterialTheme.typography.labelSmall
                        symbol.length == 3 -> MaterialTheme.typography.labelMedium
                        else -> MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            } else if (entry.icon != null) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(FinVaultDimensions.iconLg)
                )
            } else {
                Text(
                    text = entry.iconText.orEmpty(),
                    color = badgeTint,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                text = stringResource(entry.titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            entry == SettingEntry.CURRENCY -> {
                StatusPill(
                    text = currencyPreferences.currency.pillLabel,
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            entry == SettingEntry.PAYMENT_METHODS -> {
                StatusPill(
                    text = paymentMethodPreferences.defaultMethod.badgeLabel,
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            entry == SettingEntry.NOTIFICATIONS -> {
                StatusPill(
                    text = stringResource(
                        R.string.notifications_badge_format,
                        notificationPreferences.enabledCategories.size,
                        NotificationCategory.entries.size
                    ),
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            isPlanned -> {
                StatusPill(
                    text = stringResource(R.string.setting_badge_soon),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary
        )
    }
}

private fun NotificationCategory.titleRes(): Int = when (this) {
    NotificationCategory.INBOX -> R.string.notification_inbox
    NotificationCategory.SENT -> R.string.notification_sent
    NotificationCategory.SPAM -> R.string.notification_spam
    NotificationCategory.TRASH -> R.string.notification_trash
    NotificationCategory.DRAFT -> R.string.notification_draft
    NotificationCategory.SCHEDULED -> R.string.notification_scheduled
}

private fun NotificationCategory.descriptionRes(): Int = when (this) {
    NotificationCategory.INBOX -> R.string.notification_inbox_desc
    NotificationCategory.SENT -> R.string.notification_sent_desc
    NotificationCategory.SPAM -> R.string.notification_spam_desc
    NotificationCategory.TRASH -> R.string.notification_trash_desc
    NotificationCategory.DRAFT -> R.string.notification_draft_desc
    NotificationCategory.SCHEDULED -> R.string.notification_scheduled_desc
}

@Composable
private fun NotificationsSheet(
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

private fun PaymentMethodType.titleRes(): Int = when (this) {
    PaymentMethodType.CREDIT_CARD -> R.string.payment_method_credit_card
    PaymentMethodType.DEBIT_CARD -> R.string.payment_method_debit_card
    PaymentMethodType.UPI -> R.string.payment_method_upi
}

private fun PaymentMethodType.descriptionRes(): Int = when (this) {
    PaymentMethodType.CREDIT_CARD -> R.string.payment_method_credit_card_desc
    PaymentMethodType.DEBIT_CARD -> R.string.payment_method_debit_card_desc
    PaymentMethodType.UPI -> R.string.payment_method_upi_desc
}

@Composable
private fun PaymentMethodsSheet(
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
private fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = FinVaultShapes.badge,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = FinVaultSpacing.xs,
                vertical = FinVaultSpacing.xxs
            )
        )
    }
}

@Composable
private fun CurrencySettingsSheet(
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
                                    style = MaterialTheme.typography.labelSmall,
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
                style = MaterialTheme.typography.headlineSmall,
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
                    style = MaterialTheme.typography.labelSmall,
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
                        contentColor = MaterialTheme.colorScheme.tertiary
                    )
                    StatusPill(
                        text = CurrencyFormatter.formatSigned(
                            amount = summary.totalExpense.negate(),
                            preferences = preferences,
                            allowCompact = false
                        ),
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error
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
private fun PrivacyPolicySheet(onDismiss: () -> Unit) {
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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.rowIcon)
                    .clip(FinVaultShapes.input)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(FinVaultDimensions.icon)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                Text(
                    text = stringResource(R.string.privacy_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.privacy_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            val highlights = listOf(
                PolicyHighlight(
                    Icons.AutoMirrored.Filled.List,
                    R.string.privacy_highlight_session_title,
                    R.string.privacy_highlight_session_body
                ),
                PolicyHighlight(
                    Icons.Filled.DateRange,
                    R.string.privacy_highlight_device_title,
                    R.string.privacy_highlight_device_body
                ),
                PolicyHighlight(
                    Icons.Filled.Lock,
                    R.string.privacy_highlight_security_title,
                    R.string.privacy_highlight_security_body
                ),
                PolicyHighlight(
                    Icons.Filled.Check,
                    R.string.privacy_highlight_nobank_title,
                    R.string.privacy_highlight_nobank_body
                )
            )
            highlights.forEachIndexed { index, item ->
                PolicyHighlightRow(
                    icon = item.icon,
                    title = stringResource(item.titleRes),
                    body = stringResource(item.bodyRes)
                )
                if (index != highlights.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

            InfoBanner(
                message = stringResource(R.string.privacy_google_note),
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
                onClick = onDismiss,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight)
            ) {
                Text(
                    text = stringResource(R.string.got_it_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private data class PolicyHighlight(
    val icon: ImageVector,
    val titleRes: Int,
    val bodyRes: Int
)

@Composable
private fun PolicyHighlightRow(
    icon: ImageVector,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(FinVaultSpacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.rowIconCompact)
                .clip(FinVaultShapes.input)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(FinVaultDimensions.iconMd)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun AboutFinVaultSheet(
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember(context) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (packageNotFoundException: PackageManager.NameNotFoundException) {
            AppLog.e("SETTINGS SCREEN", "AboutFinVaultSheet :: Package info unavailable", packageNotFoundException)
            AppToast.showError(message = packageNotFoundException.message)
            "1.0"
        }
    }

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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            FinVaultBrandLogo(
                size = FinVaultDimensions.brandLogo,
                shape = FinVaultShapes.brandLogo
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.about_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )
            }
            StatusPill(
                text = stringResource(R.string.about_version_label, versionName),
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.primary
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                SectionHeader(stringResource(R.string.about_highlights_title))
                FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                    val items = listOf(
                        R.string.about_highlight_imports,
                        R.string.about_highlight_emis,
                        R.string.about_highlight_analysis,
                        R.string.about_highlight_currency
                    )
                    items.forEachIndexed { index, textRes ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(FinVaultDimensions.iconMd)
                            )
                            Text(
                                text = stringResource(textRes),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (index != items.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm)
        ) {
            Button(
                onClick = onDismiss,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight)
            ) {
                Text(
                    text = stringResource(R.string.close),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PlannedFeatureSheet(
    entry: SettingEntry,
    onDismiss: () -> Unit
) {
    val title = stringResource(entry.titleRes)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = FinVaultSpacing.lg)
            .padding(bottom = FinVaultSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.brandLogo)
                .clip(FinVaultShapes.brandLogo)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = entry.icon ?: Icons.Filled.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(FinVaultDimensions.sectionIconBadge)
            )
        }
        StatusPill(
            text = stringResource(R.string.setting_badge_coming_soon),
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.primary
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.planned_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )
        }
        InfoBanner(
            message = stringResource(R.string.planned_feature_message, title),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
        Button(
            onClick = onDismiss,
            shape = FinVaultShapes.input,
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.authPrimaryButtonHeight)
        ) {
            Text(
                text = stringResource(R.string.got_it_action),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    FinVaultTheme(ThemeMode.DARK) {
        SettingsScreen(
            themeMode = ThemeMode.SYSTEM,
            onThemeModeChange = {},
            currencyPreferences = CurrencyPreferences.DEFAULT
        )
    }
}

@Composable
fun AppLockSettingsSheet(
    preferences: AppLockPreferences,
    onPreferencesChange: (AppLockPreferences) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { canUseStrongBiometric(context) }
    val newPinState = remember { TextFieldState() }
    val confirmPinState = remember { TextFieldState() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FinVaultSpacing.screen, vertical = FinVaultSpacing.md),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.app_lock_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.app_lock_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )

        if (preferences.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_lock_enable_label),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = preferences.isEnabled,
                    onCheckedChange = { enabled ->
                        onPreferencesChange(preferences.copy(isEnabled = enabled))
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_lock_biometric_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!biometricAvailable) {
                        Text(
                            text = stringResource(R.string.app_lock_biometric_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Switch(
                    checked = preferences.useBiometric && biometricAvailable,
                    enabled = biometricAvailable,
                    onCheckedChange = { enabled ->
                        onPreferencesChange(preferences.copy(useBiometric = enabled))
                    },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Text(
                    text = stringResource(R.string.app_lock_timeout_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    AppLockTimeout.entries.forEach { timeout ->
                        val labelRes = when (timeout) {
                            AppLockTimeout.IMMEDIATE -> R.string.app_lock_timeout_immediate
                            AppLockTimeout.ONE_MINUTE -> R.string.app_lock_timeout_1m
                            AppLockTimeout.FIVE_MINUTES -> R.string.app_lock_timeout_5m
                        }
                        FilterChip(
                            selected = preferences.autoLockTimeoutSeconds == timeout.seconds,
                            onClick = {
                                onPreferencesChange(
                                    preferences.copy(autoLockTimeoutSeconds = timeout.seconds),
                                )
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        OutlinedSecureTextField(
            state = newPinState,
            label = { Text(stringResource(R.string.app_lock_pin_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = confirmPinState,
            label = { Text(stringResource(R.string.app_lock_confirm_pin_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = {
                val pin = newPinState.text.toString().trim()
                val confirm = confirmPinState.text.toString().trim()
                when {
                    !AppLockPreferences.isValidPin(pin) -> {
                        AppToast.showError(messageRes = R.string.app_lock_error_pin_length)
                    }
                    pin != confirm -> {
                        AppToast.showError(messageRes = R.string.app_lock_error_pin_mismatch)
                    }
                    else -> {
                        val hashed = PasswordHasher.hash(pin)
                        newPinState.clearText()
                        confirmPinState.clearText()
                        onPreferencesChange(
                            preferences.copy(
                                isEnabled = true,
                                pinHash = hashed,
                                useBiometric = biometricAvailable && preferences.useBiometric,
                            ),
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.app_lock_set_pin_action))
        }

        if (preferences.isActive) {
            OutlinedButton(
                onClick = {
                    newPinState.clearText()
                    confirmPinState.clearText()
                    onPreferencesChange(AppLockPreferences.DEFAULT)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.app_lock_remove_pin_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.done_action))
        }
    }
}

private const val BACKUP_TAG = "BACKUP SHEET"

@Composable
fun BackupRestoreSheet(
    hasExistingData: Boolean = false,
    onCreateBackup: suspend (String) -> String,
    onRestoreBackup: suspend (String, String, Boolean) -> Pair<Int, Int>,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val createPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()
    val restorePasswordState = rememberTextFieldState()
    var errorMessageRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var isWorking by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Pair<String, String>?>(null) }

    val executeRestore: (String, String, Boolean) -> Unit = { envelope, password, replaceExisting ->
        isWorking = true
        errorMessageRes = null
        scope.launch {
            try {
                val [entryCount, emiCount] = onRestoreBackup(envelope, password, replaceExisting)
                restorePasswordState.clearText()
                AppToast.showSuccess(
                    message = resources.getString(
                        R.string.backup_restore_success,
                        entryCount,
                        emiCount,
                    ),
                )
            } catch (exception: FinVaultBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "restoreBackup :: Restore failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
                errorMessageRes = mappedRes
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_error_invalid_format)
                errorMessageRes = R.string.backup_error_invalid_format
            } finally {
                isWorking = false
            }
        }
    }

    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    val createLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        errorMessageRes = null
        val password = createPasswordState.text.toString()
        scope.launch {
            try {
                val encrypted = onCreateBackup(password)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(encrypted.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                createPasswordState.clearText()
                confirmPasswordState.clearText()
                AppToast.showSuccess(messageRes = R.string.backup_create_success)
            } catch (exception: FinVaultBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "createBackup :: Backup failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
                errorMessageRes = mappedRes
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "createBackup :: Failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_create_failed)
            } finally {
                isWorking = false
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        errorMessageRes = null
        val password = restorePasswordState.text.toString()
        scope.launch {
            val envelope = try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    }
                }
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Failed reading file", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_error_invalid_format)
                errorMessageRes = R.string.backup_error_invalid_format
                isWorking = false
                return@launch
            }
            if (envelope == null) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Input stream unavailable")
                AppToast.showError(messageRes = R.string.backup_error_invalid_format)
                errorMessageRes = R.string.backup_error_invalid_format
                isWorking = false
                return@launch
            }
            isWorking = false
            if (hasExistingData) {
                pendingRestore = envelope to password
            } else {
                executeRestore(envelope, password, true)
            }
        }
    }

    pendingRestore?.let { [envelope, password] ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.backup_restore_mode_title)) },
            text = { Text(stringResource(R.string.backup_restore_mode_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        executeRestore(envelope, password, true)
                    },
                ) {
                    Text(stringResource(R.string.backup_restore_mode_replace))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        executeRestore(envelope, password, false)
                    },
                ) {
                    Text(stringResource(R.string.backup_restore_mode_merge))
                }
            },
        )
    }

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
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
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
                        imageVector = SettingEntry.BACKUP.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.backup_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.backup_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isWorking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinVaultSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(FinVaultDimensions.iconLg))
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
                        text = stringResource(R.string.backup_create_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedSecureTextField(
                        state = createPasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_password_label)) },
                    )
                    OutlinedSecureTextField(
                        state = confirmPasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_confirm_password_label)) },
                    )
                    FilledTonalButton(
                        onClick = {
                            val password = createPasswordState.text.toString()
                            val confirm = confirmPasswordState.text.toString()
                            errorMessageRes = null
                            when {
                                password.isBlank() -> {
                                    errorMessageRes = R.string.backup_error_empty_password
                                    AppToast.showError(messageRes = R.string.backup_error_empty_password)
                                }
                                password.length < FinVaultBackupManager.MIN_PASSWORD_LENGTH -> {
                                    errorMessageRes = R.string.backup_error_short_password
                                    AppToast.showError(messageRes = R.string.backup_error_short_password)
                                }
                                password != confirm -> {
                                    errorMessageRes = R.string.backup_error_password_mismatch
                                    AppToast.showError(messageRes = R.string.backup_error_password_mismatch)
                                }
                                else ->
                                    createLauncher.launch("finvault-backup-$dateStamp.swbackup")
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_create_action))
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
                        text = stringResource(R.string.backup_restore_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedSecureTextField(
                        state = restorePasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_restore_password_label)) },
                    )
                    FilledTonalButton(
                        onClick = {
                            errorMessageRes = null
                            if (restorePasswordState.text.toString().isBlank()) {
                                errorMessageRes = R.string.backup_error_empty_password
                                AppToast.showError(messageRes = R.string.backup_error_empty_password)
                            } else {
                                restoreLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_restore_action))
                    }
                }
            }

            Text(
                text = stringResource(R.string.backup_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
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

private fun mapBackupError(reason: BackupErrorReason): Int = when (reason) {
    BackupErrorReason.EMPTY_PASSWORD -> R.string.backup_error_empty_password
    BackupErrorReason.PASSWORD_TOO_SHORT -> R.string.backup_error_short_password
    BackupErrorReason.WRONG_PASSWORD -> R.string.backup_error_wrong_password
    BackupErrorReason.INVALID_FORMAT -> R.string.backup_error_invalid_format
    BackupErrorReason.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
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

private const val EXPORT_TAG = "EXPORT SHEET"

@Composable
fun ExportDataSheet(
    entryCount: Int,
    emiCount: Int,
    onBuildTransactionsCsv: suspend () -> String,
    onBuildEmiCsv: suspend () -> String,
    onWritePdfReport: suspend (OutputStream) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by rememberSaveable { mutableStateOf(false) }

    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    val entriesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                val csv = onBuildTransactionsCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "entriesCsv :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

    val emiCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                val csv = onBuildEmiCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "emiCsv :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        onWritePdfReport(stream)
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "pdfReport :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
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
                        imageVector = SettingEntry.EXPORT.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.export_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.export_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isExporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinVaultSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(FinVaultDimensions.iconLg))
                }
            }

            ExportActionCard(
                title = stringResource(R.string.export_entries_csv_title),
                description = stringResource(R.string.export_entries_csv_desc),
                countText = stringResource(R.string.export_count_entries, entryCount),
                enabled = !isExporting && entryCount > 0,
                emptyMessage = if (entryCount == 0) stringResource(R.string.export_no_entries) else null,
                onExport = { entriesCsvLauncher.launch("finvault-entries-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_emi_csv_title),
                description = stringResource(R.string.export_emi_csv_desc),
                countText = stringResource(R.string.export_count_emis, emiCount),
                enabled = !isExporting && emiCount > 0,
                emptyMessage = if (emiCount == 0) stringResource(R.string.export_no_emis) else null,
                onExport = { emiCsvLauncher.launch("finvault-emis-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_pdf_title),
                description = stringResource(R.string.export_pdf_desc),
                countText = "${stringResource(R.string.export_count_entries, entryCount)} · ${stringResource(R.string.export_count_emis, emiCount)}",
                enabled = !isExporting && (entryCount > 0 || emiCount > 0),
                emptyMessage = null,
                onExport = { pdfLauncher.launch("finvault-report-$dateStamp.pdf") },
            )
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

@Composable
private fun ExportActionCard(
    title: String,
    description: String,
    countText: String,
    enabled: Boolean,
    emptyMessage: String?,
    onExport: () -> Unit,
) {
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                FilledTonalButton(
                    onClick = onExport,
                    enabled = enabled,
                    modifier = Modifier.padding(start = FinVaultSpacing.sm),
                ) {
                    Text(stringResource(R.string.export_action))
                }
            }
            Text(
                text = emptyMessage ?: countText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
