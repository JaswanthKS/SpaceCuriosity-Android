package com.spacecuriosity.app.data

/**
 * Launches whose target time has passed while the source still has no result for them: the website's
 * "Awaiting update" section (SC_Launch_Schedule::content). Upcoming drops a launch once its time passes,
 * and Past only gets it when a result comes in or the schedule drops it, so without this list such a
 * launch shows nowhere in the app.
 */
object AwaitingLaunches {
    /** The website keeps a launch in this section for a week after its target time. */
    const val WINDOW_MS = 7 * 24 * 60 * 60 * 1000L

    private val FINAL_STATUS = Regex("launch (successful|failure|failed)|partial failure")
    private val FINAL_ABBREVS = setOf("success", "failure", "partial failure", "partial", "deployed", "payload deployed")

    /** A result is in, so the launch belongs in Past (SC_Launch_Schedule::flight_state). */
    fun isFinal(status: String): Boolean {
        val value = status.trim().lowercase()
        return value in FINAL_ABBREVS || FINAL_STATUS.containsMatchIn(value)
    }

    fun inFlight(launch: UpcomingLaunch): Boolean {
        val value = launch.status.lowercase()
        return launch.isLive || "in flight" in value || "in-flight" in value
    }

    /**
     * Launches from [launches] whose time passed in the last week with no result and no cancellation,
     * most recent first. The first copy of a launch wins, so pass the live feed before the library.
     * A date known only to the month or year never puts a launch here (see [LaunchDates]).
     */
    fun select(launches: List<UpcomingLaunch>, nowMillis: Long): List<UpcomingLaunch> =
        launches.asSequence()
            .filter { it.launchAtMillis < nowMillis && it.launchAtMillis >= nowMillis - WINDOW_MS }
            .filter { inFlight(it) || LaunchDates.targetPassed(it.launchAtMillis, it.precision, nowMillis) }
            .distinctBy { it.id }
            .filterNot { isFinal(it.status) || LaunchFilters.statusKind(it.status) == "cancelled" }
            .sortedByDescending { it.launchAtMillis }
            .toList()
}
