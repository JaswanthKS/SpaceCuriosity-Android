package com.spacecuriosity.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PastLaunchParserTest {
    // Mirrors the card markup rendered by the site's launches plugin for its archive.
    private val readyCard = """
        <article class="sc-launch" data-launch-id="abc-123" data-launch-detail-url="https://www.spacecuriosity.com/launches/oneweb-21/" data-sc-item data-sc-status="success" data-sc-last-updated="" data-sc-window-start="" data-sc-window-end="" data-sc-search="falcon 9 block 5 | oneweb 21" data-sc-provider="SpaceX" data-sc-rocket="Falcon 9 Block 5" data-sc-site="Space Launch Complex 4E" data-sc-country="USA" data-sc-year="2026" data-sc-date="2026-12-07" data-sc-timestamp="1796658600" data-sc-kind="success">
          <div class="sc-launch__visual">
              <img class="sc-launch__image" src="https://images.example.org/f9.jpg"
                alt="Image supplied by The Space Devs" data-sc-image-index="0"
                data-sc-image-options="[{&quot;url&quot;:&quot;https:\/\/images.example.org\/f9.jpg&quot;}]"
                referrerpolicy="no-referrer" loading="lazy" decoding="async" />
            <div class="sc-launch__visual-top"><span class="sc-launch__index">PAST MISSION</span><span class="sc-launch__status">Launch Successful</span></div>
          </div>
          <div class="sc-launch__body">
            <p class="sc-launch__provider">SpaceX</p>
            <h3><a class="sc-launch__mission-link" href="https://www.spacecuriosity.com/launches/oneweb-21/">Falcon 9 Block 5 | OneWeb 21</a></h3>
            <p class="sc-launch__rocket">Falcon 9 Block 5</p>
            <div class="sc-launch__launch-time"><span>LAUNCH DATE</span><time data-sc-time="2026-12-07T15:50:00Z" data-sc-precise="1" data-sc-countdown-eligible="0">Dec 7, 2026 · 15:50 UTC</time></div>
            <p class="sc-launch__location"><span aria-hidden="true">⌖</span> Space Launch Complex 4E, Vandenberg SFB, CA, USA</p>
            <a class="sc-launch__watch" href="https://www.youtube.com/watch?v=abc&amp;t=1" target="_blank" rel="noopener noreferrer">▶ Watch launch footage <span aria-hidden="true">↗</span></a>
            <details class="sc-launch__details" data-sc-details="abc-123"><summary>Mission briefing <span aria-hidden="true">+</span></summary><div class="sc-launch__detail-body">
              <p>A batch of 32 satellites for OneWeb&#039;s broadband constellation.</p>
            </div></details>
          </div>
        </article>
    """.trimIndent()

    private val pendingCard = """
        <article class="sc-launch" data-launch-id="def-456" data-sc-item data-sc-status="failure" data-sc-provider="China Aerospace Science and Technology Corporation" data-sc-rocket="Long March 7A" data-sc-site="LC-201" data-sc-country="CHN" data-sc-timestamp="1700000000" data-sc-kind="failure">
          <div class="sc-launch__visual sc-launch__visual--fallback">
            <div class="sc-launch__visual-top"><span class="sc-launch__index">PAST MISSION</span><span class="sc-launch__status sc-launch__status--critical">Launch Failure</span></div>
          </div>
          <div class="sc-launch__body">
            <h3>Long March 7A | ChinaSat 4B</h3>
            <div class="sc-launch__launch-time"><span>LAUNCH DATE</span><time data-sc-time="2023-11-14T22:13:20Z" data-sc-precise="0">Nov 14, 2023 · Estimated</time></div>
            <p class="sc-launch__location"><span aria-hidden="true">⌖</span> LC-201, Wenchang</p>
            <p class="sc-history__detail-pending">Mission page will appear as detailed records are imported.</p>
            <details class="sc-launch__details"><summary>Mission briefing</summary><div class="sc-launch__detail-body">
              <p>Mission details have not yet been published.</p>
            </div></details>
          </div>
        </article>
    """.trimIndent()

    @Test
    fun parsesReadyMissionCard() {
        val launch = PastLaunchParser.parse(readyCard).single()
        assertEquals("abc-123", launch.id)
        assertEquals("Falcon 9 Block 5 | OneWeb 21", launch.name)
        assertEquals("SpaceX", launch.provider)
        assertEquals(1796658600_000L, launch.launchAtMillis)
        assertTrue(launch.precise)
        assertEquals("Launch Successful", launch.status)
        assertEquals("success", launch.outcome)
        assertEquals("https://images.example.org/f9.jpg", launch.imageUrl)
        assertEquals("https://www.spacecuriosity.com/launches/oneweb-21/", launch.detailUrl)
        assertEquals("https://www.youtube.com/watch?v=abc&t=1", launch.webcastUrl)
        assertEquals("Space Launch Complex 4E, Vandenberg SFB, CA, USA", launch.location)
        assertEquals("A batch of 32 satellites for OneWeb's broadband constellation.", launch.description)
    }

    @Test
    fun parsesCardWithoutPageImageOrBriefing() {
        val launches = PastLaunchParser.parse(readyCard + "\n" + pendingCard)
        assertEquals(2, launches.size)
        val failed = launches[1]
        assertEquals("Long March 7A | ChinaSat 4B", failed.name)
        assertEquals("failure", failed.outcome)
        assertEquals("Launch Failure", failed.status)
        assertFalse(failed.precise)
        assertNull(failed.imageUrl)
        assertNull(failed.detailUrl)
        assertNull(failed.webcastUrl)
        assertEquals("", failed.description)
    }

    @Test
    fun skipsMalformedCards() {
        assertTrue(PastLaunchParser.parse("<article class=\"sc-launch\"><h3>No id</h3></article>").isEmpty())
        assertTrue(PastLaunchParser.parse("").isEmpty())
    }
}
