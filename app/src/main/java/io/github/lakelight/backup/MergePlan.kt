package io.github.lakelight.backup

import io.github.lakelight.data.Goal

/** One goal from a backup and what has to be added for it. */
data class GoalAdditions(
    /** The goal on the phone that this is, or null if it has to be created. */
    val existingId: Long?,
    val goal: Goal,
    val records: BackupData
)

/**
 * Merging only ever adds. Something is the same item if it was created at the same moment,
 * and the version on the phone is the one that stays.
 */
fun planMerge(phone: BackupData, backup: BackupData): List<GoalAdditions> = backup.goals.map { goal ->
    val existing = phone.goals.firstOrNull { it.createdAt == goal.createdAt }
    val milestones = phone.milestones.filter { it.goalId == existing?.id }.map { it.createdAt }.toSet()
    val notes = phone.notes.filter { it.goalId == existing?.id }.map { it.createdAt }.toSet()
    val logs = phone.logs.filter { it.goalId == existing?.id }.map { it.createdAt }.toSet()
    val days = phone.practiceDays.filter { it.goalId == existing?.id }.map { it.epochDay }.toSet()
    GoalAdditions(
        existing?.id,
        goal,
        backup.copy(
            goals = emptyList(),
            milestones = backup.milestones.filter { it.goalId == goal.id && it.createdAt !in milestones },
            notes = backup.notes.filter { it.goalId == goal.id && it.createdAt !in notes },
            practiceDays = backup.practiceDays.filter { it.goalId == goal.id && it.epochDay !in days },
            targetChanges = backup.targetChanges.filter { it.goalId == goal.id },
            logs = backup.logs.filter { it.goalId == goal.id && it.createdAt !in logs }
        )
    )
}
