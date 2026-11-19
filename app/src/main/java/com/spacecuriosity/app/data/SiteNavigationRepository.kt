package com.spacecuriosity.app.data

import android.content.Context
import android.net.Uri
import com.spacecuriosity.app.ui.SitePage
import com.spacecuriosity.app.ui.SitePages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Keeps Explore aligned with the public pages on SpaceCuriosity without delaying first paint. */
object SiteNavigationRepository {
    private const val SITE = "https://www.spacecuriosity.com"
    private const val PAGES_URL = "$SITE/wp-json/wp/v2/pages?per_page=100&_fields=link,title,excerpt"
    private const val PREFS = "site_navigation_cache"
    private const val KEY_PAGES = "pages"
    private const val KEY_UPDATED = "updated_at"
    private const val CACHE_MS = 6 * 60 * 60 * 1000L

    @Volatile private var cachedPages: List<SitePage>? = null
    @Volatile private var cachedAt = 0L

    fun pagesToShow(context: Context): List<SitePage> {
        cachedPages?.let { return it }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val extraPages = runCatching {
            val json = JSONArray(prefs.getString(KEY_PAGES, "[]"))
            buildList {
                for (i in 0 until json.length()) {
                    val item = json.getJSONObject(i)
                    add(SitePage(
                        item.optString("title"), item.optString("path"), item.optString("group"),
                        item.optString("description")
                    ))
                }
            }
        }.getOrDefault(emptyList())
        return merge(extraPages).also {
            cachedPages = it
            cachedAt = prefs.getLong(KEY_UPDATED, 0L)
        }
    }

    suspend fun refresh(context: Context): List<SitePage> = withContext(Dispatchers.IO) {
        val current = pagesToShow(context)
        if (System.currentTimeMillis() - cachedAt < CACHE_MS) return@withContext current

        val connection = (URL(PAGES_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) return@withContext current
            val items = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            val discovered = buildList {
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val uri = Uri.parse(item.optString("link"))
                    if (uri.scheme != "https" || uri.host != "www.spacecuriosity.com") continue
                    val path = uri.encodedPath?.takeIf { it.startsWith("/") } ?: continue
                    val title = item.optJSONObject("title")?.optString("rendered")
                        ?.replace(Regex("<[^>]*>"), " ")?.trim().orEmpty()
                    if (title.isBlank()) continue
                    val excerpt = item.optJSONObject("excerpt")?.optString("rendered")
                        ?.replace(Regex("<[^>]*>"), " ")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                    val group = groupFor(path)
                    add(SitePage(title, path, group, excerpt.take(120)))
                }
            }
            val knownPaths = SitePages.all.map { it.path }.toSet()
            val additions = discovered.filter { it.path !in knownPaths }.distinctBy { it.path }
            val serialized = JSONArray().apply {
                additions.forEach { page ->
                    put(JSONObject().put("title", page.title).put("path", page.path)
                        .put("group", page.group).put("description", page.description))
                }
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PAGES, serialized.toString())
                .putLong(KEY_UPDATED, System.currentTimeMillis())
                .apply()
            cachedAt = System.currentTimeMillis()
            merge(additions).also { cachedPages = it }
        } catch (_: Exception) {
            current
        } finally {
            connection.disconnect()
        }
    }

    private fun merge(additions: List<SitePage>) = SitePages.all + additions.filter { extra ->
        SitePages.all.none { it.path == extra.path }
    }

    private fun groupFor(path: String): String = when {
        path.contains("launch") -> "Launches"
        path.contains("station") || path.contains("orbital") || path.contains("space") -> "SpaceCuriosity Pages"
        path.contains("sun") || path.contains("moon") || path.contains("mars") || path.contains("earth") ||
            path.contains("mercury") || path.contains("venus") || path.contains("jupiter") || path.contains("saturn") ||
            path.contains("uranus") || path.contains("neptune") -> "Solar System"
        else -> "SpaceCuriosity Pages"
    }
}

