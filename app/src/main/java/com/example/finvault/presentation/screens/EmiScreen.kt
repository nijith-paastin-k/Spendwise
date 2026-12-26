package com.example.finvault.presentation.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.finvault.R
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.EmiPaidSuggestionSource
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.EmiScheduleDocument
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.AmortizationInstallment
import com.example.finvault.domain.model.EmiAmortizationCalculator
import com.example.finvault.domain.usecase.EmiInterestRateConversion
import com.example.finvault.domain.model.EmiPaymentInsights
import com.example.finvault.domain.model.EmiPayoffPlanner
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import com.example.finvault.domain.model.PayoffStrategy
import com.example.finvault.presentation.utils.EmptyState
import com.example.finvault.presentation.utils.FinancialSummaryCard
import com.example.finvault.presentation.utils.SectionHeader
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.FinVaultTopBar
import com.example.finvault.presentation.utils.AdaptiveLayout
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.tabular
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class EmiFormField {
    NAME,
    EMI_TYPE,
    LENDER,
    TOTAL_LOAN_AMOUNT,
    CURRENT_OUTSTANDING,
    MONTHLY_AMOUNT,
    INTEREST_RATE_PER_MONTH,
    INTEREST_RATE_PER_ANNUM,
    TOTAL_INSTALLMENTS,
    PAID_INSTALLMENTS,
    STARTED_DATE,
    NOTES,
}

enum class EmiSection {
    SCHEDULES,
    DOCUMENTS,
}

data class EmiUiState(
    val plans: List<EmiPlan> = emptyList(),
    val scheduleDocuments: List<EmiScheduleDocument> = emptyList(),
    val selectedSection: EmiSection = EmiSection.SCHEDULES,
    val documentErrorRes: Int? = null,
    val paymentInsightsByPlanId: Map<String, EmiPaymentInsights> = emptyMap(),
    val hasImportedStatement: Boolean = false,
    val isDialogVisible: Boolean = false,
    val isImportingSchedulePdf: Boolean = false,
    val isSchedulePasswordPromptVisible: Boolean = false,
    val editingPlanId: String? = null,
    val pendingScheduleUri: String? = null,
    val name: String = "",
    val emiType: String = "",
    val lender: String = "",
    val totalLoanAmount: String = "",
    val currentOutstanding: String = "",
    val monthlyAmount: String = "",
    val interestRatePerMonth: String = "",
    val interestRatePerAnnum: String = "",
    val totalInstallments: String = "",
    val paidInstallments: String = "0",
    val startedDate: String = "",
    val notes: String = "",
    val isPaidAutoCalculated: Boolean = false,
    val suggestedPaidInstallments: String = "",
    val suggestedPaidSource: EmiPaidSuggestionSource = EmiPaidSuggestionSource.NONE,
    val validationErrorRes: Int? = null,
    val scheduleImportMessageRes: Int? = null,
    val scheduleImportFileName: String? = null,
    val scheduleImportErrorRes: Int? = null,
    val schedulePasswordErrorRes: Int? = null,
    val scheduleInstallments: List<EmiScheduleInstallment> = emptyList(),
    val scheduleDocumentId: String = "",
    val scheduleDocumentName: String = "",
) {
    val activePlans: List<EmiPlan>
        get() = plans.filterNot(EmiPlan::isCompleted)

    val totalMonthlyCommitment: BigDecimal
        get() = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }

    val totalRemainingBalance: BigDecimal
        get() = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.remainingAmount }

    val pendingInstallments: Int
        get() {
            val total = totalInstallments.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val completed = paidInstallments.toIntOrNull() ?: 0
            return (total - completed).coerceIn(0, total)
        }

    val nextDueDate: String
        get() {
            val completed = paidInstallments.toIntOrNull() ?: 0
            val documentDueDate = scheduleInstallments
                .firstOrNull { it.number == completed + 1 }
                ?.dueDate
                ?.takeIf(com.example.finvault.domain.model.EmiScheduleCalculations::isValidDate)
            return documentDueDate ?: com.example.finvault.domain.model.EmiScheduleCalculations
                .dueDateForCompletedInstallments(startedDate, completed)
        }
}

sealed interface EmiIntent {
    data class SelectSection(val section: EmiSection) : EmiIntent
    data class OpenDocumentRequested(val document: EmiScheduleDocument) : EmiIntent
    data class DocumentOpenFailed(val messageRes: Int) : EmiIntent
    data object OpenAddDialog : EmiIntent
    data class OpenEditDialog(val plan: EmiPlan) : EmiIntent
    data object DismissDialog : EmiIntent
    data class FieldChanged(val field: EmiFormField, val value: String) : EmiIntent
    data object SaveRequested : EmiIntent
    data class RepaymentScheduleSelected(val uri: String) : EmiIntent
    data class SchedulePasswordSubmitted(val password: String) : EmiIntent
    data object SchedulePasswordCanceled : EmiIntent
    data object ApplySuggestedPaidRequested : EmiIntent
    data class DeleteRequested(val id: String) : EmiIntent
    data class MarkPaidRequested(val id: String) : EmiIntent
    data class SetPaidInstallmentsRequested(val id: String, val paidCount: Int) : EmiIntent
}

sealed interface EmiEffect {
    data class OpenDocument(val uri: String) : EmiEffect
}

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
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1.35f),
                contentPadding = PaddingValues(
                    horizontal = FinVaultSpacing.screen,
                    vertical = FinVaultSpacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.lg),
            ) {
        item {
            FinVaultTopBar(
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
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                    SectionHeader(stringResource(R.string.emi_schedule_documents_title))
                    Text(
                        text = stringResource(R.string.emi_schedule_documents_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (state.scheduleDocuments.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.emi_schedule_documents_empty_title),
                        message = stringResource(R.string.emi_schedule_documents_empty),
                        icon = FinVaultGlyphs.fileDoc,
                    )
                }
            } else {
                items(state.scheduleDocuments, key = { "schedule_${it.id}" }) { document ->
                    FinVaultCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(FinVaultShapes.card)
                            .clickable { onIntent(EmiIntent.OpenDocumentRequested(document)) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FinVaultSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
                                modifier = Modifier.size(FinVaultDimensions.iconMd),
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Button(
                    onClick = { onIntent(EmiIntent.OpenAddDialog) },
                    shape = FinVaultShapes.input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinVaultDimensions.authPrimaryButtonHeight),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                    )
                    Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                    Text(
                        text = stringResource(R.string.emi_add_button),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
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
                        icon = FinVaultGlyphs.fileDoc,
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
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                        SectionHeader(stringResource(R.string.workbook_provides))
                        FinVaultCard {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(FinVaultSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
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
                        FinVaultCard {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(FinVaultSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
                            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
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
                            top = FinVaultSpacing.lg,
                            end = FinVaultSpacing.screen,
                            bottom = FinVaultSpacing.lg,
                        )
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.lg),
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
                topStart = FinVaultDimensions.navRadius,
                topEnd = FinVaultDimensions.navRadius,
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
        shape = FinVaultShapes.input,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
        ) {
            listOf(
                EmiSection.SCHEDULES to stringResource(R.string.emi_tab_schedules),
                EmiSection.DOCUMENTS to stringResource(R.string.emi_tab_documents, documentCount),
            ).forEach { entry ->
                val section = entry.first
                val label = entry.second
                val selected = section == selectedSection
                Surface(
                    shape = FinVaultShapes.compact,
                    color = if (selected) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinVaultDimensions.segmentedItemHeight)
                        .clip(FinVaultShapes.compact)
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
    FinVaultCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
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
                    shape = FinVaultShapes.badge,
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
                            horizontal = FinVaultSpacing.xs,
                            vertical = FinVaultSpacing.xxs,
                        ),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
            ) {
                Text(
                    text = stringResource(
                        R.string.emi_per_month,
                        CurrencyFormatter.format(plan.monthlyAmount, currencyPreferences),
                    ),
                    style = MaterialTheme.typography.titleLarge.tabular(),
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
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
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
                        style = MaterialTheme.typography.bodySmall.tabular(),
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

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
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
                        .height(FinVaultDimensions.progressHeight)
                        .clip(FinVaultShapes.badge),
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
                    Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                    Text(
                        text = pluralStringResource(
                            R.plurals.emi_remaining_label,
                            plan.remainingInstallments,
                            plan.remainingInstallments,
                            CurrencyFormatter.format(plan.remainingAmount, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.labelSmall.tabular(),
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
                            shape = FinVaultShapes.compact,
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(FinVaultSpacing.sm),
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
                                    Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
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
                shape = FinVaultShapes.compact,
                border = BorderStroke(
                    FinVaultDimensions.hairline,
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
                        shape = FinVaultShapes.compact,
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.emi_mark_paid_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(FinVaultDimensions.hairline))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.emi_edit_action),
                            modifier = Modifier.size(FinVaultDimensions.iconMd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.emi_delete_action),
                            modifier = Modifier.size(FinVaultDimensions.iconMd),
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
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Text(
                    text = stringResource(
                        if (isEditing) R.string.emi_edit_title else R.string.emi_add_title,
                    ),
                )
                state.validationErrorRes?.let { errorRes ->
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = onSelectSchedulePdf,
                    enabled = !state.isImportingSchedulePdf,
                    shape = FinVaultShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isImportingSchedulePdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(FinVaultDimensions.iconMd),
                            strokeWidth = FinVaultDimensions.hairline,
                        )
                        Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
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
                if (state.isSchedulePasswordPromptVisible) {
                    Text(
                        text = stringResource(R.string.emi_schedule_password_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    OutlinedSecureTextField(
                        state = schedulePasswordFieldState,
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.emi_schedule_password_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onIntent(EmiIntent.FieldChanged(EmiFormField.NAME, it)) },
                    label = { Text(stringResource(R.string.emi_name_label)) },
                    singleLine = true,
                    shape = FinVaultShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.emiType,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.EMI_TYPE, it))
                    },
                    label = { Text(stringResource(R.string.emi_type_label)) },
                    singleLine = true,
                    shape = FinVaultShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.lender,
                    onValueChange = { onIntent(EmiIntent.FieldChanged(EmiFormField.LENDER, it)) },
                    label = { Text(stringResource(R.string.emi_lender_label)) },
                    singleLine = true,
                    shape = FinVaultShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.totalLoanAmount,
                    onValueChange = {
                        onIntent(EmiIntent.FieldChanged(EmiFormField.TOTAL_LOAN_AMOUNT, it))
                    },
                    label = { Text(stringResource(R.string.emi_total_loan_amount_label)) },
                    singleLine = true,
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(FinVaultDimensions.iconMd),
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
                            shape = FinVaultShapes.compact,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(FinVaultSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(suggestionTextRes, suggestedCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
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
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = state.paidInstallments,
                        onValueChange = {
                            onIntent(EmiIntent.FieldChanged(EmiFormField.PAID_INSTALLMENTS, it))
                        },
                        label = { Text(stringResource(R.string.emi_paid_installments_label)) },
                        singleLine = true,
                        shape = FinVaultShapes.input,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.pendingInstallments.toString(),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.emi_pending_installments_label)) },
                        readOnly = true,
                        singleLine = true,
                        shape = FinVaultShapes.input,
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
                    shape = FinVaultShapes.input,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onIntent(EmiIntent.SaveRequested) },
                enabled = !state.isImportingSchedulePdf,
                shape = FinVaultShapes.compact,
            ) {
                Text(stringResource(R.string.emi_save_action))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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
                            start = FinVaultSpacing.lg,
                            top = FinVaultSpacing.md,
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
    FinVaultDateFormatter.formatDateTime(millis)

@Composable
private fun EmiMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun EmiPayoffPlannerCard(
    plans: List<EmiPlan>,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
) {
    var strategy by rememberSaveable { mutableStateOf(PayoffStrategy.AVALANCHE) }
    var extraInput by rememberSaveable { mutableStateOf("") }
    val extraAmount = extraInput.trim().toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO)
        ?: BigDecimal.ZERO
    val simulation = remember(plans, strategy, extraAmount) {
        EmiPayoffPlanner.simulate(
            plans = plans,
            strategy = strategy,
            extraMonthlyPayment = extraAmount,
        )
    } ?: return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        SectionHeader(stringResource(R.string.emi_planner_title))
        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                    FilterChip(
                        selected = strategy == PayoffStrategy.AVALANCHE,
                        onClick = { strategy = PayoffStrategy.AVALANCHE },
                        label = { Text(stringResource(R.string.emi_planner_avalanche)) },
                    )
                    FilterChip(
                        selected = strategy == PayoffStrategy.SNOWBALL,
                        onClick = { strategy = PayoffStrategy.SNOWBALL },
                        label = { Text(stringResource(R.string.emi_planner_snowball)) },
                    )
                }
                Text(
                    text = stringResource(
                        if (strategy == PayoffStrategy.AVALANCHE) {
                            R.string.emi_planner_avalanche_hint
                        } else {
                            R.string.emi_planner_snowball_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedTextField(
                    value = extraInput,
                    onValueChange = { input ->
                        extraInput = input.filter { it.isDigit() || it == '.' }
                    },
                    label = { Text(stringResource(R.string.emi_planner_extra_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = stringResource(
                        R.string.emi_planner_payoff_summary,
                        simulation.totalMonths,
                        CurrencyFormatter.format(simulation.totalInterestPaid, currencyPreferences),
                    ),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                )
                if (simulation.monthsSaved > 0 || simulation.interestSaved > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(
                            R.string.emi_planner_savings,
                            simulation.monthsSaved,
                            CurrencyFormatter.format(simulation.interestSaved, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                simulation.orderedPlans.forEachIndexed { index, item ->
                    Text(
                        text = stringResource(
                            R.string.emi_planner_order_item,
                            index + 1,
                            item.name,
                            item.payoffMonth,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun EmiScheduleSimulatorSheet(
    plan: EmiPlan,
    currencyPreferences: CurrencyPreferences,
    modifier: Modifier = Modifier,
) {
    val schedule = remember(plan) {
        EmiAmortizationCalculator.generateSchedule(plan)
    }
    var extraMonthlyInput by remember(plan.id) { mutableStateOf("") }
    var lumpSumInput by remember(plan.id) { mutableStateOf("") }

    val extraMonthly = extraMonthlyInput.toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO) ?: BigDecimal.ZERO
    val lumpSum = lumpSumInput.toBigDecimalOrNull()?.coerceAtLeast(BigDecimal.ZERO) ?: BigDecimal.ZERO

    val simulation = remember(plan, extraMonthly, lumpSum) {
        EmiAmortizationCalculator.simulatePrepayment(
            plan = plan,
            extraMonthlyAmount = extraMonthly,
            lumpSumAmount = lumpSum,
        )
    }
    val totalPrincipal = remember(schedule) {
        schedule.fold(BigDecimal.ZERO) { acc, row -> acc + row.principal }
    }
    val totalInterest = remember(schedule) {
        schedule.fold(BigDecimal.ZERO) { acc, row -> acc + row.interest }
    }
    val totalPayable = totalPrincipal.add(totalInterest)
    val principalRatio = if (totalPayable > BigDecimal.ZERO) {
        totalPrincipal.divide(totalPayable, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    } else {
        1f
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FinVaultSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                Text(
                    text = stringResource(R.string.emi_schedule_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                val sourceLabel = when {
                    plan.hasDocumentSchedule && plan.scheduleDocumentName.isNotBlank() ->
                        stringResource(R.string.emi_schedule_source_document, plan.scheduleDocumentName)
                    plan.hasDocumentSchedule ->
                        stringResource(R.string.emi_schedule_source_document_generic)
                    else ->
                        stringResource(R.string.emi_schedule_source_estimated)
                }
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plan.hasDocumentSchedule) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                )
            }
        }

        if (schedule.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.emi_schedule_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(vertical = FinVaultSpacing.lg),
                )
            }
        } else {
            item {
                FinVaultCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FinVaultSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.emi_schedule_principal_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = CurrencyFormatter.format(totalPrincipal, currencyPreferences, allowCompact = false),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.emi_schedule_total_interest_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = CurrencyFormatter.format(totalInterest, currencyPreferences, allowCompact = false),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(FinVaultShapes.badge)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (principalRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(principalRatio.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                            val interestRatio = (1f - principalRatio).coerceAtLeast(0f)
                            if (interestRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(interestRatio.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.error),
                                )
                            }
                        }
                    }
                }
            }

            item {
                FinVaultCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FinVaultSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.emi_sim_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (simulation.baselineMonthsRemaining == 0) {
                            Text(
                                text = stringResource(R.string.emi_sim_completed_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                            ) {
                                OutlinedTextField(
                                    value = extraMonthlyInput,
                                    onValueChange = { extraMonthlyInput = filterAmountInput(it) },
                                    label = { Text(stringResource(R.string.emi_sim_extra_monthly)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = lumpSumInput,
                                    onValueChange = { lumpSumInput = filterAmountInput(it) },
                                    label = { Text(stringResource(R.string.emi_sim_lump_sum)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = stringResource(
                                    R.string.emi_sim_remaining_months,
                                    simulation.baselineMonthsRemaining,
                                    simulation.simulatedMonthsRemaining,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.emi_sim_months_saved, simulation.monthsSaved),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.emi_sim_interest_saved,
                                        CurrencyFormatter.format(
                                            simulation.interestSaved,
                                            currencyPreferences,
                                            allowCompact = false,
                                        ),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.emi_schedule_table_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            items(schedule, key = { "amort_${it.number}" }) { installment ->
                ScheduleInstallmentRow(
                    installment = installment,
                    currencyPreferences = currencyPreferences,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }

            item {
                Box(modifier = Modifier.height(FinVaultSpacing.lg))
            }
        }
    }
}

@Composable
private fun ScheduleInstallmentRow(
    installment: AmortizationInstallment,
    currencyPreferences: CurrencyPreferences,
) {
    val background = if (installment.isPaid) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(vertical = FinVaultSpacing.sm, horizontal = FinVaultSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                Text(
                    text = "${stringResource(R.string.emi_schedule_col_month)}${installment.number}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (installment.isPaid) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    text = installment.dueDate.ifBlank { "-" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (installment.isPaid) {
                    Text(
                        text = stringResource(R.string.emi_schedule_row_paid),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Text(
                text = "${stringResource(R.string.emi_schedule_col_payment)} ${
                    CurrencyFormatter.format(installment.payment, currencyPreferences, allowCompact = false)
                }",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        ) {
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_principal),
                value = CurrencyFormatter.format(installment.principal, currencyPreferences, allowCompact = false),
                alignment = Alignment.Start,
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_interest),
                value = CurrencyFormatter.format(installment.interest, currencyPreferences, allowCompact = false),
                alignment = Alignment.CenterHorizontally,
                valueColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            ScheduleAmountCell(
                label = stringResource(R.string.emi_schedule_col_balance),
                value = CurrencyFormatter.format(
                    installment.remainingBalance,
                    currencyPreferences,
                    allowCompact = false,
                ),
                alignment = Alignment.End,
                valueColor = MaterialTheme.colorScheme.onSurface,
                bold = true,
                modifier = Modifier.weight(1.15f),
            )
        }
    }
}

@Composable
private fun ScheduleAmountCell(
    label: String,
    value: String,
    alignment: Alignment.Horizontal,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.tabular(),
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = valueColor,
            textAlign = when (alignment) {
                Alignment.End -> TextAlign.End
                Alignment.CenterHorizontally -> TextAlign.Center
                else -> TextAlign.Start
            },
            maxLines = 1,
        )
    }
}

private fun filterAmountInput(raw: String): String {
    var seenDot = false
    return buildString {
        raw.forEach { ch ->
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
