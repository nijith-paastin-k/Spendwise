package com.example.spendwise.domain.emi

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

data class EmiPlan(
    val id: String,
    val name: String,
    val lender: String,
    val monthlyAmount: BigDecimal,
    val totalInstallments: Int,
    val paidInstallments: Int,
    val nextDueDate: String,
    val notes: String,
    val emiType: String = "",
    val totalLoanAmount: BigDecimal = BigDecimal.ZERO,
    val currentOutstanding: BigDecimal = BigDecimal.ZERO,
    val interestRatePerMonth: BigDecimal = BigDecimal.ZERO,
    val interestRatePerAnnum: BigDecimal = BigDecimal.ZERO,
    val startedDate: String = "",
    val scheduleInstallments: List<EmiScheduleInstallment> = emptyList(),
    val scheduleDocumentId: String = "",
    val scheduleDocumentName: String = "",
) {
    val hasDocumentSchedule: Boolean
        get() = scheduleInstallments.isNotEmpty()

    val remainingInstallments: Int
        get() = (totalInstallments - paidInstallments).coerceAtLeast(0)

    val remainingAmount: BigDecimal
        get() {
            if (remainingInstallments == 0) return BigDecimal.ZERO
            if (scheduleInstallments.isNotEmpty()) {
                val unpaidRows = scheduleInstallments.filter { it.number > paidInstallments }
                if (unpaidRows.size == remainingInstallments && unpaidRows.all { it.payment != null }) {
                    return unpaidRows.fold(BigDecimal.ZERO) { acc, row ->
                        acc.add(row.payment ?: BigDecimal.ZERO)
                    }
                }
            }
            return monthlyAmount.multiply(BigDecimal(remainingInstallments))
        }

    val progress: Float
        get() = if (totalInstallments > 0) {
            (paidInstallments.toFloat() / totalInstallments.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isCompleted: Boolean
        get() = totalInstallments in 1..paidInstallments

    fun nextDueDateFor(completedInstallments: Int): String {
        val nextRowDate = scheduleInstallments
            .firstOrNull { it.number == completedInstallments + 1 }
            ?.dueDate
            ?.takeIf(EmiScheduleCalculations::isValidDate)
        if (nextRowDate != null) return nextRowDate
        return EmiScheduleCalculations.dueDateForCompletedInstallments(
            startedDate,
            completedInstallments,
        ).ifBlank {
            EmiScheduleCalculations.dueDateForCompletedInstallments(
                nextDueDate,
                (completedInstallments - paidInstallments).coerceAtLeast(0),
            )
        }
    }
}

interface EmiRepository {
    val plans: Flow<List<EmiPlan>>
    suspend fun savePlan(plan: EmiPlan)
    suspend fun replaceAllPlans(plans: List<EmiPlan>)
    suspend fun deletePlan(id: String)
    suspend fun markInstallmentPaid(id: String)
}
