package com.example.finvault.domain.model

import com.example.finvault.presentation.utils.EmiPlan
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

data class EmiScheduleInstallment(
    val number: Int,
    val dueDate: String,
    val payment: BigDecimal? = null,
    val principal: BigDecimal? = null,
    val interest: BigDecimal? = null,
    val remainingBalance: BigDecimal? = null,
    val isPaid: Boolean? = null,
) {
    val hasFullBreakdown: Boolean
        get() = principal != null && interest != null
}

interface EmiRepository {
    val plans: Flow<List<EmiPlan>>
    suspend fun savePlan(plan: EmiPlan)
    suspend fun replaceAllPlans(plans: List<EmiPlan>)
    suspend fun deletePlan(id: String)
    suspend fun markInstallmentPaid(id: String)
}

data class EmiScheduleDocument(
    val id: String,
    val fileName: String,
    val addedAtMillis: Long,
)

enum class EmiPaidSuggestionSource {
    NONE,
    SCHEDULE_OUTSTANDING_MATCH,
    OUTSTANDING_FORMULA,
    SCHEDULE_DATE_MATCH,
    DUE_DATE_ESTIMATE,
}

data class EmiScheduleDetails(
    val name: String = "",
    val emiType: String = "",
    val totalLoanAmount: String = "",
    val currentOutstanding: String = "",
    val monthlyAmount: String = "",
    val interestRatePerMonth: String = "",
    val interestRatePerAnnum: String = "",
    val totalInstallments: String = "",
    val paidInstallments: String = "",
    val startedDate: String = "",
    val suggestedPaidInstallments: String = "",
    val suggestedPaidSource: EmiPaidSuggestionSource = EmiPaidSuggestionSource.NONE,
    val scheduleRowsDetected: Int = 0,
    val scheduleInstallments: List<EmiScheduleInstallment> = emptyList(),
)

data class ImportedEmiSchedule(
    val document: EmiScheduleDocument,
    val details: EmiScheduleDetails,
    val detailsRecognized: Boolean = true,
)

enum class EmiScheduleImportFailure(val defaultMessage: String) {
    FILE_UNAVAILABLE("FinVault could not access this PDF. Please select it again."),
    UNSUPPORTED_PDF("Unsupported PDF: repayment details could not be recognized."),
    PASSWORD_PROTECTED("This PDF is password-protected. Enter its password to unlock it."),
    TOO_LARGE("This PDF is larger than the 20 MB limit. Select a smaller file."),
}

class EmiScheduleImportException(
    val reason: EmiScheduleImportFailure,
    cause: Throwable? = null,
    message: String = reason.defaultMessage,
) : Exception(message, cause)

interface EmiScheduleDocumentRepository {
    val documents: Flow<List<EmiScheduleDocument>>
    suspend fun importSchedule(uri: String, password: String? = null): ImportedEmiSchedule
    suspend fun parseSavedDocument(document: EmiScheduleDocument): EmiScheduleDetails? = null
    fun documentContentUri(document: EmiScheduleDocument): String?
}
