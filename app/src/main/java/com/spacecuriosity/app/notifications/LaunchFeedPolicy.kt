package com.spacecuriosity.app.notifications

/** Pure launch reminder rules shared by feed parsing, alarm planning, and JVM tests. */
internal data class LaunchFeedRecord(
    val id: String,
    val title: String,
    val url: String,
    val launchAtMillis: Long,
    val precise: Boolean,
    val timePrecision: String,
    val readiness: String,
    val status: String,
    val countdownEligible: Boolean,
    val isLive: Boolean
)

internal data class LaunchAlarmPlan(val stage: Int, val fireAtMillis: Long)

internal object LaunchFeedPolicy {
    val leadTimesSeconds = longArrayOf(24 * 60 * 60L, 60 * 60L, 10 * 60L, 60L, 0L)

    /**
     * The site rebuilds the feed every 15 minutes, but WordPress cron only runs when the site
     * gets traffic. A feed that is a few hours old still has valid launch times, so it may
     * schedule reminders; the newest feed always wins when several are available.
     */
    const val MAX_FEED_AGE_MILLIS = 24 * 60 * 60 * 1000L

    /** Feeds older than this are still used, but the app reports that the site cache is behind. */
    const val FEED_AGE_WARNING_MILLIS = 2 * 60 * 60 * 1000L

    private const val EARLY_TOLERANCE_MILLIS = 30_000L
    private const val LAUNCH_TIME_GRACE_MILLIS = 30 * 60 * 1000L

    fun isFresh(generatedAtMillis: Long, nowMillis: Long, maxAgeMillis: Long = MAX_FEED_AGE_MILLIS): Boolean =
        generatedAtMillis > 0L && generatedAtMillis <= nowMillis + 2 * 60 * 1000L &&
            nowMillis - generatedAtMillis <= maxAgeMillis

    /**
     * Every feed entry with a provider-published launch time can receive reminders.
     * Readiness and status describe the event; they do not invalidate its published time.
     */
    fun remindersEligible(launch: LaunchFeedRecord): Boolean =
        launch.precise && launch.launchAtMillis > 0L

    fun planAlarms(
        launch: LaunchFeedRecord,
        nowMillis: Long,
        scheduleWindowMillis: Long,
        minimumLeadMillis: Long = 30_000L
    ): List<LaunchAlarmPlan> {
        if (!remindersEligible(launch) || launch.launchAtMillis <= nowMillis ||
            launch.launchAtMillis > nowMillis + scheduleWindowMillis
        ) return emptyList()
        return leadTimesSeconds.indices.mapNotNull { stage ->
            val fireAt = launch.launchAtMillis - leadTimesSeconds[stage] * 1000L
            if (fireAt > nowMillis + minimumLeadMillis) LaunchAlarmPlan(stage, fireAt) else null
        }
    }

    /**
     * Decides whether an alarm that just fired should notify.
     *
     * Android delays alarms when the phone sleeps, and much longer when "Alarms & reminders"
     * access is off. A late reminder is still delivered (its text uses the real time left)
     * until the next reminder for the same launch is due, so late alarms are never lost
     * silently and two reminders never arrive together. The launch-time alarm may arrive up
     * to 30 minutes late.
     */
    fun mayDeliver(
        current: LaunchFeedRecord,
        expectedLaunchAtMillis: Long,
        stage: Int,
        nowMillis: Long
    ): Boolean {
        if (stage !in leadTimesSeconds.indices || current.launchAtMillis != expectedLaunchAtMillis) return false
        if (!remindersEligible(current)) return false
        val dueAt = expectedLaunchAtMillis - leadTimesSeconds[stage] * 1000L
        if (nowMillis < dueAt - EARLY_TOLERANCE_MILLIS) return false
        val latest = if (stage == leadTimesSeconds.lastIndex) {
            expectedLaunchAtMillis + LAUNCH_TIME_GRACE_MILLIS
        } else {
            expectedLaunchAtMillis - leadTimesSeconds[stage + 1] * 1000L - EARLY_TOLERANCE_MILLIS
        }
        return nowMillis <= latest
    }

    /** "24 hours", "1 hour", "10 minutes", "1 minute", or the real time left for a late alarm. */
    fun timeLeftLabel(remainingMillis: Long): String {
        val totalMinutes = ((remainingMillis + 30_000L) / 60_000L).coerceAtLeast(1L)
        if (totalMinutes < 60) return plural(totalMinutes, "minute")
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            minutes == 0L -> plural(hours, "hour")
            hours >= 6 -> plural(if (minutes >= 30) hours + 1 else hours, "hour")
            else -> "${plural(hours, "hour")} ${plural(minutes, "minute")}"
        }
    }

    private fun plural(value: Long, unit: String) = if (value == 1L) "1 $unit" else "$value ${unit}s"
}
