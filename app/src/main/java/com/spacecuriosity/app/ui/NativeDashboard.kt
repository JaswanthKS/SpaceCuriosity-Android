package com.spacecuriosity.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.AwaitingLaunches
import com.spacecuriosity.app.data.LaunchDates
import com.spacecuriosity.app.data.CompanyOption
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.LaunchDetail
import com.spacecuriosity.app.data.LaunchDetailParser
import com.spacecuriosity.app.data.LaunchFeedSnapshot
import com.spacecuriosity.app.data.LaunchFilters
import com.spacecuriosity.app.data.LaunchFormat
import com.spacecuriosity.app.data.LaunchLibrary
import com.spacecuriosity.app.data.LibraryRow
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.PastFilters
import com.spacecuriosity.app.data.PastLaunch
import com.spacecuriosity.app.data.PastLaunchRepository
import com.spacecuriosity.app.data.SavedArticleStore
import com.spacecuriosity.app.data.SiteArticle
import com.spacecuriosity.app.data.SiteRepository
import com.spacecuriosity.app.data.StationRepository
import com.spacecuriosity.app.data.StationStatus
import com.spacecuriosity.app.data.UpcomingEntry
import com.spacecuriosity.app.data.UpcomingFilters
import com.spacecuriosity.app.data.UpcomingLaunch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Intent
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val FINAL_APPROACH_MS = 72 * 60 * 60 * 1000L

@Composable
fun SpaceDashboardScreen(
    openPage: (SitePage) -> Unit,
    openUrl: (String, String) -> Unit,
    openLaunch: (UpcomingLaunch) -> Unit,
    openOrbit: (String) -> Unit,
    open3d: (String) -> Unit,
    onOpenExplore: (String) -> Unit
) {
    // Each section shows what this process or the phone already has at once, then refreshes it.
    var launches by remember { mutableStateOf(LaunchRepository.peek()?.let { Result.success(it) }) }
    var articles by remember { mutableStateOf(SiteRepository.peek()?.let { Result.success(it) }) }
    var crew by remember { mutableStateOf(CrewRepository.peek()?.let { Result.success(it) }) }
    var stations by remember { mutableStateOf(StationRepository.peek()) }
    var showAlerts by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (launches == null) LaunchRepository.saved()?.let { launches = Result.success(it) }
        launches = LaunchRepository.latest()
    }
    LaunchedEffect(Unit) {
        if (articles == null) SiteRepository.saved()?.let { articles = Result.success(it) }
        articles = SiteRepository.latestArticles()
    }
    LaunchedEffect(Unit) {
        if (crew == null) CrewRepository.saved()?.let { crew = Result.success(it) }
        crew = CrewRepository.latest()
    }
    LaunchedEffect(Unit) {
        if (stations == null) StationRepository.saved()?.let { stations = it }
        StationRepository.latest().onSuccess { stations = it }
    }
    // Only the countdown reads the clock each second; the rest of the screen changes once a minute at most.
    val clock = rememberClock()
    val minute = minuteOf(clock)
    val nextLaunch = remember(launches, minute) { launches?.getOrNull()?.launches?.let { nextDated(it, minute) } }
    val pages = remember { SitePages.all.associateBy { it.path } }
    val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))
    val schedulePage = pages.getValue("/launch-schedule/")
    val whoPage = pages.getValue("/who-is-in-space/")
    val stories = articles?.getOrNull().orEmpty()

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item(key = "top-bar") {
            Row(
                Modifier.fillMaxWidth().height(60.dp).padding(start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.spacecuriosity_logo),
                    contentDescription = "SpaceCuriosity",
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    "SpaceCuriosity",
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    color = SpacePalette.Text,
                    fontFamily = DisplayFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                RoundIconButton(Icons.Outlined.Search, "Search") { onOpenExplore("") }
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Outlined.Notifications, "Alert settings", square = true) { showAlerts = true }
            }
        }

        item(key = "greeting") {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp)) {
                Text(
                    greetingTitle(),
                    color = SpacePalette.Text,
                    fontFamily = DisplayFont,
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
                Text(today, modifier = Modifier.padding(top = 4.dp), color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }

        item(key = "shortcuts") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutChip("ISS live map") { openOrbit("iss") }
                ShortcutChip("Who is in space") { openPage(whoPage) }
                ShortcutChip("Statistics") { openPage(pages.getValue("/spaceflight-statistics/")) }
                ShortcutChip("Mars") { openPage(pages.getValue("/mars/")) }
                ShortcutChip("James Webb") { openPage(pages.getValue("/jwst/")) }
                ShortcutChip("Satellites") { openPage(pages.getValue("/satellite-tracker/")) }
            }
        }

        item(key = "featured-story") {
            val lead = stories.firstOrNull()
            when {
                lead != null -> LeadStoryCard(
                    lead,
                    openUrl,
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    height = 230.dp
                )
                articles == null -> LoadingBox()
                else -> InfoCard(
                    "Stories are unavailable right now",
                    "Try again when your connection is available.",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
                )
            }
        }

        item(key = "next-launch") {
            NextLaunchCard(
                launch = nextLaunch,
                clock = clock,
                loading = launches == null,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                onOpen = { if (nextLaunch != null) openLaunch(nextLaunch) else openPage(schedulePage) },
                onAlerts = { showAlerts = true }
            )
        }

        item(key = "tiles") {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CrewDotsTile(
                    summary = crew?.getOrNull(),
                    loading = crew == null,
                    modifier = Modifier.weight(1f).height(168.dp),
                    title = "In orbit now"
                ) { openPage(whoPage) }
                HomeTile(
                    title = "Deep Space",
                    detail = "NASA's antennas, live",
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 8.dp, bottomEnd = 28.dp, bottomStart = 8.dp),
                    modifier = Modifier.weight(1f).height(168.dp),
                    onClick = { openPage(pages.getValue("/deep-space-network/")) }
                ) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(SpacePalette.Highest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.CellTower, contentDescription = null, tint = SpacePalette.Text, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        item(key = "stations-title") {
            SectionTitle("Space stations", "Live map") { openOrbit("iss") }
        }
        item(key = "stations") {
            HomeStations(stations, crew?.getOrNull(), minute, open3d)
        }
        item(key = "tonight") {
            ImageListRow(
                page = pages.getValue("/tonight/"),
                title = "Sky tonight",
                detail = "Planets, the Moon and station passes",
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                openPage = openPage
            )
        }

        if (stories.size > 1) {
            item(key = "stories-title") {
                SectionTitle("More stories", "All stories") { openPage(pages.getValue("/stories/")) }
            }
            item(key = "stories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(stories.drop(1).take(5), key = { it.id }) { article ->
                        StoryPhotoCard(article, openUrl, Modifier.width(280.dp).height(240.dp))
                    }
                }
            }
        }
    }

    if (showAlerts) AlertsSheet(onDismiss = { showAlerts = false })
}


/** "Tonight in space" from 5 pm to 5 am, "Today in space" otherwise. */
private fun greetingTitle(): String {
    val hour = java.time.LocalTime.now().hour
    return if (hour >= 17 || hour < 5) "Tonight in space" else "Today in space"
}

@Composable
private fun ShortcutChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.height(36.dp).clip(shape).border(1.dp, SpacePalette.Outline, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = SpacePalette.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Compact next-launch card: rocket and mission, a live countdown, its status and the final-72-hours progress. */
@Composable
private fun NextLaunchCard(
    launch: UpcomingLaunch?,
    clock: LongState,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onAlerts: () -> Unit
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised)
            .clickable(onClick = onOpen).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LaunchThumb(launch?.imageUrl, 56.dp, RoundedCornerShape(18.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
                when {
                    launch != null -> {
                        val (rocket, mission) = splitLaunchTitle(launch.title)
                        Text("Next launch", color = SpacePalette.Secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(rocket, mission).joinToString(" · "),
                            color = SpacePalette.Text,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    loading -> Text("Loading the next launch…", color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    else -> {
                        Text("Launch schedule", color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("The launch feed is unavailable. Tap to open the schedule.", color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(SpacePalette.Accent)
                    .clickable(role = Role.Button, onClick = onAlerts).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = SpacePalette.OnAccent, modifier = Modifier.size(18.dp))
                Text("Alerts", color = SpacePalette.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (launch != null) {
            val nowMillis = clock.longValue
            val countdown = heroCountdown(launch, nowMillis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    countdown ?: if (launch.isLive) "Live now" else listCountdownLabel(launch, nowMillis),
                    modifier = Modifier.weight(1f),
                    color = SpacePalette.Text,
                    fontFamily = DisplayFont,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumbers,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val (label, tone) = launchStatus(launch)
                StatusChip(label, tone)
            }
            Text(launchDate(launch), color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            if (countdown != null) {
                WavyProgress(progress = finalApproachProgress(launch, nowMillis), trackColor = SpacePalette.Highest)
            }
        }
    }
}

@Composable
private fun HomeTile(
    title: String,
    detail: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    top: @Composable () -> Unit
) {
    Column(
        modifier.clip(shape).background(SpacePalette.Raised).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        top()
        Column {
            Text(title, color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertsSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpacePalette.Raised
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Alerts",
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                color = SpacePalette.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            LaunchAlertsCard()
            ArticlePushCard()
        }
    }
}

@Composable
private fun NextLaunchHero(
    launch: UpcomingLaunch?,
    nowMillis: Long,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (rocket, mission) = splitLaunchTitle(launch?.title ?: "")
    Box(
        modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(28.dp))
            .background(SpacePalette.Surface).clickable(onClick = onClick)
    ) {
        if (!launch?.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = launch?.imageUrl,
                contentDescription = "Rocket on the launch pad",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Outlined.RocketLaunch,
                contentDescription = null,
                tint = Color.White.copy(alpha = .16f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp).size(150.dp)
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = .78f), Color.Black.copy(alpha = .40f), Color.Black.copy(alpha = .10f)))
            )
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = .85f))
            )
        )
        Column(Modifier.matchParentSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "NEXT LAUNCH",
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(SpacePalette.AccentContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    color = SpacePalette.OnAccentContainer,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold
                )
                if (launch != null) {
                    val (label, tone) = launchStatus(launch)
                    StatusChip(label, tone)
                }
            }
            Spacer(Modifier.weight(1f))
            when {
                launch != null -> {
                    Text(rocket, color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(mission, launchDate(launch)).joinToString(" · "),
                        color = SpacePalette.OnPhoto,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val countdown = heroCountdown(launch, nowMillis)
                    if (countdown != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            countdown,
                            color = SpacePalette.Accent,
                            fontSize = 38.sp,
                            lineHeight = 44.sp,
                            fontWeight = FontWeight.Bold,
                            style = TabularNumbers,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(10.dp))
                        WavyProgress(
                            progress = finalApproachProgress(launch, nowMillis),
                            trackColor = Color.White.copy(alpha = .25f)
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (launch.isLive) "Live now" else listCountdownLabel(launch, nowMillis),
                            color = SpacePalette.Accent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Launch time may change", color = SpacePalette.OnPhoto, fontSize = 12.sp)
                    }
                }
                loading -> Text("Loading launch data…", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                else -> {
                    Text("Launch schedule", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("The launch feed is unavailable. Tap to open the schedule.", color = SpacePalette.OnPhoto, fontSize = 14.sp)
                }
            }
        }
    }
}

/** The two stations with their crew, docked ships and newest arrival. A tap opens the station in 3D. */
@Composable
internal fun HomeStations(stations: Map<String, StationStatus>?, crew: CrewSummary?, nowMillis: Long, open3d: (String) -> Unit) {
    fun detail(key: String): String {
        val status = stations?.get(key)
        return listOfNotNull(
            stationSummary(stationCrewCount(key, status, crew), status, nowMillis).ifEmpty { null },
            latestArrival(status, nowMillis, ZoneId.systemDefault())
        ).joinToString(" · ").ifEmpty { "Turn it, zoom in and see each docked ship" }
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        ModelCard(
            "iss", "International Space Station", detail("iss"), 232.dp, Modifier.fillMaxWidth(), titleSize = 19.sp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomEnd = 8.dp, bottomStart = 8.dp), badge = true
        ) { open3d("iss") }
        ModelRowCard(
            "tiangong", "Tiangong", detail("tiangong"),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 28.dp, bottomStart = 28.dp)
        ) { open3d("tiangong") }
    }
}

@Composable
internal fun ShapeBadgeRow(
    title: String,
    detail: String,
    shape: Shape,
    badgeColor: Color,
    badge: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(76.dp).clip(shape).background(SpacePalette.Surface)
            .clickable(onClick = onClick).padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(52.dp).clip(SunnyShape).background(badgeColor), contentAlignment = Alignment.Center) { badge() }
        Column(Modifier.weight(1f)) {
            Text(title, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ChevronIcon()
    }
}

@Composable
private fun StoryPhotoCard(article: SiteArticle, openUrl: (String, String) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(28.dp)).background(SpacePalette.Surface)
            .clickable { openUrl(article.title, article.url) }
    ) {
        if (article.imageUrl != null) {
            AsyncImage(
                model = article.imageUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.2f to Color.Black.copy(alpha = .35f),
                    0.5f to Color.Black.copy(alpha = .82f),
                    1f to Color.Black.copy(alpha = .95f)
                )
            )
        )
        SaveArticleButton(
            article,
            Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f))
        )
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(prettyArticleDate(article.published), color = SpacePalette.OnPhoto, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(article.title, color = Color.White, fontFamily = DisplayFont, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (article.excerpt.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(article.excerpt, color = SpacePalette.OnPhoto, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = SpacePalette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun InfoCard(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Surface).padding(18.dp)) {
        Text(title, color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Loaded past launches outlive the screen, so returning from a launch page keeps every page that was loaded. */
private val pastArchive = PastArchiveState()

private class PastArchiveState {
    var launches by mutableStateOf<List<PastLaunch>>(emptyList())
    var total by mutableStateOf<Int?>(null)
    var hasMore by mutableStateOf(false)
    var page by mutableStateOf(0)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var moreError by mutableStateOf<String?>(null)
    var loadedKey by mutableStateOf<String?>(null)
}

@Composable
fun NativeLaunchesScreen(
    openPage: (SitePage) -> Unit,
    openLaunch: (UpcomingLaunch) -> Unit,
    openPastLaunch: (PastLaunch) -> Unit,
    /** Goes up each time the Launches button in the navigation bar is tapped. */
    reselect: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var mode by rememberSaveable { mutableStateOf(0) }

    var result by remember { mutableStateOf(LaunchRepository.peek()?.let { Result.success(it) }) }
    var refreshCount by remember { mutableStateOf(0) }
    LaunchedEffect(refreshCount) {
        if (result == null && refreshCount == 0) LaunchRepository.saved()?.let { result = Result.success(it) }
        result = LaunchRepository.latest(forceRefresh = refreshCount > 0)
    }
    val snapshot = result?.getOrNull()
    // Every launch planned after those, from the AWS launch library.
    var libraryUpcoming by remember { mutableStateOf(LaunchLibrary.peekUpcoming()) }
    LaunchedEffect(refreshCount) {
        libraryUpcoming = runCatching { LaunchLibrary.upcoming(forceRefresh = refreshCount > 0) }.getOrDefault(libraryUpcoming)
    }
    // Only the countdowns read the clock each second. The lists change when a launch passes, so once a minute.
    val clock = rememberClock()
    val minute = minuteOf(clock)
    // Everything in the feed: the AWS mirror holds the next 100 launches. The feed drops a launch with a day but
    // no time once that day starts, so today's come from the library.
    val launches = remember(snapshot, libraryUpcoming, minute) {
        val now = minute
        val today = libraryUpcoming.filter {
            it.netMillis < now && LaunchDates.isDayOnly(it.precision) && !LaunchDates.targetPassed(it.netMillis, it.precision, now)
        }
        (snapshot?.launches.orEmpty().filter { it.isAhead(now) } + today.map { it.asUpcoming() })
            .distinctBy { it.id }.sortedBy { it.launchAtMillis }
    }
    // Time passed, no result yet: the website's "Awaiting update" section. Library rows only matter when
    // the live feed is missing a launch, so only those whose time has passed are converted.
    val awaiting = remember(snapshot, libraryUpcoming, minute) {
        val now = minute
        val libraryPassed = libraryUpcoming
            .filter { it.netMillis < now && it.netMillis >= now - AwaitingLaunches.WINDOW_MS }
            .map { it.asUpcoming() }
        AwaitingLaunches.select(snapshot?.launches.orEmpty() + libraryPassed, now)
    }
    val furtherOut = remember(launches, libraryUpcoming) {
        val shown = launches.mapTo(HashSet()) { it.id }
        val now = minute
        // Launches whose placeholder date has passed have no date, so they go last.
        val (undated, dated) = libraryUpcoming.filter { it.id !in shown && it.isAhead(now) }
            .partition { LaunchDates.isUndated(it.netMillis, it.precision, now) }
        dated + undated
    }
    val next = remember(launches, minute) { nextDated(launches, minute) ?: launches.firstOrNull() }
    val launchesByDay = remember(launches, next, minute) {
        launches.filter { it.id != next?.id }.groupBy { launchHeading(it, minute) }.toList()
    }
    val furtherByGroup = remember(furtherOut) { furtherOut.groupBy { furtherGroup(it) }.toList() }
    val schedulePage = remember { SitePages.all.first { it.path == "/launch-schedule/" } }

    // Upcoming search and filters, the same as the website's schedule page: provider, rocket, launch site,
    // country, launch year, status, dates and sort. Feed launches are matched on their full record.
    var upcomingQuery by rememberSaveable { mutableStateOf("") }
    var upcomingFilters by rememberSaveable(stateSaver = UpcomingFiltersSaver) { mutableStateOf(UpcomingFilters()) }
    var showUpcomingSheet by remember { mutableStateOf(false) }
    // Built off the main thread: a launch the library has not caught up with is read from its full record.
    val upcomingEntries by produceState(emptyList<UpcomingEntry>(), snapshot, libraryUpcoming) {
        value = withContext(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val feed = snapshot?.launches.orEmpty().filter { it.isAhead(now) }
            val feedIds = feed.mapTo(HashSet()) { it.id }
            val further = libraryUpcoming.filter { it.id !in feedIds && it.isAhead(now) }
            LaunchFilters.entries(feed, libraryUpcoming, further, detailFor = { id ->
                snapshot?.detailJson?.get(id)?.let { runCatching { LaunchDetailParser.parse(JSONObject(it)) }.getOrNull() }
            })
        }
    }
    val upcomingFiltered = upcomingQuery.isNotBlank() || upcomingFilters.activeCount > 0
    val shownUpcoming = remember(upcomingEntries, upcomingQuery, upcomingFilters, minute) {
        LaunchFilters.apply(upcomingEntries, upcomingQuery, upcomingFilters, minute)
            .filterNot { LaunchDates.targetPassed(it.timeMillis, it.precision, minute) }
    }
    val upcomingGroups = remember(shownUpcoming, upcomingFilters.sort) { upcomingSections(shownUpcoming, upcomingFilters.sort) }

    // Past search and filters, the same as the website's archive: provider, year, result, dates and sort.
    // A month can be added to a year here, since the phone has no room for a long list.
    var pastQuery by rememberSaveable { mutableStateOf("") }
    var pastFilters by rememberSaveable(stateSaver = PastFiltersSaver) { mutableStateOf(PastFilters()) }
    var pastRefresh by rememberSaveable { mutableStateOf(0) }
    var showPastSheet by remember { mutableStateOf(false) }
    var companies by remember { mutableStateOf<List<CompanyOption>>(emptyList()) }
    LaunchedEffect(mode, showPastSheet) {
        if (mode == 1 && companies.isEmpty()) companies = LaunchLibrary.companyOptions()
    }
    val pastRange = pastDateRange(pastFilters)
    var expandedPastId by remember { mutableStateOf<String?>(null) }
    val archive = pastArchive
    val pastByDay = remember(archive.launches) { archive.launches.groupBy { pastDay(it) }.toList() }

    // Tapping the Launches button: back to the top, with fresh data.
    var handledReselect by rememberSaveable { mutableStateOf(reselect) }
    LaunchedEffect(reselect) {
        if (reselect == handledReselect) return@LaunchedEffect
        handledReselect = reselect
        listState.scrollToItem(0)
        if (mode == 0) refreshCount++ else pastRefresh++
    }

    LaunchedEffect(mode, pastQuery, pastFilters, pastRefresh) {
        if (mode != 1) return@LaunchedEffect
        val key = "${pastQuery.trim()}|$pastFilters|$pastRefresh"
        if (archive.loadedKey == key && archive.error == null) return@LaunchedEffect
        if (archive.loadedKey != null) delay(350)
        archive.loading = true
        archive.error = null
        archive.moreError = null
        PastLaunchRepository.page(
            1, pastQuery, pastFilters.outcome, forceRefresh = pastRefresh > 0,
            fromMillis = pastRange.first, toMillis = pastRange.second,
            providerId = pastFilters.providerId,
            oldestFirst = pastFilters.oldestFirst
        ).fold(
            onSuccess = { page ->
                archive.launches = page.launches
                archive.total = page.total
                archive.hasMore = page.hasMore
                archive.page = page.page
                archive.loadedKey = key
            },
            onFailure = { failure ->
                archive.error = failure.message ?: "The launch archive is unavailable right now."
                archive.launches = emptyList()
                archive.total = null
                archive.hasMore = false
            }
        )
        archive.loading = false
    }
    val loadMorePast: () -> Unit = {
        val key = archive.loadedKey
        if (!archive.loading && archive.hasMore && key != null) {
            scope.launch {
                archive.loading = true
                archive.moreError = null
                PastLaunchRepository.page(
                    archive.page + 1, pastQuery, pastFilters.outcome,
                    fromMillis = pastRange.first, toMillis = pastRange.second,
                    providerId = pastFilters.providerId,
                    oldestFirst = pastFilters.oldestFirst
                ).fold(
                    onSuccess = { next ->
                        if (archive.loadedKey == key) {
                            archive.launches = (archive.launches + next.launches).distinctBy { it.id }
                            archive.total = next.total
                            archive.hasMore = next.hasMore
                            archive.page = next.page
                        }
                    },
                    onFailure = { archive.moreError = it.message ?: "Couldn't load more missions." }
                )
                archive.loading = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "title") {
            ScreenTitle(
                title = "Launches",
                subtitle = if (mode == 0) {
                    snapshot?.let(::feedTimestamp) ?: "Upcoming missions from SpaceCuriosity"
                } else {
                    archive.total?.let { "${String.format(Locale.getDefault(), "%,d", it)} missions in the SpaceCuriosity archive" }
                        ?: "SpaceCuriosity launch archive"
                },
                trailing = {
                    IconButton(onClick = { openPage(SitePages.all.first { it.path == "/spaceflight-statistics/" }) }) {
                        Icon(Icons.Outlined.BarChart, contentDescription = "Spaceflight statistics", tint = SpacePalette.Text)
                    }
                    IconButton(onClick = {
                        if (mode == 0) {
                            result = null
                            refreshCount++
                        } else {
                            pastRefresh++
                        }
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh launches", tint = SpacePalette.Text)
                    }
                }
            )
        }
        item(key = "toggle") {
            ConnectedToggle(
                options = listOf("Upcoming", "Past"),
                selectedIndex = mode,
                onSelect = { mode = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
        }

        if (mode == 0) {
            item(key = "upcoming-search") {
                FilterSearchBar(
                    query = upcomingQuery,
                    onQueryChange = { upcomingQuery = it },
                    placeholder = "Mission, rocket or site",
                    activeCount = upcomingFilters.activeCount,
                    onOpenFilters = { showUpcomingSheet = true },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            item(key = "upcoming-chips") {
                val providerLabel = upcomingEntries.firstOrNull { it.provider == upcomingFilters.provider }?.providerLabel
                ActiveFilterRow(
                    chips = upcomingChips(upcomingFilters, providerLabel) { upcomingFilters = it },
                    onClearAll = { upcomingFilters = UpcomingFilters(); upcomingQuery = "" },
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            if (awaiting.isNotEmpty()) {
                item(key = "awaiting-title") {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                        Text("Awaiting update", color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Liftoff and results appear when the source reports them. A passed target time doesn't confirm a launch.",
                            color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                itemsIndexed(awaiting, key = { _, launch -> "awaiting-${launch.id}" }) { index, launch ->
                    AwaitingLaunchRow(
                        launch = launch,
                        shape = groupShape(index, awaiting.size),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                    ) { openLaunch(launch) }
                }
            }
            when {
                result == null -> item(key = "loading") { LoadingBox() }
                next == null -> item(key = "empty") {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoCard(
                            "Launch data is unavailable",
                            result?.exceptionOrNull()?.message ?: "Open the live launch schedule to see current mission details."
                        )
                        TonalPillButton("Open live launch schedule", Modifier.fillMaxWidth()) { openPage(schedulePage) }
                    }
                }
                upcomingFiltered -> {
                    item(key = "upcoming-count") {
                        Text(
                            "Showing ${shownUpcoming.size} of ${upcomingEntries.size} upcoming launches",
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                            color = SpacePalette.Secondary, fontSize = 14.sp
                        )
                    }
                    if (shownUpcoming.isEmpty()) {
                        item(key = "upcoming-none") {
                            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                InfoCard("No launches match", "Try another search or filter.")
                                OutlinedSoftButton("Clear filters", Modifier.fillMaxWidth()) {
                                    upcomingFilters = UpcomingFilters()
                                    upcomingQuery = ""
                                }
                            }
                        }
                    }
                    upcomingGroups.forEachIndexed { section, (heading, entries) ->
                        item(key = "filtered-heading-$section") { DayHeading(heading) }
                        itemsIndexed(entries, key = { _, entry -> "filtered-${entry.id}" }) { index, entry ->
                            val shape = groupShape(index, entries.size)
                            val rowModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                            val feedLaunch = entry.feed
                            val row = entry.row
                            when {
                                feedLaunch != null -> LaunchRow(launch = feedLaunch, clock = clock, shape = shape, modifier = rowModifier) {
                                    openLaunch(feedLaunch)
                                }
                                row != null -> FurtherLaunchRow(row = row, shape = shape, modifier = rowModifier) { openLaunch(row.asUpcoming()) }
                            }
                        }
                    }
                }
                else -> {
                    item(key = "next-${next.id}") {
                        NextLaunchPanel(next, clock, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                            openLaunch(next)
                        }
                    }
                    launchesByDay.forEach { (heading, dayLaunches) ->
                        item(key = "day-$heading", contentType = "heading") { DayHeading(heading) }
                        itemsIndexed(dayLaunches, key = { _, launch -> launch.id }, contentType = { _, _ -> "launch" }) { index, launch ->
                            LaunchRow(
                                launch = launch,
                                clock = clock,
                                shape = groupShape(index, dayLaunches.size),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                            ) { openLaunch(launch) }
                        }
                    }
                    if (furtherOut.isNotEmpty()) {
                        item(key = "further-title") {
                            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
                                Text("Further out", color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${furtherOut.size} more planned ${if (furtherOut.size == 1) "launch" else "launches"}. " +
                                        "These dates are less certain and update as each launch gets closer.",
                                    color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                        furtherByGroup.forEach { (group, rows) ->
                            item(key = "further-$group", contentType = "heading") { DayHeading(group) }
                            itemsIndexed(rows, key = { _, row -> "further-${row.id}" }, contentType = { _, _ -> "further" }) { index, row ->
                                FurtherLaunchRow(
                                    row = row,
                                    shape = groupShape(index, rows.size),
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                                ) { openLaunch(row.asUpcoming()) }
                            }
                        }
                    }
                    item(key = "full-schedule") {
                        Column(
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Showing ${launches.size + furtherOut.size} planned launches.",
                                color = SpacePalette.Secondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            TonalPillButton("Open the schedule on SpaceCuriosity", Modifier.fillMaxWidth()) { openPage(schedulePage) }
                        }
                    }
                }
            }
            item(key = "alerts") {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp)) { LaunchAlertsCard() }
            }
        } else {
            item(key = "past-search") {
                FilterSearchBar(
                    query = pastQuery,
                    onQueryChange = { pastQuery = it },
                    placeholder = "Mission, rocket or company",
                    activeCount = pastFilters.activeCount,
                    onOpenFilters = { showPastSheet = true },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            item(key = "past-chips") {
                val providerLabel = companies.firstOrNull { it.id == pastFilters.providerId }?.label
                ActiveFilterRow(
                    chips = pastChips(pastFilters, providerLabel) { pastFilters = it },
                    onClearAll = { pastFilters = PastFilters(); pastQuery = "" },
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            if ((pastQuery.isNotBlank() || pastFilters.activeCount > 0) && archive.total != null && archive.error == null) {
                item(key = "past-count") {
                    val total = archive.total ?: 0
                    Text(
                        "${String.format(Locale.getDefault(), "%,d", total)} ${if (total == 1) "mission matches" else "missions match"}",
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                        color = SpacePalette.Secondary, fontSize = 14.sp
                    )
                }
            }
            when {
                archive.launches.isEmpty() && archive.error != null -> item(key = "past-error") {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoCard("Launch archive unavailable", archive.error ?: "")
                        TonalPillButton("Try again", Modifier.fillMaxWidth()) { pastRefresh++ }
                    }
                }
                archive.launches.isEmpty() && !archive.loading && archive.loadedKey != null -> item(key = "past-empty") {
                    InfoCard("No missions match", "Try another search or filter.", Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                }
                archive.launches.isEmpty() -> item(key = "past-loading") { LoadingBox() }
                else -> {
                    pastByDay.forEach { (day, dayLaunches) ->
                        item(key = "past-day-$day", contentType = "heading") { DayHeading(pastDayHeading(day)) }
                        itemsIndexed(dayLaunches, key = { _, launch -> "past-${launch.id}" }, contentType = { _, _ -> "past" }) { index, launch ->
                            PastLaunchRow(
                                launch = launch,
                                shape = groupShape(index, dayLaunches.size),
                                expanded = expandedPastId == launch.id,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                                onWatch = { url ->
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            ) { openPastLaunch(launch) }
                        }
                    }
                    if (archive.hasMore || archive.moreError != null) {
                        item(key = "past-more") {
                            Column(
                                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                archive.moreError?.let { Text(it, color = SpacePalette.Secondary, fontSize = 13.sp) }
                                if (archive.loading) LoadingBox()
                                else TonalPillButton("Load more missions", Modifier.fillMaxWidth(), onClick = loadMorePast)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUpcomingSheet) {
        UpcomingFilterSheet(
            entries = upcomingEntries,
            query = upcomingQuery,
            filters = upcomingFilters,
            onChange = { upcomingFilters = it },
            onDismiss = { showUpcomingSheet = false }
        )
    }
    if (showPastSheet) {
        PastFilterSheet(
            filters = pastFilters,
            companies = companies,
            onChange = { pastFilters = it },
            onDismiss = { showPastSheet = false }
        )
    }
}

/**
 * Filtered upcoming launches in sections: by day for the next 100, by month further out, or by provider
 * when sorted A to Z.
 */
private fun upcomingSections(entries: List<UpcomingEntry>, sort: String): List<Pair<String, List<UpcomingEntry>>> {
    val sections = mutableListOf<Pair<String, MutableList<UpcomingEntry>>>()
    entries.forEach { entry ->
        val feed = entry.feed
        val row = entry.row
        val heading = when {
            sort == UpcomingFilters.PROVIDER -> entry.providerLabel ?: "Provider to be announced"
            feed != null -> launchHeading(feed, System.currentTimeMillis())
            row != null -> furtherGroup(row)
            else -> ""
        }
        if (sections.lastOrNull()?.first == heading) sections.last().second += entry
        else sections += heading to mutableListOf(entry)
    }
    return sections
}

@Composable
private fun DayHeading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
        color = SpacePalette.Secondary,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun PastLaunchRow(
    launch: PastLaunch,
    shape: Shape,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onWatch: (String) -> Unit,
    onClick: () -> Unit
) {
    val (rocket, mission) = splitLaunchTitle(launch.name)
    val (label, tone) = pastOutcomeChip(launch)
    Column(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LaunchThumb(launch.imageUrl, 56.dp, RoundedCornerShape(16.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(rocket, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(mission, launch.provider.takeIf { it.isNotBlank() }).joinToString(" · "),
                    color = SpacePalette.Secondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (launch.precise) {
                    Text(pastClock(launch), color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                StatusChip(label, tone)
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = 12.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    launch.description.ifBlank { "SpaceCuriosity hasn't published a briefing for this mission yet." },
                    color = SpacePalette.Secondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                if (launch.location.isNotBlank()) {
                    Text("Launch site · ${launch.location}", color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                launch.webcastUrl?.let { url ->
                    TonalPillButton("Watch launch footage", Modifier.fillMaxWidth()) { onWatch(url) }
                }
            }
        }
    }
}

private fun pastOutcomeChip(launch: PastLaunch): Pair<String, ChipTone> = when (launch.outcome) {
    "success" -> "Success" to ChipTone.Go
    "failure" -> "Failure" to ChipTone.Failure
    "partial" -> "Partial" to ChipTone.Neutral
    else -> when {
        launch.status.contains("flight", ignoreCase = true) -> "In flight" to ChipTone.Pending
        launch.status.isBlank() -> "Pending" to ChipTone.Neutral
        else -> launch.status.take(16) to ChipTone.Neutral
    }
}

private fun pastDay(launch: PastLaunch): LocalDate =
    Instant.ofEpochMilli(launch.launchAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()

private fun pastDayHeading(day: LocalDate): String {
    val today = LocalDate.now()
    return when {
        day == today -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        day.year == today.year -> day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        else -> day.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))
    }
}

private fun pastClock(launch: PastLaunch): String =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))

@Composable
private fun NextLaunchPanel(launch: UpcomingLaunch, clock: LongState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (rocket, mission) = splitLaunchTitle(launch.title)
    val (label, tone) = launchStatus(launch)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(SpacePalette.Raised)
            .clickable(onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LaunchThumb(launch.imageUrl, 72.dp, RoundedCornerShape(20.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(label, tone)
                    Text(shortLaunchTime(launch), color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 1)
                }
                Text(rocket, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mission != null) {
                    Text(mission, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val nowMillis = clock.longValue
        val remaining = launch.launchAtMillis - nowMillis
        // Tiles only when the launch is Go: the website shows no countdown to an unconfirmed time either.
        if (launch.precise && launch.countdownEligible && !launch.isLive && remaining > 0) {
            CountdownTiles(remaining)
        } else {
            Text(
                if (launch.isLive) "Live now" else listCountdownLabel(launch, nowMillis),
                color = SpacePalette.Accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CountdownTiles(remainingMillis: Long) {
    val seconds = (remainingMillis / 1_000L).coerceAtLeast(0L)
    val parts = listOf(
        seconds / 86_400L to "days",
        (seconds % 86_400L) / 3_600L to "hours",
        (seconds % 3_600L) / 60L to "min",
        seconds % 60L to "sec"
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        parts.forEach { (value, unit) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(SpacePalette.Highest)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    String.format(Locale.US, "%02d", value),
                    color = SpacePalette.Accent,
                    fontFamily = DisplayFont,
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumbers
                )
                Text(unit, color = SpacePalette.Secondary, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun LaunchRow(
    launch: UpcomingLaunch,
    clock: LongState,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (rocket, mission) = remember(launch) { splitLaunchTitle(launch.title) }
    val (label, tone) = launchStatus(launch)
    // Most rows count days and hours, so their text changes once a minute or less and the row is left alone until then.
    val countdown by remember(launch, clock) { derivedStateOf { listCountdownLabel(launch, clock.longValue) } }
    val time = remember(launch) { launchClock(launch, System.currentTimeMillis()) }
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LaunchThumb(launch.imageUrl, 56.dp, RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(rocket, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                // The status chip beside it already says that the time is not confirmed.
                listOfNotNull(mission, countdown.takeUnless { it == TIME_NOT_CONFIRMED && mission != null }).joinToString(" · "),
                color = SpacePalette.Secondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(time, color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            StatusChip(label, tone, showIcon = tone != ChipTone.Go)
        }
    }
}

/** A launch whose target time has passed with no result yet, worded like the website's waiting cards. */
@Composable
private fun AwaitingLaunchRow(launch: UpcomingLaunch, shape: Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (rocket, mission) = splitLaunchTitle(launch.title)
    val (label, detail) = awaitingStatus(launch)
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LaunchThumb(launch.imageUrl, 56.dp, RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(rocket, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            mission?.let {
                Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(detail, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(awaitingWhen(launch), color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            StatusChip(label, ChipTone.Pending)
        }
    }
}

/** Chip label and line of detail, as the website words its waiting cards. */
private fun awaitingStatus(launch: UpcomingLaunch): Pair<String, String> {
    if (AwaitingLaunches.inFlight(launch)) return "In flight" to "Launched · awaiting mission result"
    val status = launch.status.lowercase()
    if (LaunchFilters.statusKind(launch.status) == "paused") {
        return when {
            "scrub" in status -> "Scrubbed" to "Launch scrubbed"
            "postpon" in status -> "Postponed" to "Launch postponed"
            "delay" in status -> "Delayed" to "Launch delayed"
            else -> "On hold" to "Launch on hold"
        }
    }
    return "Awaiting" to "Awaiting launch confirmation"
}

/** The target that passed: a clock time when the source gave one, else the day. */
private fun awaitingWhen(launch: UpcomingLaunch): String {
    val instant = Instant.ofEpochMilli(launch.launchAtMillis)
    if (!launch.precise) {
        // Day-precision targets are UTC days in Launch Library.
        return DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).withZone(java.time.ZoneOffset.UTC).format(instant)
    }
    val local = instant.atZone(ZoneId.systemDefault())
    val pattern = if (local.toLocalDate() == LocalDate.now()) "h:mm a" else "EEE h:mm a"
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(local)
}

@Composable
private fun LaunchThumb(imageUrl: String?, size: Dp, shape: Shape) {
    Box(Modifier.size(size).clip(shape).background(SpacePalette.High), contentAlignment = Alignment.Center) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(size / 2))
        }
    }
}

@Composable
private fun FurtherLaunchRow(row: LibraryRow, shape: Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (rocket, mission) = splitLaunchTitle(row.name)
    val company = row.company?.let { LaunchFormat.providerLabel(it, row.companyAbbrev) }
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LaunchThumb(row.imageUrl, 56.dp, RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(rocket, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(mission, company).joinToString(" · "),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(furtherWhen(row), color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            val status = row.status.orEmpty()
            StatusChip(
                status.ifBlank { "TBD" }.take(12),
                if (status.equals("go", true)) ChipTone.Go else ChipTone.Pending,
                showIcon = !status.equals("go", true)
            )
        }
    }
}

private val COARSE_PRECISIONS = Regex("quarter|half|year|decade")

/** Month headings for dated launches; one "Sometime in 2027" heading for launches with only a quarter or year. */
private fun furtherGroup(row: LibraryRow): String {
    val date = Instant.ofEpochMilli(row.netMillis).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    return if (LaunchDates.isUndated(row.netMillis, row.precision, System.currentTimeMillis())) "Date to be confirmed"
    else if (COARSE_PRECISIONS.containsMatchIn(row.precision.orEmpty().lowercase())) "Sometime in ${date.year}"
    else date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}

/** The date as precisely as Launch Library gives it. */
private fun furtherWhen(row: LibraryRow): String {
    if (LaunchDates.isPlaceholder(row.precision)) return LaunchDates.shortLabel(row.netMillis, row.precision, System.currentTimeMillis())
    val utc = Instant.ofEpochMilli(row.netMillis).atZone(java.time.ZoneOffset.UTC)
    val local = Instant.ofEpochMilli(row.netMillis).atZone(ZoneId.systemDefault())
    return when (row.precision?.lowercase()) {
        "second", "minute", "hour" -> local.format(DateTimeFormatter.ofPattern("MMM d · h a", Locale.getDefault()))
        else -> utc.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    }
}

/** Opens a library launch through the same route as the schedule's own rows. */
private fun LibraryRow.asUpcoming(): UpcomingLaunch {
    val state = status.orEmpty().lowercase()
    return UpcomingLaunch(
        id = id,
        title = name,
        url = articleUrl ?: LaunchRepository.missionDetailUrl(id, ""),
        launchAtMillis = netMillis,
        precise = precise,
        status = status.orEmpty(),
        readiness = when {
            state == "go" -> "go"
            state.contains("hold") -> "paused"
            state.contains("tbd") || state.contains("tbc") -> "unconfirmed"
            else -> "unreported"
        },
        countdownEligible = false,
        isLive = false,
        imageUrl = imageUrl,
        precision = precision
    )
}

/** "Long March 4B | Unknown Payload" → ("Long March 4B", "Unknown Payload"). */
private fun splitLaunchTitle(title: String): Pair<String, String?> {
    val parts = title.split(" | ", limit = 2)
    return parts[0].trim() to parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
}

private fun launchStatus(launch: UpcomingLaunch): Pair<String, ChipTone> {
    val status = launch.status.lowercase()
    return when {
        launch.isLive -> "Live" to ChipTone.Go
        launch.readiness.equals("go", true) || status.contains("go for") -> "Go" to ChipTone.Go
        status.contains("confirm") -> "TBC" to ChipTone.Pending
        status.contains("determin") -> "TBD" to ChipTone.Pending
        status.contains("hold") -> "Hold" to ChipTone.Pending
        launch.status.isBlank() || status == "unknown" -> "Scheduled" to ChipTone.Pending
        else -> launch.status.take(16) to ChipTone.Pending
    }
}

/** Hero countdown: shown only for confirmed, precise launches. "T− 2d 01:38:25". */
private fun heroCountdown(launch: UpcomingLaunch, nowMillis: Long): String? {
    if (!launch.precise || !launch.countdownEligible || launch.isLive) return null
    val remaining = launch.launchAtMillis - nowMillis
    if (remaining <= 0L) return null
    val seconds = remaining / 1_000L
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val secs = seconds % 60L
    return if (days > 0) String.format(Locale.US, "T− %dd %02d:%02d:%02d", days, hours, minutes, secs)
    else String.format(Locale.US, "T− %02d:%02d:%02d", hours, minutes, secs)
}

/** Share of the final 72 hours before liftoff that has already passed. */
private fun finalApproachProgress(launch: UpcomingLaunch, nowMillis: Long): Float {
    val remaining = (launch.launchAtMillis - nowMillis).coerceAtLeast(0L)
    return (1f - remaining.toFloat() / FINAL_APPROACH_MS.toFloat()).coerceIn(0f, 1f)
}

private const val TIME_NOT_CONFIRMED = "Time not confirmed"

/** Short countdown for lists: "T− 2d 16h", "T− 5h 12m", "T− 12m 30s". */
private fun listCountdownLabel(launch: UpcomingLaunch, nowMillis: Long): String {
    if (launch.isLive) return "Live"
    if (LaunchDates.isPlaceholder(launch.precision)) return "Date not set"
    val remainingMillis = launch.launchAtMillis - nowMillis
    if (LaunchDates.isDayOnly(launch.precision) && remainingMillis <= 0L) return "Today · time unconfirmed"
    if (remainingMillis <= 0L) return "Liftoff time reached"
    if (LaunchFilters.statusKind(launch.status) == "paused") return "On hold"
    if (launch.precise && !launch.countdownEligible) return TIME_NOT_CONFIRMED
    if (!launch.precise) {
        val days = remainingMillis / 86_400_000L
        return if (days > 0) "T− ${days}d · estimated" else "Today · time unconfirmed"
    }
    val seconds = remainingMillis / 1_000L
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainingSeconds = seconds % 60L
    return when {
        days > 0 -> "T− ${days}d ${hours}h"
        hours > 0 -> "T− ${hours}h ${minutes}m"
        else -> "T− ${minutes}m ${remainingSeconds}s"
    }
}

/** Still to come: its time, or its whole day when no time is published, has not passed. */
private fun UpcomingLaunch.isAhead(nowMillis: Long) = !LaunchDates.targetPassed(launchAtMillis, precision, nowMillis)

private fun LibraryRow.isAhead(nowMillis: Long) = !LaunchDates.targetPassed(netMillis, precision, nowMillis)

/** The next launch with a known day. One known only to the month or year is never "next", as on the website. */
internal fun nextDated(launches: List<UpcomingLaunch>, nowMillis: Long): UpcomingLaunch? =
    launches.firstOrNull { it.launchAtMillis > nowMillis && !LaunchDates.isPlaceholder(it.precision) }

/** Launch Library's days are UTC days, so the phone's time zone must not move them. */
private fun dateZone(launch: UpcomingLaunch): ZoneId =
    if (LaunchDates.isDayOnly(launch.precision)) java.time.ZoneOffset.UTC else ZoneId.systemDefault()

private fun launchDay(launch: UpcomingLaunch): LocalDate =
    Instant.ofEpochMilli(launch.launchAtMillis).atZone(dateZone(launch)).toLocalDate()

/** "Friday, Jan 8", or "January 2027" and "Q1 2027" when that is all the source knows. */
private fun launchHeading(launch: UpcomingLaunch, nowMillis: Long): String =
    if (LaunchDates.isPlaceholder(launch.precision)) LaunchDates.label(launch.launchAtMillis, launch.precision, nowMillis)
    else dayHeading(launchDay(launch))

private fun dayHeading(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
}

private fun launchClock(launch: UpcomingLaunch, nowMillis: Long): String {
    if (LaunchDates.isPlaceholder(launch.precision)) return LaunchDates.shortLabel(launch.launchAtMillis, launch.precision, nowMillis)
    if (!launch.precise) return "Time TBC"
    return DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
}

private fun shortLaunchTime(launch: UpcomingLaunch): String {
    if (LaunchDates.isPlaceholder(launch.precision)) {
        return LaunchDates.label(launch.launchAtMillis, launch.precision, System.currentTimeMillis())
    }
    // A weekday alone could mean today when the launch is a week away.
    val near = launch.launchAtMillis - System.currentTimeMillis() < 6 * 86_400_000L
    val pattern = if (!launch.precise) "EEE, MMM d" else if (near) "EEE, h:mm a" else "EEE, MMM d · h:mm a"
    val text = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        .withZone(dateZone(launch)).format(Instant.ofEpochMilli(launch.launchAtMillis))
    return if (launch.precise) text else "NET $text"
}

@Composable
private fun SaveArticleButton(article: SiteArticle, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    IconButton(
        modifier = modifier,
        onClick = { saved = SavedArticleStore.toggle(context, article) }
    ) {
        Icon(
            imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove saved article" else "Save article",
            tint = Color.White
        )
    }
}

private fun launchDate(launch: UpcomingLaunch): String {
    if (LaunchDates.isPlaceholder(launch.precision)) {
        return LaunchDates.label(launch.launchAtMillis, launch.precision, System.currentTimeMillis())
    }
    if (!launch.precise) {
        val day = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
            .withZone(dateZone(launch)).format(Instant.ofEpochMilli(launch.launchAtMillis))
        return "$day · time not confirmed"
    }
    val date = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
    return date
}

private fun feedTimestamp(snapshot: LaunchFeedSnapshot): String {
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(snapshot.fetchedAtMillis))
    return "${if (snapshot.stale) "Cached" else "Updated"} $time"
}
