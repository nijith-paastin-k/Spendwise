package com.example.finvault.presentation.screens

import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.example.finvault.R
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppLockTimeout
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.FinVaultBrandLogo
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.FinVaultTheme
import com.example.finvault.presentation.utils.FinVaultTopBar
import com.example.finvault.presentation.utils.InfoBanner
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.ThemeMode
import com.example.finvault.presentation.utils.ThemeSelector
import com.example.finvault.presentation.utils.WalletsSummaryCard
import com.example.finvault.presentation.utils.tabular
import java.io.OutputStream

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
    val badgeTint = MaterialTheme.colorScheme.primary
    val badgeBackground = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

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
        when (entry) {
            SettingEntry.CURRENCY -> {
                StatusPill(
                    text = currencyPreferences.currency.pillLabel,
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            SettingEntry.PAYMENT_METHODS -> {
                StatusPill(
                    text = paymentMethodPreferences.defaultMethod.badgeLabel,
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
            SettingEntry.NOTIFICATIONS -> {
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
            else -> Unit
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
internal fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    tabular: Boolean = false
) {
    Surface(
        shape = FinVaultShapes.badge,
        color = containerColor
    ) {
        Text(
            text = text,
            style = if (tabular) MaterialTheme.typography.labelSmall.tabular() else MaterialTheme.typography.labelSmall,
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
