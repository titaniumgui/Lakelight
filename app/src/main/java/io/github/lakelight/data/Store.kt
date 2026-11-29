package io.github.lakelight.data

import android.content.Context
import io.github.lakelight.streak.Streaks
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** All reading and writing of goals goes through here. Voice clips live beside the database. */
class Store(context: Context) {
    private val dao = LakeDatabase.get(context).dao()
    // Outlives any screen, so a save is never cut off halfway.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val clipFolder = File(context.filesDir, "clips").apply { mkdirs() }

    val goals = dao.goals()
    val milestones = dao.milestones()
    val notes = dao.notes()
    val practiceDays = dao.practiceDays()
    val logs = dao.logs()

    fun add(entry: LogEntry) = write { add(entry) }
    fun update(entry: LogEntry) = write { update(entry) }
    fun delete(entry: LogEntry) = write {
        delete(entry)
        deleteClips(listOf(entry.audioFile))
    }

    fun clip(name: String) = File(clipFolder, name)

    /** For a recording that was dropped before it was saved to anything. */
    fun discardClip(name: String) {
        scope.launch { clip(name).delete() }
    }

    private fun write(block: suspend LakeDao.() -> Unit) {
        scope.launch { dao.block() }
    }

    private fun deleteClips(names: List<String?>) = names.filterNotNull().forEach { clip(it).delete() }

    fun addGoal(goal: Goal, onAdded: (Long) -> Unit) {
        scope.launch {
            val id = dao.add(goal)
            launch(Dispatchers.Main) { onAdded(id) }
        }
    }

    val targetChanges = dao.targetChanges()

    /** A new weekly target applies from the current week onwards. */
    fun update(goal: Goal) = write {
        val before = targetOf(goal.id)
        if (before != null && before != goal.weeklyTarget) {
            addIfNew(TargetChange(goal.id, 0, before))
            put(TargetChange(goal.id, Streaks.monday(LocalDate.now()), goal.weeklyTarget))
        }
        update(goal)
    }

    /** The database removes the goal's entries; their clips have to be removed here. */
    fun delete(goal: Goal, clips: List<String?>) = write {
        delete(goal)
        deleteClips(clips)
    }

    fun add(milestone: Milestone) = write { add(milestone) }
    fun update(milestone: Milestone) = write { update(milestone) }
    fun delete(milestone: Milestone) = write {
        delete(milestone)
        deleteClips(listOf(milestone.audioFile))
    }

    fun add(note: Note) = write { add(note) }
    fun update(note: Note) = write { update(note) }
    fun delete(note: Note) = write {
        delete(note)
        deleteClips(listOf(note.audioFile))
    }

    fun setPractised(goalId: Long, epochDay: Long, practised: Boolean) = write {
        val day = PracticeDay(goalId, epochDay)
        if (practised) add(day) else delete(day)
    }
}
