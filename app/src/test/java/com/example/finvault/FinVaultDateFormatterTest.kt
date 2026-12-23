package com.example.finvault

import com.example.finvault.presentation.utils.FinVaultDateFormatter
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class FinVaultDateFormatterTest {

    @Test
    fun formatIsoDateReturnsExpectedDayMonthYearAndWeekday() {
        assertEquals(
            "31-December-2026 Thursday",
            FinVaultDateFormatter.formatIsoDate("2026-12-31"),
        )
    }

    @Test
    fun formatDobReturnsExpectedDayMonthYearAndWeekday() {
        assertEquals(
            "31-December-2026 Thursday",
            FinVaultDateFormatter.formatDob("31/12/2026"),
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
                "31-December-2026 11:59 PM Thursday",
                FinVaultDateFormatter.formatDateTime(millis),
            )
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun invalidInputsFallBackToOriginalString() {
        assertEquals("not-a-date", FinVaultDateFormatter.formatIsoDate("not-a-date"))
        assertEquals("99/99/2026", FinVaultDateFormatter.formatDob("99/99/2026"))
        assertEquals("", FinVaultDateFormatter.formatDob(""))
    }
}
