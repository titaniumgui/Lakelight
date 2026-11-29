package io.github.lakelight.future

import java.time.LocalDate

/** How far along the road to a future goal is, judged by its milestones. */
data class Outlook(
    val reached: Int,
    val total: Int,
    /** Weeks still needed at the recent pace, or null when there is nothing to go on. */
    val weeksLeft: Int?,
    val message: String
) {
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

    val message = when {
        total == 0 -> "Add milestones to build the road to it."
        left == 0 -> "Every milestone is reached. Add the next one, or enjoy it."
        overdue -> "The target date has passed. Pick a new one when you are ready."
        age < MIN_WEEKS -> "An estimate appears once the goal is two weeks old."
        weeks == null -> "No milestone in the last $window weeks, so there is no estimate."
        else -> {
            val pace = "At the pace of the last $window weeks, about $weeks ${if (weeks == 1) "week" else "weeks"} to go."
            when {
                targetDay == null -> pace
                now + weeks * 7L <= targetDay -> "$pace You are on track."
                else -> "$pace That is later than your target."
            }
        }
    }
    return Outlook(reached, total, weeks, message)
}
