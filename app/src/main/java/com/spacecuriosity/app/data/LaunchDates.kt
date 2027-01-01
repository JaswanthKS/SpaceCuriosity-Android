package com.spacecuriosity.app.data

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * How exact a launch date is. Launch Library fills in a day when it only knows the week, month, quarter or
 * year: a launch planned for "2026" is stored as December 31, 2026. That day must not be shown as the launch
 * date, and it passing says nothing about the launch. The website follows the same rules.
 */
object LaunchDates {
    private const val DAY_MS = 86_400_000L
    private val PLACEHOLDER = Regex("\\b(week|month|quarter|half|year|decade)\\b", RegexOption.IGNORE_CASE)
    private val DAY_ONLY = Regex("^(day|morning|afternoon|evening|night)\\b", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("[1-4]")

    fun isPlaceholder(precision: String?): Boolean = precision != null && PLACEHOLDER.containsMatchIn(precision)

    fun isDayOnly(precision: String?): Boolean = precision != null && DAY_ONLY.containsMatchIn(precision.trim())

    /** A published time passes at once, a day without a time when that UTC day is over, a placeholder never. */
    fun targetPassed(atMillis: Long, precision: String?, nowMillis: Long): Boolean = when {
        isPlaceholder(precision) -> false
        isDayOnly(precision) -> Math.floorDiv(atMillis, DAY_MS) < Math.floorDiv(nowMillis, DAY_MS)
        else -> atMillis < nowMillis
    }

    /** A placeholder whose day has passed: nothing is known about the date any more. */
    fun isUndated(atMillis: Long, precision: String?, nowMillis: Long): Boolean =
        isPlaceholder(precision) && atMillis <= nowMillis

    /** "January 2027", "Q1 2027", "First half of 2027", "2027"; for placeholders only. */
    fun label(atMillis: Long, precision: String?, nowMillis: Long, locale: Locale = Locale.getDefault()): String {
        if (isUndated(atMillis, precision, nowMillis)) return "Date to be confirmed"
        val date = Instant.ofEpochMilli(atMillis).atZone(ZoneOffset.UTC)
        val value = precision.orEmpty().lowercase(Locale.US)
        return when {
            "week" in value -> "Around " + date.format(DateTimeFormatter.ofPattern("MMM d", locale))
            "month" in value -> date.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
            "quarter" in value -> "Q${quarter(value, date.monthValue)} ${date.year}"
            "half" in value -> (if (firstHalf(value, date.monthValue)) "First" else "Second") + " half of ${date.year}"
            "fiscal" in value -> "Fiscal year ${date.year}"
            "decade" in value -> "${date.year / 10 * 10}s"
            else -> "${date.year}"
        }
    }

    /** The same for a narrow column: "January", "Q1 2027", "H1 2027", "Date TBC". */
    fun shortLabel(atMillis: Long, precision: String?, nowMillis: Long, locale: Locale = Locale.getDefault()): String {
        if (isUndated(atMillis, precision, nowMillis)) return "Date TBC"
        val date = Instant.ofEpochMilli(atMillis).atZone(ZoneOffset.UTC)
        val value = precision.orEmpty().lowercase(Locale.US)
        return when {
            "month" in value -> date.format(DateTimeFormatter.ofPattern("MMMM", locale))
            "half" in value -> "H${if (firstHalf(value, date.monthValue)) 1 else 2} ${date.year}"
            "fiscal" in value -> "FY ${date.year}"
            else -> label(atMillis, precision, nowMillis, locale)
        }
    }

    private fun quarter(value: String, month: Int): Int = NUMBER.find(value)?.value?.toInt() ?: ((month - 1) / 3 + 1)

    private fun firstHalf(value: String, month: Int): Boolean = NUMBER.find(value)?.value?.let { it == "1" } ?: (month <= 6)
}
