package com.spacecuriosity.app.data

import com.spacecuriosity.app.orbit.Sgp4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/** One station's two-line elements, as SpaceCuriosity's orbital tracker serves them. */
data class StationElements(
    val key: String,
    val line1: String,
    val line2: String,
    val fetchedAtMillis: Long
) {
    /** Parsed for propagation; built once per element set. */
    val satellite: Sgp4.Satellite by lazy { Sgp4.parse(line1, line2) }
}

data class OrbitElements(val stations: Map<String, StationElements>, val checkedAtMillis: Long)

/**
 * ISS and Tiangong orbital elements from the website's own cache, the same one its orbital tracker
 * uses: the site asks CelesTrak at most every two hours for everyone, and the phone computes each
 * position itself, so the map moves every second with no further requests.
 */
object OrbitRepository {
    private const val FEED_URL = "https://www.spacecuriosity.com/wp-json/spacecuriosity/v1/orbital-elements"
    private const val REFRESH_MS = 2 * 60 * 60 * 1000L
    /** Past this age the elements still draw a map, but the tracker says they may be off. */
    const val STALE_AFTER_MS = 3 * 24 * 60 * 60 * 1000L
    private const val SAVED = "orbital-elements.json"
    private val CATALOG = mapOf("iss" to 25544, "tiangong" to 48274)

    @Volatile private var cached: OrbitElements? = null
    @Volatile private var cachedAtMillis = 0L

    /** The elements this process already loaded, without any request. */
    fun peek(): OrbitElements? = cached

    /** The last elements saved on this phone. */
    suspend fun saved(): OrbitElements? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val parsed = DiskCache.read(SAVED)?.let { text -> runCatching { parse(JSONObject(text)) }.getOrNull() }
            ?: return@withContext null
        if (cached == null) {
            cached = parsed
            cachedAtMillis = 0L // still downloads fresh elements on the next call to latest()
        }
        parsed
    }

    suspend fun latest(forceRefresh: Boolean = false): Result<OrbitElements> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.takeIf { !forceRefresh && now - cachedAtMillis < REFRESH_MS }?.let {
            return@withContext Result.success(it)
        }
        val result = runCatching {
            val connection = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
            }
            try {
                if (connection.responseCode !in 200..299) error("Orbital elements returned ${connection.responseCode}")
                parse(JSONObject(connection.inputStream.bufferedReader().use { it.readText() }))
            } finally {
                connection.disconnect()
            }
        }
        result.fold(
            onSuccess = { fresh ->
                // Keep a station's last good elements if one response happens to miss it.
                val merged = cached?.let { old -> fresh.copy(stations = old.stations + fresh.stations) } ?: fresh
                cached = merged
                cachedAtMillis = System.currentTimeMillis()
                DiskCache.write(SAVED, toJson(merged).toString())
                Result.success(merged)
            },
            onFailure = { failure -> cached?.let { Result.success(it) } ?: Result.failure(failure) }
        )
    }

    /** Reads the site's response (or a saved copy); stations whose elements fail their checks are left out. */
    internal fun parse(root: JSONObject): OrbitElements {
        val stations = root.optJSONObject("stations") ?: error("No station elements")
        val out = LinkedHashMap<String, StationElements>()
        CATALOG.forEach { (key, catalog) ->
            val record = stations.optJSONObject(key) ?: return@forEach
            val line1 = record.optString("line1")
            val line2 = record.optString("line2")
            val satellite = runCatching { Sgp4.parse(line1, line2) }.getOrNull() ?: return@forEach
            if (satellite.catalogNumber != catalog) return@forEach
            out[key] = StationElements(key, line1.trim(), line2.trim(), instant(record.optString("fetched_at")))
        }
        require(out.isNotEmpty()) { "No valid station elements" }
        return OrbitElements(out, instant(root.optString("checked_at")))
    }

    private fun toJson(elements: OrbitElements): JSONObject {
        val stations = JSONObject()
        elements.stations.forEach { (key, station) ->
            stations.put(
                key,
                JSONObject().put("line1", station.line1).put("line2", station.line2)
                    .put("fetched_at", Instant.ofEpochMilli(station.fetchedAtMillis).toString())
            )
        }
        return JSONObject().put("stations", stations)
            .put("checked_at", Instant.ofEpochMilli(elements.checkedAtMillis).toString())
    }

    private fun instant(text: String?): Long = IsoTime.parseMillis(text) ?: 0L
}
