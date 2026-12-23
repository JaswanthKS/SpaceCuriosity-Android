package com.spacecuriosity.app.ui

import com.spacecuriosity.app.data.STATION_FEED
import com.spacecuriosity.app.data.StationParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

class Station3dTest {
    private val now = Instant.parse("2026-12-22T04:00:00Z").toEpochMilli()
    private val stations = StationParser.parse(JSONObject(STATION_FEED))
    private val assets = File("src/main/assets/station3d")

    private fun scene(focus: String, known: Boolean = true, at: Long = now) =
        Station3d.sceneJson(focus, stations[focus].takeIf { known }, 7, "Rassvet nadir", at, ZoneOffset.UTC)

    private fun JSONObject.items() = getJSONArray("items").let { list -> (0 until list.length()).map { list.getJSONObject(it) } }
    private fun JSONObject.lines() = getJSONArray("lines").let { list -> (0 until list.length()).map { list.getString(it) } }

    @Test fun sceneListsTheStationThenEachShipAtItsPort() {
        val scene = scene("iss")
        assertEquals("Rassvet nadir", scene.getString("select"))
        val items = scene.items()
        assertEquals(5, items.size)
        assertEquals(listOf("Expedition 75 · 7 crew · 4 spacecraft docked"), items[0].lines())
        assertEquals("Crew-13", items[1].getString("tag"))
        assertEquals("progress", items[2].getString("model"))
        assertEquals(listOf("Cargo · Roscosmos · Rassvet nadir", "Docked Nov 26 · 25 days"), items[2].lines())
        assertEquals("Berthed Dec 1 · 20 days", items[3].lines()[1])
    }

    @Test fun tiangongAlsoListsItsModules() {
        assertEquals(
            listOf("station", "Tianhe aft", "Tianhe forward", "Tianhe", "Wentian", "Mengtian"),
            scene("tiangong").items().map { it.getString("id") }
        )
    }

    @Test fun missingOrLateDataIsSaid() {
        val empty = scene("iss", known = false).items()
        assertEquals("Docking data is unavailable right now", empty.single().lines().last())
        assertEquals("The docked list may be out of date", scene("iss", at = now + 10 * 3_600_000L).items()[0].lines().last())
    }

    @Test fun onlyTheViewersFilesAreServed() {
        assertEquals("station3d/index.html", Station3d.assetPath(Station3d.PAGE_URL))
        assertNull(Station3d.assetPath("https://www.spacecuriosity.com/station3d/index.html"))
        assertNull(Station3d.assetPath("https://appassets.androidplatform.net/orbit/world-names.txt"))
        assertNull(Station3d.assetPath("https://appassets.androidplatform.net/station3d/../orbit/world-names.txt"))
        assertNull(Station3d.assetPath("https://appassets.androidplatform.net/station3d/%2e%2e/orbit/world-names.txt"))
    }

    @Test fun everyModelHasItsOwnPicture() {
        val ships = File(assets, "models").list()!!.map { it.removeSuffix(".glb") } - setOf("iss", "tiangong")
        assertEquals(13, ships.size)
        assertEquals(13, ships.mapNotNull(::shipPicture).toSet().size)
        assertNull(shipPicture(null))
    }

    @Test fun everyShipHasItsModelFileAndEveryPortAPlace() {
        val viewer = File(assets, "viewer.js").readText()
        stations.values.flatMap { it.occupied }.forEach { port ->
            assertTrue(port.name, "'${port.name.lowercase()}': {" in viewer)
            assertTrue(port.name, File(assets, "models/${port.vehicle!!.model}.glb").isFile)
        }
    }
}
