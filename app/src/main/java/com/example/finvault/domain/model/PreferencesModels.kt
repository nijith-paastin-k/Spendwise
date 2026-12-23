package com.example.finvault.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlinx.coroutines.flow.Flow

enum class AppearanceMode {
    SYSTEM,
    LIGHT,
    DARK
}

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

enum class AppLockTimeout(val seconds: Int) {
    IMMEDIATE(0),
    ONE_MINUTE(60),
    FIVE_MINUTES(300);

    companion object {
        fun fromSeconds(seconds: Int): AppLockTimeout =
            entries.firstOrNull { it.seconds == seconds } ?: IMMEDIATE
    }
}

data class AppLockPreferences(
    val isEnabled: Boolean = false,
    val pinHash: String? = null,
    val useBiometric: Boolean = true,
    val autoLockTimeoutSeconds: Int = 0,
) {
    val isActive: Boolean
        get() = isEnabled && !pinHash.isNullOrBlank()

    val timeout: AppLockTimeout
        get() = AppLockTimeout.fromSeconds(autoLockTimeoutSeconds)

    fun shouldLockAfterBackground(
        backgroundedAtMillis: Long?,
        nowMillis: Long,
    ): Boolean {
        if (!isActive || backgroundedAtMillis == null) return false
        val elapsedMillis = (nowMillis - backgroundedAtMillis).coerceAtLeast(0L)
        return elapsedMillis >= autoLockTimeoutSeconds.coerceAtLeast(0) * 1000L
    }

    companion object {
        val DEFAULT = AppLockPreferences()
        const val LOCKOUT_MAX_ATTEMPTS = 5
        const val LOCKOUT_DURATION_SECONDS = 30
        private val PIN_REGEX = Regex("""^\d{4,6}$""")

        fun isValidPin(pin: String): Boolean = PIN_REGEX.matches(pin.trim())

        fun remainingLockoutSeconds(lockedUntilMillis: Long, nowMillis: Long): Int {
            val remainingMillis = lockedUntilMillis - nowMillis
            if (remainingMillis <= 0L) return 0
            return ((remainingMillis + 999L) / 1000L).toInt()
        }
    }
}

interface AppLockPreferenceRepository {
    val appLockPreferences: Flow<AppLockPreferences>
    suspend fun setAppLockPreferences(preferences: AppLockPreferences)
}

data class CategoryRuleOverride(
    val keyword: String,
    val category: String,
    val type: ImportedTransactionType,
)

data class CategoryPreferences(
    val customDebitCategories: List<String> = emptyList(),
    val customCreditCategories: List<String> = emptyList(),
    val merchantRules: List<CategoryRuleOverride> = emptyList(),
) {
    fun allDebitCategories(): List<String> =
        (DEFAULT_DEBIT_CATEGORIES + customDebitCategories).distinctBy { it.lowercase(Locale.ROOT) }

    fun allCreditCategories(): List<String> =
        (DEFAULT_CREDIT_CATEGORIES + customCreditCategories).distinctBy { it.lowercase(Locale.ROOT) }

    fun allCategoriesFor(type: ImportedTransactionType): List<String> =
        if (type == ImportedTransactionType.CREDIT) allCreditCategories() else allDebitCategories()

    fun addCustomCategory(name: String, type: ImportedTransactionType): CategoryPreferences {
        val cleaned = name.trim().replace(WHITESPACE_REGEX, " ")
        if (cleaned.isEmpty()) return this
        val existing = allCategoriesFor(type)
        if (existing.any { it.equals(cleaned, ignoreCase = true) }) return this
        return if (type == ImportedTransactionType.CREDIT) {
            copy(customCreditCategories = customCreditCategories + cleaned)
        } else {
            copy(customDebitCategories = customDebitCategories + cleaned)
        }
    }

    fun removeCustomCategory(name: String, type: ImportedTransactionType): CategoryPreferences =
        if (type == ImportedTransactionType.CREDIT) {
            copy(
                customCreditCategories = customCreditCategories.filterNot { it.equals(name, ignoreCase = true) },
                merchantRules = merchantRules.filterNot {
                    it.type == type && it.category.equals(name, ignoreCase = true)
                },
            )
        } else {
            copy(
                customDebitCategories = customDebitCategories.filterNot { it.equals(name, ignoreCase = true) },
                merchantRules = merchantRules.filterNot {
                    it.type == type && it.category.equals(name, ignoreCase = true)
                },
            )
        }

    fun addOrUpdateRule(
        keyword: String,
        category: String,
        type: ImportedTransactionType,
    ): CategoryPreferences {
        val cleanedKeyword = keyword.trim().replace(WHITESPACE_REGEX, " ")
        val cleanedCategory = category.trim()
        if (cleanedKeyword.isEmpty() || cleanedCategory.isEmpty()) return this
        val filtered = merchantRules.filterNot {
            it.type == type && it.keyword.equals(cleanedKeyword, ignoreCase = true)
        }
        return copy(
            merchantRules = listOf(
                CategoryRuleOverride(
                    keyword = cleanedKeyword,
                    category = cleanedCategory,
                    type = type,
                ),
            ) + filtered,
        )
    }

    fun removeRule(rule: CategoryRuleOverride): CategoryPreferences =
        copy(
            merchantRules = merchantRules.filterNot {
                it.type == rule.type && it.keyword.equals(rule.keyword, ignoreCase = true)
            },
        )

    companion object {
        val DEFAULT = CategoryPreferences()
        private val WHITESPACE_REGEX = Regex("\\s+")

        val DEFAULT_DEBIT_CATEGORIES = listOf(
            "Food & Drinks",
            "Bills & Recharge",
            "Groceries",
            "Transport & Fuel",
            "EMI & Loans",
            "Rent & Housing",
            "Shopping",
            "Health & Medical",
            "Entertainment",
            "Transfers & Cash",
            "Other",
        )

        val DEFAULT_CREDIT_CATEGORIES = listOf(
            "Salary",
            "Refund & Cashback",
            "Interest & Dividend",
            "Income",
        )
    }
}

interface CategoryPreferenceRepository {
    val categoryPreferences: Flow<CategoryPreferences>
    suspend fun setCategoryPreferences(preferences: CategoryPreferences)
}

enum class NotificationCategory(val shortCode: String) {
    INBOX(shortCode = "IN"),
    SENT(shortCode = "SE"),
    SPAM(shortCode = "SP"),
    TRASH(shortCode = "TR"),
    DRAFT(shortCode = "DR"),
    SCHEDULED(shortCode = "SC");

    companion object {
        fun fromStored(value: String?): NotificationCategory? =
            entries.firstOrNull { it.name == value }
    }
}

data class NotificationPreferences(
    val enabledCategories: Set<NotificationCategory> = DEFAULT_ENABLED,
) {
    fun toggle(category: NotificationCategory): NotificationPreferences {
        val updated = if (category in enabledCategories) {
            enabledCategories - category
        } else {
            enabledCategories + category
        }
        return copy(enabledCategories = updated)
    }

    companion object {
        val DEFAULT_ENABLED: Set<NotificationCategory> = setOf(
            NotificationCategory.INBOX,
            NotificationCategory.SENT,
            NotificationCategory.DRAFT,
            NotificationCategory.SCHEDULED,
        )
        val DEFAULT = NotificationPreferences()
    }
}

interface NotificationPreferenceRepository {
    val notificationPreferences: Flow<NotificationPreferences>
    suspend fun setNotificationPreferences(preferences: NotificationPreferences)
}

enum class PaymentMethodType(
    val shortCode: String,
    val badgeLabel: String,
) {
    CREDIT_CARD(shortCode = "CC", badgeLabel = "Credit"),
    DEBIT_CARD(shortCode = "DC", badgeLabel = "Debit"),
    UPI(shortCode = "UPI", badgeLabel = "UPI");

    companion object {
        fun fromStored(value: String?): PaymentMethodType? =
            entries.firstOrNull { it.name == value }
    }
}

data class PaymentMethodPreferences(
    val enabledMethods: Set<PaymentMethodType> = PaymentMethodType.entries.toSet(),
    val defaultMethod: PaymentMethodType = PaymentMethodType.UPI,
) {
    fun toggleMethod(method: PaymentMethodType): PaymentMethodPreferences {
        val updatedEnabled = if (method in enabledMethods) {
            if (enabledMethods.size <= 1) return this
            enabledMethods - method
        } else {
            enabledMethods + method
        }
        val updatedDefault = if (defaultMethod in updatedEnabled) {
            defaultMethod
        } else {
            PaymentMethodType.entries.first { it in updatedEnabled }
        }
        return copy(
            enabledMethods = updatedEnabled,
            defaultMethod = updatedDefault,
        )
    }

    fun selectDefault(method: PaymentMethodType): PaymentMethodPreferences = copy(
        enabledMethods = enabledMethods + method,
        defaultMethod = method,
    )

    companion object {
        val DEFAULT = PaymentMethodPreferences()
    }
}

interface PaymentMethodPreferenceRepository {
    val paymentMethodPreferences: Flow<PaymentMethodPreferences>
    suspend fun setPaymentMethodPreferences(preferences: PaymentMethodPreferences)
}
