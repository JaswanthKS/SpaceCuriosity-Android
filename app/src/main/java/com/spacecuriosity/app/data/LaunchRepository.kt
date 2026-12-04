package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class UpcomingLaunch(
    val id: String,
    val title: String,
    val url: String,
    val launchAtMillis: Long,
    val precise: Boolean,
    val status: String,
    val readiness: String,
    val countdownEligible: Boolean,
    val isLive: Boolean,
    val imageUrl: String? = null
)

data class LaunchFeedSnapshot(
    val launches: List<UpcomingLaunch>,
    val fetchedAtMillis: Long,
    val source: String,
    val stale: Boolean = false
)

/**
 * Reads both public feeds and merges missions by LL2 id. The site cache carries the readiness
 * fields used for trusted countdowns; the AWS mirror can fill omissions in that cache. Neither
 * source can silently hide a mission merely because the other returned a recent timestamp.
 */
object LaunchRepository {
    private const val AWS_URL = "https://data.spacecuriosity.com/launches/upcoming.json"
    private const val WORDPRESS_CACHE_URL =
        "https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json"
    private const val MAX_FEED_AGE_MS = 30 * 60 * 1000L
    private const val MEMORY_CACHE_MS = 60 * 1000L

    @Volatile private var cached: LaunchFeedSnapshot? = null
    @Volatile private var cachedAtMillis = 0L

    suspend fun latest(forceRefresh: Boolean = false): Result<LaunchFeedSnapshot> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.takeIf { !forceRefresh && now - cachedAtMillis < MEMORY_CACHE_MS }?.let {
            return@withContext Result.success(it)
        }

        val wordpressRequest = async {
            runCatching { parseWordPress(fetch(WORDPRESS_CACHE_URL), System.currentTimeMillis()) }
        }
        val awsRequest = async {
            runCatching { parseAws(fetch(AWS_URL), System.currentTimeMillis()) }
        }
        val wordpress = wordpressRequest.await()
        val aws = awsRequest.await()

        val snapshot = when {
            wordpress.isSuccess && aws.isSuccess ->
                merge(aws.getOrThrow(), wordpress.getOrThrow())
            aws.isSuccess -> aws.getOrThrow()
            wordpress.isSuccess -> wordpress.getOrThrow()
            cached != null -> cached!!.copy(stale = true)
            else -> return@withContext Result.failure(
                wordpress.exceptionOrNull() ?: aws.exceptionOrNull()
                    ?: IllegalStateException("Launch data is temporarily unavailable.")
            )
        }
        cached = snapshot
        cachedAtMillis = System.currentTimeMillis()
        Result.success(snapshot)
    }

    private fun merge(aws: LaunchFeedSnapshot, wordpress: LaunchFeedSnapshot): LaunchFeedSnapshot {
        val siteById = wordpress.launches.associateBy { it.id }
        val merged = linkedMapOf<String, UpcomingLaunch>()

        aws.launches.forEach { launch ->
            val site = siteById[launch.id]
            merged[launch.id] = if (site == null) launch else launch.copy(
                url = site.url.takeIf { it.isNotBlank() } ?: launch.url,
                readiness = site.readiness.takeIf { it != "unreported" } ?: launch.readiness,
                countdownEligible = launch.countdownEligible || site.countdownEligible,
                isLive = launch.isLive || site.isLive,
                imageUrl = launch.imageUrl ?: site.imageUrl
            )
        }
        wordpress.launches.forEach { launch ->
            if (launch.id !in merged) merged[launch.id] = launch
        }

        return LaunchFeedSnapshot(
            launches = merged.values.sortedBy { it.launchAtMillis },
            fetchedAtMillis = maxOf(aws.fetchedAtMillis, wordpress.fetchedAtMillis),
            source = "AWS + SpaceCuriosity"
        )
    }

    private fun fetch(endpoint: String): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) error("Launch feed returned ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseAws(json: String, nowMillis: Long): LaunchFeedSnapshot {
        val root = JSONObject(json)
        require(root.optInt("schema") == 1) { "Unsupported AWS launch feed schema" }
        val fetchedAt = parseInstant(root.optString("fetched_at_utc"))
            ?: error("AWS launch feed has no valid fetch time")
        require(isFresh(fetchedAt, nowMillis)) { "AWS launch feed is stale" }
        val results = root.optJSONArray("results") ?: error("AWS launch feed has no results")
        val launches = buildList {
            for (index in 0 until results.length()) {
                val item = results.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("name").takeIf { it.isNotBlank() } ?: continue
                val launchAt = parseInstant(item.optString("net")) ?: continue
                val statusObject = item.optJSONObject("status")
                val status = statusObject?.optString("name").orEmpty().ifBlank { "Scheduled" }
                val precisionValue = item.opt("net_precision")
                val precision = when (precisionValue) {
                    is JSONObject -> precisionValue.optString("name")
                    is String -> precisionValue
                    else -> ""
                }
                val precise = precision.contains("minute", true) || precision.contains("second", true) ||
                    precision.contains("hour", true)
                val readiness = readinessFor(status)
                val image = item.optJSONObject("image")?.optString("image_url").orEmpty()
                    .ifBlank { item.optString("image_url") }
                    .takeIf { it.startsWith("https://") }
                val suppliedUrl = item.optString("url")
                val siteUrl = suppliedUrl.takeIf { it.startsWith("https://www.spacecuriosity.com/") }
                    ?: "https://www.spacecuriosity.com/launch-schedule/"
                add(
                    UpcomingLaunch(
                        id = id,
                        title = title,
                        url = siteUrl,
                        launchAtMillis = launchAt,
                        precise = precise,
                        status = status,
                        readiness = readiness,
                        countdownEligible = precise && readiness == "go",
                        isLive = status.contains("in flight", true) || status.equals("live", true),
                        imageUrl = image
                    )
                )
            }
        }
        require(launches.isNotEmpty()) { "AWS launch feed contains no usable missions" }
        return LaunchFeedSnapshot(launches.sortedBy { it.launchAtMillis }, fetchedAt, "AWS")
    }

    private fun parseWordPress(json: String, nowMillis: Long): LaunchFeedSnapshot {
        val root = JSONObject(json)
        require(root.optString("source") == "SpaceCuriosity") { "Unexpected WordPress launch data source" }
        val fetchedAt = parseInstant(root.optString("generated_at"))
            ?: error("WordPress launch cache has no valid generation time")
        require(isFresh(fetchedAt, nowMillis)) { "WordPress launch cache is stale" }
        val items = root.optJSONArray("launches") ?: JSONArray()
        val launches = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
                val launchAt = parseInstant(item.optString("launch_time")) ?: continue
                val url = item.optString("url").takeIf {
                    it.startsWith("https://www.spacecuriosity.com/")
                } ?: "https://www.spacecuriosity.com/launch-schedule/"
                val status = item.optString("status", "unknown")
                add(
                    UpcomingLaunch(
                        id = id,
                        title = title,
                        url = url,
                        launchAtMillis = launchAt,
                        precise = item.optBoolean("precise", false),
                        status = status,
                        readiness = item.optString("readiness", readinessFor(status)),
                        countdownEligible = item.optBoolean("countdown_eligible", false),
                        isLive = item.optBoolean("is_live", false),
                        imageUrl = item.optString("image_url").takeIf { it.startsWith("https://") }
                    )
                )
            }
        }
        require(launches.isNotEmpty()) { "WordPress launch cache contains no usable missions" }
        return LaunchFeedSnapshot(launches.sortedBy { it.launchAtMillis }, fetchedAt, "SpaceCuriosity")
    }

    private fun readinessFor(status: String): String {
        val normalized = status.lowercase()
        return when {
            listOf("hold", "scrub", "delay", "no-go", "no go").any(normalized::contains) -> "paused"
            normalized == "go" || normalized.contains("go for launch") -> "go"
            normalized.contains("tbd") || normalized.contains("tbc") -> "unconfirmed"
            else -> "unreported"
        }
    }

    private fun parseInstant(value: String): Long? =
        runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()

    private fun isFresh(generatedAt: Long, nowMillis: Long): Boolean =
        generatedAt > 0L && generatedAt <= nowMillis + 2 * 60 * 1000L &&
            nowMillis - generatedAt <= MAX_FEED_AGE_MS
}
