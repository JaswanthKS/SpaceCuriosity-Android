package com.spacecuriosity.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/** How exactly Launch Library knows the liftoff time. */
enum class TimePrecision { EXACT, HOUR, DAY, COARSE }

enum class LaunchOutcome { SUCCESS, PARTIAL, FAILURE }

data class MissionInfo(
    val name: String?,
    val type: String?,
    /** Null when Launch Library has no real description yet ("Details TBD."). */
    val description: String?,
    val orbit: String?
)

data class ProviderInfo(
    val name: String,
    val abbrev: String?,
    val type: String?,
    val countries: String?,
    val logoUrl: String?,
    val foundingYear: Int?,
    val id: Int? = null,
    val description: String? = null,
    /** As Launch Library writes it, for example "CEO: Elon Musk". */
    val administrator: String? = null,
    val spacecraftNames: List<String> = emptyList(),
    val totalLaunches: Int? = null,
    val successfulLaunches: Int? = null,
    val consecutiveSuccesses: Int? = null,
    val websiteUrl: String? = null,
    val wikiUrl: String? = null,
    val imageUrl: String? = null
) {
    /** Short name for chips and lines, matching the launch alerts: "SpaceX", "Rocket Lab", "CASC". */
    val label: String get() = LaunchFormat.providerLabel(name, abbrev)

    /** Identifies the company across launches: its Launch Library id, or its name when there is none. */
    val key: String get() = id?.let { "id:$it" } ?: "name:$name"
}

data class RocketInfo(
    val name: String,
    val imageUrl: String?,
    val active: Boolean?,
    /** "yyyy-mm-dd" as supplied. */
    val maidenFlight: String?,
    val totalLaunches: Int?,
    val successfulLaunches: Int?,
    val consecutiveSuccesses: Int?,
    val lengthMeters: Double?,
    val diameterMeters: Double?,
    val launchMassTonnes: Double?,
    val thrustKiloNewtons: Double?,
    val leoCapacityKg: Double?,
    val gtoCapacityKg: Double?,
    val stages: Int?
)

data class BoosterInfo(
    val serial: String?,
    val type: String?,
    val flightNumber: Int?,
    val reused: Boolean?,
    val landingAttempt: Boolean?,
    val landingSuccess: Boolean?,
    val landingLocation: String?,
    val landingType: String?
)

data class CrewMember(val name: String, val role: String?)

data class SpacecraftInfo(
    val name: String?,
    val destination: String?,
    val crew: List<CrewMember>
)

data class PadInfo(
    val name: String,
    val location: String?,
    val latitude: Double?,
    val longitude: Double?,
    val mapImageUrl: String?,
    val mapUrl: String?,
    val wikiUrl: String?,
    val totalLaunches: Int?
)

data class LaunchCounts(
    val orbitalThisYear: Int? = null,
    val orbitalAllTime: Int? = null,
    val providerThisYear: Int? = null,
    val providerAllTime: Int? = null,
    val padAllTime: Int? = null,
    val locationAllTime: Int? = null
) {
    val isEmpty: Boolean
        get() = listOf(orbitalThisYear, orbitalAllTime, providerThisYear, providerAllTime, padAllTime, locationAllTime)
            .all { it == null || it <= 0 }
}

data class VideoLink(val url: String, val title: String?, val publisher: String?, val live: Boolean, val priority: Int)

/** One launch as read from the AWS copy of the Launch Library 2 "detailed" record. */
data class LaunchDetail(
    val id: String,
    val name: String,
    val rocketName: String,
    val missionName: String?,
    val statusName: String,
    val statusAbbrev: String,
    val netMillis: Long?,
    val precision: TimePrecision,
    val windowStartMillis: Long?,
    val windowEndMillis: Long?,
    val webcastLive: Boolean,
    val imageUrl: String?,
    val mission: MissionInfo?,
    val provider: ProviderInfo?,
    val rocket: RocketInfo?,
    val boosters: List<BoosterInfo>,
    val spacecraft: List<SpacecraftInfo>,
    val pad: PadInfo?,
    val counts: LaunchCounts,
    val videos: List<VideoLink>,
    val lastUpdatedMillis: Long?,
    /** Launch Library's own name for [precision], such as Quarter 1. */
    val precisionName: String? = null
)

/**
 * Reads launch records from the feed the app already downloads. Nothing here calls Launch Library:
 * [slim] keeps only the fields the launch screen shows, so each launch is held in memory (and saved
 * on the phone) as a few kilobytes instead of the whole record.
 */
object LaunchDetailParser {
    private val VIDEO: Map<String, Any?> = mapOf(
        "url" to null, "title" to null, "publisher" to null, "priority" to null, "live" to null
    )
    private val IMAGE: Map<String, Any?> = mapOf("image_url" to null, "credit" to null)
    private val NAME: Map<String, Any?> = mapOf("name" to null, "abbrev" to null)

    private val SPEC: Map<String, Any?> = mapOf(
        "id" to null, "name" to null, "last_updated" to null, "net" to null,
        "window_start" to null, "window_end" to null, "webcast_live" to null,
        "status" to NAME,
        "net_precision" to NAME,
        "image" to IMAGE,
        "launch_service_provider" to mapOf(
            "id" to null, "name" to null, "abbrev" to null, "founding_year" to null,
            "description" to null, "administrator" to null, "spacecraft" to null,
            "total_launch_count" to null, "successful_launches" to null,
            "consecutive_successful_launches" to null, "info_url" to null, "wiki_url" to null,
            "type" to NAME, "country" to NAME, "logo" to IMAGE, "image" to IMAGE
        ),
        "rocket" to mapOf(
            "configuration" to mapOf(
                "name" to null, "full_name" to null, "active" to null, "image" to IMAGE,
                "length" to null, "diameter" to null, "launch_mass" to null, "to_thrust" to null,
                "leo_capacity" to null, "gto_capacity" to null, "max_stage" to null, "maiden_flight" to null,
                "total_launch_count" to null, "successful_launches" to null,
                "consecutive_successful_launches" to null
            ),
            "launcher_stage" to mapOf(
                "type" to null, "reused" to null, "launcher_flight_number" to null,
                "launcher" to mapOf("serial_number" to null, "flights" to null, "is_placeholder" to null),
                "landing" to mapOf(
                    "attempt" to null, "success" to null,
                    "landing_location" to NAME, "location" to NAME, "type" to NAME
                )
            ),
            "spacecraft_stage" to mapOf(
                "destination" to null,
                "spacecraft" to mapOf(
                    "name" to null, "is_placeholder" to null,
                    "spacecraft_config" to mapOf("name" to null)
                ),
                "launch_crew" to mapOf("role" to mapOf("role" to null), "astronaut" to mapOf("name" to null))
            )
        ),
        "mission" to mapOf(
            "name" to null, "type" to null, "description" to null,
            "orbit" to NAME, "vid_urls" to VIDEO
        ),
        "pad" to mapOf(
            "name" to null, "latitude" to null, "longitude" to null, "map_image" to null,
            "map_url" to null, "wiki_url" to null, "total_launch_count" to null,
            "location" to mapOf("name" to null, "map_image" to null)
        ),
        "vid_urls" to VIDEO,
        "orbital_launch_attempt_count" to null, "orbital_launch_attempt_count_year" to null,
        "agency_launch_attempt_count" to null, "agency_launch_attempt_count_year" to null,
        "pad_launch_attempt_count" to null, "location_launch_attempt_count" to null
    )

    /** Copies only the fields the launch screen needs. Objects and lists keep their Launch Library shape. */
    fun slim(record: JSONObject): JSONObject = copy(record, SPEC)

    private fun copy(source: JSONObject, spec: Map<String, Any?>): JSONObject {
        val out = JSONObject()
        for ((key, child) in spec) {
            if (!source.has(key) || source.isNull(key)) continue
            val value = source.opt(key)
            @Suppress("UNCHECKED_CAST")
            val childSpec = child as? Map<String, Any?>
            when {
                value is JSONObject -> if (childSpec != null) out.put(key, copy(value, childSpec))
                value is JSONArray -> if (childSpec != null) {
                    val list = JSONArray()
                    for (index in 0 until value.length()) {
                        val element = value.opt(index)
                        if (element is JSONObject) list.put(copy(element, childSpec))
                    }
                    out.put(key, list)
                }
                childSpec == null -> out.put(key, value)
            }
        }
        return out
    }

    fun parse(record: JSONObject): LaunchDetail? {
        val id = record.text("id") ?: return null
        val name = record.text("name") ?: return null
        val titleParts = name.split(" | ", limit = 2)
        val status = record.optJSONObject("status")
        val rocketObject = record.optJSONObject("rocket")
        val configuration = rocketObject?.optJSONObject("configuration")
        val missionObject = record.optJSONObject("mission")

        return LaunchDetail(
            id = id,
            name = name,
            rocketName = configuration?.text("full_name") ?: configuration?.text("name") ?: titleParts[0].trim(),
            missionName = missionObject?.text("name") ?: titleParts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
            statusName = status?.text("name") ?: "Scheduled",
            statusAbbrev = status?.text("abbrev").orEmpty(),
            netMillis = IsoTime.parseMillis(record.text("net")),
            precision = precisionOf(record.optJSONObject("net_precision")?.text("name") ?: record.text("net_precision")),
            precisionName = record.optJSONObject("net_precision")?.text("name") ?: record.text("net_precision"),
            windowStartMillis = IsoTime.parseMillis(record.text("window_start")),
            windowEndMillis = IsoTime.parseMillis(record.text("window_end")),
            webcastLive = record.bool("webcast_live") == true,
            imageUrl = record.optJSONObject("image")?.httpsUrl("image_url"),
            mission = missionObject?.let { mission(it) },
            provider = record.optJSONObject("launch_service_provider")?.let { provider(it) },
            rocket = configuration?.let { rocket(it, record.optJSONObject("image")?.httpsUrl("image_url")) },
            boosters = rocketObject?.objects("launcher_stage").orEmpty().mapNotNull { booster(it) },
            spacecraft = rocketObject?.objects("spacecraft_stage").orEmpty().mapNotNull { spacecraft(it) },
            pad = record.optJSONObject("pad")?.let { pad(it) },
            counts = LaunchCounts(
                orbitalThisYear = record.int("orbital_launch_attempt_count_year"),
                orbitalAllTime = record.int("orbital_launch_attempt_count"),
                providerThisYear = record.int("agency_launch_attempt_count_year"),
                providerAllTime = record.int("agency_launch_attempt_count"),
                padAllTime = record.int("pad_launch_attempt_count"),
                locationAllTime = record.int("location_launch_attempt_count")
            ),
            videos = videos(record.objects("vid_urls") + missionObject?.objects("vid_urls").orEmpty()),
            lastUpdatedMillis = IsoTime.parseMillis(record.text("last_updated"))
        )
    }

    fun precisionOf(name: String?): TimePrecision {
        val value = name.orEmpty().lowercase(Locale.US)
        return when {
            value.contains("second") || value.contains("minute") -> TimePrecision.EXACT
            value.contains("hour") -> TimePrecision.HOUR
            value.contains("day") || value.contains("morning") || value.contains("afternoon") ||
                value.contains("evening") || value.contains("night") -> TimePrecision.DAY
            value.isBlank() -> TimePrecision.DAY
            else -> TimePrecision.COARSE
        }
    }

    private fun mission(json: JSONObject): MissionInfo? {
        val description = json.text("description")
            ?.takeUnless { it.lowercase(Locale.US).startsWith("details tbd") }
        val orbit = json.optJSONObject("orbit")?.let { orbit ->
            orbit.text("name")?.takeUnless {
                it.equals("unknown", true) || orbit.text("abbrev").equals("N/A", true)
            }
        }
        val info = MissionInfo(json.text("name"), json.text("type")?.takeUnless { it.equals("unknown", true) }, description, orbit)
        return info.takeIf { it.name != null || it.type != null || it.description != null || it.orbit != null }
    }

    private fun provider(json: JSONObject): ProviderInfo? {
        val name = json.text("name") ?: return null
        val countryNames = json.objects("country").mapNotNull { it.text("name") }
            .ifEmpty { listOfNotNull(json.optJSONObject("country")?.text("name")) }
        return ProviderInfo(
            name = name,
            abbrev = json.text("abbrev"),
            type = json.optJSONObject("type")?.text("name"),
            countries = countryNames.distinct().joinToString(", ").ifBlank { null },
            logoUrl = json.optJSONObject("logo")?.httpsUrl("image_url") ?: json.optJSONObject("image")?.httpsUrl("image_url"),
            foundingYear = json.int("founding_year"),
            id = json.int("id"),
            description = json.text("description"),
            administrator = json.text("administrator"),
            spacecraftNames = json.text("spacecraft").orEmpty().split('|', ',').map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            totalLaunches = json.int("total_launch_count"),
            successfulLaunches = json.int("successful_launches"),
            consecutiveSuccesses = json.int("consecutive_successful_launches"),
            websiteUrl = json.httpsUrl("info_url"),
            wikiUrl = json.httpsUrl("wiki_url"),
            imageUrl = json.optJSONObject("image")?.httpsUrl("image_url")
        )
    }

    private fun rocket(json: JSONObject, launchImage: String?): RocketInfo? {
        val name = json.text("full_name") ?: json.text("name") ?: return null
        return RocketInfo(
            name = name,
            imageUrl = json.optJSONObject("image")?.httpsUrl("image_url") ?: launchImage,
            active = json.bool("active"),
            maidenFlight = json.text("maiden_flight"),
            totalLaunches = json.int("total_launch_count"),
            successfulLaunches = json.int("successful_launches"),
            consecutiveSuccesses = json.int("consecutive_successful_launches"),
            lengthMeters = json.number("length"),
            diameterMeters = json.number("diameter"),
            launchMassTonnes = json.number("launch_mass"),
            thrustKiloNewtons = json.number("to_thrust"),
            leoCapacityKg = json.number("leo_capacity"),
            gtoCapacityKg = json.number("gto_capacity"),
            stages = json.int("max_stage")
        )
    }

    private fun booster(json: JSONObject): BoosterInfo? {
        val launcher = json.optJSONObject("launcher")
        val placeholder = launcher?.bool("is_placeholder") == true
        val serial = launcher?.text("serial_number")
            ?.takeUnless { placeholder || it.lowercase(Locale.US).startsWith("unknown") }
        val landing = json.optJSONObject("landing")
        val landingPlace = landing?.optJSONObject("landing_location") ?: landing?.optJSONObject("location")
        val info = BoosterInfo(
            serial = serial,
            type = json.text("type"),
            flightNumber = json.int("launcher_flight_number"),
            reused = json.bool("reused"),
            landingAttempt = landing?.bool("attempt"),
            landingSuccess = landing?.bool("success"),
            landingLocation = landingPlace?.text("name"),
            landingType = landing?.optJSONObject("type")?.text("name")
        )
        return info.takeIf { it.serial != null || it.landingAttempt == true }
    }

    private fun spacecraft(json: JSONObject): SpacecraftInfo? {
        val craft = json.optJSONObject("spacecraft")
        val craftName = if (craft?.bool("is_placeholder") == true) null else craft?.text("name")
        val name = craftName ?: craft?.optJSONObject("spacecraft_config")?.text("name")
        val crew = json.objects("launch_crew").mapNotNull { member ->
            val person = member.optJSONObject("astronaut")?.text("name") ?: return@mapNotNull null
            CrewMember(person, member.optJSONObject("role")?.text("role"))
        }
        val info = SpacecraftInfo(name, json.text("destination"), crew)
        return info.takeIf { it.name != null || it.crew.isNotEmpty() }
    }

    private fun pad(json: JSONObject): PadInfo? {
        val name = json.text("name") ?: return null
        val location = json.optJSONObject("location")
        return PadInfo(
            name = name,
            location = location?.text("name"),
            latitude = json.number("latitude"),
            longitude = json.number("longitude"),
            mapImageUrl = json.httpsUrl("map_image") ?: location?.httpsUrl("map_image"),
            mapUrl = json.httpsUrl("map_url"),
            wikiUrl = json.httpsUrl("wiki_url"),
            totalLaunches = json.int("total_launch_count")
        )
    }

    private fun videos(items: List<JSONObject>): List<VideoLink> =
        items.mapNotNull { item ->
            val url = item.httpsUrl("url") ?: return@mapNotNull null
            VideoLink(url, item.text("title"), item.text("publisher"), item.bool("live") == true, item.int("priority") ?: 99)
        }.distinctBy { it.url }.sortedWith(compareByDescending<VideoLink> { it.live }.thenBy { it.priority })

    // JSON helpers that treat JSON null, blanks and the text "null" as missing.
    private fun JSONObject.text(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is String -> value.trim().takeIf { it.isNotEmpty() && it != "null" }
            is Number, is Boolean -> value.toString()
            else -> null
        }
    }

    private fun JSONObject.httpsUrl(key: String): String? = text(key)?.takeIf { it.startsWith("https://") }

    private fun JSONObject.number(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    private fun JSONObject.int(key: String): Int? = number(key)?.let { if (it > Int.MAX_VALUE) null else it.toInt() }

    private fun JSONObject.bool(key: String): Boolean? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is Boolean -> value
            is String -> value.toBooleanStrictOrNull()
            else -> null
        }
    }

    private fun JSONObject.objects(key: String): List<JSONObject> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }
}

/** What the countdown card shows at a given moment. */
sealed interface LaunchMoment {
    /** Exact time ahead: hours, minutes and seconds. */
    data class Countdown(val remainingMillis: Long) : LaunchMoment
    /** Only the hour is known: "About 1 hour". */
    data class Approximate(val remainingMillis: Long) : LaunchMoment
    /** Only a day, month or wider is known, or the time is not confirmed. */
    data class DateOnly(val precision: TimePrecision) : LaunchMoment
    data class InFlight(val elapsedMillis: Long) : LaunchMoment
    /** The time has passed but the result isn't in yet. */
    data class AwaitingResult(val elapsedMillis: Long) : LaunchMoment
    data class Result(val outcome: LaunchOutcome) : LaunchMoment
    data object OnHold : LaunchMoment
    /** An archived launch whose result the archive doesn't report. */
    data object Flown : LaunchMoment
}

object LaunchClock {
    fun outcomeOf(statusName: String, statusAbbrev: String): LaunchOutcome? {
        val value = "$statusName $statusAbbrev".lowercase(Locale.US)
        return when {
            value.contains("partial") -> LaunchOutcome.PARTIAL
            value.contains("failure") || value.contains("failed") -> LaunchOutcome.FAILURE
            value.contains("success") || value.contains("deployed") -> LaunchOutcome.SUCCESS
            else -> null
        }
    }

    fun moment(statusName: String, statusAbbrev: String, precision: TimePrecision, netMillis: Long?, nowMillis: Long): LaunchMoment {
        outcomeOf(statusName, statusAbbrev)?.let { return LaunchMoment.Result(it) }
        val status = "$statusName $statusAbbrev".lowercase(Locale.US)
        if (status.contains("hold")) return LaunchMoment.OnHold
        if (netMillis == null) return LaunchMoment.DateOnly(precision)
        if (status.contains("in flight") || status.contains("inflight")) {
            return LaunchMoment.InFlight((nowMillis - netMillis).coerceAtLeast(0L))
        }
        val remaining = netMillis - nowMillis
        if (remaining <= 0L) {
            return if (precision == TimePrecision.EXACT || precision == TimePrecision.HOUR) {
                LaunchMoment.AwaitingResult(-remaining)
            } else {
                LaunchMoment.DateOnly(precision)
            }
        }
        // Like the website, no countdown to a time the provider has not confirmed.
        if (LaunchFilters.statusKind(status) == "uncertain") return LaunchMoment.DateOnly(precision)
        return when (precision) {
            TimePrecision.EXACT -> LaunchMoment.Countdown(remaining)
            TimePrecision.HOUR -> LaunchMoment.Approximate(remaining)
            else -> LaunchMoment.DateOnly(precision)
        }
    }

    /** "About 1 hour", "About 5 hours", "About 3 days", "About 10 minutes". */
    fun approximateLabel(remainingMillis: Long): String {
        val minutes = remainingMillis / 60_000.0
        val hours = minutes / 60.0
        return when {
            hours >= 48 -> "About ${(hours / 24.0).roundToLong()} days"
            hours >= 1.5 -> "About ${hours.roundToLong()} hours"
            minutes >= 45 -> "About 1 hour"
            else -> "About ${((minutes / 5.0).roundToLong() * 5).coerceAtLeast(5)} minutes"
        }
    }

    /** Hours, minutes and seconds (and days when there are any) for the tiles. */
    fun parts(millis: Long): List<Pair<Long, String>> {
        val seconds = (millis / 1_000L).coerceAtLeast(0L)
        val days = seconds / 86_400L
        val clock = listOf(
            (seconds % 86_400L) / 3_600L to "hours",
            (seconds % 3_600L) / 60L to "min",
            seconds % 60L to "sec"
        )
        return if (days > 0) listOf(days to "days") + clock else clock
    }
}

object LaunchFormat {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val bracketed = Regex("""\(([^)]{2,20})\)\s*$""")

    /**
     * Same rule as the AWS launch notifier: the full company name, the bracketed short form when the
     * name ends in one, or Launch Library's abbreviation only when the name is longer than 30 characters.
     */
    fun providerLabel(name: String, abbrev: String?): String {
        val trimmed = name.trim()
        bracketed.find(trimmed)?.let { return it.groupValues[1].trim() }
        if (trimmed.length > 30 && !abbrev.isNullOrBlank()) return abbrev.trim()
        return trimmed
    }

    /** 44.1 → "44.1", 249.0 → "249", 4200.0 → "4,200". */
    fun number(value: Double): String = DecimalFormat("#,##0.##", symbols).format(value)

    /** 1 → "1st", 12 → "12th", 288 → "288th", 7461 → "7,461st". */
    fun ordinal(value: Int): String {
        val suffix = if (value % 100 in 11..13) "th" else when (value % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return String.format(Locale.US, "%,d", value) + suffix
    }
}

/**
 * Keeps the slim record of launches the person opened, so a launch that has dropped out of the
 * upcoming feed (for example after liftoff) still opens from an alert. Stored in the app's own files.
 */
object LaunchDetailStore {
    private const val DIRECTORY = "launch-details"
    private const val MAX_FILES = 40
    private val uuid = Regex("^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$")

    fun save(context: Context, id: String, json: String) {
        if (!uuid.matches(id)) return
        runCatching {
            val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
            File(directory, "$id.json").writeText(json)
            directory.listFiles()?.sortedByDescending { it.lastModified() }?.drop(MAX_FILES)?.forEach { it.delete() }
        }
    }

    fun load(context: Context, id: String): String? {
        if (!uuid.matches(id)) return null
        return runCatching { File(File(context.filesDir, DIRECTORY), "$id.json").takeIf { it.isFile }?.readText() }.getOrNull()
    }
}
