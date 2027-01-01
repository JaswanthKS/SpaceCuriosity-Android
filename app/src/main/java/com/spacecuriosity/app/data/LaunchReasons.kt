package com.spacecuriosity.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Why a launch failed. [source] is set when the website added it; Launch Library's own reasons have none. */
data class LaunchReason(val text: String, val source: String?, val sourceUrl: String?, val dateMillis: Long?)

/** The website's failure reasons, one file for every launch. Read only when a failed launch is opened. */
object LaunchReasons {
    private const val FILE = "launch-reasons.json"
    private const val FRESH_MS = 30 * 60_000L

    @Volatile private var memory: Map<String, LaunchReason>? = null
    @Volatile private var fetchedAt = 0L

    /** Blocking, so call it off the main thread. Null when the list could not be read at all. */
    fun load(context: Context): Map<String, LaunchReason>? {
        memory?.takeIf { System.currentTimeMillis() - fetchedAt < FRESH_MS }?.let { return it }
        val saved = File(context.filesDir, FILE)
        val fresh = runCatching {
            val json = AppFeeds.get(AppFeeds.REASONS)
            parse(json).also { saved.writeText(json) }
        }.getOrNull()
        if (fresh != null) {
            memory = fresh
            fetchedAt = System.currentTimeMillis()
            return fresh
        }
        return memory ?: runCatching { parse(saved.readText()) }.getOrNull()?.also { memory = it }
    }

    internal fun parse(json: String): Map<String, LaunchReason> {
        val reasons = JSONObject(json).getJSONObject("reasons")
        return reasons.keys().asSequence().mapNotNull { id ->
            val item = reasons.optJSONObject(id) ?: return@mapNotNull null
            val text = item.optString("text").trim().ifEmpty { return@mapNotNull null }
            val url = item.optString("source_url").takeIf { it.startsWith("https://") }
            val source = item.optString("source").trim().takeIf { it.isNotEmpty() && url != null }
            val date = item.optString("source_date").takeIf { source != null && it.length == 10 }
            id to LaunchReason(text, source, url.takeIf { source != null }, date?.let { IsoTime.parseMillis(it + "T00:00:00Z") })
        }.toMap()
    }
}
