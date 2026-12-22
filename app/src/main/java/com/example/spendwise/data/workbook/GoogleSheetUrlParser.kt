package com.example.spendwise.data.workbook

import com.example.spendwise.core.logging.AppLog
import java.net.URI

internal object GoogleSheetUrlParser {
    private val SHEET_PATH_REGEX = Regex("/spreadsheets/d/([a-zA-Z0-9_-]+)")
    private val DRIVE_FILE_PATH_REGEX = Regex("/file/d/([a-zA-Z0-9_-]+)")
    private val ID_QUERY_REGEX = Regex("[?&]id=([a-zA-Z0-9_-]+)")
    private val GID_REGEX = Regex("[?#&]gid=(\\d+)")

    fun extractSpreadsheetId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val uri = try {
            URI(trimmed)
        } catch (invalidUriException: Exception) {
            AppLog.e("SHEET URL PARSER", "extractSpreadsheetId :: Invalid URI", invalidUriException)
            return null
        }

        val host = uri.host?.lowercase() ?: return null
        if (host != "docs.google.com" && host != "drive.google.com") return null

        val full = uri.toString()
        SHEET_PATH_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        DRIVE_FILE_PATH_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        ID_QUERY_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    fun extractGid(rawInput: String): String? =
        GID_REGEX.find(rawInput.trim())?.groupValues?.getOrNull(1)

    fun buildXlsxExportUrl(spreadsheetId: String): String =
        "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=xlsx"

    fun buildCsvExportUrl(spreadsheetId: String, gid: String? = null): String =
        if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv"
        }
}
