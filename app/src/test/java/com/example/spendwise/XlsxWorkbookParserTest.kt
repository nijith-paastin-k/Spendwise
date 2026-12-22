package com.example.spendwise

import com.example.spendwise.data.workbook.XlsxWorkbookParser
import com.example.spendwise.data.workbook.WorkbookFormatException
import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class XlsxWorkbookParserTest {
    @Test
    fun parsesAllDatedCreditAndDebitRowsFromFirstWorksheet() {
        val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(sampleWorkbook()))

        assertEquals(2, parsed.size)
        assertEquals("Salary", parsed[0].description)
        assertEquals(BigDecimal("50000.00"), parsed[0].amount)
        assertEquals(ImportedTransactionType.CREDIT, parsed[0].type)
        assertEquals("Groceries", parsed[1].description)
        assertEquals(BigDecimal("125.50"), parsed[1].amount)
        assertEquals(ImportedTransactionType.DEBIT, parsed[1].type)
        assertEquals("2026-08-01", parsed[0].date)
    }

    @Test
    fun rejectsNonXlsxInput() {
        assertThrows(WorkbookFormatException::class.java) {
            XlsxWorkbookParser.parse(ByteArrayInputStream("not a workbook".toByteArray()))
        }
    }

    @Test
    fun prefersDateColumnOverDayAndExcludesSerialColumnAndCleansDescription() {
        val csv = """
            Day,S.No,Date,Description,Amount
            Saturday,72,2026-12-18,Saturday 72 1 Tea Debit,20.00
            Tuesday,54,2026-12-15,Tuesday 54 Jio Recharge Debit,329.00
        """.trimIndent()

        val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(csv.toByteArray()))

        assertEquals(2, parsed.size)
        assertEquals("2026-12-18", parsed[0].date)
        assertEquals("1 Tea", parsed[0].description)
        assertEquals(BigDecimal("20.00"), parsed[0].amount)
        assertEquals(ImportedTransactionType.DEBIT, parsed[0].type)

        assertEquals("2026-12-15", parsed[1].date)
        assertEquals("Jio Recharge", parsed[1].description)
        assertEquals(BigDecimal("329.00"), parsed[1].amount)
        assertEquals(ImportedTransactionType.DEBIT, parsed[1].type)
    }

    private fun sampleWorkbook(): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.addEntry(
                "xl/workbook.xml",
                """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Ledger" sheetId="1" r:id="rId1"/></sheets></workbook>"""
            )
            zip.addEntry(
                "xl/_rels/workbook.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml" Type="worksheet"/></Relationships>"""
            )
            zip.addEntry(
                "xl/worksheets/sheet1.xml",
                """
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1">
                          <c r="A1" t="inlineStr"><is><t>Date</t></is></c>
                          <c r="B1" t="inlineStr"><is><t>Description</t></is></c>
                          <c r="C1" t="inlineStr"><is><t>Credit</t></is></c>
                          <c r="D1" t="inlineStr"><is><t>Debit</t></is></c>
                        </row>
                        <row r="2">
                          <c r="A2" t="inlineStr"><is><t>01/08/2026</t></is></c>
                          <c r="B2" t="inlineStr"><is><t>Salary</t></is></c>
                          <c r="C2"><v>50000.00</v></c>
                          <c r="D2"><v></v></c>
                        </row>
                        <row r="3">
                          <c r="A3" t="inlineStr"><is><t>02/08/2026</t></is></c>
                          <c r="B3" t="inlineStr"><is><t>Groceries</t></is></c>
                          <c r="C3"><v></v></c>
                          <c r="D3"><v>125.50</v></c>
                        </row>
                      </sheetData>
                    </worksheet>
                """.trimIndent()
            )
        }
        return output.toByteArray()
    }

    private fun ZipOutputStream.addEntry(name: String, contents: String) {
        putNextEntry(ZipEntry(name))
        write(contents.toByteArray())
        closeEntry()
    }
}
