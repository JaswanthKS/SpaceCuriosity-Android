package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class PastLaunch(
    val id: String,
    val name: String,
    val provider: String,
    val rocket: String,
    val pad: String,
    val launchAtMillis: Long,
    val precise: Boolean,
    val status: String,
    /** success, failure, partial or other — as classified by SpaceCuriosity's archive. */
    val outcome: String,
    val location: String = "",
    val imageUrl: String? = null,
    val detailUrl: String? = null,
    val webcastUrl: String? = null,
    val description: String = ""
)

data class PastLaunchPage(
    val launches: List<PastLaunch>,
    val total: Int,
    val hasMore: Boolean,
    val page: Int
)

/**
 * Past launches. The AWS launch library comes first: its year files stay on the phone and searching runs
 * here, so the website's server does no work. SpaceCuriosity's own archive search (the endpoint the site's
 * Past Launches page uses) is the backup. Neither spends Launch Library quota.
 */
object PastLaunchRepository {
    private const val ENDPOINT = "https://www.spacecuriosity.com/wp-admin/admin-ajax.php?action=sc_history_search"
    private const val CACHE_MS = 5 * 60 * 1000L

    private data class CacheEntry(val key: String, val page: PastLaunchPage, val atMillis: Long)
    @Volatile private var cache: CacheEntry? = null

    suspend fun page(
        page: Int,
        query: String = "",
        outcome: String = "",
        forceRefresh: Boolean = false,
        fromMillis: Long? = null,
        toMillis: Long? = null,
        providerId: Int? = null,
        providerName: String? = null,
        oldestFirst: Boolean = false
    ): Result<PastLaunchPage> =
        withContext(Dispatchers.IO) {
            runCatching { LaunchLibrary.pastPage(page, query, outcome, forceRefresh, fromMillis, toMillis, providerId, oldestFirst) }
                .getOrNull()
                ?.let { return@withContext Result.success(it) }
            val key = "$page|${query.trim()}|$outcome|$fromMillis|$toMillis|$providerName|$oldestFirst"
            cache?.takeIf { !forceRefresh && it.key == key && System.currentTimeMillis() - it.atMillis < CACHE_MS }?.let {
                return@withContext Result.success(it.page)
            }
            runCatching {
                val url = buildString {
                    append(ENDPOINT).append("&page=").append(page.coerceAtLeast(1))
                    if (query.isNotBlank()) append("&q=").append(URLEncoder.encode(query.trim(), "UTF-8"))
                    if (outcome.isNotBlank()) append("&outcome=").append(URLEncoder.encode(outcome, "UTF-8"))
                    providerName?.let { append("&provider=").append(URLEncoder.encode(it, "UTF-8")) }
                    if (oldestFirst) append("&sort=oldest")
                    fromMillis?.let { append("&from=").append(siteDate(it)) }
                    // The site's "to" date is inclusive.
                    toMillis?.let { append("&to=").append(siteDate(it - 1)) }
                }
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
                }
                try {
                    val code = connection.responseCode
                    if (code == 429) error("The launch archive is busy. Try again in a minute.")
                    if (code !in 200..299) error("The launch archive returned $code")
                    val root = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    require(root.optBoolean("success")) { "The launch archive is unavailable right now." }
                    val data = root.getJSONObject("data")
                    PastLaunchPage(
                        launches = PastLaunchParser.parse(data.optString("html")),
                        total = data.optInt("total", 0),
                        hasMore = data.optBoolean("has_more", false),
                        page = data.optInt("page", page)
                    )
                } finally {
                    connection.disconnect()
                }
            }.onSuccess { cache = CacheEntry(key, it, System.currentTimeMillis()) }
        }
}

private fun siteDate(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

/** Reads the launch cards SpaceCuriosity renders for its archive. Pure Kotlin so it can be unit tested. */
internal object PastLaunchParser {
    private val ARTICLE = Regex("(<article\\b[^>]*>)(.*?)</article>", RegexOption.DOT_MATCHES_ALL)
    private val TITLE = Regex("<h3>(.*?)</h3>", RegexOption.DOT_MATCHES_ALL)
    private val STATUS = Regex("class=\"sc-launch__status[^\"]*\">([^<]*)</span>")
    private val IMAGE = Regex("<img class=\"sc-launch__image\" src=\"([^\"]*)\"")
    private val LOCATION = Regex("class=\"sc-launch__location\">(.*?)</p>", RegexOption.DOT_MATCHES_ALL)
    private val WEBCAST = Regex("class=\"sc-launch__watch\" href=\"([^\"]*)\"")
    private val DESCRIPTION = Regex("class=\"sc-launch__detail-body\">\\s*<p>(.*?)</p>", RegexOption.DOT_MATCHES_ALL)
    private val PRECISE = Regex("data-sc-precise=\"1\"")
    private val TAGS = Regex("<[^>]*>")
    private val SPACES = Regex("\\s+")
    private val NUMERIC_ENTITY = Regex("&#(x[0-9a-fA-F]+|[0-9]+);")
    private val NAMED_ENTITIES = mapOf(
        "&quot;" to "\"", "&apos;" to "'", "&lt;" to "<", "&gt;" to ">", "&nbsp;" to " ",
        "&rsquo;" to "’", "&lsquo;" to "‘", "&rdquo;" to "”", "&ldquo;" to "“",
        "&ndash;" to "–", "&mdash;" to "—", "&hellip;" to "…"
    )

    fun parse(html: String): List<PastLaunch> = ARTICLE.findAll(html).mapNotNull { match ->
        val opening = match.groupValues[1]
        val body = match.groupValues[2]
        val id = attr(opening, "data-launch-id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val seconds = attr(opening, "data-sc-timestamp")?.toLongOrNull() ?: return@mapNotNull null
        val name = TITLE.find(body)?.groupValues?.get(1)?.let(::text).orEmpty()
        if (name.isBlank()) return@mapNotNull null
        PastLaunch(
            id = id,
            name = name,
            provider = attr(opening, "data-sc-provider").orEmpty(),
            rocket = attr(opening, "data-sc-rocket").orEmpty(),
            pad = attr(opening, "data-sc-site").orEmpty(),
            launchAtMillis = seconds * 1_000L,
            precise = PRECISE.containsMatchIn(body),
            status = STATUS.find(body)?.groupValues?.get(1)?.let(::text).orEmpty(),
            outcome = attr(opening, "data-sc-kind").orEmpty().ifBlank { "other" },
            location = LOCATION.find(body)?.groupValues?.get(1)?.let(::text)?.removePrefix("⌖")?.trim().orEmpty(),
            imageUrl = IMAGE.find(body)?.groupValues?.get(1)?.let(::decode)?.takeIf { it.startsWith("https://") },
            detailUrl = attr(opening, "data-launch-detail-url")?.takeIf { it.startsWith("https://www.spacecuriosity.com/") },
            webcastUrl = WEBCAST.find(body)?.groupValues?.get(1)?.let(::decode)?.takeIf { it.startsWith("https://") },
            description = DESCRIPTION.find(body)?.groupValues?.get(1)?.let(::text)
                ?.takeUnless { it == "Mission details have not yet been published." }.orEmpty()
        )
    }.toList()

    private fun attr(tag: String, name: String): String? =
        Regex("\\s" + Regex.escape(name) + "=\"([^\"]*)\"").find(tag)?.groupValues?.get(1)?.let(::decode)

    private fun text(html: String): String = decode(html.replace(TAGS, " ")).replace(SPACES, " ").trim()

    internal fun decode(value: String): String {
        var out = NUMERIC_ENTITY.replace(value) { m ->
            val raw = m.groupValues[1]
            val code = if (raw.startsWith("x")) raw.drop(1).toIntOrNull(16) else raw.toIntOrNull()
            code?.let { String(Character.toChars(it)) } ?: m.value
        }
        NAMED_ENTITIES.forEach { (entity, char) -> out = out.replace(entity, char) }
        return out.replace("&amp;", "&")
    }
}
