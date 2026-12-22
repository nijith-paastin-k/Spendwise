package com.example.spendwise.domain.savings

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: BigDecimal,
    val savedAmount: BigDecimal = BigDecimal.ZERO,
    val targetDate: String = "",
) {
    val remainingAmount: BigDecimal
        get() = (targetAmount - savedAmount).coerceAtLeast(BigDecimal.ZERO)

    val progressFraction: Float
        get() = if (targetAmount > BigDecimal.ZERO) {
            savedAmount
                .coerceAtLeast(BigDecimal.ZERO)
                .divide(targetAmount, 4, RoundingMode.HALF_UP)
                .toFloat()
                .coerceIn(0f, 1f)
        } else {
            0f
        }

    val isCompleted: Boolean
        get() = targetAmount > BigDecimal.ZERO && savedAmount >= targetAmount

    fun suggestedMonthlyContribution(asOfDate: String): BigDecimal? {
        if (isCompleted || targetDate.length != 10) return null
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val start = parser.parse(asOfDate, ParsePosition(0)) ?: return null
        val target = parser.parse(targetDate, ParsePosition(0)) ?: return null
        val daysLeft = TimeUnit.MILLISECONDS.toDays(target.time - start.time)
        if (daysLeft <= 0L) return remainingAmount
        val monthsLeft = BigDecimal(daysLeft)
            .divide(BigDecimal("30.4375"), 2, RoundingMode.HALF_UP)
            .coerceAtLeast(BigDecimal.ONE)
        return remainingAmount.divide(monthsLeft, 2, RoundingMode.HALF_UP)
    }
}

interface SavingsGoalRepository {
    val goals: Flow<List<SavingsGoal>>
    suspend fun saveGoal(goal: SavingsGoal)
    suspend fun contribute(goalId: String, amount: BigDecimal)
    suspend fun deleteGoal(goalId: String)
}
