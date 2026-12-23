package com.example.finvault

import com.example.finvault.presentation.utils.GoogleSheetUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleSheetUrlParserTest {
    @Test
    fun extractsSpreadsheetIdAndGidFromStandardSheetsUrl() {
        val url =
            "https://docs.google.com/spreadsheets/d/1AbCdEf_12345-xyz/edit?usp=sharing#gid=98765"

        assertEquals("1AbCdEf_12345-xyz", GoogleSheetUrlParser.extractSpreadsheetId(url))
        assertEquals("98765", GoogleSheetUrlParser.extractGid(url))
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbCdEf_12345-xyz/export?format=xlsx",
            GoogleSheetUrlParser.buildXlsxExportUrl("1AbCdEf_12345-xyz")
        )
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbCdEf_12345-xyz/export?format=csv&gid=98765",
            GoogleSheetUrlParser.buildCsvExportUrl("1AbCdEf_12345-xyz", "98765")
        )
    }

    @Test
    fun extractsSpreadsheetIdFromDriveFileUrl() {
        val url = "https://drive.google.com/file/d/1DriveFileId_99/view?usp=drive_link"

        assertEquals("1DriveFileId_99", GoogleSheetUrlParser.extractSpreadsheetId(url))
        assertNull(GoogleSheetUrlParser.extractGid(url))
    }

    @Test
    fun extractsSpreadsheetIdFromOpenIdUrl() {
        val url = "https://drive.google.com/open?id=1OpenParamId_42&authuser=0"

        assertEquals("1OpenParamId_42", GoogleSheetUrlParser.extractSpreadsheetId(url))
    }

    @Test
    fun rejectsNonGoogleAndMalformedUrls() {
        assertNull(GoogleSheetUrlParser.extractSpreadsheetId(""))
        assertNull(GoogleSheetUrlParser.extractSpreadsheetId("not a url"))
        assertNull(
            GoogleSheetUrlParser.extractSpreadsheetId(
                "https://example.com/spreadsheets/d/1AbCdEf/edit"
            )
        )
    }
}
