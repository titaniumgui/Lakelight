package io.github.lakelight.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.github.lakelight.data.LakeDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** A backup that has been read and checked, waiting for the choice to merge or replace. */
class PendingImport(val data: BackupData, val staging: File)

/** Moves records between the database and a file the person chose. */
class Backups(private val context: Context, private val clipFolder: File) {
    private val database = LakeDatabase.get(context)
    private val dao = database.dao()
    private val staging = File(context.cacheDir, "import")

    private suspend fun snapshot(settings: Settings) = database.withTransaction {
        BackupData(
            System.currentTimeMillis(),
            dao.goals().first(),
            dao.milestones().first(),
            dao.notes().first(),
            dao.practiceDays().first(),
            dao.targetChanges().first(),
            settings,
            dao.logs().first()
        )
    }

    suspend fun export(target: Uri, settings: Settings, password: CharArray): BackupData = withContext(Dispatchers.IO) {
        val data = snapshot(settings)
        // "wt" empties an existing file first, so no old bytes are left at the end.
        val output = context.contentResolver.openOutputStream(target, "wt")
            ?: throw IOException("The file could not be opened.")
        output.use { raw ->
            BackupCrypto.encrypting(raw, password).use { BackupFile.write(data, clipFolder, it) }
        }
        data
    }

    /**
     * Nothing on the phone changes here. Throws [NeedsPassword] for an encrypted file when no
     * password is given. Backups made before encryption still open without one.
     */
    suspend fun open(source: Uri, password: CharArray?): PendingImport = withContext(Dispatchers.IO) {
        discard()
        val input = context.contentResolver.openInputStream(source)?.buffered()
            ?: throw IOException("The file could not be opened.")
        var finished = false
        try {
            input.use {
                val content = if (BackupCrypto.isEncrypted(input)) {
                    BackupCrypto.decrypting(input, password ?: throw NeedsPassword())
                } else input
                staging.mkdirs()
                val data = BackupFile.read(content, staging)
                finished = true
                PendingImport(data, staging)
            }
        } finally {
            // Unpacked clips are plain audio, so none are left behind after a failure.
            if (!finished) discard()
        }
    }

    fun discard() {
        staging.deleteRecursively()
    }

    /** Adds what the phone lacks. Returns how many goals, milestones, notes and days were added. */
    suspend fun merge(pending: PendingImport): Int = apply(pending, replace = false)

    suspend fun replace(pending: PendingImport) {
        apply(pending, replace = true)
    }

    private suspend fun apply(pending: PendingImport, replace: Boolean): Int = withContext(Dispatchers.IO) {
        val copied = mutableListOf<File>()
        // Imported clips get fresh names, so they can never overwrite one already here.
        fun adopt(name: String?): String? {
            if (name == null) return null
            val target = File(clipFolder, "${UUID.randomUUID()}.wav")
            File(pending.staging, name).copyTo(target)
            copied.add(target)
            return target.name
        }
        var added = 0
        var finished = false
        try {
            val oldClips = database.withTransaction {
                val before = snapshot(pending.data.settings)
                val phone = if (replace) {
                    before.goals.forEach { dao.delete(it) }
                    before.copy(
                        goals = emptyList(), milestones = emptyList(), notes = emptyList(),
                        practiceDays = emptyList(), logs = emptyList()
                    )
                } else before
                planMerge(phone, pending.data).forEach { plan ->
                    val id = plan.existingId ?: dao.add(plan.goal.copy(id = 0)).also { added++ }
                    plan.records.milestones.forEach {
                        dao.add(it.copy(id = 0, goalId = id, audioFile = adopt(it.audioFile)))
                        added++
                    }
                    plan.records.notes.forEach {
                        dao.add(it.copy(id = 0, goalId = id, audioFile = adopt(it.audioFile)))
                        added++
                    }
                    plan.records.logs.forEach {
                        dao.add(it.copy(id = 0, goalId = id, audioFile = adopt(it.audioFile)))
                        added++
                    }
                    plan.records.practiceDays.forEach {
                        dao.add(it.copy(goalId = id))
                        added++
                    }
                    plan.records.targetChanges.forEach { dao.addIfNew(it.copy(goalId = id)) }
                }
                if (replace) before.clipNames else emptyList()
            }
            finished = true
            // Only once the new records are safely stored.
            oldClips.forEach { File(clipFolder, it).delete() }
        } finally {
            // A failed import leaves the database untouched, so its copies must go too.
            if (!finished) copied.forEach { it.delete() }
        }
        discard()
        added
    }
}
