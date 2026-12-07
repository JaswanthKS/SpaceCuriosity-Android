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
    private val pausedStatuses = setOf("hold", "held", "delayed", "postponed", "scrub", "scrubbed")
    private val terminalStatuses = setOf(
        "cancelled", "canceled", "success", "successful", "failure", "failed",
        "in-flight", "in_progress", "in-progress", "flight"
    )
    val leadTimesSeconds = longArrayOf(24 * 60 * 60L, 60 * 60L, 10 * 60L, 60L, 0L)

    fun isFresh(generatedAtMillis: Long, nowMillis: Long, maxAgeMillis: Long = 30 * 60 * 1000L): Boolean =
        generatedAtMillis > 0L && generatedAtMillis <= nowMillis + 2 * 60 * 1000L &&
            nowMillis - generatedAtMillis <= maxAgeMillis

    fun isTerminalOrPaused(status: String): Boolean {
        val normalized = status.trim().lowercase().replace(' ', '-')
        return normalized in pausedStatuses || normalized in terminalStatuses ||
            normalized.startsWith("cancel") || normalized.startsWith("scrub") ||
            normalized.startsWith("fail") || normalized.startsWith("success")
    }

    /**
     * Any launch card with a published target time can receive reminders before the provider
     * announces Go. Only paused, terminal, live, or time-without-a-target records are excluded.
     */
    fun remindersEligible(launch: LaunchFeedRecord): Boolean =
        launch.precise && !launch.isLive && !isTerminalOrPaused(launch.status)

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

    /** Pre-launch reminders expire after five minutes. A delayed launch-time alarm may still notify within 30 minutes. */
    fun mayDeliver(
        current: LaunchFeedRecord,
        expectedLaunchAtMillis: Long,
        stage: Int,
        nowMillis: Long,
        reminderGraceMillis: Long = 5 * 60 * 1000L
    ): Boolean {
        if (stage !in leadTimesSeconds.indices || current.launchAtMillis != expectedLaunchAtMillis) return false
        val dueAt = expectedLaunchAtMillis - leadTimesSeconds[stage] * 1000L
        val allowedLateBy = if (stage == leadTimesSeconds.lastIndex) maxOf(reminderGraceMillis, 30 * 60 * 1000L) else reminderGraceMillis
        if (nowMillis < dueAt - 30_000L || nowMillis > dueAt + allowedLateBy) return false
        if (stage == leadTimesSeconds.lastIndex) return current.isLive || remindersEligible(current)
        return remindersEligible(current)
    }
}
