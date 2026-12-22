package com.example.spendwise.domain.preferences

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.Flow

enum class BudgetAlertLevel {
    NORMAL,
    WARNING_80,
    EXCEEDED_100,
}

data class BudgetStatus(
    val label: String,
    val spent: BigDecimal,
    val limit: BigDecimal,
    val progress: Float,
    val percentUsed: Int,
    val alertLevel: BudgetAlertLevel,
)

data class BudgetPreferences(
    val monthlyOverallBudget: BigDecimal? = null,
    val categoryBudgets: Map<String, BigDecimal> = emptyMap(),
    val cycleStartDay: Int = 1,
) {
    val normalizedCycleStartDay: Int
        get() = cycleStartDay.coerceIn(MIN_CYCLE_DAY, MAX_CYCLE_DAY)

    fun withOverallBudget(limit: BigDecimal?): BudgetPreferences =
        copy(monthlyOverallBudget = limit?.takeIf { it > BigDecimal.ZERO })

    fun withCycleStartDay(day: Int): BudgetPreferences =
        copy(cycleStartDay = day.coerceIn(MIN_CYCLE_DAY, MAX_CYCLE_DAY))

    fun withCategoryBudget(category: String, limit: BigDecimal?): BudgetPreferences {
        val trimmed = category.trim()
        if (trimmed.isEmpty()) return this
        val updated = categoryBudgets.toMutableMap()
        if (limit == null || limit <= BigDecimal.ZERO) {
            updated.remove(trimmed)
        } else {
            updated[trimmed] = limit
        }
        return copy(categoryBudgets = updated)
    }

    val hasAnyBudget: Boolean
        get() = (monthlyOverallBudget != null && monthlyOverallBudget > BigDecimal.ZERO) ||
            categoryBudgets.isNotEmpty()

    companion object {
        val DEFAULT = BudgetPreferences()
        const val MIN_CYCLE_DAY = 1
        const val MAX_CYCLE_DAY = 28

        fun evaluate(
            label: String,
            spent: BigDecimal,
            limit: BigDecimal,
        ): BudgetStatus {
            val safeSpent = spent.coerceAtLeast(BigDecimal.ZERO)
            val ratio = if (limit > BigDecimal.ZERO) {
                safeSpent.divide(limit, 4, RoundingMode.HALF_UP).toFloat()
            } else {
                0f
            }
            val percent = (ratio * 100f).toInt()
            val alertLevel = when {
                ratio >= 1f -> BudgetAlertLevel.EXCEEDED_100
                ratio >= 0.8f -> BudgetAlertLevel.WARNING_80
                else -> BudgetAlertLevel.NORMAL
            }
            return BudgetStatus(
                label = label,
                spent = safeSpent,
                limit = limit,
                progress = ratio.coerceIn(0f, 1f),
                percentUsed = percent,
                alertLevel = alertLevel,
            )
        }
    }
}

interface BudgetPreferenceRepository {
    val budgetPreferences: Flow<BudgetPreferences>
    suspend fun setBudgetPreferences(preferences: BudgetPreferences)
}
