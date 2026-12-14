package com.omamoripet.mobile.ui.screens

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUnbrokenTest {

    private val at = Date(1_797_000_300_000L) // 2026-12-11 14:45 UTC

    private fun format(pattern: String, locale: Locale) = SimpleDateFormat(pattern, locale)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .formatUnbroken(at)

    @Test
    fun timeAndAmPmStayTogether() {
        assertEquals("2:45 PM", format("h:mm a", Locale.US))
        assertEquals("午後 2:45", format("a h:mm", Locale.JAPAN))
    }

    @Test
    fun dateAndTimeCanStillWrapApart() {
        assertEquals("12/11/26, 2:45 PM", format("M/d/yy, h:mm a", Locale.US))
        assertEquals("2026/12/11 14:45", format("yyyy/MM/dd HH:mm", Locale.JAPAN))
    }
}
