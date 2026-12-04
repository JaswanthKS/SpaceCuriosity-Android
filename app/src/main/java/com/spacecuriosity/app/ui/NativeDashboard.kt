package com.spacecuriosity.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.data.LaunchFeedSnapshot
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.SavedArticleStore
import com.spacecuriosity.app.data.SiteArticle
import com.spacecuriosity.app.data.SiteRepository
import com.spacecuriosity.app.data.UpcomingLaunch
import com.spacecuriosity.app.widgets.NextLaunchWidgetProvider
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val White = SpacePalette.Text
private val Muted = SpacePalette.Muted
private val Card = SpacePalette.Surface
private val Raised = SpacePalette.Raised

@Composable
fun SpaceDashboardScreen(
    openPage: (SitePage) -> Unit,
    openUrl: (String, String) -> Unit,
    onOpenExplore: (String) -> Unit
) {
    val context = LocalContext.current
    var launches by remember { mutableStateOf<Result<LaunchFeedSnapshot>?>(null) }
    var articles by remember { mutableStateOf<Result<List<SiteArticle>>?>(null) }
    LaunchedEffect(Unit) {
        launches = LaunchRepository.latest()
        NextLaunchWidgetProvider.refreshAll(context)
        articles = SiteRepository.latestArticles()
    }
    val nextLaunch = launches?.getOrNull()?.launches
        ?.firstOrNull { it.launchAtMillis > System.currentTimeMillis() }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(nextLaunch?.id, nextLaunch?.countdownEligible) {
        if (nextLaunch?.countdownEligible == true) {
            while (nextLaunch.launchAtMillis > System.currentTimeMillis()) {
                nowMillis = System.currentTimeMillis()
                delay(1_000)
            }
        }
    }
    val stationPages = SitePages.all.associateBy { it.path }
    val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SPACE CURIOSITY", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
                    Text("Your space, at a glance", color = White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold)
                    Text(today, color = Muted, fontSize = 13.sp)
                }
                Text("◌", color = White, fontSize = 34.sp, modifier = Modifier.padding(start = 12.dp))
            }
        }

        item {
            if (nextLaunch == null) {
                DashboardLaunchCard(
                    title = if (launches == null) "Loading launch data…" else "Launch schedule",
                    detail = launches?.exceptionOrNull()?.let { "Launch feed is temporarily unavailable." }
                        ?: "Open the current SpaceCuriosity schedule.",
                    timestamp = launches?.getOrNull()?.let(::feedTimestamp),
                    onClick = { openPage(SitePages.all.first { it.path == "/launch-schedule/" }) }
                )
            } else {
                DashboardLaunchCard(
                    title = nextLaunch.title,
                    detail = countdownLabel(nextLaunch, nowMillis) ?: launchDate(nextLaunch),
                    timestamp = launches?.getOrNull()?.let(::feedTimestamp),
                    onClick = { openPage(SitePages.all.first { it.path == "/launch-schedule/" }) }
                )
            }
        }

        item {
            Text("SPACE STATIONS", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StationShortcut(
                    name = "ISS",
                    detail = "Crew and station",
                    icon = Icons.Outlined.Groups,
                    modifier = Modifier.weight(1f)
                ) { openPage(stationPages.getValue("/who-is-in-space/")) }
                StationShortcut(
                    name = "Tiangong",
                    detail = "Orbital outpost",
                    icon = Icons.Outlined.SatelliteAlt,
                    modifier = Modifier.weight(1f)
                ) { openPage(stationPages.getValue("/orbital-outposts/")) }
            }
            Spacer(Modifier.height(9.dp))
            StationShortcut(
                name = "ISS + Tiangong live tracker",
                detail = "Positions, orbit paths and station details",
                icon = Icons.Outlined.SatelliteAlt,
                modifier = Modifier.fillMaxWidth()
            ) { openPage(stationPages.getValue("/orbital-tracker/")) }
        }

        item {
            Text("LATEST FROM SPACE CURIOSITY", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        }

        when (val state = articles) {
            null -> item { Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } }
            else -> {
                val stories = state.getOrNull().orEmpty()
                if (stories.isEmpty()) {
                    item { DashboardInfoCard("Stories are unavailable right now", "Try again when your connection is available.") }
                } else {
                    items(stories.take(3), key = { it.id }) { article ->
                        DashboardStoryCard(article, openUrl)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardAction("Browse all stories", Modifier.weight(1f)) {
                    openPage(SitePages.all.first { it.path == "/stories/" })
                }
                DashboardAction("Explore space", Modifier.weight(1f)) { onOpenExplore("") }
            }
        }

        item { Text("ALERT PREFERENCES", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold) }
        item { LaunchAlertsCard() }
        item { ArticlePushCard() }
    }
}

@Composable
private fun DashboardLaunchCard(
    title: String,
    detail: String,
    timestamp: String?,
    onClick: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Raised)
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = White, modifier = Modifier.size(20.dp))
            Text("  NEXT LAUNCH", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = White, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 19.sp)
        if (timestamp != null) {
            Spacer(Modifier.height(11.dp))
            Text(timestamp, color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("OPEN LAUNCH SCHEDULE  →", color = White, fontSize = 10.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StationShortcut(
    name: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Card).clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = White, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(name, color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DashboardStoryCard(article: SiteArticle, openUrl: (String, String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .clickable { openUrl(article.title, article.url) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(article.published, color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(5.dp))
            Text(article.title, color = White, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (article.excerpt.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(article.excerpt, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.size(10.dp))
        SaveArticleButton(article)
    }
}

@Composable
private fun SaveArticleButton(article: SiteArticle) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    androidx.compose.material3.IconButton(onClick = { saved = SavedArticleStore.toggle(context, article) }) {
        Icon(
            imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove saved article" else "Save article",
            tint = White
        )
    }
}

@Composable
private fun DashboardAction(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        title,
        modifier.clip(RoundedCornerShape(14.dp)).background(Card).clickable(onClick = onClick).padding(14.dp),
        color = White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun DashboardInfoCard(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Text(title, color = White, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
fun NativeLaunchesScreen(openPage: (SitePage) -> Unit) {
    var result by remember { mutableStateOf<Result<LaunchFeedSnapshot>?>(null) }
    LaunchedEffect(Unit) { result = LaunchRepository.latest(forceRefresh = true) }
    val snapshot = result?.getOrNull()
    val launches = snapshot?.launches.orEmpty().filter { it.launchAtMillis >= System.currentTimeMillis() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp)) {
            Text("Launches", color = White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Text(
                snapshot?.let { "Updated ${feedTimestamp(it)} · ${it.source} feed" }
                    ?: "Upcoming missions from SpaceCuriosity",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp
            )
        }
        when {
            result == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
            launches.isEmpty() -> Column(Modifier.padding(18.dp)) {
                DashboardInfoCard(
                    "Launch data is unavailable",
                    result?.exceptionOrNull()?.message ?: "Open the live launch schedule to see current mission details."
                )
                Spacer(Modifier.height(12.dp))
                DashboardAction("Open live launch schedule", Modifier.fillMaxWidth()) {
                    openPage(SitePages.all.first { it.path == "/launch-schedule/" })
                }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(launches.take(30), key = { it.id }) { launch ->
                    LaunchListCard(launch) {
                        val uri = android.net.Uri.parse(launch.url)
                        val path = uri.encodedPath?.takeIf { it.startsWith("/") } ?: "/launch-schedule/"
                        val query = uri.encodedQuery?.let { "?$it" }.orEmpty()
                        openPage(SitePage(launch.title, path + query, "Launches"))
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchListCard(launch: UpcomingLaunch, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Card)
            .clickable(onClick = onClick).padding(16.dp)
    ) {
        Text(launch.status.uppercase(), color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(launch.title, color = White, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(launchDate(launch), color = SpacePalette.Secondary, fontSize = 13.sp)
    }
}

private fun countdownLabel(launch: UpcomingLaunch, nowMillis: Long): String? {
    if (!launch.precise || !launch.countdownEligible || !launch.readiness.equals("go", true) || launch.isLive) return null
    val seconds = ((launch.launchAtMillis - nowMillis).coerceAtLeast(0L) / 1_000L)
    if (seconds <= 0L) return null
    val hours = seconds / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainingSeconds = seconds % 60L
    return "T− ${hours}h ${minutes}m ${remainingSeconds}s"
}

private fun launchDate(launch: UpcomingLaunch): String {
    val date = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
    return if (launch.precise) date else "NET $date"
}

private fun feedTimestamp(snapshot: LaunchFeedSnapshot): String {
    val time = DateTimeFormatter.ofPattern("h:mm a z", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(snapshot.fetchedAtMillis))
    return "${if (snapshot.stale) "Cached" else "Updated"} $time"
}
