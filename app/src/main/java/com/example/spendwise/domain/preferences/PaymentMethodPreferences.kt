package com.example.spendwise.domain.preferences

import kotlinx.coroutines.flow.Flow

enum class PaymentMethodType(
    val shortCode: String,
    val badgeLabel: String,
) {
    CREDIT_CARD(shortCode = "CC", badgeLabel = "Credit"),
    DEBIT_CARD(shortCode = "DC", badgeLabel = "Debit"),
    UPI(shortCode = "UPI", badgeLabel = "UPI");

    companion object {
        fun fromStored(value: String?): PaymentMethodType? =
            entries.firstOrNull { it.name == value }
    }
}

data class PaymentMethodPreferences(
    val enabledMethods: Set<PaymentMethodType> = PaymentMethodType.entries.toSet(),
    val defaultMethod: PaymentMethodType = PaymentMethodType.UPI,
) {
    fun toggleMethod(method: PaymentMethodType): PaymentMethodPreferences {
        val updatedEnabled = if (method in enabledMethods) {
            if (enabledMethods.size <= 1) return this
            enabledMethods - method
        } else {
            enabledMethods + method
        }
        val updatedDefault = if (defaultMethod in updatedEnabled) {
            defaultMethod
        } else {
            PaymentMethodType.entries.first { it in updatedEnabled }
        }
        return copy(
            enabledMethods = updatedEnabled,
            defaultMethod = updatedDefault,
        )
    }

    fun selectDefault(method: PaymentMethodType): PaymentMethodPreferences = copy(
        enabledMethods = enabledMethods + method,
        defaultMethod = method,
    )

    companion object {
        val DEFAULT = PaymentMethodPreferences()
    }
}

interface PaymentMethodPreferenceRepository {
    val paymentMethodPreferences: Flow<PaymentMethodPreferences>
    suspend fun setPaymentMethodPreferences(preferences: PaymentMethodPreferences)
}
