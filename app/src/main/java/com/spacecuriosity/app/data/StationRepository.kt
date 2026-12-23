package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** A spacecraft attached to a station. */
data class DockedVehicle(
    val name: String,
    /** Crew, Cargo or Visiting (a kind of ship the app doesn't know yet). */
    val kind: String,
    val operator: String?,
    val dockedAtMillis: Long?,
    /** Caught by the robotic arm and berthed, rather than docked by itself. */
    val berthed: Boolean,
    /** Its 3D model in assets/station3d/models, or null for a ship the app has no model of. */
    val model: String? = null
)

data class DockingPort(val name: String, val vehicle: DockedVehicle?)

/** An arrival, departure or move, newest first in [StationStatus.events]. */
data class StationEvent(val label: String, val vehicle: String, val port: String?, val atMillis: Long)

data class StationStatus(
    val key: String,
    val updatedAtMillis: Long,
    val expedition: String?,
    val crewCount: Int,
    val ports: List<DockingPort>,
    val events: List<StationEvent>
) {
    val occupied: List<DockingPort> get() = ports.filter { it.vehicle != null }

    /** Free docking places, leaving out the module joints Launch Library also lists as ports. */
    val open: List<DockingPort> get() = ports.filter { it.vehicle == null && it.name.lowercase() in VISITING_PORTS }

    fun isLate(nowMillis: Long): Boolean = nowMillis - updatedAtMillis > StationRepository.LATE_AFTER_MS

    private companion object {
        // The ports the website's station diagram shows.
        val VISITING_PORTS = setOf(
            "harmony forward", "harmony zenith", "harmony nadir", "unity nadir", "rassvet nadir", "prichal nadir",
            "poisk zenith", "zvezda aft", "tianhe forward", "tianhe nadir", "tianhe aft"
        )
    }
}

/** Names and kinds, by the same rules as the website's Orbital Outposts page. */
internal object VehicleNames {
    private val numbered = Regex("""\b(shenzhou|tianzhou|mengzhou|qingzhou)[-\s–—]*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val crs2 = Regex("""\bCRS-?2\s+(?=(?:SpX|NG)[- ]?\d)""", RegexOption.IGNORE_CASE)
    private val spx = Regex("""\bSpX[- ]?(\d+)""", RegexOption.IGNORE_CASE)
    private val flight = Regex(
        """(?:Crew[- ]\d+|CRS[- ]\d+|NG[- ]\d+|Shenzhou[- ]?\d+|Tianzhou[- ]?\d+|Starliner[- ]\d+|Mengzhou[- ]?\d+)""",
        RegexOption.IGNORE_CASE
    )
    private val cargoDragon = Regex("""cargo|crs[-\s]?\d|resupply""")
    private val uncrewed = Regex("""cargo|uncrewed|(?:starliner|mengzhou)[- ]?1\b""")
    private val cargoShips = Regex("""cygnus|tianzhou|progress|dream ?chaser|\bhtv|qingzhou|haolong""")

    private fun normalize(value: String) = numbered.replace(value) { m ->
        m.groupValues[1].lowercase().replaceFirstChar { it.uppercase() } + "-" + m.groupValues[2]
    }

    /** "Crew Dragon Grace" on "Falcon 9 Block 5 | Crew-13" → "Crew-13 · Crew Dragon Grace". */
    fun display(name: String, mission: String): String {
        val craft = normalize(name)
        val clean = spx.replace(crs2.replace(normalize(mission).substringAfterLast('|').trim(), ""), "CRS-$1")
        val found = flight.find(clean)?.value ?: return craft
        return if (craft.contains(found, ignoreCase = true)) craft else "$found · $craft"
    }

    fun kind(name: String, family: String, mission: String): String {
        val craft = "$name $family".lowercase()
        val all = "$craft ${mission.lowercase()}"
        return when {
            cargoShips.containsMatchIn(craft) -> "Cargo"
            "dragon" in craft -> if (cargoDragon.containsMatchIn(all)) "Cargo" else "Crew"
            "starliner" in craft || "cst-100" in craft || "mengzhou" in craft ->
                if (uncrewed.containsMatchIn(all)) "Cargo" else "Crew"
            "shenzhou" in craft || "soyuz" in craft -> "Crew"
            else -> "Visiting"
        }
    }

    private val models = listOf(
        "dream chaser" to "dream-chaser", "dreamchaser" to "dream-chaser", "starliner" to "starliner", "cst-100" to "starliner",
        "soyuz" to "soyuz", "progress" to "progress", "cygnus" to "cygnus", "htv-x" to "htv-x",
        "shenzhou" to "shenzhou", "tianzhou" to "tianzhou", "mengzhou" to "mengzhou", "qingzhou" to "qingzhou", "haolong" to "haolong"
    )

    /** The ship's own name and family decide; the mission also names its rocket ("Soyuz 2.1b | Progress MS-36"). */
    fun model(name: String, family: String, mission: String): String? {
        val craft = "$name $family".lowercase()
        return models.firstOrNull { it.first in craft }?.second
            ?: if ("dragon" in craft) (if (kind(name, family, mission) == "Cargo") "cargo-dragon" else "crew-dragon") else null
    }

    fun operator(stationKey: String, name: String, operator: String): String? = when {
        stationKey == "tiangong" && Regex("shenzhou|tianzhou|mengzhou", RegexOption.IGNORE_CASE).containsMatchIn(name) -> "CMSA"
        operator.contains("ROSCOSMOS", ignoreCase = true) -> "Roscosmos"
        else -> operator.trim().ifEmpty { null }
    }
}

internal object StationParser {
    /**
     * Reads the station feed. `browser_view` is what the website itself shows, with NASA-confirmed changes and
     * administrator entries already applied; the plain Launch Library snapshot is only the backup.
     */
    fun parse(root: JSONObject): Map<String, StationStatus> {
        require(root.optInt("schema") == 1) { "Unsupported station feed schema" }
        val view = root.optJSONObject("browser_view")
        val out = LinkedHashMap<String, StationStatus>()
        listOf("iss", "tiangong").forEach { key ->
            val shown = view?.optJSONObject("dockings")?.optJSONObject(key)?.takeIf { hasPorts(it) }
            val station = shown ?: root.optJSONObject("configurations")?.optJSONObject(key)?.takeIf { hasPorts(it) }
                ?: return@forEach
            val updated = station.optLong("updated").takeIf { it > 0 } ?: return@forEach
            out[key] = StationStatus(
                key = key,
                updatedAtMillis = updated * 1_000L,
                expedition = station.text("expedition"),
                crewCount = station.optInt("crew_count"),
                ports = station.optJSONArray("ports").objects().mapNotNull { port(key, it) },
                events = view?.optJSONObject("activity")?.optJSONObject(key)?.optJSONArray("events").objects()
                    .mapNotNull(::event).sortedByDescending { it.atMillis }
            )
        }
        require(out.isNotEmpty()) { "No station data" }
        return out
    }

    private fun hasPorts(station: JSONObject) = (station.optJSONArray("ports")?.length() ?: 0) > 0

    private fun port(key: String, item: JSONObject): DockingPort? {
        val name = item.text("port") ?: return null
        val craft = item.optJSONObject("vehicle") ?: return DockingPort(name, null)
        val raw = craft.text("name") ?: return DockingPort(name, null)
        val family = craft.text("family").orEmpty()
        val mission = craft.text("mission").orEmpty()
        return DockingPort(
            name,
            DockedVehicle(
                name = VehicleNames.display(raw, mission),
                kind = VehicleNames.kind(raw, family, mission),
                operator = VehicleNames.operator(key, raw, craft.text("operator").orEmpty()),
                dockedAtMillis = IsoTime.parseMillis(craft.text("docked")),
                berthed = "$raw $family".contains("cygnus", ignoreCase = true),
                model = VehicleNames.model(raw, family, mission)
            )
        )
    }

    private fun event(item: JSONObject): StationEvent? {
        val at = item.optLong("timestamp").takeIf { it > 0 } ?: return null
        return StationEvent(
            label = item.text("display_type") ?: item.text("type") ?: return null,
            vehicle = VehicleNames.display(item.text("name") ?: return null, ""),
            port = item.text("port"),
            atMillis = at * 1_000L
        )
    }

    private fun JSONObject.text(key: String): String? =
        if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun JSONArray?.objects(): List<JSONObject> =
        this?.let { array -> (0 until array.length()).mapNotNull { array.optJSONObject(it) } }.orEmpty()
}

/**
 * What is docked at the ISS and Tiangong, from SpaceCuriosity's AWS station feed. Reading it costs nothing on the
 * website's server and never touches the Launch Library allowance.
 */
object StationRepository {
    private const val FEED_URL = "https://data.spacecuriosity.com/orbital/docking.json"
    private const val CACHE_MS = 10 * 60 * 1000L
    private const val SAVED = "stations.json"

    /** The feed refreshes every three hours; the website accepts it for seven. */
    const val LATE_AFTER_MS = 7 * 60 * 60 * 1000L

    @Volatile private var cached: Map<String, StationStatus>? = null
    @Volatile private var cachedAtMillis = 0L

    fun peek(): Map<String, StationStatus>? = cached

    /** The last copy saved on this phone. */
    suspend fun saved(): Map<String, StationStatus>? = withContext(Dispatchers.IO) {
        cached ?: DiskCache.read(SAVED)?.let { runCatching { StationParser.parse(JSONObject(it)) }.getOrNull() }
            ?.also { if (cached == null) cached = it }
    }

    suspend fun latest(): Result<Map<String, StationStatus>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.takeIf { now - cachedAtMillis < CACHE_MS }?.let { return@withContext Result.success(it) }
        runCatching {
            val body = AppFeeds.get(FEED_URL)
            StationParser.parse(JSONObject(body)).also { DiskCache.write(SAVED, body) }
        }.fold(
            onSuccess = {
                cached = it
                cachedAtMillis = System.currentTimeMillis()
                Result.success(it)
            },
            onFailure = { failure -> cached?.let { Result.success(it) } ?: Result.failure(failure) }
        )
    }
}
