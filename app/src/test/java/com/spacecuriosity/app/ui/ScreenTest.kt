package com.spacecuriosity.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.spacecuriosity.app.data.LaunchReason
import com.spacecuriosity.app.data.Astronaut
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.LaunchStatistics
import com.spacecuriosity.app.data.OrbitElements
import com.spacecuriosity.app.data.STATION_FEED
import com.spacecuriosity.app.data.StationElements
import com.spacecuriosity.app.data.StatPeriod
import com.spacecuriosity.app.data.StationParser
import com.spacecuriosity.app.data.statRow
import com.spacecuriosity.app.orbit.EarthMap
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant

/** Draws the native pages with sample data, checks what they say and saves pictures in app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-420dpi", application = android.app.Application::class)
class ScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.parse("2026-12-22T04:00:00Z").toEpochMilli()
    private val iss = "International Space Station"
    private val crew = CrewSummary(
        4, now, 2, 2,
        listOf(
            Astronaut("Jessica Watkins", iss, "Expedition 75", "United States", null),
            Astronaut("Pyotr Dubrov", iss, "Expedition 75", "Russia", null),
            Astronaut("Zhu Yangzhu", "Tiangong space station", "Shenzhou 23 · year-long stay", "China", null),
            Astronaut("Tang Hongbo", "Tiangong space station", "Shenzhou 24", "China", null)
        )
    )

    private fun show(content: @Composable () -> Unit) = rule.setContent { SpaceCuriosityTheme(content) }

    private fun picture(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }

    @Test fun stationShowsDockingsCrewAndModules() {
        val stations = StationParser.parse(JSONObject(STATION_FEED))
        var opened: Pair<String, String?>? = null
        show {
            var focus by remember { mutableStateOf("iss") }
            StationContent(focus, { focus = it }, stations[focus], false, crew, now, {}, {}, {}, {}) { station, port -> opened = station to port }
        }
        rule.onNodeWithText("Explore in 3D").performClick()
        assertEquals("iss" to null, opened)
        rule.onNodeWithText("Progress MS-36").performClick()
        assertEquals("iss" to "Rassvet nadir", opened)
        rule.onNodeWithText("Crew-13 · Crew Dragon Grace").assertIsDisplayed()
        rule.onNodeWithText("Expedition 75 · 2 crew · 4 spacecraft docked").assertIsDisplayed()
        rule.onNodeWithText("Zarya").performClick()
        rule.onNodeWithText("The first piece of the station in orbit.", substring = true).assertIsDisplayed()
        picture("station-iss")
        rule.onNodeWithText("Tiangong").performClick()
        rule.onNodeWithText("Shenzhou-24").assertIsDisplayed()
        picture("station-tiangong")
    }

    @Test fun homeStationsShowTheLiveNumbers() {
        val stations = StationParser.parse(JSONObject(STATION_FEED))
        var opened: String? = null
        show { HomeStations(stations, crew, now) { opened = it } }
        rule.onNodeWithText("2 crew · 4 ships docked", substring = true).assertIsDisplayed()
        rule.onNodeWithText("2 crew · 2 ships docked", substring = true).assertIsDisplayed()
        picture("home-stations")
        rule.onNodeWithText("Tiangong").performClick()
        assertEquals("tiangong", opened)
    }

    @Test fun modelsPageOpensEachModel() {
        val opened = mutableListOf<String>()
        show { ModelsScreen({}, { opened += it }) }
        picture("models")
        listOf("James Webb", "Hubble", "ISS", "Tiangong", "Perseverance").forEach { rule.onNodeWithText(it).performClick() }
        assertEquals(listOf("webb", "hubble", "iss", "tiangong", "perseverance"), opened)
        rule.onNodeWithText("Rovers").performClick()
        rule.onNodeWithText("Curiosity").assertIsDisplayed()
        rule.onNodeWithText("James Webb").assertDoesNotExist()
        picture("models-rovers")
    }

    @Test fun exploreListsTheSpacecraftAndSkyPages() {
        var opened: SitePage? = null
        show { ExploreScreen({ opened = it }, {}, "", {}) }
        rule.onNodeWithText("Juno").assertIsDisplayed()
        rule.onNodeWithText("Eclipses").assertIsDisplayed()
        picture("explore")
        rule.onNodeWithText("Europa Clipper").performClick()
        assertEquals("/europa-clipper/", opened?.path)
    }

    @Test fun aFailedLaunchSaysWhatHappened() {
        show { FailureCard(LaunchReason("A booster lost thrust after liftoff.", "ULA", "https://example.org/x", now)) }
        rule.onNodeWithText("A booster lost thrust after liftoff.").assertIsDisplayed()
        rule.onNodeWithText("Source: ULA · Dec 22, 2026 ↗").assertIsDisplayed()
        picture("failure")
    }

    @Test fun stationWithoutDataSaysSo() {
        show { StationContent("iss", {}, null, false, null, now, {}, {}, {}, {}) }
        rule.onNodeWithText("Docking data is unavailable right now").assertIsDisplayed()
    }

    @Test fun crewIsGroupedByStation() {
        show { CrewContent(crew, false, {}, {}, {}) }
        rule.onNodeWithText("people in orbit now").assertIsDisplayed()
        rule.onNodeWithText("China · Shenzhou 23 · year-long stay").assertIsDisplayed()
        picture("crew")
    }

    @Test fun statisticsOpenACompany() {
        // Made-up launches with the archive's real yearly counts since 2000.
        val perYear = listOf(85, 59, 65, 63, 55, 56, 67, 68, 69, 79, 77, 98, 85, 88, 100, 89, 96, 97, 124, 114, 124, 160, 193, 235, 273, 341, 307)
        val rows = perYear.flatMapIndexed { index, total ->
            (0 until total).map { i ->
                val day = java.time.LocalDate.ofYearDay(2000 + index, 1 + i * 354 / total)
                val outcome = if (i % 23 == 5) "failure" else "success"
                when (i % 3) {
                    0 -> statRow("${day}T10:00:00Z", outcome)
                    1 -> statRow("${day}T11:00:00Z", outcome, "China Aerospace Science and Technology Corporation", 88, "Long March 2D", 7, "People's Republic of China", "Jiuquan Satellite Launch Center, People's Republic of China")
                    else -> statRow("${day}T12:00:00Z", outcome, "Rocket Lab", 147, "Electron", 26, "New Zealand", "Rocket Lab Launch Complex 1, Mahia Peninsula, New Zealand")
                }
            }
        }
        var opened: Int? = null
        show {
            var period by remember { mutableStateOf(StatPeriod.ALL) }
            StatisticsContent(LaunchStatistics.compute(rows, period, now), false, period, { period = it }, {}, {}, {}, { opened = it }, { _, _ -> })
        }
        picture("statistics-all")
        rule.onAllNodesWithText("SpaceX").onFirst().performClick()
        assertEquals(121, opened)
        rule.onNodeWithText("Running total").performClick()
        picture("statistics-running")
        rule.onNodeWithText("This year").performClick()
        rule.onNodeWithText("Launch attempts").assertIsDisplayed()
        picture("statistics-year")
    }

    @Test fun stationMapDrawsOnTheEarthPictures() {
        fun line(text: String) = text.padEnd(68).take(68).let { it + it.sumOf { c -> if (c.isDigit()) c.digitToInt() else if (c == '-') 1 else 0 } % 10 }
        val elements = OrbitElements(
            mapOf(
                "iss" to StationElements("iss",
                    line("1 25544U 98067A   26355.57619859  .00004169  00000+0  81143-4 0  999"),
                    line("2 25544  51.6323  92.6251 0006942 152.4222 207.7137 15.49941858600801"), now),
                "tiangong" to StationElements("tiangong",
                    line("1 48274U 21035A   26355.18317363  .00008484  00000+0  10848-3 0  999"),
                    line("2 48274  41.4699 265.5680 0005310  92.5325 267.6121 15.59363876322372"), now)
            ), now
        )
        // Built first, because another test may have left the Earth of a different minute.
        val earth = runBlocking { EarthMap.at(rule.activity, now / 60_000L) }!!
        show {
            Column {
                OrbitMap(elements, now, null, Modifier.fillMaxWidth().aspectRatio(2.48f))
                OrbitMap(elements, now, "iss", Modifier.fillMaxWidth().aspectRatio(.93f), follow = true)
                OrbitMap(elements, now, "tiangong", Modifier.fillMaxWidth().aspectRatio(.93f), follow = true)
            }
        }
        picture("map")
        // 04:00 UTC: midday in western Australia, night over the Sahara.
        fun brightness(latitude: Double, longitude: Double): Int {
            val pixel = earth.getPixel(((longitude + 180) / 360 * 1440).toInt(), ((80 - latitude) / 145 * 580).toInt())
            return (pixel shr 16 and 0xFF) + (pixel shr 8 and 0xFF) + (pixel and 0xFF)
        }
        assertTrue("Australia should be in daylight", brightness(-24.0, 124.0) > 200)
        assertTrue("The Sahara should be in the dark", brightness(23.0, 5.0) < 200)
    }
}
