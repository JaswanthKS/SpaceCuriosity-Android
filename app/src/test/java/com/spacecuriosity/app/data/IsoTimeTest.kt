package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IsoTimeTest {
    private val expected = 1_796_911_200_000L // 2026-12-10T14:00:00Z

    @Test fun wordpressOffsetTimesParse() {
        // PHP DATE_ATOM, as written by the SpaceCuriosity Mobile Cache plugin.
        assertEquals(expected, IsoTime.parseMillis("2026-12-10T14:00:00+00:00"))
    }

    @Test fun zuluAndFractionalTimesParse() {
        assertEquals(expected, IsoTime.parseMillis("2026-12-10T14:00:00Z"))
        assertEquals(expected + 975, IsoTime.parseMillis("2026-12-10T14:00:00.975047Z"))
    }

    @Test fun otherOffsetsConvertToUtc() {
        assertEquals(expected, IsoTime.parseMillis("2026-12-10T09:00:00-05:00"))
    }

    @Test fun blankOrInvalidTimesAreRejected() {
        assertNull(IsoTime.parseMillis(""))
        assertNull(IsoTime.parseMillis(null))
        assertNull(IsoTime.parseMillis("2026-12-10"))
    }
}
