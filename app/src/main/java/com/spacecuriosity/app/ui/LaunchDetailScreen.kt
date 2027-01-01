package com.spacecuriosity.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.spacecuriosity.app.data.BoosterInfo
import com.spacecuriosity.app.data.LaunchClock
import com.spacecuriosity.app.data.LaunchCounts
import com.spacecuriosity.app.data.LaunchDetail
import com.spacecuriosity.app.data.LaunchDetailParser
import com.spacecuriosity.app.data.LaunchDetailStore
import com.spacecuriosity.app.data.LaunchLibrary
import com.spacecuriosity.app.data.LaunchFormat
import com.spacecuriosity.app.data.LaunchMoment
import com.spacecuriosity.app.data.LaunchOutcome
import com.spacecuriosity.app.data.LaunchReason
import com.spacecuriosity.app.data.LaunchReasons
import com.spacecuriosity.app.data.LaunchRepository
import com.spacecuriosity.app.data.MissionInfo
import com.spacecuriosity.app.data.PadInfo
import com.spacecuriosity.app.data.PastLaunch
import com.spacecuriosity.app.data.ProviderInfo
import com.spacecuriosity.app.data.RocketInfo
import com.spacecuriosity.app.data.SpacecraftInfo
import com.spacecuriosity.app.data.TimePrecision
import com.spacecuriosity.app.data.LaunchDates
import com.spacecuriosity.app.data.UpcomingLaunch
import com.spacecuriosity.app.data.VideoLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the screen knows about one launch: the list entry and, when the AWS feed has it, the full record. */
private data class LaunchScreenData(
    val basic: UpcomingLaunch?,
    val detail: LaunchDetail?,
    /** True when [detail] is the phone's saved copy rather than today's feed. */
    val savedCopy: Boolean,
    val fetchedAtMillis: Long?,
    /** The archive entry when the page was opened from the Past tab. */
    val past: PastLaunch? = null,
    /** The launch's page on SpaceCuriosity, from the launch library. */
    val libraryArticleUrl: String? = null,
    /** True when [detail] came from the AWS launch library rather than the live feed. */
    val fromLibrary: Boolean = false
)

internal const val NO_REASON = "Our launch data does not give a reason for this failure."

/**
 * Native launch page. Everything shown comes from the launch feed the app already downloads
 * (AWS first, the WordPress file as backup); this screen makes no Launch Library requests.
 */
@Composable
fun LaunchDetailScreen(
    launchId: String,
    fallbackUrl: String?,
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    past: PastLaunch? = null,
    onOpenAgency: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var data by remember(launchId) { mutableStateOf<LaunchScreenData?>(null) }
    LaunchedEffect(launchId) {
        val app = context.applicationContext
        // What the phone already has shows at once; the refresh below replaces it when it arrives, and
        // costs nothing when the feed in memory is recent.
        withContext(Dispatchers.IO) { loadSavedLaunch(app, launchId) }?.let { data = it.copy(past = past) }
        data = withContext(Dispatchers.IO) { loadLaunch(app, launchId, isPast = past != null) }.copy(past = past)
    }
    val clock = rememberClock()

    val loaded = data
    val title = loaded?.detail?.name ?: loaded?.basic?.title ?: loaded?.past?.name
    val articleUrl = loaded?.basic?.url ?: fallbackUrl ?: loaded?.past?.detailUrl ?: loaded?.libraryArticleUrl
        ?: LaunchRepository.missionDetailUrl(launchId, "")

    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack)
            Spacer(Modifier.weight(1f))
            if (title != null) {
                RoundIconButton(Icons.Outlined.Share, "Share launch", square = true) {
                    shareLaunch(context, title, articleUrl)
                }
            }
        }

        when {
            loaded == null -> Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SpacePalette.Accent)
            }
            loaded.basic == null && loaded.detail == null && loaded.past == null -> MissingLaunch(articleUrl, openPage)
            else -> LaunchContent(loaded, articleUrl, clock, openPage, onOpenAgency)
        }
    }
}

/** The launch from the feed in memory or saved on the phone, or its saved record, with no network request. */
private suspend fun loadSavedLaunch(context: Context, id: String): LaunchScreenData? {
    val snapshot = LaunchRepository.peek() ?: LaunchRepository.saved()
    val basic = snapshot?.launches?.firstOrNull { it.id == id }
    val live = snapshot?.detailJson?.get(id)
    val json = live ?: LaunchDetailStore.load(context, id)
    val detail = json?.let { runCatching { LaunchDetailParser.parse(JSONObject(it)) }.getOrNull() }
    if (basic == null && detail == null) return null
    return LaunchScreenData(
        basic, detail,
        savedCopy = live == null && detail != null,
        fetchedAtMillis = if (live != null) snapshot?.fetchedAtMillis else null
    )
}

private suspend fun loadLaunch(context: Context, id: String, isPast: Boolean): LaunchScreenData {
    // A launch opened from the Past tab is never in the upcoming feed, so it goes straight to the library.
    val snapshot = if (isPast) null else LaunchRepository.latest().getOrNull()
    val basic = snapshot?.launches?.firstOrNull { it.id == id }
    val live = snapshot?.detailJson?.get(id)
    // Not in the next 100: the AWS launch library has every launch, past and upcoming.
    val library = if (live == null) LaunchLibrary.launch(id) else null
    val fresh = live ?: library?.first?.let { LaunchDetailParser.slim(it).toString() }
    if (fresh != null) LaunchDetailStore.save(context, id, fresh)
    val json = fresh ?: LaunchDetailStore.load(context, id)
    val detail = json?.let { runCatching { LaunchDetailParser.parse(JSONObject(it)) }.getOrNull() }
    return LaunchScreenData(
        basic, detail,
        savedCopy = fresh == null && detail != null,
        fetchedAtMillis = if (live != null) snapshot?.fetchedAtMillis else null,
        libraryArticleUrl = library?.second,
        fromLibrary = library != null
    )
}

@Composable
private fun MissingLaunch(articleUrl: String, openPage: (SitePage) -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("This launch isn't in the schedule right now", color = SpacePalette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "It may have already flown or been removed. Its page on SpaceCuriosity has the latest details.",
                color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp
            )
        }
        ArticleButton { openPage(launchSitePage("Launch details", articleUrl)) }
    }
}

@Composable
private fun LaunchContent(
    data: LaunchScreenData,
    articleUrl: String,
    clock: LongState,
    openPage: (SitePage) -> Unit,
    onOpenAgency: ((String) -> Unit)?
) {
    val context = LocalContext.current
    val basic = data.basic
    val past = data.past
    // Opened from the Past tab with nothing in the feed or saved on the phone: build the page from the archive entry.
    val archived = data.detail == null && basic == null && past != null
    val detail = data.detail ?: past?.let { pastAsDetail(it) }
    // Today's feed decides the time and status; a saved copy only fills in the other sections.
    // For a launch that has flown, the archive's result beats an older saved copy.
    val clockFromDetail = detail != null && (!data.savedCopy || basic == null)
    val clockFromPast = past != null && basic == null && (archived || data.savedCopy)
    val fullTitle = detail?.name ?: basic?.title ?: past?.name.orEmpty()
    val titleParts = fullTitle.split(" | ", limit = 2)
    val rocketName = detail?.rocketName ?: titleParts[0].trim()
    val missionName = detail?.missionName ?: titleParts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    val statusName = when {
        clockFromPast -> past!!.status.ifBlank { "Launched" }
        clockFromDetail -> detail!!.statusName
        else -> prettyStatus(basic?.status.orEmpty())
    }
    val statusAbbrev = when {
        clockFromPast -> past!!.outcome
        clockFromDetail -> detail!!.statusAbbrev
        else -> ""
    }
    val netMillis = when {
        clockFromPast -> past!!.launchAtMillis
        clockFromDetail -> detail!!.netMillis
        else -> basic?.launchAtMillis
    }
    val precision = when {
        clockFromPast -> if (past!!.precise) TimePrecision.EXACT else TimePrecision.DAY
        clockFromDetail -> detail!!.precision
        basic?.precise == true -> TimePrecision.EXACT
        LaunchDates.isPlaceholder(basic?.precision) -> TimePrecision.COARSE
        else -> TimePrecision.DAY
    }
    val momentAt: (Long) -> LaunchMoment = { now ->
        if (clockFromPast && LaunchClock.outcomeOf(statusName, statusAbbrev) == null) LaunchMoment.Flown
        else LaunchClock.moment(statusName, statusAbbrev, precision, netMillis, now)
    }
    // Only the countdown card reads the clock each second; the rest of the page needs just the stage of the launch.
    val stage by remember(statusName, statusAbbrev, precision, netMillis, clockFromPast) {
        derivedStateOf {
            when (momentAt(clock.longValue)) {
                is LaunchMoment.InFlight -> "live"
                is LaunchMoment.Result, LaunchMoment.Flown -> "flown"
                else -> "ahead"
            }
        }
    }
    val outcome = LaunchClock.outcomeOf(statusName, statusAbbrev)
    val failed = outcome == LaunchOutcome.FAILURE || outcome == LaunchOutcome.PARTIAL
    val launchId = detail?.id ?: basic?.id ?: past?.id
    // The same rule as the launch page on the website: the reason, or a line saying that there is none.
    val reason by produceState<LaunchReason?>(null, launchId, failed) {
        if (failed && launchId != null) {
            val all = withContext(Dispatchers.IO) { LaunchReasons.load(context.applicationContext) }
            value = all?.let { it[launchId] ?: LaunchReason(NO_REASON, null, null, null) }
        }
    }
    val video = detail?.videos?.firstOrNull()
        ?: past?.webcastUrl?.takeIf { it.startsWith("https://") }?.let { VideoLink(it, null, null, false, 0) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item(key = "header") {
            Header(
                providerLabel = detail?.provider?.label,
                rocketName = rocketName,
                missionName = missionName,
                statusName = statusName,
                statusAbbrev = statusAbbrev,
                location = detail?.pad?.location?.substringBefore(",")?.trim()?.takeIf { it.isNotEmpty() },
                onProviderClick = detail?.provider?.let { provider -> onOpenAgency?.let { open -> { open(provider.key) } } }
            )
        }
        item(key = "clock") {
            CountdownCard(
                momentAt = momentAt,
                clock = clock,
                netMillis = netMillis,
                precision = precision,
                precisionName = if (clockFromDetail && !clockFromPast) detail?.precisionName else basic?.precision,
                windowStart = if (clockFromDetail && !clockFromPast) detail?.windowStartMillis else null,
                windowEnd = if (clockFromDetail && !clockFromPast) detail?.windowEndMillis else null,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)
            )
        }
        reason?.let {
            item(key = "reason") { FailureCard(it, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
        }
        detail?.mission?.let { mission ->
            item(key = "mission") { MissionCard(mission, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
        }
        item(key = "actions") {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArticleButton { openPage(launchSitePage(fullTitle.ifBlank { "Launch details" }, articleUrl)) }
                if (video != null) {
                    val live = video.live || detail?.webcastLive == true || stage == "live"
                    val flown = stage == "flown"
                    TonalActionButton(
                        text = when {
                            flown -> "Watch footage"
                            live -> "Watch live"
                            else -> "Watch the launch"
                        },
                        icon = Icons.Outlined.PlayArrow
                    ) { openExternal(context, video.url) }
                }
            }
        }
        detail?.rocket?.let { rocket ->
            item(key = "rocket-title") { DetailSectionTitle("Rocket") }
            item(key = "rocket") { RocketCard(rocket, Modifier.padding(horizontal = 16.dp)) }
        }
        if (detail != null && detail.boosters.isNotEmpty()) {
            item(key = "boosters-title") { DetailSectionTitle(if (detail.boosters.size > 1) "Boosters" else "Booster") }
            detail.boosters.forEachIndexed { index, booster ->
                item(key = "booster-$index") {
                    BoosterRow(booster, groupShape(index, detail.boosters.size), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp))
                }
            }
        }
        if (detail != null && detail.spacecraft.isNotEmpty()) {
            item(key = "craft-title") {
                DetailSectionTitle(if (detail.spacecraft.any { it.crew.isNotEmpty() }) "Spacecraft and crew" else "Spacecraft")
            }
            detail.spacecraft.forEachIndexed { index, craft ->
                item(key = "craft-$index") { SpacecraftCard(craft, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) }
            }
        }
        detail?.provider?.let { provider ->
            item(key = "provider") {
                ProviderCard(
                    provider,
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    onClick = onOpenAgency?.let { open -> { open(provider.key) } }
                )
            }
        }
        detail?.pad?.let { pad ->
            item(key = "site-title") { DetailSectionTitle("Launch site") }
            item(key = "site") { LaunchSiteCard(pad, Modifier.padding(horizontal = 16.dp)) }
        }
        if (detail != null && !detail.counts.isEmpty) {
            item(key = "numbers-title") { DetailSectionTitle("By the numbers") }
            item(key = "numbers") {
                NumbersList(detail.counts, detail.provider, netMillis, Modifier.padding(horizontal = 16.dp))
            }
        }
        item(key = "footer") {
            Text(
                footerText(data, archived),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                color = SpacePalette.Muted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun Header(
    providerLabel: String?,
    rocketName: String,
    missionName: String?,
    statusName: String,
    statusAbbrev: String,
    location: String?,
    onProviderClick: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
        if (providerLabel != null) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).background(SpacePalette.Raised)
                    .then(if (onProviderClick != null) Modifier.clickable(onClick = onProviderClick) else Modifier)
                    .padding(start = 12.dp, end = if (onProviderClick != null) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    providerLabel,
                    color = SpacePalette.OnSecondaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (onProviderClick != null) {
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SpacePalette.OnSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (missionName != null) {
            Text(rocketName, color = SpacePalette.Secondary, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            missionName ?: rocketName,
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp
        )
        Row(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(statusName, statusTone(statusName, statusAbbrev))
            if (location != null) {
                Row(
                    Modifier.weight(1f, fill = false).clip(RoundedCornerShape(8.dp))
                        .border(1.dp, SpacePalette.Outline, RoundedCornerShape(8.dp))
                        .padding(start = 6.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = SpacePalette.Secondary, modifier = Modifier.size(14.dp))
                    Text(location, color = SpacePalette.Secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CountdownCard(
    momentAt: (Long) -> LaunchMoment,
    clock: LongState,
    netMillis: Long?,
    precision: TimePrecision,
    precisionName: String?,
    windowStart: Long?,
    windowEnd: Long?,
    modifier: Modifier = Modifier
) {
    var useUtc by rememberSaveable { mutableStateOf(false) }
    val zone: ZoneId = if (useUtc) ZoneOffset.UTC else ZoneId.systemDefault()
    val timed = precision == TimePrecision.EXACT || precision == TimePrecision.HOUR
    val nowMillis = clock.longValue
    val moment = momentAt(nowMillis)

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            when (moment) {
                is LaunchMoment.Countdown, is LaunchMoment.Approximate -> "Liftoff in"
                is LaunchMoment.DateOnly -> "Liftoff"
                is LaunchMoment.InFlight -> "In flight"
                is LaunchMoment.AwaitingResult -> "Since scheduled liftoff"
                is LaunchMoment.Result, LaunchMoment.Flown -> "Result"
                LaunchMoment.OnHold -> "On hold"
            },
            color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
        when (moment) {
            is LaunchMoment.Countdown -> ClockTiles(moment.remainingMillis)
            is LaunchMoment.Approximate -> BigLine(LaunchClock.approximateLabel(moment.remainingMillis), accent = true)
            is LaunchMoment.DateOnly -> BigLine(if (precision == TimePrecision.COARSE) "Date not set" else "Time not confirmed")
            is LaunchMoment.InFlight -> ClockTiles(moment.elapsedMillis, prefix = "T+")
            is LaunchMoment.AwaitingResult -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClockTiles(moment.elapsedMillis, prefix = "T+")
                Text("Waiting for the result", color = SpacePalette.Secondary, fontSize = 13.sp)
            }
            is LaunchMoment.Result -> BigLine(
                when (moment.outcome) {
                    LaunchOutcome.SUCCESS -> "Launch successful"
                    LaunchOutcome.PARTIAL -> "Partial failure"
                    LaunchOutcome.FAILURE -> "Launch failed"
                }
            )
            LaunchMoment.OnHold -> BigLine("Countdown paused")
            LaunchMoment.Flown -> BigLine("Result not reported")
        }

        if (netMillis != null) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(SpacePalette.OutlineVariant))
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when (moment) {
                            is LaunchMoment.Result, is LaunchMoment.InFlight, LaunchMoment.Flown -> "Lifted off"
                            LaunchMoment.OnHold -> "Was set for"
                            else -> when {
                                timed -> "Liftoff time"
                                precision == TimePrecision.COARSE -> "Planned for"
                                else -> "No earlier than"
                            }
                        },
                        color = SpacePalette.Secondary, fontSize = 13.sp
                    )
                    Text(
                        when (precision) {
                            TimePrecision.EXACT -> formatAt(netMillis, zone, "h:mm a")
                            TimePrecision.HOUR -> "Around " + formatAt(netMillis, zone, "h:mm a")
                            // Launch Library's days are UTC days, so the phone's time zone must not move them.
                            TimePrecision.DAY -> formatAt(netMillis, ZoneOffset.UTC, "EEE, MMM d")
                            TimePrecision.COARSE -> LaunchDates.label(netMillis, precisionName ?: "month", nowMillis)
                        },
                        color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold
                    )
                    if (timed) {
                        Text(formatAt(netMillis, zone, "EEEE, MMMM d, yyyy"), color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
                if (timed) {
                    ZoneToggle(useUtc, netMillis) { useUtc = it }
                }
            }
            val showWindow = timed && windowStart != null && windowEnd != null &&
                (moment is LaunchMoment.Countdown || moment is LaunchMoment.Approximate || moment is LaunchMoment.DateOnly || moment == LaunchMoment.OnHold)
            if (showWindow) {
                LaunchWindow(windowStart!!, windowEnd!!, netMillis, zone)
            }
        }
    }
}

@Composable
private fun BigLine(text: String, accent: Boolean = false) {
    Text(
        text,
        color = if (accent) SpacePalette.Accent else SpacePalette.Text,
        fontFamily = DisplayFont,
        fontSize = if (accent) 40.sp else 28.sp,
        lineHeight = if (accent) 46.sp else 34.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ClockTiles(millis: Long, prefix: String? = null) {
    val parts = LaunchClock.parts(millis)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prefix != null) {
            Text(prefix, color = SpacePalette.Secondary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEachIndexed { index, (value, unit) ->
                val shape = when {
                    parts.size == 1 -> RoundedCornerShape(20.dp)
                    index == 0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                    index == parts.lastIndex -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                    else -> RoundedCornerShape(6.dp)
                }
                Column(
                    Modifier.weight(1f).clip(shape).background(SpacePalette.Highest).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        String.format(Locale.US, "%02d", value),
                        color = SpacePalette.Accent,
                        fontFamily = DisplayFont,
                        fontSize = if (parts.size > 3) 40.sp else 48.sp,
                        lineHeight = if (parts.size > 3) 46.sp else 54.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumbers
                    )
                    Text(unit, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun ZoneToggle(useUtc: Boolean, atMillis: Long, onChange: (Boolean) -> Unit) {
    val local = formatAt(atMillis, ZoneId.systemDefault(), "zzz")
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(local to false, "UTC" to true).forEachIndexed { index, (label, utc) ->
            val selected = useUtc == utc
            val shape = if (index == 0) {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            } else {
                RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp)
            }
            Box(
                Modifier.height(36.dp).widthIn(min = 52.dp).clip(shape)
                    .background(if (selected) SpacePalette.Accent else SpacePalette.Highest)
                    .clickable { onChange(utc) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (selected) SpacePalette.OnAccent else SpacePalette.Secondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LaunchWindow(start: Long, end: Long, net: Long, zone: ZoneId) {
    if (end <= start) {
        Text("Instantaneous launch window", color = SpacePalette.Secondary, fontSize = 13.sp)
        return
    }
    val minutes = (end - start) / 60_000L
    val fraction = ((net - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text("Launch window", Modifier.weight(1f), color = SpacePalette.Secondary, fontSize = 13.sp)
            Text(if (minutes >= 120) "${minutes / 60} h" else "$minutes min", color = SpacePalette.Secondary, fontSize = 13.sp)
        }
        val track = SpacePalette.High
        val ends = SpacePalette.Muted
        val marker = SpacePalette.Accent
        val ring = SpacePalette.Raised
        Canvas(Modifier.fillMaxWidth().height(18.dp).padding(top = 2.dp)) {
            val mid = size.height / 2f
            drawLine(track, Offset(0f, mid), Offset(size.width, mid), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(ends, radius = 4.dp.toPx(), center = Offset(4.dp.toPx(), mid))
            drawCircle(ends, radius = 4.dp.toPx(), center = Offset(size.width - 4.dp.toPx(), mid))
            val x = (size.width * fraction).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
            drawCircle(ring, radius = 9.dp.toPx(), center = Offset(x, mid))
            drawCircle(marker, radius = 6.dp.toPx(), center = Offset(x, mid))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text("Opens " + formatAt(start, zone, "h:mm a"), Modifier.weight(1f), color = SpacePalette.Secondary, fontSize = 13.sp)
            Text("Closes " + formatAt(end, zone, "h:mm a"), color = SpacePalette.Secondary, fontSize = 13.sp)
        }
    }
}

/** Why the launch failed, with the report it comes from. */
@Composable
internal fun FailureCard(reason: LaunchReason, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("What happened", color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(reason.text, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 24.sp)
        val url = reason.sourceUrl
        if (reason.source != null && url != null) {
            val date = reason.dateMillis?.let { formatAt(it, ZoneOffset.UTC, "MMM d, yyyy") }
            Text(
                listOfNotNull("Source: ${reason.source}", date).joinToString(" · ") + " ↗",
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { openExternal(context, url) }.padding(vertical = 6.dp),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MissionCard(mission: MissionInfo, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Mission", color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            mission.description ?: "Details about this payload haven't been released yet.",
            color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 24.sp
        )
        val tags = listOfNotNull(mission.type, mission.orbit)
        if (tags.isNotEmpty()) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    Text(
                        tag,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .border(1.dp, SpacePalette.Outline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        color = SpacePalette.Secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleButton(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(32.dp)).background(SpacePalette.Accent)
            .clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = SpacePalette.OnAccent)
        Column(Modifier.weight(1f)) {
            Text("View article", color = SpacePalette.OnAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("on spacecuriosity.com", color = SpacePalette.OnAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = SpacePalette.OnAccent, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TonalActionButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(SpacePalette.SecondaryContainer)
            .clickable(onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = SpacePalette.OnSecondaryContainer, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun DetailSectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
        color = SpacePalette.Text,
        fontFamily = DisplayFont,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun RocketCard(rocket: RocketInfo, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumbnail(rocket.imageUrl, Icons.Outlined.RocketLaunch, 88.dp, RoundedCornerShape(20.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (rocket.active == true) {
                    Row(
                        Modifier.clip(RoundedCornerShape(6.dp)).background(SpacePalette.AccentContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(SpacePalette.Accent))
                        Text("Active", color = SpacePalette.OnAccentContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(rocket.name, color = SpacePalette.Text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                rocket.maidenFlight?.take(4)?.takeIf { year -> year.all { it.isDigit() } }?.let { year ->
                    Text("Flying since $year", color = SpacePalette.Secondary, fontSize = 14.sp)
                }
            }
        }

        val record = listOfNotNull(
            rocket.totalLaunches?.let { it to "launches" },
            rocket.successfulLaunches?.let { it to "successful" },
            rocket.consecutiveSuccesses?.let { it to "in a row" }
        )
        if (record.isNotEmpty() && (rocket.totalLaunches ?: 0) > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                record.forEach { (value, label) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(SpacePalette.Highest)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            String.format(Locale.US, "%,d", value),
                            color = SpacePalette.Accent, fontFamily = DisplayFont, fontSize = 26.sp, lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold, style = TabularNumbers
                        )
                        Text(label, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
        }

        val specs = listOfNotNull(
            rocket.lengthMeters?.let { "Height" to "${LaunchFormat.number(it)} m" },
            rocket.diameterMeters?.let { "Diameter" to "${LaunchFormat.number(it)} m" },
            rocket.launchMassTonnes?.let { "Liftoff mass" to "${LaunchFormat.number(it)} t" },
            rocket.thrustKiloNewtons?.let { "Liftoff thrust" to "${LaunchFormat.number(it)} kN" },
            rocket.leoCapacityKg?.let { "To low Earth orbit" to "${LaunchFormat.number(it)} kg" },
            rocket.gtoCapacityKg?.let { "To GTO" to "${LaunchFormat.number(it)} kg" },
            rocket.stages?.takeIf { it > 0 }?.let { "Stages" to it.toString() },
            rocket.maidenFlight?.let { "First flight" to prettyDate(it) }
        )
        if (specs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                specs.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { (label, value) ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(SpacePalette.Surface)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(label, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(value, color = SpacePalette.Text, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BoosterRow(booster: BoosterInfo, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier = Modifier) {
    val facts = listOfNotNull(
        booster.flightNumber?.let { "Flight ${it}" },
        when (booster.reused) {
            true -> "Flown before"
            false -> "First flight"
            null -> null
        },
        booster.type?.takeIf { booster.serial == null }
    )
    val landing = when {
        booster.landingAttempt == false -> "No landing attempt"
        booster.landingSuccess == true -> "Landed" + (booster.landingLocation?.let { " on $it" } ?: "")
        booster.landingSuccess == false -> "Landing failed" + (booster.landingLocation?.let { " · $it" } ?: "")
        booster.landingAttempt == true -> "Landing planned" + (booster.landingLocation?.let { " on $it" } ?: "")
        else -> null
    }
    Column(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Raised).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(booster.serial ?: "Booster", color = SpacePalette.Text, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
        if (facts.isNotEmpty()) {
            Text(facts.joinToString(" · "), color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        if (landing != null) {
            Text(landing, color = SpacePalette.Text, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun SpacecraftCard(craft: SpacecraftInfo, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(craft.name ?: "Spacecraft", color = SpacePalette.Text, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
            craft.destination?.let { Text("To $it", color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp) }
        }
        if (craft.crew.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                craft.crew.forEachIndexed { index, member ->
                    Row(
                        Modifier.fillMaxWidth().clip(groupShape(index, craft.crew.size)).background(SpacePalette.Surface)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(member.name, Modifier.weight(1f), color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        member.role?.let {
                            Text(it, Modifier.padding(start = 12.dp), color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderCard(provider: ProviderInfo, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val subline = listOfNotNull(
        provider.type,
        provider.countries,
        provider.foundingYear?.takeIf { it > 0 }?.let { "Founded $it" }
    ).joinToString(" · ")
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(provider.logoUrl, Icons.Outlined.Business, 48.dp, RoundedCornerShape(16.dp), fit = true)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Launch provider", color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp)
            Text(provider.name, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            if (subline.isNotEmpty()) {
                Text(subline, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (onClick != null) ChevronIcon()
    }
}

@Composable
private fun LaunchSiteCard(pad: PadInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mapsUri = when {
        pad.latitude != null && pad.longitude != null ->
            "geo:${pad.latitude},${pad.longitude}?q=${pad.latitude},${pad.longitude}(${Uri.encode(pad.name)})"
        pad.mapUrl != null -> pad.mapUrl
        else -> null
    }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised)) {
        if (pad.mapImageUrl != null) {
            AsyncImage(
                model = pad.mapImageUrl,
                contentDescription = "Map of ${pad.name}",
                modifier = Modifier.fillMaxWidth().height(168.dp).background(SpacePalette.Surface),
                contentScale = ContentScale.Crop
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(pad.name, color = SpacePalette.Text, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
            pad.location?.let { Text(it, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp) }
            if (mapsUri != null || pad.wikiUrl != null) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mapsUri != null) SmallTonalButton("Open in Maps", Icons.Outlined.Map) { openExternal(context, mapsUri) }
                    pad.wikiUrl?.let { url -> SmallTonalButton("Wikipedia", Icons.Outlined.Public) { openExternal(context, url) } }
                }
            }
        }
    }
}

@Composable
internal fun SmallTonalButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(SpacePalette.SecondaryContainer)
            .clickable(onClick = onClick).padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(18.dp))
        Text(text, color = SpacePalette.OnSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun NumbersList(counts: LaunchCounts, provider: ProviderInfo?, netMillis: Long?, modifier: Modifier = Modifier) {
    val year = netMillis?.let { formatAt(it, ZoneId.systemDefault(), "yyyy") }
    val providerName = provider?.label
    val rows = listOfNotNull(
        counts.orbitalThisYear?.takeIf { it > 0 && year != null }?.let {
            LaunchFormat.ordinal(it) to "orbital launch attempt of $year"
        },
        counts.providerThisYear?.takeIf { it > 0 && year != null && providerName != null }?.let {
            LaunchFormat.ordinal(it) to "$providerName launch of $year"
        },
        counts.padAllTime?.takeIf { it > 0 }?.let { LaunchFormat.ordinal(it) to "launch from this pad" }
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { index, (value, label) ->
            Row(
                Modifier.fillMaxWidth().clip(groupShape(index, rows.size)).background(SpacePalette.Raised)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    value,
                    modifier = Modifier.widthIn(min = 96.dp),
                    color = SpacePalette.Accent, fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold, style = TabularNumbers
                )
                Text(label, Modifier.padding(start = 16.dp), color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
internal fun Thumbnail(url: String?, fallback: ImageVector, size: Dp, shape: androidx.compose.ui.graphics.Shape, fit: Boolean = false, alignTop: Boolean = false) {
    Box(
        // a fitted logo sits on white, since provider logos are made for light backgrounds
        Modifier.size(size).clip(shape).background(
            when {
                fit && url != null -> androidx.compose.ui.graphics.Color.White
                fit -> SpacePalette.Highest
                else -> SpacePalette.AccentContainer
            }
        ),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.size(size).padding(if (fit) 6.dp else 0.dp),
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                // portraits keep the face when cropped
                alignment = if (alignTop) Alignment.TopCenter else Alignment.Center
            )
        } else {
            Icon(fallback, contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(size / 2))
        }
    }
}

internal fun statusTone(statusName: String, statusAbbrev: String): ChipTone {
    LaunchClock.outcomeOf(statusName, statusAbbrev)?.let { outcome ->
        return if (outcome == LaunchOutcome.SUCCESS) ChipTone.Go else ChipTone.Failure
    }
    val status = "$statusName $statusAbbrev".lowercase(Locale.US)
    return when {
        status.contains("in flight") -> ChipTone.Go
        status.contains("go for") || statusAbbrev.equals("go", true) || status.trim() == "go" -> ChipTone.Go
        else -> ChipTone.Pending
    }
}

/** WordPress backup statuses arrive as keys such as "go-for-launch". */
private fun prettyStatus(raw: String): String {
    val words = raw.replace('-', ' ').replace('_', ' ').trim()
    if (words.isEmpty() || words.equals("unknown", true)) return "Scheduled"
    return words.replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

internal fun formatAt(millis: Long, zone: ZoneId, pattern: String): String =
    DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).withZone(zone).format(Instant.ofEpochMilli(millis))

private fun prettyDate(isoDate: String): String = prettyArticleDate(isoDate)

private fun footerText(data: LaunchScreenData, archived: Boolean): String {
    val source = "Data: The Space Devs Launch Library 2, through SpaceCuriosity"
    val fetched = data.fetchedAtMillis
    return when {
        archived -> "$source · from the launch archive"
        data.fromLibrary -> "$source · from the SpaceCuriosity launch library"
        data.savedCopy -> "$source · saved copy on this phone"
        fetched != null -> "$source · updated ${formatAt(fetched, ZoneId.systemDefault(), "h:mm a")}"
        else -> source
    }
}

/** The archive's basics in the shape of a full record; sections it can't fill stay hidden. */
private fun pastAsDetail(past: PastLaunch): LaunchDetail {
    val parts = past.name.split(" | ", limit = 2)
    val rocketName = past.rocket.trim().ifEmpty { parts[0].trim() }
    return LaunchDetail(
        id = past.id,
        name = past.name,
        rocketName = rocketName,
        missionName = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
        statusName = past.status.ifBlank { "Launched" },
        statusAbbrev = past.outcome,
        netMillis = past.launchAtMillis,
        precision = if (past.precise) TimePrecision.EXACT else TimePrecision.DAY,
        windowStartMillis = null,
        windowEndMillis = null,
        webcastLive = false,
        imageUrl = past.imageUrl,
        mission = past.description.trim().takeIf { it.isNotEmpty() }?.let { MissionInfo(null, null, it, null) },
        provider = past.provider.trim().takeIf { it.isNotEmpty() }?.let { ProviderInfo(it, null, null, null, null, null) },
        rocket = rocketName.takeIf { it.isNotEmpty() }?.let {
            RocketInfo(
                name = it, imageUrl = past.imageUrl, active = null, maidenFlight = null,
                totalLaunches = null, successfulLaunches = null, consecutiveSuccesses = null,
                lengthMeters = null, diameterMeters = null, launchMassTonnes = null, thrustKiloNewtons = null,
                leoCapacityKg = null, gtoCapacityKg = null, stages = null
            )
        },
        boosters = emptyList(),
        spacecraft = emptyList(),
        pad = past.pad.trim().takeIf { it.isNotEmpty() }?.let {
            PadInfo(it, past.location.trim().ifEmpty { null }, null, null, null, null, null, null)
        },
        counts = LaunchCounts(),
        videos = past.webcastUrl?.takeIf { it.startsWith("https://") }?.let { listOf(VideoLink(it, null, null, false, 0)) }.orEmpty(),
        lastUpdatedMillis = null
    )
}

private fun launchSitePage(title: String, url: String): SitePage {
    val uri = Uri.parse(url)
    val path = uri.encodedPath?.takeIf { it.startsWith("/") } ?: "/launch-schedule/"
    val query = uri.encodedQuery?.let { "?$it" }.orEmpty()
    return SitePage(title, path + query, "Launches")
}

internal fun shareLaunch(context: Context, title: String, url: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        context.startActivity(Intent.createChooser(send, "Share launch").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

internal fun openExternal(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
