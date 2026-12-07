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

/** Keeps Explore aligned with SpaceCuriosity pages and their featured photos. */
object SiteNavigationRepository {
    private const val SITE = "https://www.spacecuriosity.com"
    private const val PAGES_URL =
        "$SITE/wp-json/wp/v2/pages?per_page=100&_embed=1&_fields=link,title,excerpt,_embedded"
    private const val PREFS = "site_navigation_cache"
    private const val KEY_PAGES = "pages"
    private const val KEY_UPDATED = "updated_at"
    private const val CACHE_MS = 30 * 60 * 1000L

    @Volatile private var cachedPages: List<SitePage>? = null
    @Volatile private var cachedAt = 0L

    fun pagesToShow(context: Context): List<SitePage> {
        cachedPages?.let { return it }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val discovered = runCatching {
            val json = JSONArray(prefs.getString(KEY_PAGES, "[]"))
            buildList {
                for (i in 0 until json.length()) {
                    val item = json.getJSONObject(i)
                    add(SitePage(
                        item.optString("title"), item.optString("path"), item.optString("group"),
                        item.optString("description"), imageUrl = item.optString("imageUrl")
                            .takeIf { it.startsWith("https://") }
                    ))
                }
            }
        }.getOrDefault(emptyList())
        return merge(discovered).also {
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
                    val media = item.optJSONObject("_embedded")?.optJSONArray("wp:featuredmedia")
                        ?.optJSONObject(0)
                    val sizes = media?.optJSONObject("media_details")?.optJSONObject("sizes")
                    val image = sizes?.optJSONObject("medium_large")?.optString("source_url").orEmpty()
                        .ifBlank { sizes?.optJSONObject("large")?.optString("source_url").orEmpty() }
                        .ifBlank { media?.optString("source_url").orEmpty() }
                        .takeIf { it.startsWith("https://") }
                    add(SitePage(title, path, groupFor(path), excerpt.take(120), imageUrl = image))
                }
            }.distinctBy { it.path }
            val serialized = JSONArray().apply {
                discovered.forEach { page ->
                    put(JSONObject().put("title", page.title).put("path", page.path)
                        .put("group", page.group).put("description", page.description)
                        .put("imageUrl", page.imageUrl.orEmpty()))
                }
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PAGES, serialized.toString())
                .putLong(KEY_UPDATED, System.currentTimeMillis())
                .apply()
            cachedAt = System.currentTimeMillis()
            merge(discovered).also { cachedPages = it }
        } catch (_: Exception) {
            current
        } finally {
            connection.disconnect()
        }
    }

    private fun merge(discovered: List<SitePage>): List<SitePage> {
        val discoveredByPath = discovered.associateBy { it.path }
        val known = SitePages.all.map { page ->
            val live = discoveredByPath[page.path]
            if (live == null) page else page.copy(
                description = page.description.ifBlank { live.description },
                imageUrl = live.imageUrl ?: page.imageUrl
            )
        }
        val additions = discovered.filter { extra -> known.none { it.path == extra.path } }
        return known + additions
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
