package com.spacecuriosity.app.orbit

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The SpaceCuriosity orbital tracker's world map: a 0.5° grid of Natural Earth countries, run-length
 * encoded as (country index, run length) byte pairs, with one country name per line. Index 0 is sea.
 */
object WorldGrid {
    const val WIDTH = 720
    const val HEIGHT = 360
    private const val RES = 0.5

    @Volatile private var cells: ByteArray? = null
    @Volatile private var names: List<String> = emptyList()

    val isLoaded: Boolean get() = cells != null

    /** Reads the grid from the app's assets once; later calls return at once. */
    suspend fun ensureLoaded(context: Context) {
        if (cells != null) return
        withContext(Dispatchers.IO) {
            runCatching {
                val assets = context.applicationContext.assets
                val rle = assets.open("orbit/world-grid.rle").use { it.readBytes() }
                val list = assets.open("orbit/world-names.txt").bufferedReader().use { it.readLines() }
                install(rle, list)
            }
        }
    }

    /** Installs a grid already in memory (used by tests and by [ensureLoaded]). */
    fun install(rle: ByteArray, countryNames: List<String>) {
        names = countryNames.map { it.trim() }
        cells = decode(rle)
    }

    fun decode(rle: ByteArray): ByteArray {
        val out = ByteArray(WIDTH * HEIGHT)
        var offset = 0
        var i = 0
        while (i + 1 < rle.size && offset < out.size) {
            val value = rle[i]
            val run = rle[i + 1].toInt() and 0xFF
            val end = minOf(offset + run, out.size)
            java.util.Arrays.fill(out, offset, end, value)
            offset = end
            i += 2
        }
        return out
    }

    /** Country index at a point, 0 for sea or when the grid isn't loaded. */
    fun cell(latitude: Double, longitude: Double): Int {
        val grid = cells ?: return 0
        val i = Math.floor((longitude + 180.0) / RES).toInt().coerceIn(0, WIDTH - 1)
        val j = Math.floor((90.0 - latitude) / RES).toInt().coerceIn(0, HEIGHT - 1)
        return grid[j * WIDTH + i].toInt() and 0xFF
    }

    fun isLand(latitude: Double, longitude: Double): Boolean = cell(latitude, longitude) != 0

    /** "United States", "Indian Ocean", "Mediterranean Sea"… as the website's tracker names places. */
    fun placeName(latitude: Double, longitude: Double): String {
        val index = cell(latitude, longitude)
        return if (index != 0) names.getOrNull(index - 1) ?: "land" else oceanName(latitude, longitude)
    }

    /** "Over the Indian Ocean", "Over Niger", "Over the United States". */
    fun overText(latitude: Double, longitude: Double): String {
        val place = placeName(latitude, longitude)
        val takesThe = place.startsWith("United ") || place in NAMES_WITH_THE ||
            listOf("Ocean", "Sea", "Gulf", "Islands", "Republic", "Territory", "Lands").any { place.endsWith(it) } ||
            place.startsWith("Gulf of") || place.startsWith("Bay of") || place.startsWith("Sea of")
        return if (takesThe && !place.startsWith("the ")) "Over the $place" else "Over $place"
    }

    private val NAMES_WITH_THE = setOf(
        "Netherlands", "Philippines", "Bahamas", "Gambia", "Maldives", "Comoros", "Seychelles", "DR Congo", "Congo"
    )

    private fun box(la: Double, lo: Double, a: Double, b: Double, c: Double, d: Double) = la in a..b && lo in c..d

    /** The website tracker's sea and ocean boxes, in the same order. */
    fun oceanName(la: Double, lo: Double): String = when {
        box(la, lo, 30.0, 46.0, -6.0, 36.5) -> "Mediterranean Sea"
        box(la, lo, 40.5, 47.0, 27.0, 42.0) -> "Black Sea"
        box(la, lo, 36.0, 47.5, 46.0, 55.0) -> "Caspian Sea"
        box(la, lo, 10.5, 15.5, 43.0, 51.5) -> "Gulf of Aden"
        box(la, lo, 12.0, 30.0, 32.0, 43.5) -> "Red Sea"
        box(la, lo, 23.0, 30.5, 47.5, 57.0) -> "Persian Gulf"
        box(la, lo, 34.0, 52.0, 127.0, 142.5) -> "Sea of Japan"
        box(la, lo, 0.0, 23.0, 105.0, 121.0) -> "South China Sea"
        box(la, lo, 18.0, 31.0, -98.0, -81.0) -> "Gulf of Mexico"
        box(la, lo, 9.0, 22.0, -88.0, -59.5) -> "Caribbean Sea"
        box(la, lo, 51.0, 66.0, -95.0, -76.0) -> "Hudson Bay"
        box(la, lo, 53.5, 66.0, 9.0, 30.0) -> "Baltic Sea"
        box(la, lo, 51.0, 61.0, -4.0, 9.0) -> "North Sea"
        box(la, lo, 5.0, 23.0, 80.0, 95.0) -> "Bay of Bengal"
        box(la, lo, 0.0, 26.0, 51.0, 77.0) -> "Arabian Sea"
        box(la, lo, -47.0, -30.0, 147.0, 175.0) -> "Tasman Sea"
        box(la, lo, -25.0, -9.0, 142.0, 162.0) -> "Coral Sea"
        box(la, lo, 46.0, 62.0, 135.0, 163.0) -> "Sea of Okhotsk"
        box(la, lo, 52.0, 66.0, 163.0, 180.0) || box(la, lo, 52.0, 66.0, -180.0, -157.0) -> "Bering Sea"
        la > 66.0 -> "Arctic Ocean"
        la < -60.0 -> "Southern Ocean"
        lo >= 20.0 && lo < 147.0 && la < 31.0 && !(la > -8.0 && lo > 100.0) -> "Indian Ocean"
        la < 10.0 && lo >= -70.0 && lo < 20.0 -> "Atlantic Ocean"
        la >= 10.0 && lo >= -83.0 && lo < 20.0 -> "Atlantic Ocean"
        else -> "Pacific Ocean"
    }
}
