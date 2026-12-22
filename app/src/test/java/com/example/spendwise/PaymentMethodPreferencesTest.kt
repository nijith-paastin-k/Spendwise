package com.example.spendwise

import com.example.spendwise.domain.preferences.PaymentMethodPreferences
import com.example.spendwise.domain.preferences.PaymentMethodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentMethodPreferencesTest {
    @Test
    fun defaultsHaveAllThreeMethodsEnabledAndUpiAsDefault() {
        val prefs = PaymentMethodPreferences.DEFAULT
        assertEquals(
            setOf(
                PaymentMethodType.CREDIT_CARD,
                PaymentMethodType.DEBIT_CARD,
                PaymentMethodType.UPI,
            ),
            prefs.enabledMethods,
        )
        assertEquals(PaymentMethodType.UPI, prefs.defaultMethod)
    }

    @Test
    fun disablingCurrentDefaultSwitchesDefaultToAnotherEnabledMethod() {
        val updated = PaymentMethodPreferences.DEFAULT.toggleMethod(PaymentMethodType.UPI)
        assertFalse(PaymentMethodType.UPI in updated.enabledMethods)
        assertEquals(PaymentMethodType.CREDIT_CARD, updated.defaultMethod)
    }

    @Test
    fun cannotDisableLastRemainingMethod() {
        val single = PaymentMethodPreferences(
            enabledMethods = setOf(PaymentMethodType.CREDIT_CARD),
            defaultMethod = PaymentMethodType.CREDIT_CARD,
        )
        val afterToggle = single.toggleMethod(PaymentMethodType.CREDIT_CARD)
        assertEquals(single, afterToggle)
    }

    @Test
    fun selectingDefaultAutomaticallyEnablesDisabledMethod() {
        val disabledDebit = PaymentMethodPreferences.DEFAULT.toggleMethod(PaymentMethodType.DEBIT_CARD)
        assertFalse(PaymentMethodType.DEBIT_CARD in disabledDebit.enabledMethods)

        val updated = disabledDebit.selectDefault(PaymentMethodType.DEBIT_CARD)
        assertTrue(PaymentMethodType.DEBIT_CARD in updated.enabledMethods)
        assertEquals(PaymentMethodType.DEBIT_CARD, updated.defaultMethod)
    }
}
