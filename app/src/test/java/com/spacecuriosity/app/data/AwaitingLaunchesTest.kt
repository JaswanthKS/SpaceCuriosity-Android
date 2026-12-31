package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AwaitingLaunchesTest {
    private val hour = 3_600_000L
    private val now = 1_800_000_000_000L

    private fun launch(id: String, at: Long, status: String = "Go for Launch", isLive: Boolean = false) = UpcomingLaunch(
        id = id, title = "Rocket | $id", url = "", launchAtMillis = at, precise = false, status = status,
        readiness = "", countdownEligible = false, isLive = isLive
    )

    @Test
    fun passedLaunchWithNoResultIsAwaiting() {
        // Like Angara 1.2 | Kosmos on Dec 11, 2026: the target day passed and the source still says Go.
        val shown = AwaitingLaunches.select(listOf(launch("angara", now - 2 * hour)), now)
        assertEquals(listOf("angara"), shown.map { it.id })
    }

    @Test
    fun aPassedPlaceholderDateIsNotAPassedLaunch() {
        // Eleven rockets planned only for "2026" or "Q4 2026" showed as launched when December 31 began.
        listOf("Year", "Quarter 4", "Month", "Year Half 2").forEach {
            assertTrue(it, AwaitingLaunches.select(listOf(launch("x", now - hour).copy(precision = it)), now).isEmpty())
        }
    }

    @Test
    fun aDayWithoutATimeWaitsUntilTheDayIsOver() {
        val day = IsoTime.parseMillis("2026-12-31T00:00:00Z")!!
        val launches = listOf(launch("x", day).copy(precision = "Day"))
        assertTrue(AwaitingLaunches.select(launches, day + 23 * hour).isEmpty())
        assertEquals(listOf("x"), AwaitingLaunches.select(launches, day + 25 * hour).map { it.id })
    }

    @Test
    fun futureLaunchesStayInUpcoming() {
        assertTrue(AwaitingLaunches.select(listOf(launch("next", now + hour)), now).isEmpty())
    }

    @Test
    fun resultsAndCancellationsAreLeftOut() {
        val launches = listOf(
            launch("ok", now - hour, "Launch Successful"),
            launch("bad", now - hour, "Launch Failure"),
            launch("partial", now - hour, "Partial Failure"),
            launch("deployed", now - hour, "Payload Deployed"),
            launch("cancelled", now - hour, "Launch was cancelled")
        )
        assertTrue(AwaitingLaunches.select(launches, now).isEmpty())
    }

    @Test
    fun heldAndInFlightLaunchesAreAwaiting() {
        val shown = AwaitingLaunches.select(
            listOf(launch("hold", now - hour, "On Hold"), launch("flying", now - 3 * hour, "In Flight", isLive = true)),
            now
        )
        assertEquals(listOf("hold", "flying"), shown.map { it.id })
    }

    @Test
    fun keptForAWeekLikeTheWebsite() {
        val launches = listOf(
            launch("six-days", now - 6 * 24 * hour),
            launch("eight-days", now - 8 * 24 * hour)
        )
        assertEquals(listOf("six-days"), AwaitingLaunches.select(launches, now).map { it.id })
    }

    @Test
    fun newestFirstAndFeedCopyWins() {
        val shown = AwaitingLaunches.select(
            listOf(
                launch("older", now - 5 * hour),
                launch("newer", now - hour),
                // The library's copy of the same launch comes after the feed's and is dropped.
                launch("newer", now - hour).copy(title = "library copy")
            ),
            now
        )
        assertEquals(listOf("newer", "older"), shown.map { it.id })
        assertEquals("Rocket | newer", shown.first().title)
    }

    @Test
    fun aResultInTheFeedBeatsAnOlderLibraryCopy() {
        val shown = AwaitingLaunches.select(
            listOf(launch("flown", now - hour, "Launch Successful"), launch("flown", now - hour, "Go for Launch")),
            now
        )
        assertTrue(shown.isEmpty())
    }

    @Test
    fun finalStatusesMatchTheWebsite() {
        assertTrue(AwaitingLaunches.isFinal("Launch Successful"))
        assertTrue(AwaitingLaunches.isFinal("success"))
        assertTrue(AwaitingLaunches.isFinal("Launch Failure"))
        assertFalse(AwaitingLaunches.isFinal("Go for Launch"))
        assertFalse(AwaitingLaunches.isFinal("In Flight"))
        assertFalse(AwaitingLaunches.isFinal("To Be Confirmed"))
    }
}
