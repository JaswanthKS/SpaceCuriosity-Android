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
    val published: String
)

/** Reads only SpaceCuriosity's public WordPress REST API. No provider API keys or third-party data calls. */
object SiteRepository {
    private const val SITE = "https://www.spacecuriosity.com"
    private const val POSTS_URL = "$SITE/wp-json/wp/v2/posts"
    private const val CACHE_MS = 10 * 60 * 1000L

    @Volatile private var cachedArticles: List<SiteArticle> = emptyList()
    @Volatile private var cachedAt: Long = 0L

    suspend fun latestArticles(forceRefresh: Boolean = false): Result<List<SiteArticle>> = withContext(Dispatchers.IO) {
        val age = System.currentTimeMillis() - cachedAt
        if (!forceRefresh && cachedArticles.isNotEmpty() && age < CACHE_MS) {
            return@withContext Result.success(cachedArticles)
        }

        runCatching {
            val query = "?per_page=10&_fields=id,date,link,title,excerpt"
            val connection = (URL(POSTS_URL + query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
            }
            try {
                if (connection.responseCode !in 200..299) error("Site returned ${connection.responseCode}")
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                val items = JSONArray(json)
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        val title = item.optJSONObject("title")?.optString("rendered").orEmpty().decodeEntities()
                        val excerpt = item.optJSONObject("excerpt")?.optString("rendered").orEmpty().stripMarkup().decodeEntities()
                        add(SiteArticle(
                            id = item.optLong("id"),
                            title = title,
                            excerpt = excerpt,
                            url = item.optString("link").takeIf { it.startsWith(SITE) } ?: SITE,
                            published = item.optString("date").take(10)
                        ))
                    }
                }.also {
                    cachedArticles = it
                    cachedAt = System.currentTimeMillis()
                }
            } finally {
                connection.disconnect()
            }
        }
    }.recoverCatching {
        if (cachedArticles.isNotEmpty()) cachedArticles else throw it
    }

    private fun String.stripMarkup(): String = replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
    private fun String.decodeEntities(): String = replace("&#8217;", "’").replace("&#8216;", "‘")
        .replace("&#8220;", "“").replace("&#8221;", "”").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#038;", "&")
}
