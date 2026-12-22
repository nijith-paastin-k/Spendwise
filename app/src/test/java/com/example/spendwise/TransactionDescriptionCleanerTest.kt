package com.example.spendwise

import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionCategorizer
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionDescriptionCleanerTest {
    @Test
    fun stripsWeekdaySerialNumberAndTrailingTypeWhilePreservingQuantity() {
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("Saturday 72 1 Tea Debit"))
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("Thursday 62 1 Tea Debit"))
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("Friday 65 1 Tea Debit"))
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("Wednesday 59 1 Tea Debit"))
        assertEquals("Jio Recharge", TransactionDescriptionCleaner.clean("Tuesday 54 Jio Recharge Debit"))
    }

    @Test
    fun handlesExplicitSerialPrefixesAndDelimiters() {
        assertEquals("Coffee", TransactionDescriptionCleaner.clean("S.No 14 Coffee Debit"))
        assertEquals("Milk", TransactionDescriptionCleaner.clean("Sl. No. 5 Milk"))
        assertEquals("Uber Ride", TransactionDescriptionCleaner.clean("Wed #8 Uber Ride Dr."))
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("72. 1 Tea"))
        assertEquals("Bus Ticket", TransactionDescriptionCleaner.clean("72 - Bus Ticket"))
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("72 1 Tea Debit"))
        assertEquals("Salary", TransactionDescriptionCleaner.clean("Monday 12. Salary Credit"))
    }

    @Test
    fun preservesNormalDescriptionsAndUnits() {
        assertEquals("1 Tea", TransactionDescriptionCleaner.clean("1 Tea"))
        assertEquals("2 Coffee", TransactionDescriptionCleaner.clean("2 Coffee"))
        assertEquals("100 ml Milk", TransactionDescriptionCleaner.clean("100 ml Milk"))
        assertEquals("12 Months Plan", TransactionDescriptionCleaner.clean("Monday 12 Months Plan Debit"))
        assertEquals("UPI-SWIGGY", TransactionDescriptionCleaner.clean("UPI-SWIGGY"))
        assertEquals("Debit", TransactionDescriptionCleaner.clean("Debit"))
        assertEquals("Monday", TransactionDescriptionCleaner.clean("Monday"))
    }

    @Test
    fun categorizesCleanedDescriptionsAccurately() {
        assertEquals(
            "Food & Drinks",
            TransactionCategorizer.categorize("Saturday 72 1 Tea Debit", ImportedTransactionType.DEBIT)
        )
        assertEquals(
            "Bills & Recharge",
            TransactionCategorizer.categorize("Tuesday 54 Jio Recharge Debit", ImportedTransactionType.DEBIT)
        )
        assertEquals(
            "EMI & Loans",
            TransactionCategorizer.categorize("Home EMI", ImportedTransactionType.DEBIT)
        )
        assertEquals(
            "Groceries",
            TransactionCategorizer.categorize("Milk and Vegetables", ImportedTransactionType.DEBIT)
        )
        assertEquals(
            "Salary",
            TransactionCategorizer.categorize("Salary Credit", ImportedTransactionType.CREDIT)
        )
    }

    @Test
    fun extractsQuantityAndNormalizedItemName() {
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("Tea", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("Saturday 72 1 Tea Debit")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("Tea", 2),
            TransactionDescriptionCleaner.extractQuantityAndName("2 Tea")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("Tea", 4),
            TransactionDescriptionCleaner.extractQuantityAndName("Tea * 4")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("Coffee", 3),
            TransactionDescriptionCleaner.extractQuantityAndName("3x Coffee")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("Taxi", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("1 Taxi")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("HDFC Jumbo Loan EMI", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("HDFC Jumbo Loan EMI")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("100 ml Milk", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("100 ml Milk")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("12 Months Plan", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("Monday 12 Months Plan Debit")
        )
        assertEquals(
            TransactionDescriptionCleaner.ParsedItem("2026 Rent", 1),
            TransactionDescriptionCleaner.extractQuantityAndName("2026 Rent")
        )
    }
}
