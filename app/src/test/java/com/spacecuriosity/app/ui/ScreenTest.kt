package com.spacecuriosity.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.spacecuriosity.app.data.Astronaut
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.LaunchStatistics
import com.spacecuriosity.app.data.STATION_FEED
import com.spacecuriosity.app.data.StatPeriod
import com.spacecuriosity.app.data.StationParser
import com.spacecuriosity.app.data.statRow
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
        show {
            var focus by remember { mutableStateOf("iss") }
            StationContent(focus, { focus = it }, stations[focus], false, crew, now, {}, {}, {}, {})
        }
        rule.onNodeWithText("Crew-13 · Crew Dragon Grace").assertIsDisplayed()
        rule.onNodeWithText("Expedition 75 · 2 crew · 4 spacecraft docked").assertIsDisplayed()
        rule.onNodeWithText("Zarya").performClick()
        rule.onNodeWithText("The first piece of the station in orbit.", substring = true).assertIsDisplayed()
        picture("station-iss")
        rule.onNodeWithText("Tiangong").performClick()
        rule.onNodeWithText("Shenzhou-24").assertIsDisplayed()
        picture("station-tiangong")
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
}
