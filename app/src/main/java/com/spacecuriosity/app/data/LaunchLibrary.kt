package com.spacecuriosity.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneOffset

/** One launch in the library's lists (a year of past launches, or the upcoming list). */
data class LibraryRow(
    val id: String,
    val name: String,
    val netMillis: Long,
    val precision: String?,
    val status: String?,
    /** success, failure or partial; null while upcoming or waiting for a result. */
    val outcome: String?,
    val pending: Boolean,
    /** Further out than the mirror's next 100: the date is the archive's and may have moved. */
    val snapshot: Boolean,
    val companyId: Int?,
    val company: String?,
    val companyAbbrev: String?,
    val rocket: String?,
    val mission: String?,
    val pad: String?,
    val location: String?,
    val country: String?,
    val imageUrl: String?,
    val slug: String?,
    /** The rocket configuration's id, the same id a company's fleet uses. */
    val rocketId: Int? = null
) {
    val articleUrl: String? get() = slug?.let { "${LaunchLibrary.ARTICLE_BASE}$it/" }

    /** The site shows a clock time for hour, minute and second precision. */
    val precise: Boolean get() = precision?.lowercase() in setOf("second", "minute", "hour")

    /** Listed as waiting for a result only because its placeholder date passed (see [LaunchDates]). */
    val notFlown: Boolean get() = pending && outcome == null && LaunchDates.isPlaceholder(precision)

    private val searchText: String by lazy {
        listOfNotNull(name, company, companyAbbrev, rocket, mission, pad, location, country).joinToString(" ").lowercase()
    }

    fun matches(tokens: List<String>): Boolean = tokens.all { searchText.contains(it) }
}

/** A launch company in the library's index, for the past-launch provider filter. */
data class CompanyOption(val id: Int, val name: String, val abbrev: String?, val flights: Int, val upcoming: Int) {
    val label: String get() = LaunchFormat.providerLabel(name, abbrev)
}

data class LibraryManifest(
    val generatedAt: String,
    val pastCount: Int,
    /** Year to a short hash of that year's file. */
    val years: Map<Int, String>,
    val upcomingSha: String?,
    val companiesSha: String?
)

data class FleetStats(
    val flights: Int,
    val success: Int,
    val failure: Int,
    val partial: Int,
    val firstMillis: Long?,
    val lastMillis: Long?,
    val nextMillis: Long?,
    val upcoming: Int
)

data class FleetRocket(
    val id: Int?,
    val name: String,
    val fullName: String,
    val family: String?,
    val imageUrl: String?,
    val stats: FleetStats
)

/** One rocket's launches: still to come (soonest first) and flown (newest first). */
data class RocketLaunches(val upcoming: List<LibraryRow>, val past: List<LibraryRow>)

data class FleetSite(
    val name: String,
    val location: String?,
    val country: String?,
    val latitude: Double?,
    val longitude: Double?,
    val stats: FleetStats
)

/** A company's file in the library: every rocket and launch site it has used, from 1957 on. */
data class LibraryCompany(
    val provider: ProviderInfo,
    val logoUrl: String?,
    val totals: FleetStats,
    val launchesThisYear: Int,
    val year: Int,
    val upcomingIds: List<String>,
    val rockets: List<FleetRocket>,
    val sites: List<FleetSite>
)

/** Pure parsing, kept apart from the network so it can be unit tested. */
internal object LibraryParser {
    fun manifest(json: String): LibraryManifest {
        val root = JSONObject(json)
        require(root.optInt("schema") == 1) { "Unsupported launch library schema" }
        val past = root.getJSONObject("past")
        val yearsJson = past.getJSONObject("years")
        val years = yearsJson.keys().asSequence().mapNotNull { key ->
            val year = key.toIntOrNull() ?: return@mapNotNull null
            year to yearsJson.getJSONObject(key).optString("sha")
        }.toMap()
        return LibraryManifest(
            generatedAt = root.optString("generated_at_utc"),
            pastCount = past.optInt("count"),
            years = years,
            upcomingSha = root.optJSONObject("upcoming")?.text("sha"),
            companiesSha = root.optJSONObject("companies")?.text("sha")
        )
    }

    fun rows(json: String): List<LibraryRow> {
        val launches = JSONObject(json).optJSONArray("launches") ?: return emptyList()
        return (0 until launches.length()).mapNotNull { index -> row(launches.optJSONObject(index)) }
    }

    private fun row(item: JSONObject?): LibraryRow? {
        item ?: return null
        val id = item.text("id") ?: return null
        val name = item.text("name") ?: return null
        val net = IsoTime.parseMillis(item.text("net")) ?: return null
        return LibraryRow(
            id = id, name = name, netMillis = net,
            precision = item.text("precision"), status = item.text("status"),
            outcome = item.text("outcome"), pending = item.optBoolean("pending"),
            snapshot = item.optBoolean("snapshot"),
            companyId = item.optInt("company_id").takeIf { it > 0 },
            company = item.text("company"), companyAbbrev = item.text("company_abbrev"),
            rocket = item.text("rocket"), mission = item.text("mission"),
            pad = item.text("pad"), location = item.text("location"), country = item.text("country"),
            imageUrl = item.text("image")?.takeIf { it.startsWith("https://") },
            slug = item.text("slug")?.takeIf { it.matches(Regex("[a-z0-9-]+")) },
            rocketId = item.optInt("rocket_id").takeIf { it > 0 }
        )
    }

    fun companyIndex(json: String): List<CompanyOption> {
        val companies = JSONObject(json).optJSONArray("companies") ?: return emptyList()
        return (0 until companies.length()).mapNotNull { index ->
            val item = companies.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optInt("id").takeIf { it > 0 } ?: return@mapNotNull null
            CompanyOption(
                id = id,
                name = item.text("name") ?: return@mapNotNull null,
                abbrev = item.text("abbrev"),
                flights = item.optInt("flights"),
                upcoming = item.optInt("upcoming")
            )
        }
    }

    fun company(json: String): LibraryCompany? {
        val root = JSONObject(json)
        val info = root.optJSONObject("company") ?: return null
        val name = info.text("name") ?: return null
        val launches = root.optJSONObject("launches") ?: JSONObject()
        val provider = ProviderInfo(
            name = name,
            abbrev = info.text("abbrev"),
            type = info.text("type"),
            countries = info.text("country"),
            foundingYear = info.text("founding_year")?.toIntOrNull(),
            logoUrl = info.text("logo"),
            id = info.optInt("id").takeIf { it > 0 },
            description = info.text("description"),
            administrator = info.text("administrator"),
            spacecraftNames = info.text("spacecraft")?.split('|', ',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
            totalLaunches = launches.optInt("flights").takeIf { it > 0 },
            websiteUrl = info.text("info_url")?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
            wikiUrl = info.text("wiki_url")?.takeIf { it.startsWith("https://") },
            imageUrl = info.text("image")
        )
        return LibraryCompany(
            provider = provider,
            logoUrl = info.text("logo"),
            totals = stats(launches),
            launchesThisYear = launches.optInt("this_year"),
            year = launches.optInt("year"),
            upcomingIds = root.optJSONArray("upcoming").strings(),
            rockets = root.optJSONArray("rockets").objects().mapNotNull { rocket ->
                val full = rocket.text("full_name") ?: rocket.text("name") ?: return@mapNotNull null
                FleetRocket(
                    id = rocket.optInt("id").takeIf { it > 0 },
                    name = rocket.text("name") ?: full,
                    fullName = full,
                    family = rocket.text("family"),
                    imageUrl = rocket.text("image")?.takeIf { it.startsWith("https://") },
                    stats = stats(rocket)
                )
            },
            sites = root.optJSONArray("sites").objects().mapNotNull { site ->
                FleetSite(
                    name = site.text("name") ?: return@mapNotNull null,
                    location = site.text("location"),
                    country = site.text("country"),
                    latitude = site.optDouble("latitude").takeIf { !it.isNaN() },
                    longitude = site.optDouble("longitude").takeIf { !it.isNaN() },
                    stats = stats(site)
                )
            }
        )
    }

    private fun stats(obj: JSONObject) = FleetStats(
        flights = obj.optInt("flights"), success = obj.optInt("success"),
        failure = obj.optInt("failure"), partial = obj.optInt("partial"),
        firstMillis = IsoTime.parseMillis(obj.text("first")),
        lastMillis = IsoTime.parseMillis(obj.text("last")),
        nextMillis = IsoTime.parseMillis(obj.text("next")),
        upcoming = obj.optInt("upcoming")
    )

    private fun JSONObject.text(key: String): String? =
        if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun JSONArray?.objects(): List<JSONObject> =
        this?.let { array -> (0 until array.length()).mapNotNull { array.optJSONObject(it) } }.orEmpty()

    private fun JSONArray?.strings(): List<String> =
        this?.let { array -> (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) } }.orEmpty()
}

/** How a rocket or site is labelled on a company page. */
object FleetStatus {
    private const val ACTIVE_YEARS = 2L

    fun label(stats: FleetStats, nowMillis: Long): String = when {
        stats.flights == 0 && stats.upcoming > 0 -> "First flight coming"
        isActive(stats, nowMillis) -> "Active"
        stats.lastMillis != null -> "Inactive · last flew ${Instant.ofEpochMilli(stats.lastMillis).atZone(ZoneOffset.UTC).year}"
        else -> "Inactive"
    }

    /**
     * Launch Library files upcoming flights under a rocket's plain name ("Starship") until their version is announced,
     * next to the named versions that have flown ("Starship V3"). Such an entry is not a new rocket.
     */
    fun versionPending(rocket: FleetRocket, fleet: List<FleetRocket>): Boolean =
        rocket.stats.flights == 0 && rocket.fullName == rocket.name &&
            fleet.any { it !== rocket && it.name == rocket.name && it.fullName != it.name && it.stats.flights > 0 }

    /** The line under a rocket's name on a company page: its launches, or what is coming. */
    fun tileLine(rocket: FleetRocket, fleet: List<FleetRocket>, nowMillis: Long): String {
        val flights = rocket.stats.flights
        return when {
            flights > 0 -> "${String.format(java.util.Locale.US, "%,d", flights)} ${if (flights == 1) "launch" else "launches"}"
            versionPending(rocket, fleet) ->
                if (rocket.stats.upcoming > 0) "${rocket.stats.upcoming} upcoming · version not announced" else "Version not announced"
            else -> label(rocket.stats, nowMillis)
        }
    }

    /** Has a launch coming, or flew in the last two years. */
    fun isActive(stats: FleetStats, nowMillis: Long): Boolean {
        if (stats.upcoming > 0) return true
        val last = stats.lastMillis ?: return false
        return nowMillis - last <= ACTIVE_YEARS * 365L * 24 * 3600 * 1000
    }
}

/**
 * Every past and upcoming launch, published by SpaceCuriosity's AWS launch library
 * (data.spacecuriosity.com/launches/library/). Reading it costs nothing on the website's server and
 * never touches the Launch Library allowance. Files are kept on the phone and only fetched again
 * when the manifest says they changed.
 */
object LaunchLibrary {
    const val BASE = "https://data.spacecuriosity.com/launches/library/"
    const val ARTICLE_BASE = "https://www.spacecuriosity.com/launches/"
    const val PAGE_SIZE = 24
    private const val MANIFEST_TTL_MS = 5 * 60 * 1000L
    private const val COMPANY_TTL_MS = 60 * 60 * 1000L
    private val uuid = Regex("^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$")

    @Volatile private var directory: File? = null
    @Volatile private var manifestCache: Pair<LibraryManifest, Long>? = null
    private val yearCache = java.util.concurrent.ConcurrentHashMap<Int, Pair<String, List<LibraryRow>>>()
    /** Launches left out of each year's list, so the total can leave them out too. */
    private val notFlownCount = java.util.concurrent.ConcurrentHashMap<Int, Int>()
    @Volatile private var upcomingCache: Pair<String, List<LibraryRow>>? = null
    @Volatile private var indexCache: Pair<String, List<CompanyOption>>? = null

    fun attach(context: Context) {
        directory = File(context.applicationContext.filesDir, "launch-library").apply { mkdirs() }
    }

    suspend fun manifest(forceRefresh: Boolean = false): LibraryManifest = withContext(Dispatchers.IO) {
        manifestCache?.takeIf { !forceRefresh && System.currentTimeMillis() - it.second < MANIFEST_TTL_MS }?.let {
            return@withContext it.first
        }
        val text = runCatching { get("manifest.json") }
            .onSuccess { body -> write("manifest.json", body) }
            .getOrElse { error -> read("manifest.json") ?: throw error }
        LibraryParser.manifest(text).also { manifestCache = it to System.currentTimeMillis() }
    }

    suspend fun pastYear(year: Int, sha: String): List<LibraryRow> = withContext(Dispatchers.IO) {
        yearCache[year]?.takeIf { it.first == sha }?.let { return@withContext it.second }
        val (notFlown, rows) = LibraryParser.rows(cachedFile("past-$year", sha, "past/$year.json")).partition { it.notFlown }
        notFlownCount[year] = notFlown.size
        yearCache[year] = sha to rows
        rows
    }

    /** Every past launch, newest first. The first call downloads about 70 small files, then they stay on the phone. */
    suspend fun allPast(forceRefresh: Boolean = false): List<LibraryRow> = years(manifest(forceRefresh)) { true }

    /** The chosen years' launches, newest first, read in parallel. */
    private suspend fun years(manifest: LibraryManifest, include: (Int) -> Boolean): List<LibraryRow> {
        val gate = Semaphore(6)
        return coroutineScope {
            manifest.years.entries.filter { include(it.key) }.sortedByDescending { it.key }.map { (year, sha) ->
                async { gate.withPermit { pastYear(year, sha) } }
            }.awaitAll().flatMap { it.asReversed() }
        }
    }

    private fun utcYear(millis: Long): Int = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).year

    /** "other" is the website's "Other / unconfirmed": no confirmed result. */
    internal fun outcomeMatches(row: LibraryRow, outcome: String): Boolean = when (outcome) {
        "" -> true
        "other" -> row.outcome == null
        else -> row.outcome == outcome
    }

    /**
     * One page of past launches, newest first. Without a search only the newest years are read; a date
     * range reads only its own years; a search or a result filter reads every year.
     * [fromMillis] is inclusive and [toMillis] exclusive.
     */
    suspend fun pastPage(
        page: Int,
        query: String,
        outcome: String,
        forceRefresh: Boolean,
        fromMillis: Long? = null,
        toMillis: Long? = null,
        providerId: Int? = null,
        oldestFirst: Boolean = false
    ): PastLaunchPage {
        val manifest = manifest(forceRefresh)
        val wanted = page.coerceAtLeast(1) * PAGE_SIZE
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        val ranged = fromMillis != null || toMillis != null
        val filtered = tokens.isNotEmpty() || outcome.isNotBlank() || ranged || providerId != null
        val rows: List<LibraryRow>
        val total: Int
        if (!filtered) {
            val collected = mutableListOf<LibraryRow>()
            val years = manifest.years.entries.sortedBy { it.key }.let { if (oldestFirst) it else it.asReversed() }
            for ((year, sha) in years) {
                val yearRows = pastYear(year, sha)
                collected += if (oldestFirst) yearRows else yearRows.asReversed()
                if (collected.size >= wanted) break
            }
            rows = collected
            total = manifest.pastCount - notFlownCount.values.sum()
        } else {
            // A day either side of the range covers launches near midnight in other time zones.
            val firstYear = fromMillis?.let { utcYear(it - 86_400_000L) } ?: Int.MIN_VALUE
            val lastYear = toMillis?.let { utcYear(it + 86_400_000L) } ?: Int.MAX_VALUE
            rows = years(manifest) { it in firstYear..lastYear }.filter { row ->
                (fromMillis == null || row.netMillis >= fromMillis) &&
                    (toMillis == null || row.netMillis < toMillis) &&
                    (providerId == null || row.companyId == providerId) &&
                    outcomeMatches(row, outcome) && row.matches(tokens)
            }.let { if (oldestFirst) it.asReversed() else it }
            total = rows.size
        }
        val start = (page.coerceAtLeast(1) - 1) * PAGE_SIZE
        return PastLaunchPage(
            launches = rows.drop(start).take(PAGE_SIZE).map(::toPastLaunch),
            total = total,
            hasMore = start + PAGE_SIZE < total,
            page = page.coerceAtLeast(1)
        )
    }

    /**
     * Every launch of one company's rocket, for its card on the company page. Matches on the rocket's id (its name
     * when a row has none) and reads only the years the rocket flew. A launch waiting for its result stays with the
     * flown ones rather than appearing twice.
     */
    suspend fun rocketLaunches(companyId: Int?, rocketId: Int?, rocketName: String): RocketLaunches = withContext(Dispatchers.IO) {
        fun mine(row: LibraryRow): Boolean =
            (companyId == null || row.companyId == companyId) &&
                (if (rocketId != null && row.rocketId != null) row.rocketId == rocketId else row.rocket.equals(rocketName, ignoreCase = true))
        val stats = companyId?.let { company("id:$it") }?.rockets
            ?.firstOrNull { (rocketId != null && it.id == rocketId) || it.fullName.equals(rocketName, ignoreCase = true) }?.stats
        val first = stats?.firstMillis?.let(::utcYear)
        val last = stats?.lastMillis?.let(::utcYear)
        val past = when {
            stats != null && stats.flights == 0 -> emptyList()
            first != null && last != null -> years(manifest()) { it in first..last }.filter(::mine)
            else -> years(manifest()) { true }.filter(::mine)
        }
        val flown = past.mapTo(HashSet()) { it.id }
        val coming = runCatching { upcoming() }.getOrDefault(emptyList())
            .filter { mine(it) && it.id !in flown }.sortedBy { it.netMillis }
        RocketLaunches(coming, past)
    }

    /** The upcoming list this process already loaded, without any request. */
    fun peekUpcoming(): List<LibraryRow> = upcomingCache?.second.orEmpty()

    /** Every upcoming launch, soonest first, including those beyond the live feed's 100. */
    suspend fun upcoming(forceRefresh: Boolean = false): List<LibraryRow> = withContext(Dispatchers.IO) {
        val sha = manifest(forceRefresh).upcomingSha.orEmpty()
        upcomingCache?.takeIf { it.first == sha && sha.isNotEmpty() }?.let { return@withContext it.second }
        LibraryParser.rows(cachedFile("upcoming", sha, "upcoming.json")).sortedBy { it.netMillis }
            .also { upcomingCache = sha to it }
    }

    /** The full record of any launch, past or upcoming, in the shape [LaunchDetailParser.parse] reads. */
    suspend fun launch(id: String): Pair<JSONObject, String?>? = withContext(Dispatchers.IO) {
        if (!uuid.matches(id)) return@withContext null
        runCatching {
            val root = JSONObject(get("launch/$id.json"))
            val record = root.optJSONObject("record") ?: return@runCatching null
            val slug = root.optString("slug").takeIf { it.matches(Regex("[a-z0-9-]+")) }
            record to slug?.let { "$ARTICLE_BASE$it/" }
        }.getOrNull()
    }

    suspend fun company(key: String): LibraryCompany? = withContext(Dispatchers.IO) {
        val id = key.removePrefix("id:").toIntOrNull() ?: companyIdByName(key.removePrefix("name:")) ?: return@withContext null
        val name = "company-$id.json"
        val cached = directory?.let { File(it, name) }?.takeIf {
            it.isFile && System.currentTimeMillis() - it.lastModified() < COMPANY_TTL_MS
        }?.readText()
        val text = cached ?: runCatching { get("companies/$id.json") }
            .onSuccess { write(name, it) }
            .getOrElse { read(name) ?: return@withContext null }
        runCatching { LibraryParser.company(text) }.getOrNull()
    }

    private suspend fun companyIdByName(name: String): Int? {
        if (name.isBlank()) return null
        val index = companyOptions().ifEmpty { return null }
        return index.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.id
    }

    /** Every company in the archive, A to Z, for the provider filter. */
    suspend fun companyOptions(): List<CompanyOption> = withContext(Dispatchers.IO) {
        val sha = runCatching { manifest().companiesSha.orEmpty() }.getOrDefault("")
        val index = indexCache?.takeIf { it.first == sha && sha.isNotEmpty() }?.second
            ?: runCatching { LibraryParser.companyIndex(cachedFile("companies-index", sha, "companies/index.json")) }
                .getOrNull()?.also { indexCache = sha to it }
            ?: emptyList()
        index.sortedBy { it.label.lowercase() }
    }

    fun toPastLaunch(row: LibraryRow) = PastLaunch(
        id = row.id,
        name = row.name,
        provider = row.company.orEmpty(),
        rocket = row.rocket.orEmpty(),
        pad = row.pad.orEmpty(),
        launchAtMillis = row.netMillis,
        precise = row.precise,
        status = row.status.orEmpty(),
        outcome = row.outcome ?: "other",
        location = row.location.orEmpty(),
        imageUrl = row.imageUrl,
        detailUrl = row.articleUrl
    )

    /** A file named by its manifest hash: read from the phone when the hash matches, else downloaded. */
    private fun cachedFile(stem: String, sha: String, path: String): String {
        val dir = directory
        val name = if (sha.isNotEmpty()) "$stem-$sha.json" else "$stem.json"
        if (sha.isNotEmpty()) dir?.let { File(it, name) }?.takeIf { it.isFile }?.let { return it.readText() }
        return runCatching { get(path) }.onSuccess { body ->
            write(name, body)
            dir?.listFiles { file -> file.name.startsWith("$stem-") && file.name != name }?.forEach { it.delete() }
        }.getOrElse { error ->
            dir?.listFiles { file -> file.name.startsWith("$stem-") || file.name == "$stem.json" }
                ?.maxByOrNull { it.lastModified() }?.readText() ?: throw error
        }
    }

    private fun read(name: String): String? =
        directory?.let { File(it, name) }?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

    private fun write(name: String, body: String) {
        directory?.let { dir -> runCatching { File(dir, name).writeText(body) } }
    }

    private fun get(path: String): String {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("The launch library returned $code")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
