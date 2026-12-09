package com.spacecuriosity.app.data

import java.time.Instant
import java.time.OffsetDateTime

/**
 * Parses ISO-8601 timestamps from SpaceCuriosity feeds.
 *
 * WordPress writes offsets as "+00:00" (PHP DATE_ATOM), while the AWS mirror writes "Z".
 * Instant.parse only accepts "+00:00" on newer Java runtimes, so some Android versions
 * rejected every WordPress time. OffsetDateTime accepts both forms on every Android version.
 */
internal object IsoTime {
    fun parseMillis(value: String?): Long? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        return runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
    }
}
