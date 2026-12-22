package com.example.spendwise.ui.home

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.spendwise.R
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.wallet.Wallet
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.PeriodSummary
import com.example.spendwise.ui.wallet.WalletsSummaryCard
import com.example.spendwise.ui.designsystem.CategorySummaryRow
import com.example.spendwise.ui.designsystem.FinancialSummaryCard
import com.example.spendwise.ui.designsystem.LocalOpenDrawer
import com.example.spendwise.ui.designsystem.PrimaryActionButton
import com.example.spendwise.ui.designsystem.SecondaryActionButton
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassIconButton
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.designsystem.SpendwiseGlyphs
import com.example.spendwise.ui.designsystem.SpendwiseLiquidBackdrop
import com.example.spendwise.ui.designsystem.TransactionRow
import com.example.spendwise.ui.designsystem.VisibilityGlyph
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.designsystem.spendwiseGlassBorder
import com.example.spendwise.ui.designsystem.spendwiseGlassSheen
import com.example.spendwise.ui.navigation.SpendwiseDestination
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseFontWeights
import com.example.spendwise.ui.theme.SpendwiseGlassDefaults
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.theme.ThemeMode
import com.example.spendwise.ui.theme.tabular

@Composable
fun HomeScreen(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    onQuickAction: (Int) -> Unit,
    onNavigate: (SpendwiseDestination) -> Unit,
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
    val isDark = isSpendwiseDarkSurface()
    val profileDescription = stringResource(R.string.profile_accessibility)
    val displayedBalance = if (state.balanceVisible) {
        summary.netMovementFormatted
    } else {
        stringResource(R.string.masked_amount)
    }

    LazyColumn(
        modifier = Modifier.testTag("home-content"),
        contentPadding = PaddingValues(
            start = SpendwiseSpacing.screen,
            top = SpendwiseSpacing.md,
            end = SpendwiseSpacing.screen,
            bottom = SpendwiseSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
    ) {
        item {
            val openDrawer = LocalOpenDrawer.current
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
                ) {
                    if (openDrawer != null) {
                        SpendwiseGlassIconButton(
                            onClick = openDrawer,
                            icon = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.drawer_menu_accessibility),
                            modifier = Modifier.testTag("drawer-menu-button")
                        )
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (summary.hasData) {
                            Text(
                                stringResource(
                                    R.string.home_workbook_label,
                                    summary.dateRangeLabel
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box {
                        SpendwiseGlassIconButton(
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
                            .size(SpendwiseDimensions.avatar)
                            .testTag("home-profile-avatar")
                            .semantics { contentDescription = profileDescription },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(
                            alpha = if (isDark) 0.72f else 0.86f
                        ),
                        border = BorderStroke(
                            SpendwiseDimensions.hairline,
                            spendwiseGlassBorder(
                                isDark = isDark,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    ) {
                        Box(
                            modifier = Modifier.background(spendwiseGlassSheen(isDark = isDark)),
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
                    Text(
                        stringResource(R.string.home_activity_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    if (summary.hasData) {
                        SpendwiseGlassPill(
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
                        if (summary.hasData) SpendwiseDestination.ANALYSIS
                        else SpendwiseDestination.ENTRIES
                    )
                }
            )
        }

        if (!summary.hasData) {
            item {
                HomeEmptyOnboardingCard(
                    onImportClick = { onNavigate(SpendwiseDestination.ENTRIES) },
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
                        onOpenAnalysis = { onNavigate(SpendwiseDestination.ANALYSIS) },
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                        SectionHeader(stringResource(R.string.home_daily_section, day.dateLabel))
                        SpendwiseCard {
                            Column(
                                Modifier.padding(SpendwiseSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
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
                Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                    SectionHeader(
                        stringResource(R.string.recorded_emi_payments),
                        actionLabel = stringResource(R.string.view_details),
                        onAction = { onNavigate(SpendwiseDestination.EMIS) }
                    )
                    SpendwiseCard {
                        Column(
                            Modifier.padding(SpendwiseSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)) {
                        SectionHeader(stringResource(R.string.largest_descriptions_full))
                        SpendwiseCard {
                            Column(
                                Modifier.padding(SpendwiseSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                        SectionHeader(
                            stringResource(R.string.largest_debit_descriptions),
                            actionLabel = stringResource(R.string.see_analysis),
                            onAction = { onNavigate(SpendwiseDestination.ANALYSIS) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                        SectionHeader(
                            stringResource(R.string.recent_workbook_entries),
                            actionLabel = stringResource(R.string.see_all),
                            onAction = { onNavigate(SpendwiseDestination.ENTRIES) }
                        )
                        SpendwiseCard {
                            Column(Modifier.padding(horizontal = SpendwiseSpacing.md)) {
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
        if (maxWidth < SpendwiseDimensions.summaryStackBreakpoint) {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                FinancialSummaryCard(incomeTitle, month.incomeFormatted, incomeSupport, true, Modifier.fillMaxWidth())
                FinancialSummaryCard(expenseTitle, month.expenseFormatted, expenseSupport, false, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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
    val isDark = isSpendwiseDarkSurface()
    val haptic = LocalHapticFeedback.current
    val visibilityDescription = stringResource(
        if (visible) R.string.hide_balance else R.string.show_balance
    )
    val gradientColors = if (isDark) {
        listOf(
            colorResource(R.color.brand_container_dark).copy(alpha = SpendwiseGlassDefaults.heroDarkTopAlpha),
            colorResource(R.color.surface_variant_dark).copy(alpha = SpendwiseGlassDefaults.heroDarkBottomAlpha)
        )
    } else {
        listOf(
            colorResource(R.color.brand_light).copy(alpha = SpendwiseGlassDefaults.heroLightTopAlpha),
            colorResource(R.color.information_light).copy(alpha = SpendwiseGlassDefaults.heroLightBottomAlpha)
        )
    }
    val heroContent = if (isDark) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        Color.White
    }
    val heroMuted = heroContent.copy(alpha = 0.72f)
    val heroTileBg = heroContent.copy(alpha = if (isDark) 0.10f else 0.15f)
    val heroBorder = spendwiseGlassBorder(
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
            .clip(SpendwiseShapes.hero)
            .background(Brush.linearGradient(gradientColors))
            .background(
                Brush.radialGradient(
                    colors = listOf(heroHighlightColor, Color.Transparent),
                    radius = 560f
                )
            )
            .background(spendwiseGlassSheen(isDark = isDark))
            .border(SpendwiseDimensions.hairline, heroBorder, SpendwiseShapes.hero)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendwiseSpacing.lg, vertical = SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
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
                        .size(SpendwiseDimensions.navIconSelected)
                        .testTag("balance-visibility")
                        .semantics { contentDescription = visibilityDescription },
                    shape = CircleShape,
                    color = heroTileBg,
                    border = BorderStroke(SpendwiseDimensions.hairline, heroContent.copy(alpha = 0.20f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        VisibilityGlyph(
                            visible = visible,
                            tint = heroContent,
                            modifier = Modifier.size(SpendwiseDimensions.iconMd)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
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
                            fontWeight = SpendwiseFontWeights.bold,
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
                                    SpendwiseDimensions.hairline,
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

            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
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

            HorizontalDivider(color = heroContent.copy(alpha = 0.14f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SpendwiseShapes.compact)
                    .clickable(role = Role.Button, onClick = onFooterClick)
                    .padding(vertical = SpendwiseSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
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
                        .size(SpendwiseDimensions.sectionIconBadge)
                        .clip(CircleShape)
                        .background(heroTileBg)
                        .border(
                            SpendwiseDimensions.hairline,
                            heroContent.copy(alpha = 0.18f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = heroContent,
                        modifier = Modifier.size(SpendwiseDimensions.iconSm)
                    )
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
            .clip(SpendwiseShapes.compact)
            .background(containerColor)
            .border(
                SpendwiseDimensions.hairline,
                contentColor.copy(alpha = 0.16f),
                SpendwiseShapes.compact
            )
            .padding(horizontal = SpendwiseSpacing.sm, vertical = SpendwiseSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.xsDot)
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
    val isDark = isSpendwiseDarkSurface()
    val formats: List<Pair<Int, ImageVector>> = listOf(
        R.string.home_format_xlsx to SpendwiseGlyphs.fileDoc,
        R.string.home_format_csv to SpendwiseGlyphs.fileDoc,
        R.string.home_format_pdf to SpendwiseGlyphs.fileDoc,
        R.string.home_format_sheets to SpendwiseGlyphs.link
    )
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.buttonHeight)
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
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(
                            isDark = isDark,
                            accentColor = MaterialTheme.colorScheme.primary
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SpendwiseGlyphs.cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SpendwiseDimensions.icon)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
                    SpendwiseSpacing.xs,
                    Alignment.CenterHorizontally
                ),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
            ) {
                formats.forEach { entry ->
                    SpendwiseGlassPill(
                        label = stringResource(entry.first),
                        icon = entry.second,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(SpendwiseSpacing.xxs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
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
    SpendwiseCard(modifier) {
        Column(Modifier.padding(SpendwiseSpacing.md), verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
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
    com.example.spendwise.ui.theme.SpendwiseTheme(ThemeMode.LIGHT) {
        SpendwiseLiquidBackdrop {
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
    com.example.spendwise.ui.theme.SpendwiseTheme(ThemeMode.DARK) {
        SpendwiseLiquidBackdrop {
            HomeScreen(HomeUiState(), {}, {}, {})
        }
    }
}
