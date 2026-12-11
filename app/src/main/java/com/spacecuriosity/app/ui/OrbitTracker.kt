package com.spacecuriosity.app.ui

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.data.OrbitElements
import com.spacecuriosity.app.data.OrbitRepository
import com.spacecuriosity.app.data.StationElements
import com.spacecuriosity.app.orbit.Sgp4
import com.spacecuriosity.app.orbit.WorldGrid
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DOT_STEP_DEG = 3.0
private val MapBackground = Color(0xFF0A0A0A)
private val SeaDay = Color(0xFF2A2A2A)
private val SeaNight = Color(0xFF171717)
private val LandDay = Color(0xFF9A9A9A)
private val LandNight = Color(0xFF4A4A4A)
// The website tracker's station colours: ISS teal, Tiangong violet.
internal val IssColor = Color(0xFF40D6C4)
internal val TiangongColor = Color(0xFFB69AFF)

private fun stationColor(key: String): Color = if (key == "tiangong") TiangongColor else IssColor

private val STATION_NAMES = mapOf("iss" to "ISS", "tiangong" to "Tiangong")
private val STATION_FULL_NAMES = mapOf("iss" to "International Space Station", "tiangong" to "Tiangong space station")

/** Where a station is at one moment. */
internal data class StationFix(
    val key: String,
    val latitude: Double,
    val longitude: Double,
    val heightKm: Double,
    val speedKmh: Double
)

internal fun stationFix(station: StationElements, millis: Long): StationFix? {
    val satellite = runCatching { station.satellite }.getOrNull() ?: return null
    val state = Sgp4.propagate(satellite, millis) ?: return null
    val geo = Sgp4.geodetic(state, millis)
    return StationFix(station.key, geo.latitudeDeg, geo.longitudeDeg, geo.heightKm, state.speedKmh())
}

/** One point a minute from [fromMinutes] to [toMinutes] around a moment, as latitude/longitude pairs. */
private fun groundTrack(station: StationElements, millis: Long, fromMinutes: Int, toMinutes: Int): List<Pair<Double, Double>> {
    val satellite = runCatching { station.satellite }.getOrNull() ?: return emptyList()
    return (fromMinutes..toMinutes).mapNotNull { minute ->
        val at = millis + minute * 60_000L
        Sgp4.propagate(satellite, at)?.let { state ->
            val geo = Sgp4.geodetic(state, at)
            geo.latitudeDeg to geo.longitudeDeg
        }
    }
}

/** Sun above the horizon at a point, given the subsolar point. */
private fun inDaylight(latitude: Double, longitude: Double, sunLatitude: Double, sunLongitude: Double): Boolean {
    val lat = Math.toRadians(latitude)
    val sunLat = Math.toRadians(sunLatitude)
    val cosZenith = sin(lat) * sin(sunLat) + cos(lat) * cos(sunLat) * cos(Math.toRadians(longitude - sunLongitude))
    return cosZenith >= 0.0
}

/** Shows the saved elements at once, then refreshes them (the repository asks the site at most every 2 hours). */
@Composable
internal fun rememberOrbitElements(): OrbitElements? {
    var elements by remember { mutableStateOf(OrbitRepository.peek()) }
    LaunchedEffect(Unit) {
        if (elements == null) OrbitRepository.saved()?.let { elements = it }
        while (true) {
            OrbitRepository.latest().getOrNull()?.let { elements = it }
            delay(30 * 60_000L)
        }
    }
    return elements
}

@Composable
private fun rememberWorldGridReady(): Boolean {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(WorldGrid.isLoaded) }
    LaunchedEffect(Unit) {
        WorldGrid.ensureLoaded(context)
        ready = WorldGrid.isLoaded
    }
    return ready
}

/** The current time, ticking on each whole second. */
@Composable
private fun rememberSecondClock(): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

private class MapDot(val latitude: Double, val longitude: Double, val land: Boolean)

private fun mapDots(): List<MapDot> {
    val dots = ArrayList<MapDot>()
    var lat = 90.0 - DOT_STEP_DEG / 2
    while (lat > -90.0) {
        var lon = -180.0 + DOT_STEP_DEG / 2
        while (lon < 180.0) {
            dots += MapDot(lat, lon, WorldGrid.isLand(lat, lon))
            lon += DOT_STEP_DEG
        }
        lat -= DOT_STEP_DEG
    }
    return dots
}

/** Dotted world, land brighter than sea, the night side dimmed. Redrawn only when the minute changes. */
@Composable
private fun MapDots(gridReady: Boolean, sunLatitude: Double, sunLongitude: Double, modifier: Modifier = Modifier) {
    val dots = remember(gridReady) { mapDots() }
    Spacer(
        modifier.drawWithCache {
            val step = size.width / 360f * DOT_STEP_DEG.toFloat()
            val dotSize = (step * 0.42f).coerceIn(1.5f, 6f)
            val seaDay = ArrayList<Offset>()
            val seaNight = ArrayList<Offset>()
            val landDay = ArrayList<Offset>()
            val landNight = ArrayList<Offset>()
            dots.forEach { dot ->
                val point = Offset(
                    ((dot.longitude + 180.0) / 360.0 * size.width).toFloat(),
                    ((90.0 - dot.latitude) / 180.0 * size.height).toFloat()
                )
                val day = inDaylight(dot.latitude, dot.longitude, sunLatitude, sunLongitude)
                when {
                    dot.land && day -> landDay += point
                    dot.land -> landNight += point
                    day -> seaDay += point
                    else -> seaNight += point
                }
            }
            onDrawBehind {
                drawPoints(seaNight, PointMode.Points, SeaNight, strokeWidth = dotSize, cap = StrokeCap.Round)
                drawPoints(seaDay, PointMode.Points, SeaDay, strokeWidth = dotSize, cap = StrokeCap.Round)
                drawPoints(landNight, PointMode.Points, LandNight, strokeWidth = dotSize, cap = StrokeCap.Round)
                drawPoints(landDay, PointMode.Points, LandDay, strokeWidth = dotSize, cap = StrokeCap.Round)
            }
        }
    )
}

/**
 * Live map: every station's position this second and the focused station's ground track, the last
 * 45 minutes solid and the next 95 dashed. Positions are computed on the phone with SGP4.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
internal fun OrbitMap(elements: OrbitElements?, nowMillis: Long, focus: String?, modifier: Modifier = Modifier) {
    val gridReady = rememberWorldGridReady()
    val textMeasurer = rememberTextMeasurer()
    val labels = remember(textMeasurer) {
        STATION_NAMES.mapValues { (key, name) ->
            textMeasurer.measure(
                name.uppercase(Locale.US),
                TextStyle(
                    color = stationColor(key),
                    fontFamily = DisplayFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            )
        }
    }
    val minute = nowMillis / 60_000L
    val sun = remember(minute) { Sgp4.subsolarPoint(minute * 60_000L) }
    // Every station's last 45 minutes and next 95, refreshed once a minute.
    val tracks = remember(elements, minute) {
        elements?.stations?.mapValues { (_, station) -> groundTrack(station, minute * 60_000L, -45, 95) }.orEmpty()
    }
    val fixes = elements?.stations?.values?.mapNotNull { stationFix(it, nowMillis) }.orEmpty()
    val description = if (fixes.isEmpty() || !gridReady) "World map" else "World map with " + fixes.joinToString(" and ") {
        "the ${STATION_NAMES[it.key] ?: it.key} ${WorldGrid.overText(it.latitude, it.longitude).replaceFirstChar { c -> c.lowercaseChar() }}"
    }

    Box(modifier.semantics { contentDescription = description }) {
        MapDots(gridReady, sun[0], sun[1], Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) {
            fun project(latitude: Double, longitude: Double) = Offset(
                ((longitude + 180.0) / 360.0 * size.width).toFloat(),
                ((90.0 - latitude) / 180.0 * size.height).toFloat()
            )
            fun trackPath(points: List<Pair<Double, Double>>): Path {
                val path = Path()
                var previousLon: Double? = null
                points.forEach { (lat, lon) ->
                    val p = project(lat, lon)
                    if (previousLon == null || abs(lon - previousLon!!) > 180.0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    previousLon = lon
                }
                return path
            }
            // Both orbits; with a station picked, the other one is drawn fainter and underneath.
            tracks.keys.sortedBy { it == focus }.forEach { key ->
                val track = tracks[key].orEmpty()
                if (track.size <= 46) return@forEach
                val strong = focus == null || key == focus
                val color = stationColor(key)
                drawPath(
                    trackPath(track.subList(0, 46)),
                    color.copy(alpha = if (strong) 1f else .45f),
                    style = Stroke(width = (if (strong) 1.6 else 1.2).dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    trackPath(track.subList(45, track.size)),
                    color.copy(alpha = if (strong) .6f else .3f),
                    style = Stroke(
                        width = (if (strong) 1.4 else 1.1).dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                    )
                )
            }
            // Other stations first, so the focused one is drawn on top.
            fixes.sortedBy { it.key == focus }.forEach { fix ->
                val center = project(fix.latitude, fix.longitude)
                val color = stationColor(fix.key)
                if (focus == null || fix.key == focus) {
                    drawCircle(color.copy(alpha = .16f), radius = 12.dp.toPx(), center = center)
                    drawCircle(Color.Black, radius = 6.5.dp.toPx(), center = center)
                    drawCircle(color, radius = 5.dp.toPx(), center = center)
                } else {
                    drawCircle(Color.Black, radius = 5.dp.toPx(), center = center)
                    drawCircle(color, radius = 3.5.dp.toPx(), center = center)
                }
            }

            val taken = fixes.map { fix ->
                val c = project(fix.latitude, fix.longitude)
                val r = 11.dp.toPx()
                Rect(c.x - r, c.y - r, c.x + r, c.y + r)
            }.toMutableList()
            val padH = 5.dp.toPx()
            val padV = 2.dp.toPx()
            val gap = 12.dp.toPx()
            val edge = 2.dp.toPx()
            fixes.sortedByDescending { it.key == focus }.forEach { fix ->
                val layout = labels[fix.key] ?: return@forEach
                val c = project(fix.latitude, fix.longitude)
                val w = layout.size.width + 2 * padH
                val h = layout.size.height + 2 * padV
                val candidates = listOf(
                    Offset(c.x + gap, c.y - gap - h / 2), Offset(c.x - gap - w, c.y - gap - h / 2),
                    Offset(c.x + gap, c.y + gap - h / 2), Offset(c.x - gap - w, c.y + gap - h / 2),
                    Offset(c.x + gap, c.y - 2.2f * gap - h / 2), Offset(c.x - gap - w, c.y - 2.2f * gap - h / 2)
                )
                val fits = { o: Offset -> Rect(o, Size(w, h)) }
                val pick = candidates.firstOrNull { o ->
                    val box = fits(o)
                    box.left >= edge && box.right <= size.width - edge && box.top >= edge && box.bottom <= size.height - edge &&
                        taken.none { it.overlaps(box) }
                } ?: Offset(
                    (c.x + gap).coerceAtMost(size.width - w - edge).coerceAtLeast(edge),
                    (c.y - gap - h / 2).coerceIn(edge, (size.height - h - edge).coerceAtLeast(edge))
                )
                taken += fits(pick)
                drawRoundRect(
                    Color.Black.copy(alpha = .72f),
                    topLeft = pick,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawText(layout, topLeft = Offset(pick.x + padH, pick.y + padV))
            }
        }
    }
}

private fun formatNumber(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())

@Composable
private fun LivePill(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(SpacePalette.Accent).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(SpacePalette.OnAccent))
        Text("Live", color = SpacePalette.OnAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Track tab card: the live ISS map, where it is now, its height and speed. Tapping opens the tracker. */
@Composable
internal fun OrbitMapCard(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val elements = rememberOrbitElements()
    val now = rememberSecondClock()
    val gridReady = rememberWorldGridReady()
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(MapBackground).clickable(onClick = onOpen)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LivePill()
            Spacer(Modifier.weight(1f))
            StationKey("iss")
            Spacer(Modifier.width(12.dp))
            StationKey("tiangong")
        }
        OrbitMap(elements, now, null, Modifier.fillMaxWidth().aspectRatio(2f))
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("iss", "tiangong").forEach { key ->
                    StationWhere(key, elements, now, gridReady)
                }
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(SpacePalette.Accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open the live tracker", tint = SpacePalette.OnAccent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Native tracker: switch between the ISS and Tiangong, see where each is, how high and how fast. */
@Composable
internal fun OrbitTrackerScreen(station: String, onBack: () -> Unit, openPage: (SitePage) -> Unit) {
    var focus by rememberSaveable { mutableStateOf(if (station == "tiangong") "tiangong" else "iss") }
    val elements = rememberOrbitElements()
    val now = rememberSecondClock()
    val gridReady = rememberWorldGridReady()
    val stationElements = elements?.stations?.get(focus)
    val fix = stationElements?.let { stationFix(it, now) }
    val satellite = stationElements?.let { runCatching { it.satellite }.getOrNull() }
    val pages = SitePages.all.associateBy { it.path }
    val name = STATION_NAMES[focus] ?: focus

    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack)
            Text(
                "Live stations",
                modifier = Modifier.weight(1f),
                color = SpacePalette.Text,
                fontFamily = DisplayFont,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            RoundIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Open the full tracker on SpaceCuriosity", square = true) {
                openPage(pages.getValue("/orbital-tracker/"))
            }
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "toggle") {
                ConnectedToggle(
                    options = listOf("ISS", "Tiangong"),
                    selectedIndex = if (focus == "iss") 0 else 1,
                    onSelect = { focus = if (it == 0) "iss" else "tiangong" },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                )
            }
            item(key = "map") {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(32.dp)).background(MapBackground)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePill()
                        Spacer(Modifier.weight(1f))
                        Text("Updates every second", color = SpacePalette.Secondary, fontSize = 12.sp)
                    }
                    OrbitMap(elements, now, focus, Modifier.fillMaxWidth().aspectRatio(2f))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendItem("Past orbit") { Box(Modifier.width(18.dp).height(2.dp).background(stationColor(focus))) }
                        LegendItem("Next orbit") {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                repeat(3) { Box(Modifier.width(4.dp).height(2.dp).background(stationColor(focus).copy(alpha = .6f))) }
                            }
                        }
                        LegendItem(if (focus == "iss") "Tiangong orbit" else "ISS orbit") {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(stationColor(if (focus == "iss") "tiangong" else "iss")))
                        }
                    }
                }
            }
            item(key = "where") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(stationColor(focus)))
                        Text(STATION_FULL_NAMES[focus] ?: name, color = SpacePalette.Secondary, fontSize = 13.sp)
                    }
                    Text(
                        when {
                            fix != null && gridReady -> WorldGrid.overText(fix.latitude, fix.longitude)
                            elements == null -> "Loading orbit data…"
                            else -> "Finding the $name…"
                        },
                        color = SpacePalette.Text,
                        fontFamily = DisplayFont,
                        fontSize = 28.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                    if (fix != null) {
                        val sun = Sgp4.subsolarPoint(now)
                        val light = if (inDaylight(fix.latitude, fix.longitude, sun[0], sun[1])) "daylight below" else "night below"
                        Text(
                            String.format(
                                Locale.US, "%.1f° %s · %.1f° %s · %s",
                                abs(fix.latitude), if (fix.latitude >= 0) "N" else "S",
                                abs(fix.longitude), if (fix.longitude >= 0) "E" else "W",
                                light
                            ),
                            modifier = Modifier.padding(top = 4.dp),
                            color = SpacePalette.Secondary,
                            fontSize = 13.sp,
                            style = TabularNumbers
                        )
                    }
                }
            }
            item(key = "stats") {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Speed", fix?.let { formatNumber(it.speedKmh) } ?: "–", "km/h",
                            RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 8.dp), Modifier.weight(1f))
                        StatTile("Altitude", fix?.let { formatNumber(it.heightKm) } ?: "–", "km",
                            RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomEnd = 8.dp, bottomStart = 8.dp), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("One orbit", satellite?.let { String.format(Locale.US, "%.1f", it.periodMinutes) } ?: "–", "minutes",
                            RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 24.dp), Modifier.weight(1f))
                        StatTile("Inclination", satellite?.let { String.format(Locale.US, "%.1f°", it.inclinationDeg) } ?: "–", "to the equator",
                            RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 24.dp, bottomStart = 8.dp), Modifier.weight(1f))
                    }
                }
            }
            item(key = "source") {
                val age = satellite?.let { now - it.epochMillis }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    Text(
                        "Positions are computed on your phone every second with the SGP4 orbit model, from CelesTrak " +
                            "orbital elements cached by SpaceCuriosity" + (age?.let { " (${ageText(it)} old)" } ?: "") + ".",
                        color = SpacePalette.Muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    if (age != null && age > OrbitRepository.STALE_AFTER_MS) {
                        Text(
                            "These elements are more than three days old, so the position may be off.",
                            modifier = Modifier.padding(top = 4.dp),
                            color = SpacePalette.Text,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
            item(key = "links") {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TonalPillButton("Who is in space", Modifier.weight(1f)) { openPage(pages.getValue("/who-is-in-space/")) }
                    OutlinedSoftButton("Stations and crews", Modifier.weight(1f)) {
                        openPage(pages.getValue("/orbital-outposts/").copy(path = "/orbital-outposts/#$focus"))
                    }
                }
            }
        }
    }
}

private fun ageText(millis: Long): String {
    val hours = millis / 3_600_000L
    return when {
        hours < 1 -> "under an hour"
        hours < 48 -> "$hours ${if (hours == 1L) "hour" else "hours"}"
        else -> "${hours / 24} days"
    }
}

/** One station on the Track card: its name, height and speed, then where it is. */
@Composable
private fun StationWhere(key: String, elements: OrbitElements?, now: Long, gridReady: Boolean) {
    val fix = elements?.stations?.get(key)?.let { stationFix(it, now) }
    val name = STATION_NAMES[key] ?: key
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(stationColor(key)))
            Text(
                if (fix != null) "$name · ${formatNumber(fix.heightKm)} km up · ${formatNumber(fix.speedKmh)} km/h" else name,
                color = SpacePalette.Secondary,
                fontSize = 12.sp,
                style = TabularNumbers,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            when {
                fix != null && gridReady -> WorldGrid.overText(fix.latitude, fix.longitude)
                elements == null -> "Loading orbit data…"
                else -> "Finding $name…"
            },
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 19.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StationKey(key: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(stationColor(key)))
        Text(STATION_NAMES[key] ?: key, color = SpacePalette.Secondary, fontSize = 12.sp)
    }
}

@Composable
private fun LegendItem(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatch()
        Text(label, color = SpacePalette.Secondary, fontSize = 12.sp)
    }
}

@Composable
private fun StatTile(label: String, value: String, unit: String, shape: Shape, modifier: Modifier = Modifier) {
    Column(modifier.clip(shape).background(SpacePalette.Raised).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, color = SpacePalette.Secondary, fontSize = 12.sp)
        Text(
            value,
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 24.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumbers,
            maxLines = 1
        )
        Text(unit, color = SpacePalette.Secondary, fontSize = 12.sp)
    }
}
