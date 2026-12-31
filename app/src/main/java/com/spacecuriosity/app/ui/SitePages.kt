package com.spacecuriosity.app.ui

data class SitePage(
    val title: String,
    val path: String,
    val group: String,
    val description: String = "",
    val cachedPath: String? = null,
    val imageUrl: String? = null
) {
    val url: String get() = "https://www.spacecuriosity.com${cachedPath ?: path}"
    val fallbackUrl: String? get() = cachedPath?.let { "https://www.spacecuriosity.com$path" }
}

object SitePages {
    // Keep Explore focused on the app's actual space topics, in a predictable reading order.
    val all = listOf(
        SitePage("All Stories", "/stories/", "Stories", "Every article"),
        SitePage("Launch Schedule", "/launch-schedule/", "Launches", "Live missions and current countdowns"),
        SitePage("Past Launches", "/past-launches/", "Launches", "Completed missions and launch archive"),
        SitePage("Spaceflight Statistics", "/spaceflight-statistics/", "Launches", "Launches since 1957"),
        SitePage("Who Is in Space", "/who-is-in-space/", "Space Stations", "People currently in orbit"),
        SitePage("Orbital Outposts", "/orbital-outposts/", "Space Stations", "Space stations, crews and docked vehicles"),
        SitePage("Orbital Tracker", "/orbital-tracker/", "Space Stations", "ISS and Tiangong ground tracks"),
        SitePage("Satellite Tracker", "/satellite-tracker/", "Satellite Tracker", "Live on a 3D globe"),
        SitePage("Orbital Events", "/orbital-events/", "Space Stations", "Dockings and spacewalks"),
        SitePage("Deep Space Network", "/deep-space-network/", "Deep Space", "NASA antenna and spacecraft communications"),
        SitePage("Sun", "/sun/", "Solar System"),
        SitePage("Mercury", "/mercury/", "Solar System"),
        SitePage("Venus", "/venus/", "Solar System"),
        SitePage("Earth", "/earth/", "Solar System"),
        SitePage("Our Moon", "/moon/", "Solar System"),
        SitePage("Mars", "/mars/", "Solar System", "Missions, rovers and exploration"),
        SitePage("Jupiter", "/jupiter/", "Solar System"),
        SitePage("Saturn", "/saturn/", "Solar System"),
        SitePage("Uranus", "/uranus/", "Solar System"),
        SitePage("Neptune", "/neptune/", "Solar System"),
        SitePage("Sky Tonight", "/tonight/", "Sky", "Planets and passes"),
        SitePage("Eclipses", "/eclipses/", "Sky", "Dates and maps"),
        SitePage("Deep Space", "/deep-space/", "Deep Space", "Beyond the planets"),
        SitePage("Exoplanet Explorer", "/exoplanet-explorer/", "Deep Space", "Planets around other stars"),
        SitePage("Spacecraft Now", "/spacecraft/", "Spacecraft", "Where each one is, live"),
        SitePage("Voyager 1", "/voyager-1/", "Spacecraft", "Farthest spacecraft from Earth"),
        SitePage("Voyager 2", "/voyager-2/", "Spacecraft", "Only visitor to Uranus and Neptune"),
        SitePage("New Horizons", "/new-horizons/", "Spacecraft", "Flew past Pluto and Arrokoth"),
        SitePage("Parker Solar Probe", "/parker-solar-probe/", "Spacecraft", "Closest passes to the Sun"),
        SitePage("Europa Clipper", "/europa-clipper/", "Spacecraft", "On its way to Jupiter's moon Europa"),
        SitePage("Juno", "/juno/", "Spacecraft", "In orbit around Jupiter"),
        SitePage("Cassini", "/cassini/", "Spacecraft", "13 years at Saturn, ended in 2017"),
        SitePage("James Webb Space Telescope", "/jwst/", "Deep Space"),
        SitePage("Hubble Space Telescope", "/hubble/", "Deep Space"),
        SitePage("Nancy Grace Roman Space Telescope", "/roman/", "Deep Space")
    )

    /**
     * The bar's title once a link has led away from [opened]: the app's own name for a page it lists, else the
     * page's title without the site name and slogan. Null while [opened] itself is on screen.
     */
    fun barTitle(opened: SitePage, currentUrl: String?, webTitle: String?): String? {
        val current = currentUrl?.let(::address) ?: return null
        if (current == address(opened.url) || current == opened.fallbackUrl?.let(::address)) return null
        all.firstOrNull { address(it.url) == current }?.let { return it.title }
        val title = webTitle?.trim().orEmpty()
        // Until a page has loaded, the web view reports its address as the title.
        if (title.isEmpty() || title.startsWith("http") || "spacecuriosity.com/" in title) return null
        val name = title.replace(SITE_NAME_AT_END, "")
        return if ("://explore." in current) name.substringBefore(": ") else name
    }

    private val SITE_NAME_AT_END = Regex("\\s*[|–—-]\\s*Space ?Curiosity\\s*$", RegexOption.IGNORE_CASE)

    private fun address(url: String): String = url.substringBefore('#').substringBefore('?').trimEnd('/')
}
