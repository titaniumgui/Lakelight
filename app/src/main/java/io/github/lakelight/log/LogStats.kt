package io.github.lakelight.log

import io.github.lakelight.data.LogEntry
import java.time.DayOfWeek
import java.time.LocalDate

/** Counting entries, for things logged without an amount. */
const val ENTRIES = "entries"

enum class Period(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }

/** The days a period covers, [offset] periods away from the one holding [today]. */
fun range(period: Period, offset: Int, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
    Period.WEEK -> today.with(DayOfWeek.MONDAY).plusWeeks(offset.toLong()).let { it to it.plusDays(6) }
    Period.MONTH -> today.withDayOfMonth(1).plusMonths(offset.toLong()).let { it to it.plusMonths(1).minusDays(1) }
    Period.YEAR -> today.withDayOfYear(1).plusYears(offset.toLong()).let { it to it.plusYears(1).minusDays(1) }
}

fun List<LogEntry>.within(range: Pair<LocalDate, LocalDate>) =
    filter { it.epochDay >= range.first.toEpochDay() && it.epochDay <= range.second.toEpochDay() }

/** Different units cannot be added together, so every total is for one unit. */
fun List<LogEntry>.total(unit: String): Long =
    if (unit == ENTRIES) size.toLong() else filter { it.unit == unit && it.amount > 0 }.sumOf { it.amount.toLong() }

/** The units there is something to show for, most used first, always ending with a count. */
fun List<LogEntry>.units(): List<String> =
    filter { it.amount > 0 }.groupingBy { it.unit }.eachCount().entries.sortedByDescending { it.value }.map { it.key } + ENTRIES

data class Slice(val name: String, val value: Long)

const val OTHER = "Other"

/** Totals per group, largest first. Anything past [limit] groups is gathered into "Other". */
fun List<LogEntry>.slices(unit: String, limit: Int = 4, group: (LogEntry) -> String): List<Slice> {
    val all = groupBy(group).map { Slice(it.key, it.value.total(unit)) }
        .filter { it.value > 0 }.sortedByDescending { it.value }
    if (all.size <= limit) return all
    return all.take(limit) + Slice(OTHER, all.drop(limit).sumOf { it.value })
}

/** One bar per day for a week or month, one per month for a year. */
fun List<LogEntry>.bars(unit: String, period: Period, range: Pair<LocalDate, LocalDate>): List<Pair<LocalDate, Long>> {
    val starts = if (period == Period.YEAR) {
        (0L..11L).map { range.first.plusMonths(it) }
    } else {
        generateSequence(range.first) { it.plusDays(1) }.takeWhile { it <= range.second }.toList()
    }
    return starts.map { start ->
        val end = if (period == Period.YEAR) start.plusMonths(1).minusDays(1) else start
        start to within(start to end).total(unit)
    }
}

/** "20 minutes", "1 minute", "3 entries". */
fun amountText(value: Long, unit: String): String {
    val word = if (value == 1L) mapOf(ENTRIES to "entry", "minutes" to "minute", "pages" to "page", "words" to "word", "times" to "time")[unit] ?: unit else unit
    return "$value $word"
}
