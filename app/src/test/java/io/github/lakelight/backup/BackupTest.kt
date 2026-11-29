package io.github.lakelight.backup

import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.data.Milestone
import io.github.lakelight.data.Note
import io.github.lakelight.data.PracticeDay
import io.github.lakelight.data.TargetChange
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    @get:Rule val folder = TemporaryFolder()

    private val data = BackupData(
        createdAt = 1000,
        goals = listOf(Goal(7, "Learn German", "GARDEN", 3, 100, "Coffee", "DEEP_SEA", "Hold a conversation", 20500)),
        milestones = listOf(Milestone(goalId = 7, title = "Order „Kaffee“", doneAt = 500, audioFile = "11.wav", createdAt = 200)),
        notes = listOf(Note(goalId = 7, text = "der, die, das", isHint = true, createdAt = 300)),
        practiceDays = listOf(PracticeDay(7, 20000)),
        targetChanges = listOf(TargetChange(7, 0, 2)),
        settings = Settings("de-DE", 0, 55, "VOYAGE", "Become a finisher", 20600),
        logs = listOf(LogEntry(goalId = 7, epochDay = 20001, activity = "Speaking", amount = 20, unit = "minutes", note = "native speaker", createdAt = 400))
    )

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
        }
        return bytes.toByteArray()
    }

    private fun written(clips: File) = ByteArrayOutputStream().also { BackupFile.write(data, clips, it) }.toByteArray()

    private fun read(bytes: ByteArray, into: File) = BackupFile.read(ByteArrayInputStream(bytes), into)

    @Test fun everythingComesBack() {
        val clips = folder.newFolder("clips")
        File(clips, "11.wav").writeBytes(byteArrayOf(1, 2, 3))
        val staging = folder.newFolder("staging")
        assertEquals(data, read(written(clips), staging))
        assertArrayEquals(byteArrayOf(1, 2, 3), File(staging, "11.wav").readBytes())
    }

    /** The whole path the app takes: zip inside encryption, from a stream that can be closed. */
    @Test fun anEncryptedBackupComesBackAndACutOneIsRefused() {
        val password = "lakelight-test-only".toCharArray()
        val clips = folder.newFolder("clips")
        File(clips, "11.wav").writeBytes(ByteArray(150_000) { it.toByte() })
        val sealed = ByteArrayOutputStream().also { out ->
            BackupCrypto.encrypting(out, password, iterations = 1000).use { BackupFile.write(data, clips, it) }
        }.toByteArray()

        fun open(bytes: ByteArray) = BackupCrypto.decrypting(ByteArrayInputStream(bytes).buffered(), password)
            .use { BackupFile.read(it, folder.newFolder()) }

        assertEquals(data, open(sealed))
        assertThrows(BadBackup::class.java) { open(sealed.copyOf(sealed.size - 1)) }
    }

    @Test fun readingAPlainBackupFromABufferedFileWorks() {
        val staging = folder.newFolder("staging")
        written(folder.newFolder("clips")).inputStream().buffered().use { BackupFile.read(it, staging) }
    }

    @Test fun aBackupFromBeforeTheProgressLogStillOpens() {
        val old = "{\"app\":\"lakelight\",\"format\":1,\"createdAt\":1,\"goals\":[],\"milestones\":[],\"notes\":[]," +
            "\"practiceDays\":[],\"targetChanges\":[],\"settings\":{\"language\":\"en-US\",\"musicVolume\":1,\"effectsVolume\":1}}"
        assertEquals(emptyList<LogEntry>(), read(zip("backup.json" to old), folder.newFolder("staging")).logs)
    }

    @Test fun aMissingClipIsDroppedNotFatal() {
        val result = read(written(folder.newFolder("clips")), folder.newFolder("staging"))
        assertEquals(null, result.milestones.single().audioFile)
    }

    @Test fun filesCannotEscapeTheFolder() {
        val staging = folder.newFolder("staging")
        assertThrows(BadBackup::class.java) { read(zip("clips/../escaped.wav" to "x"), staging) }
        assertFalse(File(folder.root, "escaped.wav").exists())
    }

    @Test fun otherFilesAreRefused() {
        val staging = folder.newFolder("staging")
        assertThrows(BadBackup::class.java) { read("not a zip".toByteArray(), staging) }
        assertThrows(BadBackup::class.java) { read(zip("backup.json" to "{\"app\":\"other\"}"), staging) }
        assertThrows(BadBackup::class.java) { read(zip("backup.json" to "{"), staging) }
    }

    @Test fun mergingTheSameDataAddsNothing() {
        val plan = planMerge(data, data).single()
        assertEquals(7L, plan.existingId)
        assertEquals(0, plan.records.milestones.size + plan.records.notes.size + plan.records.practiceDays.size + plan.records.logs.size)
    }

    @Test fun mergingAddsOnlyWhatIsMissing() {
        val phone = data.copy(
            goals = listOf(data.goals.single().copy(id = 3, name = "Renamed")),
            milestones = emptyList(),
            notes = data.notes.map { it.copy(goalId = 3) },
            practiceDays = emptyList()
        )
        val plan = planMerge(phone, data).single()
        assertEquals(3L, plan.existingId)
        assertEquals(1, plan.records.milestones.size)
        assertEquals(0, plan.records.notes.size)
        assertEquals(1, plan.records.practiceDays.size)
    }

    @Test fun aDeletedGoalIsCreatedAgain() {
        val empty = data.copy(goals = emptyList(), milestones = emptyList(), notes = emptyList(), practiceDays = emptyList())
        val plan = planMerge(empty, data).single()
        assertEquals(null, plan.existingId)
        assertEquals(1, plan.records.notes.size)
    }
}
