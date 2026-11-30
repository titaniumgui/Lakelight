package io.github.lakelight.backup

import io.github.lakelight.voice.isLanguageTag
import io.github.lakelight.voice.encodeLanguages
import io.github.lakelight.voice.decodeLanguages
import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.data.Milestone
import io.github.lakelight.data.Note
import io.github.lakelight.data.PracticeDay
import io.github.lakelight.data.TargetChange
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class Settings(val language: String, val musicVolume: Int, val effectsVolume: Int, val homeSound: String = "",
    val bigPicture: String = "", val bigDay: Long = 0,
    val spoken: String = "")

data class BackupData(
    val createdAt: Long,
    val goals: List<Goal>,
    val milestones: List<Milestone>,
    val notes: List<Note>,
    val practiceDays: List<PracticeDay>,
    val targetChanges: List<TargetChange>,
    val settings: Settings,
    val logs: List<LogEntry> = emptyList()
) {
    val clipNames: List<String>
        get() = milestones.mapNotNull { it.audioFile } + notes.mapNotNull { it.audioFile } + logs.mapNotNull { it.audioFile }
}

/** A message that is safe to show to the person importing. */
class BadBackup(val reason: Reason) : IOException(reason.name) {
    enum class Reason { WRONG_PASSWORD, TOO_LARGE, FILE_TOO_LARGE, NOT_A_BACKUP, NEWER_VERSION, DAMAGED }
}

class NeedsPassword : IOException("This backup is encrypted.")

/**
 * A backup is a zip holding backup.json and the voice clips. A file being imported may come
 * from anywhere, so names and sizes are checked before anything is written.
 */
object BackupFile {
    private const val FORMAT = 2
    private const val DATA = "backup.json"
    private const val CLIPS = "clips/"
    private const val MAX_DATA_BYTES = 10L * 1024 * 1024
    private const val MAX_CLIP_BYTES = 20L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 1024L * 1024 * 1024

    // Plain file names only: no folders, so nothing can be written outside the target folder.
    private val clipName = Regex("[A-Za-z0-9_-]{1,80}\\.wav")

    fun write(data: BackupData, clipFolder: File, output: OutputStream) {
        // A clip that has gone missing is left out rather than failing the whole backup.
        val present = data.clipNames.filter { clipName.matches(it) && File(clipFolder, it).isFile }.toSet()
        val kept = data.copy(
            milestones = data.milestones.map { it.copy(audioFile = it.audioFile?.takeIf(present::contains)) },
            notes = data.notes.map { it.copy(audioFile = it.audioFile?.takeIf(present::contains)) },
            logs = data.logs.map { it.copy(audioFile = it.audioFile?.takeIf(present::contains)) }
        )
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(DATA))
            zip.write(encode(kept).toByteArray())
            zip.closeEntry()
            present.forEach { name ->
                zip.putNextEntry(ZipEntry(CLIPS + name))
                File(clipFolder, name).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Unpacks the clips into [staging] and returns the records. Reads [input] to its very
     * end, which an encrypted stream needs in order to confirm nothing was cut off or added.
     * The caller closes it.
     */
    fun read(input: InputStream, staging: File): BackupData {
        var json: String? = null
        val clips = mutableSetOf<String>()
        var total = 0L
        // Closing the zip reader must not close the file, which still has to be read to the end.
        val shielded = object : java.io.FilterInputStream(input) {
            override fun close() = Unit
        }
        ZipInputStream(shielded).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.removePrefix(CLIPS)
                if (entry.name == DATA) {
                    val bytes = java.io.ByteArrayOutputStream()
                    total += copyUpTo(zip, bytes, MAX_DATA_BYTES)
                    json = bytes.toString(Charsets.UTF_8.name())
                } else if (entry.name.startsWith(CLIPS) && clipName.matches(name)) {
                    File(staging, name).outputStream().use { total += copyUpTo(zip, it, MAX_CLIP_BYTES) }
                    clips.add(name)
                }
                if (total > MAX_TOTAL_BYTES) throw BadBackup(BadBackup.Reason.TOO_LARGE)
            }
        }
        // The zip reader stops before the end of the file.
        val rest = ByteArray(8 * 1024)
        while (input.read(rest) >= 0) Unit
        val data = decode(json ?: throw BadBackup(BadBackup.Reason.NOT_A_BACKUP))
        return data.copy(
            milestones = data.milestones.map { it.copy(audioFile = it.audioFile?.takeIf(clips::contains)) },
            notes = data.notes.map { it.copy(audioFile = it.audioFile?.takeIf(clips::contains)) },
            logs = data.logs.map { it.copy(audioFile = it.audioFile?.takeIf(clips::contains)) }
        )
    }

    private fun copyUpTo(input: InputStream, output: OutputStream, limit: Long): Long {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return total
            total += count
            if (total > limit) throw BadBackup(BadBackup.Reason.FILE_TOO_LARGE)
            output.write(buffer, 0, count)
        }
    }

    private fun <T> array(items: List<T>, fill: JSONObject.(T) -> Unit) =
        JSONArray().also { array -> items.forEach { array.put(JSONObject().apply { fill(it) }) } }

    private fun encode(data: BackupData): String = JSONObject()
        .put("app", "lakelight")
        .put("format", FORMAT)
        .put("createdAt", data.createdAt)
        .put("goals", array(data.goals) {
            put("id", it.id).put("name", it.name).put("world", it.world).put("weeklyTarget", it.weeklyTarget)
                .put("createdAt", it.createdAt).put("reward", it.reward).put("sound", it.sound)
                .put("future", it.future).put("futureDay", it.futureDay)
        })
        .put("milestones", array(data.milestones) {
            put("goalId", it.goalId).put("title", it.title).put("createdAt", it.createdAt)
            it.doneAt?.let { at -> put("doneAt", at) }
            it.audioFile?.let { name -> put("audio", name) }
        })
        .put("notes", array(data.notes) {
            put("goalId", it.goalId).put("text", it.text).put("hint", it.isHint).put("createdAt", it.createdAt)
            it.audioFile?.let { name -> put("audio", name) }
        })
        .put("logs", array(data.logs) {
            put("goalId", it.goalId).put("day", it.epochDay).put("activity", it.activity).put("amount", it.amount)
                .put("unit", it.unit).put("note", it.note).put("createdAt", it.createdAt)
            it.audioFile?.let { name -> put("audio", name) }
        })
        .put("practiceDays", array(data.practiceDays) { put("goalId", it.goalId).put("day", it.epochDay) })
        .put("targetChanges", array(data.targetChanges) {
            put("goalId", it.goalId).put("fromMonday", it.fromMonday).put("days", it.days)
        })
        .put(
            "settings",
            JSONObject().put("language", data.settings.language)
                .put("musicVolume", data.settings.musicVolume).put("effectsVolume", data.settings.effectsVolume)
                .put("homeSound", data.settings.homeSound)
                .put("spoken", data.settings.spoken).put("bigPicture", data.settings.bigPicture).put("bigDay", data.settings.bigDay)
        )
        .toString()

    private fun <T> JSONObject.list(key: String, item: (JSONObject) -> T): List<T> {
        val array = getJSONArray(key)
        return List(array.length()) { item(array.getJSONObject(it)) }
    }

    private fun JSONObject.audio() = if (has("audio")) getString("audio") else null

    private fun decode(text: String): BackupData = try {
        val root = JSONObject(text)
        if (root.optString("app") != "lakelight") throw BadBackup(BadBackup.Reason.NOT_A_BACKUP)
        if (root.getInt("format") > FORMAT) throw BadBackup(BadBackup.Reason.NEWER_VERSION)
        val goals = root.list("goals") {
            Goal(
                it.getLong("id"), it.getString("name"), it.getString("world"),
                it.getInt("weeklyTarget").coerceIn(1, 7), it.getLong("createdAt"), it.optString("reward"), it.optString("sound"),
                it.optString("future"), it.optLong("futureDay")
            )
        }
        val settings = root.getJSONObject("settings")
        // Backups made before the progress log have no list for it.
        val logs = if (root.has("logs")) root.list("logs") {
            LogEntry(
                goalId = it.getLong("goalId"), epochDay = it.getLong("day"), activity = it.getString("activity"),
                amount = it.getInt("amount").coerceAtLeast(0), unit = it.getString("unit"), note = it.optString("note"),
                audioFile = it.audio(), createdAt = it.getLong("createdAt")
            )
        } else emptyList()
        val data = BackupData(
            createdAt = root.getLong("createdAt"),
            goals = goals,
            milestones = root.list("milestones") {
                Milestone(
                    goalId = it.getLong("goalId"), title = it.getString("title"),
                    doneAt = if (it.has("doneAt")) it.getLong("doneAt") else null,
                    audioFile = it.audio(), createdAt = it.getLong("createdAt")
                )
            },
            notes = root.list("notes") {
                Note(
                    goalId = it.getLong("goalId"), text = it.getString("text"), isHint = it.getBoolean("hint"),
                    audioFile = it.audio(), createdAt = it.getLong("createdAt")
                )
            },
            practiceDays = root.list("practiceDays") { PracticeDay(it.getLong("goalId"), it.getLong("day")) },
            targetChanges = root.list("targetChanges") {
                TargetChange(it.getLong("goalId"), it.getLong("fromMonday"), it.getInt("days").coerceIn(1, 7))
            },
            settings = Settings(
                settings.getString("language").takeIf(::isLanguageTag) ?: "en-US",
                settings.getInt("musicVolume").coerceIn(0, 100),
                settings.getInt("effectsVolume").coerceIn(0, 100),
                settings.optString("homeSound"),
                settings.optString("bigPicture"),
                settings.optLong("bigDay"),
                encodeLanguages(decodeLanguages(settings.optString("spoken")))
            ),
            logs = logs
        )
        val ids = goals.map { it.id }.toSet()
        val owners = data.milestones.map { it.goalId } + data.notes.map { it.goalId } +
            data.practiceDays.map { it.goalId } + data.targetChanges.map { it.goalId } + data.logs.map { it.goalId }
        if (ids.size != goals.size || !ids.containsAll(owners)) throw BadBackup(BadBackup.Reason.DAMAGED)
        data
    } catch (e: JSONException) {
        throw BadBackup(BadBackup.Reason.DAMAGED)
    }
}
