package com.spacecuriosity.app.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.google.android.gms.ads.MobileAds
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.PastLaunch
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Brightness3
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Cyclone
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flare
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.SiteArticle
import com.spacecuriosity.app.data.SavedArticleStore
import com.spacecuriosity.app.data.SiteRepository
import com.spacecuriosity.app.notifications.LaunchAlerts
import com.spacecuriosity.app.notifications.ArticlePush
import kotlinx.coroutines.delay

private val LAUNCH_ID = Regex("^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$")
private const val MAX_NATIVE_PAGES = 12

private fun launchEntry(id: String, url: String?): String = "launch\t$id\t${url.orEmpty()}"

private val NativeStackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { stack -> stack.toList() },
    restore = { saved -> saved.toMutableStateList() }
)

/** Keeps an opened past launch across rotation; empty strings stand in for missing links. */
private val PastLaunchSaver = listSaver<PastLaunch?, Any>(
    save = { launch ->
        if (launch == null) emptyList() else listOf(
            launch.id, launch.name, launch.provider, launch.rocket, launch.pad, launch.launchAtMillis,
            launch.precise, launch.status, launch.outcome, launch.location, launch.imageUrl.orEmpty(),
            launch.detailUrl.orEmpty(), launch.webcastUrl.orEmpty(), launch.description
        )
    },
    restore = { values ->
        if (values.size < 14) null else PastLaunch(
            id = values[0] as String,
            name = values[1] as String,
            provider = values[2] as String,
            rocket = values[3] as String,
            pad = values[4] as String,
            launchAtMillis = values[5] as Long,
            precise = values[6] as Boolean,
            status = values[7] as String,
            outcome = values[8] as String,
            location = values[9] as String,
            imageUrl = (values[10] as String).ifEmpty { null },
            detailUrl = (values[11] as String).ifEmpty { null },
            webcastUrl = (values[12] as String).ifEmpty { null },
            description = values[13] as String
        )
    }
)

private enum class MainTab(val label: String) {
    HOME("Home"), NEWS("News"), LAUNCHES("Launches"), TRACK("Track"), EXPLORE("Explore")
}

@Composable
fun SpaceRoot(
    notificationArticleUrl: String? = null,
    onNotificationArticleConsumed: () -> Unit = {},
    notificationLaunchUrl: String? = null,
    notificationLaunchId: String? = null,
    onNotificationLaunchConsumed: () -> Unit = {},
    widgetPage: String? = null,
    onWidgetPageConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    val selectedTab = MainTab.valueOf(selectedTabName)
    var exploreQuery by rememberSaveable { mutableStateOf("") }
    val pageStack = remember { mutableStateListOf<SitePage>() }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    // The page's own title once a link inside it has led somewhere else.
    var webTitle by remember { mutableStateOf<String?>(null) }
    // A 3D explorer from the website is on screen.
    var webIn3d by remember { mutableStateOf(false) }
    var modelList by remember { mutableStateOf(ModelListState()) }
    // Native launch and company pages opened over the tabs, newest last. Web pages opened from them
    // (View article) stack above. Entries are "launch\t<id>\t<site url>" or "agency\t<key>".
    val nativeStack = rememberSaveable(saver = NativeStackSaver) { mutableStateListOf<String>() }
    var pastLaunch by rememberSaveable(stateSaver = PastLaunchSaver) { mutableStateOf<PastLaunch?>(null) }
    val nativeTop = nativeStack.lastOrNull()
    val pushNative: (String) -> Unit = { entry ->
        if (nativeStack.size >= MAX_NATIVE_PAGES) nativeStack.removeAt(0)
        nativeStack.add(entry)
    }
    val popNative: () -> Unit = { if (nativeStack.isNotEmpty()) nativeStack.removeAt(nativeStack.lastIndex) }

    LaunchedEffect(selectedTabName, pageStack.lastOrNull()?.url, pageStack.lastOrNull()?.title, nativeTop) {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            val screenName = pageStack.lastOrNull()?.title
                ?: nativeTop?.let {
                    when {
                        it.startsWith("agency") -> "Launch company"
                        it.startsWith("rocket") -> "Rocket launches"
                        it.startsWith("orbit") -> "Live stations"
                        it.startsWith("station3d") -> "Explore in 3D"
                        it == "models" -> "3D models"
                        it.startsWith("station") -> "Space stations"
                        it == "crew" -> "Who is in space"
                        it == "statistics" -> "Statistics"
                        else -> "Launch details"
                    }
                }
                ?: MainTab.valueOf(selectedTabName).label
            logAnalyticsScreenView(context, screenName)
        }
    }

    LaunchedEffect(notificationArticleUrl) {
        val uri = notificationArticleUrl?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
        if (uri?.scheme == "https" && uri.host == "www.spacecuriosity.com") {
            val articlePath = uri.encodedPath?.takeIf { it.startsWith("/") } ?: "/"
            val articleQuery = uri.encodedQuery?.let { "?$it" }.orEmpty()
            pageStack.clear()
            selectedTabName = MainTab.NEWS.name
            pageStack.add(SitePage("New story", articlePath + articleQuery, "News"))
        }
        if (notificationArticleUrl != null) onNotificationArticleConsumed()
    }

    LaunchedEffect(notificationLaunchUrl, notificationLaunchId) {
        val uri = notificationLaunchUrl?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
        val siteUrl = uri?.takeIf { it.scheme == "https" && it.host == "www.spacecuriosity.com" }
        val launchId = notificationLaunchId?.lowercase()?.takeIf { LAUNCH_ID.matches(it) }
        if (launchId != null) {
            pageStack.clear()
            activeWebView = null
            selectedTabName = MainTab.LAUNCHES.name
            nativeStack.clear()
            nativeStack.add(launchEntry(launchId, siteUrl?.toString()))
            pastLaunch = null
        } else if (siteUrl != null) {
            val path = siteUrl.encodedPath?.takeIf { it.startsWith("/") } ?: "/launch-schedule/"
            val query = siteUrl.encodedQuery?.let { "?$it" }.orEmpty()
            pageStack.clear()
            selectedTabName = MainTab.LAUNCHES.name
            pageStack.add(SitePage("Launch details", path + query, "Launches"))
        }
        if (notificationLaunchUrl != null || notificationLaunchId != null) onNotificationLaunchConsumed()
    }

    LaunchedEffect(widgetPage) {
        if (widgetPage != null) {
            pageStack.clear()
            activeWebView = null
            nativeStack.clear()
            nativeStack.add(widgetPage)
            pastLaunch = null
            onWidgetPageConsumed()
        }
    }

    LaunchedEffect(Unit) {
        LaunchAlerts.refreshSubscription(context)
    }

    BackHandler(enabled = pageStack.isNotEmpty() || nativeStack.isNotEmpty() || selectedTab == MainTab.LAUNCHES) {
        val web = activeWebView
        if (web != null && web.canGoBack()) {
            web.goBack()
        } else if (pageStack.isNotEmpty()) {
            pageStack.removeAt(pageStack.lastIndex)
        } else if (nativeStack.isNotEmpty()) {
            popNative()
        } else {
            selectedTabName = MainTab.HOME.name
        }
    }

    val openPage: (SitePage) -> Unit = { page -> pageStack.add(page) }
    val openUrl: (String, String) -> Unit = { title, url ->
        pageStack.add(SitePage(title, url.removePrefix("https://www.spacecuriosity.com"), "Page"))
    }
    val openLaunch: (com.spacecuriosity.app.data.UpcomingLaunch) -> Unit = { launch ->
        pageStack.clear()
        activeWebView = null
        nativeStack.clear()
        nativeStack.add(launchEntry(launch.id, launch.url))
        pastLaunch = null
    }
    // The native live tracker, opened over the current tab.
    val openOrbit: (String) -> Unit = { station ->
        pageStack.clear()
        activeWebView = null
        pushNative("orbit\t$station")
    }
    val open3d: (String) -> Unit = { key -> pushNative("station3d\t$key\t") }
    // Pages the app shows itself; every other page opens in the web view.
    val openPageOrNative: (SitePage) -> Unit = { page ->
        when (page.path.substringBefore('#')) {
            "/orbital-outposts/" -> pushNative("station\t${if (page.path.endsWith("#tiangong")) "tiangong" else "iss"}")
            "/who-is-in-space/" -> pushNative("crew")
            "/spaceflight-statistics/" -> pushNative("statistics")
            else -> openPage(page)
        }
    }
    val openPastLaunch: (PastLaunch) -> Unit = { launch ->
        pageStack.clear()
        activeWebView = null
        nativeStack.clear()
        nativeStack.add(launchEntry(launch.id, launch.detailUrl))
        pastLaunch = launch
    }

    // Each tab keeps its saved state (selected list, search, scroll position) while a launch, company or
    // web page is open over it, so Back returns to exactly where the user was.
    val tabStates = rememberSaveableStateHolder()
    // 3D views get the whole screen; Back in the top bar leaves them.
    val fullScreen = if (pageStack.isNotEmpty()) webIn3d else nativeStack.lastOrNull()?.startsWith("station3d\t") == true
    var launchesReselect by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = SpacePalette.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!fullScreen) Column {
            NavigationBar(
                containerColor = SpacePalette.Bar,
                contentColor = SpacePalette.Text,
                tonalElevation = 0.dp
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = selectedTab == tab && pageStack.isEmpty()
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            selectedTabName = tab.name
                            if (tab == MainTab.EXPLORE) exploreQuery = ""
                            // The Launches button always returns to the top of the list with fresh data.
                            if (tab == MainTab.LAUNCHES) launchesReselect++
                            pageStack.clear()
                            activeWebView = null
                            nativeStack.clear()
                            pastLaunch = null
                        },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    MainTab.NEWS -> if (selected) Icons.AutoMirrored.Filled.Article else Icons.AutoMirrored.Outlined.Article
                                    MainTab.LAUNCHES -> if (selected) Icons.Filled.RocketLaunch else Icons.Outlined.RocketLaunch
                                    MainTab.TRACK -> if (selected) Icons.Filled.Public else Icons.Outlined.Public
                                    MainTab.EXPLORE -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
                                },
                                contentDescription = null
                            )
                        },
                        label = { Text(tab.label, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SpacePalette.OnAccent,
                            selectedTextColor = SpacePalette.Text,
                            indicatorColor = SpacePalette.Accent,
                            unselectedIconColor = SpacePalette.Secondary,
                            unselectedTextColor = SpacePalette.Secondary
                        )
                    )
                }
            }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
                .then(if (fullScreen) Modifier.navigationBarsPadding() else Modifier)
                .windowInsetsPadding(WindowInsets.statusBars)
                .background(SpacePalette.Black)
        ) {
            if (pageStack.isNotEmpty()) {
                SitePageBar(
                    title = webTitle ?: pageStack.last().title,
                    onShare = {
                        val shareUrl = activeWebView?.url?.takeIf { it.startsWith("https://") } ?: pageStack.last().url
                        sharePage(context, activeWebView?.title?.takeIf { it.isNotBlank() } ?: pageStack.last().title, shareUrl)
                    }
                ) {
                    val web = activeWebView
                    if (web != null && web.canGoBack()) web.goBack() else pageStack.removeAt(pageStack.lastIndex)
                }
                SiteWebPage(pageStack.last(), onWebView = { activeWebView = it }, onShown = { title, url ->
                    webTitle = title
                    webIn3d = isExplorer(url)
                }, modifier = Modifier.weight(1f))
            } else if (nativeTop != null) {
                val parts = nativeTop.split('\t')
                // A fresh screen state for each entry, so scrolling and loading start over per page.
                key(nativeStack.size, nativeTop) {
                    if (parts[0] == "orbit") {
                        OrbitTrackerScreen(
                            station = parts.getOrElse(1) { "iss" },
                            onBack = popNative,
                            openPage = openPageOrNative
                        )
                    } else if (parts[0] == "station") {
                        StationScreen(
                            station = parts.getOrElse(1) { "iss" },
                            onBack = popNative,
                            openPage = openPage,
                            openCrew = { pushNative("crew") },
                            openOrbit = openOrbit,
                            open3d = { station, port ->
                                // Back returns to the station that was on screen, not the one first opened.
                                nativeStack[nativeStack.lastIndex] = "station\t$station"
                                pushNative("station3d\t$station\t${port.orEmpty()}")
                            }
                        )
                    } else if (parts[0] == "station3d") {
                        Station3dScreen(
                            station = parts.getOrElse(1) { "iss" },
                            port = parts.getOrNull(2)?.takeIf { it.isNotEmpty() },
                            onBack = popNative,
                            openPage = openPage
                        )
                    } else if (parts[0] == "models") {
                        ModelsScreen(onBack = popNative, open = { open3d(it) }, state = modelList)
                    } else if (parts[0] == "crew") {
                        CrewScreen(onBack = popNative, openPage = openPage, openStation = { pushNative("station\t$it") })
                    } else if (parts[0] == "statistics") {
                        StatisticsScreen(
                            onBack = popNative,
                            openPage = openPage,
                            openAgency = { id -> pushNative("agency\tid:$id") },
                            openRocket = { id, name -> pushNative("rocket\t\t$id\t$name") }
                        )
                    } else if (parts[0] == "agency") {
                        AgencyScreen(
                            agencyKey = parts.getOrElse(1) { "" },
                            onBack = popNative,
                            openLaunch = { id -> pushNative(launchEntry(id, null)) },
                            openRocket = { companyId, rocket -> pushNative("rocket\t${companyId ?: ""}\t${rocket.id ?: ""}\t${rocket.fullName}") }
                        )
                    } else if (parts[0] == "rocket") {
                        RocketLaunchesScreen(
                            companyId = parts.getOrNull(1)?.toIntOrNull(),
                            rocketId = parts.getOrNull(2)?.toIntOrNull(),
                            rocketName = parts.getOrElse(3) { "" },
                            onBack = popNative,
                            openLaunch = { id -> pushNative(launchEntry(id, null)) }
                        )
                    } else {
                        val id = parts.getOrElse(1) { "" }
                        LaunchDetailScreen(
                            launchId = id,
                            fallbackUrl = parts.getOrNull(2)?.takeIf { it.isNotEmpty() },
                            onBack = popNative,
                            openPage = openPage,
                            past = pastLaunch?.takeIf { it.id == id },
                            onOpenAgency = { agencyKey -> pushNative("agency\t$agencyKey") }
                        )
                    }
                }
            } else {
                tabStates.SaveableStateProvider(selectedTab.name) {
                    when (selectedTab) {
                        MainTab.HOME -> SpaceDashboardScreen(openPageOrNative, openUrl, openLaunch, openOrbit, open3d) { query ->
                            exploreQuery = query
                            selectedTabName = MainTab.EXPLORE.name
                            pageStack.clear()
                            activeWebView = null
                        }
                        MainTab.NEWS -> NewsScreen(openPageOrNative, openUrl)
                        MainTab.LAUNCHES -> NativeLaunchesScreen(openPageOrNative, openLaunch, openPastLaunch, launchesReselect)
                        MainTab.TRACK -> TrackScreen(openPageOrNative, openOrbit)
                        MainTab.EXPLORE -> ExploreScreen(openPageOrNative, { modelList = ModelListState(); pushNative("models") }, exploreQuery, { exploreQuery = it })
                    }
                }
            }
        }
    }
}

private fun sharePage(context: Context, title: String, url: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun logAnalyticsScreenView(context: Context, screenName: String) {
    if (!com.spacecuriosity.app.UsageStats.enabled(context)) return
    val params = Bundle().apply {
        putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName.take(36))
        putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
    }
    FirebaseAnalytics.getInstance(context)
        .logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, params)
}

@Composable
private fun SitePageBar(title: String, onShare: () -> Unit, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(60.dp).background(SpacePalette.Black).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack)
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        RoundIconButton(Icons.Outlined.Share, "Share page", square = true, onClick = onShare)
    }
}

@Composable
private fun HomeScreen(
    openPage: (SitePage) -> Unit,
    openUrl: (String, String) -> Unit,
    onOpenExplore: (String) -> Unit
) {
    val articlesState = rememberArticles()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SPACE CURIOSITY", color = SpacePalette.Muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
                    Text("Explore beyond.", color = SpacePalette.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    Modifier.size(52.dp).clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.spacecuriosity_logo),
                        contentDescription = "SpaceCuriosity logo",
                        modifier = Modifier.size(52.dp).graphicsLayer(scaleX = 1.6f, scaleY = 1.6f)
                    )
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().background(SpacePalette.Surface, RoundedCornerShape(22.dp)).padding(20.dp)
            ) {
                Text("SPACE, AT A GLANCE", color = SpacePalette.Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("Missions. Worlds. The people in orbit.", color = SpacePalette.Text, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text("Follow spaceflight and explore the universe through SpaceCuriosity.", color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(16.dp))
                PageButton("Browse the Solar System", "Explore planets, the Moon and the Sun") {
                    onOpenExplore("Solar System")
                }
            }
        }
        item { LaunchAlertsCard() }
        item { ArticlePushCard() }
        item {
            SectionHeading("Live from SpaceCuriosity", "Your site's cached mission and tracking data")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    SitePages.all.first { it.path == "/launch-schedule/" },
                    SitePages.all.first { it.path == "/who-is-in-space/" },
                    SitePages.all.first { it.path == "/orbital-outposts/" },
                    SitePages.all.first { it.path == "/satellite-tracker/" },
                    SitePages.all.first { it.path == "/orbital-tracker/" }
                ).forEach { page -> PageRow(page, openPage) }
            }
        }
        item { SectionHeading("Latest stories", "Articles from your WordPress site") }
        when (val state = articlesState) {
            is ArticleState.Loading -> item { LoadingRow() }
            is ArticleState.Error -> item { EmptyCard("Stories are unavailable right now", "Check your connection and try again.") }
            is ArticleState.Ready -> items(state.articles.take(3), key = { it.id }) { article -> ArticleCard(article, openUrl) }
        }
        item {
            PageButton("Open the complete directory", "Every published section in one place") {
                onOpenExplore("")
            }
        }
    }
}

@Composable
internal fun LaunchAlertsCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(LaunchAlerts.isEnabled(context)) }
    var busy by remember { mutableStateOf(false) }
    var statusLines by remember { mutableStateOf(LaunchAlerts.statusLines(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    // Alerts are pushed by SpaceCuriosity's server; turning them on joins the launch topic.
    val connect = {
        busy = true
        enabled = true
        note = null
        LaunchAlerts.setEnabled(context, true) { ok, message ->
            busy = false
            enabled = ok
            if (!ok) note = message
            statusLines = LaunchAlerts.statusLines(context)
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) connect() else {
            enabled = false
            note = "Allow notifications for SpaceCuriosity to get launch alerts."
        }
    }
    LaunchedEffect(enabled) {
        while (enabled) {
            statusLines = LaunchAlerts.statusLines(context)
            delay(3_000)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && enabled && !LaunchAlerts.notificationsAllowed(context)) {
                enabled = false
                LaunchAlerts.setEnabled(context, false)
                note = "Notifications are off for SpaceCuriosity, so launch alerts were turned off."
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SpacePalette.Surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CookieShape).background(SpacePalette.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                Text("Launch alerts", color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Reminders before upcoming launches", color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Switch(
                checked = enabled,
                enabled = !busy,
                colors = alertSwitchColors(),
                onCheckedChange = { checked ->
                    if (!checked) {
                        enabled = false
                        note = null
                        LaunchAlerts.setEnabled(context, false) { _, _ -> statusLines = LaunchAlerts.statusLines(context) }
                    } else if (Build.VERSION.SDK_INT >= 33 && !LaunchAlerts.notificationsAllowed(context)) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        connect()
                    }
                }
            )
        }
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            Text("24 hours • 1 hour • 10 minutes • 1 minute • launch time • time changes", color = SpacePalette.Muted, fontSize = 11.sp, lineHeight = 16.sp)
            if (!LaunchAlerts.launchAlertsChannelAllowed(context)) {
                Spacer(Modifier.height(4.dp))
                Text("The Launch alerts category is off in Android's notification settings for SpaceCuriosity. Turn it on to see alerts.", color = SpacePalette.Text, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.height(6.dp))
            statusLines.forEach { line ->
                Text(line, color = SpacePalette.Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    note = if (LaunchAlerts.showSampleAlert(context)) {
                        "Sample alert shown. If you can't see it, check the Launch alerts category in Android settings."
                    } else {
                        "Android is blocking SpaceCuriosity's launch alert notifications."
                    }
                }) {
                    Text("Show sample alert", color = SpacePalette.Text)
                }
                TextButton(enabled = !busy, onClick = { connect() }) {
                    Text("Reconnect", color = SpacePalette.Text)
                }
            }
        }
        note?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = SpacePalette.Secondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
internal fun ArticlePushCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var configured by remember { mutableStateOf(ArticlePush.isConfigured(context)) }
    var enabled by remember { mutableStateOf(ArticlePush.isEnabled(context)) }
    var status by remember { mutableStateOf(ArticlePush.subscriptionStatus(context)) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && configured) {
            status = "Connecting this device to article alerts."
            ArticlePush.setEnabled(context, true) { success, message ->
                enabled = success
                status = message
            }
        } else {
            enabled = false
            status = "Allow notifications in Android settings to receive article alerts."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                configured = ArticlePush.isConfigured(context)
                enabled = ArticlePush.isEnabled(context) && configured
                status = ArticlePush.subscriptionStatus(context)
                if (enabled && !LaunchAlerts.notificationsAllowed(context)) {
                    enabled = false
                    ArticlePush.setEnabled(context, false)
                } else if (enabled) {
                    ArticlePush.refreshSubscription(context) { _, message -> status = message }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SpacePalette.Surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CookieShape).background(SpacePalette.TertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = SpacePalette.OnTertiaryContainer, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                Text("New article alerts", color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (configured) "Get a notification when a new story is published"
                    else "Connect Firebase to enable article notifications",
                    color = SpacePalette.Secondary,
                    fontSize = 12.sp
                )
            }
            if (configured) {
                Switch(
                    checked = enabled,
                    colors = alertSwitchColors(),
                    onCheckedChange = { checked ->
                        if (!checked) {
                            enabled = false
                            status = "Turning article alerts off."
                            ArticlePush.setEnabled(context, false) { _, message -> status = message }
                        } else if (Build.VERSION.SDK_INT >= 33 && !LaunchAlerts.notificationsAllowed(context)) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            status = "Connecting this device to article alerts."
                            ArticlePush.setEnabled(context, true) { success, message ->
                                enabled = success
                                status = message
                            }
                        }
                    }
                )
            }
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(status, color = SpacePalette.Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun NewsScreen(openPage: (SitePage) -> Unit, openUrl: (String, String) -> Unit) {
    val context = LocalContext.current
    val state = rememberArticles()
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var savedRevision by remember { mutableStateOf(0) }
    val savedArticles = remember(savedRevision) { SavedArticleStore.all(context) }
    val list: List<SiteArticle> = when {
        showSaved -> savedArticles
        state is ArticleState.Ready -> state.articles
        else -> emptyList()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "title") { ScreenTitle("News", "SpaceCuriosity reporting") }
        item(key = "toggle") {
            ConnectedToggle(
                options = listOf("Latest", "Saved · ${savedArticles.size}"),
                selectedIndex = if (showSaved) 1 else 0,
                onSelect = { showSaved = it == 1 },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
        }
        when {
            !showSaved && state == ArticleState.Loading -> item(key = "loading") { LoadingRow() }
            !showSaved && state == ArticleState.Error -> item(key = "error") {
                EmptyCard("Couldn't load articles", "Try again when your connection is available.")
            }
            list.isEmpty() -> item(key = "empty") {
                if (showSaved) EmptyCard("No saved stories yet", "Tap the bookmark on a story to keep it here.")
                else EmptyCard("No stories yet", "Check back soon for new SpaceCuriosity reporting.")
            }
            else -> {
                val lead = list.first()
                item(key = "lead-${lead.id}") {
                    LeadStoryCard(lead, openUrl, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { savedRevision++ }
                }
                val rest = list.drop(1)
                itemsIndexed(rest, key = { _, article -> "story-${article.id}" }) { index, article ->
                    CompactArticleRow(
                        article = article,
                        openUrl = openUrl,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (index == 0) 14.dp else 10.dp)
                    ) { savedRevision++ }
                }
            }
        }
        if (!showSaved) {
            item(key = "sections-title") { SectionTitle("Browse by section") }
            item(key = "sections") { SectionChips(openPage) }
        }
    }
}

@Composable
private fun SectionChips(openPage: (SitePage) -> Unit) {
    val byPath = SitePages.all.associateBy { it.path }
    val chips = listOf(
        "Launches" to byPath["/launch-schedule/"],
        "ISS" to byPath["/orbital-outposts/"]?.copy(path = "/orbital-outposts/#iss"),
        "Mars" to byPath["/mars/"],
        "James Webb" to byPath["/jwst/"],
        "Hubble" to byPath["/hubble/"],
        "Deep Space Network" to byPath["/deep-space-network/"]
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { (label, page) ->
            if (page != null) {
                val shape = RoundedCornerShape(12.dp)
                Text(
                    label,
                    modifier = Modifier.clip(shape).border(1.dp, SpacePalette.Outline, shape)
                        .clickable { openPage(page) }.padding(horizontal = 14.dp, vertical = 9.dp),
                    color = SpacePalette.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TrackScreen(openPage: (SitePage) -> Unit, openOrbit: (String) -> Unit) {
    val pages = remember { SitePages.all.associateBy { it.path } }
    var crew by remember { mutableStateOf(CrewRepository.peek()?.let { Result.success(it) }) }
    LaunchedEffect(Unit) {
        if (crew == null) CrewRepository.saved()?.let { crew = Result.success(it) }
        crew = CrewRepository.latest()
    }
    val count = crew?.getOrNull()?.count
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "title") { ScreenTitle("Track", "Live from SpaceCuriosity") }
        item(key = "orbital-tracker") {
            OrbitMapCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { openOrbit("iss") }
        }
        item(key = "crew-and-outposts") {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CrewDotsTile(
                    summary = crew?.getOrNull(),
                    loading = crew == null,
                    modifier = Modifier.weight(1f).height(168.dp)
                ) { openPage(pages.getValue("/who-is-in-space/")) }
                PhotoFeatureCard(
                    title = "Space stations",
                    detail = "Docked ships, crews and modules",
                    imageUrl = "android.resource://com.spacecuriosity.app/${R.drawable.model_tiangong}",
                    modifier = Modifier.weight(1f).height(168.dp),
                    titleSize = 16.sp
                ) { openPage(pages.getValue("/orbital-outposts/")) }
            }
        }
        item(key = "deep-space-network") {
            PhotoFeatureCard(
                title = "Deep Space Network",
                detail = "NASA antenna and spacecraft communications",
                imageUrl = nasaImageFor("deep space network"),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().height(150.dp),
                live = true
            ) { openPage(pages.getValue("/deep-space-network/")) }
        }
        item(key = "satellites") {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                ShapeBadgeRow(
                    title = "Satellite Tracker",
                    detail = "Find any satellite on a 3D globe",
                    shape = RoundedCornerShape(28.dp),
                    badgeColor = SpacePalette.AccentContainer,
                    badge = {
                        Icon(Icons.Outlined.SatelliteAlt, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(24.dp))
                    }
                ) { openPage(pages.getValue("/satellite-tracker/")) }
            }
        }
        item(key = "statistics") {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                ShapeBadgeRow(
                    title = "Spaceflight Statistics",
                    detail = "Every launch since 1957 in numbers",
                    shape = RoundedCornerShape(28.dp),
                    badgeColor = SpacePalette.AccentContainer,
                    badge = {
                        Icon(Icons.Outlined.BarChart, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(24.dp))
                    }
                ) { openPage(pages.getValue("/spaceflight-statistics/")) }
            }
        }
    }
}

/** "7 ISS · 3 Tiangong", leaving out a station with nobody on it. */
internal fun crewSplit(summary: CrewSummary): String? {
    val parts = listOfNotNull(
        summary.onIss.takeIf { it > 0 }?.let { "$it ISS" },
        summary.onTiangong.takeIf { it > 0 }?.let { "$it Tiangong" },
        summary.elsewhere.takeIf { it > 0 && summary.onIss + summary.onTiangong > 0 }?.let { "$it elsewhere" }
    )
    return parts.takeIf { summary.onIss + summary.onTiangong > 0 }?.joinToString(" · ")
}

/**
 * Who is in space: one dot for each person in orbit now, teal on the ISS and violet on Tiangong as
 * on the live map, so the tile changes as crews come and go.
 */
@Composable
internal fun CrewDotsTile(
    summary: CrewSummary?,
    loading: Boolean,
    modifier: Modifier = Modifier,
    title: String = "Who is in space",
    onClick: () -> Unit
) {
    val dots = summary?.let {
        List(it.onIss) { IssColor } + List(it.onTiangong) { TiangongColor } + List(it.elsewhere) { SpacePalette.Muted }
    }.orEmpty()
    Column(
        modifier.clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            Modifier.semantics {
                contentDescription = summary?.let { s ->
                    "${s.onIss} on the ISS and ${s.onTiangong} on Tiangong" + if (s.elsewhere > 0) " and ${s.elsewhere} elsewhere" else ""
                } ?: "Crew loading"
            },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            dots.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { color -> Box(Modifier.size(14.dp).clip(CircleShape).background(color)) }
                }
            }
        }
        Column {
            Text(
                summary?.count?.toString() ?: "–",
                color = SpacePalette.Text,
                fontFamily = DisplayFont,
                fontSize = 40.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Bold
            )
            Text(title, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    summary == null && loading -> "Loading crew…"
                    summary == null -> "Count unavailable"
                    else -> crewSplit(summary) ?: "People in orbit now"
                },
                color = SpacePalette.Secondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val telescopeOrder = listOf(
    "James Webb Space Telescope",
    "Hubble Space Telescope",
    "Nancy Grace Roman Space Telescope"
)
private val telescopeNotes = mapOf(
    "James Webb Space Telescope" to "Infrared observatory",
    "Hubble Space Telescope" to "Visible and ultraviolet",
    "Nancy Grace Roman Space Telescope" to "Wide-field infrared survey"
)

@Composable
internal fun ExploreScreen(
    openPage: (SitePage) -> Unit,
    openModels: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit
) {
    val pages = SitePages.all
    val byPath = remember(pages) { pages.associateBy { it.path } }
    val solarOrder = listOf("Sun", "Mercury", "Venus", "Earth", "Our Moon", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune")
    val solarPages = remember(pages) {
        pages.filter { it.group == "Solar System" }
            .sortedBy { solarOrder.indexOf(it.title).let { index -> if (index < 0) Int.MAX_VALUE else index } }
    }
    val telescopePages = remember(pages) {
        telescopeOrder.mapNotNull { title -> pages.firstOrNull { it.title == title } }
    }
    val deeperPages = remember(pages) {
        listOf(
            "/tonight/", "/eclipses/", "/deep-space/", "/exoplanet-explorer/",
            "/satellite-tracker/", "/spaceflight-statistics/", "/orbital-events/", "/stories/"
        ).mapNotNull { byPath[it] }
    }
    val spacecraftPages = remember(pages) { pages.filter { it.group == "Spacecraft" && it.path != "/spacecraft/" } }
    val results = remember(query) {
        val q = query.trim()
        pages.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.group.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "title") { ScreenTitle("Explore", null) }
        item(key = "search") {
            ExploreSearchField(query, onQueryChange, Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        }
        if (query.isBlank()) {
            item(key = "solar-title") { SectionTitle("Solar system") }
            item(key = "solar-row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(solarPages, key = { it.path }) { page -> PlanetBubble(page, openPage) }
                }
            }
            item(key = "models") {
                ModelRowCard(
                    "webb", "Explore in 3D", "${ModelList.all.size} spacecraft, rovers, telescopes and stations",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), onClick = openModels
                )
            }
            item(key = "spacecraft-title") {
                SectionTitle("Spacecraft", "Where they are now") { byPath["/spacecraft/"]?.let(openPage) }
            }
            item(key = "spacecraft") { MissionRow(spacecraftPages, { it.title }, { it.description }, openPage) }
            item(key = "telescopes-title") { SectionTitle("Telescopes") }
            item(key = "telescopes") {
                MissionRow(
                    telescopePages,
                    // "James Webb", "Hubble" and "Nancy Grace Roman" fit the card.
                    { it.title.removeSuffix(" Space Telescope") },
                    { telescopeNotes[it.title] ?: it.description },
                    openPage
                )
            }
            item(key = "deeper-title") { SectionTitle("Go deeper") }
            items(deeperPages.chunked(2), key = { row -> "deeper-${row.first().path}" }) { row ->
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeeperCard(row[0], openPage, Modifier.weight(1f))
                    if (row.size > 1) {
                        DeeperCard(row[1], openPage, Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            item(key = "about-title") { SectionTitle("About") }
            item(key = "about") { AboutCard(openPage, Modifier.padding(horizontal = 16.dp)) }
        } else if (results.isEmpty()) {
            item(key = "no-results") { EmptyCard("No matching pages", "Try another search.") }
        } else {
            item(key = "results-gap") { Spacer(Modifier.height(12.dp)) }
            itemsIndexed(results, key = { _, page -> "result-${page.path}" }) { index, page ->
                ImageListRow(
                    page = page,
                    title = page.title,
                    detail = page.description.ifBlank { page.group },
                    shape = groupShape(index, results.size),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                    openPage = openPage
                )
            }
        }
    }
}

/** Mission pages as photo cards that slide sideways, so a long list takes one row. */
@Composable
private fun MissionRow(
    pages: List<SitePage>, title: (SitePage) -> String, detail: (SitePage) -> String, openPage: (SitePage) -> Unit
) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(pages, key = { it.path }) { page ->
            Column(
                Modifier.width(164.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.Surface).clickable { openPage(page) }
            ) {
                Box(Modifier.fillMaxWidth().height(100.dp).background(SpacePalette.AccentContainer)) {
                    AsyncImage(
                        model = nasaImageFor(page.title),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Column(Modifier.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
                    Text(title(page), color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detail(page), color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ExploreSearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text("Search planets, missions, telescopes", color = SpacePalette.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = SpacePalette.Secondary) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = SpacePalette.Secondary)
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedTextColor = SpacePalette.Text,
            unfocusedTextColor = SpacePalette.Text,
            focusedContainerColor = SpacePalette.Raised,
            unfocusedContainerColor = SpacePalette.Raised,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = SpacePalette.Accent
        )
    )
}

/**
 * How far to zoom each planet photo so every disk fills its circle about the same: some NASA photos leave a wide
 * black margin around the planet (Neptune most of all), others fill the frame.
 */
private val planetZoom = mapOf(
    "Mercury" to 1.18f, "Venus" to 1.2f, "Earth" to 1.12f, "Uranus" to 1.18f, "Neptune" to 1.7f,
)

@Composable
private fun PlanetBubble(page: SitePage, openPage: (SitePage) -> Unit) {
    val imageUrl = nasaImageFor(page.title) ?: page.imageUrl?.takeIf { it.startsWith("https://") }
    // Saturn is drawn whole and uncropped, so its rings reach past the round spot the others sit in
    val ringed = page.title == "Saturn"
    Column(
        Modifier.width(if (ringed) 108.dp else 76.dp).clip(RoundedCornerShape(16.dp)).clickable { openPage(page) }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            if (ringed) Modifier.size(width = 104.dp, height = 64.dp)
            else Modifier.size(64.dp).clip(CircleShape).background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) {
                val zoom = planetZoom[page.title.removePrefix("Our ")] ?: 1f
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "${page.title} image",
                    modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom),
                    contentScale = if (ringed) ContentScale.Fit else ContentScale.Crop
                )
            } else {
                val style = pageIconStyle(page)
                Icon(style.image, contentDescription = null, tint = style.tint, modifier = Modifier.size(32.dp))
            }
        }
        Text(
            page.title.removePrefix("Our "),
            modifier = Modifier.padding(top = 6.dp),
            color = SpacePalette.Text,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ImageListRow(
    page: SitePage,
    title: String,
    detail: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    openPage: (SitePage) -> Unit
) {
    val imageUrl = nasaImageFor(page.title) ?: page.imageUrl?.takeIf { it.startsWith("https://") }
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface)
            .clickable { openPage(page) }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageThumb(page, imageUrl, 44.dp, RoundedCornerShape(12.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) {
                Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ChevronIcon()
    }
}

private const val CONTACT_EMAIL = "contact@spacecuriosity.com"
private const val DELETE_DATA_URL = "https://apps.spacecuriosity.com/space-curiosity/delete-data/"

/**
 * The end of Explore: the app's version, a way to send feedback, the privacy policy and how to delete your data.
 * The app has no accounts; deleting data is done by email, as the delete-data page explains.
 */
@Composable
private fun AboutCard(openPage: (SitePage) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = "${com.spacecuriosity.app.BuildConfig.VERSION_NAME} (${com.spacecuriosity.app.BuildConfig.VERSION_CODE})"
    val rows = listOf(
        Triple(Icons.Outlined.MailOutline, "Send feedback", CONTACT_EMAIL),
        Triple(Icons.Outlined.Policy, "Privacy policy", "What the app and site collect"),
        Triple(Icons.Outlined.DeleteOutline, "Delete your data", "Newsletter, messages, comments, alerts"),
        Triple(Icons.Outlined.Public, "spacecuriosity.com", "The full site in your browser"),
    )
    var usageOn by remember { mutableStateOf(com.spacecuriosity.app.UsageStats.enabled(context)) }
    val count = rows.size + 2   // the header, the link rows and the usage statistics switch
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clip(groupShape(0, count)).background(SpacePalette.Surface)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text("SpaceCuriosity", color = SpacePalette.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Version $version", color = SpacePalette.Secondary, fontSize = 13.sp)
        }
        rows.forEachIndexed { i, (icon, title, detail) ->
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth().clip(groupShape(i + 1, count)).background(SpacePalette.Surface)
                    .clickable {
                        when (i) {
                            0 -> sendFeedback(context, version)
                            1 -> openPage(SitePage("Privacy policy", "/privacy-policy/", "Page"))
                            2 -> openExternal(context, DELETE_DATA_URL)
                            else -> openExternal(context, "https://www.spacecuriosity.com/")
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = SpacePalette.Secondary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(title, color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ChevronIcon()
            }
        }
        // usage statistics: on by default; off stops Firebase Analytics and clears what it stored on the phone
        Spacer(Modifier.height(2.dp))
        Row(
            Modifier.fillMaxWidth().clip(groupShape(count - 1, count)).background(SpacePalette.Surface)
                .clickable { usageOn = !usageOn; com.spacecuriosity.app.UsageStats.set(context, usageOn) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.QueryStats, contentDescription = null, tint = SpacePalette.Secondary, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Share usage statistics", color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    if (usageOn) "Which screens you open, sent to Firebase Analytics" else "Off · nothing is sent",
                    color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = usageOn,
                onCheckedChange = { on -> usageOn = on; com.spacecuriosity.app.UsageStats.set(context, on) },
                colors = alertSwitchColors()
            )
        }
    }
}

/** Opens the mail app with the app version and phone filled in, so a report says which build it came from. */
private fun sendFeedback(context: android.content.Context, version: String) {
    val body = "\n\n---\nSpaceCuriosity $version · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
    val mail = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, "SpaceCuriosity app feedback")
        .putExtra(Intent.EXTRA_TEXT, body)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(mail) }.onFailure { openExternal(context, "mailto:$CONTACT_EMAIL") }
}

@Composable
private fun DeeperCard(page: SitePage, openPage: (SitePage) -> Unit, modifier: Modifier = Modifier) {
    val imageUrl = nasaImageFor(page.title) ?: page.imageUrl?.takeIf { it.startsWith("https://") }
    Row(
        modifier.height(72.dp).clip(RoundedCornerShape(20.dp)).background(SpacePalette.Surface)
            .clickable { openPage(page) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageThumb(page, imageUrl, 56.dp, RoundedCornerShape(14.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            // the longest titles are shortened to fit the half-width card
            val title = when (page.path) {
                "/satellite-tracker/" -> "Satellites"
                "/spaceflight-statistics/" -> "Statistics"
                "/exoplanet-explorer/" -> "Exoplanets"
                else -> page.title
            }
            Text(title, color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                page.description.ifBlank { "Beyond the Solar System" },
                color = SpacePalette.Secondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PageThumb(page: SitePage, imageUrl: String?, size: Dp, shape: Shape) {
    Box(
        Modifier.size(size).clip(shape).background(SpacePalette.AccentContainer),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val style = pageIconStyle(page)
            Icon(style.image, contentDescription = null, tint = style.tint, modifier = Modifier.size(size / 2))
        }
    }
}

private const val SITE_PLUGINS = "https://www.spacecuriosity.com/wp-content/plugins"

internal fun nasaImageFor(title: String): String? {
    val key = title.lowercase()
    return when (key) {
        "sun" -> "https://images-assets.nasa.gov/image/PIA26681/PIA26681~medium.jpg"
        "mercury" -> "https://assets.science.nasa.gov/content/dam/science/cds/svs/a030000/a030300/a030340/mercury-messenger_print.jpg"
        "venus" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/cds/general/images/2024/03/venus-mariner-10-pia23791-fig2-16x9-1.jpg"
        "earth" -> "https://images-assets.nasa.gov/image/PIA18033/PIA18033~medium.jpg"
        "our moon", "moon" -> "https://images-assets.nasa.gov/image/PIA00405/PIA00405~medium.jpg"
        "mars" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/psd/mars/downloadable_items/3/9/39175_global-color-views-mars-PIA00407.jpg?fit=clip&h=600&w=600"
        "jupiter" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/psd/solar/2023/09/p/i/a/0/PIA04866-1.jpg?fit=clip&h=600&w=600"
        "saturn" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/psd/photojournal/pia/pia05/pia05425/PIA05425.jpg?fit=clip&h=600&w=600"
        "uranus" -> "https://images-assets.nasa.gov/image/PIA18182/PIA18182~medium.jpg"
        "neptune" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/psd/photojournal/pia/pia00/pia00046/PIA00046.jpg?fit=clip&h=600&w=600"
        "hubble space telescope" -> "https://science.nasa.gov/wp-content/uploads/2023/04/s31-76-026-jpg.webp"
        "james webb space telescope" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/missions/webb/outreach/migrated/2015/STScI-01H8MP9X8G2ERPRXXK5325JSSZ.png?fit=clip&h=600&w=600"
        "nancy grace roman space telescope" -> "https://www.spacecuriosity.com/wp-content/plugins/spacecuriosity-worlds/assets/images/roman-observatory.webp"
        "voyager 1", "voyager 2" -> "https://science.nasa.gov/wp-content/uploads/2024/04/pia17462.jpg?w=1200"
        "deep space network" -> "https://assets.science.nasa.gov/dynamicimage/assets/science/psd/mars/downloadable_items/4/5/45663_E_dsn-madrid.jpg?fit=clip&h=600&w=600"
        // The website's own card pictures for its spacecraft and sky pages.
        "new horizons" -> "$SITE_PLUGINS/spacecuriosity-worlds/assets/images/card-new-horizons.webp"
        "parker solar probe" -> "$SITE_PLUGINS/spacecuriosity-worlds/assets/images/card-parker.webp"
        "europa clipper" -> "$SITE_PLUGINS/spacecuriosity-worlds/assets/images/card-clipper.webp"
        "juno" -> "$SITE_PLUGINS/spacecuriosity-worlds/assets/images/card-juno.webp"
        "cassini" -> "$SITE_PLUGINS/spacecuriosity-worlds/assets/images/card-cassini.webp"
        "eclipses" -> "$SITE_PLUGINS/spacecuriosity-eclipses/assets/corona-card.webp"
        "sky tonight" -> "$SITE_PLUGINS/spacecuriosity-tonight/assets/milkyway.webp"
        "deep space" -> "https://images-assets.nasa.gov/image/carina_nebula/carina_nebula~medium.jpg"
        else -> null
    }
}

@Composable
private fun SiteWebPage(
    page: SitePage,
    onWebView: (WebView?) -> Unit,
    /** The bar's title for the page now shown, or null for its own name, and the page's address. */
    onShown: (String?, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loading by remember(page.url) { mutableStateOf(true) }
    var loadFailed by remember(page.url) { mutableStateOf(false) }
    var loadGeneration by remember(page.url) { mutableStateOf(0) }
    // A heavy 3D page can run the web view's process out of memory. The dead view can't be used again, so
    // "Try again" makes a new one at the page that was open.
    var stopped by remember(page.url) { mutableStateOf(false) }
    var restarts by remember(page.url) { mutableStateOf(0) }
    val lastUrl = remember(page.url) { arrayOf(page.url) }
    val webView = remember(page.url, restarts) {
        WebView(context).apply {
            // Without this a web view in Compose counts as wrap-content, and a page that fills the screen, like
            // the 3D explorers, gets a height of zero and stays blank.
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            var triedLaunchFallback = false
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                loadsImagesAutomatically = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
            }
            // AdSense on the site's pages needs third-party cookies, as Google's WebView API for Ads asks.
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    onShown(SitePages.barTitle(page, view?.url, title), view?.url)
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                    loading = false
                    loadFailed = true
                    stopped = true
                    onWebView(null)
                    return true
                }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val req = request ?: return true
                    val uri = req.url ?: return true
                    if (uri.scheme == "https" && isSpaceCuriosityHost(uri.host)) return false
                    // Frames inside a page (ads, embeds) may move within themselves.
                    if (!req.isForMainFrame && uri.scheme == "https") return false
                    // Anything leaving the site opens outside the app, but only when the reader tapped it,
                    // so an ad can't send the page somewhere on its own.
                    if (req.hasGesture() || (req.isForMainFrame && req.isRedirect)) {
                        openOutsideApp(context, uri)
                    }
                    return true
                }
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    loading = true
                    loadFailed = false
                    loadGeneration++
                    if (url?.startsWith("https://") == true) lastUrl[0] = url
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    loading = false
                    loadFailed = false
                    onShown(SitePages.barTitle(page, url, view?.title), url)
                    if (usesSiteTheme(url)) view?.evaluateJavascript(AMOLED_SITE_STYLES, null)
                }
                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    loading = false
                    loadFailed = false
                    if (usesSiteTheme(url)) view?.evaluateJavascript(AMOLED_SITE_STYLES, null)
                }
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        loading = false
                        loadFailed = true
                    }
                }
                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    response: android.webkit.WebResourceResponse?
                ) {
                    if (request?.isForMainFrame == true) {
                        val status = response?.statusCode ?: 0
                        val fallbackUrl = page.fallbackUrl
                        if (status == 404 && fallbackUrl != null && !triedLaunchFallback) {
                            triedLaunchFallback = true
                            view?.loadUrl(fallbackUrl)
                        } else if (status >= 500) {
                            loading = false
                            loadFailed = true
                        }
                    }
                }
            }
            registerWebViewForAds(this)
            loadUrl(lastUrl[0])
        }
    }
    LaunchedEffect(page.url, loadGeneration, loading) {
        if (loading) {
            delay(30_000)
            if (loading) {
                loading = false
                loadFailed = true
            }
        }
    }
    DisposableEffect(webView) {
        onWebView(webView)
        onDispose {
            onWebView(null)
            onShown(null, null)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
    }
    Box(modifier.fillMaxSize().background(Color.Black)) {
        // The key puts a replacement web view on screen instead of the stopped one.
        if (!stopped) key(webView) { AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize()) }
        if (loading) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpacePalette.Text, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            }
        } else if (loadFailed) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("This page didn't finish loading.", color = SpacePalette.Text, fontSize = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Try again",
                        color = SpacePalette.Text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            loadFailed = false
                            loading = true
                            if (stopped) {
                                stopped = false
                                restarts++
                            } else {
                                webView.reload()
                            }
                        }.padding(8.dp)
                    )
                }
            }
        }
    }
}

/** The 3D explorers and the sky map, on their own addresses, come with their own dark design. */
private fun isExplorer(url: String?): Boolean = url?.startsWith("https://explore.spacecuriosity.com/") == true

private fun usesSiteTheme(url: String?): Boolean =
    Uri.parse(url.orEmpty()).host?.lowercase().let { it == "www.spacecuriosity.com" || it == "spacecuriosity.com" }

private fun isSpaceCuriosityHost(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return h == "spacecuriosity.com" || h.endsWith(".spacecuriosity.com")
}

/** Links the site page can hand to other apps; anything else (file:, javascript:, content: ...) is ignored. */
private val OUTSIDE_SCHEMES = setOf("http", "https", "intent", "market", "mailto", "tel", "sms", "geo")

/** Off-site links and ad clicks: web pages in a Custom Tab, other schemes in the app that handles them. */
private fun openOutsideApp(context: Context, uri: Uri) {
    val scheme = uri.scheme?.lowercase() ?: return
    if (scheme !in OUTSIDE_SCHEMES) return
    val newTask = context !is Activity
    try {
        when (scheme) {
            "http", "https" -> {
                val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
                if (newTask) tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                tab.launchUrl(context, uri)
            }
            "intent" -> {
                val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    val fallback = intent.getStringExtra("browser_fallback_url")?.let(Uri::parse)
                    if (fallback?.scheme == "https" || fallback?.scheme == "http") openOutsideApp(context, fallback)
                }
            }
            else -> {
                val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
                if (newTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    } catch (_: ActivityNotFoundException) {
    } catch (_: java.net.URISyntaxException) {
    } catch (_: SecurityException) {
    }
}

/** Connects the page to Google's WebView API for Ads so AdSense ads on the site are served as in-app ads. */
private fun registerWebViewForAds(webView: WebView) {
    try {
        MobileAds.registerWebView(webView)
    } catch (_: Throwable) {
        // A page must still open if Google Play services or the ads SDK isn't available.
    }
}

private const val AMOLED_SITE_STYLES = """
(() => {
  if (document.getElementById('sc-android-amoled')) return;
  const style = document.createElement('style');
  style.id = 'sc-android-amoled';
  style.textContent = `
    :root { color-scheme: dark !important; }
    html, body { background-color: #000 !important; color: #fff !important; }
    a { color: #f2f2f2 !important; }
    button, [role=button], input, select, textarea { color-scheme: dark !important; }
    ::selection { background: #fff !important; color: #000 !important; }
    /* The app has its own title bar, search and Launches tab, so the site's header and launch bar only take space. */
    .sc-site-chrome, .sc-site-chrome-spacer, .sc-hl-skip { display: none !important; }
    *, *::before, *::after { scroll-behavior: auto !important; }
    @media (prefers-reduced-motion: reduce) { *, *::before, *::after { animation: none !important; transition: none !important; } }
  `;
  document.head.appendChild(style);
})();
"""

private sealed interface ArticleState {
    data object Loading : ArticleState
    data class Ready(val articles: List<SiteArticle>) : ArticleState
    data object Error : ArticleState
}

@Composable
private fun rememberArticles(): ArticleState {
    var state by remember {
        mutableStateOf<ArticleState>(SiteRepository.peek()?.let { ArticleState.Ready(it) } ?: ArticleState.Loading)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        if (state == ArticleState.Loading) SiteRepository.saved()?.let { state = ArticleState.Ready(it) }
        val result = SiteRepository.latestArticles()
        state = result.fold({ ArticleState.Ready(it) }, { ArticleState.Error })
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // Repository's ten-minute memory cache prevents repeated calls during tab switching.
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}

@Composable
private fun ArticleCard(
    article: SiteArticle,
    openUrl: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onSavedChange: () -> Unit = {}
) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Surface)
    ) {
        article.imageUrl?.takeIf { it.startsWith("https://") }?.let { imageUrl ->
            AsyncImage(
                model = imageUrl,
                contentDescription = "${article.title} article image",
                modifier = Modifier.fillMaxWidth().height(180.dp)
                    .clickable { openUrl(article.title, article.url) },
                contentScale = ContentScale.Crop
            )
        }
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPublishedToday(article.published)) {
                    Text(
                        "New",
                        modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(12.dp))
                            .background(SpacePalette.TertiaryContainer).padding(horizontal = 10.dp, vertical = 3.dp),
                        color = SpacePalette.OnTertiaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(prettyArticleDate(article.published), modifier = Modifier.weight(1f), color = SpacePalette.Secondary, fontSize = 13.sp)
                IconButton(onClick = {
                    saved = SavedArticleStore.toggle(context, article)
                    onSavedChange()
                }) {
                    Icon(
                        imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (saved) "Remove saved story" else "Save story",
                        tint = SpacePalette.Text
                    )
                }
            }
            Column(Modifier.padding(end = 12.dp).clickable { openUrl(article.title, article.url) }) {
                Text(article.title, color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                if (article.excerpt.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(article.excerpt, color = SpacePalette.Secondary, fontSize = 15.sp, lineHeight = 22.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(SpacePalette.SecondaryContainer)
                    .clickable { openUrl(article.title, article.url) }
                    .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Read story", color = SpacePalette.OnSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** News lead: a full-bleed photo card with the date, title and a save button written over the picture. */
@Composable
internal fun LeadStoryCard(
    article: SiteArticle,
    openUrl: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp,
    onSavedChange: () -> Unit = {}
) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    Box(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(32.dp)).background(SpacePalette.Surface)
            .clickable { openUrl(article.title, article.url) }
    ) {
        article.imageUrl?.takeIf { it.startsWith("https://") }?.let { imageUrl ->
            AsyncImage(
                model = imageUrl,
                contentDescription = "${article.title} article image",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.matchParentSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.3f to Color.Transparent,
                    1f to Color.Black.copy(alpha = .94f)
                )
            )
        )
        IconButton(
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)),
            onClick = {
                saved = SavedArticleStore.toggle(context, article)
                onSavedChange()
            }
        ) {
            Icon(
                imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (saved) "Remove saved story" else "Save story",
                tint = Color.White
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
            Text(
                if (isPublishedToday(article.published)) "New · ${prettyArticleDate(article.published)}" else prettyArticleDate(article.published),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                article.title,
                color = Color.White,
                fontFamily = DisplayFont,
                fontSize = 23.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactArticleRow(
    article: SiteArticle,
    openUrl: (String, String) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    onSavedChange: () -> Unit = {}
) {
    val context = LocalContext.current
    var saved by remember(article.id) { mutableStateOf(SavedArticleStore.contains(context, article.id)) }
    val imageUrl = article.imageUrl?.takeIf { it.startsWith("https://") }
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface)
            .clickable { openUrl(article.title, article.url) }
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(18.dp)).background(SpacePalette.High),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = SpacePalette.OnAccentContainer)
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 2.dp)) {
            Text(prettyArticleDate(article.published), color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(article.title, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = {
            saved = SavedArticleStore.toggle(context, article)
            onSavedChange()
        }) {
            Icon(
                imageVector = if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (saved) "Remove saved story" else "Save story",
                tint = SpacePalette.Text
            )
        }
    }
}

@Composable
private fun alertSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = SpacePalette.OnAccent,
    checkedTrackColor = SpacePalette.Accent,
    checkedBorderColor = SpacePalette.Accent,
    uncheckedThumbColor = SpacePalette.Muted,
    uncheckedTrackColor = SpacePalette.High,
    uncheckedBorderColor = SpacePalette.Outline
)

@Composable
private fun SectionHeading(title: String, subtitle: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 2.dp)) {
        Text(title.uppercase(), color = SpacePalette.Secondary, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        if (!subtitle.isNullOrBlank()) Text(subtitle, color = SpacePalette.Muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

private data class PageIconStyle(val image: ImageVector, val tint: Color = SpacePalette.Secondary)

private fun pageIconStyle(page: SitePage): PageIconStyle {
    val title = page.title.lowercase()
    return when {
        title.contains("story") || title.contains("stories") -> PageIconStyle(Icons.AutoMirrored.Outlined.Article)
        title.contains("statistics") -> PageIconStyle(Icons.Outlined.BarChart)
        title.contains("launch") -> PageIconStyle(Icons.Outlined.RocketLaunch)
        title == "who is in space" -> PageIconStyle(Icons.Outlined.Groups)
        title.contains("satellite") -> PageIconStyle(Icons.Outlined.SatelliteAlt)
        title == "orbital tracker" -> PageIconStyle(Icons.Outlined.Radar)
        title.contains("outpost") -> PageIconStyle(Icons.Outlined.Hub)
        title.contains("deep space network") -> PageIconStyle(Icons.Outlined.CellTower)
        title.contains("telescope") || title.contains("hubble") || title.contains("webb") || title.contains("roman") ->
            PageIconStyle(Icons.Outlined.Science)
        title.contains("voyager") -> PageIconStyle(Icons.Outlined.SatelliteAlt)
        title == "sun" -> PageIconStyle(Icons.Outlined.WbSunny, Color(0xFFFFC857))
        title.contains("moon") -> PageIconStyle(Icons.Outlined.Brightness3, Color(0xFFD7DCE8))
        title == "earth" -> PageIconStyle(Icons.Outlined.Public, Color(0xFF62C9FF))
        title == "mars" -> PageIconStyle(Icons.Outlined.Circle, Color(0xFFFF8066))
        title == "mercury" -> PageIconStyle(Icons.Outlined.Circle, Color(0xFFB8B8B8))
        title == "venus" -> PageIconStyle(Icons.Outlined.Flare, Color(0xFFFFD08A))
        title == "jupiter" -> PageIconStyle(Icons.Outlined.Cyclone, Color(0xFFFFB36B))
        title == "saturn" -> PageIconStyle(Icons.Outlined.Circle, Color(0xFFE9CF86))
        title == "uranus" -> PageIconStyle(Icons.Outlined.Air, Color(0xFF83D8DE))
        title == "neptune" -> PageIconStyle(Icons.Outlined.Water, Color(0xFF7CA9FF))
        title == "deep space" || title.contains("spacecraft") || title.contains("exoplanet") -> PageIconStyle(Icons.Outlined.Explore)
        title.contains("orbital events") -> PageIconStyle(Icons.Outlined.Hub)
        else -> PageIconStyle(Icons.Outlined.Info)
    }
}

@Composable
private fun PageRow(page: SitePage, openPage: (SitePage) -> Unit) {
    val iconStyle = pageIconStyle(page)
    Row(
        Modifier.fillMaxWidth()
            .background(SpacePalette.Surface, RoundedCornerShape(20.dp))
            .clickable { openPage(page) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                .background(SpacePalette.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconStyle.image,
                contentDescription = null,
                tint = iconStyle.tint,
                modifier = Modifier.size(23.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = 13.dp, end = 8.dp)) {
            Text(page.title, color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (page.description.isNotBlank()) {
                Text(page.description, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Text("›", color = SpacePalette.Accent, fontSize = 25.sp)
    }
}

@Composable
private fun PageButton(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(SpacePalette.Accent, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFF00212A), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFF164654), fontSize = 11.sp, lineHeight = 15.sp)
        }
        Text("›", color = Color(0xFF00212A), fontSize = 23.sp)
    }
}

@Composable
private fun LoadingRow(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = SpacePalette.Text, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun EmptyCard(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(18.dp).background(SpacePalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)
    ) {
        Text(title, color = SpacePalette.Text, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(body, color = SpacePalette.Muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

