package com.example.finvault

import com.example.finvault.presentation.utils.XlsxWorkbookParser
import com.example.finvault.presentation.utils.WorkbookFormatException
import com.example.finvault.domain.model.ImportedTransactionType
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
    fun rejectsCorruptZipArchiveInsteadOfFallingBackToCsv() {
        val fakeZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04) +
            "Date,Description,Amount\n2026-08-01,Tea,20\n".toByteArray()

        assertThrows(WorkbookFormatException::class.java) {
            XlsxWorkbookParser.parse(ByteArrayInputStream(fakeZip))
        }
    }

    @Test
    fun parsesUtf16CsvWithoutCorruptingDescriptionsOrDates() {
        val csv = "Date,Description,Amount\n2026-12-25,மளிகை,53\n"
        val inputs = listOf(
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + csv.toByteArray(Charsets.UTF_16LE),
            byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + csv.toByteArray(Charsets.UTF_16BE),
            csv.toByteArray(Charsets.UTF_16LE)
        )

        inputs.forEach { bytes ->
            val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(bytes))

            assertEquals(1, parsed.size)
            assertEquals("மளிகை", parsed[0].description)
            assertEquals(BigDecimal("53"), parsed[0].amount)
            assertEquals("2026-12-25", parsed[0].date)
        }
    }

    @Test
    fun rejectsMalformedCsvEncodingInsteadOfImportingReplacementCharacters() {
        val malformedCsv = "Date,Description,Amount\n".toByteArray() +
            byteArrayOf(0xC3.toByte(), 0x28.toByte())

        assertThrows(WorkbookFormatException::class.java) {
            XlsxWorkbookParser.parse(ByteArrayInputStream(malformedCsv))
        }
    }

    @Test
    fun parsesWorkbookUsingSharedStrings() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.addEntry(
                "xl/workbook.xml",
                """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Monthly Expenses" sheetId="1" r:id="rId1"/></sheets></workbook>"""
            )
            zip.addEntry(
                "xl/_rels/workbook.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml" Type="worksheet"/></Relationships>"""
            )
            zip.addEntry(
                "xl/sharedStrings.xml",
                """
                    <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <si><t>Date</t></si>
                      <si><t>Description</t></si>
                      <si><t>Amount</t></si>
                      <si><t>2026-08-01</t></si>
                      <si><t>1 Tea</t></si>
                    </sst>
                """.trimIndent()
            )
            zip.addEntry(
                "xl/worksheets/sheet1.xml",
                """
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1">
                          <c r="A1" t="s"><v>0</v></c>
                          <c r="B1" t="s"><v>1</v></c>
                          <c r="C1" t="s"><v>2</v></c>
                        </row>
                        <row r="2">
                          <c r="A2" t="s"><v>3</v></c>
                          <c r="B2" t="s"><v>4</v></c>
                          <c r="C2"><v>20</v></c>
                        </row>
                      </sheetData>
                    </worksheet>
                """.trimIndent()
            )
        }

        val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(output.toByteArray()))
        assertEquals(1, parsed.size)
        assertEquals("2026-08-01", parsed[0].date)
        assertEquals("1 Tea", parsed[0].description)
        assertEquals(BigDecimal("20"), parsed[0].amount)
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

    @Test
    fun carriesForwardSectionBannerDatesFromMonthlyExpensesCsv() {
        val csv = """
            ,Description,Transaction Type,Amount Credit,Amount Debit
            ,,,,
            ,01-August-2026,Saturday,,
            1,1 Tea,Debit,,15
            2,HDFC Jumbo Loan,Debit,,"8,859"
            3,HDFC Credit Card,Debit,,"4,866"
            4,1 Tea,Debit,,20
            5,1 Tea,Debit,,20
            6,1 Tea,Debit,,15
            ,,,,
            ,02-August-2026,Sunday,,
            7,1 Tea,Debit,,20
            8,Egg Rice,Debit,,80
            ,,,,
            ,03-August-2026,Monday,,
            15,Salary,Credit,41893,
        """.trimIndent()

        val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(csv.toByteArray()))

        assertEquals(9, parsed.size)
        val aug1 = parsed.filter { it.date == "2026-08-01" }
        assertEquals(6, aug1.size)
        assertEquals(BigDecimal("15"), aug1[0].amount)
        assertEquals(BigDecimal("8859"), aug1[1].amount)
        assertEquals(BigDecimal("15"), aug1[5].amount)

        val aug2 = parsed.filter { it.date == "2026-08-02" }
        assertEquals(2, aug2.size)
        assertEquals("Egg Rice", aug2[1].description)

        val aug3 = parsed.filter { it.date == "2026-08-03" }
        assertEquals(1, aug3.size)
        assertEquals(ImportedTransactionType.CREDIT, aug3[0].type)
        assertEquals(BigDecimal("41893"), aug3[0].amount)
    }

    @Test
    fun selectsMonthlyExpensesSheetWhenEarlierTabsHaveNoTransactions() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.addEntry(
                "xl/workbook.xml",
                """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Form Responses 1" sheetId="1" r:id="rId1"/><sheet name="Monthly Expenses" sheetId="2" r:id="rId2"/></sheets></workbook>"""
            )
            zip.addEntry(
                "xl/_rels/workbook.xml.rels",
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml" Type="worksheet"/><Relationship Id="rId2" Target="worksheets/sheet2.xml" Type="worksheet"/></Relationships>"""
            )
            zip.addEntry(
                "xl/worksheets/sheet1.xml",
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>Timestamp</t></is></c><c r="B1" t="inlineStr"><is><t>Response</t></is></c></row></sheetData></worksheet>"""
            )
            zip.addEntry(
                "xl/worksheets/sheet2.xml",
                """
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1">
                          <c r="B1" t="inlineStr"><is><t>Description</t></is></c>
                          <c r="C1" t="inlineStr"><is><t>Transaction Type</t></is></c>
                          <c r="D1" t="inlineStr"><is><t>Amount Credit</t></is></c>
                          <c r="E1" t="inlineStr"><is><t>Amount Debit</t></is></c>
                        </row>
                        <row r="3">
                          <c r="B3" t="inlineStr"><is><t>01-August-2026</t></is></c>
                          <c r="C3" t="inlineStr"><is><t>Saturday</t></is></c>
                        </row>
                        <row r="4">
                          <c r="A4"><v>1</v></c>
                          <c r="B4" t="inlineStr"><is><t>1 Tea</t></is></c>
                          <c r="C4" t="inlineStr"><is><t>Debit</t></is></c>
                          <c r="E4"><v>15</v></c>
                        </row>
                        <row r="5">
                          <c r="A5"><v>2</v></c>
                          <c r="B5" t="inlineStr"><is><t>Egg Rice</t></is></c>
                          <c r="C5" t="inlineStr"><is><t>Debit</t></is></c>
                          <c r="E5"><v>80</v></c>
                        </row>
                      </sheetData>
                    </worksheet>
                """.trimIndent()
            )
        }

        val parsed = XlsxWorkbookParser.parse(ByteArrayInputStream(output.toByteArray()))
        assertEquals(2, parsed.size)
        assertEquals("2026-08-01", parsed[0].date)
        assertEquals("1 Tea", parsed[0].description)
        assertEquals("2026-08-01", parsed[1].date)
        assertEquals("Egg Rice", parsed[1].description)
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
