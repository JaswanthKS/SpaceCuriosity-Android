package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class LaunchLibraryTest {
    private val now = IsoTime.parseMillis("2026-12-10T13:00:00Z")!!

    private val manifest = """{"schema":1,"generated_at_utc":"2026-12-10T13:13:26Z",
        "past":{"count":3,"years":{"1957":{"count":3,"sha":"7b5b1c0efb2b98ac"},"2026":{"count":294,"sha":"abc"}}},
        "upcoming":{"count":470,"sha":"d77a"},"companies":{"count":107,"sha":"28d5"}}"""

    private val year = """{"schema":1,"year":1957,"count":2,"launches":[
        {"id":"e3df2ecd-c239-472f-95e4-2b89b4f75800","name":"Sputnik 8K74PS | Sputnik 1","net":"1957-10-04T19:28:34Z",
         "precision":"Second","status":"Success","outcome":"success","company_id":66,"company":"Soviet Space Program",
         "company_abbrev":"CCCP","rocket":"Sputnik 8K74PS","mission":"Sputnik 1","pad":"1/5",
         "location":"Baikonur Cosmodrome, Republic of Kazakhstan","country":"Kazakhstan",
         "image":"https://img.example/s.jpg","slug":"sputnik-8k74ps-sputnik-1--e3df2ecd"},
        {"id":"b","name":"Vanguard | Test","net":"1957-12-06T16:44:35Z","precision":"Day","status":"Failure",
         "outcome":"failure","company":"US Navy","rocket":"Vanguard","pending":false},
        {"id":"no-date","name":"Broken"}]}"""

    private val company = """{"schema":1,"company":{"id":88,"name":"China Aerospace Science and Technology Corporation",
        "abbrev":"CASC","type":"Government","country":"China","description":"CASC text.","info_url":"https://casc.example"},
        "launches":{"flights":631,"success":615,"failure":12,"partial":4,"first":"1999-10-14T03:15:00Z",
          "last":"2026-12-09T23:27:00Z","next":"2026-12-11T03:10:00Z","upcoming":9,"this_year":61,"year":2026},
        "upcoming":["u1","u2"],
        "rockets":[
          {"id":1,"name":"Long March 4B","full_name":"Long March 4B","flights":59,"success":58,"failure":1,"partial":0,
           "first":"1999-05-10T01:33:00Z","last":"2026-12-09T23:27:00Z","next":"2026-12-11T03:10:00Z","upcoming":1,
           "image":"https://img.example/lm4b.jpg"},
          {"id":2,"name":"Long March 2E","full_name":"Long March 2E","flights":7,"success":5,"failure":2,"partial":0,
           "first":"1990-07-16T00:40:00Z","last":"1995-12-28T11:50:00Z","upcoming":0},
          {"id":3,"name":"Long March 10","full_name":"Long March 10","flights":0,"success":0,"failure":0,"partial":0,
           "next":"2027-12-31T00:00:00Z","upcoming":1}],
        "sites":[{"id":5,"name":"LC-9","location":"Taiyuan","latitude":38.8,"longitude":111.6,"flights":120,
          "success":119,"failure":1,"partial":0,"first":"1988-09-06T00:00:00Z","last":"2026-12-09T23:27:00Z","upcoming":2}]}"""

    @Test
    fun readsTheManifest() {
        val parsed = LibraryParser.manifest(manifest)
        assertEquals(3, parsed.pastCount)
        assertEquals(setOf(1957, 2026), parsed.years.keys)
        assertEquals("7b5b1c0efb2b98ac", parsed.years[1957])
        assertEquals("d77a", parsed.upcomingSha)
    }

    @Test
    fun readsRowsAndSkipsBrokenOnes() {
        val rows = LibraryParser.rows(year)
        assertEquals(2, rows.size)
        val sputnik = rows[0]
        assertEquals(-386310686000L, sputnik.netMillis)
        assertTrue(sputnik.precise)
        assertFalse(rows[1].precise)
        assertEquals("https://www.spacecuriosity.com/launches/sputnik-8k74ps-sputnik-1--e3df2ecd/", sputnik.articleUrl)
        assertEquals(66, sputnik.companyId)
        assertNull(rows[1].companyId)
        assertTrue(sputnik.matches(listOf("sputnik", "baikonur")))
        assertTrue(sputnik.matches(listOf("cccp")))
        assertFalse(sputnik.matches(listOf("sputnik", "falcon")))

        val past = LaunchLibrary.toPastLaunch(sputnik)
        assertEquals("success", past.outcome)
        assertEquals("Soviet Space Program", past.provider)
        assertEquals(sputnik.articleUrl, past.detailUrl)
    }

    @Test
    fun readsACompanyWithItsWholeFleet() {
        val parsed = LibraryParser.company(company)!!
        assertEquals("CASC", parsed.provider.label)
        assertEquals(88, parsed.provider.id)
        assertEquals(631, parsed.provider.totalLaunches)
        assertEquals(61, parsed.launchesThisYear)
        assertEquals(3, parsed.rockets.size)
        assertEquals(listOf("u1", "u2"), parsed.upcomingIds)
        assertEquals(38.8, parsed.sites[0].latitude!!, 0.0)
    }

    @Test
    fun aPassedPlaceholderDateIsNotAPastLaunch() {
        val rows = LibraryParser.rows("""{"launches":[
            {"id":"year","name":"Nebula-1 | Demo","net":"2026-12-31T00:00:00Z","precision":"Year","pending":true},
            {"id":"minute","name":"Falcon 9 | X","net":"2026-12-30T10:00:00Z","precision":"Minute","pending":true},
            {"id":"old","name":"Old | Test","net":"1960-12-31T00:00:00Z","precision":"Year","outcome":"success"}]}""")
        assertEquals(listOf("year"), rows.filter { it.notFlown }.map { it.id })
    }

    @Test
    fun labelsActiveAndInactiveRockets() {
        val rockets = LibraryParser.company(company)!!.rockets
        assertEquals("Active", FleetStatus.label(rockets[0].stats, now))
        assertEquals("Inactive · last flew 1995", FleetStatus.label(rockets[1].stats, now))
        assertEquals("First flight coming", FleetStatus.label(rockets[2].stats, now))
        // Flew 18 months ago with nothing scheduled: still active.
        val recent = rockets[1].stats.copy(lastMillis = IsoTime.parseMillis("2025-06-10T00:00:00Z"))
        assertTrue(FleetStatus.isActive(recent, now))
        val old = recent.copy(lastMillis = IsoTime.parseMillis("2024-06-10T00:00:00Z"))
        assertFalse(FleetStatus.isActive(old, now))
    }

    @Test
    fun companyPageWorksWithoutAnythingInTheFeed() {
        val library = LibraryParser.company(company)!!
        val later = LibraryParser.rows("""{"launches":[
            {"id":"u1","name":"Long March 10 | Test","net":"2027-12-31T00:00:00Z","precision":"Year","company_id":88,"snapshot":true},
            {"id":"other","name":"Falcon 9 | X","net":"2027-01-01T00:00:00Z","company_id":121}]}""")
        val profile = AgencyBuilder.combine("id:88", emptyList(), library, later, now, ZoneOffset.UTC)
        assertNotNull(profile)
        profile!!
        assertEquals("CASC", profile.provider.label)
        assertEquals(61, profile.launchesThisYear)
        assertEquals(3, profile.fleet.size)
        assertEquals(listOf("u1"), profile.later.map { it.id })
        assertEquals("https://img.example/lm4b.jpg", profile.heroImageUrl)
    }

    @Test
    fun feedDetailsWinWhenBothHaveThem() {
        val library = LibraryParser.company(company)!!
        val launch = LaunchDetailParser.parse(org.json.JSONObject("""{"id":"x","name":"Long March 4B | Y","net":"2026-12-11T03:10:00Z",
            "net_precision":{"name":"Minute"},"status":{"name":"Go for Launch","abbrev":"Go"},
            "launch_service_provider":{"id":88,"name":"China Aerospace Science and Technology Corporation","abbrev":"CASC",
              "total_launch_count":640},
            "rocket":{"configuration":{"name":"Long March 4B","full_name":"Long March 4B"}},
            "agency_launch_attempt_count_year":62}"""))!!
        val profile = AgencyBuilder.combine("id:88", listOf(launch), library, emptyList(), now, ZoneOffset.UTC)!!
        assertEquals(640, profile.provider.totalLaunches)
        assertEquals("CASC text.", profile.provider.description)
        assertEquals(listOf("x"), profile.upcoming.map { it.id })
    }
}
