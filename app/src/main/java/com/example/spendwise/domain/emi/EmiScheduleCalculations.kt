package com.example.spendwise.domain.emi

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object EmiScheduleCalculations {
    fun isValidDate(value: String): Boolean = parseDate(value) != null

    fun dueDateForCompletedInstallments(firstDueDate: String, completed: Int): String {
        val firstDate = parseDate(firstDueDate) ?: return ""
        val start = utcCalendar().apply { time = firstDate }
        val dayOfMonth = start.get(Calendar.DAY_OF_MONTH)
        val dueDate = utcCalendar().apply {
            set(start.get(Calendar.YEAR), start.get(Calendar.MONTH), 1)
            add(Calendar.MONTH, completed.coerceAtLeast(0))
            set(Calendar.DAY_OF_MONTH, minOf(dayOfMonth, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        return formatDate(dueDate.time)
    }

    fun todayIsoDate(): String = formatDate(Date())

    fun estimateDueInstallments(
        firstDueDate: String,
        totalInstallments: Int,
        asOfDate: String = todayIsoDate(),
    ): Int {
        if (totalInstallments <= 0 || !isValidDate(firstDueDate) || !isValidDate(asOfDate)) {
            return 0
        }
        var count = 0
        for (index in 0 until totalInstallments) {
            val dueDate = dueDateForCompletedInstallments(firstDueDate, index)
            if (dueDate.isNotEmpty() && dueDate <= asOfDate) {
                count++
            } else {
                break
            }
        }
        return count
    }

    fun estimateCompletedFromOutstanding(
        totalLoanAmount: BigDecimal,
        currentOutstanding: BigDecimal,
        monthlyAmount: BigDecimal,
        monthlyInterestRatePercent: BigDecimal,
        annualInterestRatePercent: BigDecimal,
        totalInstallments: Int,
    ): Int? {
        if (totalInstallments <= 0 ||
            totalLoanAmount <= BigDecimal.ZERO ||
            monthlyAmount <= BigDecimal.ZERO ||
            currentOutstanding < BigDecimal.ZERO ||
            currentOutstanding > totalLoanAmount
        ) {
            return null
        }
        if (currentOutstanding.compareTo(BigDecimal.ZERO) == 0) {
            return totalInstallments
        }
        if (currentOutstanding.compareTo(totalLoanAmount) == 0) {
            return 0
        }

        val primaryRate = when {
            monthlyInterestRatePercent > BigDecimal.ZERO ->
                monthlyInterestRatePercent.divide(ONE_HUNDRED, RATE_SCALE, RoundingMode.HALF_UP)
            annualInterestRatePercent > BigDecimal.ZERO ->
                annualInterestRatePercent.divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
            else -> BigDecimal.ZERO
        }
        val monthlyRate = if (
            primaryRate > BigDecimal.ZERO &&
            monthlyAmount <= totalLoanAmount.multiply(primaryRate) &&
            annualInterestRatePercent > BigDecimal.ZERO
        ) {
            val annualDerivedRate = annualInterestRatePercent
                .divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
            if (monthlyAmount > totalLoanAmount.multiply(annualDerivedRate)) {
                annualDerivedRate
            } else {
                primaryRate
            }
        } else {
            primaryRate
        }

        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            val principalRepaid = totalLoanAmount.subtract(currentOutstanding)
            return principalRepaid
                .divide(monthlyAmount, 0, RoundingMode.HALF_UP)
                .toInt()
                .coerceIn(0, totalInstallments)
        }

        val firstMonthInterest = totalLoanAmount.multiply(monthlyRate)
        if (monthlyAmount <= firstMonthInterest) {
            return null
        }

        var balance = totalLoanAmount
        var bestMonth = 0
        var bestDiff = balance.subtract(currentOutstanding).abs()
        for (month in 1..totalInstallments) {
            val interest = balance.multiply(monthlyRate).setScale(BALANCE_SCALE, RoundingMode.HALF_UP)
            val principalPaid = monthlyAmount.subtract(interest)
            balance = balance.subtract(principalPaid).coerceAtLeast(BigDecimal.ZERO)
            val diff = balance.subtract(currentOutstanding).abs()
            if (diff < bestDiff) {
                bestDiff = diff
                bestMonth = month
            }
            if (balance.compareTo(BigDecimal.ZERO) == 0) {
                break
            }
        }
        return if (bestDiff <= monthlyAmount) bestMonth else null
    }

    fun firstDateFromMonthYear(value: String): String {
        val parts = value.split('/')
        if (parts.size != 2) return ""
        val month = parts[0].toIntOrNull() ?: return ""
        val year = parts[1].toIntOrNull() ?: return ""
        if (parts[0].length != 2 || parts[1].length != 4 || month !in 1..12 || year <= 0) {
            return ""
        }
        return "%04d-%02d-01".format(Locale.ROOT, year, month)
    }

    private fun parseDate(value: String): Date? {
        if (!DATE_PATTERN_REGEX.matches(value)) return null
        val parser = SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }
    }

    private fun formatDate(date: Date): String =
        SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(date)

    private fun utcCalendar(): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
            isLenient = false
        }

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private val DATE_PATTERN_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")
    private val ONE_HUNDRED = BigDecimal("100")
    private val ANNUAL_PERCENT_DIVISOR = BigDecimal("1200")
    private const val RATE_SCALE = 10
    private const val BALANCE_SCALE = 6
}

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
