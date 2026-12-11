package com.spacecuriosity.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
    val stale: Boolean = false,
    /** Slim Launch Library record per launch id, from the AWS feed only (see [LaunchDetailParser.slim]). */
    val detailJson: Map<String, String> = emptyMap()
)

/**
 * Uses the AWS mirror as the authoritative mission list and the site cache for verified
 * readiness/countdown metadata. WordPress remains a complete fallback when AWS is unavailable.
 */
object LaunchRepository {
    private const val AWS_URL = "https://data.spacecuriosity.com/launches/upcoming.json"
    private const val WORDPRESS_CACHE_URL =
        "https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json"
    private const val MAX_FEED_AGE_MS = 30 * 60 * 1000L
    private const val MEMORY_CACHE_MS = 5 * 60 * 1000L
    /** Once the AWS feed is in, how long to wait for the website's extras before showing launches. */
    private const val SITE_GRACE_MS = 1_500L
    private const val SAVED_AWS = "launches-aws.json"
    private const val SAVED_SITE = "launches-site.json"

    /** Lets the website's copy finish after the screen has moved on, so the next screen gets its extras. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var cached: LaunchFeedSnapshot? = null
    @Volatile private var cachedAtMillis = 0L

    /** The last feed this process loaded, without any network request. */
    fun peek(): LaunchFeedSnapshot? = cached

    /**
     * The last feed saved on this phone, read without any network request, so a screen can show it at
     * once while [latest] downloads a fresh one. Marked stale when it is older than a fresh feed may be.
     */
    suspend fun saved(): LaunchFeedSnapshot? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val now = System.currentTimeMillis()
        val aws = DiskCache.read(SAVED_AWS)?.let { runCatching { parseAws(it, now, requireFresh = false) }.getOrNull() }
        val site = DiskCache.read(SAVED_SITE)?.let { runCatching { parseWordPress(it, now, requireFresh = false) }.getOrNull() }
        val snapshot = (if (aws != null && site != null) merge(aws, site) else aws ?: site) ?: return@withContext null
        val result = snapshot.copy(stale = !isFresh(snapshot.fetchedAtMillis, now))
        if (cached == null) {
            cached = result
            cachedAtMillis = 0L // still downloads a fresh feed on the next call to latest()
        }
        result
    }

    suspend fun latest(forceRefresh: Boolean = false): Result<LaunchFeedSnapshot> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.takeIf { !forceRefresh && now - cachedAtMillis < MEMORY_CACHE_MS }?.let {
            return@withContext Result.success(it)
        }

        // The AWS feed has every launch and its full record; the website's copy only adds its readiness
        // and live flags. So launches show as soon as AWS answers, and a slow website is not waited for.
        val wordpressRequest = background.async {
            runCatching {
                val text = fetch(WORDPRESS_CACHE_URL)
                parseWordPress(text, System.currentTimeMillis()).also { DiskCache.write(SAVED_SITE, text) }
            }
        }
        val aws = runCatching {
            val text = fetch(AWS_URL)
            parseAws(text, System.currentTimeMillis()).also { DiskCache.write(SAVED_AWS, text) }
        }
        val wordpress = if (aws.isSuccess) {
            withTimeoutOrNull(SITE_GRACE_MS) { wordpressRequest.await() }
        } else {
            wordpressRequest.await()
        }

        val snapshot = when {
            aws.isSuccess && wordpress != null && wordpress.isSuccess ->
                merge(aws.getOrThrow(), wordpress.getOrThrow())
            aws.isSuccess -> aws.getOrThrow().also { awsOnly ->
                if (wordpress == null) {
                    background.launch {
                        val late = wordpressRequest.await().getOrNull() ?: return@launch
                        if (cached === awsOnly) cached = merge(awsOnly, late)
                    }
                }
            }
            wordpress != null && wordpress.isSuccess -> wordpress.getOrThrow()
            cached != null -> cached!!.copy(stale = true)
            else -> return@withContext Result.failure(
                aws.exceptionOrNull() ?: wordpress?.exceptionOrNull()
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
        return LaunchFeedSnapshot(
            launches = merged.values.sortedBy { it.launchAtMillis },
            fetchedAtMillis = maxOf(aws.fetchedAtMillis, wordpress.fetchedAtMillis),
            source = "AWS + SpaceCuriosity",
            detailJson = aws.detailJson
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

    private fun parseAws(json: String, nowMillis: Long, requireFresh: Boolean = true): LaunchFeedSnapshot {
        val root = JSONObject(json)
        require(root.optInt("schema") == 1) { "Unsupported AWS launch feed schema" }
        val fetchedAt = parseInstant(root.optString("fetched_at_utc"))
            ?: error("AWS launch feed has no valid fetch time")
        require(!requireFresh || isFresh(fetchedAt, nowMillis)) { "AWS launch feed is stale" }
        val results = root.optJSONArray("results") ?: error("AWS launch feed has no results")
        val details = HashMap<String, String>()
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
                runCatching { LaunchDetailParser.slim(item).toString() }.getOrNull()?.let { details[id] = it }
                add(
                    UpcomingLaunch(
                        id = id,
                        title = title,
                        url = missionDetailUrl(id, suppliedUrl),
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
        return LaunchFeedSnapshot(launches.sortedBy { it.launchAtMillis }, fetchedAt, "AWS", detailJson = details)
    }

    private fun parseWordPress(json: String, nowMillis: Long, requireFresh: Boolean = true): LaunchFeedSnapshot {
        val root = JSONObject(json)
        require(root.optString("source") == "SpaceCuriosity") { "Unexpected WordPress launch data source" }
        val fetchedAt = parseInstant(root.optString("generated_at"))
            ?: error("WordPress launch cache has no valid generation time")
        require(!requireFresh || isFresh(fetchedAt, nowMillis)) { "WordPress launch cache is stale" }
        val items = root.optJSONArray("launches") ?: JSONArray()
        val launches = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
                val launchAt = parseInstant(item.optString("launch_time")) ?: continue
                val suppliedUrl = item.optString("url")
                val status = item.optString("status", "unknown")
                add(
                    UpcomingLaunch(
                        id = id,
                        title = title,
                        url = missionDetailUrl(id, suppliedUrl),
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

    /**
     * Prefer the site's canonical per-mission route. Feeds may only provide the
     * launch-schedule directory; in that case the mission UUID is accepted by
     * the site's /launches/{slug}/ route and redirects to its canonical slug.
     */
    internal fun missionDetailUrl(id: String, suppliedUrl: String): String {
        val siteOrigin = "https://www.spacecuriosity.com"
        val candidate = suppliedUrl.takeIf { it.startsWith("$siteOrigin/") }
        val candidatePath = candidate?.removePrefix(siteOrigin).orEmpty()
        val candidateSlug = candidatePath.removePrefix("/launches/").substringBefore('/')
        if (candidate != null && candidatePath.startsWith("/launches/") && candidateSlug.isNotBlank()) {
            return candidate
        }

        val normalizedId = id.lowercase()
        val uuidPattern = Regex("^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$")
        return if (uuidPattern.matches(normalizedId)) {
            "$siteOrigin/launches/$normalizedId/"
        } else {
            "$siteOrigin/launch-schedule/"
        }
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

    private fun parseInstant(value: String): Long? = IsoTime.parseMillis(value)

    private fun isFresh(generatedAt: Long, nowMillis: Long): Boolean =
        generatedAt > 0L && generatedAt <= nowMillis + 2 * 60 * 1000L &&
            nowMillis - generatedAt <= MAX_FEED_AGE_MS
}
