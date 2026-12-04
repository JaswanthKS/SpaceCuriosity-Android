package com.spacecuriosity.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local-only reading list. Saved items stay on this device and need no sign-in. */
object SavedArticleStore {
    private const val PREFS = "saved_articles"
    private const val KEY_ITEMS = "items"

    fun all(context: Context): List<SiteArticle> = runCatching {
        val items = JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]"))
        buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optLong("id")
                val title = item.optString("title")
                val url = item.optString("url")
                if (id <= 0L || title.isBlank() || !url.startsWith("https://www.spacecuriosity.com/")) continue
                add(SiteArticle(id, title, item.optString("excerpt"), url, item.optString("published")))
            }
        }
    }.getOrDefault(emptyList())

    fun contains(context: Context, id: Long): Boolean = all(context).any { it.id == id }

    /** Returns true when the article is saved after this call. */
    fun toggle(context: Context, article: SiteArticle): Boolean {
        val current = all(context).toMutableList()
        val index = current.indexOfFirst { it.id == article.id }
        val saved = if (index >= 0) {
            current.removeAt(index)
            false
        } else {
            current.add(0, article)
            true
        }
        val json = JSONArray().apply {
            current.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("title", it.title)
                        .put("excerpt", it.excerpt)
                        .put("url", it.url)
                        .put("published", it.published)
                )
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ITEMS, json.toString())
            .apply()
        return saved
    }
}
