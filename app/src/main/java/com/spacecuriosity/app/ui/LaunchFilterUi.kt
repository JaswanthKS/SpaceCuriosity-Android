package com.spacecuriosity.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.spacecuriosity.app.data.CompanyOption
import com.spacecuriosity.app.data.FilterOption
import com.spacecuriosity.app.data.LaunchFilters
import com.spacecuriosity.app.data.PastFilters
import com.spacecuriosity.app.data.UpcomingEntry
import com.spacecuriosity.app.data.UpcomingFilters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// The same filters as the website's schedule and archive pages, laid out for a phone: a search box with a
// Filters button, the active filters as removable chips, and a sheet with every option.

internal val UpcomingFiltersSaver = mapSaver(
    save = { f: UpcomingFilters ->
        mapOf(
            "provider" to f.provider, "rocket" to f.rocket, "site" to f.site, "country" to f.country,
            "year" to f.year, "kind" to f.kind, "from" to f.from, "to" to f.to, "sort" to f.sort
        )
    },
    restore = { map ->
        UpcomingFilters(
            provider = map["provider"] as String?, rocket = map["rocket"] as String?,
            site = map["site"] as String?, country = map["country"] as String?,
            year = map["year"] as Int?, kind = map["kind"] as String? ?: "",
            from = map["from"] as Long?, to = map["to"] as Long?,
            sort = map["sort"] as String? ?: UpcomingFilters.SOONEST
        )
    }
)

internal val PastFiltersSaver = mapSaver(
    save = { f: PastFilters ->
        mapOf(
            "providerId" to f.providerId, "providerName" to f.providerName, "year" to f.year, "month" to f.month,
            "from" to f.from, "to" to f.to, "outcome" to f.outcome, "oldest" to f.oldestFirst
        )
    },
    restore = { map ->
        PastFilters(
            providerId = map["providerId"] as Int?, providerName = map["providerName"] as String?,
            year = map["year"] as Int?, month = map["month"] as Int?,
            from = map["from"] as Long?, to = map["to"] as Long?,
            outcome = map["outcome"] as String? ?: "", oldestFirst = map["oldest"] as Boolean? ?: false
        )
    }
)

private val STATUS_OPTIONS = listOf(
    "" to "Any status", "normal" to "Scheduled", "uncertain" to "Time unconfirmed",
    "paused" to "Delayed / on hold", "cancelled" to "Cancelled"
)
private val UPCOMING_SORTS = listOf(
    UpcomingFilters.SOONEST to "Soonest first", UpcomingFilters.LATEST to "Latest first", UpcomingFilters.PROVIDER to "Provider A–Z"
)
private val RESULT_OPTIONS = listOf(
    "" to "All results", "success" to "Successful", "failure" to "Failed",
    "partial" to "Partial failure", "other" to "Other / unconfirmed"
)
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** A removable chip for one active filter. */
internal data class ActiveChip(val key: String, val label: String, val onRemove: () -> Unit)

@Composable
internal fun FilterSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    activeCount: Int,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillSearchField(query, onQueryChange, placeholder, Modifier.weight(1f))
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(20.dp))
                .background(if (activeCount > 0) SpacePalette.SecondaryContainer else SpacePalette.Raised)
                .clickable(onClick = onOpenFilters),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Tune,
                contentDescription = if (activeCount > 0) "Filters, $activeCount on" else "Filters",
                tint = if (activeCount > 0) SpacePalette.OnSecondaryContainer else SpacePalette.Text
            )
            if (activeCount > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).clip(CircleShape).background(SpacePalette.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$activeCount", color = SpacePalette.OnAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun ActiveFilterRow(chips: List<ActiveChip>, onClearAll: () -> Unit, modifier: Modifier = Modifier) {
    if (chips.isEmpty()) return
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        chips.forEach { chip ->
            Row(
                Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).background(SpacePalette.SecondaryContainer)
                    .clickable(onClick = chip.onRemove).padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(chip.label, color = SpacePalette.OnSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Icon(Icons.Outlined.Close, contentDescription = "Remove ${chip.label}", tint = SpacePalette.OnSecondaryContainer, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            "Clear filters",
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClearAll).padding(horizontal = 8.dp, vertical = 6.dp),
            color = SpacePalette.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

internal fun upcomingChips(filters: UpcomingFilters, providerLabel: String?, onChange: (UpcomingFilters) -> Unit): List<ActiveChip> =
    buildList {
        filters.provider?.let { add(ActiveChip("provider", providerLabel ?: it) { onChange(filters.copy(provider = null)) }) }
        filters.rocket?.let { add(ActiveChip("rocket", it) { onChange(filters.copy(rocket = null)) }) }
        filters.site?.let { add(ActiveChip("site", it) { onChange(filters.copy(site = null)) }) }
        filters.country?.let { add(ActiveChip("country", it) { onChange(filters.copy(country = null)) }) }
        filters.year?.let { add(ActiveChip("year", "$it") { onChange(filters.copy(year = null)) }) }
        if (filters.kind.isNotEmpty()) {
            add(ActiveChip("kind", STATUS_OPTIONS.first { it.first == filters.kind }.second) { onChange(filters.copy(kind = "")) })
        }
        if (filters.from != null || filters.to != null) {
            add(ActiveChip("dates", dateRangeLabel(filters.from, filters.to)) { onChange(filters.copy(from = null, to = null)) })
        }
        if (filters.sort != UpcomingFilters.SOONEST) {
            add(ActiveChip("sort", UPCOMING_SORTS.first { it.first == filters.sort }.second) { onChange(filters.copy(sort = UpcomingFilters.SOONEST)) })
        }
    }

internal fun pastChips(filters: PastFilters, providerLabel: String?, onChange: (PastFilters) -> Unit): List<ActiveChip> =
    buildList {
        if (filters.providerId != null) {
            add(ActiveChip("provider", providerLabel ?: filters.providerName ?: "Provider") {
                onChange(filters.copy(providerId = null, providerName = null))
            })
        }
        if (filters.year != null || filters.from != null || filters.to != null) {
            add(ActiveChip("dates", pastDateLabel(filters.year, filters.month, filters.from, filters.to)) {
                onChange(filters.copy(year = null, month = null, from = null, to = null))
            })
        }
        if (filters.outcome.isNotEmpty()) {
            add(ActiveChip("outcome", RESULT_OPTIONS.first { it.first == filters.outcome }.second) { onChange(filters.copy(outcome = "")) })
        }
        if (filters.oldestFirst) add(ActiveChip("sort", "Oldest first") { onChange(filters.copy(oldestFirst = false)) })
    }

/** The chosen past dates as [from, to) in milliseconds; months and years follow the phone's time zone. */
internal fun pastDateRange(filters: PastFilters): Pair<Long?, Long?> {
    if (filters.from != null || filters.to != null) return filters.from to filters.to
    val year = filters.year ?: return null to null
    val zone = ZoneId.systemDefault()
    val start = LocalDate.of(year, filters.month ?: 1, 1)
    val end = if (filters.month != null) start.plusMonths(1) else start.plusYears(1)
    return start.atStartOfDay(zone).toInstant().toEpochMilli() to end.atStartOfDay(zone).toInstant().toEpochMilli()
}

internal fun pastDateLabel(year: Int?, month: Int?, from: Long?, to: Long?): String {
    if (from != null || to != null) return dateRangeLabel(from, to)
    year ?: return "Any date"
    return if (month != null) LocalDate.of(year, month, 1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())) else "$year"
}

internal fun dateRangeLabel(from: Long?, to: Long?): String {
    val zone = ZoneId.systemDefault()
    val format = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    val first = from?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val last = to?.let { Instant.ofEpochMilli(it - 1).atZone(zone).toLocalDate() }
    return when {
        first != null && last != null && first == last -> first.format(format)
        first != null && last != null -> "${first.format(format)} – ${last.format(format)}"
        first != null -> "From ${first.format(format)}"
        last != null -> "Until ${last.format(format)}"
        else -> "Any date"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpcomingFilterSheet(
    entries: List<UpcomingEntry>,
    query: String,
    filters: UpcomingFilters,
    onChange: (UpcomingFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var picking by remember { mutableStateOf<String?>(null) }
    var pickDates by remember { mutableStateOf(false) }
    val providers = remember(entries) { LaunchFilters.options(entries, { it.provider }, { it.providerLabel }) }
    val rockets = remember(entries) { LaunchFilters.options(entries, { it.rocket }) }
    val sites = remember(entries) { LaunchFilters.options(entries, { it.site }, { e -> listOfNotNull(e.site, e.location).joinToString(" · ") }) }
    val countries = remember(entries) { LaunchFilters.options(entries, { it.country }) }
    val years = remember(entries) { entries.map { it.year }.distinct().sorted() }
    val matching = LaunchFilters.apply(entries, query, filters).size

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SpacePalette.Raised) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle("Filter upcoming launches")
            PickerRow("Provider", providers.firstOrNull { it.value == filters.provider }?.label ?: "All providers") { picking = "provider" }
            PickerRow("Rocket", filters.rocket ?: "All rockets") { picking = "rocket" }
            PickerRow("Launch site", filters.site ?: "All launch sites") { picking = "site" }
            PickerRow("Country", filters.country ?: "All countries") { picking = "country" }
            SectionLabel("Launch year")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChoiceChip("All years", filters.year == null) { onChange(filters.copy(year = null)) } }
                items(years, key = { it }) { year ->
                    FilterChoiceChip("$year", filters.year == year) { onChange(filters.copy(year = if (filters.year == year) null else year)) }
                }
            }
            SectionLabel("Status")
            ChoiceRow(STATUS_OPTIONS, filters.kind) { onChange(filters.copy(kind = it)) }
            SectionLabel("Dates")
            PickerRow("From – to", if (filters.from != null || filters.to != null) dateRangeLabel(filters.from, filters.to) else "Any date") { pickDates = true }
            SectionLabel("Sort")
            ChoiceRow(UPCOMING_SORTS, filters.sort) { onChange(filters.copy(sort = it)) }
            SheetButtons(
                primary = "Show $matching ${if (matching == 1) "launch" else "launches"}",
                onPrimary = onDismiss,
                onClear = { onChange(UpcomingFilters()) }
            )
        }
    }

    when (picking) {
        "provider" -> OptionListDialog("Provider", "All providers", providers, filters.provider, { onChange(filters.copy(provider = it)) }) { picking = null }
        "rocket" -> OptionListDialog("Rocket", "All rockets", rockets, filters.rocket, { onChange(filters.copy(rocket = it)) }) { picking = null }
        "site" -> OptionListDialog("Launch site", "All launch sites", sites, filters.site, { onChange(filters.copy(site = it)) }) { picking = null }
        "country" -> OptionListDialog("Country", "All countries", countries, filters.country, { onChange(filters.copy(country = it)) }) { picking = null }
    }
    if (pickDates) {
        val now = LocalDate.now().year
        LaunchDateRangeDialog(yearRange = now..(now + 15), pastOnly = false, onConfirm = { from, to -> onChange(filters.copy(from = from, to = to)) }) {
            pickDates = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PastFilterSheet(
    filters: PastFilters,
    companies: List<CompanyOption>,
    onChange: (PastFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickProvider by remember { mutableStateOf(false) }
    var pickDates by remember { mutableStateOf(false) }
    val thisYear = LocalDate.now().year
    val providerOptions = remember(companies) {
        companies.filter { it.flights > 0 }.map { FilterOption("${it.id}", it.label, it.flights) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SpacePalette.Raised) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle("Filter past launches")
            PickerRow("Provider", companies.firstOrNull { it.id == filters.providerId }?.label ?: filters.providerName ?: "All providers") {
                pickProvider = true
            }
            SectionLabel("Year")
            val years = (thisYear downTo 1957).toList()
            val yearListState = rememberLazyListState(initialFirstVisibleItemIndex = filters.year?.let { years.indexOf(it).coerceAtLeast(0) } ?: 0)
            LazyRow(state = yearListState, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(years, key = { it }) { year ->
                    FilterChoiceChip("$year", filters.year == year) {
                        onChange(filters.copy(year = if (filters.year == year) null else year, month = null, from = null, to = null))
                    }
                }
            }
            SectionLabel(if (filters.year == null) "Month (pick a year first)" else "Month in ${filters.year}")
            MONTHS.chunked(6).forEachIndexed { row, names ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { index, name ->
                        val value = row * 6 + index + 1
                        FilterChoiceChip(name, value == filters.month, enabled = filters.year != null, modifier = Modifier.weight(1f)) {
                            onChange(filters.copy(month = if (value == filters.month) null else value, from = null, to = null))
                        }
                    }
                }
            }
            SectionLabel("Exact dates")
            PickerRow("From – to", if (filters.from != null || filters.to != null) dateRangeLabel(filters.from, filters.to) else "Any date") { pickDates = true }
            SectionLabel("Result")
            ChoiceRow(RESULT_OPTIONS, filters.outcome) { onChange(filters.copy(outcome = it)) }
            SectionLabel("Sort")
            ChoiceRow(listOf("newest" to "Newest first", "oldest" to "Oldest first"), if (filters.oldestFirst) "oldest" else "newest") {
                onChange(filters.copy(oldestFirst = it == "oldest"))
            }
            SheetButtons(primary = "Done", onPrimary = onDismiss, onClear = { onChange(PastFilters()) })
        }
    }

    if (pickProvider) {
        OptionListDialog("Provider", "All providers", providerOptions, filters.providerId?.toString(), { value ->
            val company = companies.firstOrNull { "${it.id}" == value }
            onChange(filters.copy(providerId = company?.id, providerName = company?.name))
        }) { pickProvider = false }
    }
    if (pickDates) {
        LaunchDateRangeDialog(yearRange = 1957..thisYear, pastOnly = true, onConfirm = { from, to ->
            onChange(filters.copy(from = from, to = to, year = null, month = null))
        }) { pickDates = false }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, Modifier.padding(horizontal = 20.dp), color = SpacePalette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp), color = SpacePalette.Secondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun PickerRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(SpacePalette.Surface)
            .clickable(onClick = onClick).padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = SpacePalette.Secondary, fontSize = 13.sp)
            Text(value, color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = SpacePalette.Secondary)
    }
}

@Composable
private fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) -> FilterChoiceChip(label, value == selected) { onSelect(value) } }
    }
}

@Composable
private fun SheetButtons(primary: String, onPrimary: () -> Unit, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedSoftButton("Clear filters", Modifier.weight(0.8f), onClick = onClear)
        TonalPillButton(primary, Modifier.weight(1.2f), onClick = onPrimary)
    }
}

@Composable
internal fun FilterChoiceChip(text: String, selected: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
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

/** A searchable list of one filter's choices, with launch counts, like the website's drop-downs. */
@Composable
private fun OptionListDialog(
    title: String,
    allLabel: String,
    options: List<FilterOption>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val shown = options.filter { search.isBlank() || it.label.contains(search.trim(), ignoreCase = true) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.8f).clip(RoundedCornerShape(28.dp)).background(SpacePalette.Raised).padding(top = 20.dp)
        ) {
            Text(title, Modifier.padding(horizontal = 20.dp), color = SpacePalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (options.size > 8) {
                PillSearchField(search, { search = it }, "Search ${title.lowercase()}", Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            }
            LazyColumn(Modifier.weight(1f).padding(top = 8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                if (search.isBlank()) {
                    item(key = "all") { OptionRow(allLabel, null, selected == null) { onSelect(null); onDismiss() } }
                }
                items(shown, key = { it.value }) { option ->
                    OptionRow(option.label, option.count, option.value == selected) { onSelect(option.value); onDismiss() }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp, bottom = 8.dp)) {
                Text("Cancel", color = SpacePalette.Accent)
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), color = SpacePalette.Text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        count?.let { Text("$it", color = SpacePalette.Secondary, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)) }
        if (selected) Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = SpacePalette.Accent, modifier = Modifier.padding(start = 8.dp).size(20.dp))
    }
}

/** A calendar for choosing a day or a range of days, returned as [from, to) in local time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LaunchDateRangeDialog(yearRange: IntRange, pastOnly: Boolean, onConfirm: (Long, Long) -> Unit, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val todayUtc = LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDateRangePickerState(
        yearRange = yearRange,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                if (pastOnly) utcTimeMillis <= todayUtc else utcTimeMillis >= todayUtc
            override fun isSelectableYear(year: Int) = year in yearRange
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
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
                        onConfirm(
                            first.atStartOfDay(zone).toInstant().toEpochMilli(),
                            last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        )
                    }
                    onDismiss()
                }
            ) { Text("Show launches") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
