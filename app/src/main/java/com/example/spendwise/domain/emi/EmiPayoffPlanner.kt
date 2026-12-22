package com.example.spendwise.domain.emi

import java.math.BigDecimal
import java.math.RoundingMode

enum class PayoffStrategy {
    SNOWBALL,
    AVALANCHE,
}

data class EmiPayoffPlanOrder(
    val planId: String,
    val name: String,
    val balance: BigDecimal,
    val annualRatePercent: BigDecimal,
    val monthlyPayment: BigDecimal,
    val payoffMonth: Int,
)

data class EmiPayoffSimulation(
    val strategy: PayoffStrategy,
    val extraMonthlyPayment: BigDecimal,
    val orderedPlans: List<EmiPayoffPlanOrder>,
    val totalMonths: Int,
    val totalInterestPaid: BigDecimal,
    val baselineMonths: Int,
    val baselineInterestPaid: BigDecimal,
    val monthsSaved: Int,
    val interestSaved: BigDecimal,
)

object EmiPayoffPlanner {
    private const val MAX_MONTHS = 600
    private val TWELVE = BigDecimal("12")
    private val HUNDRED = BigDecimal("100")

    fun simulate(
        plans: List<EmiPlan>,
        strategy: PayoffStrategy,
        extraMonthlyPayment: BigDecimal = BigDecimal.ZERO,
    ): EmiPayoffSimulation? {
        val active = plans.filter { plan ->
            !plan.isCompleted && (plan.currentOutstanding > BigDecimal.ZERO || plan.remainingAmount > BigDecimal.ZERO)
        }
        if (active.isEmpty()) return null

        val safeExtra = extraMonthlyPayment.coerceAtLeast(BigDecimal.ZERO)
        val baseline = runSimulation(active, strategy, BigDecimal.ZERO)
        val accelerated = if (safeExtra > BigDecimal.ZERO) {
            runSimulation(active, strategy, safeExtra)
        } else {
            baseline
        }

        return EmiPayoffSimulation(
            strategy = strategy,
            extraMonthlyPayment = safeExtra,
            orderedPlans = accelerated.orders,
            totalMonths = accelerated.totalMonths,
            totalInterestPaid = accelerated.totalInterest,
            baselineMonths = baseline.totalMonths,
            baselineInterestPaid = baseline.totalInterest,
            monthsSaved = (baseline.totalMonths - accelerated.totalMonths).coerceAtLeast(0),
            interestSaved = (baseline.totalInterest - accelerated.totalInterest).coerceAtLeast(BigDecimal.ZERO),
        )
    }

    private data class LoanTrack(
        val plan: EmiPlan,
        val initialBalance: BigDecimal,
        val annualRate: BigDecimal,
        val monthlyRate: BigDecimal,
        var balance: BigDecimal,
        var payoffMonth: Int = 0,
    )

    private data class SimResult(
        val orders: List<EmiPayoffPlanOrder>,
        val totalMonths: Int,
        val totalInterest: BigDecimal,
    )

    private fun runSimulation(
        plans: List<EmiPlan>,
        strategy: PayoffStrategy,
        extraMonthly: BigDecimal,
    ): SimResult {
        val tracks = plans.map { plan ->
            val startBalance = if (plan.currentOutstanding > BigDecimal.ZERO) {
                plan.currentOutstanding
            } else {
                plan.remainingAmount
            }
            val annualRate = resolveAnnualRate(plan)
            val monthlyRate = annualRate
                .divide(HUNDRED, 8, RoundingMode.HALF_UP)
                .divide(TWELVE, 8, RoundingMode.HALF_UP)
            LoanTrack(
                plan = plan,
                initialBalance = startBalance,
                annualRate = annualRate,
                monthlyRate = monthlyRate,
                balance = startBalance,
            )
        }

        val comparator = when (strategy) {
            PayoffStrategy.SNOWBALL -> compareBy<LoanTrack> { it.balance }.thenByDescending { it.annualRate }
            PayoffStrategy.AVALANCHE -> compareByDescending<LoanTrack> { it.annualRate }.thenBy { it.balance }
        }
        val priorityOrder = tracks.sortedWith(comparator)

        var month = 0
        var totalInterest = BigDecimal.ZERO

        while (month < MAX_MONTHS && tracks.any { it.balance > BigDecimal.ZERO }) {
            month += 1
            var rolledOverBudget = extraMonthly

            tracks.forEach { track ->
                if (track.balance <= BigDecimal.ZERO) {
                    rolledOverBudget += track.plan.monthlyAmount
                } else {
                    val interest = track.balance
                        .multiply(track.monthlyRate)
                        .setScale(2, RoundingMode.HALF_UP)
                    totalInterest += interest
                    track.balance += interest
                }
            }

            tracks.forEach { track ->
                if (track.balance > BigDecimal.ZERO) {
                    val minPayment = track.plan.monthlyAmount.coerceAtLeast(BigDecimal.ONE)
                    val payment = minPayment.min(track.balance)
                    track.balance -= payment
                    if (minPayment > payment) {
                        rolledOverBudget += (minPayment - payment)
                    }
                    if (track.balance <= BigDecimal.ZERO) {
                        track.balance = BigDecimal.ZERO
                        track.payoffMonth = month
                    }
                }
            }

            if (rolledOverBudget > BigDecimal.ZERO) {
                for (target in priorityOrder) {
                    if (rolledOverBudget <= BigDecimal.ZERO) break
                    if (target.balance <= BigDecimal.ZERO) continue
                    val applied = rolledOverBudget.min(target.balance)
                    target.balance -= applied
                    rolledOverBudget -= applied
                    if (target.balance <= BigDecimal.ZERO) {
                        target.balance = BigDecimal.ZERO
                        target.payoffMonth = month
                    }
                }
            }
        }

        val orders = priorityOrder.map { track ->
            EmiPayoffPlanOrder(
                planId = track.plan.id,
                name = track.plan.name,
                balance = track.initialBalance,
                annualRatePercent = track.annualRate,
                monthlyPayment = track.plan.monthlyAmount,
                payoffMonth = if (track.payoffMonth > 0) track.payoffMonth else month,
            )
        }
        return SimResult(
            orders = orders,
            totalMonths = month,
            totalInterest = totalInterest.setScale(2, RoundingMode.HALF_UP),
        )
    }

    private fun resolveAnnualRate(plan: EmiPlan): BigDecimal = when {
        plan.interestRatePerAnnum > BigDecimal.ZERO -> plan.interestRatePerAnnum
        plan.interestRatePerMonth > BigDecimal.ZERO -> plan.interestRatePerMonth.multiply(TWELVE)
        else -> BigDecimal.ZERO
    }
}
