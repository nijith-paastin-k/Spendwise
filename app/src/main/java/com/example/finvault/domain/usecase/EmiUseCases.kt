package com.example.finvault.domain.usecase

import java.math.BigDecimal
import java.math.RoundingMode

object EmiInterestRateConversion {
    fun monthlyToAnnual(monthlyRate: String): String =
        monthlyRate.trim().toBigDecimalOrNull()
            ?.multiply(MONTHS_PER_YEAR)
            ?.stripTrailingZeros()
            ?.toPlainString()
            .orEmpty()

    fun annualToMonthly(annualRate: String): String =
        annualRate.trim().toBigDecimalOrNull()
            ?.divide(MONTHS_PER_YEAR, RATE_SCALE, RoundingMode.HALF_UP)
            ?.stripTrailingZeros()
            ?.toPlainString()
            .orEmpty()

    fun resolvePair(monthlyRate: String, annualRate: String): Pair<String, String> {
        val trimmedMonthly = monthlyRate.trim()
        val trimmedAnnual = annualRate.trim()
        val monthlyValue = trimmedMonthly.toBigDecimalOrNull()
        val annualValue = trimmedAnnual.toBigDecimalOrNull()
        val resolvedMonthly = when {
            monthlyValue != null && monthlyValue > BigDecimal.ZERO -> trimmedMonthly
            annualValue != null && annualValue > BigDecimal.ZERO -> annualToMonthly(trimmedAnnual)
            else -> trimmedMonthly.ifBlank { annualToMonthly(trimmedAnnual) }
        }
        val resolvedAnnual = when {
            annualValue != null && annualValue > BigDecimal.ZERO -> trimmedAnnual
            monthlyValue != null && monthlyValue > BigDecimal.ZERO -> monthlyToAnnual(trimmedMonthly)
            else -> trimmedAnnual.ifBlank { monthlyToAnnual(trimmedMonthly) }
        }
        return resolvedMonthly to resolvedAnnual
    }

    fun formatDisplayRate(rate: BigDecimal): String =
        rate.setScale(DISPLAY_RATE_SCALE, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()

    private val MONTHS_PER_YEAR = BigDecimal("12")

    private const val RATE_SCALE = 10
    private const val DISPLAY_RATE_SCALE = 2
}
