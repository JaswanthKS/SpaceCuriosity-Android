package com.spacecuriosity.app.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The website's data for this app, copied to AWS every five minutes (the `SpaceCuriosityAppMirror` function in the
 * private site repository). Phones read these files instead of asking WordPress, so the website's server does the same
 * small amount of work however many people use the app.
 */
internal object AppFeeds {
    private const val BASE = "https://data.spacecuriosity.com/app/"
    const val NEWS = BASE + "news.json"
    const val LAUNCHES = BASE + "launches.json"
    const val ELEMENTS = BASE + "elements.json"
    const val CREW = BASE + "crew.json"
    const val REASONS = BASE + "launch-reasons.json"

    /** The body of a JSON file; blocking, so call it off the main thread. */
    fun get(url: String, connectMs: Int = 6_000, readMs: Int = 10_000): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectMs
            readTimeout = readMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("The feed returned ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
