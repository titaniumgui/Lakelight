package io.github.lakelight

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import io.github.lakelight.backup.Backups
import io.github.lakelight.backup.BadBackup
import io.github.lakelight.backup.PendingImport
import io.github.lakelight.backup.Settings
import io.github.lakelight.backup.NeedsPassword
import io.github.lakelight.playback.ClipPlayer
import io.github.lakelight.ui.PasswordDialog
import io.github.lakelight.ui.PlayBar
import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.log.SpokenAmount
import io.github.lakelight.ui.LogDialog
import io.github.lakelight.ui.StatsScreen
import io.github.lakelight.ui.BackupDialog
import io.github.lakelight.ui.ImportDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.lakelight.backup.FingerprintVault
import kotlinx.coroutines.launch
import io.github.lakelight.data.Milestone
import io.github.lakelight.data.Note
import io.github.lakelight.data.Store
import io.github.lakelight.sound.Ambience
import io.github.lakelight.sound.Effect
import io.github.lakelight.sound.SoundPlayer
import io.github.lakelight.trophy.Trophy
import io.github.lakelight.ui.SoundDialog
import io.github.lakelight.ui.Celebration
import io.github.lakelight.ui.CelebrationDialog
import io.github.lakelight.ui.TrophyScreen
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import io.github.lakelight.future.outlook
import io.github.lakelight.ui.FutureDialog
import io.github.lakelight.ui.Cream
import io.github.lakelight.ui.Ember
import io.github.lakelight.ui.EntryDialog
import io.github.lakelight.ui.EntryKind
import io.github.lakelight.ui.GoalDialog
import io.github.lakelight.ui.GoalScreen
import io.github.lakelight.ui.HomeScreen
import io.github.lakelight.ui.Night
import io.github.lakelight.ui.VoiceSheet
import io.github.lakelight.ui.World
import io.github.lakelight.voice.VoiceCapture

/** What is open on top of the current screen. */
private sealed interface Overlay {
    data object None : Overlay
    data class GoalEditor(val goal: Goal?) : Overlay
    data class MilestoneEditor(val milestone: Milestone?) : Overlay
    data class NoteEditor(val note: Note?) : Overlay
    data object Voice : Overlay
    data object Sound : Overlay
    data object Backup : Overlay
    data class Future(val goal: Goal) : Overlay
    data object BigPicture : Overlay
    /** [isNew] entries are not stored yet. */
    data class Log(val entry: LogEntry, val isNew: Boolean) : Overlay
}

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private lateinit var voice: VoiceCapture
    private lateinit var sound: SoundPlayer
    private lateinit var backups: Backups
    private lateinit var vault: FingerprintVault

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(applicationContext)
        voice = VoiceCapture(applicationContext, store.clipFolder)
        sound = SoundPlayer(applicationContext)
        backups = Backups(applicationContext, store.clipFolder)
        vault = FingerprintVault(this)
        // Clears anything unpacked by an import that was never finished.
        backups.discard()
        // The volume keys should change these sounds even while they are silent.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF4A3A8C))) { App() }
        }
    }

    override fun onStart() {
        super.onStart()
        sound.onForeground()
    }

    /** The microphone is only ever used while the app is on screen. */
    override fun onStop() {
        voice.stop()
        sound.onBackground()
        super.onStop()
    }

    override fun onDestroy() {
        voice.discard()
        sound.release()
        super.onDestroy()
    }

    private fun play(name: String, title: String) {
        sound.hush()
        if (!ClipPlayer.play(this, store.clip(name), title)) {
            Toast.makeText(this, "That voice clip could not be played.", Toast.LENGTH_SHORT).show()
        }
    }

    @Composable
    private fun App() {
        val goals by store.goals.collectAsState(initial = emptyList())
        val milestones by store.milestones.collectAsState(initial = emptyList())
        val notes by store.notes.collectAsState(initial = emptyList())
        val days by store.practiceDays.collectAsState(initial = emptyList())
        val practised = remember(days) { days.groupBy({ it.goalId }, { it.epochDay }).mapValues { it.value.toSet() } }

        val changes by store.targetChanges.collectAsState(initial = emptyList())
        // Worked out again after a night away, so a new week is noticed.
        val today = LocalDate.now()
        val logs by store.logs.collectAsState(initial = emptyList())
        val records = Records(goals, milestones, notes, practised, changes, logs)
        var showStats by rememberSaveable { mutableStateOf(false) }
        val streaks = remember(records, today) { records.streaks(today) }
        val earned = remember(records, today) { Trophy.earned(records.histories(today)) }
        var celebration by remember { mutableStateOf<Celebration?>(null) }
        var showTrophies by rememberSaveable { mutableStateOf(false) }
        /** Celebrates a change straight away, without waiting for the database to report it. */
        fun celebrate(after: Records, milestone: String? = null, reward: String = "") {
            val fresh = (Trophy.earned(after.histories(today)) - earned).toList()
            if (milestone != null || fresh.isNotEmpty()) {
                celebration = Celebration(milestone, reward, fresh)
                sound.play(Effect.FANFARE)
            } else {
                sound.play(Effect.PRACTICE)
            }
        }

        var openId by rememberSaveable { mutableLongStateOf(0L) }
        var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
        val preferences = remember { getSharedPreferences("settings", MODE_PRIVATE) }
        var language by remember { mutableStateOf(preferences.getString("language", "en-US")!!) }
        val goal = goals.firstOrNull { it.id == openId }
        val close = { overlay = Overlay.None }

        val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) voice.start(language)
            else Toast.makeText(this, "Recording needs the microphone. You can still type.", Toast.LENGTH_LONG).show()
        }
        val record = {
            ClipPlayer.stop()
            sound.hush()
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice.start(language)
            else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }

        val scope = rememberCoroutineScope()
        var busy by remember { mutableStateOf(false) }
        var backupStatus by remember { mutableStateOf<String?>(null) }
        var pendingImport by remember { mutableStateOf<PendingImport?>(null) }
        // Held only while the file picker is open or a file waits for its password.
        var exportPassword by remember { mutableStateOf<CharArray?>(null) }
        var choosingPassword by remember { mutableStateOf(false) }
        var lockedFile by remember { mutableStateOf<Uri?>(null) }
        var bigPicture by remember { mutableStateOf(preferences.getString("bigPicture", "").orEmpty()) }
        var bigDay by remember { mutableLongStateOf(preferences.getLong("bigDay", 0L)) }
        fun keepBigPicture(text: String, day: Long) {
            bigPicture = text
            bigDay = day
            preferences.edit().putString("bigPicture", text).putLong("bigDay", day).apply()
        }
        var hasFingerprint by remember { mutableStateOf(vault.hasPassword) }
        fun fingerprintNotSaved() {
            Toast.makeText(this, "Fingerprint unlock was not set up.", Toast.LENGTH_SHORT).show()
        }
        fun settings() = Settings(language, sound.musicVolume, sound.effectsVolume, sound.homeSound, bigPicture, bigDay)
        /** Runs one backup step, turning any failure into a message. */
        fun backupTask(task: suspend () -> Unit) {
            busy = true
            backupStatus = null
            scope.launch {
                try {
                    task()
                } catch (e: BadBackup) {
                    backupStatus = e.message
                } catch (e: Exception) {
                    // Storage, permission and database failures all end up here.
                    if (e is CancellationException) throw e
                    Log.w("Lakelight", "Backup failed", e)
                    backupStatus = "That did not work. Nothing on this phone was changed."
                } finally {
                    busy = false
                }
            }
        }
        val exportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val password = exportPassword
            exportPassword = null
            if (uri != null && password == null) {
                backupStatus = "The password was lost. Please export again."
            } else if (uri != null && password != null) backupTask {
                val data = try {
                    backups.export(uri, settings(), password)
                } finally {
                    password.fill(' ')
                }
                backupStatus = "Exported ${data.goals.size} ${if (data.goals.size == 1) "goal" else "goals"}."
            }
        }
        val importFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) backupTask {
                try {
                    pendingImport = backups.open(uri, null)
                } catch (e: NeedsPassword) {
                    lockedFile = uri
                }
            }
        }

        var homeSound by remember { mutableStateOf(sound.homeSound) }
        // The world and sound being tried in the goal editor.
        var trying by remember(overlay) { mutableStateOf<Pair<String, String>?>(null) }
        // The background follows the world on screen, and keeps out of the way of voice.
        val ambience = if (overlay == Overlay.Voice || ClipPlayer.now != null) {
            null
        } else if (trying != null) {
            trying?.let { Ambience.forGoal(it.first, it.second) }
        } else if (goal == null || showTrophies || showStats) {
            Ambience.forGoal(Ambience.HOME.name, homeSound)
        } else {
            Ambience.forGoal(World.of(goal.world).name, goal.sound)
        }
        LaunchedEffect(ambience) {
            if (ambience == null) sound.hush() else sound.setBackground(ambience)
        }

        // Light status bar icons over the dark home screen, dark ones over a world.
        SideEffect {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            window.insetsController?.setSystemBarsAppearance(if (goal == null || showTrophies || showStats) 0 else light, light)
        }
        BackHandler(enabled = goal != null) { openId = 0L }
        BackHandler(enabled = showTrophies) { showTrophies = false }
        // Declared last, so Back leaves the stats before leaving the goal underneath.
        BackHandler(enabled = showStats) { showStats = false }
        fun newEntry(goalId: Long, note: String = "", clip: String? = null): Overlay.Log {
            val latest = logs.lastOrNull { it.goalId == goalId }
            val spoken = SpokenAmount.find(note)
            return Overlay.Log(
                LogEntry(
                    goalId = goalId, epochDay = today.toEpochDay(), activity = "",
                    amount = spoken?.first ?: 0, unit = spoken?.second ?: latest?.unit ?: "minutes",
                    note = note, audioFile = clip
                ),
                isNew = true
            )
        }

        Scaffold(
            containerColor = goal?.takeUnless { showTrophies || showStats }?.let { World.of(it.world).background } ?: Night,
            floatingActionButtonPosition = FabPosition.Center,
            bottomBar = {
                ClipPlayer.now?.let { PlayBar(it, Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) }
            },
            floatingActionButton = {
                if (goals.isNotEmpty() && !showTrophies && !showStats) {
                    ExtendedFloatingActionButton(
                        onClick = { overlay = Overlay.Voice },
                        containerColor = Ember,
                        contentColor = Cream
                    ) { Text("● Say it", fontWeight = FontWeight.Bold) }
                }
            }
        ) { inner ->
            // Extra room at the bottom so the button never hides the last entry.
            val padding = PaddingValues(
                top = inner.calculateTopPadding(),
                bottom = inner.calculateBottomPadding() + androidx.compose.ui.unit.Dp(88f)
            )
            if (showStats) {
                StatsScreen(goal, goals, logs, padding, back = { showStats = false }, records = records) {
                    overlay = Overlay.Log(it, isNew = false)
                }
            } else if (showTrophies) {
                TrophyScreen(earned, goals, milestones, padding) { showTrophies = false }
            } else if (goal == null) {
                HomeScreen(
                    goals, milestones, records.practisedDays(), streaks, padding,
                    open = {
                        openId = it.id
                        sound.play(Effect.OPEN)
                    },
                    newGoal = { overlay = Overlay.GoalEditor(null) },
                    trophiesEarned = earned.size,
                    openTrophies = { showTrophies = true },
                    openSound = { overlay = Overlay.Sound },
                    openBackup = {
                        backupStatus = null
                        overlay = Overlay.Backup
                    },
                    logs = logs,
                    logProgress = { overlay = newEntry(it.id) },
                    openStats = { showStats = true },
                    bigPicture = bigPicture,
                    bigDay = bigDay,
                    // Across all goals, counted from the oldest one.
                    bigOutlook = outlook(
                        milestones.mapNotNull { milestone ->
                            milestone.doneAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
                        },
                        milestones.size,
                        goals.minOfOrNull { Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
                            ?: today.toEpochDay(),
                        bigDay.takeIf { it != 0L },
                        today
                    ),
                    editBigPicture = { overlay = Overlay.BigPicture }
                )
            } else {
                GoalScreen(
                    goal = goal,
                    milestones = milestones.filter { it.goalId == goal.id },
                    notes = notes.filter { it.goalId == goal.id },
                    practised = records.practisedDays()[goal.id].orEmpty(),
                    streak = streaks[goal.id],
                    contentPadding = padding,
                    back = { openId = 0L },
                    editGoal = { overlay = Overlay.GoalEditor(goal) },
                    togglePractice = toggle@{ day, on ->
                        if (!on && logs.any { it.goalId == goal.id && it.epochDay == day }) {
                            Toast.makeText(this@MainActivity, "That day has a log entry. Delete the entry to clear it.", Toast.LENGTH_LONG).show()
                            // A hand-made mark for the same day goes, so deleting the entry later really clears it.
                            store.setPractised(goal.id, day, false)
                            return@toggle
                        }
                        store.setPractised(goal.id, day, on)
                        if (on) {
                            val days = practised[goal.id].orEmpty() + day
                            celebrate(records.copy(practised = practised + (goal.id to days)))
                        }
                    },
                    toggleMilestone = { milestone ->
                        val reached = milestone.doneAt == null
                        val changed = milestone.copy(doneAt = if (reached) System.currentTimeMillis() else null)
                        store.update(changed)
                        if (reached) {
                            val after = milestones.map { if (it.id == changed.id) changed else it }
                            celebrate(records.copy(milestones = after), milestone.title, goal.reward)
                        }
                    },
                    editMilestone = { overlay = Overlay.MilestoneEditor(it) },
                    editNote = { overlay = Overlay.NoteEditor(it) },
                    play = { play(it, goal.name) },
                    logs = logs.filter { it.goalId == goal.id },
                    logProgress = { overlay = newEntry(goal.id) },
                    editLog = { overlay = Overlay.Log(it, isNew = false) },
                    openStats = { showStats = true },
                    editFuture = { overlay = Overlay.Future(goal) }
                )
            }
        }

        celebration?.let { CelebrationDialog(it) { celebration = null } }

        when (val open = overlay) {
            Overlay.None -> {}

            is Overlay.GoalEditor -> GoalDialog(
                goal = open.goal,
                dismiss = close,
                delete = open.goal?.let { existing ->
                    {
                        val clips = logs.filter { it.goalId == existing.id }.map { it.audioFile } +
                            milestones.filter { it.goalId == existing.id }.map { it.audioFile } +
                            notes.filter { it.goalId == existing.id }.map { it.audioFile }
                        ClipPlayer.stop()
                        store.delete(existing, clips)
                        openId = 0L
                        close()
                    }
                },
                preview = { world, choice -> trying = world to choice },
                save = { name, world, target, reward, goalSound ->
                    if (open.goal == null) {
                        store.addGoal(Goal(name = name, world = world.name, weeklyTarget = target, reward = reward, sound = goalSound)) { openId = it }
                    } else {
                        store.update(open.goal.copy(name = name, world = world.name, weeklyTarget = target, reward = reward, sound = goalSound))
                    }
                    close()
                }
            )

            is Overlay.MilestoneEditor -> EntryDialog(
                title = if (open.milestone == null) "New milestone" else "Edit milestone",
                initialText = open.milestone?.title.orEmpty(),
                initialKind = EntryKind.MILESTONE,
                kinds = listOf(EntryKind.MILESTONE),
                dismiss = close,
                delete = open.milestone?.let { existing -> { ClipPlayer.stop(); store.delete(existing); close() } },
                save = { text, _ ->
                    if (open.milestone == null) store.add(Milestone(goalId = openId, title = text))
                    else store.update(open.milestone.copy(title = text))
                    sound.play(Effect.SAVE)
                    close()
                }
            )

            is Overlay.NoteEditor -> EntryDialog(
                title = if (open.note == null) "New note or hint" else "Edit",
                initialText = open.note?.text.orEmpty(),
                initialKind = if (open.note?.isHint == true) EntryKind.HINT else EntryKind.NOTE,
                kinds = listOf(EntryKind.NOTE, EntryKind.HINT),
                dismiss = close,
                delete = open.note?.let { existing -> { ClipPlayer.stop(); store.delete(existing); close() } },
                save = { text, kind ->
                    val isHint = kind == EntryKind.HINT
                    if (open.note == null) store.add(Note(goalId = openId, text = text, isHint = isHint))
                    else store.update(open.note.copy(text = text, isHint = isHint))
                    sound.play(Effect.SAVE)
                    close()
                }
            )

            Overlay.Sound -> SoundDialog(
                startMusic = sound.musicVolume,
                startEffects = sound.effectsVolume,
                startHomeSound = homeSound,
                chooseHomeSound = {
                    homeSound = it
                    sound.chooseHomeSound(it)
                },
                change = sound::setVolumes,
                tryEffect = { sound.play(Effect.PRACTICE) },
                dismiss = close
            )

            Overlay.Backup -> {
                val pending = pendingImport
                val locked = lockedFile
                fun saveAs(password: CharArray) {
                    exportPassword = password
                    exportTo.launch("lakelight-backup-${LocalDate.now()}.llbackup")
                }
                fun openLocked(file: Uri, password: CharArray, rememberIt: Boolean) = backupTask {
                    try {
                        pendingImport = backups.open(file, password)
                        lockedFile = null
                        // Only a password that has just opened the file is worth remembering.
                        if (rememberIt) {
                            val copy = password.copyOf()
                            withContext(Dispatchers.Main) { vault.remember(copy) { saved -> if (!saved) fingerprintNotSaved() } }
                        }
                    } finally {
                        password.fill(' ')
                    }
                }
                val canRemember = vault.available
                if (choosingPassword) {
                    PasswordDialog(
                        creating = true,
                        error = backupStatus,
                        busy = false,
                        useFingerprint = if (canRemember && vault.hasPassword) {
                            {
                                vault.recall(failed = { backupStatus = it }) {
                                    choosingPassword = false
                                    saveAs(it)
                                }
                            }
                        } else null,
                        canRemember = canRemember,
                        confirm = { password, rememberIt ->
                            choosingPassword = false
                            if (rememberIt) {
                                vault.remember(password.copyOf()) { saved ->
                                    if (!saved) fingerprintNotSaved()
                                    saveAs(password)
                                }
                            } else saveAs(password)
                        },
                        cancel = { choosingPassword = false }
                    )
                } else if (locked != null && pending == null) {
                    PasswordDialog(
                        creating = false,
                        error = backupStatus,
                        busy = busy,
                        useFingerprint = if (canRemember && vault.hasPassword) {
                            { vault.recall(failed = { backupStatus = it }) { openLocked(locked, it, false) } }
                        } else null,
                        canRemember = canRemember,
                        confirm = { password, rememberIt -> openLocked(locked, password, rememberIt) },
                        cancel = {
                            lockedFile = null
                            backupStatus = null
                        }
                    )
                } else if (pending == null) {
                    BackupDialog(
                        status = backupStatus,
                        busy = busy,
                        export = {
                            backupStatus = null
                            choosingPassword = true
                        },
                        // File apps do not know this kind of file, so any may be picked and is then checked.
                        import = { importFrom.launch(arrayOf("*/*")) },
                        forgetFingerprint = if (hasFingerprint || vault.hasPassword) {
                            {
                                vault.forget()
                                hasFingerprint = false
                                backupStatus = "Fingerprint unlock removed."
                            }
                        } else null,
                        dismiss = close
                    )
                } else {
                    ImportDialog(
                        data = pending.data,
                        busy = busy,
                        merge = {
                            backupTask {
                                val added = backups.merge(pending)
                                // Merging only adds, so the big picture is taken only if there is none here.
                                val incoming = pending.data.settings
                                if (bigPicture.isEmpty() && incoming.bigPicture.isNotEmpty()) {
                                    keepBigPicture(incoming.bigPicture, incoming.bigDay)
                                }
                                pendingImport = null
                                backupStatus = if (added == 0) "Nothing was missing." else "Merged. $added ${if (added == 1) "item" else "items"} added."
                            }
                        },
                        replace = {
                            backupTask {
                                ClipPlayer.stop()
                                backups.replace(pending)
                                val restored = pending.data.settings
                                language = restored.language
                                preferences.edit().putString("language", restored.language).apply()
                                sound.setVolumes(restored.musicVolume, restored.effectsVolume)
                                sound.chooseHomeSound(restored.homeSound)
                                homeSound = restored.homeSound
                                keepBigPicture(restored.bigPicture, restored.bigDay)
                                openId = 0L
                                pendingImport = null
                                backupStatus = "Restored from the backup."
                            }
                        },
                        cancel = {
                            backups.discard()
                            pendingImport = null
                        }
                    )
                }
            }

            is Overlay.Future -> FutureDialog(
                title = "Future goal",
                label = "Where should these milestones take you?",
                initialText = open.goal.future,
                initialDay = open.goal.futureDay,
                dismiss = close,
                save = { text, day ->
                    store.update(open.goal.copy(future = text, futureDay = day))
                    sound.play(Effect.SAVE)
                    close()
                }
            )

            Overlay.BigPicture -> FutureDialog(
                title = "My big picture",
                label = "What do all your goals add up to?",
                initialText = bigPicture,
                initialDay = bigDay,
                dismiss = close,
                save = { text, day ->
                    keepBigPicture(text, day)
                    sound.play(Effect.SAVE)
                    close()
                }
            )

            is Overlay.Log -> {
                val entry = open.entry
                val own = logs.filter { it.goalId == entry.goalId }
                LogDialog(
                    start = entry,
                    pastActivities = own.asReversed().map { it.activity }.distinct().take(8),
                    pastUnits = own.map { it.unit }.distinct(),
                    dismiss = {
                        ClipPlayer.stop()
                        // A recording that never got saved must not stay behind.
                        if (open.isNew) entry.audioFile?.let(store::discardClip)
                        close()
                    },
                    delete = if (open.isNew) null else {
                        {
                            ClipPlayer.stop()
                            store.delete(entry)
                            close()
                        }
                    },
                    play = { play(it, goals.firstOrNull { goal -> goal.id == entry.goalId }?.name.orEmpty()) },
                    save = { saved ->
                        ClipPlayer.stop()
                        if (open.isNew) {
                            store.add(saved)
                            celebrate(records.copy(logs = logs + saved))
                        } else {
                            store.update(saved)
                            sound.play(Effect.SAVE)
                        }
                        close()
                    }
                )
            }

            Overlay.Voice -> {
                val done = {
                    ClipPlayer.stop()
                    voice.discard()
                    close()
                }
                VoiceSheet(
                    voice = voice,
                    goals = goals,
                    startGoalId = goal?.id ?: goals.first().id,
                    language = language,
                    setLanguage = {
                        language = it
                        preferences.edit().putString("language", it).apply()
                    },
                    record = record,
                    play = { play(it, "New recording") },
                    dismiss = done,
                    save = { goalId, kind, text, clip ->
                        if (kind == EntryKind.PROGRESS) {
                            // The form opens so the activity and amount can be checked.
                            ClipPlayer.stop()
                            openId = goalId
                            voice.discard()
                            overlay = newEntry(goalId, if (clip != null && text.startsWith("Voice ")) "" else text, clip)
                            return@VoiceSheet
                        }
                        if (kind == EntryKind.MILESTONE) {
                            store.add(Milestone(goalId = goalId, title = text, audioFile = clip))
                        } else {
                            store.add(Note(goalId = goalId, text = text, isHint = kind == EntryKind.HINT, audioFile = clip))
                        }
                        openId = goalId
                        done()
                        sound.play(Effect.SAVE)
                    }
                )
            }
        }
    }
}
