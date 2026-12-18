package com.spacecuriosity.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.data.AgencyBuilder
import com.spacecuriosity.app.data.AgencyProfile
import com.spacecuriosity.app.data.LaunchDetail
import com.spacecuriosity.app.data.LaunchDetailParser
import com.spacecuriosity.app.data.FleetRocket
import com.spacecuriosity.app.data.FleetSite
import com.spacecuriosity.app.data.FleetStats
import com.spacecuriosity.app.data.FleetStatus
import com.spacecuriosity.app.data.LaunchLibrary
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.LibraryRow
import com.spacecuriosity.app.data.PadInfo
import com.spacecuriosity.app.data.RocketLaunches
import com.spacecuriosity.app.data.RocketInfo
import com.spacecuriosity.app.data.TimePrecision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.util.Locale

private const val SCHEDULE_URL = "https://www.spacecuriosity.com/launch-schedule/"
private const val COLLAPSED_UPCOMING = 3

/**
 * A launch company's page, opened from a launch page. Upcoming launches come from the live feed the app
 * already downloads; the company's history (every rocket and launch site) from the AWS launch library.
 * No Launch Library requests and no requests to the website.
 */
@Composable
fun AgencyScreen(
    agencyKey: String,
    onBack: () -> Unit,
    openLaunch: (String) -> Unit,
    /** A rocket's card was tapped: the company's id and the rocket, to list its launches. */
    openRocket: (Int?, FleetRocket) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var loaded by remember(agencyKey) { mutableStateOf(false) }
    var profile by remember(agencyKey) { mutableStateOf<AgencyProfile?>(null) }
    LaunchedEffect(agencyKey) {
        profile = withContext(Dispatchers.IO) { loadAgency(agencyKey) }
        loaded = true
    }

    Box(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        val current = profile
        when {
            !loaded -> Box(Modifier.fillMaxWidth().padding(top = 120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpacePalette.Accent)
            }
            current == null -> Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 72.dp)) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Couldn't load this company", color = SpacePalette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Check your connection and open the page again.",
                        color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
            }
            else -> AgencyContent(current, openLaunch) { rocket -> openRocket(current.provider.id, rocket) }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            CircleButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            Spacer(Modifier.weight(1f))
            if (current != null) {
                CircleButton(Icons.Outlined.Share, "Share") {
                    shareLaunch(context, "${current.provider.name} launches", SCHEDULE_URL)
                }
            }
        }
    }
}

private suspend fun loadAgency(key: String): AgencyProfile? = coroutineScope {
    val feed = async { LaunchRepository.latest().getOrNull() }
    val company = async { LaunchLibrary.company(key) }
    val upcoming = async { runCatching { LaunchLibrary.upcoming() }.getOrDefault(emptyList()) }
    val launches = feed.await()?.detailJson?.values?.mapNotNull { json ->
        runCatching { LaunchDetailParser.parse(JSONObject(json)) }.getOrNull()
    }.orEmpty()
    AgencyBuilder.combine(key, launches, company.await(), upcoming.await(), System.currentTimeMillis())
}

/**
 * Every launch of one rocket, opened from its card on a company page: what's still to come, then every flight,
 * newest first. Each row opens its launch page; back returns to the company.
 */
@Composable
fun RocketLaunchesScreen(companyId: Int?, rocketId: Int?, rocketName: String, onBack: () -> Unit, openLaunch: (String) -> Unit) {
    var loaded by remember(companyId, rocketId, rocketName) { mutableStateOf(false) }
    var result by remember(companyId, rocketId, rocketName) { mutableStateOf<RocketLaunches?>(null) }
    LaunchedEffect(companyId, rocketId, rocketName) {
        result = runCatching { LaunchLibrary.rocketLaunches(companyId, rocketId, rocketName) }.getOrNull()
        loaded = true
    }

    Box(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        val r = result
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 68.dp, bottom = 32.dp)) {
            item(key = "title") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        rocketName, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp
                    )
                    if (r != null) {
                        val flown = r.past.size
                        Text(
                            listOfNotNull(
                                "${String.format(Locale.US, "%,d", flown)} ${if (flown == 1) "launch" else "launches"}",
                                r.upcoming.size.takeIf { it > 0 }?.let { "$it upcoming" }
                            ).joinToString(" · "),
                            color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp
                        )
                    }
                }
            }
            when {
                !loaded -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SpacePalette.Accent)
                    }
                }
                r == null || (r.upcoming.isEmpty() && r.past.isEmpty()) -> item(key = "empty") {
                    Column(
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(SpacePalette.Raised).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            if (r == null) "Couldn't load these launches" else "No launches listed yet",
                            color = SpacePalette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (r == null) "Check your connection and open the page again." else "They'll show here once they're scheduled.",
                            color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp
                        )
                    }
                }
                else -> {
                    if (r.upcoming.isNotEmpty()) {
                        item(key = "upcoming-title") { DetailSectionTitle("Coming up") }
                        itemsIndexed(r.upcoming, key = { _, row -> "up-${row.id}" }) { index, row ->
                            LaterRow(row, groupShape(index, r.upcoming.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)) {
                                openLaunch(row.id)
                            }
                        }
                    }
                    if (r.past.isNotEmpty()) {
                        item(key = "past-title") { DetailSectionTitle(if (r.upcoming.isEmpty()) "Launches" else "Flown") }
                        itemsIndexed(r.past, key = { _, row -> "past-${row.id}" }) { index, row ->
                            val (chip, tone) = when (row.outcome) {
                                "success" -> "Success" to ChipTone.Go
                                "failure" -> "Failure" to ChipTone.Failure
                                "partial" -> "Partial" to ChipTone.Pending
                                else -> (row.status ?: "Awaiting").take(12) to ChipTone.Neutral
                            }
                            LaterRow(
                                row, groupShape(index, r.past.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                                chip = chip, tone = tone
                            ) { openLaunch(row.id) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            CircleButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
        }
    }
}

@Composable
private fun CircleButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.72f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = SpacePalette.Text)
    }
}

@Composable
private fun AgencyContent(profile: AgencyProfile, openLaunch: (String) -> Unit, openRocket: (FleetRocket) -> Unit) {
    val context = LocalContext.current
    val provider = profile.provider
    var showAll by rememberSaveable(provider.key) { mutableStateOf(false) }
    var showEarlierRockets by rememberSaveable(provider.key) { mutableStateOf(false) }
    var showEarlierSites by rememberSaveable(provider.key) { mutableStateOf(false) }
    val shownLaunches = if (showAll) profile.upcoming else profile.upcoming.take(COLLAPSED_UPCOMING)
    val shownLater = when {
        showAll -> profile.later
        else -> profile.later.take((COLLAPSED_UPCOMING - shownLaunches.size).coerceAtLeast(0))
    }
    val upcomingCount = profile.upcoming.size + profile.later.size
    val now = remember { System.currentTimeMillis() }
    val (activeRockets, earlierRockets) = profile.fleet.partition { FleetStatus.isActive(it.stats, now) }
    val (activeSites, earlierSites) = profile.fleetSites.partition { FleetStatus.isActive(it.stats, now) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item(key = "cover") { Cover(profile.heroImageUrl) }
        item(key = "header") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    // logos are made for light backgrounds (SpaceX's black wordmark, ULA's navy): give them a white badge
                    Modifier.size(56.dp).clip(CookieShape).background(if (provider.logoUrl != null) Color.White else SpacePalette.Highest),
                    contentAlignment = Alignment.Center
                ) {
                    if (provider.logoUrl != null) {
                        AsyncImage(
                            model = provider.logoUrl,
                            contentDescription = "${provider.name} logo",
                            modifier = Modifier.size(56.dp).padding(9.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(Icons.Outlined.Business, contentDescription = null, tint = SpacePalette.Secondary, modifier = Modifier.size(26.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        provider.label,
                        color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp
                    )
                    if (provider.label != provider.name) {
                        Text(provider.name, color = SpacePalette.Text, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                    val subline = listOfNotNull(provider.type?.let { "$it launch provider" }, provider.countries).joinToString(" · ")
                    if (subline.isNotEmpty()) {
                        Text(subline, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        val facts = listOfNotNull(
            profile.launchesThisYear?.let { "$it launches in ${profile.year}" },
            provider.totalLaunches?.takeIf { it > 0 }?.let { "${String.format(Locale.US, "%,d", it)} launches all time" },
            provider.consecutiveSuccesses?.takeIf { it > 1 }?.let { "$it successes in a row" },
            provider.foundingYear?.takeIf { it > 0 }?.let { "Founded $it" }
        )
        if (facts.isNotEmpty()) {
            item(key = "facts") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    facts.forEach { fact ->
                        Text(
                            fact,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SpacePalette.SecondaryContainer)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            color = SpacePalette.OnSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1
                        )
                    }
                }
            }
        }

        if (profile.fleet.isNotEmpty()) {
            if (activeRockets.isNotEmpty()) {
                item(key = "fleet-title") { DetailSectionTitle("Rockets") }
                item(key = "fleet") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeRockets, key = { "fleet-${it.id ?: it.fullName}" }) { rocket ->
                            FleetRocketTile(rocket, FleetStatus.tileLine(rocket, profile.fleet, now)) { openRocket(rocket) }
                        }
                    }
                }
            }
            if (earlierRockets.isNotEmpty()) {
                item(key = "earlier-rockets-title") {
                    ToggleHeading(
                        title = if (activeRockets.isEmpty()) "Rockets" else "Earlier rockets",
                        toggle = if (showEarlierRockets) "Hide" else "Show (${earlierRockets.size})"
                    ) { showEarlierRockets = !showEarlierRockets }
                }
                if (showEarlierRockets) {
                    earlierRockets.forEachIndexed { index, rocket ->
                        item(key = "earlier-rocket-$index") {
                            HistoryRow(
                                icon = Icons.Outlined.RocketLaunch,
                                title = rocket.fullName,
                                lines = listOf(historyLine(rocket.stats), FleetStatus.label(rocket.stats, now)),
                                shape = groupShape(index, earlierRockets.size),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                                onClick = { openRocket(rocket) }
                            )
                        }
                    }
                }
            }
        } else if (profile.rockets.isNotEmpty()) {
            item(key = "rockets-title") { DetailSectionTitle("Rockets") }
            item(key = "rockets") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profile.rockets, key = { it.name }) { rocket -> RocketTile(rocket) }
                }
            }
        }

        if (profile.spacecraft.isNotEmpty()) {
            item(key = "craft-title") { DetailSectionTitle("Spacecraft") }
            item(key = "craft") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profile.spacecraft.forEach { name ->
                        Text(
                            name,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .border(1.dp, SpacePalette.Outline, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1
                        )
                    }
                }
            }
        }

        if (profile.fleetSites.isNotEmpty()) {
            if (activeSites.isNotEmpty()) {
                item(key = "fleet-sites-title") { DetailSectionTitle("Launch sites") }
                activeSites.forEachIndexed { index, site ->
                    item(key = "fleet-site-$index") {
                        val pad = site.asPad()
                        SiteRow(
                            pad, groupShape(index, activeSites.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                            detail = historyLine(site.stats)
                        ) { mapsUriFor(pad)?.let { openExternal(context, it) } }
                    }
                }
            }
            if (earlierSites.isNotEmpty()) {
                item(key = "earlier-sites-title") {
                    ToggleHeading(
                        title = if (activeSites.isEmpty()) "Launch sites" else "Earlier launch sites",
                        toggle = if (showEarlierSites) "Hide" else "Show (${earlierSites.size})"
                    ) { showEarlierSites = !showEarlierSites }
                }
                if (showEarlierSites) {
                    earlierSites.forEachIndexed { index, site ->
                        item(key = "earlier-site-$index") {
                            val pad = site.asPad()
                            SiteRow(
                                pad, groupShape(index, earlierSites.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                                detail = historyLine(site.stats)
                            ) { mapsUriFor(pad)?.let { openExternal(context, it) } }
                        }
                    }
                }
            }
        } else if (profile.sites.isNotEmpty()) {
            item(key = "sites-title") { DetailSectionTitle("Launch sites") }
            profile.sites.forEachIndexed { index, site ->
                item(key = "site-$index") {
                    SiteRow(site, groupShape(index, profile.sites.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)) {
                        mapsUriFor(site)?.let { openExternal(context, it) }
                    }
                }
            }
        }

        if (upcomingCount > 0) {
            item(key = "next-title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Next up", Modifier.weight(1f), color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    if (upcomingCount > COLLAPSED_UPCOMING) {
                        Text(
                            if (showAll) "Show fewer" else "All upcoming ($upcomingCount)",
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { showAll = !showAll }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            color = SpacePalette.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            val shownTotal = shownLaunches.size + shownLater.size
            shownLaunches.forEachIndexed { index, launch ->
                item(key = "launch-${launch.id}") {
                    UpcomingRow(
                        launch,
                        groupShape(index, shownTotal),
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                    ) { openLaunch(launch.id) }
                }
            }
            shownLater.forEachIndexed { index, row ->
                item(key = "later-${row.id}") {
                    LaterRow(
                        row,
                        groupShape(shownLaunches.size + index, shownTotal),
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                    ) { openLaunch(row.id) }
                }
            }
        }

        val hasAbout = provider.description != null || provider.administrator != null ||
            provider.websiteUrl != null || provider.wikiUrl != null
        if (hasAbout) {
            item(key = "about-title") { DetailSectionTitle("About") }
            item(key = "about") {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    provider.description?.let { Text(it, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 24.sp) }
                    provider.administrator?.let { Text(it, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp) }
                    if (provider.websiteUrl != null || provider.wikiUrl != null) {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            provider.websiteUrl?.let { url -> SmallTonalButton("Website", Icons.Outlined.Public) { openExternal(context, url) } }
                            provider.wikiUrl?.let { url -> SmallTonalButton("Wikipedia", Icons.Outlined.Public) { openExternal(context, url) } }
                        }
                    }
                }
            }
        }

        item(key = "footer") {
            Text(
                "Data: The Space Devs Launch Library 2, through SpaceCuriosity's launch library",
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                color = SpacePalette.Muted, fontSize = 12.sp, lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun Cover(imageUrl: String?) {
    Box(Modifier.fillMaxWidth().height(280.dp)) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().background(SpacePalette.Surface),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().background(SpacePalette.AccentContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(56.dp))
            }
        }
        // The page's top edge rises over the photo, like a sheet.
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(28.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(SpacePalette.Black)
        )
    }
}

@Composable
private fun RocketTile(rocket: RocketInfo) {
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised)) {
        Box(Modifier.fillMaxWidth().height(120.dp).background(SpacePalette.AccentContainer), contentAlignment = Alignment.Center) {
            if (rocket.imageUrl != null) {
                AsyncImage(model = rocket.imageUrl, contentDescription = rocket.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Text(rocket.name, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val line = when {
                (rocket.totalLaunches ?: 0) > 0 -> "${String.format(Locale.US, "%,d", rocket.totalLaunches)} launches"
                rocket.active == true -> "Active"
                else -> null
            }
            line?.let { Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp) }
        }
    }
}

@Composable
private fun FleetRocketTile(rocket: FleetRocket, line: String, onClick: () -> Unit) {
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(120.dp).background(SpacePalette.AccentContainer), contentAlignment = Alignment.Center) {
            if (rocket.imageUrl != null) {
                AsyncImage(model = rocket.imageUrl, contentDescription = rocket.fullName, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Text(rocket.fullName, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(line, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ToggleHeading(title: String, toggle: String, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            toggle,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(horizontal = 8.dp, vertical = 6.dp),
            color = SpacePalette.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HistoryRow(
    icon: ImageVector,
    title: String,
    lines: List<String>,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Raised)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(SpacePalette.SecondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            lines.filter { it.isNotBlank() }.forEach { Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp) }
        }
        if (onClick != null) ChevronIcon()
    }
}

@Composable
private fun LaterRow(
    row: LibraryRow,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    chip: String = (row.status ?: "TBD").take(12),
    tone: ChipTone = ChipTone.Pending,
    onClick: () -> Unit
) {
    val parts = row.name.split(" | ", limit = 2)
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Raised).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(row.imageUrl, Icons.Outlined.RocketLaunch, 48.dp, RoundedCornerShape(14.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                parts.getOrNull(1)?.trim() ?: row.name,
                color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(row.rocket, laterWhen(row)).joinToString(" · "),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        StatusChip(chip, tone, showIcon = false)
    }
}

private fun laterWhen(row: LibraryRow): String {
    val date = java.time.Instant.ofEpochMilli(row.netMillis).atZone(java.time.ZoneOffset.UTC)
    return when (row.precision?.lowercase()) {
        "quarter" -> "Q${(date.monthValue - 1) / 3 + 1} ${date.year}"
        "half" -> "H${if (date.monthValue <= 6) 1 else 2} ${date.year}"
        "year", "fiscal year", "decade" -> "${date.year}"
        "month" -> date.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        else -> date.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }
}

/** "37 launches · 2006–2026" for a rocket or site. */
private fun historyLine(stats: FleetStats): String {
    val years = listOfNotNull(stats.firstMillis, stats.lastMillis).map {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).year
    }.distinct()
    val span = when (years.size) {
        0 -> null
        1 -> "${years[0]}"
        else -> "${years.first()}–${years.last()}"
    }
    val count = when (stats.flights) {
        0 -> if (stats.upcoming > 0) "First launch coming" else null
        1 -> "1 launch"
        else -> "${String.format(Locale.US, "%,d", stats.flights)} launches"
    }
    return listOfNotNull(count, span).joinToString(" · ")
}

private fun FleetSite.asPad() = PadInfo(
    name = name, location = location, latitude = latitude, longitude = longitude,
    mapImageUrl = null, mapUrl = null, wikiUrl = null, totalLaunches = stats.flights
)

@Composable
private fun SiteRow(
    site: PadInfo,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onClick: () -> Unit
) {
    val canOpen = mapsUriFor(site) != null
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Raised)
            .then(if (canOpen) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(SpacePalette.SecondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(site.name, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            site.location?.let { Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp) }
            detail?.takeIf { it.isNotBlank() }?.let { Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp) }
        }
        if (canOpen) ChevronIcon()
    }
}

@Composable
private fun UpcomingRow(launch: LaunchDetail, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Raised).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(launch.imageUrl ?: launch.rocket?.imageUrl, Icons.Outlined.RocketLaunch, 48.dp, RoundedCornerShape(14.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                launch.missionName ?: launch.name,
                color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(launch.rocketName, whenText(launch)).joinToString(" · "),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        StatusChip(
            launch.statusAbbrev.ifBlank { launch.statusName }.take(12),
            statusTone(launch.statusName, launch.statusAbbrev),
            showIcon = false
        )
    }
}

private fun whenText(launch: LaunchDetail): String? {
    val net = launch.netMillis ?: return null
    val zone = ZoneId.systemDefault()
    return when (launch.precision) {
        TimePrecision.EXACT -> formatAt(net, zone, "EEE, MMM d · h:mm a")
        TimePrecision.HOUR -> "Around " + formatAt(net, zone, "EEE h a")
        TimePrecision.DAY -> formatAt(net, zone, "EEE, MMM d")
        TimePrecision.COARSE -> formatAt(net, zone, "MMMM yyyy")
    }
}

private fun mapsUriFor(site: PadInfo): String? = when {
    site.latitude != null && site.longitude != null ->
        "geo:${site.latitude},${site.longitude}?q=${site.latitude},${site.longitude}(${Uri.encode(site.name)})"
    site.mapUrl != null -> site.mapUrl
    else -> null
}
