package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class CrewSummary(
    val count: Int,
    val fetchedAtMillis: Long,
    /** Each person's portrait from the crew feed, in roster order; https links only. */
    val photos: List<String> = emptyList(),
    val onIss: Int = 0,
    val onTiangong: Int = 0
)

/** Reads portraits and per-station counts from the feed's people list. */
internal fun crewDetails(people: JSONArray?): Triple<List<String>, Int, Int> {
    if (people == null) return Triple(emptyList(), 0, 0)
    val photos = ArrayList<String>()
    var iss = 0
    var tiangong = 0
    for (i in 0 until people.length()) {
        val person = people.optJSONObject(i) ?: continue
        person.optString("image").trim().takeIf { it.startsWith("https://") }?.let { photos += it }
        val station = person.optString("station")
        when {
            station.contains("Tiangong", ignoreCase = true) -> tiangong++
            station.contains("International", ignoreCase = true) || station.contains("ISS") -> iss++
        }
    }
    return Triple(photos, iss, tiangong)
}

object CrewRepository {
    private const val FEED_URL = "https://data.spacecuriosity.com/crew/current.json"
    private const val CACHE_MS = 15 * 60 * 1000L
    // Crews change over days, not minutes: a roster from a few hours ago is still right, so the count
    // stays on screen when an hourly refresh is skipped.
    private const val MAX_FEED_AGE_MS = 6 * 60 * 60 * 1000L

    private const val SAVED = "crew.json"

    @Volatile private var cached: CrewSummary? = null
    @Volatile private var cachedAtMillis = 0L

    /** The count this process already loaded, without any request. */
    fun peek(): CrewSummary? = cached

    /** The last count saved on this phone, while it is recent enough to still be right. */
    suspend fun saved(): CrewSummary? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val root = DiskCache.read(SAVED)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@withContext null
        val photos = root.optJSONArray("photos")?.let { list -> (0 until list.length()).map { list.optString(it) } }
            ?.filter { it.startsWith("https://") }.orEmpty()
        val summary = CrewSummary(
            root.optInt("count"), root.optLong("fetched_at"), photos,
            root.optInt("on_iss"), root.optInt("on_tiangong")
        )
        if (summary.count <= 0 || System.currentTimeMillis() - summary.fetchedAtMillis > MAX_FEED_AGE_MS) return@withContext null
        if (cached == null) {
            cached = summary
            cachedAtMillis = 0L // still downloads a fresh count on the next call to latest()
        }
        summary
    }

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
                val (photos, onIss, onTiangong) = crewDetails(people)
                CrewSummary(count, fetchedAt, photos, onIss, onTiangong)
            } finally {
                connection.disconnect()
            }
        }

        result.fold(
            onSuccess = {
                cached = it
                cachedAtMillis = System.currentTimeMillis()
                DiskCache.write(
                    SAVED,
                    JSONObject().put("count", it.count).put("fetched_at", it.fetchedAtMillis)
                        .put("photos", JSONArray(it.photos)).put("on_iss", it.onIss).put("on_tiangong", it.onTiangong)
                        .toString()
                )
                Result.success(it)
            },
            onFailure = {
                cached?.let { Result.success(it) } ?: Result.failure(it)
            }
        )
    }
}
