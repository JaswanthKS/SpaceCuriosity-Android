package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LaunchDatesTest {
    private fun at(iso: String) = IsoTime.parseMillis(iso)!!
    private val now = at("2026-12-31T16:00:00Z")

    private fun label(iso: String, precision: String) = LaunchDates.label(at(iso), precision, now, Locale.US)
    private fun short(iso: String, precision: String) = LaunchDates.shortLabel(at(iso), precision, now, Locale.US)

    @Test
    fun onlyWideDatesArePlaceholders() {
        listOf("Week", "Month", "Quarter 1", "Year Half 2", "Year", "Fiscal Year", "Decade")
            .forEach { assertTrue(it, LaunchDates.isPlaceholder(it)) }
        listOf("Second", "Minute", "Hour", "Morning", "Afternoon", "Day", "", null)
            .forEach { assertFalse("$it", LaunchDates.isPlaceholder(it)) }
    }

    @Test
    fun aPlaceholderDateNeverPasses() {
        assertFalse(LaunchDates.targetPassed(at("2026-12-31T00:00:00Z"), "Year", now))
        assertFalse(LaunchDates.targetPassed(at("2026-12-31T00:00:00Z"), "Quarter 4", now))
        assertTrue(LaunchDates.targetPassed(at("2026-12-31T15:59:00Z"), "Minute", now))
        assertTrue(LaunchDates.targetPassed(at("2026-12-31T15:59:00Z"), null, now))
    }

    @Test
    fun aDayPassesWhenItIsOver() {
        assertFalse(LaunchDates.targetPassed(at("2026-12-31T00:00:00Z"), "Day", now))
        assertTrue(LaunchDates.targetPassed(at("2026-12-30T00:00:00Z"), "Day", now))
    }

    @Test
    fun saysNoMoreThanTheSourceKnows() {
        assertEquals("January 2027", label("2027-01-31T00:00:00Z", "Month"))
        assertEquals("Q1 2027", label("2027-03-31T00:00:00Z", "Quarter 1"))
        assertEquals("Second half of 2027", label("2027-12-31T00:00:00Z", "Year Half 2"))
        assertEquals("2027", label("2027-12-31T00:00:00Z", "Year"))
        assertEquals("Fiscal year 2027", label("2027-09-30T00:00:00Z", "Fiscal Year"))
        assertEquals("Date to be confirmed", label("2026-12-31T00:00:00Z", "Year"))
    }

    @Test
    fun shortLabelsFitTheList() {
        assertEquals("January", short("2027-01-31T00:00:00Z", "Month"))
        assertEquals("H1 2027", short("2027-06-30T00:00:00Z", "Year Half 1"))
        assertEquals("Date TBC", short("2026-12-31T00:00:00Z", "Quarter 4"))
    }
}
