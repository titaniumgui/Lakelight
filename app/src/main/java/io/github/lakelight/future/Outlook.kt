package io.github.lakelight.future

import java.time.LocalDate

/** How far along the road to a future goal is, judged by its milestones. */
data class Outlook(
    val reached: Int,
    val total: Int,
    /** Weeks still needed at the recent pace, or null when there is nothing to go on. */
    val weeksLeft: Int?,
    val status: Status,
    /** How many weeks back the pace was judged over. */
    val windowWeeks: Int
) {
    /** What can be said about it. The wording is chosen by the screen, per language. */
    enum class Status { NO_MILESTONES, ALL_DONE, OVERDUE, TOO_NEW, NO_RECENT, PACE, ON_TRACK, LATE }

    val share: Float get() = if (total == 0) 0f else reached.toFloat() / total
}

private const val LOOK_BACK_WEEKS = 8
private const val MIN_WEEKS = 2

/**
 * [reachedDays] holds the epoch day of every milestone reached, [total] counts all milestones,
 * [startDay] is when the goal began and [targetDay] is when it should be done, if ever set.
 * The estimate is only as good as the recent past, and says so.
 */
fun outlook(reachedDays: List<Long>, total: Int, startDay: Long, targetDay: Long?, today: LocalDate): Outlook {
    val now = today.toEpochDay()
    val reached = reachedDays.size
    val left = total - reached
    val age = ((now - startDay) / 7).toInt()
    val window = age.coerceAtMost(LOOK_BACK_WEEKS)
    val recent = reachedDays.count { it > now - window * 7L }
    val weeks = if (left > 0 && age >= MIN_WEEKS && recent > 0) (left * window + recent - 1) / recent else null
    val overdue = targetDay != null && targetDay < now && left > 0

    val status = when {
        total == 0 -> Outlook.Status.NO_MILESTONES
        left == 0 -> Outlook.Status.ALL_DONE
        overdue -> Outlook.Status.OVERDUE
        age < MIN_WEEKS -> Outlook.Status.TOO_NEW
        weeks == null -> Outlook.Status.NO_RECENT
        targetDay == null -> Outlook.Status.PACE
        now + weeks * 7L <= targetDay -> Outlook.Status.ON_TRACK
        else -> Outlook.Status.LATE
    }
    return Outlook(reached, total, weeks, status, window)
}
