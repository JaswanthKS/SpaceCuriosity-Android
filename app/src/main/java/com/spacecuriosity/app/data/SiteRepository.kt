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
    private const val FEATURED_MEDIA_POSTS_URL =
        "$POSTS_URL?per_page=10&_fields=id,featured_media"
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
            val imageMap = if (articles.any { it.imageUrl.isNullOrBlank() })
                runCatching { fetchArticleImages() }.getOrDefault(emptyMap())
                else emptyMap()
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
        val posts = fetchJsonArray(FEATURED_MEDIA_POSTS_URL)
        val postMedia = linkedMapOf<Long, Long>()
        for (i in 0 until posts.length()) {
            val item = posts.optJSONObject(i) ?: continue
            val mediaId = item.optLong("featured_media", 0L)
            if (mediaId > 0L) postMedia[item.optLong("id")] = mediaId
        }
        if (postMedia.isEmpty()) return emptyMap()

        val ids = postMedia.values.distinct().joinToString(",")
        val mediaItems = fetchJsonArray(
            "$SITE/wp-json/wp/v2/media?include=$ids&_fields=id,source_url,media_details"
        )
        val imagesByMediaId = buildMap<Long, String> {
            for (i in 0 until mediaItems.length()) {
                val item = mediaItems.optJSONObject(i) ?: continue
                val sizes = item.optJSONObject("media_details")?.optJSONObject("sizes")
                val image = sizes?.optJSONObject("medium_large")?.optString("source_url").orEmpty()
                    .ifBlank { sizes?.optJSONObject("large")?.optString("source_url").orEmpty() }
                    .ifBlank { item.optString("source_url") }
                if (image.startsWith("https://")) put(item.optLong("id"), image)
            }
        }
        return buildMap {
            postMedia.forEach { (postId, mediaId) ->
                imagesByMediaId[mediaId]?.let { put(postId, it) }
            }
        }
    }

    private fun fetchJsonArray(endpoint: String): JSONArray {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) {
                error("Site image feed returned ${connection.responseCode}")
            }
            return JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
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
                        item.optString("featured_image"),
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
