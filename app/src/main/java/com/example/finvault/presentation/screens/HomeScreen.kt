package com.example.finvault.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finvault.R
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.usecase.CashFlowForecast
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.domain.usecase.PeriodSummary
import com.example.finvault.presentation.utils.WalletsSummaryCard
import com.example.finvault.presentation.utils.CategorySummaryRow
import com.example.finvault.presentation.utils.FinancialSummaryCard
import com.example.finvault.presentation.utils.LocalOpenDrawer
import com.example.finvault.presentation.utils.PrimaryActionButton
import com.example.finvault.presentation.utils.SecondaryActionButton
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultGlassIconButton
import com.example.finvault.presentation.utils.FinVaultGlassPill
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.FinVaultLiquidBackdrop
import com.example.finvault.presentation.utils.TransactionRow
import com.example.finvault.presentation.utils.VisibilityGlyph
import com.example.finvault.presentation.utils.isFinVaultDarkSurface
import com.example.finvault.presentation.utils.finvaultGlassBorder
import com.example.finvault.presentation.utils.finvaultGlassSheen
import com.example.finvault.presentation.utils.FinVaultDestination
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultFontWeights
import com.example.finvault.presentation.utils.FinVaultGlassDefaults
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.ThemeMode
import com.example.finvault.presentation.utils.tabular
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

data class HomeUiState(
    val balanceVisible: Boolean = true,
    val summary: ImportedSummary = ImportedSummary.EMPTY,
    val sourceName: String? = null,
    val accountName: String? = null,
    val accountInitial: String? = null,
    val unreadNotificationCount: Int = 0
)

sealed interface HomeIntent {
    data object ToggleBalanceVisibility : HomeIntent
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    onQuickAction: (Int) -> Unit,
    onNavigate: (FinVaultDestination) -> Unit,
    onProfileClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    transactions: List<ImportedTransaction> = emptyList(),
    emiPlans: List<EmiPlan> = emptyList(),
    budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    wallets: List<Wallet> = emptyList(),
    onSaveWallet: (Wallet) -> Unit = {},
    onDeleteWallet: (String) -> Unit = {},
) {
    val summary = state.summary
    val isDark = isFinVaultDarkSurface()
    val profileDescription = stringResource(R.string.profile_accessibility)
    val greetingRes = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> R.string.home_greeting_morning
        in 12..16 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    val greeting = stringResource(greetingRes)
    val greetingText = state.accountName
        ?.takeIf(String::isNotBlank)
        ?.let { stringResource(R.string.home_greeting_with_name, greeting, it) }
        ?: greeting
    val displayedBalance = if (state.balanceVisible) {
        summary.netMovementFormatted
    } else {
        stringResource(R.string.masked_amount)
    }

    LazyColumn(
        modifier = Modifier.testTag("home-content"),
        contentPadding = PaddingValues(
            start = FinVaultSpacing.screen,
            top = FinVaultSpacing.md,
            end = FinVaultSpacing.screen,
            bottom = FinVaultSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        item {
            val openDrawer = LocalOpenDrawer.current
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                    if (openDrawer != null) {
                        FinVaultGlassIconButton(
                            onClick = openDrawer,
                            icon = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.drawer_menu_accessibility),
                            modifier = Modifier.testTag("drawer-menu-button")
                        )
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            greetingText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        FinVaultGlassIconButton(
                            onClick = onNotificationsClick,
                            icon = Icons.Filled.Notifications,
                            contentDescription = stringResource(R.string.notifications_screen_title),
                            modifier = Modifier.testTag("home-notifications-button")
                        )
                        if (state.unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                            )
                        }
                    }
                    Surface(
                        onClick = onProfileClick,
                        modifier = Modifier
                            .size(FinVaultDimensions.avatar)
                            .testTag("home-profile-avatar")
                            .semantics { contentDescription = profileDescription },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(
                            alpha = if (isDark) 0.72f else 0.86f
                        ),
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            finvaultGlassBorder(
                                isDark = isDark,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    ) {
                        Box(
                            modifier = Modifier.background(finvaultGlassSheen(isDark = isDark)),
                            contentAlignment = Alignment.Center
                        ) {
                            val initial = state.accountInitial
                            if (!initial.isNullOrBlank()) {
                                Text(
                                    initial,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                    ) {
                        Text(
                            stringResource(R.string.home_activity_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (summary.hasData) {
                            Text(
                                summary.dateRangeLabel.replace(" to ", "\nto "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                    if (summary.hasData) {
                        FinVaultGlassPill(
                            label = pluralStringResource(
                                R.plurals.home_entry_count,
                                summary.transactionCount,
                                summary.transactionCount
                            ),
                            dotColor = colorResource(
                                if (isDark) R.color.income_dark else R.color.income_light
                            )
                        )
                    }
                }
            }
        }

        item {
            BalanceCard(
                balance = displayedBalance,
                totalIncome = summary.totalIncomeFormatted,
                totalExpense = summary.totalExpenseFormatted,
                dateRangeLabel = summary.dateRangeLabel,
                hasData = summary.hasData,
                visible = state.balanceVisible,
                onToggleVisibility = { onIntent(HomeIntent.ToggleBalanceVisibility) },
                onFooterClick = {
                    onNavigate(
                        if (summary.hasData) FinVaultDestination.ANALYSIS
                        else FinVaultDestination.ENTRIES
                    )
                }
            )
        }

        if (!summary.hasData) {
            item {
                HomeEmptyOnboardingCard(
                    onImportClick = { onNavigate(FinVaultDestination.ENTRIES) },
                    onAddEntryClick = { onQuickAction(R.string.add_debit) }
                )
            }
        } else {
            summary.latestMonth?.let { month ->
                item { HomeMonthlySummaryCards(month) }
            }

            if (transactions.isNotEmpty()) {
                item(key = "home-safe-to-spend") {
                    SafeToSpendCard(
                        transactions = transactions,
                        emiPlans = emiPlans,
                        budgetPreferences = budgetPreferences,
                        currencyPreferences = currencyPreferences,
                        onOpenAnalysis = { onNavigate(FinVaultDestination.ANALYSIS) },
                    )
                }
            }

            if (wallets.isNotEmpty()) {
                item(key = "home-wallets") {
                    WalletsSummaryCard(
                        wallets = wallets,
                        transactions = transactions,
                        currencyPreferences = currencyPreferences,
                        onSaveWallet = onSaveWallet,
                        onDeleteWallet = onDeleteWallet,
                    )
                }
            }

            summary.latestDay?.let { day ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        SectionHeader(stringResource(R.string.home_daily_section, day.dateLabel))
                        FinVaultCard {
                            Column(
                                Modifier.padding(FinVaultSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
                            ) {
                                MetricLine(stringResource(R.string.received), day.incomeFormatted, true)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                MetricLine(stringResource(R.string.spent_recorded), day.expenseFormatted, false)
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                    PrimaryActionButton(
                        stringResource(R.string.add_credit),
                        Icons.Filled.Add,
                        onClick = { onQuickAction(R.string.add_credit) },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        stringResource(R.string.add_debit),
                        Icons.Filled.ShoppingCart,
                        onClick = { onQuickAction(R.string.add_debit) },
                        modifier = Modifier.weight(1f),
                        enabled = true
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                    SectionHeader(
                        stringResource(R.string.recorded_emi_payments),
                        actionLabel = stringResource(R.string.view_details),
                        onAction = { onNavigate(FinVaultDestination.EMIS) }
                    )
                    FinVaultCard {
                        Column(
                            Modifier.padding(FinVaultSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                        ) {
                            Text(
                                summary.emiTotalFormatted,
                                style = MaterialTheme.typography.titleLarge.tabular()
                            )
                            Text(
                                pluralStringResource(
                                    R.plurals.home_recorded_emi_debits,
                                    summary.emiCount,
                                    summary.emiCount,
                                    summary.dateRangeLabel
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                stringResource(R.string.emi_historical_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            if (summary.topDebitDescriptions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
                        SectionHeader(stringResource(R.string.largest_descriptions_full))
                        FinVaultCard {
                            Column(
                                Modifier.padding(FinVaultSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
                            ) {
                                Text(
                                    stringResource(R.string.descriptions_not_categories),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                summary.topDebitDescriptions.take(2).forEach {
                                    CategorySummaryRow(it.description, it.amount, it.share)
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        SectionHeader(
                            stringResource(R.string.largest_debit_descriptions),
                            actionLabel = stringResource(R.string.see_analysis),
                            onAction = { onNavigate(FinVaultDestination.ANALYSIS) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                            summary.topDebitDescriptions.take(2).forEach { item ->
                                CategoryTile(
                                    item.description,
                                    item.amount,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (summary.recentTransactions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                        SectionHeader(
                            stringResource(R.string.recent_workbook_entries),
                            actionLabel = stringResource(R.string.see_all),
                            onAction = { onNavigate(FinVaultDestination.ENTRIES) }
                        )
                        FinVaultCard {
                            Column(Modifier.padding(horizontal = FinVaultSpacing.md)) {
                                summary.recentTransactions.forEachIndexed { index, transaction ->
                                    TransactionRow(transaction, compact = true)
                                    if (index < summary.recentTransactions.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMonthlySummaryCards(month: PeriodSummary) {
    val incomeTitle = stringResource(R.string.home_income_title, month.label.uppercase())
    val incomeSupport = pluralStringResource(
        R.plurals.workbook_entry_count,
        month.incomeCount,
        month.incomeCount
    )
    val expenseTitle = stringResource(R.string.home_expense_title, month.label.uppercase())
    val expenseSupport = pluralStringResource(
        R.plurals.workbook_entry_count,
        month.expenseCount,
        month.expenseCount
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < FinVaultDimensions.summaryStackBreakpoint) {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                FinancialSummaryCard(incomeTitle, month.incomeFormatted, incomeSupport, true, Modifier.fillMaxWidth())
                FinancialSummaryCard(expenseTitle, month.expenseFormatted, expenseSupport, false, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                FinancialSummaryCard(incomeTitle, month.incomeFormatted, incomeSupport, true, Modifier.weight(1f))
                FinancialSummaryCard(expenseTitle, month.expenseFormatted, expenseSupport, false, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BalanceCard(
    balance: String,
    totalIncome: String,
    totalExpense: String,
    dateRangeLabel: String,
    hasData: Boolean,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    onFooterClick: () -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val haptic = LocalHapticFeedback.current
    val visibilityDescription = stringResource(
        if (visible) R.string.hide_balance else R.string.show_balance
    )
    val gradientColors = if (isDark) {
        listOf(
            colorResource(R.color.brand_container_dark).copy(alpha = FinVaultGlassDefaults.HERO_DARK_TOP_ALPHA),
            colorResource(R.color.surface_variant_dark).copy(alpha = FinVaultGlassDefaults.HERO_DARK_BOTTOM_ALPHA)
        )
    } else {
        listOf(
            colorResource(R.color.brand_light).copy(alpha = FinVaultGlassDefaults.HERO_LIGHT_TOP_ALPHA),
            colorResource(R.color.information_light).copy(alpha = FinVaultGlassDefaults.HERO_LIGHT_BOTTOM_ALPHA)
        )
    }
    val heroContent = if (isDark) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        Color.White
    }
    val heroMuted = heroContent.copy(alpha = 0.72f)
    val heroTileBg = heroContent.copy(alpha = if (isDark) 0.10f else 0.15f)
    val heroBorder = finvaultGlassBorder(
        isDark = isDark,
        accentColor = if (isDark) MaterialTheme.colorScheme.primary else Color.White
    )
    val creditAccent = colorResource(R.color.income_dark)
    val debitAccent = colorResource(R.color.expense_dark)
    val heroHighlightColor = if (isDark) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FinVaultShapes.hero)
            .background(Brush.linearGradient(gradientColors))
            .background(
                Brush.radialGradient(
                    colors = listOf(heroHighlightColor, Color.Transparent),
                    radius = 560f
                )
            )
            .background(finvaultGlassSheen(isDark = isDark))
            .border(FinVaultDimensions.hairline, heroBorder, FinVaultShapes.hero)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FinVaultSpacing.lg)
                    .padding(top = FinVaultSpacing.md, bottom = FinVaultSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.net_movement_workbook),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = heroMuted
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleVisibility()
                    },
                    modifier = Modifier
                        .size(FinVaultDimensions.navIconSelected)
                        .testTag("balance-visibility")
                        .semantics { contentDescription = visibilityDescription },
                    shape = CircleShape,
                    color = heroTileBg,
                    border = BorderStroke(FinVaultDimensions.hairline, heroContent.copy(alpha = 0.20f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        VisibilityGlyph(
                            visible = visible,
                            tint = heroContent,
                            modifier = Modifier.size(FinVaultDimensions.iconMd)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                AnimatedContent(
                    targetState = visible to balance,
                    transitionSpec = {
                        (slideInVertically(animationSpec = tween(220)) { height -> height / 3 } +
                            fadeIn(animationSpec = tween(200)))
                            .togetherWith(
                                slideOutVertically(animationSpec = tween(180)) { height -> -height / 3 } +
                                    fadeOut(animationSpec = tween(160))
                            )
                    },
                    label = "hero-balance-rollup"
                ) { [isVisible, displayText] ->
                    if (isVisible) {
                        Text(
                            displayText,
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = if (isDark) MaterialTheme.colorScheme.onBackground else Color.White,
                            fontWeight = FinVaultFontWeights.bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(vertical = 6.dp)
                                .clip(CircleShape)
                                .background(heroContent.copy(alpha = if (isDark) 0.08f else 0.14f))
                                .border(
                                    FinVaultDimensions.hairline,
                                    heroContent.copy(alpha = 0.14f),
                                    CircleShape
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(5) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(heroContent.copy(alpha = 0.72f))
                                    )
                                }
                            }
                        }
                    }
                }
                if (hasData) {
                    Text(
                        stringResource(R.string.workbook_balance_disclaimer, dateRangeLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = heroMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                HeroMetricTile(
                    label = stringResource(R.string.credits_workbook),
                    amount = totalIncome,
                    accent = creditAccent,
                    containerColor = heroTileBg,
                    contentColor = heroContent,
                    mutedColor = heroMuted,
                    modifier = Modifier.weight(1f)
                )
                HeroMetricTile(
                    label = stringResource(R.string.debits_workbook),
                    amount = totalExpense,
                    accent = debitAccent,
                    containerColor = heroTileBg,
                    contentColor = heroContent,
                    mutedColor = heroMuted,
                    modifier = Modifier.weight(1f)
                )
            }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = FinVaultSpacing.lg),
                color = heroContent.copy(alpha = 0.14f)
            )

            CompositionLocalProvider(LocalContentColor provides heroContent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onFooterClick)
                        .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                    Text(
                        text = if (hasData) {
                            stringResource(R.string.workbook_net_explanation)
                        } else {
                            stringResource(R.string.workbook_balance_empty_hint)
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = heroContent.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(FinVaultDimensions.sectionIconBadge)
                            .clip(CircleShape)
                            .background(heroTileBg)
                            .border(
                                FinVaultDimensions.hairline,
                                heroContent.copy(alpha = 0.18f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = heroContent,
                            modifier = Modifier.size(FinVaultDimensions.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    amount: String,
    accent: Color,
    containerColor: Color,
    contentColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(FinVaultShapes.compact)
            .background(containerColor)
            .border(
                FinVaultDimensions.hairline,
                contentColor.copy(alpha = 0.16f),
                FinVaultShapes.compact
            )
            .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.xsDot)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            amount,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeEmptyOnboardingCard(
    onImportClick: () -> Unit,
    onAddEntryClick: () -> Unit,
) {
    val isDark = isFinVaultDarkSurface()
    val formats: List<Pair<Int, ImageVector>> = listOf(
        R.string.home_format_xlsx to FinVaultGlyphs.fileDoc,
        R.string.home_format_csv to FinVaultGlyphs.fileDoc,
        R.string.home_format_pdf to FinVaultGlyphs.fileDoc,
        R.string.home_format_sheets to FinVaultGlyphs.link
    )
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.buttonHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.72f)
                            )
                        )
                    )
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(
                            isDark = isDark,
                            accentColor = MaterialTheme.colorScheme.primary
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FinVaultGlyphs.cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(FinVaultDimensions.icon)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
            ) {
                Text(
                    stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(R.string.home_empty_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(
                    FinVaultSpacing.xs,
                    Alignment.CenterHorizontally
                ),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                formats.forEach { entry ->
                    FinVaultGlassPill(
                        label = stringResource(entry.first),
                        icon = entry.second,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                PrimaryActionButton(
                    text = stringResource(R.string.home_empty_cta),
                    icon = Icons.Filled.Add,
                    onClick = onImportClick,
                    modifier = Modifier.weight(1f)
                )
                SecondaryActionButton(
                    text = stringResource(R.string.home_empty_add_entry),
                    icon = Icons.Filled.ShoppingCart,
                    onClick = onAddEntryClick,
                    modifier = Modifier.weight(1f),
                    enabled = true
                )
            }
        }
    }
}

@Composable
private fun MetricLine(title: String, amount: String, isIncome: Boolean) {
    val accent = if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
        Text(
            amount,
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = accent,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CategoryTile(category: String, amount: String, modifier: Modifier = Modifier) {
    FinVaultCard(modifier) {
        Column(Modifier.padding(FinVaultSpacing.md), verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
            Text(
                category,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(amount, style = MaterialTheme.typography.titleMedium.tabular())
            Text(stringResource(R.string.workbook_total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    com.example.finvault.presentation.utils.FinVaultTheme(ThemeMode.LIGHT) {
        FinVaultLiquidBackdrop {
            HomeScreen(HomeUiState(), {}, {}, {})
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Home · dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun HomeScreenDarkPreview() {
    com.example.finvault.presentation.utils.FinVaultTheme(ThemeMode.DARK) {
        FinVaultLiquidBackdrop {
            HomeScreen(HomeUiState(), {}, {}, {})
        }
    }
}

@Composable
fun SafeToSpendCard(
    transactions: List<ImportedTransaction>,
    emiPlans: List<EmiPlan>,
    budgetPreferences: BudgetPreferences,
    currencyPreferences: CurrencyPreferences,
    onOpenAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isFinVaultDarkSurface()
    val activeMonthlyEmi = remember(emiPlans) {
        emiPlans
            .filterNot { it.isCompleted }
            .fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
    }
    val snapshot = remember(transactions, budgetPreferences, activeMonthlyEmi) {
        CashFlowForecast.calculate(
            transactions = transactions,
            budgetPreferences = budgetPreferences,
            activeMonthlyEmi = activeMonthlyEmi,
        )
    }
    val startLabel = remember(snapshot.cycleWindow.startDate) {
        FinVaultDateFormatter.formatIsoDate(snapshot.cycleWindow.startDate)
    }
    val endLabel = remember(snapshot.cycleWindow.endDate) {
        FinVaultDateFormatter.formatIsoDate(snapshot.cycleWindow.endDate)
    }
    val budgetLimit = budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }
    val rawFraction = if (budgetLimit != null) {
        snapshot.spentInCycle
            .divide(budgetLimit, 4, RoundingMode.HALF_UP)
            .toFloat()
            .coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "safe-to-spend-progress",
    )
    val warningColor = colorResource(if (isDark) R.color.warning_dark else R.color.warning_light)
    val targetBarColor = when {
        snapshot.isOverBudget -> MaterialTheme.colorScheme.error
        rawFraction >= 0.8f -> warningColor
        else -> MaterialTheme.colorScheme.tertiary
    }
    val barColor by animateColorAsState(
        targetValue = targetBarColor,
        label = "safe-to-spend-color",
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        SectionHeader(
            title = stringResource(R.string.home_forecast_title),
            actionLabel = stringResource(R.string.see_analysis),
            onAction = onOpenAnalysis,
        )
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Text(
                    text = stringResource(
                        R.string.home_forecast_cycle,
                        startLabel,
                        endLabel,
                        snapshot.cycleWindow.daysRemaining,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (snapshot.hasBudget && snapshot.remainingBudget != null && snapshot.safePerDay != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val headline = if (snapshot.isOverBudget) {
                            stringResource(
                                R.string.home_forecast_over_budget,
                                CurrencyFormatter.format(snapshot.remainingBudget.abs(), currencyPreferences),
                            )
                        } else {
                            stringResource(
                                R.string.home_forecast_safe_per_day,
                                CurrencyFormatter.format(snapshot.safePerDay, currencyPreferences),
                            )
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = if (snapshot.isOverBudget) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                        FinVaultGlassPill(
                            label = stringResource(
                                R.string.home_forecast_projected,
                                CurrencyFormatter.format(
                                    snapshot.projectedEndOfCycleSpend,
                                    currencyPreferences,
                                    allowCompact = true,
                                ),
                            ),
                            dotColor = targetBarColor,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    ) {
                        if (animatedProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(barColor),
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.home_forecast_projected,
                            CurrencyFormatter.format(
                                snapshot.projectedEndOfCycleSpend,
                                currencyPreferences,
                            ),
                        ),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.home_forecast_no_budget_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
