package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.screens.EmiEffect
import com.example.finvault.presentation.screens.EmiFormField
import com.example.finvault.presentation.screens.EmiIntent
import com.example.finvault.presentation.screens.EmiUiState

import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.domain.model.EmiPaidSuggestionSource
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.EmiScheduleDetails
import com.example.finvault.domain.model.EmiScheduleDocument
import com.example.finvault.domain.model.EmiScheduleDocumentRepository
import com.example.finvault.domain.model.EmiScheduleImportException
import com.example.finvault.domain.model.EmiScheduleImportFailure
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.usecase.EmiInterestRateConversion
import com.example.finvault.domain.model.EmiPaymentMatcher
import com.example.finvault.domain.model.EmiScheduleCalculations
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class EmiViewModel @Inject constructor(
    private val emiRepository: EmiRepository,
    private val scheduleDocumentRepository: EmiScheduleDocumentRepository,
    private val importedTransactionStore: ImportedTransactionStore,
    private val notificationMessageRepository: NotificationMessageRepository,
) : MviViewModel<EmiIntent, EmiUiState, EmiEffect>(EmiUiState()) {

    private val parsedDocumentCache = mutableMapOf<String, EmiScheduleDetails?>()
    private val attemptedBackfillPairs = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            combine(
                emiRepository.plans,
                importedTransactionStore.session,
            ) { plans, session ->
                plans to session.transactions
            }.collect { pair ->
                val rawPlans = pair.first
                val transactions = pair.second
                val syncedPlans = rawPlans.map { plan ->
                    val calculated = if (plan.paidInstallments == 0 && !plan.isCompleted && !plan.hasDocumentSchedule) {
                        EmiScheduleCalculations.estimateCompletedFromOutstanding(
                            totalLoanAmount = plan.totalLoanAmount,
                            currentOutstanding = plan.currentOutstanding,
                            monthlyAmount = plan.monthlyAmount,
                            monthlyInterestRatePercent = plan.interestRatePerMonth,
                            annualInterestRatePercent = plan.interestRatePerAnnum,
                            totalInstallments = plan.totalInstallments,
                        )
                    } else {
                        null
                    }
                    if (calculated != null && calculated > 0) {
                        val updated = plan.copy(
                            paidInstallments = calculated,
                            nextDueDate = plan.nextDueDateFor(calculated),
                        )
                        emiRepository.savePlan(updated)
                        updated
                    } else {
                        plan
                    }
                }.sortedWith(PLAN_SORT_ORDER)
                updateState { state ->
                    state.copy(
                        plans = syncedPlans,
                        paymentInsightsByPlanId = computeInsights(syncedPlans, transactions),
                        hasImportedStatement = transactions.isNotEmpty(),
                    )
                }
                backfillDocumentSchedulesIfNeeded(syncedPlans, uiState.value.scheduleDocuments)
            }
        }
        viewModelScope.launch {
            scheduleDocumentRepository.documents.collect { documents ->
                updateState { state -> state.copy(scheduleDocuments = documents) }
                backfillDocumentSchedulesIfNeeded(uiState.value.plans, documents)
            }
        }
    }

    private fun backfillDocumentSchedulesIfNeeded(
        plans: List<EmiPlan>,
        documents: List<EmiScheduleDocument>,
    ) {
        if (plans.isEmpty() || documents.isEmpty()) return
        val candidates = plans.filter { !it.hasDocumentSchedule }
        if (candidates.isEmpty()) return
        val pendingPairs = candidates.flatMap { plan ->
            documents.mapNotNull { document ->
                val pairKey = "${plan.id}:${document.id}"
                if (attemptedBackfillPairs.add(pairKey)) plan to document else null
            }
        }
        if (pendingPairs.isEmpty()) return
        viewModelScope.launch {
            val matchedByPlanId = mutableMapOf<String, Pair<EmiScheduleDocument, EmiScheduleDetails>>()
            for ([plan, document] in pendingPairs) {
                if (plan.id in matchedByPlanId) continue
                val details = if (parsedDocumentCache.containsKey(document.id)) {
                    parsedDocumentCache[document.id]
                } else {
                    scheduleDocumentRepository.parseSavedDocument(document).also { parsed ->
                        parsedDocumentCache[document.id] = parsed
                    }
                } ?: continue
                if (details.scheduleInstallments.isEmpty()) continue
                if (matchesPlan(plan, details)) {
                    matchedByPlanId[plan.id] = document to details
                }
            }
            matchedByPlanId.forEach { entry ->
                val plan = candidates.firstOrNull { it.id == entry.key } ?: return@forEach
                val document = entry.value.first
                val details = entry.value.second
                val updated = plan.copy(
                    scheduleInstallments = details.scheduleInstallments,
                    scheduleDocumentId = document.id,
                    scheduleDocumentName = document.fileName,
                    nextDueDate = details.scheduleInstallments
                        .firstOrNull { it.number == plan.paidInstallments + 1 }
                        ?.dueDate
                        ?.takeIf(EmiScheduleCalculations::isValidDate)
                        ?: plan.nextDueDate,
                )
                emiRepository.savePlan(updated)
            }
        }
    }

    private fun matchesPlan(plan: EmiPlan, details: EmiScheduleDetails): Boolean {
        val docLoan = parseAmount(details.totalLoanAmount)
        val docEmi = parseAmount(details.monthlyAmount)
        val docTotal = details.totalInstallments.trim().toIntOrNull()
            ?: details.scheduleInstallments.maxOfOrNull(EmiScheduleInstallment::number)
        val loanMatches = docLoan != null &&
            plan.totalLoanAmount > BigDecimal.ZERO &&
            docLoan.subtract(plan.totalLoanAmount).abs() <= MATCH_TOLERANCE
        val emiMatches = docEmi != null &&
            plan.monthlyAmount > BigDecimal.ZERO &&
            docEmi.subtract(plan.monthlyAmount).abs() <= MATCH_TOLERANCE
        val totalMatches = docTotal != null &&
            plan.totalInstallments > 0 &&
            docTotal == plan.totalInstallments
        val nameMatches = details.name.isNotBlank() &&
            plan.name.isNotBlank() &&
            (details.name.equals(plan.name, ignoreCase = true) ||
                plan.name.contains(details.name, ignoreCase = true) ||
                details.name.contains(plan.name, ignoreCase = true))
        return (loanMatches && emiMatches) ||
            (emiMatches && totalMatches) ||
            (loanMatches && totalMatches && nameMatches)
    }

    private fun computeInsights(
        plans: List<EmiPlan>,
        transactions: List<ImportedTransaction>,
    ) = plans.associate { plan ->
        plan.id to EmiPaymentMatcher.analyze(plan, transactions)
    }

    override fun onIntent(intent: EmiIntent) {
        when (intent) {
            is EmiIntent.SelectSection -> updateState { state ->
                state.copy(
                    selectedSection = intent.section,
                    documentErrorRes = null,
                )
            }

            is EmiIntent.OpenDocumentRequested -> {
                val uri = scheduleDocumentRepository.documentContentUri(intent.document)
                if (uri == null) {
                    AppToast.showError(messageRes = R.string.emi_schedule_document_missing)
                    updateState { state ->
                        state.copy(documentErrorRes = R.string.emi_schedule_document_missing)
                    }
                } else {
                    updateState { state -> state.copy(documentErrorRes = null) }
                    sendEffect(EmiEffect.OpenDocument(uri))
                }
            }

            is EmiIntent.DocumentOpenFailed -> {
                AppToast.showError(messageRes = intent.messageRes)
                updateState { state ->
                    state.copy(documentErrorRes = intent.messageRes)
                }
            }

            EmiIntent.OpenAddDialog -> updateState { state ->
                state.copy(
                    isDialogVisible = true,
                    isSchedulePasswordPromptVisible = false,
                    pendingScheduleUri = null,
                    schedulePasswordErrorRes = null,
                    scheduleImportMessageRes = null,
                    scheduleImportFileName = null,
                    scheduleImportErrorRes = null,
                    editingPlanId = null,
                    name = "",
                    emiType = "",
                    lender = "",
                    totalLoanAmount = "",
                    currentOutstanding = "",
                    monthlyAmount = "",
                    interestRatePerMonth = "",
                    interestRatePerAnnum = "",
                    totalInstallments = "",
                    paidInstallments = "0",
                    startedDate = "",
                    notes = "",
                    isPaidAutoCalculated = false,
                    suggestedPaidInstallments = "",
                    suggestedPaidSource = EmiPaidSuggestionSource.NONE,
                    validationErrorRes = null,
                    scheduleInstallments = emptyList(),
                    scheduleDocumentId = "",
                    scheduleDocumentName = "",
                )
            }

            is EmiIntent.OpenEditDialog -> updateState { state ->
                val insight = state.paymentInsightsByPlanId[intent.plan.id]
                val suggestionPair = when {
                    insight?.calculatedFromOutstanding != null &&
                        insight.calculatedFromOutstanding != intent.plan.paidInstallments ->
                        insight.calculatedFromOutstanding.toString() to
                            EmiPaidSuggestionSource.OUTSTANDING_FORMULA
                    else -> "" to EmiPaidSuggestionSource.NONE
                }
                val resolvedRates = EmiInterestRateConversion.resolvePair(
                    monthlyRate = intent.plan.interestRatePerMonth.stripTrailingZeros().toPlainString(),
                    annualRate = intent.plan.interestRatePerAnnum.stripTrailingZeros().toPlainString(),
                )
                state.copy(
                    isDialogVisible = true,
                    isSchedulePasswordPromptVisible = false,
                    pendingScheduleUri = null,
                    schedulePasswordErrorRes = null,
                    scheduleImportMessageRes = null,
                    scheduleImportFileName = null,
                    scheduleImportErrorRes = null,
                    editingPlanId = intent.plan.id,
                    name = intent.plan.name,
                    emiType = intent.plan.emiType,
                    lender = intent.plan.lender,
                    totalLoanAmount = intent.plan.totalLoanAmount.toPlainString(),
                    currentOutstanding = intent.plan.currentOutstanding.toPlainString(),
                    monthlyAmount = intent.plan.monthlyAmount.stripTrailingZeros().toPlainString(),
                    interestRatePerMonth = resolvedRates.first,
                    interestRatePerAnnum = resolvedRates.second,
                    totalInstallments = intent.plan.totalInstallments.toString(),
                    paidInstallments = intent.plan.paidInstallments.toString(),
                    startedDate = intent.plan.startedDate,
                    notes = intent.plan.notes,
                    isPaidAutoCalculated = false,
                    suggestedPaidInstallments = suggestionPair.first,
                    suggestedPaidSource = suggestionPair.second,
                    validationErrorRes = null,
                    scheduleInstallments = intent.plan.scheduleInstallments,
                    scheduleDocumentId = intent.plan.scheduleDocumentId,
                    scheduleDocumentName = intent.plan.scheduleDocumentName,
                )
            }

            EmiIntent.DismissDialog -> updateState { state ->
                state.copy(
                    isDialogVisible = false,
                    isSchedulePasswordPromptVisible = false,
                    pendingScheduleUri = null,
                    schedulePasswordErrorRes = null,
                    isPaidAutoCalculated = false,
                    suggestedPaidInstallments = "",
                    suggestedPaidSource = EmiPaidSuggestionSource.NONE,
                    validationErrorRes = null,
                    scheduleInstallments = emptyList(),
                    scheduleDocumentId = "",
                    scheduleDocumentName = "",
                )
            }

            is EmiIntent.FieldChanged -> updateState { state ->
                val clearedError = state.copy(validationErrorRes = null)
                val updated = when (intent.field) {
                    EmiFormField.NAME -> clearedError.copy(name = intent.value)
                    EmiFormField.EMI_TYPE -> clearedError.copy(emiType = intent.value)
                    EmiFormField.LENDER -> clearedError.copy(lender = intent.value)
                    EmiFormField.TOTAL_LOAN_AMOUNT -> clearedError.copy(totalLoanAmount = intent.value)
                    EmiFormField.CURRENT_OUTSTANDING -> clearedError.copy(currentOutstanding = intent.value)
                    EmiFormField.MONTHLY_AMOUNT -> clearedError.copy(monthlyAmount = intent.value)
                    EmiFormField.INTEREST_RATE_PER_MONTH ->
                        clearedError.copy(
                            interestRatePerMonth = intent.value,
                            interestRatePerAnnum = EmiInterestRateConversion.monthlyToAnnual(intent.value),
                        )
                    EmiFormField.INTEREST_RATE_PER_ANNUM ->
                        clearedError.copy(
                            interestRatePerAnnum = intent.value,
                            interestRatePerMonth = EmiInterestRateConversion.annualToMonthly(intent.value),
                        )
                    EmiFormField.TOTAL_INSTALLMENTS -> clearedError.copy(totalInstallments = intent.value)
                    EmiFormField.PAID_INSTALLMENTS -> clearedError.copy(paidInstallments = intent.value)
                    EmiFormField.STARTED_DATE -> clearedError.copy(startedDate = intent.value)
                    EmiFormField.NOTES -> clearedError.copy(notes = intent.value)
                }
                if (intent.field in SUGGESTION_TRIGGER_FIELDS) {
                    recomputeFormPaidSuggestion(
                        state = updated,
                        autoApply = intent.field != EmiFormField.PAID_INSTALLMENTS,
                    )
                } else {
                    updated
                }
            }

            EmiIntent.SaveRequested -> savePlan()

            is EmiIntent.RepaymentScheduleSelected -> importRepaymentSchedule(intent.uri)

            is EmiIntent.SchedulePasswordSubmitted -> {
                val uri = uiState.value.pendingScheduleUri
                if (uri.isNullOrBlank()) {
                    AppToast.showError(messageRes = R.string.emi_schedule_import_unavailable)
                    updateState { state ->
                        state.copy(
                            isSchedulePasswordPromptVisible = false,
                            schedulePasswordErrorRes = null,
                            scheduleImportErrorRes = R.string.emi_schedule_import_unavailable,
                        )
                    }
                } else {
                    importRepaymentSchedule(uri, intent.password)
                }
            }

            EmiIntent.SchedulePasswordCanceled -> updateState { state ->
                state.copy(
                    isSchedulePasswordPromptVisible = false,
                    pendingScheduleUri = null,
                    schedulePasswordErrorRes = null,
                )
            }

            is EmiIntent.DeleteRequested -> {
                val targetName = uiState.value.plans.firstOrNull { it.id == intent.id }?.name
                viewModelScope.launch {
                    emiRepository.deletePlan(intent.id)
                    AppToast.showSuccess(messageRes = R.string.emi_toast_deleted)
                    recordActivity(
                        title = "EMI deleted",
                        body = targetName?.let { "Removed $it from your EMI schedules." }
                            ?: "Removed an EMI plan.",
                    )
                    updateState { state ->
                        if (state.editingPlanId == intent.id) {
                            state.copy(
                                isDialogVisible = false,
                                isSchedulePasswordPromptVisible = false,
                                pendingScheduleUri = null,
                                schedulePasswordErrorRes = null,
                                editingPlanId = null,
                                validationErrorRes = null,
                            )
                        } else {
                            state
                        }
                    }
                }
            }

            EmiIntent.ApplySuggestedPaidRequested -> updateState { state ->
                val suggested = state.suggestedPaidInstallments.trim()
                if (suggested.isEmpty()) {
                    state
                } else {
                    state.copy(
                        paidInstallments = suggested,
                        isPaidAutoCalculated = false,
                        suggestedPaidInstallments = "",
                        suggestedPaidSource = EmiPaidSuggestionSource.NONE,
                        validationErrorRes = null,
                    )
                }
            }

            is EmiIntent.MarkPaidRequested -> {
                val targetName = uiState.value.plans.firstOrNull { it.id == intent.id }?.name
                viewModelScope.launch {
                    emiRepository.markInstallmentPaid(intent.id)
                    AppToast.showSuccess(messageRes = R.string.emi_toast_paid_updated)
                    recordActivity(
                        title = "EMI payment recorded",
                        body = targetName?.let { "Marked 1 installment paid for $it." }
                            ?: "Marked 1 installment paid.",
                    )
                }
            }

            is EmiIntent.SetPaidInstallmentsRequested -> {
                val target = uiState.value.plans.firstOrNull { it.id == intent.id } ?: return
                val clampedPaid = intent.paidCount.coerceIn(0, target.totalInstallments)
                val updated = target.copy(
                    paidInstallments = clampedPaid,
                    nextDueDate = target.nextDueDateFor(clampedPaid),
                )
                viewModelScope.launch {
                    emiRepository.savePlan(updated)
                    AppToast.showSuccess(messageRes = R.string.emi_toast_paid_updated)
                }
            }
        }
    }

    private fun savePlan() {
        val state = uiState.value
        val name = state.name.trim()
        val emiType = state.emiType.trim()
        val totalLoanAmount = parseAmount(state.totalLoanAmount)
        val currentOutstanding = parseAmount(state.currentOutstanding)
        val monthlyAmount = parseAmount(state.monthlyAmount)
        val interestRatePerMonth = parseAmount(state.interestRatePerMonth)
        val interestRatePerAnnum = parseAmount(state.interestRatePerAnnum)
        val total = state.totalInstallments.trim().toIntOrNull()
        val paid = state.paidInstallments.trim().ifEmpty { "0" }.toIntOrNull()
        val startedDate = state.startedDate.trim()

        val errorRes = when {
            name.isEmpty() -> R.string.emi_error_name_required
            emiType.isEmpty() -> R.string.emi_error_type_required
            totalLoanAmount == null || totalLoanAmount <= BigDecimal.ZERO ->
                R.string.emi_error_loan_amount_invalid
            currentOutstanding == null || currentOutstanding < BigDecimal.ZERO ->
                R.string.emi_error_outstanding_invalid
            monthlyAmount == null || monthlyAmount <= BigDecimal.ZERO ->
                R.string.emi_error_amount_invalid
            interestRatePerMonth == null || interestRatePerMonth < BigDecimal.ZERO ||
                interestRatePerAnnum == null || interestRatePerAnnum < BigDecimal.ZERO ->
                R.string.emi_error_interest_rate_invalid
            total == null || total <= 0 -> R.string.emi_error_total_invalid
            paid == null || paid < 0 || paid > total -> R.string.emi_error_paid_invalid
            !EmiScheduleCalculations.isValidDate(startedDate) ->
                R.string.emi_error_started_date_invalid
            else -> null
        }

        if (errorRes != null) {
            AppToast.showError(messageRes = errorRes)
            updateState { current -> current.copy(validationErrorRes = errorRes) }
            return
        }

        val documentNextDueDate = state.scheduleInstallments
            .firstOrNull { it.number == paid!! + 1 }
            ?.dueDate
            ?.takeIf(EmiScheduleCalculations::isValidDate)
        val plan = EmiPlan(
            id = state.editingPlanId ?: UUID.randomUUID().toString(),
            name = name,
            emiType = emiType,
            lender = state.lender.trim(),
            totalLoanAmount = totalLoanAmount!!,
            currentOutstanding = currentOutstanding!!,
            monthlyAmount = monthlyAmount!!,
            interestRatePerMonth = interestRatePerMonth!!,
            interestRatePerAnnum = interestRatePerAnnum!!,
            totalInstallments = total!!,
            paidInstallments = paid!!,
            startedDate = startedDate,
            nextDueDate = documentNextDueDate
                ?: EmiScheduleCalculations.dueDateForCompletedInstallments(startedDate, paid),
            notes = state.notes.trim(),
            scheduleInstallments = state.scheduleInstallments,
            scheduleDocumentId = state.scheduleDocumentId,
            scheduleDocumentName = state.scheduleDocumentName,
        )

        viewModelScope.launch {
            try {
                emiRepository.savePlan(plan)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                AppLog.e(TAG, "savePlan :: Failed saving EMI", exception)
                AppToast.showError(messageRes = R.string.emi_error_save_failed)
                updateState { current ->
                    current.copy(validationErrorRes = R.string.emi_error_save_failed)
                }
                return@launch
            }
            updateState { current ->
                current.copy(
                    isDialogVisible = false,
                    isSchedulePasswordPromptVisible = false,
                    pendingScheduleUri = null,
                    schedulePasswordErrorRes = null,
                    editingPlanId = null,
                    validationErrorRes = null,
                    scheduleInstallments = emptyList(),
                    scheduleDocumentId = "",
                    scheduleDocumentName = "",
                )
            }
            AppToast.showSuccess(messageRes = R.string.emi_toast_saved)
            try {
                recordActivity(
                    title = "EMI saved: ${plan.name}",
                    body = "${plan.paidInstallments} of ${plan.totalInstallments} installments completed.",
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                AppLog.e(TAG, "savePlan :: Failed recording EMI activity", exception)
            }
        }
    }

    private fun importRepaymentSchedule(uri: String, password: String? = null) {
        updateState { state ->
            state.copy(
                isImportingSchedulePdf = true,
                isSchedulePasswordPromptVisible = false,
                pendingScheduleUri = uri,
                schedulePasswordErrorRes = null,
                scheduleImportMessageRes = null,
                scheduleImportFileName = null,
                scheduleImportErrorRes = null,
            )
        }
        viewModelScope.launch {
            try {
                val imported = scheduleDocumentRepository.importSchedule(uri, password)
                val details = imported.details
                if (imported.detailsRecognized) {
                    AppToast.showSuccess(messageRes = R.string.emi_schedule_import_success)
                } else {
                    AppToast.showWarning(messageRes = R.string.emi_schedule_import_saved_unrecognized)
                }
                updateState { state ->
                    val resolvedRates = if (
                        details.interestRatePerMonth.isNotBlank() ||
                        details.interestRatePerAnnum.isNotBlank()
                    ) {
                        EmiInterestRateConversion.resolvePair(
                            monthlyRate = details.interestRatePerMonth,
                            annualRate = details.interestRatePerAnnum,
                        )
                    } else {
                        EmiInterestRateConversion.resolvePair(
                            monthlyRate = state.interestRatePerMonth,
                            annualRate = state.interestRatePerAnnum,
                        )
                    }
                    val autoApplyFromPdf = details.paidInstallments.isBlank() &&
                        details.suggestedPaidInstallments.isNotBlank() &&
                        details.suggestedPaidSource in AUTO_APPLY_PDF_SOURCES
                    val resolvedPaid = when {
                        details.paidInstallments.isNotBlank() -> details.paidInstallments
                        autoApplyFromPdf -> details.suggestedPaidInstallments
                        else -> state.paidInstallments
                    }
                    val resolvedSuggestedPaid = when {
                        details.paidInstallments.isNotBlank() || autoApplyFromPdf -> ""
                        else -> details.suggestedPaidInstallments
                    }
                    val resolvedSuggestedSource = when {
                        details.paidInstallments.isNotBlank() || autoApplyFromPdf ->
                            EmiPaidSuggestionSource.NONE
                        else -> details.suggestedPaidSource
                    }
                    val merged = state.copy(
                        isImportingSchedulePdf = false,
                        isSchedulePasswordPromptVisible = false,
                        pendingScheduleUri = null,
                        schedulePasswordErrorRes = null,
                        name = details.name.ifBlank { state.name },
                        emiType = details.emiType.ifBlank { state.emiType },
                        totalLoanAmount = details.totalLoanAmount.ifBlank { state.totalLoanAmount },
                        currentOutstanding = details.currentOutstanding.ifBlank {
                            state.currentOutstanding
                        },
                        monthlyAmount = details.monthlyAmount.ifBlank { state.monthlyAmount },
                        interestRatePerMonth = resolvedRates.first,
                        interestRatePerAnnum = resolvedRates.second,
                        totalInstallments = details.totalInstallments.ifBlank {
                            state.totalInstallments
                        },
                        paidInstallments = resolvedPaid,
                        startedDate = details.startedDate.ifBlank { state.startedDate },
                        isPaidAutoCalculated = autoApplyFromPdf,
                        suggestedPaidInstallments = resolvedSuggestedPaid,
                        suggestedPaidSource = resolvedSuggestedSource,
                        scheduleImportMessageRes = if (imported.detailsRecognized) {
                            R.string.emi_schedule_import_success
                        } else {
                            R.string.emi_schedule_import_saved_unrecognized
                        },
                        scheduleImportFileName = imported.document.fileName,
                        scheduleImportErrorRes = null,
                        validationErrorRes = null,
                        scheduleInstallments = details.scheduleInstallments.ifEmpty {
                            state.scheduleInstallments
                        },
                        scheduleDocumentId = if (details.scheduleInstallments.isNotEmpty()) {
                            imported.document.id
                        } else {
                            state.scheduleDocumentId
                        },
                        scheduleDocumentName = if (details.scheduleInstallments.isNotEmpty()) {
                            imported.document.fileName
                        } else {
                            state.scheduleDocumentName
                        },
                    )
                    if (
                        details.paidInstallments.isBlank() &&
                        !autoApplyFromPdf &&
                        details.currentOutstanding.isNotBlank()
                    ) {
                        recomputeFormPaidSuggestion(merged, autoApply = true)
                    } else {
                        merged
                    }
                }
            } catch (exception: EmiScheduleImportException) {
                AppLog.e(TAG, "importRepaymentSchedule :: Import failed (${exception.reason})", exception)
                val errorRes = when (exception.reason) {
                    EmiScheduleImportFailure.FILE_UNAVAILABLE ->
                        R.string.emi_schedule_import_unavailable
                    EmiScheduleImportFailure.UNSUPPORTED_PDF ->
                        R.string.emi_schedule_import_unsupported
                    EmiScheduleImportFailure.PASSWORD_PROTECTED -> null
                    EmiScheduleImportFailure.TOO_LARGE ->
                        R.string.emi_schedule_import_too_large
                }
                if (errorRes != null) {
                    AppToast.showError(
                        message = exception.message,
                        messageRes = errorRes,
                    )
                } else if (password != null) {
                    AppToast.showError(
                        messageRes = R.string.emi_schedule_password_incorrect,
                    )
                } else {
                    AppToast.showError(
                        messageRes = R.string.emi_schedule_password_required,
                    )
                }
                updateState { state ->
                    state.copy(
                        isImportingSchedulePdf = false,
                        isSchedulePasswordPromptVisible =
                            exception.reason == EmiScheduleImportFailure.PASSWORD_PROTECTED,
                        pendingScheduleUri = uri.takeIf {
                            exception.reason == EmiScheduleImportFailure.PASSWORD_PROTECTED
                        },
                        schedulePasswordErrorRes = if (
                            exception.reason == EmiScheduleImportFailure.PASSWORD_PROTECTED &&
                            password != null
                        ) {
                            R.string.emi_schedule_password_incorrect
                        } else {
                            null
                        },
                        scheduleImportErrorRes = errorRes,
                    )
                }
            } catch (exception: java.io.IOException) {
                AppLog.e(TAG, "importRepaymentSchedule :: IO failure", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.emi_schedule_import_unavailable,
                )
                updateState { state ->
                    state.copy(
                        isImportingSchedulePdf = false,
                        isSchedulePasswordPromptVisible = false,
                        pendingScheduleUri = null,
                        schedulePasswordErrorRes = null,
                        scheduleImportErrorRes = R.string.emi_schedule_import_unavailable,
                    )
                }
            }
        }
    }

    private fun recomputeFormPaidSuggestion(
        state: EmiUiState,
        autoApply: Boolean,
    ): EmiUiState {
        val totalLoan = parseAmount(state.totalLoanAmount)
        val outstanding = parseAmount(state.currentOutstanding)
        val monthly = parseAmount(state.monthlyAmount)
        val monthlyRate = parseAmount(state.interestRatePerMonth) ?: BigDecimal.ZERO
        val annualRate = parseAmount(state.interestRatePerAnnum) ?: BigDecimal.ZERO
        val totalInstallments = state.totalInstallments.trim().toIntOrNull() ?: 0
        val currentPaid = state.paidInstallments.trim().toIntOrNull()

        val calculated = if (
            totalLoan != null && outstanding != null && monthly != null && totalInstallments > 0
        ) {
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = totalLoan,
                currentOutstanding = outstanding,
                monthlyAmount = monthly,
                monthlyInterestRatePercent = monthlyRate,
                annualInterestRatePercent = annualRate,
                totalInstallments = totalInstallments,
            )
        } else {
            null
        }
        if (autoApply) {
            return when {
                calculated != null -> state.copy(
                    paidInstallments = calculated.toString(),
                    isPaidAutoCalculated = true,
                    suggestedPaidInstallments = "",
                    suggestedPaidSource = EmiPaidSuggestionSource.NONE,
                )
                state.suggestedPaidSource == EmiPaidSuggestionSource.OUTSTANDING_FORMULA -> state.copy(
                    isPaidAutoCalculated = false,
                    suggestedPaidInstallments = "",
                    suggestedPaidSource = EmiPaidSuggestionSource.NONE,
                )
                else -> state.copy(isPaidAutoCalculated = false)
            }
        }
        return when {
            calculated != null && calculated > 0 && calculated != currentPaid -> state.copy(
                isPaidAutoCalculated = false,
                suggestedPaidInstallments = calculated.toString(),
                suggestedPaidSource = EmiPaidSuggestionSource.OUTSTANDING_FORMULA,
            )
            state.suggestedPaidSource == EmiPaidSuggestionSource.OUTSTANDING_FORMULA -> state.copy(
                isPaidAutoCalculated = false,
                suggestedPaidInstallments = "",
                suggestedPaidSource = EmiPaidSuggestionSource.NONE,
            )
            else -> state.copy(isPaidAutoCalculated = false)
        }
    }

    private fun parseAmount(value: String): BigDecimal? =
        value.trim().replace(",", "").toBigDecimalOrNull()

    private suspend fun recordActivity(title: String, body: String) {
        notificationMessageRepository.addMessage(
            NotificationMessage(
                id = "emi_event_${UUID.randomUUID()}",
                title = title,
                body = body,
                category = NotificationCategory.SENT,
                timestampMillis = System.currentTimeMillis(),
            ),
        )
    }

    private companion object {
        val PLAN_SORT_ORDER = compareByDescending<EmiPlan> { it.totalLoanAmount }
            .thenByDescending { it.currentOutstanding }
            .thenBy { it.name.lowercase(Locale.ROOT) }
        val AUTO_APPLY_PDF_SOURCES = setOf(
            EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH,
            EmiPaidSuggestionSource.OUTSTANDING_FORMULA,
        )
        val SUGGESTION_TRIGGER_FIELDS = setOf(
            EmiFormField.TOTAL_LOAN_AMOUNT,
            EmiFormField.CURRENT_OUTSTANDING,
            EmiFormField.MONTHLY_AMOUNT,
            EmiFormField.INTEREST_RATE_PER_MONTH,
            EmiFormField.INTEREST_RATE_PER_ANNUM,
            EmiFormField.TOTAL_INSTALLMENTS,
            EmiFormField.PAID_INSTALLMENTS,
        )
        val MATCH_TOLERANCE = BigDecimal("1.00")
        const val TAG = "EMI VM"
    }
}
