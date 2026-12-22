package com.example.spendwise

import com.example.spendwise.domain.export.SpendwiseDataExporter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionCategorizer
import com.example.spendwise.domain.workbook.TransactionMetadata
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6FeaturesTest {

    @Test
    fun parseAndFormatTagsTrimsAndDeduplicatesCaseInsensitively() {
        val parsed = TransactionMetadata.parseTags(" travel , Food , TRAVEL, , bills ")
        assertEquals(listOf("travel", "Food", "bills"), parsed)
        assertEquals("travel, Food, bills", TransactionMetadata.formatTags(parsed))
        assertTrue(TransactionMetadata.parseTags(" , , ").isEmpty())
    }

    @Test
    fun categorizerRespectsManualCategoryOverrideBeforeAutoRules() {
        val transaction = ImportedTransaction(
            id = "tx_1",
            date = "2026-12-10",
            description = "Swiggy Order",
            amount = BigDecimal("450.00"),
            type = ImportedTransactionType.DEBIT,
            categoryOverride = "Client Meetings",
        )
        assertEquals("Client Meetings", TransactionCategorizer.categorize(transaction))
        assertEquals(
            "Food & Drinks",
            TransactionCategorizer.categorize(transaction.copy(categoryOverride = null)),
        )
    }

    @Test
    fun csvExportIncludesNotesTagsPaymentMethodAndCategoryOverride() {
        val tx = ImportedTransaction(
            id = "tx_2",
            date = "2026-12-11",
            description = "Cafe Latte",
            amount = BigDecimal("220.00"),
            type = ImportedTransactionType.DEBIT,
            notes = "Team sync",
            tags = listOf("work", "coffee"),
            paymentMethod = "UPI",
            categoryOverride = "Office",
        )
        val csv = SpendwiseDataExporter.buildTransactionsCsv(listOf(tx), CurrencyPreferences.DEFAULT)
        val lines = csv.trim().lines()
        assertEquals("Date,Description,Category,Type,Amount,Currency,Notes,Tags,Payment Method", lines.first())
        assertTrue(lines[1].contains("Office"))
        assertTrue(lines[1].contains("Team sync"))
        assertTrue(lines[1].contains("work; coffee"))
        assertTrue(lines[1].contains("UPI"))
    }
}
