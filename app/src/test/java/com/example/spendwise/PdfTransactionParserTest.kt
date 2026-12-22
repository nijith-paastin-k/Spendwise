package com.example.spendwise

import com.example.spendwise.data.workbook.PdfTransactionParser
import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTransactionParserTest {
    @Test
    fun detectsPdfHeaderBytes() {
        assertTrue(PdfTransactionParser.isPdf("%PDF-1.7\n1 0 obj".toByteArray()))
        assertTrue(PdfTransactionParser.isPdf("\n%PDF-1.4\n".toByteArray()))
        assertFalse(PdfTransactionParser.isPdf("Date,Description,Amount\n".toByteArray()))
        assertFalse(PdfTransactionParser.isPdf(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14)))
    }

    @Test
    fun parsesStatementWithRunningBalanceAndMarkers() {
        val text = """
            Statement Period: 01/08/2026 to 31/08/2026
            Opening Balance 10,000.00
            01/08/2026 Salary Credit 50,000.00 CR 60,000.00
            02/08/2026 02/08/2026 UPI-SWIGGY 450.50 59,549.50
            03-08-2026 Cashback Refund 200.00 59,749.50
            04 Aug 2026 House Rent 15,000.00 DR 44,749.50
            Page 1 of 2
            Closing Balance 44,749.50
        """.trimIndent()

        val parsed = PdfTransactionParser.parseText(text)

        assertEquals(4, parsed.size)
        assertEquals("2026-08-01", parsed[0].date)
        assertEquals(BigDecimal("50000.00"), parsed[0].amount)
        assertEquals(ImportedTransactionType.CREDIT, parsed[0].type)

        assertEquals("2026-08-02", parsed[1].date)
        assertEquals("UPI-SWIGGY", parsed[1].description)
        assertEquals(BigDecimal("450.50"), parsed[1].amount)
        assertEquals(ImportedTransactionType.DEBIT, parsed[1].type)

        assertEquals("2026-08-03", parsed[2].date)
        assertEquals(BigDecimal("200.00"), parsed[2].amount)
        assertEquals(ImportedTransactionType.CREDIT, parsed[2].type)

        assertEquals("2026-08-04", parsed[3].date)
        assertEquals(BigDecimal("15000.00"), parsed[3].amount)
        assertEquals(ImportedTransactionType.DEBIT, parsed[3].type)
    }

    @Test
    fun parsesSingleAmountRowsWithCurrencySignsAndWrappedLines() {
        val text = """
            2026-08-05 Office Bonus +₹12,500.00
            06/08/2026 Electricity
            Board Bill Rs. 1,240.00
            07/08/26 Refund from Store 300.00
        """.trimIndent()

        val parsed = PdfTransactionParser.parseText(text)

        assertEquals(3, parsed.size)
        assertEquals(ImportedTransactionType.CREDIT, parsed[0].type)
        assertEquals(BigDecimal("12500.00"), parsed[0].amount)

        assertEquals("Electricity Board Bill", parsed[1].description)
        assertEquals(ImportedTransactionType.DEBIT, parsed[1].type)
        assertEquals(BigDecimal("1240.00"), parsed[1].amount)

        assertEquals(ImportedTransactionType.CREDIT, parsed[2].type)
        assertEquals(BigDecimal("300.00"), parsed[2].amount)
    }

    @Test
    fun cleansMergedWeekdaySerialNumberAndTypeFromPdfRows() {
        val text = """
            18 Dec 2026 Saturday 72 1 Tea Debit 20.00
            17 Dec 2026 Thursday 62 1 Tea Debit 20.00
            15 Dec 2026 Tuesday 54 Jio Recharge Debit 329.00
        """.trimIndent()

        val parsed = PdfTransactionParser.parseText(text)

        assertEquals(3, parsed.size)
        assertEquals("1 Tea", parsed[0].description)
        assertEquals(ImportedTransactionType.DEBIT, parsed[0].type)
        assertEquals(BigDecimal("20.00"), parsed[0].amount)

        assertEquals("1 Tea", parsed[1].description)
        assertEquals(ImportedTransactionType.DEBIT, parsed[1].type)

        assertEquals("Jio Recharge", parsed[2].description)
        assertEquals(ImportedTransactionType.DEBIT, parsed[2].type)
        assertEquals(BigDecimal("329.00"), parsed[2].amount)
    }
}
