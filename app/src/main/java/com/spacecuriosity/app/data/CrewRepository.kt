package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One person in orbit. [station] is the feed's full name, such as "International Space Station". */
data class Astronaut(
    val name: String,
    val station: String,
    val mission: String,
    val nationality: String,
    val imageUrl: String?
) {
    val onTiangong: Boolean get() = station.contains("Tiangong", ignoreCase = true)
    val onIss: Boolean get() = !onTiangong && (station.contains("International", ignoreCase = true) || station.contains("ISS"))
}

/** Reads the feed's roster, or the copy saved on this phone. */
internal fun crewMembers(people: JSONArray?): List<Astronaut> {
    if (people == null) return emptyList()
    return (0 until people.length()).mapNotNull { index ->
        val person = people.optJSONObject(index) ?: return@mapNotNull null
        Astronaut(
            name = person.optString("name").trim().ifEmpty { return@mapNotNull null },
            station = person.optString("station").trim(),
            mission = person.optString("mission").trim(),
            nationality = LaunchStatistics.shortPlace(person.optString("nationality").trim()),
            imageUrl = person.optString("image").takeIf { it.startsWith("https://") }
        )
    }
}

data class CrewSummary(
    val count: Int,
    val fetchedAtMillis: Long,
    val onIss: Int = 0,
    val onTiangong: Int = 0,
    val people: List<Astronaut> = emptyList()
) {
    /** People on neither station (a crewed flight between stations, say). */
    val elsewhere: Int get() = (count - onIss - onTiangong).coerceAtLeast(0)
}

/** How many people of the feed's roster are on the ISS and on Tiangong. */
internal fun stationCounts(people: JSONArray?): Pair<Int, Int> {
    if (people == null) return 0 to 0
    var iss = 0
    var tiangong = 0
    for (i in 0 until people.length()) {
        val station = people.optJSONObject(i)?.optString("station").orEmpty()
        when {
            station.contains("Tiangong", ignoreCase = true) -> tiangong++
            station.contains("International", ignoreCase = true) || station.contains("ISS") -> iss++
        }
    }
    return iss to tiangong
}

object CrewRepository {
    /** The plain Launch Library roster, for when the app's own copy (with the site's crew updates) can't be read. */
    private const val PLAIN_URL = "https://data.spacecuriosity.com/crew/current.json"
    private const val CACHE_MS = 15 * 60 * 1000L
    // The feed refreshes every three hours, later on days with many launches. The website accepts it for
    // seven hours, so the app does too.
    private const val MAX_FEED_AGE_MS = 7 * 60 * 60 * 1000L

    private const val SAVED = "crew.json"

    @Volatile private var cached: CrewSummary? = null
    @Volatile private var cachedAtMillis = 0L

    /** The count this process already loaded, without any request. */
    fun peek(): CrewSummary? = cached

    /** The last count saved on this phone, while it is recent enough to still be right. */
    suspend fun saved(): CrewSummary? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val root = DiskCache.read(SAVED)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@withContext null
        val summary = CrewSummary(root.optInt("count"), root.optLong("fetched_at"), root.optInt("on_iss"), root.optInt("on_tiangong"), crewMembers(root.optJSONArray("people")))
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
            runCatching { read(AppFeeds.CREW) }.getOrElse { read(PLAIN_URL) }
        }

        result.fold(
            onSuccess = {
                cached = it
                cachedAtMillis = System.currentTimeMillis()
                DiskCache.write(
                    SAVED,
                    JSONObject().put("count", it.count).put("fetched_at", it.fetchedAtMillis)
                        .put("on_iss", it.onIss).put("on_tiangong", it.onTiangong)
                        .put("people", JSONArray(it.people.map { person ->
                            JSONObject().put("name", person.name).put("station", person.station)
                                .put("mission", person.mission).put("nationality", person.nationality)
                                .put("image", person.imageUrl.orEmpty())
                        }))
                        .toString()
                )
                Result.success(it)
            },
            onFailure = {
                cached?.let { Result.success(it) } ?: Result.failure(it)
            }
        )
    }

    private fun read(url: String): CrewSummary {
        val root = JSONObject(AppFeeds.get(url, connectMs = 5_000, readMs = 8_000))
        require(root.optInt("schema") == 1) { "Unsupported crew feed schema" }
        val count = root.optInt("count", -1)
        val people = root.optJSONArray("people") ?: error("Crew feed has no people list")
        require(count > 0 && people.length() == count) { "Crew feed count does not match its roster" }
        val fetchedAt = IsoTime.parseMillis(root.optString("fetched_at_utc")) ?: error("Crew feed has no valid update time")
        val age = System.currentTimeMillis() - fetchedAt
        require(age in -60_000L..MAX_FEED_AGE_MS) { "Crew feed is stale" }
        val (onIss, onTiangong) = stationCounts(people)
        return CrewSummary(count, fetchedAt, onIss, onTiangong, crewMembers(people))
    }
}
