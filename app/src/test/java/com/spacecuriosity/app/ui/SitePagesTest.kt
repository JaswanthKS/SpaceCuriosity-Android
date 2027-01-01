package com.spacecuriosity.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SitePagesTest {
    private val juno = SitePages.all.first { it.path == "/juno/" }

    @Test
    fun theBarKeepsTheNameOfTheOpenedPage() {
        assertNull(SitePages.barTitle(juno, juno.url, "Where Is Juno Now? Live Distance, Speed & Next Dive"))
        assertNull(SitePages.barTitle(juno, juno.url + "#map", "Where Is Juno Now?"))
    }

    @Test
    fun theBarFollowsALinkInsideThePage() {
        assertEquals(
            "Juno 3D Explorer",
            SitePages.barTitle(juno, "https://explore.spacecuriosity.com/juno/", "Juno 3D Explorer: Fly the Real Mission | SpaceCuriosity")
        )
        assertEquals("Jupiter", SitePages.barTitle(juno, "https://www.spacecuriosity.com/jupiter/", "Jupiter: Moons, Rings | SpaceCuriosity"))
        assertEquals("A story: part two", SitePages.barTitle(juno, "https://www.spacecuriosity.com/a-story/", "A story: part two - SpaceCuriosity"))
        assertNull(SitePages.barTitle(juno, "https://www.spacecuriosity.com/a-story/", "www.spacecuriosity.com/a-story/"))
    }
}
