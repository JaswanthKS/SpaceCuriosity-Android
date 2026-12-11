package com.spacecuriosity.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitRepositoryTest {
    // The shape of www.spacecuriosity.com/wp-json/spacecuriosity/v1/orbital-elements.
    private val response = """
        {"stations":{
          "iss":{"line1":"1 25544U 98067A   26344.87284597  .00007686  00000+0  14332-3 0  9991",
                 "line2":"2 25544  51.6304 145.6523 0007214 116.1012 244.0720 15.49825926599141",
                 "epoch":"2026-12-10T20:56:53+00:00","fetched_at":"2026-12-11T11:01:54+00:00","source":"CelesTrak GP"},
          "tiangong":{"line1":"1 48274U 21035A   26345.12978611  .00018374  00000+0  22194-3 0  9994",
                 "line2":"2 48274  41.4709 326.6399 0007024  46.2978 313.8441 15.60270125320805",
                 "epoch":"2026-12-11T03:06:53+00:00","fetched_at":"2026-12-11T11:01:54+00:00","source":"CelesTrak GP"}},
         "checked_at":"2026-12-11T11:01:54+00:00","source":"CelesTrak GP / GROUP STATIONS",
         "method":"SGP4 computed in browser","refresh_interval_minutes":120}
    """.trimIndent()

    @Test fun bothStationsParse() {
        val elements = OrbitRepository.parse(JSONObject(response))
        assertEquals(setOf("iss", "tiangong"), elements.stations.keys)
        assertEquals(25544, elements.stations.getValue("iss").satellite.catalogNumber)
        assertEquals(1_796_986_914_000L, elements.checkedAtMillis)
    }

    @Test fun aStationWithBrokenElementsIsLeftOut() {
        val broken = response.replace("0  9994", "0  9995")
        val elements = OrbitRepository.parse(JSONObject(broken))
        assertEquals(setOf("iss"), elements.stations.keys)
    }

    @Test fun noValidStationsFails() {
        val result = runCatching { OrbitRepository.parse(JSONObject("""{"stations":{}}""")) }
        assertTrue(result.isFailure)
    }
}
