package com.spacecuriosity.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RocketLaunch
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.Astronaut
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.DockedVehicle
import com.spacecuriosity.app.data.DockingPort
import com.spacecuriosity.app.data.StationModule
import com.spacecuriosity.app.data.StationModules
import com.spacecuriosity.app.data.StationRepository
import com.spacecuriosity.app.data.StationStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private const val EVENTS_SHOWN = 6

/** What is docked at a station now, recent arrivals and departures, who lives there and what it is made of. */
@Composable
internal fun StationScreen(
    station: String,
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    openCrew: () -> Unit,
    openOrbit: (String) -> Unit,
    open3d: (station: String, port: String?) -> Unit
) {
    var focus by rememberSaveable { mutableStateOf(if (station == "tiangong") "tiangong" else "iss") }
    var stations by remember { mutableStateOf(StationRepository.peek()) }
    var failed by remember { mutableStateOf(false) }
    var crew by remember { mutableStateOf(CrewRepository.peek()) }
    LaunchedEffect(Unit) {
        if (stations == null) StationRepository.saved()?.let { stations = it }
        StationRepository.latest().onSuccess { stations = it }.onFailure { failed = true }
    }
    LaunchedEffect(Unit) {
        if (crew == null) CrewRepository.saved()?.let { crew = it }
        CrewRepository.latest().onSuccess { crew = it }
    }
    StationContent(
        focus = focus,
        onFocus = { focus = it },
        status = stations?.get(focus),
        loading = stations == null && !failed,
        crew = crew,
        nowMillis = remember(stations) { System.currentTimeMillis() },
        onBack = onBack,
        openPage = openPage,
        openCrew = openCrew,
        openOrbit = openOrbit,
        open3d = open3d
    )
}

@Composable
internal fun StationContent(
    focus: String,
    onFocus: (String) -> Unit,
    status: StationStatus?,
    loading: Boolean,
    crew: CrewSummary?,
    nowMillis: Long,
    onBack: () -> Unit,
    openPage: (SitePage) -> Unit,
    openCrew: () -> Unit,
    openOrbit: (String) -> Unit,
    open3d: (station: String, port: String?) -> Unit = { _, _ -> }
) {
    val sitePage = SitePages.all.first { it.path == "/orbital-outposts/" }.copy(path = "/orbital-outposts/#$focus")
    val people = crew?.people.orEmpty().filter { if (focus == "iss") it.onIss else it.onTiangong }
    val crewCount = stationCrewCount(focus, status, crew)
    val modules = StationModules.of(focus)
    var openModule by rememberSaveable(focus) { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(SpacePalette.Black)) {
        NativeTopBar("Space stations", onBack) {
            RoundIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Open this station on SpaceCuriosity", square = true) {
                openPage(sitePage)
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "toggle") {
                ConnectedToggle(
                    options = listOf("ISS", "Tiangong"),
                    selectedIndex = if (focus == "iss") 0 else 1,
                    onSelect = { onFocus(if (it == 0) "iss" else "tiangong") },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                )
            }
            item(key = "header") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                    Text(
                        if (focus == "iss") "International Space Station" else "Tiangong",
                        color = SpacePalette.Text, fontFamily = DisplayFont, fontSize = 28.sp, lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp
                    )
                    val line = stationLine(focus, status, crewCount)
                    if (line.isNotEmpty()) {
                        Text(line, Modifier.padding(top = 4.dp), color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            item(key = "actions") {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TonalPillButton("Explore in 3D", Modifier.weight(1f)) { open3d(focus, null) }
                    OutlinedSoftButton("Live map", Modifier.weight(1f)) { openOrbit(focus) }
                }
            }

            when {
                status != null -> {
                    item(key = "docked-title") { SectionTitle("Docked now") }
                    itemsIndexed(status.occupied, key = { _, port -> "port-$focus-${port.name}" }) { index, port ->
                        VehicleRow(port, nowMillis, groupShape(index, status.occupied.size), GroupItem) { open3d(focus, port.name) }
                    }
                    if (status.open.isNotEmpty()) {
                        item(key = "open-ports") {
                            Text(
                                "Open ports: " + status.open.joinToString(", ") { it.name },
                                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp
                            )
                        }
                    }
                    val events = status.events.filter { it.atMillis <= nowMillis }.take(EVENTS_SHOWN)
                    if (events.isNotEmpty()) {
                        item(key = "events-title") { SectionTitle("Arrivals and departures") }
                        itemsIndexed(events, key = { index, event -> "event-$focus-$index-${event.atMillis}" }) { index, event ->
                            Row(
                                GroupItem.fillMaxWidth().clip(groupShape(index, events.size)).background(SpacePalette.Surface)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(event.vehicle, color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        listOfNotNull(event.label, event.port).joinToString(" · "),
                                        color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp
                                    )
                                }
                                Text(
                                    formatAt(event.atMillis, ZoneId.systemDefault(), "MMM d"),
                                    color = SpacePalette.Secondary, fontSize = 13.sp, style = TabularNumbers
                                )
                            }
                        }
                    }
                }
                loading -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SpacePalette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
                else -> item(key = "error") {
                    MessageCard("Docking data is unavailable right now", "Check your connection and open the page again.")
                }
            }

            if (people.isNotEmpty()) {
                item(key = "crew-title") { SectionTitle("On board", "See everyone", openCrew) }
                itemsIndexed(people, key = { _, person -> "crew-${person.name}" }) { index, person ->
                    CrewRow(person, groupShape(index, people.size), GroupItem, compact = true)
                }
            }

            item(key = "modules-title") { SectionTitle("Station modules") }
            itemsIndexed(modules, key = { _, module -> "module-${module.name}" }) { index, module ->
                ModuleRow(module, openModule == module.name, groupShape(index, modules.size), GroupItem) {
                    openModule = if (openModule == module.name) null else module.name
                }
            }

            if (status != null) {
                item(key = "source") {
                    Text(
                        "Station data: The Space Devs, NASA and SpaceCuriosity. Updated " +
                            formatAt(status.updatedAtMillis, ZoneId.systemDefault(), "MMM d, h:mm a") + "." +
                            if (status.isLate(nowMillis)) " The next update is late, so a recent arrival or departure may be missing." else "",
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
                        color = SpacePalette.Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

/** Side margins and the hairline gap between rows of a grouped list. */
internal val GroupItem: Modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp)

@Composable
private fun VehicleRow(port: DockingPort, nowMillis: Long, shape: Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val vehicle = port.vehicle ?: return
    val picture = shipPicture(vehicle.model)
    // The picture's panel is as tall as the row, which grows with large text.
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 96.dp).clip(shape).background(SpacePalette.Raised)
            .clickable(onClickLabel = "Show in 3D", role = Role.Button, onClick = onClick).padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(100.dp).fillMaxHeight().background(SpacePalette.High), contentAlignment = Alignment.Center) {
            if (picture != null) {
                Image(painterResource(picture), contentDescription = null, modifier = Modifier.size(84.dp))
            } else {
                Icon(
                    when (vehicle.kind) {
                        "Crew" -> Icons.Outlined.Groups
                        "Cargo" -> Icons.Outlined.Inventory2
                        else -> Icons.Outlined.RocketLaunch
                    },
                    contentDescription = null, tint = SpacePalette.OnAccentContainer, modifier = Modifier.size(28.dp)
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
            Text(vehicle.name, color = SpacePalette.Text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(vehicle.kind, vehicle.operator, port.name).joinToString(" · "),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            dockedText(vehicle, nowMillis, ZoneId.systemDefault())?.let {
                Text(it, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        ChevronIcon()
    }
}

/** A picture of the ship's 3D model, or null for a ship the app has no model of. */
internal fun shipPicture(model: String?): Int? = when (model) {
    "cargo-dragon" -> R.drawable.ship_cargo_dragon
    "crew-dragon" -> R.drawable.ship_crew_dragon
    "cygnus" -> R.drawable.ship_cygnus
    "dream-chaser" -> R.drawable.ship_dream_chaser
    "haolong" -> R.drawable.ship_haolong
    "htv-x" -> R.drawable.ship_htv_x
    "mengzhou" -> R.drawable.ship_mengzhou
    "progress" -> R.drawable.ship_progress
    "qingzhou" -> R.drawable.ship_qingzhou
    "shenzhou" -> R.drawable.ship_shenzhou
    "soyuz" -> R.drawable.ship_soyuz
    "starliner" -> R.drawable.ship_starliner
    "tianzhou" -> R.drawable.ship_tianzhou
    else -> null
}

/** The crew list's count, or the station feed's when the list has nobody there. */
internal fun stationCrewCount(focus: String, status: StationStatus?, crew: CrewSummary?): Int? =
    crew?.people.orEmpty().count { if (focus == "iss") it.onIss else it.onTiangong }.takeIf { it > 0 }
        ?: status?.crewCount?.takeIf { it > 0 }

/** "Expedition 75 · 7 crew · 6 spacecraft docked", leaving out what isn't known. */
internal fun stationLine(focus: String, status: StationStatus?, crewCount: Int?): String = listOfNotNull(
    status?.expedition?.takeIf { focus == "iss" },
    crewCount?.let { "$it crew" },
    status?.occupied?.size?.let { "$it spacecraft docked" }
).joinToString(" · ")

/** "7 crew · 6 ships docked". An old docked list is left out rather than shown as current. */
internal fun stationSummary(crewCount: Int?, status: StationStatus?, nowMillis: Long): String = listOfNotNull(
    crewCount?.let { "$it crew" },
    status?.takeUnless { it.isLate(nowMillis) }?.occupied?.size?.let { "$it ${if (it == 1) "ship" else "ships"} docked" }
).joinToString(" · ")

/** "Crew-13 arrived Dec 21", for the ship that docked last. */
internal fun latestArrival(status: StationStatus?, nowMillis: Long, zone: ZoneId): String? =
    status?.takeUnless { it.isLate(nowMillis) }?.occupied?.mapNotNull { it.vehicle }?.filter { it.dockedAtMillis != null }
        ?.maxByOrNull { it.dockedAtMillis!! }
        ?.let { "${it.name.substringBefore(" · ")} arrived ${formatAt(it.dockedAtMillis!!, zone, "MMM d")}" }

/** "Docked Nov 26 · 26 days". */
internal fun dockedText(vehicle: DockedVehicle, nowMillis: Long, zone: ZoneId): String? = vehicle.dockedAtMillis?.let {
    "${if (vehicle.berthed) "Berthed" else "Docked"} ${formatAt(it, zone, "MMM d")} · ${stayText(it, nowMillis)}"
}

/** "3 hours", "1 day", "237 days". */
internal fun stayText(sinceMillis: Long, nowMillis: Long): String {
    val hours = ((nowMillis - sinceMillis) / 3_600_000L).coerceAtLeast(0)
    return when {
        hours < 1 -> "just now"
        hours < 24 -> "$hours ${if (hours == 1L) "hour" else "hours"}"
        else -> (hours / 24).let { "$it ${if (it == 1L) "day" else "days"}" }
    }
}

@Composable
internal fun CrewRow(person: Astronaut, shape: Shape, modifier: Modifier = Modifier, compact: Boolean = false) {
    val photo = if (compact) 44.dp else 68.dp
    Row(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface)
            .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(person.imageUrl, Icons.Outlined.Person, photo, if (compact) CircleShape else RoundedCornerShape(18.dp), alignTop = true)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                person.name, color = SpacePalette.Text, fontSize = if (compact) 15.sp else 17.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(person.nationality, person.mission).filter { it.isNotEmpty() }.joinToString(" · "),
                color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ModuleRow(module: StationModule, open: Boolean, shape: Shape, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(shape).background(SpacePalette.Surface)
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(module.name, color = SpacePalette.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(module.role, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null, tint = SpacePalette.Secondary
            )
        }
        if (open) {
            Text(module.about, Modifier.padding(top = 8.dp), color = SpacePalette.Text, fontSize = 14.sp, lineHeight = 20.sp)
            val launched = LocalDate.parse(module.launched)
            val years = ChronoUnit.YEARS.between(launched, LocalDate.now(ZoneOffset.UTC))
            Text(
                listOfNotNull(
                    module.builtBy, "Launched ${prettyArticleDate(module.launched)}",
                    "$years years in space", module.size
                ).joinToString(" · "),
                Modifier.padding(top = 8.dp), color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp
            )
        }
    }
}
