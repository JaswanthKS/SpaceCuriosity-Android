package com.spacecuriosity.app.data

import java.time.Instant
import java.time.ZoneId

/**
 * One launch company: its upcoming launches from the live feed, and its whole history (every rocket and
 * launch site since its first launch) from the AWS launch library.
 */
data class AgencyProfile(
    val provider: ProviderInfo,
    val heroImageUrl: String?,
    /** Launches so far this calendar year, when the next launch of the year says which number it is. */
    val launchesThisYear: Int?,
    val year: Int,
    val rockets: List<RocketInfo>,
    val spacecraft: List<String>,
    val sites: List<PadInfo>,
    /** Launches still to come (or awaiting a result), soonest first. */
    val upcoming: List<LaunchDetail>,
    /** Every rocket the company has flown or has scheduled, from the launch library. */
    val fleet: List<FleetRocket> = emptyList(),
    /** Every launch site it has used, from the launch library. */
    val fleetSites: List<FleetSite> = emptyList(),
    /** Its launches planned beyond the live feed's 100, from the launch library. */
    val later: List<LibraryRow> = emptyList()
)

object AgencyBuilder {
    fun matches(provider: ProviderInfo?, key: String): Boolean {
        if (provider == null) return false
        if (provider.key == key) return true
        return key.startsWith("name:") && provider.name.equals(key.removePrefix("name:"), ignoreCase = true)
    }

    fun build(key: String, launches: List<LaunchDetail>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): AgencyProfile? {
        val mine = launches.filter { matches(it.provider, key) }.sortedBy { it.netMillis ?: Long.MAX_VALUE }
        if (mine.isEmpty()) return null
        // Prefer the record with the most company details (every launch carries a copy).
        val provider = mine.mapNotNull { it.provider }.maxByOrNull { info ->
            listOf(info.description, info.websiteUrl, info.logoUrl, info.totalLaunches).count { it != null }
        } ?: return null
        val upcoming = mine.filter { LaunchClock.outcomeOf(it.statusName, it.statusAbbrev) == null }
        val year = Instant.ofEpochMilli(nowMillis).atZone(zone).year

        // Launch Library numbers each launch within the company's year ("61st CASC launch of 2026").
        // The first one still ahead this year, minus itself, is how many have flown so far.
        val nextThisYear = upcoming.firstOrNull { launch ->
            val net = launch.netMillis ?: return@firstOrNull false
            net >= nowMillis && Instant.ofEpochMilli(net).atZone(zone).year == year
        }
        val launchesThisYear = nextThisYear?.counts?.providerThisYear?.minus(1)?.takeIf { it > 0 }

        val rockets = mine.mapNotNull { it.rocket }.distinctBy { it.name.lowercase() }
        val spacecraft = provider.spacecraftNames.ifEmpty {
            mine.flatMap { it.spacecraft }.mapNotNull { it.name }.distinct()
        }
        val sites = mine.mapNotNull { it.pad }.distinctBy { "${it.name}|${it.location}".lowercase() }
        val hero = rockets.firstOrNull { it.imageUrl != null }?.imageUrl
            ?: upcoming.firstOrNull { it.imageUrl != null }?.imageUrl
            ?: provider.imageUrl?.takeIf { it != provider.logoUrl }

        return AgencyProfile(
            provider = provider,
            heroImageUrl = hero,
            launchesThisYear = launchesThisYear,
            year = year,
            rockets = rockets,
            spacecraft = spacecraft,
            sites = sites,
            upcoming = upcoming
        )
    }

    /** Adds the company's history from the launch library; works for companies with nothing scheduled too. */
    fun combine(
        key: String,
        launches: List<LaunchDetail>,
        company: LibraryCompany?,
        upcomingRows: List<LibraryRow>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): AgencyProfile? {
        val fromFeed = build(key, launches, nowMillis, zone)
        company ?: return fromFeed
        val year = Instant.ofEpochMilli(nowMillis).atZone(zone).year
        val provider = fromFeed?.provider?.let { feed ->
            val library = company.provider
            feed.copy(
                id = feed.id ?: library.id,
                abbrev = feed.abbrev ?: library.abbrev,
                type = feed.type ?: library.type,
                countries = feed.countries ?: library.countries,
                logoUrl = feed.logoUrl ?: library.logoUrl,
                foundingYear = feed.foundingYear ?: library.foundingYear,
                description = feed.description ?: library.description,
                administrator = feed.administrator ?: library.administrator,
                spacecraftNames = feed.spacecraftNames.ifEmpty { library.spacecraftNames },
                totalLaunches = feed.totalLaunches ?: library.totalLaunches,
                websiteUrl = feed.websiteUrl ?: library.websiteUrl,
                wikiUrl = feed.wikiUrl ?: library.wikiUrl,
                imageUrl = feed.imageUrl ?: library.imageUrl
            )
        } ?: company.provider
        val inFeed = fromFeed?.upcoming.orEmpty().mapTo(HashSet()) { it.id }
        val later = upcomingRows
            .filter { it.companyId != null && it.companyId == company.provider.id && it.id !in inFeed && it.netMillis >= nowMillis }
            .sortedBy { it.netMillis }
        val hero = fromFeed?.heroImageUrl
            ?: company.rockets.firstOrNull { it.imageUrl != null && FleetStatus.isActive(it.stats, nowMillis) }?.imageUrl
            ?: company.rockets.firstOrNull { it.imageUrl != null }?.imageUrl
            ?: provider.imageUrl?.takeIf { it != provider.logoUrl }
        return AgencyProfile(
            provider = provider,
            heroImageUrl = hero,
            // The library counts this year's launches directly from the archive.
            launchesThisYear = if (company.year == year) company.launchesThisYear.takeIf { it > 0 } else fromFeed?.launchesThisYear,
            year = year,
            rockets = fromFeed?.rockets.orEmpty(),
            spacecraft = fromFeed?.spacecraft ?: provider.spacecraftNames,
            sites = fromFeed?.sites.orEmpty(),
            upcoming = fromFeed?.upcoming.orEmpty(),
            fleet = company.rockets,
            fleetSites = company.sites,
            later = later
        )
    }
}
