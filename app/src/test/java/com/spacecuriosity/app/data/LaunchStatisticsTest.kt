package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

internal fun statRow(
    net: String, outcome: String?, company: String = "SpaceX", companyId: Int? = 121, rocket: String = "Falcon 9 Block 5",
    rocketId: Int? = 164, country: String = "United States of America", location: String = "Cape Canaveral SFS, FL, USA",
    precision: String? = "Second", status: String? = null
) = LibraryRow(
    id = net + company, name = "$rocket | Test", netMillis = Instant.parse(net).toEpochMilli(), precision = precision, status = status,
    outcome = outcome, pending = outcome == null, snapshot = false, companyId = companyId, company = company, companyAbbrev = null,
    rocket = rocket, mission = null, pad = null, location = location, country = country, imageUrl = null, slug = null, rocketId = rocketId
)

class LaunchStatisticsTest {
    private val now = Instant.parse("2026-12-22T04:00:00Z").toEpochMilli()
    private val rows = listOf(
        statRow("1970-04-24T00:00:00Z", "success", "Soviet Space Forces", 66, "Soyuz", 9, "Kazakhstan", "Baikonur Cosmodrome, Republic of Kazakhstan"),
        statRow("2025-03-01T10:00:00Z", "success"),
        statRow("2025-12-22T23:00:00Z", "success"),
        statRow("2025-12-23T01:00:00Z", "failure"),
        statRow("2026-01-05T10:00:00Z", "success"),
        statRow("2026-01-06T10:00:00Z", "success"),
        statRow("2026-01-06T12:00:00Z", "success"),
        statRow("2026-02-01T00:00:00Z", "partial", "ISRO", 31, "PSLV", 12, "India", "Satish Dhawan Space Centre, India"),
        statRow("2026-12-21T01:00:00Z", null, status = "Launch in Flight"),
        statRow("2026-12-21T02:00:00Z", null, status = "In Flight"),
        statRow("2026-12-21T03:00:00Z", null, status = "To Be Confirmed"),
        statRow("2026-12-30T03:00:00Z", "success")
    )
    private val all = LaunchStatistics.compute(rows, StatPeriod.ALL, now)

    @Test fun countsKnownResultsAndLaunchesInFlightOnly() {
        assertEquals(9, all.total) // pending, not-in-flight and future launches are left out
        assertEquals(6, all.success)
        assertEquals(1, all.failure)
        assertEquals(1, all.partial)
        assertEquals(75.0, all.rate!!, 0.001)
    }

    @Test fun comparesTheSameDatesLastYear() {
        assertEquals(5, all.thisYear)
        assertEquals(2, all.lastYearToDate)
        assertEquals(1, all.thisMonth)
        assertEquals(150.0, all.change!!, 0.001)
    }

    @Test fun periodsFollowTheWebsitesPresets() {
        assertEquals(5, LaunchStatistics.compute(rows, StatPeriod.THIS_YEAR, now).total)
        assertEquals(3, LaunchStatistics.compute(rows, StatPeriod.LAST_YEAR, now).total)
        val five = LaunchStatistics.compute(rows, StatPeriod.FIVE, now)
        assertEquals(listOf("2022", "2023", "2024", "2025", "2026"), five.years.map { it.label })
        assertEquals(5, five.thisYear)
    }

    @Test fun chartsFillEmptyYearsAndMonths() {
        assertEquals(57, all.years.size)
        assertEquals(24, all.months.size)
        assertEquals("Dec 2026", all.months.last().label)
        assertEquals(9, all.runningTotal.last().value)
        assertEquals(12, LaunchStatistics.compute(rows, StatPeriod.LAST_YEAR, now).runningTotal.size)
    }

    @Test fun groupsAndPlaces() {
        assertEquals("SpaceX", all.providers.first().label)
        assertEquals(121, all.providers.first().id)
        assertEquals(setOf("United States", "India", "Soviet Union"), all.countries.map { it.label }.toSet())
        assertEquals("Baikonur Cosmodrome, Kazakhstan", all.sites.first { it.label.startsWith("Baikonur") }.label)
    }

    @Test fun records() {
        assertEquals(StatRecord(5, "2026"), all.bestYear)
        assertEquals(StatRecord(3, "Jan 2026"), all.bestMonth)
        assertEquals(StatRecord(3, "SpaceX, 2026"), all.bestProviderYear)
        assertEquals(StatRecord(3, "SpaceX"), all.longestStreak)
    }

    @Test fun anEmptyLibraryIsSafe() {
        val none = LaunchStatistics.compute(emptyList(), StatPeriod.ALL, now)
        assertEquals(0, none.total)
        assertNull(none.rate)
        assertNull(none.change)
        assertEquals(emptyList<StatPoint>(), none.runningTotal)
    }
}
