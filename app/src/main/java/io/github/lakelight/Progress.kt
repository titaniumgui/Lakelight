package io.github.lakelight

import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.data.Milestone
import io.github.lakelight.data.Note
import io.github.lakelight.data.TargetChange
import io.github.lakelight.streak.Streak
import io.github.lakelight.streak.Streaks
import io.github.lakelight.streak.Target
import io.github.lakelight.trophy.GoalHistory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Everything stored, from which streaks and trophies are worked out. */
data class Records(
    val goals: List<Goal>,
    val milestones: List<Milestone>,
    val notes: List<Note>,
    val practised: Map<Long, Set<Long>>,
    val changes: List<TargetChange>,
    val logs: List<LogEntry> = emptyList()
) {
    /** Days marked by hand plus days with something in the log. */
    fun practisedDays(): Map<Long, Set<Long>> {
        val logged = logs.groupBy({ it.goalId }, { it.epochDay })
        return (practised.keys + logged.keys).associateWith { practised[it].orEmpty() + logged[it].orEmpty() }
    }

    fun reachedDays(goalId: Long) = milestones.filter { it.goalId == goalId }.mapNotNull { milestone ->
        milestone.doneAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
    }

    fun streaks(today: LocalDate): Map<Long, Streak> = practisedDays().let { days -> goals.associate { goal ->
        goal.id to Streaks.of(
            practisedDays = days[goal.id].orEmpty(),
            milestoneDays = reachedDays(goal.id),
            targets = changes.filter { it.goalId == goal.id }.map { Target(it.fromMonday, it.days) },
            currentTarget = goal.weeklyTarget,
            today = today
        )
    } }

    /** The length of one goal's streak at the end of each week, keyed by that week's Monday. */
    fun streakByWeek(goal: Goal, today: LocalDate): Map<Long, Int> {
        val runs = mutableMapOf<Long, Int>()
        Streaks.of(
            practisedDays = practisedDays()[goal.id].orEmpty(),
            milestoneDays = reachedDays(goal.id),
            targets = changes.filter { it.goalId == goal.id }.map { Target(it.fromMonday, it.days) },
            currentTarget = goal.weeklyTarget,
            today = today,
            onWeek = { monday, run -> runs[monday] = run }
        )
        return runs
    }

    fun histories(today: LocalDate): List<GoalHistory> {
        val streaks = streaks(today)
        val days = practisedDays()
        return goals.map { goal ->
            val own = milestones.filter { it.goalId == goal.id }
            val ownNotes = notes.filter { it.goalId == goal.id }
            GoalHistory(
                milestones = own.size,
                reached = own.count { it.doneAt != null },
                bestStreak = streaks.getValue(goal.id).best,
                activeDays = days[goal.id].orEmpty() + reachedDays(goal.id),
                hasVoice = own.any { it.audioFile != null } || ownNotes.any { it.audioFile != null } ||
                    logs.any { it.goalId == goal.id && it.audioFile != null },
                hasHint = ownNotes.any { it.isHint }
            )
        }
    }
}
