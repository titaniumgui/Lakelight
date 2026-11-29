package io.github.lakelight.charts

import io.github.lakelight.streak.Streaks
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ChartDataTest {
    // A Wednesday.
    private val today = LocalDate.of(2026, 12, 2)
    private val monday = LocalDate.of(2026, 11, 30).toEpochDay()
    private val weeks = recentWeeks(4, today)

    @Test fun weeksRunOldestFirstAndEndWithThisOne() =
        assertEquals(listOf(monday - 21, monday - 14, monday - 7, monday), weeks)

    @Test fun countsFallInTheRightWeek() {
        val days = listOf(monday - 8, monday - 7, monday - 1, monday, monday + 2, monday - 100)
        assertEquals(listOf(0, 1, 2, 2), countPerWeek(days, weeks))
        // Older ones count towards the running total from the start.
        assertEquals(listOf(1, 2, 4, 6), runningTotal(days, weeks))
    }

    @Test fun averageIgnoresWeeksBeforeTheStart() {
        // Started midway through the third week: only the last two weeks count.
        assertEquals(2.0, averageSince(listOf(0, 0, 3, 1), weeks, monday - 4), 0.001)
        assertEquals(1.0, averageSince(listOf(0, 0, 3, 1), weeks, monday - 400), 0.001)
    }

    @Test fun names() = assertEquals(
        listOf("3 weeks ago", "2 weeks ago", "1 week ago", "This week"),
        (0..3).map { weekName(it, 4) }
    )

    @Test fun streakLengthIsReportedForEveryWeek() {
        val runs = mutableListOf<Int>()
        // Two good weeks, a miss with no freeze, then this week.
        Streaks.of(emptySet(), listOf(monday - 21, monday - 14, monday), emptyList(), 3, today) { _, run -> runs.add(run) }
        assertEquals(listOf(1, 2, 0, 1), runs)
    }
}
