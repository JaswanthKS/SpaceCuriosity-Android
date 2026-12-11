package com.spacecuriosity.app.orbit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Sgp4Test {
    // Vallado's SGP4 verification case 00005 (Vanguard 1).
    private val vanguard = Sgp4.parse(
        "1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753",
        "2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667"
    )

    // ISS elements served by SpaceCuriosity on Dec 11, 2026.
    private val iss = Sgp4.parse(
        "1 25544U 98067A   26344.87284597  .00007686  00000+0  14332-3 0  9991",
        "2 25544  51.6304 145.6523 0007214 116.1012 244.0720 15.49825926599141"
    )

    private fun assertPosition(expected: DoubleArray, state: Sgp4.State?) {
        assertNotNull(state)
        assertEquals(expected[0], state!!.x, 1e-6)
        assertEquals(expected[1], state.y, 1e-6)
        assertEquals(expected[2], state.z, 1e-6)
    }

    @Test fun matchesTheVerificationVectors() {
        assertPosition(doubleArrayOf(7022.46529266, -1400.08296755, 0.03995155), Sgp4.propagateMinutes(vanguard, 0.0))
        assertPosition(doubleArrayOf(-7154.03120202, -3783.17682504, -3536.19412294), Sgp4.propagateMinutes(vanguard, 360.0))
    }

    @Test fun matchesTheReferenceLibraryForTheIss() {
        // Values from Vallado's python-sgp4 (WGS-72, improved mode) for the same elements.
        assertPosition(doubleArrayOf(-5612.83938276, 3835.66827901, 0.00236847), Sgp4.propagateMinutes(iss, 0.0))
        assertPosition(doubleArrayOf(5408.23330911, -4100.04814510, -319.50461338), Sgp4.propagateMinutes(iss, 1440.0))
    }

    @Test fun issIsAtStationHeightAndSpeed() {
        val millis = 1_797_000_000_000L // 2026-12-11T14:40:00Z
        val state = Sgp4.propagate(iss, millis)!!
        val geo = Sgp4.geodetic(state, millis)
        // Skyfield gives 14.0103° N, 10.3377° E, 413.62 km for this moment.
        assertEquals(14.0103, geo.latitudeDeg, 0.01)
        assertEquals(10.3377, geo.longitudeDeg, 0.01)
        assertEquals(413.62, geo.heightKm, 0.5)
        assertEquals(27_600.0, state.speedKmh(), 100.0)
        assertEquals(92.9, iss.periodMinutes, 0.2)
    }

    @Test fun sunIsOverTheSouthernTropicInDecember() {
        val sun = Sgp4.subsolarPoint(1_797_000_000_000L)
        assertEquals(-23.0, sun[0], 0.2)
        assertEquals(-41.7, sun[1], 0.3)
    }

    @Test fun badElementsAreRejected() {
        assertFalse(Sgp4.checksumOk("1 25544U 98067A   26344.87284597  .00007686  00000+0  14332-3 0  9992"))
        assertTrue(Sgp4.checksumOk("1 25544U 98067A   26344.87284597  .00007686  00000+0  14332-3 0  9991"))
        val failed = runCatching {
            Sgp4.parse(
                "1 25544U 98067A   26344.87284597  .00007686  00000+0  14332-3 0  9992",
                "2 25544  51.6304 145.6523 0007214 116.1012 244.0720 15.49825926599141"
            )
        }
        assertTrue(failed.isFailure)
    }
}
