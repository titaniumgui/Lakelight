package io.github.lakelight.charts

import java.time.DayOfWeek
import java.time.LocalDate

/** The Mondays (as epoch days) of the last [count] weeks, oldest first, ending with this one. */
fun recentWeeks(count: Int, today: LocalDate): List<Long> {
    val thisMonday = today.with(DayOfWeek.MONDAY).toEpochDay()
    return List(count) { thisMonday - 7L * (count - 1 - it) }
}

/** How many of [days] fall in each week. */
fun countPerWeek(days: Collection<Long>, weeks: List<Long>): List<Int> =
    weeks.map { monday -> days.count { it >= monday && it < monday + 7 } }

/** The total reached by the end of each week, including anything before the first. */
fun runningTotal(days: Collection<Long>, weeks: List<Long>): List<Int> =
    weeks.map { monday -> days.count { it < monday + 7 } }

/**
 * The average per week, counting only weeks since [startDay], so a new goal is not marked
 * down for the time before it existed.
 */
fun averageSince(perWeek: List<Int>, weeks: List<Long>, startDay: Long): Double {
    val counted = perWeek.filterIndexed { index, _ -> weeks[index] + 7 > startDay }
    return if (counted.isEmpty()) 0.0 else counted.average()
}

/** "This week", "1 week ago", "5 weeks ago". */
fun weekName(index: Int, count: Int): String = when (val ago = count - 1 - index) {
    0 -> "This week"
    1 -> "1 week ago"
    else -> "$ago weeks ago"
}
