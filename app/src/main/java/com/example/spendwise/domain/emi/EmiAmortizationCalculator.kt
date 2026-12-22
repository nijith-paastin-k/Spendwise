package com.example.spendwise.domain.emi

import java.math.BigDecimal
import java.math.RoundingMode

data class AmortizationInstallment(
    val number: Int,
    val dueDate: String,
    val payment: BigDecimal,
    val principal: BigDecimal,
    val interest: BigDecimal,
    val remainingBalance: BigDecimal,
    val isPaid: Boolean,
)

data class PrepaymentSimulationResult(
    val baselineMonthsRemaining: Int,
    val simulatedMonthsRemaining: Int,
    val monthsSaved: Int,
    val baselineInterestRemaining: BigDecimal,
    val simulatedInterestRemaining: BigDecimal,
    val interestSaved: BigDecimal,
)

object EmiAmortizationCalculator {
    fun generateSchedule(plan: EmiPlan): List<AmortizationInstallment> {
        if (plan.scheduleInstallments.isNotEmpty()) {
            return plan.scheduleInstallments
                .sortedBy(EmiScheduleInstallment::number)
                .map { row ->
                    val principalValue = row.principal ?: BigDecimal.ZERO
                    val interestValue = row.interest ?: BigDecimal.ZERO
                    val paymentValue = row.payment
                        ?: if (row.principal != null || row.interest != null) {
                            principalValue.add(interestValue)
                        } else {
                            plan.monthlyAmount
                        }
                    val balanceValue = row.remainingBalance ?: BigDecimal.ZERO
                    AmortizationInstallment(
                        number = row.number,
                        dueDate = row.dueDate,
                        payment = paymentValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        principal = principalValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        interest = interestValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        remainingBalance = balanceValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        isPaid = row.number <= plan.paidInstallments,
                    )
                }
        }

        val totalMonths = plan.totalInstallments
        val emi = plan.monthlyAmount
        if (totalMonths <= 0 || emi <= BigDecimal.ZERO) return emptyList()

        val monthlyRate = resolveMonthlyRate(plan)
        var balance = if (plan.totalLoanAmount > BigDecimal.ZERO) {
            plan.totalLoanAmount
        } else {
            estimatePrincipalFromEmi(emi, monthlyRate, totalMonths)
        }
        val firstDueDate = resolveFirstDueDate(plan)

        return buildList(totalMonths) {
            for (month in 1..totalMonths) {
                val interest = if (monthlyRate > BigDecimal.ZERO) {
                    balance.multiply(monthlyRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                } else {
                    BigDecimal.ZERO
                }
                val rawPrincipal = emi.subtract(interest).coerceAtLeast(BigDecimal.ZERO)
                val principal = if (month == totalMonths || rawPrincipal >= balance) {
                    balance
                } else {
                    rawPrincipal
                }
                val actualPayment = principal.add(interest)
                balance = balance.subtract(principal).coerceAtLeast(BigDecimal.ZERO)
                val dueDate = if (firstDueDate.isNotBlank()) {
                    EmiScheduleCalculations.dueDateForCompletedInstallments(firstDueDate, month - 1)
                } else {
                    ""
                }
                add(
                    AmortizationInstallment(
                        number = month,
                        dueDate = dueDate,
                        payment = actualPayment.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        principal = principal.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        interest = interest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        remainingBalance = balance.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        isPaid = month <= plan.paidInstallments,
                    ),
                )
                if (balance.compareTo(BigDecimal.ZERO) == 0 && month < totalMonths) {
                    break
                }
            }
        }
    }

    fun simulatePrepayment(
        plan: EmiPlan,
        extraMonthlyAmount: BigDecimal,
        lumpSumAmount: BigDecimal,
    ): PrepaymentSimulationResult {
        val schedule = generateSchedule(plan)
        val remainingInstallments = schedule.filterNot { it.isPaid }
        val baselineMonths = remainingInstallments.size
        val baselineInterest = remainingInstallments.fold(BigDecimal.ZERO) { acc, row ->
            acc.add(row.interest)
        }
        if (baselineMonths == 0) {
            return PrepaymentSimulationResult(
                baselineMonthsRemaining = 0,
                simulatedMonthsRemaining = 0,
                monthsSaved = 0,
                baselineInterestRemaining = BigDecimal.ZERO,
                simulatedInterestRemaining = BigDecimal.ZERO,
                interestSaved = BigDecimal.ZERO,
            )
        }

        val safeExtra = extraMonthlyAmount.coerceAtLeast(BigDecimal.ZERO)
        val safeLump = lumpSumAmount.coerceAtLeast(BigDecimal.ZERO)
        val monthlyRate = resolveMonthlyRate(plan)
        val lastPaidRow = schedule.lastOrNull { it.isPaid }
        val firstUnpaidRow = remainingInstallments.firstOrNull()
        val startingBalance = when {
            plan.hasDocumentSchedule && lastPaidRow != null && lastPaidRow.remainingBalance > BigDecimal.ZERO ->
                lastPaidRow.remainingBalance
            plan.hasDocumentSchedule && firstUnpaidRow != null &&
                (firstUnpaidRow.remainingBalance > BigDecimal.ZERO || firstUnpaidRow.principal > BigDecimal.ZERO) ->
                firstUnpaidRow.remainingBalance.add(firstUnpaidRow.principal)
            plan.currentOutstanding > BigDecimal.ZERO -> plan.currentOutstanding
            plan.paidInstallments in 1 until schedule.size -> schedule[plan.paidInstallments - 1].remainingBalance
            else -> schedule.firstOrNull()?.let { it.remainingBalance.add(it.principal) } ?: BigDecimal.ZERO
        }

        var balance = startingBalance.subtract(safeLump).coerceAtLeast(BigDecimal.ZERO)
        var simulatedMonths = 0
        var simulatedInterest = BigDecimal.ZERO
        val baseMonthlyPayment = firstUnpaidRow?.payment?.takeIf { plan.hasDocumentSchedule && it > BigDecimal.ZERO }
            ?: plan.monthlyAmount
        val monthlyBudget = baseMonthlyPayment.add(safeExtra)
        val maxIterations = baselineMonths * 2 + 12

        while (balance > MIN_BALANCE_THRESHOLD && simulatedMonths < maxIterations) {
            val interest = if (monthlyRate > BigDecimal.ZERO) {
                balance.multiply(monthlyRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            val principalAvailable = monthlyBudget.subtract(interest)
            if (principalAvailable <= BigDecimal.ZERO) {
                break
            }
            val principalPaid = if (principalAvailable >= balance) balance else principalAvailable
            balance = balance.subtract(principalPaid).coerceAtLeast(BigDecimal.ZERO)
            simulatedInterest = simulatedInterest.add(interest)
            simulatedMonths++
        }

        val monthsSaved = (baselineMonths - simulatedMonths).coerceAtLeast(0)
        val interestSaved = baselineInterest.subtract(simulatedInterest).coerceAtLeast(BigDecimal.ZERO)
        return PrepaymentSimulationResult(
            baselineMonthsRemaining = baselineMonths,
            simulatedMonthsRemaining = simulatedMonths,
            monthsSaved = monthsSaved,
            baselineInterestRemaining = baselineInterest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
            simulatedInterestRemaining = simulatedInterest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
            interestSaved = interestSaved.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
        )
    }

    internal fun resolveMonthlyRate(plan: EmiPlan): BigDecimal = when {
        plan.interestRatePerMonth > BigDecimal.ZERO ->
            plan.interestRatePerMonth.divide(ONE_HUNDRED, RATE_SCALE, RoundingMode.HALF_UP)
        plan.interestRatePerAnnum > BigDecimal.ZERO ->
            plan.interestRatePerAnnum.divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
        else -> BigDecimal.ZERO
    }

    private fun estimatePrincipalFromEmi(
        emi: BigDecimal,
        monthlyRate: BigDecimal,
        months: Int,
    ): BigDecimal {
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            return emi.multiply(BigDecimal(months)).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        }
        val onePlusR = BigDecimal.ONE.add(monthlyRate)
        val factor = onePlusR.pow(months)
        val numerator = factor.subtract(BigDecimal.ONE)
        val denominator = monthlyRate.multiply(factor)
        return if (denominator > BigDecimal.ZERO) {
            emi.multiply(numerator).divide(denominator, MONEY_SCALE, RoundingMode.HALF_UP)
        } else {
            emi.multiply(BigDecimal(months)).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        }
    }

    private fun resolveFirstDueDate(plan: EmiPlan): String = when {
        EmiScheduleCalculations.isValidDate(plan.startedDate) -> plan.startedDate
        EmiScheduleCalculations.isValidDate(plan.nextDueDate) -> plan.nextDueDate
        else -> ""
    }

    private val ONE_HUNDRED = BigDecimal("100")
    private val ANNUAL_PERCENT_DIVISOR = BigDecimal("1200")
    private val MIN_BALANCE_THRESHOLD = BigDecimal("0.01")
    private const val RATE_SCALE = 10
    private const val MONEY_SCALE = 2
}
