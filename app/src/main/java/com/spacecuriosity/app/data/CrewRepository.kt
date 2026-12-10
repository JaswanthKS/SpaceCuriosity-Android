package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class CrewSummary(val count: Int, val fetchedAtMillis: Long)

object CrewRepository {
    private const val FEED_URL = "https://data.spacecuriosity.com/crew/current.json"
    private const val CACHE_MS = 15 * 60 * 1000L
    // Crews change over days, not minutes: a roster from a few hours ago is still right, so the count
    // stays on screen when an hourly refresh is skipped.
    private const val MAX_FEED_AGE_MS = 6 * 60 * 60 * 1000L

    @Volatile private var cached: CrewSummary? = null
    @Volatile private var cachedAtMillis = 0L

    suspend fun latest(forceRefresh: Boolean = false): Result<CrewSummary> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.takeIf { !forceRefresh && now - cachedAtMillis < CACHE_MS }?.let {
            return@withContext Result.success(it)
        }

        val result = runCatching {
            val connection = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
            }
            try {
                if (connection.responseCode !in 200..299) error("Crew feed returned ${connection.responseCode}")
                val root = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                require(root.optInt("schema") == 1) { "Unsupported crew feed schema" }
                val count = root.optInt("count", -1)
                val people = root.optJSONArray("people") ?: error("Crew feed has no people list")
                require(count > 0 && people.length() == count) { "Crew feed count does not match its roster" }
                val fetchedAt = runCatching { Instant.parse(root.optString("fetched_at_utc")).toEpochMilli() }
                    .getOrNull() ?: error("Crew feed has no valid update time")
                require(fetchedAt <= System.currentTimeMillis() + 60_000L &&
                    System.currentTimeMillis() - fetchedAt <= MAX_FEED_AGE_MS
                ) { "Crew feed is stale" }
                CrewSummary(count, fetchedAt)
            } finally {
                connection.disconnect()
            }
        }

        result.fold(
            onSuccess = {
                cached = it
                cachedAtMillis = System.currentTimeMillis()
                Result.success(it)
            },
            onFailure = {
                cached?.let { Result.success(it) } ?: Result.failure(it)
            }
        )
    }
}
