package com.example.spendwise

import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NumberGroupingStyle
import com.example.spendwise.domain.preferences.SupportedCurrency
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyFormatterTest {
    @Test
    fun formatsInrWithIndianGroupingAndDecimalsByDefault() {
        val formatted = CurrencyFormatter.format(
            amount = BigDecimal("125450.75"),
            preferences = CurrencyPreferences.DEFAULT
        )
        assertEquals("₹1,25,450.75", formatted)
    }

    @Test
    fun formatsInternationalCurrenciesWithStandardGrouping() {
        assertEquals(
            "$125,450.75",
            CurrencyFormatter.format(
                amount = BigDecimal("125450.75"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.USD,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "€1,234,567.80",
            CurrencyFormatter.format(
                amount = BigDecimal("1234567.8"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.EUR,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "£999.00",
            CurrencyFormatter.format(
                amount = BigDecimal("999"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.GBP,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "AED 12,500.50",
            CurrencyFormatter.format(
                amount = BigDecimal("12500.5"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.AED,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "S$10,000.00",
            CurrencyFormatter.format(
                amount = BigDecimal("10000"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.SGD,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "CHF 1,250.50",
            CurrencyFormatter.format(
                amount = BigDecimal("1250.5"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.CHF,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "¥1,250.50",
            CurrencyFormatter.format(
                amount = BigDecimal("1250.5"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.JPY,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
        assertEquals(
            "ZiG 1,250.50",
            CurrencyFormatter.format(
                amount = BigDecimal("1250.5"),
                preferences = CurrencyPreferences(
                    currency = SupportedCurrency.ZWG,
                    groupingStyle = NumberGroupingStyle.INTERNATIONAL
                )
            )
        )
    }

    @Test
    fun hidesDecimalsWhenDisabled() {
        val prefs = CurrencyPreferences(
            currency = SupportedCurrency.INR,
            groupingStyle = NumberGroupingStyle.INDIAN,
            showDecimals = false
        )
        assertEquals("₹1,25,451", CurrencyFormatter.format(BigDecimal("125450.75"), prefs))
    }

    @Test
    fun formatsCompactSummariesWhenEnabledAndAllowed() {
        val indianPrefs = CurrencyPreferences(
            currency = SupportedCurrency.INR,
            groupingStyle = NumberGroupingStyle.INDIAN,
            compactSummaries = true
        )
        assertEquals(
            "₹1.25L",
            CurrencyFormatter.format(BigDecimal("125450.75"), indianPrefs, allowCompact = true)
        )
        assertEquals(
            "₹2.4Cr",
            CurrencyFormatter.format(BigDecimal("24000000"), indianPrefs, allowCompact = true)
        )
        assertEquals(
            "₹1,25,450.75",
            CurrencyFormatter.format(BigDecimal("125450.75"), indianPrefs, allowCompact = false)
        )

        val usdPrefs = CurrencyPreferences(
            currency = SupportedCurrency.USD,
            groupingStyle = NumberGroupingStyle.INTERNATIONAL,
            compactSummaries = true
        )
        assertEquals(
            "$1.25M",
            CurrencyFormatter.format(BigDecimal("1250000"), usdPrefs, allowCompact = true)
        )
        assertEquals(
            "$12.5K",
            CurrencyFormatter.format(BigDecimal("12500"), usdPrefs, allowCompact = true)
        )
    }

    @Test
    fun formatsSignedAmountsWithUnicodeMinusAndPlus() {
        val prefs = CurrencyPreferences.DEFAULT
        assertEquals("+₹25,000.00", CurrencyFormatter.formatSigned(BigDecimal("25000"), prefs))
        assertEquals("−₹8,859.00", CurrencyFormatter.formatSigned(BigDecimal("-8859"), prefs))
        assertEquals("₹0.00", CurrencyFormatter.formatSigned(BigDecimal.ZERO, prefs))
    }

    @Test
    fun worldCurrenciesHaveUniqueValidMetadata() {
        val codes = SupportedCurrency.entries.map { it.code }
        assertEquals(142, SupportedCurrency.entries.size)
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(SupportedCurrency.entries.all { it.code.matches(Regex("[A-Z]{3}")) })
        assertTrue(SupportedCurrency.entries.all { it.symbol.isNotBlank() && it.displayName.isNotBlank() && it.countries.isNotBlank() })
        assertEquals("\$U", SupportedCurrency.UYU.symbol)
        assertEquals("AED", SupportedCurrency.AED.pillLabel)
        assertEquals("CHF", SupportedCurrency.CHF.pillLabel)
        assertEquals("SAR SR", SupportedCurrency.SAR.pillLabel)
        assertEquals("INR ₹", SupportedCurrency.INR.pillLabel)
    }

    @Test
    fun searchMatchesCodeNameSymbolAndCountry() {
        assertEquals(SupportedCurrency.entries, SupportedCurrency.search("   "))
        assertTrue(SupportedCurrency.search("JPY").contains(SupportedCurrency.JPY))
        assertTrue(SupportedCurrency.search("dirham").contains(SupportedCurrency.AED))
        assertTrue(SupportedCurrency.search("dirham").contains(SupportedCurrency.MAD))
        assertTrue(SupportedCurrency.search("₹").contains(SupportedCurrency.INR))
        assertTrue(SupportedCurrency.search("Bulgaria").contains(SupportedCurrency.EUR))
        assertTrue(SupportedCurrency.search("Zimbabwe").contains(SupportedCurrency.ZWG))
        assertTrue(SupportedCurrency.search("Zimbabwe").contains(SupportedCurrency.USD))
        assertTrue(SupportedCurrency.search("Ivory Coast").contains(SupportedCurrency.XOF))
        assertTrue(SupportedCurrency.search("Türkiye").contains(SupportedCurrency.TRY))
        assertTrue(SupportedCurrency.search("Cape Verde").contains(SupportedCurrency.CVE))
        assertTrue(SupportedCurrency.search("zzzz-unknown").isEmpty())
    }

    @Test
    fun convertsAmountsUsingLiveExchangeRates() {
        val sampleRates = mapOf(
            "INR" to 1.0,
            "USD" to 0.010801,
            "JPY" to 1.751518,
            "KWD" to 0.003372,
        )
        val usdPrefs = CurrencyPreferences(
            currency = SupportedCurrency.USD,
            groupingStyle = NumberGroupingStyle.INTERNATIONAL,
            baseCurrency = SupportedCurrency.INR,
            convertAmounts = true,
            exchangeRates = sampleRates,
        )
        assertTrue(usdPrefs.isConversionActive)
        assertEquals(
            "$1,080.10",
            CurrencyFormatter.format(BigDecimal("100000"), usdPrefs)
        )
        assertEquals(
            "−$108.01",
            CurrencyFormatter.formatSigned(BigDecimal("-10000"), usdPrefs)
        )

        val jpyPrefs = usdPrefs.copy(
            currency = SupportedCurrency.JPY,
            showDecimals = false,
        )
        assertEquals(
            "¥1,752",
            CurrencyFormatter.format(BigDecimal("1000"), jpyPrefs)
        )

        val conversionOffPrefs = usdPrefs.copy(convertAmounts = false)
        assertEquals(
            "$100,000.00",
            CurrencyFormatter.format(BigDecimal("100000"), conversionOffPrefs)
        )

        val missingRatePrefs = usdPrefs.copy(currency = SupportedCurrency.KPW)
        assertTrue(missingRatePrefs.isMissingRate)
        assertEquals(
            "₩100,000.00",
            CurrencyFormatter.format(BigDecimal("100000"), missingRatePrefs)
        )

        assertEquals("0.003372", CurrencyFormatter.formatExchangeRate(0.003372))
        assertEquals("0.0108", CurrencyFormatter.formatExchangeRate(0.010801))
        assertEquals("1.752", CurrencyFormatter.formatExchangeRate(1.751518))
        assertEquals("198.98", CurrencyFormatter.formatExchangeRate(198.983798))
    }
}
