package com.example.spendwise.domain.workbook

import com.example.spendwise.domain.preferences.CategoryPreferences
import java.util.Locale

object TransactionCategorizer {
    @Volatile
    private var activePreferences: CategoryPreferences = CategoryPreferences.DEFAULT

    fun updatePreferences(preferences: CategoryPreferences) {
        activePreferences = preferences
    }
    private data class CategoryRule(
        val name: String,
        val regex: Regex,
    )

    @Suppress("SpellCheckingInspection")
    private val DEBIT_RULES = listOf(
        CategoryRule(
            name = "Food & Drinks",
            regex = wordRegex(
                "tea", "coffee", "chai", "snack", "snacks", "breakfast", "lunch", "dinner",
                "meal", "meals", "food", "hotel", "restaurant", "cafe", "bakery", "sweet",
                "sweets", "juice", "water", "milkshake", "biryani", "dosa", "idli", "vada",
                "pizza", "burger", "swiggy", "zomato", "kfc", "mcdonald", "mcdonalds",
                "dominos", "canteen", "tiffin", "soda", "parotta", "noodles"
            )
        ),
        CategoryRule(
            name = "Bills & Recharge",
            regex = wordRegex(
                "recharge", "jio", "airtel", "vi", "vodafone", "bsnl", "electricity",
                "eb", "power", "gas", "cylinder", "broadband", "wifi", "internet",
                "dth", "cable", "bill", "bills", "mobile", "postpaid", "prepaid", "utility"
            )
        ),
        CategoryRule(
            name = "Groceries",
            regex = wordRegex(
                "grocery", "groceries", "vegetable", "vegetables", "veg", "fruit", "fruits",
                "milk", "curd", "bread", "egg", "eggs", "rice", "oil", "sugar", "salt",
                "provision", "provisions", "mart", "supermarket", "dmart", "bigbasket",
                "blinkit", "zepto", "instamart", "kirana", "meat", "chicken", "fish"
            )
        ),
        CategoryRule(
            name = "Transport & Fuel",
            regex = wordRegex(
                "petrol", "diesel", "fuel", "auto", "cab", "taxi", "uber", "ola", "rapido",
                "bus", "train", "metro", "flight", "ticket", "tickets", "toll", "parking",
                "bike", "car", "travel", "irctc", "redbus", "fare", "transport"
            )
        ),
        CategoryRule(
            name = "EMI & Loans",
            regex = wordRegex(
                "emi", "loan", "loans", "installment", "installments", "repayment",
                "bajaj", "finserv", "finance"
            )
        ),
        CategoryRule(
            name = "Rent & Housing",
            regex = wordRegex(
                "rent", "pg", "hostel", "maintenance", "house", "flat", "apartment", "lease"
            )
        ),
        CategoryRule(
            name = "Shopping",
            regex = wordRegex(
                "amazon", "flipkart", "myntra", "ajio", "meesho", "shop", "shopping",
                "store", "mall", "clothes", "clothing", "dress", "shirt", "pant", "pants",
                "shoe", "shoes", "watch", "phone", "electronics", "gift", "salon", "barber"
            )
        ),
        CategoryRule(
            name = "Health & Medical",
            regex = wordRegex(
                "medical", "medicine", "medicines", "pharmacy", "apollo", "hospital",
                "clinic", "doctor", "lab", "test", "health", "dental", "tablet", "tablets",
                "gym", "fitness"
            )
        ),
        CategoryRule(
            name = "Entertainment",
            regex = wordRegex(
                "movie", "movies", "cinema", "bookmyshow", "netflix", "prime", "hotstar",
                "spotify", "youtube", "game", "games", "subscription", "party", "outing"
            )
        ),
        CategoryRule(
            name = "Transfers & Cash",
            regex = wordRegex(
                "upi", "transfer", "sent", "neft", "imps", "rtgs", "withdraw", "withdrawal",
                "atm", "cash", "friend", "family", "bank", "fee", "charge", "charges", "tax"
            )
        )
    )

    private val CREDIT_RULES = listOf(
        CategoryRule(
            name = "Salary",
            regex = wordRegex("salary", "payroll", "wages", "stipend")
        ),
        CategoryRule(
            name = "Refund & Cashback",
            regex = wordRegex("refund", "cashback", "reversal", "reimbursement", "reward")
        ),
        CategoryRule(
            name = "Interest & Dividend",
            regex = wordRegex("interest", "dividend", "bonus")
        ),
        CategoryRule(
            name = "Income",
            regex = wordRegex("income", "deposit", "received", "credit", "credited")
        )
    )

    fun categorize(
        transaction: ImportedTransaction,
        preferences: CategoryPreferences = activePreferences,
    ): String {
        val manual = transaction.categoryOverride?.trim()?.takeIf { it.isNotEmpty() }
        if (manual != null) return manual
        return categorize(transaction.description, transaction.type, preferences)
    }

    fun categorize(
        description: String,
        type: ImportedTransactionType,
        preferences: CategoryPreferences = activePreferences,
    ): String {
        val cleaned = TransactionDescriptionCleaner.clean(description)
        val normalized = cleaned.lowercase(Locale.ROOT)
        val overrideMatch = preferences.merchantRules
            .filter { it.type == type && it.keyword.isNotBlank() }
            .sortedByDescending { it.keyword.length }
            .firstOrNull { rule -> normalized.contains(rule.keyword.lowercase(Locale.ROOT)) }
        if (overrideMatch != null) {
            return overrideMatch.category
        }
        if (type == ImportedTransactionType.CREDIT) {
            return CREDIT_RULES.firstOrNull { it.regex.containsMatchIn(normalized) }?.name
                ?: "Income"
        }
        return DEBIT_RULES.firstOrNull { it.regex.containsMatchIn(normalized) }?.name
            ?: "Other"
    }

    private fun wordRegex(vararg keywords: String): Regex =
        Regex(
            keywords.joinToString(
                separator = "|",
                prefix = """\b(?:""",
                postfix = """)\b""",
            ),
            RegexOption.IGNORE_CASE,
        )
}
