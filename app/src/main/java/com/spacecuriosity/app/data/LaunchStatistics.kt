package com.spacecuriosity.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** The website's date presets for its statistics page. */
enum class StatPeriod(val label: String) {
    ALL("All history"), THIS_YEAR("This year"), LAST_YEAR("Last year"), FIVE("Last 5 years"), TEN("Last 10 years");

    val singleYear: Boolean get() = this == THIS_YEAR || this == LAST_YEAR

    internal fun range(today: LocalDate): Pair<LocalDate, LocalDate>? = when (this) {
        ALL -> null
        THIS_YEAR -> LocalDate.of(today.year, 1, 1) to today
        LAST_YEAR -> LocalDate.of(today.year - 1, 1, 1) to LocalDate.of(today.year - 1, 12, 31)
        FIVE -> LocalDate.of(today.year - 4, 1, 1) to today
        TEN -> LocalDate.of(today.year - 9, 1, 1) to today
    }
}

data class StatPoint(val label: String, val value: Int)

/** A provider, rocket, launch site or country with its launches and results. */
data class StatGroup(val id: Int?, val label: String, val total: Int, val success: Int, val known: Int) {
    val rate: Double? get() = rate(success, known)
}

data class StatRecord(val value: Int, val label: String)

data class LaunchStats(
    val total: Int,
    val success: Int,
    val failure: Int,
    val partial: Int,
    val firstYear: Int?,
    val lastYear: Int?,
    /** This calendar year so far, the same dates last year, and this month; not affected by the period. */
    val year: Int,
    val thisYear: Int,
    val lastYearToDate: Int,
    val thisMonth: Int,
    val years: List<StatPoint>,
    /** At most the period's last 24 months. */
    val months: List<StatPoint>,
    val runningTotal: List<StatPoint>,
    val providers: List<StatGroup>,
    val rockets: List<StatGroup>,
    val sites: List<StatGroup>,
    val countries: List<StatGroup>,
    val bestYear: StatRecord?,
    val bestMonth: StatRecord?,
    val bestProviderYear: StatRecord?,
    val longestStreak: StatRecord?
) {
    val known: Int get() = success + failure + partial
    val rate: Double? get() = rate(success, known)

    /** Percent change on the same dates last year. */
    val change: Double? get() = if (lastYearToDate == 0) null else 100.0 * (thisYear - lastYearToDate) / lastYearToDate
}

private fun rate(success: Int, known: Int): Double? = if (known == 0) null else 100.0 * success / known

/**
 * The website's Spaceflight Statistics, worked out on the phone from the launch library it already keeps, by the
 * same rules: days are UTC, a launch still waiting for its result isn't counted, and a success rate covers known
 * results only. Dates are the archive's, so a launch near midnight can fall a day apart from the website, which
 * also uses a separate catalog of exact liftoff times.
 */
object LaunchStatistics {
    private const val TOP = 10
    private const val MONTHS_SHOWN = 24
    private val SOVIET_STATES = setOf("Russia", "Russian Federation", "Kazakhstan", "Ukraine")
    private val SOVIET_END = LocalDate.of(1991, 12, 26)

    private class Flight(val row: LibraryRow, val day: LocalDate) {
        val outcome: String? = row.outcome?.takeIf { it == "success" || it == "failure" || it == "partial" }
        private val precision = row.precision?.lowercase().orEmpty()
        val yearOnly = precision == "year"
        val exactDay = precision != "year" && precision != "month"
    }

    fun compute(rows: List<LibraryRow>, period: StatPeriod, nowMillis: Long = System.currentTimeMillis()): LaunchStats {
        val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val all = rows.filter { it.netMillis <= nowMillis && counts(it) }
            .map { Flight(it, Instant.ofEpochMilli(it.netMillis).atZone(ZoneOffset.UTC).toLocalDate()) }
            .sortedBy { it.row.netMillis }
        val range = period.range(today)
        val flights = if (range == null) all else all.filter { it.day >= range.first && it.day <= range.second }
        val cutoff = today.minusYears(1) // Feb 29 becomes Feb 28

        val perYear = flights.groupingBy { it.day.year }.eachCount()
        val perMonth = flights.filterNot { it.yearOnly }.groupingBy { YearMonth.from(it.day) }.eachCount()
        val firstYear = range?.first?.year ?: flights.firstOrNull()?.day?.year
        val lastYear = range?.second?.year ?: flights.lastOrNull()?.day?.year
        val years = if (firstYear == null || lastYear == null) emptyList() else
            (firstYear..lastYear).map { StatPoint("$it", perYear[it] ?: 0) }
        val months = months(perMonth, range)
        val running = (if (period.singleYear) months else years).runningFold(StatPoint("", 0)) { sum, point ->
            StatPoint(point.label, sum.value + point.value)
        }.drop(1)

        return LaunchStats(
            total = flights.size,
            success = flights.count { it.outcome == "success" },
            failure = flights.count { it.outcome == "failure" },
            partial = flights.count { it.outcome == "partial" },
            firstYear = firstYear,
            lastYear = lastYear,
            year = today.year,
            thisYear = all.count { it.day.year == today.year },
            lastYearToDate = all.count { it.day.year == cutoff.year && it.day <= cutoff },
            thisMonth = all.count { !it.yearOnly && YearMonth.from(it.day) == YearMonth.from(today) },
            years = years,
            months = months,
            runningTotal = running,
            providers = groups(flights, { it.row.companyId }) { flight ->
                flight.row.company?.let { LaunchFormat.providerLabel(it, flight.row.companyAbbrev) }
            },
            rockets = groups(flights, { it.row.rocketId }) { it.row.rocket },
            sites = groups(flights, { null }) { it.row.location?.let(::shortPlace) },
            countries = groups(flights, { null }, ::country),
            bestYear = perYear.maxByOrNull { it.value }?.let { StatRecord(it.value, "${it.key}") },
            bestMonth = perMonth.maxByOrNull { it.value }?.let { StatRecord(it.value, monthLabel(it.key)) },
            bestProviderYear = flights.filter { it.outcome == "success" && it.row.company != null }
                .groupBy { providerKey(it) to it.day.year }.maxByOrNull { it.value.size }
                ?.let { (key, won) -> StatRecord(won.size, "${providerLabel(won.last())}, ${key.second}") },
            longestStreak = streak(flights)
        )
    }

    /** Waiting for a result is not a launch attempt yet, unless the rocket is known to be in flight. */
    private fun counts(row: LibraryRow): Boolean =
        row.outcome in setOf("success", "failure", "partial") ||
            row.status?.replace("-", " ")?.lowercase() in setOf("in flight", "launch in flight")

    private fun months(perMonth: Map<YearMonth, Int>, range: Pair<LocalDate, LocalDate>?): List<StatPoint> {
        val last = range?.second?.let(YearMonth::from) ?: perMonth.keys.maxOrNull() ?: return emptyList()
        val start = range?.first?.let(YearMonth::from) ?: perMonth.keys.minOrNull() ?: return emptyList()
        val first = maxOf(start, last.minusMonths(MONTHS_SHOWN - 1L))
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }
            .map { StatPoint(monthLabel(it), perMonth[it] ?: 0) }.toList()
    }

    private fun groups(flights: List<Flight>, id: (Flight) -> Int?, label: (Flight) -> String?): List<StatGroup> =
        flights.filter { !label(it).isNullOrBlank() }
            .groupBy { flight -> id(flight)?.let { "i$it" } ?: "n${label(flight)!!.lowercase()}" }
            .map { (_, list) ->
                StatGroup(
                    id(list.last()), label(list.last())!!, list.size,
                    list.count { it.outcome == "success" }, list.count { it.outcome != null }
                )
            }
            .sortedWith(compareByDescending<StatGroup> { it.total }.thenBy { it.label }).take(TOP)

    private fun providerKey(flight: Flight) = flight.row.companyId?.let { "i$it" } ?: "n${flight.row.company?.lowercase()}"
    private fun providerLabel(flight: Flight) = LaunchFormat.providerLabel(flight.row.company.orEmpty(), flight.row.companyAbbrev)

    /** Launches from the Soviet states before the union ended belong to the Soviet Union, as on the website. */
    private fun country(flight: Flight): String? = flight.row.country?.let {
        if (flight.day < SOVIET_END && it in SOVIET_STATES) "Soviet Union" else shortPlace(it)
    }

    /** Longest run of successes by one provider. A mixed day or a date without a day ends the run, since its order is unknown. */
    private fun streak(flights: List<Flight>): StatRecord? {
        var best: StatRecord? = null
        flights.filter { it.row.company != null }.groupBy(::providerKey).values.forEach { own ->
            var run = 0
            own.groupBy { it.day }.toSortedMap().values.forEach { day ->
                run = if (day.all { it.outcome == "success" && it.exactDay }) run + day.size else 0
                if (run > (best?.value ?: 0)) best = StatRecord(run, providerLabel(own.last()))
            }
        }
        return best
    }

    private fun monthLabel(month: YearMonth): String =
        month.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() } + " ${month.year}"

    /** "Cape Canaveral SFS, FL, USA" stays; "…, Russian Federation" becomes "…, Russia". */
    internal fun shortPlace(place: String): String = LONG_NAMES.fold(place) { text, (long, short) ->
        if (text == long || text.endsWith(", $long")) text.removeSuffix(long) + short else text
    }

    private val LONG_NAMES = listOf(
        "United States of America" to "United States", "Russian Federation" to "Russia",
        "People's Republic of China" to "China", "Republic of Kazakhstan" to "Kazakhstan"
    )
}
