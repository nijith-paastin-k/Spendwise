package com.example.finvault

import com.example.finvault.presentation.utils.CountryDialCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountryDialCodeTest {

    @Test
    fun defaultCountryIsIndia() {
        assertEquals("IN", CountryDialCodes.DEFAULT.isoCode)
        assertEquals("+91", CountryDialCodes.DEFAULT.dialCode)
        assertEquals("🇮🇳", CountryDialCodes.DEFAULT.flagEmoji)
    }

    @Test
    fun splitStoredNumberDetectsCountryAndLocalDigits() {
        val [india, localIn] = CountryDialCodes.splitStoredNumber("+919876543210")
        assertEquals("IN", india.isoCode)
        assertEquals("9876543210", localIn)

        val [uae, localAe] = CountryDialCodes.splitStoredNumber("+971501234567")
        assertEquals("AE", uae.isoCode)
        assertEquals("501234567", localAe)

        val [fallback, raw] = CountryDialCodes.splitStoredNumber("9632580741000")
        assertEquals("IN", fallback.isoCode)
        assertEquals("9632580741000", raw)
    }

    @Test
    fun formatFullNumberHandlesLocalAndPrefixedInput() {
        val india = CountryDialCodes.DEFAULT
        assertEquals("+919876543210", CountryDialCodes.formatFullNumber(india, "98765 43210"))
        assertEquals("+447700900123", CountryDialCodes.formatFullNumber(india, "+44 7700 900123"))
        assertEquals("", CountryDialCodes.formatFullNumber(india, "   "))
    }

    @Test
    fun matchesMobileNumberSupportsLegacyAndInternationalFormats() {
        assertTrue(CountryDialCodes.matchesMobileNumber("+919876543210", "+919876543210"))
        assertTrue(CountryDialCodes.matchesMobileNumber("9632580741000", "+919632580741000"))
        assertTrue(CountryDialCodes.matchesMobileNumber("+919632580741000", "9632580741000"))
        assertFalse(CountryDialCodes.matchesMobileNumber("+919876543210", "+449876543210"))
        assertFalse(CountryDialCodes.matchesMobileNumber("+919876543210", "+911234567890"))
    }

    @Test
    fun allCountriesHaveValidDigitLimits() {
        assertTrue(CountryDialCodes.ALL.all { it.minDigits in 1..it.maxDigits && it.maxDigits <= 15 })
        val india = CountryDialCodes.ALL.first { it.isoCode == "IN" }
        assertEquals(10, india.minDigits)
        assertEquals(10, india.maxDigits)
        val singapore = CountryDialCodes.ALL.first { it.isoCode == "SG" }
        assertEquals(8, singapore.minDigits)
        assertEquals(8, singapore.maxDigits)
        val germany = CountryDialCodes.ALL.first { it.isoCode == "DE" }
        assertEquals(10, germany.minDigits)
        assertEquals(11, germany.maxDigits)
    }

    @Test
    fun sanitizeLocalDigitsStripsNonDigitsAndClampsToMaxDigits() {
        val india = CountryDialCodes.ALL.first { it.isoCode == "IN" }
        val singapore = CountryDialCodes.ALL.first { it.isoCode == "SG" }
        val germany = CountryDialCodes.ALL.first { it.isoCode == "DE" }

        assertEquals("9876543210", CountryDialCodes.sanitizeLocalDigits(india, "98a765-4321099"))
        assertEquals("98765432", CountryDialCodes.sanitizeLocalDigits(singapore, "9876543210"))
        assertEquals("12345678901", CountryDialCodes.sanitizeLocalDigits(germany, "+12 345 678 9012"))
    }

    @Test
    fun isValidLocalNumberRespectsExactRangeAndInternationalPrefix() {
        val india = CountryDialCodes.ALL.first { it.isoCode == "IN" }
        val singapore = CountryDialCodes.ALL.first { it.isoCode == "SG" }
        val germany = CountryDialCodes.ALL.first { it.isoCode == "DE" }

        assertTrue(CountryDialCodes.isValidLocalNumber(india, "9876543210"))
        assertFalse(CountryDialCodes.isValidLocalNumber(india, "987654321"))
        assertFalse(CountryDialCodes.isValidLocalNumber(india, "98765432100"))

        assertTrue(CountryDialCodes.isValidLocalNumber(singapore, "81234567"))
        assertFalse(CountryDialCodes.isValidLocalNumber(singapore, "8123456"))

        assertTrue(CountryDialCodes.isValidLocalNumber(germany, "1512345678"))
        assertTrue(CountryDialCodes.isValidLocalNumber(germany, "15123456789"))
        assertFalse(CountryDialCodes.isValidLocalNumber(germany, "151234567"))
        assertFalse(CountryDialCodes.isValidLocalNumber(germany, "151234567890"))

        assertTrue(CountryDialCodes.isValidLocalNumber(india, "+6581234567"))
        assertFalse(CountryDialCodes.isValidLocalNumber(india, "+658123456"))
    }
}
