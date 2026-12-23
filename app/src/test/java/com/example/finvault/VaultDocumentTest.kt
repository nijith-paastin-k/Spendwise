package com.example.finvault

import com.example.finvault.domain.model.VaultDocumentFormatter
import com.example.finvault.domain.model.VaultDocumentType
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultDocumentTest {

    @Test
    fun aadhaarMasksFirstEightDigitsAndGroupsByFour() {
        assertEquals(
            "XXXX XXXX 9012",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.AADHAAR, "1234 5678 9012", revealed = false),
        )
        assertEquals(
            "1234 5678 9012",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.AADHAAR, "123456789012", revealed = true),
        )
    }

    @Test
    fun panMasksFirstFiveCharacters() {
        assertEquals(
            "XXXXX1234F",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.PAN, "abcde1234f", revealed = false),
        )
        assertEquals(
            "ABCDE1234F",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.PAN, "abcde1234f", revealed = true),
        )
    }

    @Test
    fun creditAndDebitCardsMaskAllExceptLastFourDigits() {
        assertEquals(
            "•••• •••• •••• 0366",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.CREDIT_CARD, "4532 0151 1283 0366", revealed = false),
        )
        assertEquals(
            "4532 0151 1283 0366",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DEBIT_CARD, "4532015112830366", revealed = true),
        )
    }

    @Test
    fun vehicleRcStaysUppercasedAndReadable() {
        assertEquals(
            "TN 01 AB 1234",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.VEHICLE_RC, "tn 01 ab 1234", revealed = false),
        )
    }

    @Test
    fun drivingLicenceMasksPrefixKeepingLastFourChars() {
        assertEquals(
            "••-•• •••• 5678",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DRIVING_LICENCE, "tn-01 2026 5678", revealed = false),
        )
        assertEquals(
            "TN-01 2026 5678",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DRIVING_LICENCE, "tn-01 2026 5678", revealed = true),
        )
    }

    @Test
    fun bankAccountMasksAllExceptLastFourCharacters() {
        assertEquals(
            "••••••••••6789",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "5010 0123 4567 89", revealed = false),
        )
        assertEquals(
            "50100123456789",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "5010 0123 4567 89", revealed = true),
        )
        assertEquals(
            "1234",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "1234", revealed = false),
        )
    }

    @Test
    fun customerIdMasksPrefixKeepingLastThreeCharacters() {
        assertEquals(
            "•••••789",
            VaultDocumentFormatter.formatCustomerId("ab123789", revealed = false),
        )
        assertEquals(
            "AB123789",
            VaultDocumentFormatter.formatCustomerId("ab123789", revealed = true),
        )
        assertEquals(
            "",
            VaultDocumentFormatter.formatCustomerId("   ", revealed = false),
        )
    }
}
