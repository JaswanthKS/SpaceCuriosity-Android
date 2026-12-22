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
        SitePage("All Stories", "/stories/", "Stories", "Every SpaceCuriosity article"),
        SitePage("Launch Schedule", "/launch-schedule/", "Launches", "Live missions and current countdowns"),
        SitePage("Past Launches", "/past-launches/", "Launches", "Completed missions and launch archive"),
        SitePage("Spaceflight Statistics", "/spaceflight-statistics/", "Launches", "Every launch since 1957 in numbers"),
        SitePage("Who Is in Space", "/who-is-in-space/", "Space Stations", "People currently in orbit"),
        SitePage("Orbital Outposts", "/orbital-outposts/", "Space Stations", "Space stations, crews and docked vehicles"),
        SitePage("Orbital Tracker", "/orbital-tracker/", "Space Stations", "ISS and Tiangong ground tracks"),
        SitePage("Satellite Tracker", "/satellite-tracker/", "Satellite Tracker", "Find any satellite on a 3D globe"),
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
        SitePage("Deep Space", "/deep-space/", "Deep Space"),
        SitePage("Voyager 1", "/voyager-1/", "Deep Space", "NASA/JPL interstellar mission and spacecraft status"),
        SitePage("Voyager 2", "/voyager-2/", "Deep Space", "NASA/JPL Grand Tour and interstellar mission"),
        SitePage("James Webb Space Telescope", "/jwst/", "Deep Space"),
        SitePage("Hubble Space Telescope", "/hubble/", "Deep Space"),
        SitePage("Nancy Grace Roman Space Telescope", "/roman/", "Deep Space")
    )
}
