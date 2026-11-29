package io.github.lakelight.streak

import java.time.DayOfWeek
import java.time.LocalDate

/** The weekly target that applied from the week starting on [fromMonday] (an epoch day). */
data class Target(val fromMonday: Long, val days: Int)

data class Streak(
    /** Weeks counted in the run that is still alive. */
    val weeks: Int,
    val best: Int,
    val freezes: Int,
    val thisWeekCounted: Boolean
) {
    /** Counted weeks still needed to earn another freeze, or null when none can be held. */
    val weeksToNextFreeze: Int?
        get() = if (freezes >= Streaks.MAX_FREEZES) null else Streaks.WEEKS_PER_FREEZE - weeks % Streaks.WEEKS_PER_FREEZE
}

/**
 * Streaks are counted in weeks, Monday to Sunday. A week counts when the practice target is
 * met or a milestone is reached. Every fourth week of a run earns a freeze, which covers one
 * missed week. Nothing is stored: the streak is worked out from the history each time.
 */
object Streaks {
    const val WEEKS_PER_FREEZE = 4
    const val MAX_FREEZES = 2

    fun monday(date: LocalDate): Long = date.with(DayOfWeek.MONDAY).toEpochDay()

    fun of(
        practisedDays: Set<Long>,
        milestoneDays: Collection<Long>,
        targets: List<Target>,
        currentTarget: Int,
        today: LocalDate,
        /** Called for each week in turn with the length of the run at its end. */
        onWeek: (monday: Long, run: Int) -> Unit = { _, _ -> }
    ): Streak {
        val thisWeek = monday(today)
        val practised = practisedDays.groupingBy { monday(LocalDate.ofEpochDay(it)) }.eachCount()
        val reached = milestoneDays.map { monday(LocalDate.ofEpochDay(it)) }.toSet()
        val ordered = targets.sortedBy { it.fromMonday }
        fun targetFor(week: Long) = ordered.lastOrNull { it.fromMonday <= week }?.days ?: currentTarget

        var weeks = 0
        var best = 0
        var freezes = 0
        var counted = false
        var week = (practised.keys + reached).minOrNull() ?: thisWeek
        while (week <= thisWeek) {
            val met = week in reached || (practised[week] ?: 0) >= targetFor(week)
            if (met) {
                weeks++
                best = maxOf(best, weeks)
                if (weeks % WEEKS_PER_FREEZE == 0 && freezes < MAX_FREEZES) freezes++
            } else if (week != thisWeek) {
                // The week still running can never break a streak.
                if (weeks > 0 && freezes > 0) {
                    freezes--
                } else {
                    weeks = 0
                    freezes = 0
                }
            }
            if (week == thisWeek) counted = met
            onWeek(week, weeks)
            week += 7
        }
        return Streak(weeks, best, freezes, counted)
    }
}
