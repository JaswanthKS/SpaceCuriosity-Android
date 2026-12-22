package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SiteArticle(
    val id: Long,
    val title: String,
    val excerpt: String,
    val url: String,
    val published: String,
    val imageUrl: String? = null
)

/** The latest stories with their pictures, from the AWS copy of the website's news file. */
object SiteRepository {
    private const val SITE = "https://www.spacecuriosity.com"
    /** The website's own file, asked only when AWS fails and nothing is saved on the phone. It has no pictures. */
    private const val CACHED_POSTS_URL = "$SITE/wp-content/uploads/spacecuriosity-mobile-cache/news.json"
    private const val CACHE_MS = 10 * 60 * 1000L
    private const val SAVED_ARTICLES = "news.json"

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
            val articles = runCatching { parseArticles(JSONObject(AppFeeds.get(AppFeeds.NEWS)).getJSONArray("articles")) }
                .getOrElse { failure ->
                    saved()?.let { return@runCatching it }
                    runCatching { parseArticles(JSONArray(AppFeeds.get(CACHED_POSTS_URL))) }.getOrElse { throw failure }
                }
            require(articles.isNotEmpty()) { "The news feed is empty" }
            articles.also {
                cachedArticles = it
                cachedAt = System.currentTimeMillis()
                saveArticles(it)
            }
        }
    }.recoverCatching {
        if (cachedArticles.isNotEmpty()) cachedArticles else throw it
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

    private fun String.stripMarkup(): String = replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
    private fun String.decodeEntities(): String = replace("&#8217;", "’").replace("&#8216;", "‘")
        .replace("&#8220;", "“").replace("&#8221;", "”").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#038;", "&")

    /** Reads both shapes: AWS sends plain text fields and a picture, the website's file WordPress's nested ones. */
    internal fun parseArticles(items: JSONArray): List<SiteArticle> = (0 until items.length()).mapNotNull { index ->
        val item = items.optJSONObject(index) ?: return@mapNotNull null
        fun text(key: String) = item.optJSONObject(key)?.optString("rendered") ?: item.optString(key)
        SiteArticle(
            id = item.optLong("id"),
            title = text("title").decodeEntities().ifBlank { return@mapNotNull null },
            excerpt = text("excerpt").stripMarkup().decodeEntities(),
            url = item.optString("link").takeIf { it.startsWith("$SITE/") } ?: return@mapNotNull null,
            published = item.optString("date").take(10),
            imageUrl = item.optString("image").takeIf { it.startsWith("https://") }
        )
    }
}
