package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchReasonsTest {
    private val reasons = LaunchReasons.parse(
        """{"schema":1,"reasons":{
            "a":{"text":"A booster lost thrust.","source":"ULA","source_url":"https://example.org/x","source_date":"2026-11-18"},
            "b":{"text":"The second stage failed."},
            "c":{"text":"Odd link.","source":"X","source_url":"http://example.org"},
            "d":{"text":" "}}}"""
    )

    @Test
    fun aSavedReasonKeepsItsSource() {
        assertEquals(
            LaunchReason("A booster lost thrust.", "ULA", "https://example.org/x", IsoTime.parseMillis("2026-11-18T00:00:00Z")),
            reasons["a"]
        )
    }

    @Test
    fun aReasonWithoutAUsableSourceStandsAlone() {
        assertEquals(LaunchReason("The second stage failed.", null, null, null), reasons["b"])
        assertEquals(LaunchReason("Odd link.", null, null, null), reasons["c"])
        assertNull(reasons["d"])
    }
}
