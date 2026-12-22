package com.spacecuriosity.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.data.LaunchLibrary
import com.spacecuriosity.app.data.LaunchStatistics
import com.spacecuriosity.app.data.LaunchStats
import com.spacecuriosity.app.data.LibraryRow
import com.spacecuriosity.app.data.StatGroup
import com.spacecuriosity.app.data.StatPeriod
import com.spacecuriosity.app.data.StatPoint
import com.spacecuriosity.app.data.StatRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow

/** The website's Spaceflight Statistics, computed on the phone from the launch library it already keeps. */
@Composable
internal fun StatisticsScreen(
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    openAgency: (Int) -> Unit,
    openRocket: (Int, String) -> Unit
) {
    var periodName by rememberSaveable { mutableStateOf(StatPeriod.ALL.name) }
    val period = StatPeriod.valueOf(periodName)
    var rows by remember { mutableStateOf<List<LibraryRow>?>(null) }
    var stats by remember { mutableStateOf<LaunchStats?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(attempt) {
        failed = false
        try {
            rows = LaunchLibrary.allPast()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = rows == null
        }
    }
    LaunchedEffect(rows, period) {
        rows?.let { list -> stats = withContext(Dispatchers.Default) { LaunchStatistics.compute(list, period) } }
    }
    StatisticsContent(stats, failed, period, { periodName = it.name }, { attempt++ }, onBack, openPage, openAgency, openRocket)
}

@Composable
internal fun StatisticsContent(
    stats: LaunchStats?,
    failed: Boolean,
    period: StatPeriod,
    onPeriod: (StatPeriod) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    openAgency: (Int) -> Unit,
    openRocket: (Int, String) -> Unit
) {
    val sitePage = SitePages.all.first { it.path == "/spaceflight-statistics/" }
    var groupIndex by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Spaceflight statistics", onBack) {
            RoundIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Open the full statistics on SpaceCuriosity", square = true) {
                openPage(sitePage)
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "periods") {
                FilterChipRow(
                    options = StatPeriod.entries.map { it.label },
                    selectedIndex = period.ordinal,
                    onSelect = { onPeriod(StatPeriod.entries[it]) },
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            when {
                stats != null -> {
                    item(key = "overview") { Overview(stats, period) }
                    item(key = "trend-title") { SectionTitle("Launches over time") }
                    item(key = "trend") { TrendCard(stats, period) }
                    item(key = "who-title") { SectionTitle("Who launches, and from where") }
                    item(key = "who-tabs") {
                        FilterChipRow(
                            options = listOf("Companies", "Rockets", "Launch sites", "Countries"),
                            selectedIndex = groupIndex,
                            onSelect = { groupIndex = it },
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        )
                    }
                    val groups = when (groupIndex) {
                        0 -> stats.providers
                        1 -> stats.rockets
                        2 -> stats.sites
                        else -> stats.countries
                    }
                    val most = groups.maxOfOrNull { it.total } ?: 1
                    itemsIndexed(groups, key = { _, group -> "group-$groupIndex-${group.id}-${group.label}" }) { index, group ->
                        val id = group.id
                        GroupRow(
                            group, most, groupShape(index, groups.size), GroupItem,
                            onClick = when {
                                id == null -> null
                                groupIndex == 0 -> ({ openAgency(id) })
                                groupIndex == 1 -> ({ openRocket(id, group.label) })
                                else -> null
                            }
                        )
                    }
                    item(key = "records-title") { SectionTitle("Records") }
                    item(key = "records") { Records(stats) }
                    item(key = "source") {
                        Text(
                            "Launch data: The Space Devs. Days are in UTC, launches still waiting for a result aren't counted, and " +
                                "success rates cover known results only. The website also uses exact liftoff times, so a count can differ slightly.",
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
                            color = SpacePalette.Muted, fontSize = 12.sp, lineHeight = 17.sp
                        )
                    }
                }
                failed -> item(key = "error") {
                    MessageCard("Statistics couldn't load", "Check your connection, then try again.")
                    TonalPillButton("Try again", Modifier.padding(start = 16.dp, top = 12.dp), onClick = onRetry)
                }
                else -> item(key = "loading") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = SpacePalette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        Text("Reading every launch since 1957…", color = SpacePalette.Secondary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

private fun count(value: Int): String = String.format(Locale.US, "%,d", value)
private fun percent(value: Double?): String = value?.let { String.format(Locale.US, "%.1f%%", it) } ?: "–"

@Composable
private fun Overview(stats: LaunchStats, period: StatPeriod) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).padding(18.dp)) {
            val span = listOfNotNull(stats.firstYear, stats.lastYear).distinct().joinToString("–")
            Text("Launch attempts", color = SpacePalette.Secondary, fontSize = 13.sp)
            Text(
                count(stats.total), color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 48.sp, lineHeight = 52.sp,
                fontWeight = FontWeight.Bold
            )
            Text(if (period == StatPeriod.ALL) "Every recorded launch, $span" else span, color = SpacePalette.Secondary, fontSize = 13.sp)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).padding(18.dp)) {
            Text("Success rate", color = SpacePalette.Secondary, fontSize = 13.sp)
            Text(
                percent(stats.rate), color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 32.sp, lineHeight = 38.sp,
                fontWeight = FontWeight.Bold
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Outcome("Successful", stats.success, Modifier.weight(1f))
                Outcome("Failed", stats.failure, Modifier.weight(1f))
                Outcome("Partial", stats.partial, Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val change = stats.change
            SmallStat(
                "${stats.year} so far", count(stats.thisYear),
                if (change == null) "No launches by this date last year"
                else "${String.format(Locale.US, "%+.0f%%", change)} vs ${count(stats.lastYearToDate)} by this date last year",
                Modifier.weight(1f)
            )
            SmallStat("This month", count(stats.thisMonth), "launches so far", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Outcome(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(count(value), color = SpacePalette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, style = TabularNumbers)
        Text(label, color = SpacePalette.Secondary, fontSize = 12.sp)
    }
}

@Composable
private fun SmallStat(label: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.height(132.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.Raised).padding(16.dp)) {
        Text(label, color = SpacePalette.Secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        Text(detail, color = SpacePalette.Secondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** One chart with its views; a single year has nothing to compare by year. */
@Composable
private fun TrendCard(stats: LaunchStats, period: StatPeriod) {
    val views = if (period.singleYear) listOf("By month", "Running total") else listOf("By year", "By month", "Running total")
    var view by rememberSaveable(period.singleYear) { mutableStateOf(views.first()) }
    var showNumbers by rememberSaveable { mutableStateOf(false) }
    val points = when (view) {
        "By year" -> stats.years
        "By month" -> stats.months
        else -> stats.runningTotal
    }
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised)
            .padding(vertical = 14.dp)
    ) {
        FilterChipRow(
            views, views.indexOf(view).coerceAtLeast(0), { view = views[it] },
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)
        )
        if (points.isEmpty()) {
            Text("No launches in this period yet.", Modifier.padding(18.dp), color = SpacePalette.Secondary, fontSize = 14.sp)
        } else {
            TrendChart(points, line = view == "Running total", modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp))
            Text(
                if (showNumbers) "Hide numbers" else "Show numbers",
                Modifier.padding(start = 10.dp, top = 6.dp).clip(RoundedCornerShape(12.dp)).clickable { showNumbers = !showNumbers }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                color = SpacePalette.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            if (showNumbers) {
                points.asReversed().forEach { point ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)) {
                        Text(point.label, Modifier.weight(1f), color = SpacePalette.Secondary, fontSize = 14.sp)
                        Text(count(point.value), color = SpacePalette.Text, fontSize = 14.sp, style = TabularNumbers)
                    }
                }
            }
        }
    }
}

/** A round number at or above [value] for the top of the axis: 341 → 400, 7,709 → 8,000. */
internal fun axisTop(value: Int): Int {
    if (value <= 4) return 4
    val step = 10.0.pow(log10(value.toDouble()).toInt())
    val top = listOf(1.0, 2.0, 4.0, 5.0, 6.0, 8.0, 10.0).first { it * step >= value } * step
    return ceil(top).toInt()
}

/** Tap or slide across the chart to read a value; it starts on the busiest point (or the latest, for a running total). */
@Composable
private fun TrendChart(points: List<StatPoint>, line: Boolean, modifier: Modifier = Modifier) {
    val start = remember(points) { if (line) points.lastIndex else points.indices.maxByOrNull { points[it].value } ?: 0 }
    var picked by remember(points) { mutableStateOf<Int?>(null) }
    val index = (picked ?: start).coerceIn(0, points.lastIndex)
    val shown = points[index]
    val top = remember(points) { axisTop(points.maxOf { it.value }) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                count(shown.value), color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 26.sp, lineHeight = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                (if (line) "launches by the end of " else "launches in ") + shown.label +
                    if (picked == null && !line) " · busiest" else "",
                Modifier.padding(bottom = 3.dp), color = SpacePalette.Secondary, fontSize = 13.sp
            )
        }
        Row(Modifier.fillMaxWidth().height(170.dp).padding(top = 10.dp)) {
            Canvas(
                Modifier.weight(1f).fillMaxHeight()
                    .semantics {
                        contentDescription = "Chart of launches from ${points.first().label} to ${points.last().label}. " +
                            "${shown.label}: ${shown.value}. Show numbers lists every value."
                    }
                    .pointerInput(points) {
                        detectTapGestures { at -> picked = (at.x / size.width * points.size).toInt().coerceIn(0, points.lastIndex) }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            picked = (change.position.x / size.width * points.size).toInt().coerceIn(0, points.lastIndex)
                        }
                    }
            ) {
                val slot = size.width / points.size
                listOf(0f, .5f, 1f).forEach { part ->
                    val y = size.height * (1f - part)
                    drawLine(SpacePalette.Highest, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                fun y(value: Int) = size.height * (1f - value.toFloat() / top)
                if (line) {
                    val path = Path()
                    points.forEachIndexed { i, point ->
                        val x = slot * (i + .5f)
                        if (i == 0) path.moveTo(x, y(point.value)) else path.lineTo(x, y(point.value))
                    }
                    drawPath(path, SpacePalette.Accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    val at = Offset(slot * (index + .5f), y(shown.value))
                    drawCircle(SpacePalette.Raised, 7.dp.toPx(), at)
                    drawCircle(SpacePalette.Accent, 5.dp.toPx(), at)
                } else {
                    val gap = minOf(2.dp.toPx(), slot * .3f)
                    val width = minOf(slot - gap, 24.dp.toPx())
                    val round = CornerRadius(minOf(4.dp.toPx(), width / 2f))
                    points.forEachIndexed { i, point ->
                        if (point.value == 0) return@forEachIndexed
                        val left = slot * i + (slot - width) / 2f
                        val bar = Path().apply {
                            addRoundRect(
                                RoundRect(Rect(left, y(point.value), left + width, size.height), topLeft = round, topRight = round)
                            )
                        }
                        drawPath(bar, if (i == index) SpacePalette.Accent else SpacePalette.Muted.copy(alpha = .75f))
                    }
                }
            }
            Column(Modifier.fillMaxHeight().padding(start = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf(top, top / 2, 0).forEach {
                    Text(count(it), color = SpacePalette.Secondary, fontSize = 11.sp, lineHeight = 12.sp, style = TabularNumbers)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, end = 34.dp)) {
            Text(points.first().label, color = SpacePalette.Secondary, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            if (points.size > 2) {
                Text(points[points.size / 2].label, color = SpacePalette.Secondary, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
            }
            if (points.size > 1) Text(points.last().label, color = SpacePalette.Secondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun GroupRow(group: StatGroup, most: Int, shape: Shape, modifier: Modifier = Modifier, onClick: (() -> Unit)?) {
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    group.label, Modifier.weight(1f).padding(end = 12.dp), color = SpacePalette.Text, fontSize = 15.sp,
                    lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(count(group.total), color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, style = TabularNumbers)
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(SpacePalette.Highest)) {
                Box(
                    Modifier.fillMaxWidth(group.total.toFloat() / most).fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp)).background(SpacePalette.Accent)
                )
            }
            Text("${percent(group.rate)} successful", Modifier.padding(top = 6.dp), color = SpacePalette.Secondary, fontSize = 12.sp)
        }
        if (onClick != null) Box(Modifier.padding(start = 6.dp)) { ChevronIcon() }
    }
}

@Composable
private fun Records(stats: LaunchStats) {
    val records: List<Pair<String, StatRecord?>> = listOf(
        "Most launches in a year" to stats.bestYear,
        "Most launches in a month" to stats.bestMonth,
        "Most successes by one company in a year" to stats.bestProviderYear,
        "Longest run of successes by one company" to stats.longestStreak
    )
    Column {
        records.forEachIndexed { index, (title, record) ->
            Row(
                GroupItem.fillMaxWidth().clip(groupShape(index, records.size)).background(SpacePalette.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(title, color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(record?.label ?: "Not enough launches", color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Text(
                    record?.let { count(it.value) } ?: "–", color = SpacePalette.Text, fontFamily = DisplayFont,
                    fontSize = 24.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
