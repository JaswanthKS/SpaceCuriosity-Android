package com.spacecuriosity.app.orbit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The website tracker's Earth: NASA's day picture (Blue Marble) and city lights (Black Marble) blended along the
 * real sunset line. It covers 80° N to 65° S, where the stations fly, and is rebuilt once a minute at most.
 */
object EarthMap {
    const val TOP = 80.0
    const val BOTTOM = -65.0
    private const val WIDTH = 1440
    private const val HEIGHT = 580

    private val lock = Mutex()
    private var day: IntArray? = null
    private var night: IntArray? = null

    @Volatile private var picture: Bitmap? = null
    @Volatile private var pictureMinute = -1L

    /** The last picture made, to show at once while a fresh one is built. */
    fun peek(): Bitmap? = picture

    /** The Earth as lit at a minute; null when the pictures can't be read. */
    suspend fun at(context: Context, minute: Long): Bitmap? = withContext(Dispatchers.Default) {
        lock.withLock {
            picture?.takeIf { pictureMinute == minute }?.let { return@withLock it }
            runCatching {
                val dayPixels = day ?: load(context, "orbit/earth-day.jpg").also { day = it }
                val nightPixels = night ?: load(context, "orbit/earth-night.jpg").also { night = it }
                val sun = Sgp4.subsolarPoint(minute * 60_000L)
                Bitmap.createBitmap(blend(dayPixels, nightPixels, sun[0], sun[1]), WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            }.getOrNull()?.also {
                picture = it
                pictureMinute = minute
            } ?: picture
        }
    }

    private fun load(context: Context, name: String): IntArray {
        val full = context.applicationContext.assets.open(name).use { BitmapFactory.decodeStream(it) }
        val scaled = Bitmap.createScaledBitmap(full, WIDTH, HEIGHT, true)
        return IntArray(WIDTH * HEIGHT).also { scaled.getPixels(it, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }
    }

    /** 1 in full daylight, 0 at night, easing across twilight. */
    internal fun daylight(cosZenith: Double): Float {
        val k = ((cosZenith + 0.12) / 0.26).coerceIn(0.0, 1.0).toFloat()
        return k * k * (3 - 2 * k)
    }

    private fun blend(day: IntArray, night: IntArray, sunLatitude: Double, sunLongitude: Double): IntArray {
        val out = IntArray(WIDTH * HEIGHT)
        val sinSun = sin(Math.toRadians(sunLatitude))
        val cosSun = cos(Math.toRadians(sunLatitude))
        val hour = DoubleArray(WIDTH) { cos(Math.toRadians((it + .5) / WIDTH * 360.0 - 180.0 - sunLongitude)) }
        var q = 0
        for (row in 0 until HEIGHT) {
            val latitude = Math.toRadians(TOP - (row + .5) / HEIGHT * (TOP - BOTTOM))
            val a = sin(latitude) * sinSun
            val b = cos(latitude) * cosSun
            for (column in 0 until WIDTH) {
                val k = daylight(a + b * hour[column])
                val m = 1 - k
                val d = day[q]
                val glow = (night[q] shr 16 and 0xFF).let { if (it > 34) (it - 34) * 2.1f else 0f }
                val red = d shr 16 and 0xFF
                val green = d shr 8 and 0xFF
                val blue = d and 0xFF
                val r = red * .95f * k + (red * .27f + 4 + glow) * m
                val g = green * .97f * k + (green * .3f + 9 + glow * .8f) * m
                val u = (blue * 1.02f + 6) * k + (blue * .36f + 18 + glow * .45f) * m
                out[q++] = (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(u)
            }
        }
        return out
    }

    private fun channel(value: Float): Int = value.roundToInt().coerceIn(0, 255)
}
