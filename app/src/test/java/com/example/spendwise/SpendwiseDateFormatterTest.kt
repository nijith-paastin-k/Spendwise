package com.example.spendwise

import com.example.spendwise.core.format.SpendwiseDateFormatter
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class SpendwiseDateFormatterTest {

    @Test
    fun formatIsoDateReturnsExpectedDayMonthYearAndWeekday() {
        assertEquals(
            "31-December-2026 Thursday",
            SpendwiseDateFormatter.formatIsoDate("2026-12-31"),
        )
    }

    @Test
    fun formatDobReturnsExpectedDayMonthYearAndWeekday() {
        assertEquals(
            "31-December-2026 Thursday",
            SpendwiseDateFormatter.formatDob("31/12/2026"),
        )
    }

    @Test
    fun formatDateTimeReturnsExpectedFullFormatWith12HourTime() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val millis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.DECEMBER, 31, 23, 59, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            assertEquals(
                "31-December-2026 Thursday 11:59 PM",
                SpendwiseDateFormatter.formatDateTime(millis),
            )
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun invalidInputsFallBackToOriginalString() {
        assertEquals("not-a-date", SpendwiseDateFormatter.formatIsoDate("not-a-date"))
        assertEquals("99/99/2026", SpendwiseDateFormatter.formatDob("99/99/2026"))
        assertEquals("", SpendwiseDateFormatter.formatDob(""))
    }
}
