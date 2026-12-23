package com.spacecuriosity.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The station feed as published on Dec 21, 2026 (shortened). */
internal const val STATION_FEED = """{"schema":1,"fetched_at":1797904273,
 "configurations":{"iss":{"updated":1797904273,"crew_count":7,"ports":[{"port":"Harmony forward","vehicle":{"name":"Old","docked":"2026-10-01T00:00:00Z"}}]}},
 "browser_view":{"updated":1797904273,
  "dockings":{
   "iss":{"updated":1797904273,"crew_count":7,"expedition":"Expedition 75","ports":[
    {"port":"Harmony zenith","vehicle":{"name":"Crew Dragon Grace","family":"Crew Dragon 2","mission":"Falcon 9 Block 5 | Crew-13","operator":"SpaceX","docked":"2026-12-21T12:08:00Z"}},
    {"port":"Node 2 forward","vehicle":null},
    {"port":"Harmony forward","vehicle":null},
    {"port":"Harmony nadir","vehicle":null},
    {"port":"Rassvet nadir","vehicle":{"name":"Progress MS-36","family":"Progress-MS","mission":"Soyuz 2.1b | Progress MS-36 (97P)","operator":"Russian Federal Space Agency (ROSCOSMOS)","docked":"2026-11-26T12:08:00Z"}},
    {"port":"Unity nadir","vehicle":{"name":"Cygnus XL · CRS-25","family":"Cygnus XL","mission":"Northrop Grumman CRS-25","operator":"Northrop Grumman","docked":"2026-12-01T10:37:00Z"}},
    {"port":"Prichal nadir","vehicle":{"name":"Soyuz MS-29","family":"Soyuz MS","mission":"Soyuz 2.1a | Soyuz MS-29","operator":"Russian Federal Space Agency (ROSCOSMOS)","docked":"2026-07-14T17:52:00Z"}}]},
   "tiangong":{"updated":1797904273,"crew_count":3,"ports":[
    {"port":"Tianhe aft","vehicle":{"name":"Tianzhou-10","family":"Tianzhou","mission":"Long March 7 | Tianzhou-10","operator":"China Aerospace Science and Technology Corporation","docked":"2026-05-11T05:11:00Z"}},
    {"port":"Tianhe forward","vehicle":{"name":"Shenzhou 24","family":"Shenzhou","mission":"Long March 2F/G | Shenzhou 24","operator":"China National Space Administration","docked":"2026-11-25T03:56:00Z"}},
    {"port":"Tianhe nadir","vehicle":null}]}},
  "activity":{"iss":{"events":[
    {"type":"Docked","display_type":"Berthed","name":"Cygnus XL · CRS-25","port":"Unity nadir","timestamp":1796121420},
    {"type":"Docked","name":"Crew Dragon Grace","port":"Harmony zenith","timestamp":1797854880},
    {"type":"Undocked","name":"Crew Dragon Grace","port":"Harmony forward","timestamp":1797852000}]}}}}"""

class StationParserTest {
    private val stations = StationParser.parse(JSONObject(STATION_FEED))
    private val iss = stations.getValue("iss")

    @Test fun usesTheWebsitesViewWithItsCorrections() {
        assertEquals(4, iss.occupied.size)
        val dragon = iss.occupied.first()
        assertEquals("Harmony zenith", dragon.name)
        assertEquals("Crew-13 · Crew Dragon Grace", dragon.vehicle!!.name)
        assertEquals("Crew", dragon.vehicle.kind)
    }

    @Test fun namesKindsAndOperators() {
        val byPort = iss.ports.associateBy { it.name }
        assertEquals("Progress MS-36", byPort.getValue("Rassvet nadir").vehicle!!.name)
        assertEquals("Cargo", byPort.getValue("Rassvet nadir").vehicle!!.kind)
        assertEquals("Roscosmos", byPort.getValue("Rassvet nadir").vehicle!!.operator)
        assertEquals("Cygnus XL · CRS-25", byPort.getValue("Unity nadir").vehicle!!.name)
        assertTrue(byPort.getValue("Unity nadir").vehicle!!.berthed)
        assertEquals("Crew", byPort.getValue("Prichal nadir").vehicle!!.kind)
        val tiangong = stations.getValue("tiangong").occupied.map { it.vehicle!! }
        assertEquals(listOf("Tianzhou-10", "Shenzhou-24"), tiangong.map { it.name })
        assertEquals(listOf("Cargo", "Crew"), tiangong.map { it.kind })
        assertTrue(tiangong.all { it.operator == "CMSA" })
        assertEquals("CRS-36 · Cargo Dragon", VehicleNames.display("Cargo Dragon", "Falcon 9 | CRS-2 SpX-36"))
        assertEquals("Cargo", VehicleNames.kind("Dragon C211", "Dragon 2", "Falcon 9 | CRS-2 SpX-35"))
        assertEquals("Cargo", VehicleNames.kind("Starliner", "Starliner", "Atlas V | Starliner-1"))
    }

    @Test fun everyKnownShipHasItsModel() {
        assertEquals(listOf("crew-dragon", "progress", "cygnus", "soyuz"), iss.occupied.map { it.vehicle!!.model })
        assertEquals(listOf("tianzhou", "shenzhou"), stations.getValue("tiangong").occupied.map { it.vehicle!!.model })
        assertEquals("cargo-dragon", VehicleNames.model("Dragon C211", "Dragon 2", "Falcon 9 | CRS-2 SpX-35"))
        assertEquals("dream-chaser", VehicleNames.model("Tenacity", "Dream Chaser Cargo System", "Vulcan | SNC Demo-1"))
        assertEquals("htv-x", VehicleNames.model("HTV-X2", "HTV-X", "H3-24W | HTV-X2"))
        assertEquals(null, VehicleNames.model("New ship", "", "Soyuz 2.1b | New ship"))
    }

    @Test fun openPortsLeaveOutModuleJoints() {
        assertEquals(listOf("Harmony forward", "Harmony nadir"), iss.open.map { it.name })
    }

    @Test fun eventsAreNewestFirst() {
        assertEquals(listOf("Docked", "Undocked", "Berthed"), iss.events.map { it.label })
    }

    @Test fun fallsBackToTheSnapshotAndRejectsAnEmptyFeed() {
        val root = JSONObject(STATION_FEED).apply { remove("browser_view") }
        assertEquals("Old", StationParser.parse(root).getValue("iss").occupied.single().vehicle!!.name)
        assertThrows(IllegalArgumentException::class.java) { StationParser.parse(JSONObject("""{"schema":1}""")) }
    }

    @Test fun lateAfterSevenHours() {
        assertFalse(iss.isLate(iss.updatedAtMillis + 6 * 3_600_000L))
        assertTrue(iss.isLate(iss.updatedAtMillis + 8 * 3_600_000L))
    }

    @Test fun everyModuleHasAValidLaunchDate() {
        assertEquals(16, StationModules.of("iss").size)
        assertEquals(3, StationModules.of("tiangong").size)
        (StationModules.of("iss") + StationModules.of("tiangong")).forEach { java.time.LocalDate.parse(it.launched) }
    }
}
