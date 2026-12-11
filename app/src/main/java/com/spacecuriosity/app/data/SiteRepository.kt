package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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
    private const val CACHE_MS = 10 * 60 * 1000L
    private const val SAVED_ARTICLES = "news.json"
    /** Picture address per post id, "" for a post with none: looked up once per post, not on every load. */
    private const val SAVED_IMAGES = "news-images.json"

    @Volatile private var cachedArticles: List<SiteArticle> = emptyList()
    @Volatile private var cachedAt: Long = 0L

    /** The articles this process already loaded, without any request. */
    fun peek(): List<SiteArticle>? = cachedArticles.takeIf { it.isNotEmpty() }

    /** The last articles saved on this phone, to show at once while fresh ones load. */
    suspend fun saved(): List<SiteArticle>? = withContext(Dispatchers.IO) {
        peek()?.let { return@withContext it }
        val items = DiskCache.read(SAVED_ARTICLES)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return@withContext null
        val articles = (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            SiteArticle(
                id = item.optLong("id"),
                title = item.optString("title"),
                excerpt = item.optString("excerpt"),
                url = item.optString("url"),
                published = item.optString("published"),
                imageUrl = item.optString("image").takeIf { it.startsWith("https://") }
            )
        }.ifEmpty { return@withContext null }
        if (cachedArticles.isEmpty()) {
            cachedArticles = articles
            cachedAt = 0L // still downloads fresh articles on the next call to latestArticles()
        }
        articles
    }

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
            // The site's news file has no pictures. Each post's picture is looked up once and kept on the
            // phone, so the website's slower WordPress pages are only asked about new posts.
            val known = savedImages()
            val missing = articles.filter { it.imageUrl.isNullOrBlank() && it.id !in known }.map { it.id }
            val found = if (missing.isEmpty()) emptyMap() else runCatching { fetchArticleImages(missing) }.getOrDefault(emptyMap())
            if (found.isNotEmpty()) saveImages(known + found)
            articles.map { article ->
                if (article.imageUrl.isNullOrBlank()) {
                    article.copy(imageUrl = (found[article.id] ?: known[article.id])?.takeIf { it.startsWith("https://") })
                } else article
            }.also {
                cachedArticles = it
                cachedAt = System.currentTimeMillis()
                saveArticles(it)
            }
        }
    }.recoverCatching {
        if (cachedArticles.isNotEmpty()) cachedArticles else throw it
    }

    private fun savedImages(): Map<Long, String> {
        val root = DiskCache.read(SAVED_IMAGES)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptyMap()
        return root.keys().asSequence().mapNotNull { key -> key.toLongOrNull()?.let { it to root.optString(key) } }.toMap()
    }

    private fun saveImages(images: Map<Long, String>) {
        // Keep the most recent posts only; the news list never shows more than ten.
        val recent = images.entries.sortedByDescending { it.key }.take(60)
        DiskCache.write(SAVED_IMAGES, JSONObject().apply { recent.forEach { put(it.key.toString(), it.value) } }.toString())
    }

    private fun saveArticles(articles: List<SiteArticle>) {
        val items = JSONArray()
        articles.forEach { article ->
            items.put(
                JSONObject().put("id", article.id).put("title", article.title).put("excerpt", article.excerpt)
                    .put("url", article.url).put("published", article.published).put("image", article.imageUrl.orEmpty())
            )
        }
        DiskCache.write(SAVED_ARTICLES, items.toString())
    }

    /** Pictures for the given posts: an address for each, or "" for a post without one. */
    private fun fetchArticleImages(postIds: List<Long>): Map<Long, String> {
        val posts = fetchJsonArray("$POSTS_URL?include=${postIds.joinToString(",")}&per_page=${postIds.size}&_fields=id,featured_media")
        val postMedia = linkedMapOf<Long, Long>()
        val noPicture = mutableMapOf<Long, String>()
        for (i in 0 until posts.length()) {
            val item = posts.optJSONObject(i) ?: continue
            val mediaId = item.optLong("featured_media", 0L)
            if (mediaId > 0L) postMedia[item.optLong("id")] = mediaId else noPicture[item.optLong("id")] = ""
        }
        if (postMedia.isEmpty()) return noPicture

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
            putAll(noPicture)
            postMedia.forEach { (postId, mediaId) -> put(postId, imagesByMediaId[mediaId].orEmpty()) }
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
