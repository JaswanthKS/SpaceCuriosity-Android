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
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CalendarMonth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.LaunchDetailParser
import com.spacecuriosity.app.data.LaunchFeedSnapshot
import com.spacecuriosity.app.data.LaunchFormat
import com.spacecuriosity.app.data.LaunchLibrary
import com.spacecuriosity.app.data.LibraryRow
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.PastLaunch
import com.spacecuriosity.app.data.PastLaunchRepository
import com.spacecuriosity.app.data.SavedArticleStore
import com.spacecuriosity.app.data.SiteArticle
import com.spacecuriosity.app.data.SiteRepository
import com.spacecuriosity.app.data.UpcomingLaunch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.Intent
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val ISS_IMAGE =
    "https://images-assets.nasa.gov/image/iss056e201248/iss056e201248~medium.jpg"
internal const val TIANGONG_IMAGE =
    "https://cdn.mos.cms.futurecdn.net/MXxb8bT3PVroyjKB8jiHu4.jpg"

private const val FINAL_APPROACH_MS = 72 * 60 * 60 * 1000L

@Composable
fun SpaceDashboardScreen(
    openPage: (SitePage) -> Unit,
    openUrl: (String, String) -> Unit,
    openLaunch: (UpcomingLaunch) -> Unit,
    onOpenExplore: (String) -> Unit
) {
    var launches by remember { mutableStateOf<Result<LaunchFeedSnapshot>?>(null) }
    var articles by remember { mutableStateOf<Result<List<SiteArticle>>?>(null) }
    var crew by remember { mutableStateOf<Result<CrewSummary>?>(null) }
    var showAlerts by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { launches = LaunchRepository.latest() }
    LaunchedEffect(Unit) { articles = SiteRepository.latestArticles() }
    LaunchedEffect(Unit) { crew = CrewRepository.latest() }
    val nextLaunch = launches?.getOrNull()?.launches
        ?.firstOrNull { it.launchAtMillis > System.currentTimeMillis() }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(nextLaunch?.id, nextLaunch?.precise) {
        if (nextLaunch != null) {
            while (nextLaunch.launchAtMillis > System.currentTimeMillis()) {
                nowMillis = System.currentTimeMillis()
                delay(1_000)
            }
        }
    }
    val pages = SitePages.all.associateBy { it.path }
    val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))
    val schedulePage = pages.getValue("/launch-schedule/")

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item(key = "top-bar") {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.spacecuriosity_logo),
                    contentDescription = "SpaceCuriosity",
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    "SpaceCuriosity",
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                    color = SpacePalette.Text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = { onOpenExplore("") }) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search", tint = SpacePalette.Text)
                }
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(SpacePalette.High)
                        .clickable { showAlerts = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Alert settings", tint = SpacePalette.Text, modifier = Modifier.size(22.dp))
                }
            }
        }

        item(key = "greeting") {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
                Text(today, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
                Text(
                    "Your space today",
                    color = SpacePalette.Text,
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }
        }

        item(key = "next-launch") {
            NextLaunchHero(
                launch = nextLaunch,
                nowMillis = nowMillis,
                loading = launches == null,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                onClick = {
                    if (nextLaunch != null) openLaunch(nextLaunch) else openPage(schedulePage)
                }
            )
        }

        item(key = "stations-title") {
            SectionTitle("Space stations", "Live map") { openPage(pages.getValue("/orbital-tracker/")) }
        }
        item(key = "stations") {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StationPhotoCard("ISS", "Crew and station", ISS_IMAGE, Modifier.weight(1f)) {
                    openPage(pages.getValue("/orbital-outposts/").copy(path = "/orbital-outposts/#iss"))
                }
                StationPhotoCard("Tiangong", "Chinese orbital outpost", TIANGONG_IMAGE, Modifier.weight(1f)) {
                    openPage(pages.getValue("/orbital-outposts/").copy(path = "/orbital-outposts/#tiangong"))
                }
            }
        }
        item(key = "crew-and-tracker") {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val count = crew?.getOrNull()?.count
                ShapeBadgeRow(
                    title = "Who is in space",
                    detail = count?.let { "$it ${if (it == 1) "person" else "people"} · ISS + Tiangong" }
                        ?: if (crew == null) "Loading current crew…" else "Crew count unavailable right now",
                    shape = groupShape(0, 2),
                    badgeColor = SpacePalette.TertiaryContainer,
                    badge = {
                        Text(count?.toString() ?: "–", color = SpacePalette.OnTertiaryContainer, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                ) { openPage(pages.getValue("/who-is-in-space/")) }
                ShapeBadgeRow(
                    title = "ISS + Tiangong live tracker",
                    detail = "Positions and orbit paths",
                    shape = groupShape(1, 2),
                    badgeColor = SpacePalette.AccentContainer,
                    badge = {
                        Icon(Icons.Outlined.SatelliteAlt, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(24.dp))
                    }
                ) { openPage(pages.getValue("/orbital-tracker/")) }
            }
        }

        item(key = "stories-title") {
            SectionTitle("Latest stories", "All stories") { openPage(pages.getValue("/stories/")) }
        }
        item(key = "stories") {
            val stories = articles?.getOrNull().orEmpty().take(5)
            when {
                articles == null -> LoadingBox()
                stories.isEmpty() -> InfoCard(
                    "Stories are unavailable right now",
                    "Try again when your connection is available.",
                    Modifier.padding(horizontal = 16.dp)
                )
                else -> LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stories, key = { it.id }) { article ->
                        StoryPhotoCard(article, openUrl, Modifier.width(300.dp).height(260.dp))
                    }
                }
            }
        }

        item(key = "actions") {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TonalPillButton("Browse all stories", Modifier.weight(1f)) { openPage(pages.getValue("/stories/")) }
                OutlinedSoftButton("Explore space", Modifier.weight(1f)) { onOpenExplore("") }
            }
        }
    }

    if (showAlerts) AlertsSheet(onDismiss = { showAlerts = false })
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

@Composable
private fun StationPhotoCard(
    name: String,
    detail: String,
    imageUrl: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier.height(140.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.Surface).clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "$name in orbit",
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = .88f))
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 10.dp, bottom = 12.dp)) {
            Text(name, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = SpacePalette.OnPhoto, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
            Text(article.title, color = Color.White, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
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

private val pastOutcomes = listOf("" to "All", "success" to "Success", "failure" to "Failure", "partial" to "Partial")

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
    LaunchedEffect(refreshCount) { result = LaunchRepository.latest(forceRefresh = refreshCount > 0) }
    val snapshot = result?.getOrNull()
    // Everything in the feed: the AWS mirror holds the next 100 launches.
    val launches = snapshot?.launches.orEmpty().filter { it.launchAtMillis >= System.currentTimeMillis() }
    // Every launch planned after those, from the AWS launch library.
    var libraryUpcoming by remember { mutableStateOf(LaunchLibrary.peekUpcoming()) }
    LaunchedEffect(refreshCount) {
        libraryUpcoming = runCatching { LaunchLibrary.upcoming(forceRefresh = refreshCount > 0) }.getOrDefault(libraryUpcoming)
    }
    val furtherOut = remember(launches, libraryUpcoming) {
        val shown = launches.mapTo(HashSet()) { it.id }
        val now = System.currentTimeMillis()
        libraryUpcoming.filter { it.id !in shown && it.netMillis >= now }
    }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(launches) {
        while (launches.any { it.launchAtMillis > System.currentTimeMillis() }) {
            nowMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val schedulePage = SitePages.all.first { it.path == "/launch-schedule/" }

    // Upcoming search and filters. Feed launches are matched on their full record (company, rocket, pad).
    var upcomingQuery by rememberSaveable { mutableStateOf("") }
    var upcomingWindow by rememberSaveable { mutableStateOf(0) }
    val feedSearch = remember(snapshot) { feedSearchText(snapshot) }
    val upcomingTokens = upcomingQuery.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
    val upcomingFiltered = upcomingTokens.isNotEmpty() || upcomingWindow != 0
    val windowDays = upcomingWindows[upcomingWindow].second
    val goOnly = windowDays == GO_ONLY
    val windowEnd = windowDays?.takeIf { it > 0 }?.let { System.currentTimeMillis() + it * 86_400_000L }
    val shownLaunches = if (!upcomingFiltered) launches else launches.filter { launch ->
        (windowEnd == null || launch.launchAtMillis <= windowEnd) &&
            (!goOnly || launch.readiness.equals("go", true)) &&
            upcomingTokens.all { (feedSearch[launch.id] ?: launch.title.lowercase()).contains(it) }
    }
    val shownFurther = if (!upcomingFiltered) furtherOut else furtherOut.filter { row ->
        (windowEnd == null || row.netMillis <= windowEnd) && (!goOnly || row.status.equals("go", true)) && row.matches(upcomingTokens)
    }

    var pastQuery by rememberSaveable { mutableStateOf("") }
    var pastOutcome by rememberSaveable { mutableStateOf("") }
    var pastRefresh by rememberSaveable { mutableStateOf(0) }
    // Date filter: a year (and optionally a month), or exact dates from the calendar.
    var pastYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var pastMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    var pastFrom by rememberSaveable { mutableStateOf<Long?>(null) }
    var pastTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDateSheet by remember { mutableStateOf(false) }
    val pastRange = pastDateRange(pastYear, pastMonth, pastFrom, pastTo)
    var expandedPastId by remember { mutableStateOf<String?>(null) }
    val archive = pastArchive

    // Tapping the Launches button: back to the top, with fresh data.
    var handledReselect by rememberSaveable { mutableStateOf(reselect) }
    LaunchedEffect(reselect) {
        if (reselect == handledReselect) return@LaunchedEffect
        handledReselect = reselect
        listState.scrollToItem(0)
        if (mode == 0) refreshCount++ else pastRefresh++
    }

    LaunchedEffect(mode, pastQuery, pastOutcome, pastRefresh, pastRange) {
        if (mode != 1) return@LaunchedEffect
        val key = "${pastQuery.trim()}|$pastOutcome|$pastRefresh|${pastRange.first}|${pastRange.second}"
        if (archive.loadedKey == key && archive.error == null) return@LaunchedEffect
        if (archive.loadedKey != null) delay(350)
        archive.loading = true
        archive.error = null
        archive.moreError = null
        PastLaunchRepository.page(
            1, pastQuery, pastOutcome, forceRefresh = pastRefresh > 0,
            fromMillis = pastRange.first, toMillis = pastRange.second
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
                    archive.page + 1, pastQuery, pastOutcome,
                    fromMillis = pastRange.first, toMillis = pastRange.second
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
                PillSearchField(
                    query = upcomingQuery,
                    onQueryChange = { upcomingQuery = it },
                    placeholder = "Search rockets, missions, companies, places",
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            item(key = "upcoming-filters") {
                FilterChipRow(
                    options = upcomingWindows.map { it.first },
                    selectedIndex = upcomingWindow,
                    onSelect = { upcomingWindow = it },
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            when {
                result == null -> item(key = "loading") { LoadingBox() }
                launches.isEmpty() -> item(key = "empty") {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoCard(
                            "Launch data is unavailable",
                            result?.exceptionOrNull()?.message ?: "Open the live launch schedule to see current mission details."
                        )
                        TonalPillButton("Open live launch schedule", Modifier.fillMaxWidth()) { openPage(schedulePage) }
                    }
                }
                upcomingFiltered && shownLaunches.isEmpty() && shownFurther.isEmpty() -> item(key = "upcoming-none") {
                    InfoCard("No launches match", "Try another search or filter.", Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                }
                else -> {
                    if (upcomingFiltered) {
                        item(key = "upcoming-count") {
                            val count = shownLaunches.size + shownFurther.size
                            Text(
                                "$count ${if (count == 1) "launch matches" else "launches match"}",
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                                color = SpacePalette.Secondary, fontSize = 14.sp
                            )
                        }
                    } else {
                        val next = shownLaunches.first()
                        item(key = "next-${next.id}") {
                            NextLaunchPanel(next, nowMillis, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                                openLaunch(next)
                            }
                        }
                    }
                    val listed = if (upcomingFiltered) shownLaunches else shownLaunches.drop(1)
                    listed.groupBy { launchDay(it) }.forEach { (day, dayLaunches) ->
                        item(key = "day-$day") { DayHeading(dayHeading(day)) }
                        itemsIndexed(dayLaunches, key = { _, launch -> launch.id }) { index, launch ->
                            LaunchRow(
                                launch = launch,
                                nowMillis = nowMillis,
                                shape = groupShape(index, dayLaunches.size),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                            ) { openLaunch(launch) }
                        }
                    }
                    if (shownFurther.isNotEmpty()) {
                        item(key = "further-title") {
                            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
                                Text("Further out", color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${shownFurther.size} more planned ${if (shownFurther.size == 1) "launch" else "launches"}. " +
                                        "These dates are less certain and update as each launch gets closer.",
                                    color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                        shownFurther.groupBy { furtherGroup(it) }.forEach { (group, rows) ->
                            item(key = "further-$group") { DayHeading(group) }
                            itemsIndexed(rows, key = { _, row -> "further-${row.id}" }) { index, row ->
                                FurtherLaunchRow(
                                    row = row,
                                    shape = groupShape(index, rows.size),
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                                ) { openLaunch(row.asUpcoming()) }
                            }
                        }
                    }
                    if (!upcomingFiltered) {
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
            }
            item(key = "alerts") {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp)) { LaunchAlertsCard() }
            }
        } else {
            item(key = "past-search") {
                PillSearchField(
                    query = pastQuery,
                    onQueryChange = { pastQuery = it },
                    placeholder = "Search rockets, missions, agencies",
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            item(key = "past-filters") {
                FilterChipRow(
                    options = pastOutcomes.map { it.second },
                    selectedIndex = pastOutcomes.indexOfFirst { it.first == pastOutcome }.coerceAtLeast(0),
                    onSelect = { pastOutcome = pastOutcomes[it].first },
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            item(key = "past-date") {
                DateFilterChip(
                    label = pastDateLabel(pastYear, pastMonth, pastFrom, pastTo),
                    active = pastRange.first != null || pastRange.second != null,
                    onClick = { showDateSheet = true },
                    onClear = { pastYear = null; pastMonth = null; pastFrom = null; pastTo = null },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
                )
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
                    archive.launches.groupBy { pastDay(it) }.forEach { (day, dayLaunches) ->
                        item(key = "past-day-$day") { DayHeading(pastDayHeading(day)) }
                        itemsIndexed(dayLaunches, key = { _, launch -> "past-${launch.id}" }) { index, launch ->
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

    if (showDateSheet) {
        PastDateSheet(
            year = pastYear,
            month = pastMonth,
            onYear = { pastYear = it; pastMonth = null; pastFrom = null; pastTo = null },
            onMonth = { pastMonth = it; pastFrom = null; pastTo = null },
            onExact = { from, to -> pastFrom = from; pastTo = to; pastYear = null; pastMonth = null; showDateSheet = false },
            onClear = { pastYear = null; pastMonth = null; pastFrom = null; pastTo = null },
            onDismiss = { showDateSheet = false }
        )
    }
}

private const val GO_ONLY = -1L

/** Upcoming filter chips: label and how many days ahead (null for all, [GO_ONLY] for confirmed launches). */
private val upcomingWindows = listOf(
    "All" to null,
    "Next 24 hours" to 1L,
    "Next 7 days" to 7L,
    "Next 30 days" to 30L,
    "Go for launch" to GO_ONLY
)

/** Lower-case text to search for each feed launch: title, company, rocket, pad and place. */
private fun feedSearchText(snapshot: LaunchFeedSnapshot?): Map<String, String> {
    snapshot ?: return emptyMap()
    return snapshot.launches.associate { launch ->
        val detail = snapshot.detailJson[launch.id]?.let { runCatching { LaunchDetailParser.parse(JSONObject(it)) }.getOrNull() }
        launch.id to listOfNotNull(
            launch.title, detail?.provider?.name, detail?.provider?.abbrev, detail?.rocket?.name,
            detail?.pad?.name, detail?.pad?.location, detail?.mission?.type, detail?.mission?.orbit
        ).joinToString(" ").lowercase()
    }
}

/** The chosen dates as [from, to) in milliseconds; months and years follow the phone's time zone. */
private fun pastDateRange(year: Int?, month: Int?, from: Long?, to: Long?): Pair<Long?, Long?> {
    if (from != null || to != null) return from to to
    year ?: return null to null
    val zone = ZoneId.systemDefault()
    val start = LocalDate.of(year, month ?: 1, 1)
    val end = if (month != null) start.plusMonths(1) else start.plusYears(1)
    return start.atStartOfDay(zone).toInstant().toEpochMilli() to end.atStartOfDay(zone).toInstant().toEpochMilli()
}

private fun pastDateLabel(year: Int?, month: Int?, from: Long?, to: Long?): String {
    val zone = ZoneId.systemDefault()
    if (from != null && to != null) {
        val first = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(to - 1).atZone(zone).toLocalDate()
        val format = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        return if (first == last) first.format(format) else "${first.format(format)} – ${last.format(format)}"
    }
    year ?: return "Any date"
    return if (month != null) {
        LocalDate.of(year, month, 1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    } else {
        "$year"
    }
}

@Composable
private fun DateFilterChip(label: String, active: Boolean, onClick: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.height(32.dp).clip(shape)
                .then(if (active) Modifier.background(SpacePalette.SecondaryContainer) else Modifier.border(1.dp, SpacePalette.Outline, shape))
                .clickable(onClick = onClick)
                .padding(start = 10.dp, end = if (active) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tint = if (active) SpacePalette.OnSecondaryContainer else SpacePalette.Secondary
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (active) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onClear),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear date filter", tint = tint, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PastDateSheet(
    year: Int?,
    month: Int?,
    onYear: (Int?) -> Unit,
    onMonth: (Int?) -> Unit,
    onExact: (Long, Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickDates by remember { mutableStateOf(false) }
    val thisYear = LocalDate.now().year
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SpacePalette.Raised) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Launch date", Modifier.padding(horizontal = 20.dp), color = SpacePalette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Year", Modifier.padding(horizontal = 20.dp), color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val years = (thisYear downTo 1957).toList()
            val yearListState = rememberLazyListState(initialFirstVisibleItemIndex = year?.let { years.indexOf(it).coerceAtLeast(0) } ?: 0)
            LazyRow(state = yearListState, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(years, key = { it }) { option ->
                    SheetChip("$option", selected = option == year) { onYear(if (option == year) null else option) }
                }
            }
            Text(
                if (year == null) "Month (pick a year first)" else "Month in $year",
                Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp),
                color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            MONTHS.chunked(6).forEachIndexed { row, names ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { index, name ->
                        val value = row * 6 + index + 1
                        SheetChip(name, selected = value == month, enabled = year != null, modifier = Modifier.weight(1f)) {
                            onMonth(if (value == month) null else value)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TonalPillButton("Choose exact dates", Modifier.weight(1f)) { pickDates = true }
                OutlinedSoftButton("Clear", Modifier.weight(0.6f)) { onClear() }
            }
            TonalPillButton("Done", Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = onDismiss)
        }
    }
    if (pickDates) {
        val zone = ZoneId.systemDefault()
        val tomorrowUtc = LocalDate.now(zone).plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDateRangePickerState(
            yearRange = 1957..thisYear,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < tomorrowUtc
                override fun isSelectableYear(year: Int) = year in 1957..thisYear
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDates = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        val start = state.selectedStartDateMillis
                        if (start != null) {
                            val end = state.selectedEndDateMillis ?: start
                            // The picker gives UTC midnights; turn the chosen days into local days.
                            val first = Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC).toLocalDate()
                            val last = Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate()
                            onExact(
                                first.atStartOfDay(zone).toInstant().toEpochMilli(),
                                last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                            )
                        }
                        pickDates = false
                    }
                ) { Text("Show launches") }
            },
            dismissButton = { TextButton(onClick = { pickDates = false }) { Text("Cancel") } },
            colors = DatePickerDefaults.colors(containerColor = SpacePalette.Raised)
        ) {
            DateRangePicker(
                state = state,
                modifier = Modifier.weight(1f),
                title = { Text("Launch dates", Modifier.padding(start = 24.dp, top = 16.dp), color = SpacePalette.Secondary) },
                colors = DatePickerDefaults.colors(containerColor = SpacePalette.Raised)
            )
        }
    }
}

@Composable
private fun SheetChip(text: String, selected: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.height(36.dp).clip(shape)
            .then(if (selected) Modifier.background(SpacePalette.SecondaryContainer) else Modifier.border(1.dp, SpacePalette.Outline, shape))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = when {
                !enabled -> SpacePalette.Muted
                selected -> SpacePalette.OnSecondaryContainer
                else -> SpacePalette.Text
            },
            fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1
        )
    }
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
private fun NextLaunchPanel(launch: UpcomingLaunch, nowMillis: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (rocket, mission) = splitLaunchTitle(launch.title)
    val (label, tone) = launchStatus(launch)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised)
            .clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LaunchThumb(launch.imageUrl, 72.dp, RoundedCornerShape(20.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(label, tone)
                    Text(shortLaunchTime(launch), color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 1)
                }
                Text(rocket, color = SpacePalette.Text, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mission != null) {
                    Text(mission, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val remaining = launch.launchAtMillis - nowMillis
        if (launch.precise && !launch.isLive && remaining > 0) {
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
    nowMillis: Long,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (rocket, mission) = splitLaunchTitle(launch.title)
    val (label, tone) = launchStatus(launch)
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LaunchThumb(launch.imageUrl, 56.dp, RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(rocket, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(mission, listCountdownLabel(launch, nowMillis)).joinToString(" · "),
                color = SpacePalette.Secondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(launchClock(launch), color = SpacePalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            StatusChip(label, tone, showIcon = tone != ChipTone.Go)
        }
    }
}

@Composable
private fun LaunchThumb(imageUrl: String?, size: Dp, shape: Shape) {
    Box(Modifier.size(size).clip(shape).background(SpacePalette.AccentContainer), contentAlignment = Alignment.Center) {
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

private val COARSE_PRECISIONS = setOf("quarter", "half", "year", "fiscal year", "decade")

/** Month headings for dated launches; one "Sometime in 2027" heading for launches with only a quarter or year. */
private fun furtherGroup(row: LibraryRow): String {
    val date = Instant.ofEpochMilli(row.netMillis).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    return if (row.precision?.lowercase() in COARSE_PRECISIONS) "Sometime in ${date.year}"
    else date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}

/** The date as precisely as Launch Library gives it. */
private fun furtherWhen(row: LibraryRow): String {
    val utc = Instant.ofEpochMilli(row.netMillis).atZone(java.time.ZoneOffset.UTC)
    val local = Instant.ofEpochMilli(row.netMillis).atZone(ZoneId.systemDefault())
    return when (row.precision?.lowercase()) {
        "second", "minute", "hour" -> local.format(DateTimeFormatter.ofPattern("MMM d · h a", Locale.getDefault()))
        "day", "morning", "afternoon" -> utc.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
        "week" -> "Week of " + utc.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
        "month" -> utc.format(DateTimeFormatter.ofPattern("MMMM", Locale.getDefault()))
        "quarter" -> "Q${(utc.monthValue - 1) / 3 + 1} ${utc.year}"
        "half" -> "H${if (utc.monthValue <= 6) 1 else 2} ${utc.year}"
        "year", "fiscal year" -> "${utc.year}"
        "decade" -> "${utc.year / 10 * 10}s"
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
        imageUrl = imageUrl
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

/** Short countdown for lists: "T− 2d 16h", "T− 5h 12m", "T− 12m 30s". */
private fun listCountdownLabel(launch: UpcomingLaunch, nowMillis: Long): String {
    if (launch.isLive) return "Live"
    val remainingMillis = launch.launchAtMillis - nowMillis
    if (remainingMillis <= 0L) return "Liftoff time reached"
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

private fun launchDay(launch: UpcomingLaunch): LocalDate =
    Instant.ofEpochMilli(launch.launchAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()

private fun dayHeading(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
}

private fun launchClock(launch: UpcomingLaunch): String {
    if (!launch.precise) return "Time TBC"
    return DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
}

private fun shortLaunchTime(launch: UpcomingLaunch): String {
    val pattern = if (launch.precise) "EEE, h:mm a" else "EEE, MMM d"
    val text = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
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
    val date = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launch.launchAtMillis))
    return if (launch.precise) date else "NET $date"
}

private fun feedTimestamp(snapshot: LaunchFeedSnapshot): String {
    val time = DateTimeFormatter.ofPattern("h:mm a z", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(snapshot.fetchedAtMillis))
    return "${if (snapshot.stale) "Cached" else "Updated"} $time"
}
