package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class LaunchFiltersTest {
    private val day = 86_400_000L
    private val base = 1_800_000_000_000L // 2027-01-15 UTC

    private fun feed(id: String, at: Long, title: String, status: String = "Go for Launch") = UpcomingLaunch(
        id = id, title = title, url = "", launchAtMillis = at, precise = true, status = status,
        readiness = "", countdownEligible = true, isLive = false
    )

    private fun row(
        id: String, at: Long, name: String, company: String?, rocket: String?, pad: String?, country: String?,
        status: String? = "To Be Determined", companyId: Int? = null, outcome: String? = null
    ) = LibraryRow(
        id = id, name = name, netMillis = at, precision = "month", status = status, outcome = outcome, pending = false,
        snapshot = true, companyId = companyId, company = company, companyAbbrev = null, rocket = rocket, mission = null,
        pad = pad, location = null, country = country, imageUrl = null, slug = null
    )

    private val launches = listOf(
        feed("a", base, "Falcon 9 | Starlink", "Go for Launch"),
        feed("b", base + day, "Long March 5 | Tianwen", "To Be Confirmed"),
        feed("c", base + 2 * day, "Electron | Mission", "On Hold")
    )
    private val library = listOf(
        row("a", base, "Falcon 9 | Starlink", "SpaceX", "Falcon 9", "SLC-40", "USA"),
        row("b", base + day, "Long March 5 | Tianwen", "China Aerospace Science and Technology Corporation", "Long March 5", "LC-101", "CHN"),
        row("c", base + 2 * day, "Electron | Mission", "Rocket Lab", "Electron", "LC-1A", "NZL")
    )
    private val further = listOf(
        row("d", base + 400 * day, "Starship | Moon", "SpaceX", "Starship", "Starbase", "USA", status = "Launch was cancelled")
    )

    private fun entries() = LaunchFilters.entries(launches, library, further, detailFor = { null }, zone = ZoneOffset.UTC)

    @Test
    fun launchesWithoutADateComeLast() {
        val now = base
        val undated = feed("undated", now - day, "Nebula-1 | Demo").copy(precision = "Year")
        val entries = LaunchFilters.entries(launches + undated, library, further, detailFor = { null }, zone = ZoneOffset.UTC)
        assertEquals("undated", LaunchFilters.apply(entries, "", UpcomingFilters(), now).last().id)
    }

    @Test
    fun statusKindMatchesTheWebsite() {
        assertEquals("normal", LaunchFilters.statusKind("Go for Launch"))
        assertEquals("uncertain", LaunchFilters.statusKind("To Be Determined"))
        assertEquals("uncertain", LaunchFilters.statusKind("TBC"))
        assertEquals("paused", LaunchFilters.statusKind("On Hold"))
        assertEquals("paused", LaunchFilters.statusKind("Launch delayed"))
        assertEquals("cancelled", LaunchFilters.statusKind("Launch was cancelled"))
        assertEquals("normal", LaunchFilters.statusKind(null))
    }

    @Test
    fun feedLaunchesTakeCompanyRocketAndSiteFromTheLibrary() {
        val all = entries()
        assertEquals(4, all.size)
        val spaceX = all.first { it.id == "a" }
        assertEquals("SpaceX", spaceX.provider)
        assertEquals("Falcon 9", spaceX.rocket)
        assertEquals("SLC-40", spaceX.site)
        assertTrue(spaceX.feed != null)
        assertTrue(all.first { it.id == "d" }.row != null)
    }

    @Test
    fun filtersMatchOnEachField() {
        val all = entries()
        assertEquals(listOf("a", "d"), LaunchFilters.apply(all, "", UpcomingFilters(provider = "SpaceX")).map { it.id })
        assertEquals(listOf("c"), LaunchFilters.apply(all, "", UpcomingFilters(rocket = "Electron")).map { it.id })
        assertEquals(listOf("b"), LaunchFilters.apply(all, "", UpcomingFilters(site = "LC-101")).map { it.id })
        assertEquals(listOf("c"), LaunchFilters.apply(all, "", UpcomingFilters(country = "NZL")).map { it.id })
        assertEquals(listOf("d"), LaunchFilters.apply(all, "", UpcomingFilters(year = 2028)).map { it.id })
        assertEquals(listOf("b"), LaunchFilters.apply(all, "", UpcomingFilters(kind = "uncertain")).map { it.id })
        assertEquals(listOf("c"), LaunchFilters.apply(all, "", UpcomingFilters(kind = "paused")).map { it.id })
        assertEquals(listOf("d"), LaunchFilters.apply(all, "", UpcomingFilters(kind = "cancelled")).map { it.id })
        assertEquals(listOf("b"), LaunchFilters.apply(all, "", UpcomingFilters(from = base + day, to = base + 2 * day)).map { it.id })
        assertEquals(listOf("b"), LaunchFilters.apply(all, "tianwen", UpcomingFilters()).map { it.id })
        assertEquals(listOf("d"), LaunchFilters.apply(all, "spacex starship", UpcomingFilters()).map { it.id })
    }

    @Test
    fun sortsLikeTheWebsite() {
        val all = entries()
        assertEquals(listOf("a", "b", "c", "d"), LaunchFilters.apply(all, "", UpcomingFilters()).map { it.id })
        assertEquals(listOf("d", "c", "b", "a"), LaunchFilters.apply(all, "", UpcomingFilters(sort = UpcomingFilters.LATEST)).map { it.id })
        // Provider A–Z by the label shown, then by date.
        val byProvider = LaunchFilters.apply(all, "", UpcomingFilters(sort = UpcomingFilters.PROVIDER)).map { it.provider }
        assertEquals(byProvider.sortedBy { it?.let { name -> LaunchFormat.providerLabel(name, null).lowercase() } }, byProvider)
    }

    @Test
    fun optionsCountLaunchesPerChoice() {
        val providers = LaunchFilters.options(entries(), { it.provider })
        assertEquals(2, providers.first { it.value == "SpaceX" }.count)
        assertEquals(3, providers.size)
    }

    @Test
    fun activeCountsIgnoreDefaults() {
        assertEquals(0, UpcomingFilters().activeCount)
        assertEquals(3, UpcomingFilters(provider = "SpaceX", from = 1L, to = 2L, sort = UpcomingFilters.LATEST).activeCount)
        assertEquals(0, PastFilters().activeCount)
        assertEquals(2, PastFilters(year = 2024, month = 6, outcome = "failure").activeCount)
    }

    @Test
    fun otherMeansNoConfirmedResult() {
        val unknown = row("x", base, "x", null, null, null, null, outcome = null)
        val failed = row("y", base, "y", null, null, null, null, outcome = "failure")
        assertTrue(LaunchLibrary.outcomeMatches(unknown, "other"))
        assertFalse(LaunchLibrary.outcomeMatches(failed, "other"))
        assertTrue(LaunchLibrary.outcomeMatches(failed, "failure"))
        assertTrue(LaunchLibrary.outcomeMatches(failed, ""))
    }
}
