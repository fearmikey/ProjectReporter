package com.fearmikey.projectreporter.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class RecycleBinLabelsTest {

    @Test
    fun deletedLabelShowsFullDateAndTime() {
        val utc = TimeZone.getTimeZone("UTC")
        val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = utc }
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.US).apply { timeZone = utc }
        val label = deletedOnLabel(parser.parse("2026-12-29 15:04")!!.time, format)
        // e.g. "Deleted Dec 29, 2026, 3:04 PM" (the separator before the time differs between JDKs)
        assertTrue(label, label.startsWith("Deleted Dec 29, 2026"))
        assertTrue(label, label.contains("3:04"))
        assertTrue(label, label.contains("PM"))
    }

    @Test
    fun daysLeftCountsDownFromThirtyAndStopsAtZero() {
        val now = 1_800_000_000_000L
        assertEquals(30L, daysUntilPurge(now, now))
        assertEquals(29L, daysUntilPurge(now - TimeUnit.DAYS.toMillis(1), now))
        assertEquals(1L, daysUntilPurge(now - TimeUnit.DAYS.toMillis(29) - 1, now))
        assertEquals(0L, daysUntilPurge(now - TimeUnit.DAYS.toMillis(45), now))
    }
}
