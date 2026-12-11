package com.spacecuriosity.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchPushPolicyTest {
    private val now = 1_800_000_000_000L
    private val format: (Long, Boolean) -> String = { time, around -> "today ${if (around) "around" else "at"} T${(time - now) / 60_000}" }

    private fun data(
        stage: String = "10m",
        type: String = "launch_reminder",
        at: Long = now + 10 * 60_000L,
        precision: String = "minute",
        extra: Map<String, String> = emptyMap()
    ) = mapOf(
        "type" to type,
        "stage" to stage,
        "launch_id" to "8fca9e92-5fe8-405e-8713-a4c9ccff9c95",
        "title" to "Falcon 9 Block 5 | NROL-53",
        "provider" to "SpaceX",
        "launch_at_ms" to at.toString(),
        "precision" to precision,
        "status" to "Go for Launch",
        "url" to "https://www.spacecuriosity.com/launches/8fca9e92-5fe8-405e-8713-a4c9ccff9c95/"
    ) + extra

    @Test fun onTimeRemindersUseTheirStageWording() {
        listOf(24 * 60 to "24 hours", 60 to "1 hour", 10 to "10 minutes", 1 to "1 minute").forEach { (minutes, label) ->
            val push = LaunchPushPolicy.parse(data(at = now + minutes * 60_000L))!!
            assertEquals("Launch in $label", LaunchPushPolicy.headline(push, now))
        }
    }

    @Test fun delayedDeliveryShowsTheRealTimeLeft() {
        val push = LaunchPushPolicy.parse(data(stage = "1h", at = now + 47 * 60_000L))!!
        assertEquals("Launch in 47 minutes", LaunchPushPolicy.headline(push, now))
    }

    @Test fun bodyNamesMissionProviderTimeAndStatus() {
        val push = LaunchPushPolicy.parse(data())!!
        assertEquals(
            "Falcon 9 Block 5 | NROL-53 (SpaceX) lifts off today at T10. Status: Go for Launch.",
            LaunchPushPolicy.body(push, now, format)
        )
    }

    @Test fun liftoffAndMovedAndTestMessages() {
        val liftoff = LaunchPushPolicy.parse(data(stage = "liftoff", at = now))!!
        assertEquals("Launch time", LaunchPushPolicy.headline(liftoff, now))
        val moved = LaunchPushPolicy.parse(
            data(
                stage = "moved", type = "launch_moved", at = now + 120 * 60_000L,
                extra = mapOf("previous_launch_at_ms" to (now + 60 * 60_000L).toString())
            )
        )!!
        assertEquals("New launch time", LaunchPushPolicy.headline(moved, now))
        assertTrue(LaunchPushPolicy.body(moved, now, format).contains("now lifts off today at T120 (was today at T60)"))
        val test = LaunchPushPolicy.parse(mapOf("type" to "launch_test", "stage" to "test"))!!
        assertEquals("Test launch alert", LaunchPushPolicy.headline(test, now))
        assertTrue(LaunchPushPolicy.shouldShow(test, now))
    }

    @Test fun hourPrecisionSaysAboutAndAround() {
        val push = LaunchPushPolicy.parse(data(stage = "1h", at = now + 3_600_000L, precision = "hour"))!!
        assertEquals("Launch in about 1 hour", LaunchPushPolicy.headline(push, now))
        assertEquals(
            "Falcon 9 Block 5 | NROL-53 (SpaceX) lifts off today around T60. Status: Go for Launch.",
            LaunchPushPolicy.body(push, now, format)
        )
        val liftoff = LaunchPushPolicy.parse(data(stage = "liftoff", at = now, precision = "hour"))!!
        assertEquals("Launch expected now", LaunchPushPolicy.headline(liftoff, now))
        assertTrue(LaunchPushPolicy.body(liftoff, now, format).contains("expected to lift off around now"))
    }

    @Test fun formatWhenUsesDayWordsAndAround() {
        val zone = java.time.ZoneId.of("America/New_York")
        val base = java.time.ZonedDateTime.of(2026, 12, 9, 11, 0, 0, 0, zone).toInstant().toEpochMilli()
        val at = { day: Int, hour: Int, minute: Int ->
            java.time.ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()
        }
        val us = java.util.Locale.US
        assertEquals("today around 6:25 PM", LaunchPushPolicy.formatWhen(at(9, 18, 25), base, true, zone, us))
        assertEquals("tomorrow at 9:00 AM", LaunchPushPolicy.formatWhen(at(10, 9, 0), base, false, zone, us))
        assertEquals("Fri, Dec 11 at 1:00 AM", LaunchPushPolicy.formatWhen(at(11, 1, 0), base, false, zone, us))
    }

    @Test fun messagesLongAfterLaunchAreDropped() {
        val late = LaunchPushPolicy.parse(data(stage = "liftoff", at = now - 31 * 60_000L))!!
        assertFalse(LaunchPushPolicy.shouldShow(late, now))
        assertTrue(LaunchPushPolicy.shouldShow(LaunchPushPolicy.parse(data(at = now - 5 * 60_000L))!!, now))
    }

    @Test fun malformedOrForeignMessagesAreIgnored() {
        assertNull(LaunchPushPolicy.parse(mapOf("type" to "launch_reminder")))
        assertNull(LaunchPushPolicy.parse(mapOf("type" to "article")))
        assertFalse(LaunchPushPolicy.isLaunchMessage(mapOf("post_id" to "12")))
        val offsite = LaunchPushPolicy.parse(data(extra = mapOf("url" to "https://example.com/x")))!!
        assertEquals("https://www.spacecuriosity.com/launch-schedule/", offsite.url)
    }

    @Test fun timeLeftLabels() {
        assertEquals("2 hours 5 minutes", LaunchPushPolicy.timeLeftLabel(125 * 60_000L))
        assertEquals("19 hours", LaunchPushPolicy.timeLeftLabel((18 * 60 + 40) * 60_000L))
        assertEquals("1 minute", LaunchPushPolicy.timeLeftLabel(10_000L))
    }
}
