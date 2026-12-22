package com.example.spendwise.ui.emi

import com.example.spendwise.domain.emi.EmiPaidSuggestionSource
import com.example.spendwise.domain.emi.EmiPaymentInsights
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.EmiScheduleDocument
import com.example.spendwise.domain.emi.EmiScheduleInstallment
import java.math.BigDecimal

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
                ?.takeIf(com.example.spendwise.domain.emi.EmiScheduleCalculations::isValidDate)
            return documentDueDate ?: com.example.spendwise.domain.emi.EmiScheduleCalculations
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
