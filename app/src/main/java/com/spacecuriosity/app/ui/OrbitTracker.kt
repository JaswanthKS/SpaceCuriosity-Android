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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.data.OrbitElements
import com.spacecuriosity.app.data.OrbitRepository
import com.spacecuriosity.app.data.StationElements
import com.spacecuriosity.app.orbit.EarthMap
import com.spacecuriosity.app.orbit.Sgp4
import com.spacecuriosity.app.orbit.WorldGrid
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val MapBackground = Color(0xFF0A0A0A)
private val MapSea = Color(0xFF0A1A2B)
private val MapInk = Color(0xFF061120)
// The website tracker's station colours: ISS blue, Tiangong orange. Both stay clear on the Earth pictures.
internal val IssColor = Color(0xFF5FE3FF)
internal val TiangongColor = Color(0xFFFFB866)

/** Degrees of longitude on screen: the whole world, or a close view that follows a station. */
private const val WORLD_SPAN = 360.0
private const val CLOSE_SPAN = 135.0
private const val MAP_HEIGHT_DEG = EarthMap.TOP - EarthMap.BOTTOM
private const val WORLD_ASPECT = (WORLD_SPAN / MAP_HEIGHT_DEG).toFloat()
private const val CLOSE_ASPECT = (CLOSE_SPAN / MAP_HEIGHT_DEG).toFloat()
private const val EARTH_RADIUS_KM = 6371.0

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

private fun normalLongitude(value: Double): Double = ((value + 540.0) % 360.0 + 360.0) % 360.0 - 180.0

/** Edge of the area where a station is above the horizon, as latitude/longitude pairs. */
private fun visibleArea(fix: StationFix): List<Pair<Double, Double>> {
    val radius = acos(EARTH_RADIUS_KM / (EARTH_RADIUS_KM + fix.heightKm))
    val latitude = Math.toRadians(fix.latitude)
    return (0..360 step 5).map { bearing ->
        val b = Math.toRadians(bearing.toDouble())
        val lat = asin(sin(latitude) * cos(radius) + cos(latitude) * sin(radius) * cos(b))
        val lon = fix.longitude +
            Math.toDegrees(atan2(sin(b) * sin(radius) * cos(latitude), cos(radius) - sin(latitude) * sin(lat)))
        Math.toDegrees(lat) to normalLongitude(lon)
    }
}

/** Two points a minute from [fromMinutes] to [toMinutes] around a moment, as latitude/longitude pairs. */
private fun groundTrack(station: StationElements, millis: Long, fromMinutes: Int, toMinutes: Int): List<Pair<Double, Double>> {
    val satellite = runCatching { station.satellite }.getOrNull() ?: return emptyList()
    return (fromMinutes * 2..toMinutes * 2).mapNotNull { half ->
        val at = millis + half * 30_000L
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

/** The Earth as lit now, rebuilt off the main thread when the minute changes. */
@Composable
private fun rememberEarth(minute: Long): ImageBitmap? {
    val context = LocalContext.current
    var earth by remember { mutableStateOf(EarthMap.peek()) }
    LaunchedEffect(minute) { EarthMap.at(context, minute)?.let { earth = it } }
    return remember(earth) { earth?.asImageBitmap() }
}

/**
 * Live map on NASA's Earth pictures, the same as the website's tracker: day and night as they are now, each station's
 * position this second and its path, the last 45 minutes fading in and the next orbit dotted. With [follow] the map
 * is closer and stays centred on the [focus] station. Positions are computed on the phone with SGP4.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
internal fun OrbitMap(
    elements: OrbitElements?,
    nowMillis: Long,
    focus: String?,
    modifier: Modifier = Modifier,
    follow: Boolean = false
) {
    val gridReady = rememberWorldGridReady()
    val textMeasurer = rememberTextMeasurer()
    val labels = remember(textMeasurer) {
        STATION_NAMES.mapValues { (_, name) ->
            textMeasurer.measure(
                name, TextStyle(color = Color.White, fontFamily = DisplayFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            )
        }
    }
    val aheadLabels = remember(textMeasurer) {
        listOf(30, 60).associateWith {
            textMeasurer.measure(
                "in $it min",
                TextStyle(
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(Color.Black, blurRadius = 8f)
                )
            )
        }
    }
    val minute = nowMillis / 60_000L
    val earth = rememberEarth(minute)
    val sun = remember(minute) { Sgp4.subsolarPoint(minute * 60_000L) }
    // Every station's last 45 minutes and next 95, refreshed once a minute.
    val tracks = remember(elements, minute) {
        elements?.stations?.mapValues { (_, station) -> groundTrack(station, minute * 60_000L, -TRACK_PAST, TRACK_NEXT) }.orEmpty()
    }
    val fixes = elements?.stations?.values?.mapNotNull { stationFix(it, nowMillis) }.orEmpty()
    val areas = fixes.associate { it.key to visibleArea(it) }
    val description = if (fixes.isEmpty() || !gridReady) "World map" else "World map with " + fixes.joinToString(" and ") {
        "the ${STATION_NAMES[it.key] ?: it.key} ${WorldGrid.overText(it.latitude, it.longitude).replaceFirstChar { c -> c.lowercaseChar() }}"
    }
    val span = if (follow) CLOSE_SPAN else WORLD_SPAN
    val middle = if (follow) fixes.firstOrNull { it.key == focus }?.longitude ?: 0.0 else 0.0

    Canvas(modifier.clipToBounds().semantics { contentDescription = description }) {
        val perDegree = size.width / span
        fun x(longitude: Double) = ((normalLongitude(longitude - middle) + span / 2) * perDegree).toFloat()
        fun y(latitude: Double) = ((EarthMap.TOP - latitude) / MAP_HEIGHT_DEG * size.height).toFloat()
        fun pathOf(points: List<Pair<Double, Double>>): Path {
            val path = Path()
            var previous: Double? = null
            points.forEach { (lat, lon) ->
                val offset = normalLongitude(lon - middle)
                val px = ((offset + span / 2) * perDegree).toFloat()
                val py = y(lat)
                val before = previous
                when {
                    before == null -> path.moveTo(px, py)
                    abs(offset - before) > 180.0 -> {
                        // Leaves on one side of the map and comes back on the other.
                        path.lineTo(px + ((if (offset < before) 360.0 else -360.0) * perDegree).toFloat(), py)
                        path.moveTo(px, py)
                    }
                    else -> path.lineTo(px, py)
                }
                previous = offset
            }
            return path
        }
        fun crossesEdge(points: List<Pair<Double, Double>>) = points.zipWithNext().any { (a, b) ->
            abs(normalLongitude(a.second - middle) - normalLongitude(b.second - middle)) > 180.0
        }

        drawRect(MapSea)
        earth?.let { image ->
            val full = (360.0 * perDegree).roundToInt()
            var left = -((((middle - span / 2 + 180.0) % 360.0 + 360.0) % 360.0) * perDegree).roundToInt()
            while (left < size.width) {
                drawImage(image, dstOffset = IntOffset(left, 0), dstSize = IntSize(full, size.height.roundToInt()))
                left += full
            }
        }
        val grid = Color(0xFFB9CCDF).copy(alpha = .13f)
        listOf(60.0, 30.0, 0.0, -30.0).forEach { drawLine(grid, Offset(0f, y(it)), Offset(size.width, y(it)), 1f) }
        (-180 until 180 step 30).forEach { val at = x(it.toDouble()); drawLine(grid, Offset(at, 0f), Offset(at, size.height), 1f) }

        val noon = Offset(x(sun[1]), y(sun[0]))
        val glow = 22.dp.toPx()
        if (noon.x in -glow..size.width + glow) {
            drawCircle(
                Brush.radialGradient(
                    0f to Color(0xF2FFECAA), .22f to Color(0x80FFD678), 1f to Color(0x00FFC85A), center = noon, radius = glow
                ),
                glow, noon
            )
            drawCircle(Color(0xFFFFF3C9), 4.dp.toPx(), noon)
        }

        // With a station picked, the other one is drawn fainter and underneath.
        fixes.sortedBy { it.key == focus }.forEach { fix ->
            val strong = focus == null || fix.key == focus
            val color = stationColor(fix.key)
            val dim = if (strong) 1f else .6f
            areas[fix.key]?.let { area ->
                val edge = pathOf(area)
                if (!crossesEdge(area)) drawPath(edge, color.copy(alpha = if (strong) .16f else .07f))
                drawPath(edge, color.copy(alpha = .7f * dim), style = Stroke(1.dp.toPx()))
            }
            val track = tracks[fix.key].orEmpty()
            val split = TRACK_PAST * 2
            if (track.size == (TRACK_PAST + TRACK_NEXT) * 2 + 1) {
                val next = pathOf(track.subList(split, track.size))
                val width = (if (strong) 2.4f else 1.8f).dp.toPx()
                val dots = PathEffect.dashPathEffect(floatArrayOf(.1f, (if (follow) 7 else 5).dp.toPx()))
                drawPath(next, MapInk.copy(alpha = .7f), style = Stroke(width + 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots))
                drawPath(next, color.copy(alpha = dim), style = Stroke(width, cap = StrokeCap.Round, pathEffect = dots))
                val past = track.subList(0, split + 1)
                if (strong) drawPath(pathOf(past), MapInk.copy(alpha = .5f), style = Stroke(width + 2.dp.toPx()))
                for (from in 0 until split step 6) {
                    drawPath(
                        pathOf(past.subList(from, minOf(from + 7, past.size))),
                        color.copy(alpha = (.1f + .9f * from / split) * dim), style = Stroke(width)
                    )
                }
                if (follow && strong) aheadLabels.forEach { (ahead, layout) ->
                    val (lat, lon) = track[split + ahead * 2]
                    val at = Offset(x(lon), y(lat))
                    if (at.x > layout.size.width / 2f && at.x < size.width - layout.size.width / 2f) {
                        drawCircle(color, 5.dp.toPx(), at)
                        drawCircle(MapInk, 3.dp.toPx(), at)
                        val below = at.y >= size.height / 2
                        drawText(
                            layout,
                            topLeft = Offset(at.x - layout.size.width / 2f, if (below) at.y + 7.dp.toPx() else at.y - 7.dp.toPx() - layout.size.height)
                        )
                    }
                }
            }
        }

        val shown = fixes.sortedBy { it.key == focus }.map { it to Offset(x(it.longitude), y(it.latitude)) }
            .filter { (_, at) -> at.x in 0f..size.width }
        shown.forEach { (fix, at) -> drawStation(at, stationColor(fix.key), if (focus == null || fix.key == focus) 1f else .8f) }

        val taken = shown.map { (_, at) -> Rect(at, 14.dp.toPx()) }.toMutableList()
        val padH = 8.dp.toPx()
        val padV = 3.dp.toPx()
        val gap = 18.dp.toPx()
        val edge = 4.dp.toPx()
        shown.asReversed().forEach { (fix, c) ->
            val layout = labels[fix.key] ?: return@forEach
            val box = Size(layout.size.width + 2 * padH, layout.size.height + 2 * padV)
            val centred = (c.x - box.width / 2).coerceIn(edge, (size.width - box.width - edge).coerceAtLeast(edge))
            val candidates = listOf(
                Offset(centred, c.y - gap - box.height), Offset(centred, c.y + gap),
                Offset(c.x + gap, c.y - box.height / 2), Offset(c.x - gap - box.width, c.y - box.height / 2)
            )
            val pick = candidates.firstOrNull { o ->
                val area = Rect(o, box)
                area.left >= edge && area.right <= size.width - edge && area.top >= edge && area.bottom <= size.height - edge &&
                    taken.none { it.overlaps(area) }
            } ?: Offset(centred, (c.y - gap - box.height).coerceAtLeast(edge))
            taken += Rect(pick, box)
            drawRoundRect(MapInk.copy(alpha = .88f), pick, box, CornerRadius(7.dp.toPx()))
            drawRoundRect(stationColor(fix.key), pick, box, CornerRadius(7.dp.toPx()), style = Stroke(1.dp.toPx()))
            drawText(layout, topLeft = Offset(pick.x + padH, pick.y + padV))
        }
    }
}

private const val TRACK_PAST = 45
private const val TRACK_NEXT = 95

/** A small station: solar panels each side of a truss, in a ring of its colour. */
private fun DrawScope.drawStation(center: Offset, color: Color, scale: Float) {
    val unit = .8f.dp.toPx() * scale
    drawCircle(color, 14f * unit, center)
    drawCircle(MapInk, 12.4f * unit, center)
    fun block(x: Float, y: Float, w: Float, h: Float, fill: Color) =
        drawRect(fill, Offset(center.x + x * unit, center.y + y * unit), Size(w * unit, h * unit))
    listOf(-9.5f, 4.5f).forEach { a ->
        listOf(-6f, 1f).forEach { b ->
            block(a, b, 2.2f, 5f, color)
            block(a + 2.8f, b, 2.2f, 5f, color)
        }
    }
    block(-9f, -1f, 18f, 2f, Color.White)
    block(-2f, -4.5f, 4f, 9f, Color.White)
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
        OrbitMap(elements, now, null, Modifier.fillMaxWidth().aspectRatio(WORLD_ASPECT))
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
    var follow by rememberSaveable { mutableStateOf(true) }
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
                        FilterChipRow(
                            options = listOf("Follow", "Whole world"),
                            selectedIndex = if (follow) 0 else 1,
                            onSelect = { follow = it == 0 }
                        )
                    }
                    OrbitMap(
                        elements, now, focus,
                        Modifier.fillMaxWidth().aspectRatio(if (follow) CLOSE_ASPECT else WORLD_ASPECT), follow = follow
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendItem("Past orbit") { Box(Modifier.width(18.dp).height(2.dp).background(stationColor(focus))) }
                        LegendItem("Next orbit") {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                repeat(3) { Box(Modifier.size(3.dp).clip(CircleShape).background(stationColor(focus))) }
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
                            "orbital elements cached by SpaceCuriosity" + (age?.let { " (${ageText(it)} old)" } ?: "") +
                            ". The circle is where the station is above the horizon. Earth pictures: NASA.",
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
