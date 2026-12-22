package com.example.spendwise.domain.preferences

import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.util.Locale
import kotlinx.coroutines.flow.Flow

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
