package com.example.spendwise.domain.workbook

import java.util.Locale
import kotlinx.coroutines.flow.Flow

enum class TrackedBillStatus {
    ACTIVE,
    PAID,
    SKIPPED,
    DISMISSED;

    companion object {
        fun fromStored(value: String?): TrackedBillStatus =
            entries.firstOrNull { it.name == value } ?: ACTIVE
    }
}

data class TrackedBillState(
    val merchantKey: String,
    val status: TrackedBillStatus,
    val lastUpdatedDate: String = "",
)

fun RecurringBill.billKey(): String =
    merchantName.trim().lowercase(Locale.ROOT)

interface TrackedBillsRepository {
    val states: Flow<Map<String, TrackedBillState>>
    suspend fun setStatus(merchantKey: String, status: TrackedBillStatus, date: String)
}
