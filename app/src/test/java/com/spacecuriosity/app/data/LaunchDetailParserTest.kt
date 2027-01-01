package com.spacecuriosity.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchDetailParserTest {
    // Shaped like a Launch Library 2.3.0 "detailed" record as the AWS mirror publishes it (fields trimmed).
    private val falcon = """
        {
          "id": "1c2d3e4f-0000-4000-8000-000000000001",
          "name": "Falcon 9 Block 5 | Crew-14",
          "last_updated": "2026-12-08T10:00:00Z",
          "net": "2026-12-10T14:00:00Z",
          "net_precision": {"id": 1, "name": "Minute", "abbrev": "MIN"},
          "window_start": "2026-12-10T13:50:00Z",
          "window_end": "2026-12-10T14:20:00Z",
          "webcast_live": false,
          "status": {"id": 1, "name": "Go for Launch", "abbrev": "Go", "description": "ready"},
          "image": {"id": 9, "image_url": "https://images.example.org/f9.jpg", "credit": "SpaceX", "license": {"id": 1}},
          "launch_service_provider": {
            "id": 121, "name": "SpaceX", "abbrev": "SpX", "founding_year": 2002,
            "type": {"id": 3, "name": "Commercial"},
            "country": [{"id": 2, "name": "United States of America"}],
            "description": "Space launch company.",
            "url": "https://ll.example.org/agencies/121/", "featured": true,
            "logo": {"image_url": "https://images.example.org/spacex-logo.png"}
          },
          "rocket": {
            "id": 1,
            "configuration": {
              "name": "Falcon 9", "full_name": "Falcon 9 Block 5", "active": true,
              "image": {"image_url": "https://images.example.org/f9-config.jpg"},
              "length": 70.0, "diameter": 3.65, "launch_mass": 549, "to_thrust": 7607,
              "leo_capacity": 22800, "gto_capacity": 8300, "max_stage": 2, "maiden_flight": "2018-05-11",
              "total_launch_count": 520, "successful_launches": 519, "consecutive_successful_launches": 300,
              "description": "Not kept."
            },
            "launcher_stage": [{
              "id": 1, "type": "Core", "reused": true, "launcher_flight_number": 8,
              "launcher": {"serial_number": "B1095", "flights": 8, "is_placeholder": false},
              "landing": {"attempt": true, "success": null,
                "landing_location": {"name": "A Shortfall of Gravitas", "abbrev": "ASOG"},
                "type": {"name": "Autonomous Spaceport Drone Ship", "abbrev": "ASDS"}}
            }],
            "spacecraft_stage": [{
              "destination": "International Space Station",
              "spacecraft": {"name": "Crew Dragon Endeavour", "serial_number": "C206", "is_placeholder": false,
                "spacecraft_config": {"name": "Crew Dragon 2"}},
              "launch_crew": [
                {"role": {"role": "Spacecraft Commander"}, "astronaut": {"name": "Kayla Barron"}},
                {"role": {"role": "Pilot"}, "astronaut": {"name": "Jane Doe"}}
              ]
            }]
          },
          "mission": {
            "name": "Crew-14", "type": "Human Exploration",
            "description": "Crew rotation flight to the ISS.",
            "orbit": {"name": "Low Earth Orbit", "abbrev": "LEO"},
            "vid_urls": [{"url": "https://www.youtube.com/watch?v=b", "title": "Backup", "priority": 20, "live": false}]
          },
          "pad": {
            "name": "Launch Complex 39A", "latitude": "28.608", "longitude": -80.604,
            "map_image": "https://images.example.org/39a-map.jpg", "wiki_url": "https://en.wikipedia.org/wiki/LC-39A",
            "total_launch_count": 200,
            "location": {"name": "Kennedy Space Center, FL, USA"}
          },
          "vid_urls": [
            {"url": "https://www.youtube.com/watch?v=a", "title": "Main stream", "publisher": "SpaceX", "priority": 10, "live": true},
            {"url": "http://insecure.example.org/v", "title": "Skipped", "priority": 1}
          ],
          "orbital_launch_attempt_count": 7500,
          "orbital_launch_attempt_count_year": 301,
          "agency_launch_attempt_count": 600,
          "agency_launch_attempt_count_year": 170,
          "pad_launch_attempt_count": 201,
          "location_launch_attempt_count": 250
        }
    """.trimIndent()

    private val longMarch = """
        {
          "id": "269aaac7-0000-4000-8000-000000000002",
          "name": "Long March 4B | Unknown Payload",
          "net": "2026-12-09T23:25:00Z",
          "net_precision": {"name": "Hour", "abbrev": "HR"},
          "window_start": "2026-12-09T23:19:00Z",
          "window_end": "2026-12-09T23:41:00Z",
          "status": {"name": "Go for Launch", "abbrev": "Go"},
          "launch_service_provider": {"name": "China Aerospace Science and Technology Corporation", "abbrev": "CASC",
            "type": {"name": "Government"}, "country": [{"name": "China"}]},
          "rocket": {
            "configuration": {"name": "Long March 4B", "full_name": "Long March 4B", "active": true,
              "length": 44.1, "diameter": 3.35, "launch_mass": 249.0, "to_thrust": 2961.0,
              "leo_capacity": 4200.0, "gto_capacity": 1500.0, "max_stage": 3, "maiden_flight": "1999-05-10",
              "launch_cost": null, "total_launch_count": 59, "successful_launches": 58,
              "consecutive_successful_launches": 39},
            "launcher_stage": [{"type": "Core", "launcher": {"serial_number": "Unknown", "is_placeholder": true}, "landing": null}],
            "spacecraft_stage": []
          },
          "mission": {"name": "Unknown Payload", "type": "Unknown", "description": "Details TBD.",
            "orbit": {"name": "Unknown", "abbrev": "N/A"}, "vid_urls": []},
          "pad": {"name": "Launch Area 4 (SLS-2 / 603)", "latitude": null, "longitude": null,
            "location": {"name": "Jiuquan Satellite Launch Center, People's Republic of China"}},
          "vid_urls": [],
          "orbital_launch_attempt_count": 7461,
          "orbital_launch_attempt_count_year": 288,
          "agency_launch_attempt_count": 631,
          "agency_launch_attempt_count_year": 61,
          "pad_launch_attempt_count": 141,
          "location_launch_attempt_count": 306
        }
    """.trimIndent()

    private fun parse(json: String) = LaunchDetailParser.parse(JSONObject(json))!!

    @Test
    fun readsTheFullRecord() {
        val launch = parse(falcon)
        assertEquals("Falcon 9 Block 5", launch.rocketName)
        assertEquals("Crew-14", launch.missionName)
        assertEquals(TimePrecision.EXACT, launch.precision)
        assertEquals(IsoTime.parseMillis("2026-12-10T14:00:00Z"), launch.netMillis)
        assertEquals("https://images.example.org/f9.jpg", launch.imageUrl)

        val provider = launch.provider!!
        assertEquals("SpaceX", provider.name)
        assertEquals("Commercial", provider.type)
        assertEquals("United States of America", provider.countries)
        assertEquals("https://images.example.org/spacex-logo.png", provider.logoUrl)

        val rocket = launch.rocket!!
        assertEquals(520, rocket.totalLaunches)
        assertEquals(519, rocket.successfulLaunches)
        assertEquals(300, rocket.consecutiveSuccesses)
        assertEquals(70.0, rocket.lengthMeters!!, 0.0)
        assertEquals(2, rocket.stages)
        assertEquals("https://images.example.org/f9-config.jpg", rocket.imageUrl)

        val booster = launch.boosters.single()
        assertEquals("B1095", booster.serial)
        assertEquals(8, booster.flightNumber)
        assertEquals(true, booster.reused)
        assertEquals(true, booster.landingAttempt)
        assertNull(booster.landingSuccess)
        assertEquals("A Shortfall of Gravitas", booster.landingLocation)

        val craft = launch.spacecraft.single()
        assertEquals("Crew Dragon Endeavour", craft.name)
        assertEquals("International Space Station", craft.destination)
        assertEquals(listOf("Kayla Barron", "Jane Doe"), craft.crew.map { it.name })
        assertEquals("Spacecraft Commander", craft.crew.first().role)

        val pad = launch.pad!!
        assertEquals(28.608, pad.latitude!!, 0.0001)
        assertEquals(-80.604, pad.longitude!!, 0.0001)
        assertEquals("Kennedy Space Center, FL, USA", pad.location)

        assertEquals(301, launch.counts.orbitalThisYear)
        assertEquals(170, launch.counts.providerThisYear)
        assertEquals(201, launch.counts.padAllTime)

        // Live stream first, insecure links dropped, mission links merged in.
        assertEquals(listOf("https://www.youtube.com/watch?v=a", "https://www.youtube.com/watch?v=b"), launch.videos.map { it.url })
        assertEquals("Human Exploration", launch.mission!!.type)
        assertEquals("Low Earth Orbit", launch.mission!!.orbit)
    }

    @Test
    fun slimRecordReadsTheSameAndDropsUnusedFields() {
        val full = JSONObject(falcon)
        val slim = LaunchDetailParser.slim(full)
        assertEquals(LaunchDetailParser.parse(full), LaunchDetailParser.parse(slim))
        val provider = slim.getJSONObject("launch_service_provider")
        assertTrue(provider.has("description"))
        assertFalse(provider.has("url"))
        assertFalse(provider.has("featured"))
        assertFalse(slim.getJSONObject("rocket").getJSONObject("configuration").has("description"))
        assertTrue(slim.toString().length < falcon.length)
    }

    @Test
    fun unknownDetailsStayHidden() {
        val launch = parse(longMarch)
        assertEquals(TimePrecision.HOUR, launch.precision)
        assertNull(launch.mission!!.description)
        assertNull(launch.mission!!.orbit)
        assertNull(launch.mission!!.type)
        assertTrue(launch.boosters.isEmpty())
        assertTrue(launch.spacecraft.isEmpty())
        assertTrue(launch.videos.isEmpty())
        assertNull(launch.pad!!.latitude)
        assertEquals(61, launch.counts.providerThisYear)
        assertEquals(288, launch.counts.orbitalThisYear)
        assertEquals(58, launch.rocket!!.successfulLaunches)
    }

    @Test
    fun recordsWithoutIdOrNameAreSkipped() {
        assertNull(LaunchDetailParser.parse(JSONObject("""{"name": "No id"}""")))
        assertNull(LaunchDetailParser.parse(JSONObject("""{"id": "abc", "name": null}""")))
    }

    @Test
    fun precisionNames() {
        assertEquals(TimePrecision.EXACT, LaunchDetailParser.precisionOf("Second"))
        assertEquals(TimePrecision.HOUR, LaunchDetailParser.precisionOf("Hour"))
        assertEquals(TimePrecision.DAY, LaunchDetailParser.precisionOf("Day"))
        assertEquals(TimePrecision.DAY, LaunchDetailParser.precisionOf("Morning (local)"))
        assertEquals(TimePrecision.COARSE, LaunchDetailParser.precisionOf("Month"))
        assertEquals(TimePrecision.DAY, LaunchDetailParser.precisionOf(null))
    }
}

class LaunchClockTest {
    private val net = 1_000_000_000_000L

    @Test
    fun countdownStates() {
        assertEquals(
            LaunchMoment.Countdown(3_600_000L),
            LaunchClock.moment("Go for Launch", "Go", TimePrecision.EXACT, net, net - 3_600_000L)
        )
        assertEquals(
            LaunchMoment.Approximate(3_300_000L),
            LaunchClock.moment("Go for Launch", "Go", TimePrecision.HOUR, net, net - 3_300_000L)
        )
        assertEquals(
            LaunchMoment.DateOnly(TimePrecision.COARSE),
            LaunchClock.moment("To Be Determined", "TBD", TimePrecision.COARSE, net, net - 86_400_000L)
        )
        assertEquals(
            LaunchMoment.InFlight(192_000L),
            LaunchClock.moment("Launch in Flight", "In Flight", TimePrecision.EXACT, net, net + 192_000L)
        )
        assertEquals(
            LaunchMoment.AwaitingResult(60_000L),
            LaunchClock.moment("Go for Launch", "Go", TimePrecision.EXACT, net, net + 60_000L)
        )
        // Like the website, no countdown to a time that is not confirmed yet.
        assertEquals(
            LaunchMoment.DateOnly(TimePrecision.EXACT),
            LaunchClock.moment("To Be Confirmed", "TBC", TimePrecision.EXACT, net, net - 3_600_000L)
        )
        assertEquals(LaunchMoment.OnHold, LaunchClock.moment("On Hold", "Hold", TimePrecision.EXACT, net, net - 1L))
        assertEquals(
            LaunchMoment.Result(LaunchOutcome.SUCCESS),
            LaunchClock.moment("Launch Successful", "Success", TimePrecision.EXACT, net, net + 1L)
        )
        assertEquals(
            LaunchMoment.Result(LaunchOutcome.PARTIAL),
            LaunchClock.moment("Launch was a Partial Failure", "Partial Failure", TimePrecision.EXACT, net, net + 1L)
        )
        assertEquals(
            LaunchMoment.Result(LaunchOutcome.FAILURE),
            LaunchClock.moment("Launch Failure", "Failure", TimePrecision.EXACT, net, net + 1L)
        )
    }

    @Test
    fun approximateLabels() {
        assertEquals("About 1 hour", LaunchClock.approximateLabel(55 * 60_000L))
        assertEquals("About 5 hours", LaunchClock.approximateLabel(5 * 3_600_000L))
        assertEquals("About 3 days", LaunchClock.approximateLabel(72 * 3_600_000L))
        assertEquals("About 10 minutes", LaunchClock.approximateLabel(10 * 60_000L))
        assertEquals("About 5 minutes", LaunchClock.approximateLabel(60_000L))
    }

    @Test
    fun tilesAddDaysOnlyWhenNeeded() {
        assertEquals(listOf(0L to "hours", 55L to "min", 26L to "sec"), LaunchClock.parts(55 * 60_000L + 26_000L))
        assertEquals("days", LaunchClock.parts(2 * 86_400_000L).first().second)
    }

    @Test
    fun providerLabelsMatchTheAlerts() {
        assertEquals("SpaceX", LaunchFormat.providerLabel("SpaceX", "SpX"))
        assertEquals("Rocket Lab", LaunchFormat.providerLabel("Rocket Lab", "RL"))
        assertEquals("United Launch Alliance", LaunchFormat.providerLabel("United Launch Alliance", "ULA"))
        assertEquals("CASC", LaunchFormat.providerLabel("China Aerospace Science and Technology Corporation", "CASC"))
        assertEquals("ROSCOSMOS", LaunchFormat.providerLabel("Russian Federal Space Agency (ROSCOSMOS)", "RFSA"))
        assertEquals("A Very Long Launch Company Name Without Code", LaunchFormat.providerLabel("A Very Long Launch Company Name Without Code", null))
    }

    @Test
    fun formatting() {
        assertEquals("44.1", LaunchFormat.number(44.1))
        assertEquals("249", LaunchFormat.number(249.0))
        assertEquals("4,200", LaunchFormat.number(4200.0))
        assertEquals("1st", LaunchFormat.ordinal(1))
        assertEquals("12th", LaunchFormat.ordinal(12))
        assertEquals("22nd", LaunchFormat.ordinal(22))
        assertEquals("288th", LaunchFormat.ordinal(288))
        assertEquals("7,461st", LaunchFormat.ordinal(7461))
        assertNotNull(LaunchFormat.number(3.35))
    }
}
