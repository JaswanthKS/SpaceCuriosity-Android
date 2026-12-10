package com.spacecuriosity.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AgencyBuilderTest {
    private val now = IsoTime.parseMillis("2026-12-10T00:00:00Z")!!

    private fun launch(
        id: String,
        net: String,
        provider: String = """{"id": 121, "name": "SpaceX", "abbrev": "SpX", "founding_year": 2002,
            "description": "Launch company.", "administrator": "CEO: Elon Musk", "spacecraft": "Dragon",
            "total_launch_count": 720, "consecutive_successful_launches": 300,
            "info_url": "https://www.spacex.com", "wiki_url": "https://en.wikipedia.org/wiki/SpaceX",
            "logo": {"image_url": "https://images.example.org/logo.png"}}""",
        rocket: String = "Falcon 9 Block 5",
        rocketImage: String = "https://images.example.org/f9.jpg",
        pad: String = "Space Launch Complex 40",
        location: String = "Cape Canaveral SFS, FL, USA",
        status: String = "Go for Launch",
        abbrev: String = "Go",
        countYear: Int = 127
    ): LaunchDetail = LaunchDetailParser.parse(
        JSONObject(
            """{"id": "$id", "name": "$rocket | Mission $id", "net": "$net",
                "net_precision": {"name": "Minute"},
                "status": {"name": "$status", "abbrev": "$abbrev"},
                "launch_service_provider": $provider,
                "rocket": {"configuration": {"name": "$rocket", "full_name": "$rocket",
                    "image": {"image_url": "$rocketImage"}, "total_launch_count": 600}},
                "pad": {"name": "$pad", "latitude": 28.56, "longitude": -80.57, "location": {"name": "$location"}},
                "agency_launch_attempt_count_year": $countYear}"""
        )
    )!!

    private val casc = """{"id": 88, "name": "China Aerospace Science and Technology Corporation", "abbrev": "CASC"}"""

    @Test
    fun buildsOneCompanyFromItsLaunches() {
        val launches = listOf(
            launch("b", "2026-12-14T10:00:00Z", countYear = 128),
            launch("a", "2026-12-10T14:00:00Z", countYear = 127),
            launch("c", "2026-12-20T10:00:00Z", rocket = "Falcon Heavy", rocketImage = "https://images.example.org/fh.jpg",
                pad = "Launch Complex 39A", location = "Kennedy Space Center, FL, USA", countYear = 129),
            launch("d", "2026-12-11T03:10:00Z", provider = casc, rocket = "Long March 4B", countYear = 62),
            launch("e", "2026-12-09T12:00:00Z", status = "Launch Successful", abbrev = "Success", countYear = 126)
        )
        val profile = AgencyBuilder.build("id:121", launches, now, ZoneOffset.UTC)!!

        assertEquals("SpaceX", profile.provider.label)
        assertEquals(listOf("a", "b", "c"), profile.upcoming.map { it.id })
        // The next launch this year is SpaceX's 127th of 2026, so 126 have flown.
        assertEquals(126, profile.launchesThisYear)
        assertEquals(2026, profile.year)
        assertEquals(listOf("Falcon 9 Block 5", "Falcon Heavy"), profile.rockets.map { it.name })
        assertEquals(listOf("Space Launch Complex 40", "Launch Complex 39A"), profile.sites.map { it.name })
        assertEquals(listOf("Dragon"), profile.spacecraft)
        assertEquals("https://images.example.org/f9.jpg", profile.heroImageUrl)
        assertEquals("CEO: Elon Musk", profile.provider.administrator)
        assertEquals(720, profile.provider.totalLaunches)
        assertEquals("https://www.spacex.com", profile.provider.websiteUrl)
    }

    @Test
    fun matchesByNameForArchiveLaunches() {
        val launches = listOf(launch("a", "2026-12-10T14:00:00Z"))
        assertTrue(AgencyBuilder.build("name:spacex", launches, now, ZoneOffset.UTC) != null)
        assertNull(AgencyBuilder.build("name:Rocket Lab", launches, now, ZoneOffset.UTC))
    }

    @Test
    fun noYearCountWhenTheNextLaunchIsNextYear() {
        val launches = listOf(launch("a", "2027-01-05T14:00:00Z", countYear = 1))
        val profile = AgencyBuilder.build("id:121", launches, now, ZoneOffset.UTC)!!
        assertNull(profile.launchesThisYear)
    }

    @Test
    fun longNamesUseTheirCode() {
        val launches = listOf(launch("d", "2026-12-11T03:10:00Z", provider = casc, rocket = "Long March 4B"))
        val profile = AgencyBuilder.build("id:88", launches, now, ZoneOffset.UTC)!!
        assertEquals("CASC", profile.provider.label)
        assertEquals("id:88", profile.provider.key)
    }
}
