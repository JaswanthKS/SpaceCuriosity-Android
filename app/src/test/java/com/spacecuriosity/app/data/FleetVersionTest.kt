package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FleetVersionTest {
    private fun rocket(id: Int, name: String, fullName: String, flights: Int, upcoming: Int) = FleetRocket(
        id = id, name = name, fullName = fullName, family = "Starship", imageUrl = null,
        stats = FleetStats(flights, flights, 0, 0, null, null, null, upcoming)
    )

    // SpaceX's file lists upcoming Starship flights under plain "Starship" while the flown versions have names
    private val plain = rocket(528, "Starship", "Starship", flights = 0, upcoming = 3)
    private val v3 = rocket(522, "Starship", "Starship V3", flights = 4, upcoming = 2)
    private val v2 = rocket(527, "Starship", "Starship V2", flights = 5, upcoming = 0)
    private val fleet = listOf(plain, v3, v2)

    @Test fun plainEntryBesideFlownVersionsIsVersionPending() {
        assertTrue(FleetStatus.versionPending(plain, fleet))
        assertEquals("3 upcoming · version not announced", FleetStatus.tileLine(plain, fleet, 0L))
    }

    @Test fun namedVersionsShowTheirLaunches() {
        assertFalse(FleetStatus.versionPending(v3, fleet))
        assertEquals("4 launches", FleetStatus.tileLine(v3, fleet, 0L))
    }

    @Test fun launchRowsCarryTheirRocketId() {
        val rows = LibraryParser.rows("""{"launches":[
            {"id":"a","name":"Starship | Flight 12","net":"2026-12-01T00:00:00Z","company_id":121,"rocket":"Starship V3","rocket_id":522},
            {"id":"b","name":"Falcon 9 | X","net":"2026-12-02T00:00:00Z","company_id":121,"rocket":"Falcon 9 Block 5"}]}""")
        assertEquals(522, rows[0].rocketId)
        assertEquals(null, rows[1].rocketId)
    }

    @Test fun aGenuinelyNewRocketStillSaysFirstFlightComing() {
        val newRocket = rocket(900, "Neutron", "Neutron", flights = 0, upcoming = 1)
        assertFalse(FleetStatus.versionPending(newRocket, listOf(newRocket)))
        assertEquals("First flight coming", FleetStatus.tileLine(newRocket, listOf(newRocket), 0L))
    }
}
