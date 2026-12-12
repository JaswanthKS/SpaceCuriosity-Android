package com.spacecuriosity.app.orbit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class WorldGridTest {
    companion object {
        @BeforeClass @JvmStatic fun load() {
            val assets = File("src/main/assets/orbit")
            WorldGrid.install(File(assets, "world-grid.rle").readBytes(), File(assets, "world-names.txt").readLines())
        }
    }

    @Test fun countriesAreFound() {
        assertEquals("United States", WorldGrid.placeName(40.7, -74.0))
        assertEquals("India", WorldGrid.placeName(28.6, 77.2))
        assertEquals("Australia", WorldGrid.placeName(-25.0, 135.0))
        assertTrue(WorldGrid.isLand(51.5, -0.1))
    }

    @Test fun seasAndOceansAreNamed() {
        assertFalse(WorldGrid.isLand(0.0, -140.0))
        assertEquals("Pacific Ocean", WorldGrid.placeName(0.0, -140.0))
        assertEquals("Indian Ocean", WorldGrid.placeName(-30.0, 80.0))
        assertEquals("Atlantic Ocean", WorldGrid.placeName(30.0, -40.0))
    }

    @Test fun overTextReadsNaturally() {
        assertEquals("Over the United States", WorldGrid.overText(40.7, -74.0))
        assertEquals("Over India", WorldGrid.overText(28.6, 77.2))
        assertEquals("Over the Indian Ocean", WorldGrid.overText(-30.0, 80.0))
    }
}
