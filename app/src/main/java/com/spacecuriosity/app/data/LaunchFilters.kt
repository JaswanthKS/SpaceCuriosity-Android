package com.spacecuriosity.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** One upcoming launch, from the live feed or the launch library, with what the filters look at. */
data class UpcomingEntry(
    val id: String,
    val timeMillis: Long,
    val name: String,
    val provider: String?,
    val providerAbbrev: String?,
    val rocket: String?,
    val site: String?,
    val location: String?,
    val country: String?,
    val status: String,
    /** normal, uncertain, paused or cancelled, as the website groups statuses. */
    val kind: String,
    /** Set for the next 100, which open with their live countdown row. */
    val feed: UpcomingLaunch?,
    /** Set for launches further out than the live feed. */
    val row: LibraryRow?,
    val zone: ZoneId = ZoneId.systemDefault()
) {
    val providerLabel: String? get() = provider?.let { LaunchFormat.providerLabel(it, providerAbbrev) }
    val precision: String? get() = if (feed != null) feed.precision else row?.precision
    /** A day or a year has no time of day, so a time zone must not move it into the year before. */
    val year: Int
        get() = Instant.ofEpochMilli(timeMillis)
            .atZone(if (LaunchDates.isPlaceholder(precision) || LaunchDates.isDayOnly(precision)) ZoneOffset.UTC else zone).year

    internal val searchText: String by lazy {
        listOfNotNull(name, provider, providerAbbrev, rocket, site, location, country, row?.mission)
            .joinToString(" ").lowercase()
    }
}

/** The website's schedule filters: provider, rocket, launch site, country, year, status, dates and sort. */
data class UpcomingFilters(
    val provider: String? = null,
    val rocket: String? = null,
    val site: String? = null,
    val country: String? = null,
    val year: Int? = null,
    val kind: String = "",
    /** Inclusive start and exclusive end, in milliseconds. */
    val from: Long? = null,
    val to: Long? = null,
    /** soonest, latest or provider. */
    val sort: String = SOONEST
) {
    val activeCount: Int
        get() = listOf(provider, rocket, site, country, year).count { it != null } +
            (if (kind.isNotEmpty()) 1 else 0) + (if (from != null || to != null) 1 else 0) + (if (sort != SOONEST) 1 else 0)

    companion object {
        const val SOONEST = "soonest"
        const val LATEST = "latest"
        const val PROVIDER = "provider"
    }
}

/** The website's archive filters: provider, year (with an optional month here), result, dates and sort. */
data class PastFilters(
    val providerId: Int? = null,
    val providerName: String? = null,
    val year: Int? = null,
    val month: Int? = null,
    val from: Long? = null,
    val to: Long? = null,
    /** success, failure, partial, other (no confirmed result) or blank for all. */
    val outcome: String = "",
    val oldestFirst: Boolean = false
) {
    val activeCount: Int
        get() = (if (providerId != null) 1 else 0) + (if (year != null || from != null || to != null) 1 else 0) +
            (if (outcome.isNotEmpty()) 1 else 0) + (if (oldestFirst) 1 else 0)
}

data class FilterOption(val value: String, val label: String, val count: Int)

object LaunchFilters {
    /** The website's status groups (SC_Launch_Schedule::status_kind). */
    fun statusKind(status: String?): String {
        val value = status.orEmpty().lowercase()
        if (listOf("cancel", "aborted", "abandon").any { it in value }) return "cancelled"
        if (listOf("scrub", "hold", "postpon", "delay").any { it in value }) return "paused"
        if (Regex("\\btbd\\b|to be determined|\\btbc\\b|to be confirmed").containsMatchIn(value)) return "uncertain"
        return "normal"
    }

    /**
     * Every upcoming launch in one list. Feed launches take their company, rocket and site from the
     * library's copy of the same launch, or from their own record when the library has not caught up.
     */
    fun entries(
        launches: List<UpcomingLaunch>,
        library: List<LibraryRow>,
        further: List<LibraryRow>,
        detailFor: (String) -> LaunchDetail?,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<UpcomingEntry> {
        val byId = library.associateBy { it.id }
        val fromFeed = launches.map { launch ->
            val row = byId[launch.id]
            val detail = if (row == null) detailFor(launch.id) else null
            UpcomingEntry(
                id = launch.id,
                timeMillis = launch.launchAtMillis,
                name = launch.title,
                provider = row?.company ?: detail?.provider?.name,
                providerAbbrev = row?.companyAbbrev ?: detail?.provider?.abbrev,
                rocket = row?.rocket ?: detail?.rocket?.name,
                site = row?.pad ?: detail?.pad?.name,
                location = row?.location ?: detail?.pad?.location,
                country = row?.country,
                status = launch.status,
                kind = statusKind(launch.status),
                feed = launch,
                row = null,
                zone = zone
            )
        }
        val fromLibrary = further.map { row ->
            UpcomingEntry(
                id = row.id, timeMillis = row.netMillis, name = row.name,
                provider = row.company, providerAbbrev = row.companyAbbrev, rocket = row.rocket,
                site = row.pad, location = row.location, country = row.country,
                status = row.status.orEmpty(), kind = statusKind(row.status),
                feed = null, row = row, zone = zone
            )
        }
        return fromFeed + fromLibrary
    }

    fun apply(
        entries: List<UpcomingEntry>, query: String, filters: UpcomingFilters, nowMillis: Long = System.currentTimeMillis()
    ): List<UpcomingEntry> {
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        val matches = entries.filter { entry ->
            (filters.provider == null || entry.provider == filters.provider) &&
                (filters.rocket == null || entry.rocket == filters.rocket) &&
                (filters.site == null || entry.site == filters.site) &&
                (filters.country == null || entry.country == filters.country) &&
                (filters.year == null || entry.year == filters.year) &&
                (filters.kind.isEmpty() || entry.kind == filters.kind) &&
                (filters.from == null || entry.timeMillis >= filters.from) &&
                (filters.to == null || entry.timeMillis < filters.to) &&
                tokens.all { entry.searchText.contains(it) }
        }
        return when (filters.sort) {
            UpcomingFilters.LATEST -> matches.sortedByDescending { it.timeMillis }
            UpcomingFilters.PROVIDER -> matches.sortedWith(
                compareBy<UpcomingEntry>({ it.providerLabel?.lowercase() ?: "￿" }, { it.timeMillis })
            )
            // Launches whose placeholder date has passed have no date, so they follow every dated one.
            else -> matches.sortedWith(
                compareBy<UpcomingEntry>({ LaunchDates.isUndated(it.timeMillis, it.precision, nowMillis) }, { it.timeMillis })
            )
        }
    }

    /** The choices for one filter, with how many launches each has, A to Z. */
    fun options(entries: List<UpcomingEntry>, value: (UpcomingEntry) -> String?, label: (UpcomingEntry) -> String? = value): List<FilterOption> =
        entries.mapNotNull { entry -> value(entry)?.let { it to (label(entry) ?: it) } }
            .groupingBy { it }.eachCount()
            .map { (pair, count) -> FilterOption(pair.first, pair.second, count) }
            .sortedBy { it.label.lowercase() }
}
