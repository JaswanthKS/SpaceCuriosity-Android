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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.LaunchFeedSnapshot
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.SavedArticleStore
import com.spacecuriosity.app.data.SiteArticle
import com.spacecuriosity.app.data.SiteRepository
import com.spacecuriosity.app.data.UpcomingLaunch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val White = SpacePalette.Text
private val Muted = SpacePalette.Muted
private val Card = SpacePalette.Surface
private const val ISS_IMAGE =
    "https://images-assets.nasa.gov/image/iss056e201248/iss056e201248~medium.jpg"
private const val TIANGONG_IMAGE =
    "https://cdn.mos.cms.futurecdn.net/MXxb8bT3PVroyjKB8jiHu4.jpg"

@Composable
fun SpaceDashboardScreen(
    openPage: (SitePage) -> Unit,
    openUrl: (String, String) -> Unit,
    onOpenExplore: (String) -> Unit
) {
    var launches by remember { mutableStateOf<Result<LaunchFeedSnapshot>?>(null) }
    var articles by remember { mutableStateOf<Result<List<SiteArticle>>?>(null) }
    var crew by remember { mutableStateOf<Result<com.spacecuriosity.app.data.CrewSummary>?>(null) }
    LaunchedEffect(Unit) { launches = LaunchRepository.latest() }
    LaunchedEffect(Unit) { articles = SiteRepository.latestArticles() }
    LaunchedEffect(Unit) { crew = CrewRepository.latest() }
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
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val storyCount = articles?.getOrNull()?.take(3)?.size ?: 1

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.spacecuriosity_logo),
                    contentDescription = "SpaceCuriosity",
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    "SpaceCuriosity",
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    color = White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = {
                    scope.launch { listState.animateScrollToItem(6 + storyCount) }
                }) {
                    Icon(
                        Icons.Outlined.Notifications,
                        contentDescription = "Go to alert preferences",
                        tint = White,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        item {
            Column(Modifier.padding(top = 4.dp)) {
                Text("Your space, at a glance", color = White, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                Text(today, color = Muted, fontSize = 15.sp)
            }
        }

        item {
            if (nextLaunch == null) {
                DashboardLaunchCard(
                    launch = null,
                    nowMillis = nowMillis,
                    fallbackTitle = if (launches == null) "Loading launch data…" else "Launch schedule",
                    fallbackDetail = launches?.exceptionOrNull()?.let { "Launch feed is temporarily unavailable." }
                        ?: "Open the current SpaceCuriosity schedule.",
                    timestamp = launches?.getOrNull()?.let(::feedTimestamp),
                    onClick = { openPage(SitePages.all.first { it.path == "/launch-schedule/" }) }
                )
            } else {
                DashboardLaunchCard(
                    launch = nextLaunch,
                    nowMillis = nowMillis,
                    timestamp = launches?.getOrNull()?.let(::feedTimestamp),
                    onClick = { openPage(SitePages.all.first { it.path == "/launch-schedule/" }) }
                )
            }
        }

        item {
            Text("SPACE STATIONS", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StationPhotoCard(
                    name = "ISS",
                    detail = "Crew and station",
                    imageUrl = ISS_IMAGE,
                    modifier = Modifier.weight(1f)
                ) {
                    openPage(stationPages.getValue("/orbital-outposts/").copy(path = "/orbital-outposts/#iss"))
                }
                StationPhotoCard(
                    name = "Tiangong",
                    detail = "Chinese orbital outpost",
                    imageUrl = TIANGONG_IMAGE,
                    modifier = Modifier.weight(1f)
                ) {
                    openPage(stationPages.getValue("/orbital-outposts/").copy(path = "/orbital-outposts/#tiangong"))
                }
            }
            Spacer(Modifier.height(9.dp))
            CrewCard(count = crew?.getOrNull()?.count, loading = crew == null) {
                openPage(stationPages.getValue("/who-is-in-space/"))
            }
            Spacer(Modifier.height(9.dp))
            TrackerCard(
                title = "ISS + Tiangong live tracker",
                detail = "Positions, orbit paths and station details"
            ) { openPage(stationPages.getValue("/orbital-tracker/")) }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "LATEST FROM SPACE CURIOSITY",
                    modifier = Modifier.weight(1f),
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "See all  ›",
                    color = White,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        openPage(SitePages.all.first { it.path == "/stories/" })
                    }.padding(4.dp)
                )
            }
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
    launch: UpcomingLaunch?,
    nowMillis: Long,
    fallbackTitle: String = "",
    fallbackDetail: String = "",
    timestamp: String?,
    onClick: () -> Unit
) {
    val title = launch?.title ?: fallbackTitle
    val detail = launch?.let { countdownLabel(it, nowMillis) ?: launchDate(it) } ?: fallbackDetail
    Box(
        Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF101116)).clickable(onClick = onClick)
    ) {
        if (!launch?.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = launch?.imageUrl,
                contentDescription = "Rocket launch",
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Color(0xFF070A12), Color(0xFF17243A), Color(0xFF090B12)))
                )
            ) {
                Icon(
                    Icons.Outlined.RocketLaunch,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = .22f),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 36.dp).size(164.dp)
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(Color.Black.copy(alpha = .91f), Color.Black.copy(alpha = .60f), Color.Transparent)
                )
            )
        )
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
            Text(
                "NEXT LAUNCH",
                modifier = Modifier.clip(RoundedCornerShape(40.dp)).background(SpacePalette.AccentContainer)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                color = SpacePalette.Accent,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))
            Text(title, color = White, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(detail, color = SpacePalette.Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                launch?.let { if (it.countdownEligible) "Launch window countdown" else "Launch time may change" }
                    ?: "Open the current launch schedule",
                color = Color(0xFFE0E0E0),
                fontSize = 12.sp
            )
            timestamp?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Color(0xFFD0D0D0), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun StationPhotoCard(
    name: String,
    detail: String,
    imageUrl: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier.height(150.dp).clip(RoundedCornerShape(18.dp)).background(Card).clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "$name in orbit",
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = .10f), Color.Black.copy(alpha = .82f)))
        ))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(name, color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Color(0xFFE0E0E0), fontSize = 11.sp)
        }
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
        modifier.height(150.dp).clip(RoundedCornerShape(18.dp)).background(Card)
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Icon(icon, contentDescription = null, tint = White, modifier = Modifier.size(26.dp))
            Text(name, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun CrewCard(count: Int?, loading: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Card)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Groups, contentDescription = null, tint = White, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("CURRENT CREWS", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
            Text("Who is in space", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val crewDetail = count?.let {
                "$it ${if (it == 1) "person" else "people"} in space · ISS + Tiangong"
            } ?: if (loading) "Loading current crew count…" else "Crew count temporarily unavailable"
            Text(crewDetail, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = White, fontSize = 25.sp)
    }
}

@Composable
private fun TrackerCard(title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Card)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.SatelliteAlt, contentDescription = null, tint = White, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("LIVE TRACKING", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
            Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
        Text("›", color = White, fontSize = 25.sp)
    }
}

@Composable
private fun DashboardStoryCard(article: SiteArticle, openUrl: (String, String) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(21.dp))
            .background(Card).clickable { openUrl(article.title, article.url) }
    ) {
        AsyncImage(
            model = article.imageUrl,
            contentDescription = article.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .38f), Color.Black.copy(alpha = .94f)))
        ))
        Column(Modifier.align(Alignment.BottomStart).padding(17.dp)) {
            Text(article.published, color = Color(0xFFE0E0E0), fontSize = 10.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(article.title, color = White, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (article.excerpt.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(article.excerpt, color = Color(0xFFE0E0E0), fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        SaveArticleButton(article, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}


@Composable
private fun DashboardAction(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        title,
        modifier = modifier.clip(RoundedCornerShape(18.dp))
            .background(SpacePalette.AccentContainer)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        color = SpacePalette.Accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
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
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(launches) {
        while (launches.any { it.launchAtMillis > System.currentTimeMillis() }) {
            nowMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)) {
            Text("UPCOMING MISSIONS", color = SpacePalette.Accent, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Launches", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                snapshot?.let { "Updated ${feedTimestamp(it)} · ${it.source} feed" }
                    ?: "Upcoming missions from SpaceCuriosity",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp
            )
        }
        when {
            result == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpacePalette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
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
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp, top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                items(launches.take(30), key = { it.id }) { launch ->
                    LaunchListCard(launch, nowMillis) {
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
private fun LaunchListCard(launch: UpcomingLaunch, nowMillis: Long, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(SpacePalette.Surface).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        launch.imageUrl?.let { image ->
            AsyncImage(
                model = image,
                contentDescription = null,
                modifier = Modifier.size(76.dp).clip(RoundedCornerShape(17.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            Spacer(Modifier.size(13.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                launch.status.uppercase(),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(SpacePalette.AccentContainer)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                color = SpacePalette.Accent,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(7.dp))
            Text(
                listCountdownLabel(launch, nowMillis),
                color = SpacePalette.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(launch.title, color = White, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text(launchDate(launch), color = SpacePalette.Secondary, fontSize = 12.sp)
        }
        Text("›", color = SpacePalette.Accent, fontSize = 25.sp, modifier = Modifier.padding(start = 5.dp))
    }
}

private fun listCountdownLabel(launch: UpcomingLaunch, nowMillis: Long): String {
    if (launch.isLive) return "LIVE"
    val remainingMillis = launch.launchAtMillis - nowMillis
    if (remainingMillis <= 0L) return "T− time reached"

    if (!launch.precise) {
        val days = remainingMillis / 86_400_000L
        return if (days > 0) "T− ${days}d · estimated" else "T− today · time unconfirmed"
    }

    val seconds = remainingMillis / 1_000L
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainingSeconds = seconds % 60L
    return when {
        days > 0 -> "T− ${days}d ${hours}h ${minutes}m ${remainingSeconds}s"
        hours > 0 -> "T− ${hours}h ${minutes}m ${remainingSeconds}s"
        minutes > 0 -> "T− ${minutes}m ${remainingSeconds}s"
        else -> "T− ${remainingSeconds}s"
    }
}

@Composable
private fun SaveArticleButton(article: SiteArticle, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    androidx.compose.material3.IconButton(
        modifier = modifier,
        onClick = { saved = SavedArticleStore.toggle(context, article) }
    ) {
        Icon(
            imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove saved article" else "Save article",
            tint = White
        )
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
