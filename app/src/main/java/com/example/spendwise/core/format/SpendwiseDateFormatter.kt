package com.example.spendwise.core.format

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object SpendwiseDateFormatter {
    const val DISPLAY_DATE_PATTERN = "dd-MMMM-yyyy EEEE"
    const val DISPLAY_DATE_TIME_PATTERN = "dd-MMMM-yyyy EEEE hh:mm a"

    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private const val DOB_STORAGE_PATTERN = "dd/MM/yyyy"
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun formatIsoDate(value: String): String {
        val date = parseStrictUtc(value.trim(), ISO_DATE_PATTERN) ?: return value
        return format(date, DISPLAY_DATE_PATTERN, UTC)
    }

    fun formatDob(value: String): String {
        if (value.isBlank()) return ""
        val date = parseStrictUtc(value.trim(), DOB_STORAGE_PATTERN) ?: return value
        return format(date, DISPLAY_DATE_PATTERN, UTC)
    }

    fun formatDateTime(millis: Long): String =
        format(Date(millis), DISPLAY_DATE_TIME_PATTERN, TimeZone.getDefault())

    private fun parseStrictUtc(value: String, pattern: String): Date? {
        val parser = SimpleDateFormat(pattern, Locale.ROOT).apply {
            isLenient = false
            timeZone = UTC
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }
    }

    private fun format(date: Date, pattern: String, timeZone: TimeZone): String =
        SimpleDateFormat(pattern, Locale.ENGLISH).apply {
            this.timeZone = timeZone
        }.format(date)
}
