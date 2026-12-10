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
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.PadInfo
import com.spacecuriosity.app.data.RocketInfo
import com.spacecuriosity.app.data.TimePrecision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.util.Locale

private const val SCHEDULE_URL = "https://www.spacecuriosity.com/launch-schedule/"
private const val COLLAPSED_UPCOMING = 3

/**
 * A launch company's page, opened from a launch page. Everything comes from the launch feed the
 * app already downloads: no Launch Library requests and no extra requests to the website.
 */
@Composable
fun AgencyScreen(agencyKey: String, onBack: () -> Unit, openLaunch: (String) -> Unit) {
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
                    Text("No launches from this company in the schedule", color = SpacePalette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "The app builds company pages from upcoming launches. Check back when they have one scheduled.",
                        color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
            }
            else -> AgencyContent(current, openLaunch)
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

private suspend fun loadAgency(key: String): AgencyProfile? {
    val snapshot = LaunchRepository.latest().getOrNull() ?: return null
    val launches = snapshot.detailJson.values.mapNotNull { json ->
        runCatching { LaunchDetailParser.parse(JSONObject(json)) }.getOrNull()
    }
    return AgencyBuilder.build(key, launches, System.currentTimeMillis())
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
private fun AgencyContent(profile: AgencyProfile, openLaunch: (String) -> Unit) {
    val context = LocalContext.current
    val provider = profile.provider
    var showAll by rememberSaveable(provider.key) { mutableStateOf(false) }
    val shownLaunches = if (showAll) profile.upcoming else profile.upcoming.take(COLLAPSED_UPCOMING)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item(key = "cover") { Cover(profile.heroImageUrl) }
        item(key = "header") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CookieShape).background(SpacePalette.Highest),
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
                        color = SpacePalette.Text, fontSize = 30.sp, lineHeight = 36.sp,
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

        if (profile.rockets.isNotEmpty()) {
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

        if (profile.sites.isNotEmpty()) {
            item(key = "sites-title") { DetailSectionTitle("Launch sites") }
            profile.sites.forEachIndexed { index, site ->
                item(key = "site-$index") {
                    SiteRow(site, groupShape(index, profile.sites.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)) {
                        mapsUriFor(site)?.let { openExternal(context, it) }
                    }
                }
            }
        }

        if (profile.upcoming.isNotEmpty()) {
            item(key = "next-title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Next up", Modifier.weight(1f), color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    if (profile.upcoming.size > COLLAPSED_UPCOMING) {
                        Text(
                            if (showAll) "Show fewer" else "All upcoming (${profile.upcoming.size})",
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { showAll = !showAll }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            color = SpacePalette.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            shownLaunches.forEachIndexed { index, launch ->
                item(key = "launch-${launch.id}") {
                    UpcomingRow(
                        launch,
                        groupShape(index, shownLaunches.size),
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                    ) { openLaunch(launch.id) }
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
                "Data: The Space Devs Launch Library 2, through SpaceCuriosity · built from upcoming launches",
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
private fun SiteRow(site: PadInfo, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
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
