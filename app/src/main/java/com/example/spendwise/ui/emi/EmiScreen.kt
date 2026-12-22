package com.example.spendwise.ui.emi

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.emi.EmiInterestRateConversion
import com.example.spendwise.domain.emi.EmiPaidSuggestionSource
import com.example.spendwise.domain.emi.EmiPaymentInsights
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.ImportedSummary
import com.example.spendwise.domain.workbook.ImportedTransactionAnalytics
import com.example.spendwise.ui.designsystem.EmptyState
import com.example.spendwise.ui.designsystem.FinancialSummaryCard
import com.example.spendwise.ui.designsystem.InfoBanner
import com.example.spendwise.ui.designsystem.SectionHeader
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlyphs
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.designsystem.SpendwiseTopBar
import com.example.spendwise.ui.navigation.AdaptiveLayout
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmiScreen(
    summary: ImportedSummary,
    state: EmiUiState,
    onIntent: (EmiIntent) -> Unit,
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
) {
    var selectedSchedulePlan by remember { mutableStateOf<EmiPlan?>(null) }
    val repaymentSchedulePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { onIntent(EmiIntent.RepaymentScheduleSelected(it.toString())) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showTwoPane = AdaptiveLayout.isTwoPaneWidth(maxWidth.value.toInt()) &&
            state.selectedSection == EmiSection.SCHEDULES &&
            state.plans.isNotEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1.35f),
                contentPadding = PaddingValues(
                    horizontal = SpendwiseSpacing.screen,
                    vertical = SpendwiseSpacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.lg),
            ) {
        item {
            SpendwiseTopBar(
                title = stringResource(R.string.nav_emis),
            )
        }

        item {
            EmiSectionSwitcher(
                selectedSection = state.selectedSection,
                documentCount = state.scheduleDocuments.size,
                onSelect = { onIntent(EmiIntent.SelectSection(it)) },
            )
        }

        if (state.selectedSection == EmiSection.DOCUMENTS) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
                    SectionHeader(stringResource(R.string.emi_schedule_documents_title))
                    Text(
                        text = stringResource(R.string.emi_schedule_documents_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            val documentErrorRes = state.documentErrorRes
            if (documentErrorRes != null) {
                item { InfoBanner(message = stringResource(documentErrorRes)) }
            }
            if (state.scheduleDocuments.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.emi_schedule_documents_empty_title),
                        message = stringResource(R.string.emi_schedule_documents_empty),
                        icon = SpendwiseGlyphs.fileDoc,
                    )
                }
            } else {
                items(state.scheduleDocuments, key = { "schedule_${it.id}" }) { document ->
                    SpendwiseCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SpendwiseShapes.card)
                            .clickable { onIntent(EmiIntent.OpenDocumentRequested(document)) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SpendwiseSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                            ) {
                                Text(
                                    text = document.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.emi_schedule_document_added,
                                        formatDocumentDate(document.addedAtMillis),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Button(
                    onClick = { onIntent(EmiIntent.OpenAddDialog) },
                    shape = SpendwiseShapes.input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SpendwiseDimensions.authPrimaryButtonHeight),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(SpendwiseDimensions.iconMd),
                    )
                    Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
                    Text(
                        text = stringResource(R.string.emi_add_button),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                    SectionHeader(stringResource(R.string.emi_my_schedules))
                    if (state.plans.isNotEmpty()) {
                        if (!showTwoPane) {
                            val activeCount = state.activePlans.size
                            FinancialSummaryCard(
                                title = stringResource(R.string.emi_monthly_commitment),
                                amount = CurrencyFormatter.format(
                                    amount = state.totalMonthlyCommitment,
                                    preferences = currencyPreferences,
                                    allowCompact = true,
                                ),
                                supportingText = pluralStringResource(
                                    R.plurals.emi_active_summary,
                                    activeCount,
                                    activeCount,
                                    CurrencyFormatter.format(
                                        amount = state.totalRemainingBalance,
                                        preferences = currencyPreferences,
                                        allowCompact = true,
                                    ),
                                ),
                                isIncome = false,
                            )
                        }
                    } else {
                        EmptyState(
                            title = stringResource(R.string.emi_no_schedules_title),
                            message = stringResource(R.string.emi_no_schedules_message),
                            icon = Icons.Filled.DateRange,
                        )
                    }
                }
            }

            items(state.plans, key = { "plan_${it.id}" }) { plan ->
                EmiPlanCard(
                    plan = plan,
                    insight = state.paymentInsightsByPlanId[plan.id],
                    currencyPreferences = currencyPreferences,
                    onMarkPaid = { onIntent(EmiIntent.MarkPaidRequested(plan.id)) },
                    onSetPaid = { count ->
                        onIntent(EmiIntent.SetPaidInstallmentsRequested(plan.id, count))
                    },
                    onEdit = { onIntent(EmiIntent.OpenEditDialog(plan)) },
                    onDelete = { onIntent(EmiIntent.DeleteRequested(plan.id)) },
                    onOpenSchedule = { selectedSchedulePlan = plan },
                )
            }

            if (!showTwoPane && state.activePlans.isNotEmpty()) {
                item(key = "emi-payoff-planner") {
                    EmiPayoffPlannerCard(
                        plans = state.plans,
                        currencyPreferences = currencyPreferences,
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.emi_imported_section)) }

            if (!summary.hasData) {
                item {
                    EmptyState(
                        title = stringResource(R.string.emi_empty_title),
                        message = stringResource(R.string.emi_empty_message),
                        icon = SpendwiseGlyphs.fileDoc,
                    )
                }
            } else {
                item {
                    FinancialSummaryCard(
                        title = stringResource(R.string.recorded_emi_debits),
                        amount = summary.emiTotalFormatted,
                        supportingText = pluralStringResource(
                            R.plurals.emi_debit_rows,
                            summary.emiCount,
                            summary.emiCount,
                            summary.dateRangeLabel,
                        ),
                        isIncome = false,
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                        SectionHeader(stringResource(R.string.workbook_provides))
                        SpendwiseCard {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(SpendwiseSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                            ) {
                                EmiMetric(stringResource(R.string.emi_rows), summary.emiCount.toString())
                                EmiMetric(
                                    stringResource(R.string.emi_groups),
                                    summary.emiGroups.size.toString(),
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Text(
                                    stringResource(R.string.emi_not_schedules),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
                if (summary.emiGroups.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.emi_none_found_title),
                            message = stringResource(R.string.emi_none_found_message),
                        )
                    }
                } else {
                    item { SectionHeader(stringResource(R.string.emi_description_groups)) }
                    items(summary.emiGroups, key = { it.description }) { payment ->
                        SpendwiseCard {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(SpendwiseSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                                ) {
                                    Text(payment.description, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        pluralStringResource(
                                            R.plurals.recorded_debit_count,
                                            payment.recordCount,
                                            payment.recordCount,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Text(payment.amount, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                        ) {
                            Text(
                                stringResource(R.string.emi_not_in_preview),
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
            if (showTwoPane) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            top = SpendwiseSpacing.lg,
                            end = SpendwiseSpacing.screen,
                            bottom = SpendwiseSpacing.lg,
                        )
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.lg),
                ) {
                    val activeCount = state.activePlans.size
                    FinancialSummaryCard(
                        title = stringResource(R.string.emi_monthly_commitment),
                        amount = CurrencyFormatter.format(
                            amount = state.totalMonthlyCommitment,
                            preferences = currencyPreferences,
                            allowCompact = true,
                        ),
                        supportingText = pluralStringResource(
                            R.plurals.emi_active_summary,
                            activeCount,
                            activeCount,
                            CurrencyFormatter.format(
                                amount = state.totalRemainingBalance,
                                preferences = currencyPreferences,
                                allowCompact = true,
                            ),
                        ),
                        isIncome = false,
                    )
                    if (state.activePlans.isNotEmpty()) {
                        EmiPayoffPlannerCard(
                            plans = state.plans,
                            currencyPreferences = currencyPreferences,
                        )
                    }
                }
            }
        }
    }

    if (state.isDialogVisible) {
        AddEditEmiDialog(
            state = state,
            onIntent = onIntent,
            onSelectSchedulePdf = {
                repaymentSchedulePicker.launch(arrayOf("application/pdf"))
            },
        )
    }

    selectedSchedulePlan?.let { plan ->
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        val dismiss: () -> Unit = { selectedSchedulePlan = null }
        val maxSheetHeight = with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height.toDp() * 0.85f
        }
        ModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(
                topStart = SpendwiseDimensions.navRadius,
                topEnd = SpendwiseDimensions.navRadius,
            ),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight),
            ) {
                val activePlan = state.plans.firstOrNull { it.id == plan.id } ?: plan
                EmiScheduleSimulatorSheet(
                    plan = activePlan,
                    currencyPreferences = currencyPreferences,
                )
            }
        }
    }
}

@Composable
private fun EmiSectionSwitcher(
    selectedSection: EmiSection,
    documentCount: Int,
    onSelect: (EmiSection) -> Unit,
) {
    Surface(
        shape = SpendwiseShapes.input,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
        ) {
            listOf(
                EmiSection.SCHEDULES to stringResource(R.string.emi_tab_schedules),
                EmiSection.DOCUMENTS to stringResource(R.string.emi_tab_documents, documentCount),
            ).forEach { entry ->
                val section = entry.first
                val label = entry.second
                val selected = section == selectedSection
                Surface(
                    shape = SpendwiseShapes.compact,
                    color = if (selected) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(SpendwiseDimensions.segmentedItemHeight)
                        .clip(SpendwiseShapes.compact)
                        .clickable { onSelect(section) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmiCountSummaryTile(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    SpendwiseCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EmiPlanCard(
    plan: EmiPlan,
    insight: EmiPaymentInsights?,
    currencyPreferences: CurrencyPreferences,
    onMarkPaid: () -> Unit,
    onSetPaid: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenSchedule: () -> Unit,
) {
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
                ) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (plan.lender.isNotBlank()) {
                        Text(
                            text = plan.lender,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Surface(
                    shape = SpendwiseShapes.badge,
                    color = if (plan.isCompleted) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (plan.isCompleted) R.string.emi_status_completed
                            else R.string.emi_status_active,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (plan.isCompleted) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(
                            horizontal = SpendwiseSpacing.xs,
                            vertical = SpendwiseSpacing.xxs,
                        ),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
            ) {
                Text(
                    text = stringResource(
                        R.string.emi_per_month,
                        CurrencyFormatter.format(plan.monthlyAmount, currencyPreferences),
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (plan.nextDueDate.isNotBlank() && !plan.isCompleted) {
                    Text(
                        text = stringResource(
                            R.string.emi_next_due_value,
                            ImportedTransactionAnalytics.formatDisplayDate(plan.nextDueDate),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (plan.emiType.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
                    Text(
                        text = stringResource(
                            R.string.emi_saved_type_start,
                            plan.emiType,
                            ImportedTransactionAnalytics.formatDisplayDate(plan.startedDate),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = stringResource(
                            R.string.emi_saved_loan_outstanding,
                            CurrencyFormatter.format(plan.totalLoanAmount, currencyPreferences),
                            CurrencyFormatter.format(plan.currentOutstanding, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = stringResource(
                            R.string.emi_saved_interest_rates,
                            EmiInterestRateConversion.formatDisplayRate(plan.interestRatePerMonth),
                            EmiInterestRateConversion.formatDisplayRate(plan.interestRatePerAnnum),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
                ) {
                    EmiCountSummaryTile(
                        label = stringResource(R.string.emi_total_paid_label),
                        count = plan.paidInstallments,
                        modifier = Modifier.weight(1f),
                    )
                    EmiCountSummaryTile(
                        label = stringResource(R.string.emi_total_pending_label),
                        count = plan.remainingInstallments,
                        modifier = Modifier.weight(1f),
                    )
                }
                LinearProgressIndicator(
                    progress = { plan.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SpendwiseDimensions.progressHeight)
                        .clip(SpendwiseShapes.badge),
                    color = if (plan.isCompleted) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = stringResource(
                            R.string.emi_progress_label,
                            plan.paidInstallments,
                            plan.totalInstallments,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
                    Text(
                        text = pluralStringResource(
                            R.plurals.emi_remaining_label,
                            plan.remainingInstallments,
                            plan.remainingInstallments,
                            CurrencyFormatter.format(plan.remainingAmount, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }

            if (insight != null) {
                if (insight.hasImportedStatement) {
                    if (insight.matchedDebitCount > 0) {
                        val matchMessage = if (insight.coversFullSchedule) {
                            pluralStringResource(
                                R.plurals.emi_statement_match_found,
                                insight.matchedDebitCount,
                                insight.matchedDebitCount,
                                ImportedTransactionAnalytics.formatDisplayDate(insight.latestMatchedDate),
                            )
                        } else {
                            pluralStringResource(
                                R.plurals.emi_statement_match_partial,
                                insight.matchedDebitCount,
                                insight.matchedDebitCount,
                                ImportedTransactionAnalytics.formatDisplayDate(insight.statementStartDate),
                                ImportedTransactionAnalytics.formatDisplayDate(insight.statementEndDate),
                            )
                        }
                        Surface(
                            shape = SpendwiseShapes.compact,
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SpendwiseSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = matchMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (
                                    (insight.coversFullSchedule && insight.matchedDebitCount != plan.paidInstallments) ||
                                    insight.matchedDebitCount > plan.paidInstallments
                                ) {
                                    Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
                                    TextButton(onClick = { onSetPaid(insight.matchedDebitCount) }) {
                                        Text(
                                            text = if (insight.matchedDebitCount == plan.paidInstallments + 1) {
                                                stringResource(R.string.emi_auto_match_confirm_action)
                                            } else {
                                                stringResource(
                                                    R.string.emi_apply_paid_count_action,
                                                    insight.matchedDebitCount,
                                                )
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.emi_statement_no_match),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.emi_statement_import_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (plan.notes.isNotBlank()) {
                Text(
                    text = plan.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            OutlinedButton(
                onClick = onOpenSchedule,
                modifier = Modifier.fillMaxWidth(),
                shape = SpendwiseShapes.compact,
                border = BorderStroke(
                    SpendwiseDimensions.hairline,
                    MaterialTheme.colorScheme.outline,
                ),
            ) {
                Text(
                    text = stringResource(R.string.emi_schedule_sim_action),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!plan.isCompleted) {
                    OutlinedButton(
                        onClick = onMarkPaid,
                        shape = SpendwiseShapes.compact,
                        border = BorderStroke(
                            SpendwiseDimensions.hairline,
                            MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.emi_mark_paid_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(SpendwiseDimensions.hairline))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.emi_edit_action),
                            modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.emi_delete_action),
                            modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEditEmiDialog(
    state: EmiUiState,
    onIntent: (EmiIntent) -> Unit,
    onSelectSchedulePdf: () -> Unit,
) {
    val isEditing = state.editingPlanId != null
    var showDatePicker by remember { mutableStateOf(false) }
    val dateInteractionSource = remember { MutableInteractionSource() }
    val schedulePasswordFieldState = remember { TextFieldState() }

    LaunchedEffect(state.isSchedulePasswordPromptVisible) {
        schedulePasswordFieldState.setTextAndPlaceCursorAtEnd("")
    }

    LaunchedEffect(dateInteractionSource) {
        dateInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                showDatePicker = true
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            schedulePasswordFieldState.setTextAndPlaceCursorAtEnd("")
            onIntent(EmiIntent.DismissDialog)
        },
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.emi_edit_title else R.string.emi_add_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = onSelectSchedulePdf,
                    enabled = !state.isImportingSchedulePdf,
                    shape = SpendwiseShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isImportingSchedulePdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            strokeWidth = SpendwiseDimensions.hairline,
                        )
                        Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
                        Text(stringResource(R.string.emi_schedule_importing))
                    } else {
                        Text(stringResource(R.string.emi_schedule_import_button))
                    }
                }
                state.scheduleImportMessageRes?.let { messageRes ->
                    Text(
                        text = stringResource(
                            messageRes,
                            state.scheduleImportFileName.orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                state.scheduleImportErrorRes?.let { errorRes ->
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (state.isSchedulePasswordPromptVisible) {
                    Text(
                        text = stringResource(R.string.emi_schedule_password_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    state.schedulePasswordErrorRes?.let { errorRes ->
                        Text(
                            text = stringResource(errorRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    OutlinedSecureTextField(
                        state = schedulePasswordFieldState,
                        modifier = Modifier.fillMaxWidth(),
                        shape = SpendwiseShapes.input,
                        label = { Text(stringResource(R.string.emi_schedule_password_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                        TextButton(
                            onClick = {
                                schedulePasswordFieldState.setTextAndPlaceCursorAtEnd("")
                                onIntent(EmiIntent.SchedulePasswordCanceled)
                            },
                        ) {
                            Text(stringResource(R.string.cancel_action))
                        }
                        Button(
                            onClick = {
                                val password = schedulePasswordFieldState.text.toString()
                                schedulePasswordFieldState.setTextAndPlaceCursorAtEnd("")
                                onIntent(EmiIntent.SchedulePasswordSubmitted(password))
                            },
                            enabled = schedulePasswordFieldState.text.isNotBlank() &&
                                !state.isImportingSchedulePdf,
                        ) {
                            Text(stringResource(R.string.emi_schedule_password_retry))
                        }
                    }
                }
                state.validationErrorRes?.let { errorRes ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SpendwiseShapes.compact)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                            .padding(SpendwiseSpacing.sm),
                    ) {
                        Text(
                            text = stringResource(errorRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onIntent(EmiIntent.FieldChanged(EmiFormField.NAME, it)) },
                    label = { Text(stringResource(R.string.emi_name_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.emiType,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.EMI_TYPE, it))
                    },
                    label = { Text(stringResource(R.string.emi_type_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.lender,
                    onValueChange = { onIntent(EmiIntent.FieldChanged(EmiFormField.LENDER, it)) },
                    label = { Text(stringResource(R.string.emi_lender_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.totalLoanAmount,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.TOTAL_LOAN_AMOUNT, it))
                    },
                    label = { Text(stringResource(R.string.emi_total_loan_amount_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.currentOutstanding,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.CURRENT_OUTSTANDING, it))
                    },
                    label = { Text(stringResource(R.string.emi_current_outstanding_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.totalInstallments,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.TOTAL_INSTALLMENTS, it))
                    },
                    label = { Text(stringResource(R.string.emi_total_installments_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.interestRatePerMonth,
                    onValueChange = {
                        onIntent(
                            EmiIntent.FieldChanged(EmiFormField.INTEREST_RATE_PER_MONTH, it),
                        )
                    },
                    label = { Text(stringResource(R.string.emi_interest_monthly_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.interestRatePerAnnum,
                    onValueChange = {
                        onIntent(
                            EmiIntent.FieldChanged(EmiFormField.INTEREST_RATE_PER_ANNUM, it),
                        )
                    },
                    label = { Text(stringResource(R.string.emi_interest_annual_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.emi_interest_conversion_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedTextField(
                    value = state.monthlyAmount,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.MONTHLY_AMOUNT, it))
                    },
                    label = { Text(stringResource(R.string.emi_monthly_amount_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.startedDate.takeIf { it.isNotBlank() }
                        ?.let(ImportedTransactionAnalytics::formatDisplayDate)
                        .orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    interactionSource = dateInteractionSource,
                    label = { Text(stringResource(R.string.emi_started_date_label)) },
                    singleLine = true,
                    shape = SpendwiseShapes.input,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(SpendwiseDimensions.iconMd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingIcon = {
                        TextButton(onClick = { showDatePicker = true }) {
                            Text(
                                stringResource(
                                    if (state.startedDate.isBlank()) R.string.emi_pick_date
                                    else R.string.emi_edit_date,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.nextDueDate.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.emi_next_due_preview,
                            ImportedTransactionAnalytics.formatDisplayDate(state.nextDueDate),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                val suggestedCount = state.suggestedPaidInstallments.toIntOrNull()
                if (suggestedCount != null && suggestedCount > 0 && state.suggestedPaidSource != EmiPaidSuggestionSource.NONE) {
                    val suggestionTextRes = when (state.suggestedPaidSource) {
                        EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH ->
                            R.string.emi_dialog_suggestion_outstanding
                        EmiPaidSuggestionSource.OUTSTANDING_FORMULA ->
                            R.string.emi_dialog_suggestion_outstanding_formula
                        EmiPaidSuggestionSource.SCHEDULE_DATE_MATCH ->
                            R.string.emi_dialog_suggestion_schedule_dates
                        EmiPaidSuggestionSource.DUE_DATE_ESTIMATE ->
                            R.string.emi_dialog_suggestion_due_dates
                        EmiPaidSuggestionSource.NONE -> null
                    }
                    if (suggestionTextRes != null) {
                        Surface(
                            shape = SpendwiseShapes.compact,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SpendwiseSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(suggestionTextRes, suggestedCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
                                TextButton(
                                    onClick = { onIntent(EmiIntent.ApplySuggestedPaidRequested) },
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.emi_apply_paid_count_action,
                                            suggestedCount,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = state.paidInstallments,
                        onValueChange = {
                            onIntent(EmiIntent.FieldChanged(EmiFormField.PAID_INSTALLMENTS, it))
                        },
                        label = { Text(stringResource(R.string.emi_paid_installments_label)) },
                        singleLine = true,
                        shape = SpendwiseShapes.input,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.pendingInstallments.toString(),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.emi_pending_installments_label)) },
                        readOnly = true,
                        singleLine = true,
                        shape = SpendwiseShapes.input,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = stringResource(
                        if (state.isPaidAutoCalculated) R.string.emi_completed_auto_updated_hint
                        else R.string.emi_completed_manual_hint,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.isPaidAutoCalculated) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { onIntent(EmiIntent.FieldChanged(EmiFormField.NOTES, it)) },
                    label = { Text(stringResource(R.string.emi_notes_label)) },
                    maxLines = 3,
                    shape = SpendwiseShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onIntent(EmiIntent.SaveRequested) },
                enabled = !state.isImportingSchedulePdf,
                shape = SpendwiseShapes.compact,
            ) {
                Text(stringResource(R.string.emi_save_action))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                val editingId = state.editingPlanId
                if (editingId != null) {
                    TextButton(
                        onClick = { onIntent(EmiIntent.DeleteRequested(editingId)) },
                    ) {
                        Text(
                            text = stringResource(R.string.emi_delete_action),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = { onIntent(EmiIntent.DismissDialog) }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        },
    )

    if (showDatePicker) {
        val initialMillis = remember(state.startedDate) { parseIsoDateMillis(state.startedDate) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onIntent(
                                EmiIntent.FieldChanged(
                                    EmiFormField.STARTED_DATE,
                                    formatIsoDateMillis(millis),
                                ),
                            )
                        }
                        showDatePicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                ) {
                    Text(stringResource(R.string.auth_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = stringResource(R.string.emi_due_date_picker_title),
                        modifier = Modifier.padding(
                            start = SpendwiseSpacing.lg,
                            top = SpendwiseSpacing.md,
                        ),
                    )
                },
            )
        }
    }
}

private fun parseIsoDateMillis(value: String): Long? {
    if (value.isBlank()) return null
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val position = ParsePosition(0)
    return parser.parse(value.trim(), position)
        ?.takeIf { position.index == value.trim().length }
        ?.time
}

private fun formatIsoDateMillis(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(millis))
}

private fun formatDocumentDate(millis: Long): String =
    SpendwiseDateFormatter.formatDateTime(millis)

@Composable
private fun EmiMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}
