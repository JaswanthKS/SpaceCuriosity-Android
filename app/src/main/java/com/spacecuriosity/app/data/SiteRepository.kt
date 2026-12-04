package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SiteArticle(
    val id: Long,
    val title: String,
    val excerpt: String,
    val url: String,
    val published: String,
    val imageUrl: String? = null
)

/** Reads SpaceCuriosity's own cached feed, enriching cards with featured images when available. */
object SiteRepository {
    private const val SITE = "https://www.spacecuriosity.com"
    private const val POSTS_URL = "$SITE/wp-json/wp/v2/posts"
    private const val CACHED_POSTS_URL = "$SITE/wp-content/uploads/spacecuriosity-mobile-cache/news.json"
    private const val EMBEDDED_POSTS_URL =
        "$POSTS_URL?per_page=10&_embed=1&_fields=id,_embedded"
    private const val CACHE_MS = 10 * 60 * 1000L

    @Volatile private var cachedArticles: List<SiteArticle> = emptyList()
    @Volatile private var cachedAt: Long = 0L

    suspend fun latestArticles(forceRefresh: Boolean = false): Result<List<SiteArticle>> = withContext(Dispatchers.IO) {
        val age = System.currentTimeMillis() - cachedAt
        if (!forceRefresh && cachedArticles.isNotEmpty() && age < CACHE_MS) {
            return@withContext Result.success(cachedArticles)
        }

        runCatching {
            val articles = runCatching { fetchArticles(CACHED_POSTS_URL) }
                .getOrElse {
                    fetchArticles("$POSTS_URL?per_page=10&_embed=1&_fields=id,date,link,title,excerpt,_embedded")
                }
            val imageMap = if (articles.any { !it.imageUrl.isNullOrBlank() }) emptyMap()
                else runCatching { fetchArticleImages() }.getOrDefault(emptyMap())
            articles.map { article ->
                if (article.imageUrl.isNullOrBlank()) article.copy(imageUrl = imageMap[article.id])
                else article
            }.also {
                cachedArticles = it
                cachedAt = System.currentTimeMillis()
            }
        }
    }.recoverCatching {
        if (cachedArticles.isNotEmpty()) cachedArticles else throw it
    }

    private fun fetchArticleImages(): Map<Long, String> {
        val connection = (URL(EMBEDDED_POSTS_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) error("Site image feed returned ${connection.responseCode}")
            val items = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            return buildMap {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val media = item.optJSONObject("_embedded")
                        ?.optJSONArray("wp:featuredmedia")?.optJSONObject(0)
                    val image = media?.optString("source_url").orEmpty()
                    if (image.startsWith("https://")) put(item.optLong("id"), image)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun String.stripMarkup(): String = replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
    private fun String.decodeEntities(): String = replace("&#8217;", "’").replace("&#8216;", "‘")
        .replace("&#8220;", "“").replace("&#8221;", "”").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#038;", "&")

    private fun fetchArticles(url: String): List<SiteArticle> {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) error("Site returned ${connection.responseCode}")
            val items = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            return buildList {
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val title = item.optJSONObject("title")?.optString("rendered").orEmpty().decodeEntities()
                    val excerpt = item.optJSONObject("excerpt")?.optString("rendered").orEmpty().stripMarkup().decodeEntities()
                    val embeddedImage = item.optJSONObject("_embedded")
                        ?.optJSONArray("wp:featuredmedia")?.optJSONObject(0)?.optString("source_url").orEmpty()
                    val image = sequenceOf(
                        item.optString("featured_image_url"),
                        item.optString("image_url"),
                        embeddedImage
                    ).firstOrNull { it.startsWith("https://") }
                    add(SiteArticle(
                        id = item.optLong("id"),
                        title = title,
                        excerpt = excerpt,
                        url = item.optString("link").takeIf { it.startsWith(SITE) } ?: SITE,
                        published = item.optString("date").take(10),
                        imageUrl = image
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
