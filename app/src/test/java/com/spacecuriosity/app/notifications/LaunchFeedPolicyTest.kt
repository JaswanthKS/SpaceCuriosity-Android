package com.spacecuriosity.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchFeedPolicyTest {
    private val now = 1_800_000_000_000L
    private val launchAt = now + 2 * 24 * 60 * 60 * 1000L

    private fun record(
        status: String = "scheduled",
        readiness: String = "go",
        precise: Boolean = true,
        precision: String = "minute",
        eligible: Boolean = true,
        live: Boolean = false,
        at: Long = launchAt
    ) = LaunchFeedRecord(
        id = "mission-1",
        title = "Test mission",
        url = "https://www.spacecuriosity.com/launch-detail/id/test/",
        launchAtMillis = at,
        precise = precise,
        timePrecision = precision,
        readiness = readiness,
        status = status,
        countdownEligible = eligible,
        isLive = live
    )

    @Test fun confirmedPreciseGoSchedulesAllStages() {
        assertTrue(LaunchFeedPolicy.remindersEligible(record()))
        val plans = LaunchFeedPolicy.planAlarms(record(), now, 92L * 24 * 60 * 60 * 1000)
        assertEquals(listOf(0, 1, 2, 3, 4), plans.map { it.stage })
        assertEquals(listOf(launchAt - 24 * 60 * 60 * 1000L, launchAt - 60 * 60 * 1000L, launchAt - 10 * 60 * 1000L, launchAt - 60_000L, launchAt),
            plans.map { it.fireAtMillis })
    }

    @Test fun holdStatusDoesNotSuppressPublishedTimeReminders() {
        val hold = record(status = "hold", readiness = "paused", eligible = false)
        assertTrue(hold.precise)
        assertTrue(LaunchFeedPolicy.remindersEligible(hold))
        assertEquals(listOf(0, 1, 2, 3, 4),
            LaunchFeedPolicy.planAlarms(hold, now, 92L * 24 * 60 * 60 * 1000).map { it.stage })
    }

    @Test fun publishedPreciseTargetCanScheduleBeforeGo() {
        assertTrue(LaunchFeedPolicy.remindersEligible(record(readiness = "unreported", eligible = false)))
        assertTrue(LaunchFeedPolicy.remindersEligible(record(readiness = "unconfirmed", eligible = false)))
    }

    @Test fun dateOnlyAndHourPrecisionNeverCreatePreciseReminders() {
        assertFalse(LaunchFeedPolicy.remindersEligible(record(precise = false, precision = "date")))
        assertFalse(LaunchFeedPolicy.remindersEligible(record(precise = false, precision = "hour")))
    }

    @Test fun everyProviderStatusCanReceiveRemindersWhenTimeExists() {
        listOf(
            "hold", "held", "delayed", "postponed", "scrub", "scrubbed",
            "cancelled", "canceled", "in-flight", "in progress", "successful", "failed",
            "no-go", "to be determined", "to be confirmed", "go for launch"
        ).forEach { status ->
            assertTrue("$status still has a published launch time",
                LaunchFeedPolicy.remindersEligible(record(status = status)))
        }
    }

    @Test fun publishedTargetCanScheduleBeforeGoAndHourPrecisionIsAllowed() {
        assertTrue(LaunchFeedPolicy.remindersEligible(record(readiness = "unreported", eligible = false)))
        assertTrue(LaunchFeedPolicy.remindersEligible(record(precision = "hour", readiness = "unconfirmed", eligible = false)))
        assertFalse(LaunchFeedPolicy.remindersEligible(record(precise = false, precision = "date")))
    }

    @Test fun aFiveMinuteTargetHasOneMinuteAndTargetTimeAlarms() {
        val fiveMinutesAway = now + 5 * 60 * 1000L
        val plans = LaunchFeedPolicy.planAlarms(record(at = fiveMinutesAway), now, 92L * 24 * 60 * 60 * 1000)
        assertEquals(listOf(3, 4), plans.map { it.stage })
        assertEquals(listOf(fiveMinutesAway - 60_000L, fiveMinutesAway), plans.map { it.fireAtMillis })
    }

    @Test fun oldAlarmCannotFireAfterFiveMinuteTargetReset() {
        val oldTarget = launchAt
        val newTarget = oldTarget + 5 * 60 * 1000L
        assertFalse(LaunchFeedPolicy.mayDeliver(record(at = newTarget), oldTarget, 2, oldTarget - 10 * 60 * 1000L))
    }

    @Test fun staleReminderExpiresAfterFiveMinutes() {
        val due = launchAt - 10 * 60 * 1000L
        assertFalse(LaunchFeedPolicy.mayDeliver(record(), launchAt, 2, due + 5 * 60 * 1000L + 1))
    }

    @Test fun changedTargetCannotDeliverCachedAlarm() {
        assertFalse(LaunchFeedPolicy.mayDeliver(record(at = launchAt + 1), launchAt, 1, launchAt - 60 * 60 * 1000L))
    }

    @Test fun statusChangesDoNotSuppressPublishedTimeReminders() {
        val alarmTime = launchAt - 60 * 60 * 1000L
        assertTrue(LaunchFeedPolicy.mayDeliver(
            record(status = "scrubbed", readiness = "paused", eligible = false),
            launchAt, 1, alarmTime
        ))
        assertTrue(LaunchFeedPolicy.mayDeliver(
            record(status = "cancelled", readiness = "unreported", eligible = false),
            launchAt, 1, alarmTime
        ))
    }

    @Test fun targetTimeReminderDoesNotRequireGoOrCountdownFlag() {
        val atTarget = launchAt + 60_000L
        assertTrue(LaunchFeedPolicy.mayDeliver(record(), launchAt, 4, atTarget))
        assertTrue(LaunchFeedPolicy.mayDeliver(
            record(status = "scheduled", readiness = "unreported", eligible = false),
            launchAt, 3, atTarget
        ))
        assertTrue(LaunchFeedPolicy.mayDeliver(
            record(status = "in-flight", readiness = "unreported", eligible = false, live = true),
            launchAt, 3, atTarget
        ))
    }

    @Test fun elapsedScheduledTimeNeverMeansSuccessfulLaunch() {
        val justPastTarget = launchAt + 60_000L
        assertTrue(LaunchFeedPolicy.mayDeliver(record(), launchAt, 4, justPastTarget))
        assertTrue(LaunchFeedPolicy.remindersEligible(
            record(status = "successful", readiness = "unreported", eligible = false, at = launchAt)
        ))
    }

    @Test fun delayedLaunchTimeAlarmHasThirtyMinuteGrace() {
        assertTrue(LaunchFeedPolicy.mayDeliver(record(), launchAt, 4, launchAt + 15 * 60 * 1000L))
        assertFalse(LaunchFeedPolicy.mayDeliver(record(), launchAt, 4, launchAt + 30 * 60 * 1000L + 1))
    }

    @Test fun tenMinuteReminderIsScheduledAtTheCorrectOffset() {
        val plans = LaunchFeedPolicy.planAlarms(record(), now, 92L * 24 * 60 * 60 * 1000)
        assertEquals(launchAt - 10 * 60 * 1000L, plans.single { it.stage == 2 }.fireAtMillis)
    }

    @Test fun staleAndFutureDatedFeedsAreRejected() {
        assertFalse(LaunchFeedPolicy.isFresh(now - 31 * 60 * 1000L, now))
        assertFalse(LaunchFeedPolicy.isFresh(now + 3 * 60 * 1000L, now))
        assertTrue(LaunchFeedPolicy.isFresh(now + 60_000L, now))
    }
}
