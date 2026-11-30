package io.github.lakelight.ui

import io.github.lakelight.voice.languageName
import io.github.lakelight.voice.SpeechLanguages
import io.github.lakelight.voice.LanguageStatus
import io.github.lakelight.voice.Download
import androidx.compose.ui.platform.LocalConfiguration
import androidx.annotation.StringRes
import io.github.lakelight.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.lakelight.data.Goal
import io.github.lakelight.playback.ClipPlayer
import io.github.lakelight.voice.VoiceCapture

/** Lets a dialog shrink above the keyboard, so its buttons stay reachable. */
private val keyboardAware = DialogProperties(decorFitsSystemWindows = false)

enum class EntryKind(@StringRes val label: Int, @StringRes val voiceLabel: Int) {
    PROGRESS(R.string.kind_progress, R.string.voice_progress),
    MILESTONE(R.string.kind_milestone, R.string.voice_milestone),
    NOTE(R.string.note, R.string.voice_note),
    HINT(R.string.hint, R.string.voice_hint)
}

/** Typing: add or edit one milestone, note or hint. */
@Composable
fun EntryDialog(
    title: String,
    initialText: String,
    initialKind: EntryKind,
    kinds: List<EntryKind>,
    dismiss: () -> Unit,
    delete: (() -> Unit)?,
    save: (String, EntryKind) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var kind by remember { mutableStateOf(initialKind) }
    var confirmDelete by remember { mutableStateOf(false) }
    val res = words()
    AlertDialog(
        onDismissRequest = dismiss, modifier = Modifier.safeDrawingPadding(), properties = keyboardAware,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kinds.size > 1) KindChips(kinds, kind) { kind = it }
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(res.getString(kind.label)) }, minLines = 2)
                if (delete != null) {
                    TextButton({ if (confirmDelete) delete() else confirmDelete = true }) {
                        Text(res.getString(R.string.tap_again_delete).takeIf { confirmDelete } ?: res.getString(R.string.delete), color = Ember)
                    }
                }
            }
        },
        confirmButton = { TextButton({ save(text.trim(), kind) }, enabled = text.isNotBlank()) { Text(res.getString(R.string.save)) } },
        dismissButton = { TextButton(dismiss) { Text(res.getString(R.string.cancel)) } }
    )
}

@Composable
private fun KindChips(kinds: List<EntryKind>, selected: EntryKind, pick: (EntryKind) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val res = words()
        kinds.forEach { FilterChip(it == selected, { pick(it) }, { Text(res.getString(it.label)) }) }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalDialog(
    goal: Goal?,
    dismiss: () -> Unit,
    delete: (() -> Unit)?,
    /** Called as the world or sound changes, so the choice can be heard. */
    preview: (String, String) -> Unit,
    save: (String, World, Int, String, String) -> Unit
) {
    var sound by remember { mutableStateOf(goal?.sound.orEmpty()) }
    var name by remember { mutableStateOf(goal?.name.orEmpty()) }
    var reward by remember { mutableStateOf(goal?.reward.orEmpty()) }
    var world by remember { mutableStateOf(goal?.let { World.of(it.world) } ?: World.WORKSHOP) }
    var target by remember { mutableIntStateOf(goal?.weeklyTarget ?: 3) }
    var confirmDelete by remember { mutableStateOf(false) }
    val res = words()
    AlertDialog(
        onDismissRequest = dismiss, modifier = Modifier.safeDrawingPadding(), properties = keyboardAware,
        title = { Text(res.getString(if (goal == null) R.string.new_goal else R.string.edit_goal)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(res.getString(R.string.goal_question)) })
                Text(res.getString(R.string.world), fontWeight = FontWeight.Bold)
                world.Scene(Modifier.fillMaxWidth().height(80.dp))
                Text(res.getString(R.string.world_for, res.getString(world.label), res.getString(world.subject)), fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    World.entries.forEach {
                        FilterChip(it == world, {
                            world = it
                            preview(it.name, sound)
                        }, { Text(res.getString(it.label)) })
                    }
                }
                Text(res.getString(R.string.background_sound), fontWeight = FontWeight.Bold)
                SoundChoice(sound, usual = res.getString(R.string.match_world)) {
                    sound = it
                    preview(world.name, it)
                }
                Text(res.getString(R.string.practice_days_week), fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton({ target-- }, enabled = target > 1) { Text("−") }
                    Text("$target", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    OutlinedButton({ target++ }, enabled = target < 7) { Text("+") }
                }
                OutlinedTextField(reward, { reward = it }, Modifier.fillMaxWidth(), label = { Text(res.getString(R.string.reward_label)) })
                if (delete != null) {
                    TextButton({ if (confirmDelete) delete() else confirmDelete = true }) {
                        Text(res.getString(if (confirmDelete) R.string.delete_goal_confirm else R.string.delete_goal), color = Ember)
                    }
                }
            }
        },
        confirmButton = { TextButton({ save(name.trim(), world, target, reward.trim(), sound) }, enabled = name.isNotBlank()) { Text(res.getString(R.string.save)) } },
        dismissButton = { TextButton(dismiss) { Text(res.getString(R.string.cancel)) } }
    )
}

/** Speaking: record, check the transcript, then save it into a goal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSheet(
    voice: VoiceCapture,
    goals: List<Goal>,
    startGoalId: Long,
    language: String,
    setLanguage: (String) -> Unit,
    /** The languages this person speaks. */
    languages: List<String>,
    speech: SpeechLanguages,
    /** True when recordings are sent to the phone's online speech service. */
    online: Boolean,
    manageLanguages: () -> Unit,
    record: () -> Unit,
    play: (String) -> Unit,
    dismiss: () -> Unit,
    save: (Long, EntryKind, String, String?) -> Unit
) {
    val res = words()
    var goalId by remember { mutableLongStateOf(startGoalId) }
    var kind by remember { mutableStateOf(EntryKind.NOTE) }
    var text by remember { mutableStateOf("") }
    val recording = voice.phase == VoiceCapture.Phase.RECORDING
    val busy = recording || voice.phase == VoiceCapture.Phase.FINISHING

    // Follows the recognizer while it works; afterwards the text is the user's to edit.
    LaunchedEffect(voice.transcript, voice.phase) {
        if (voice.phase != VoiceCapture.Phase.IDLE && (voice.transcript.isNotEmpty() || recording)) text = voice.transcript
    }

    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(res.getString(R.string.say_it), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            val display = LocalConfiguration.current.locales[0]
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                languages.forEach { tag ->
                    FilterChip(tag == language, { setLanguage(tag) }, { Text(languageName(tag, display)) }, enabled = !busy)
                }
                FilterChip(false, manageLanguages, { Text(res.getString(R.string.more_languages)) }, enabled = !busy)
            }
            val state = speech.support?.statusOf(language)
            if (online) {
                Text(res.getString(R.string.voice_online_note), fontSize = 13.sp)
            } else if (state == LanguageStatus.CLIP_ONLY) {
                Text(res.getString(R.string.voice_try_online), fontSize = 13.sp)
            }
            // Offered before recording, so a missing language is not a surprise afterwards.
            if (!online && !busy && state == LanguageStatus.CAN_DOWNLOAD) {
                val download = speech.downloads[language]
                if (download is Download.Percent) {
                    Text(res.getString(R.string.lang_downloading_percent, download.done.toString()))
                } else if (download == Download.Requested || download == Download.Scheduled) {
                    Text(res.getString(R.string.lang_downloading))
                } else {
                    OutlinedButton({ speech.download(language) }) { Text(res.getString(R.string.download_language)) }
                }
            }
            Button(
                onClick = { if (recording) voice.stop() else record() },
                enabled = voice.phase != VoiceCapture.Phase.FINISHING,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ember)
            ) {
                Text(
                    when {
                        recording -> res.getString(R.string.recording_now)
                        voice.phase == VoiceCapture.Phase.FINISHING -> res.getString(R.string.finishing)
                        voice.clip != null -> res.getString(R.string.record_again)
                        else -> res.getString(R.string.start_recording)
                    },
                    fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
            }
            voice.problem?.let { Text(it, color = Ember) }
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(),
                label = { Text(res.getString(R.string.transcript_label)) }, minLines = 3, readOnly = busy
            )
            voice.clip?.let { file -> TextButton({ play(file.name) }) { Text(res.getString(R.string.play_clip)) } }
            ClipPlayer.now?.let { PlayBar(it) }
            KindChips(EntryKind.entries, kind) { kind = it }
            Text(res.getString(R.string.save_into), fontWeight = FontWeight.Bold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.forEach { FilterChip(it.id == goalId, { goalId = it.id }, { Text(it.name) }) }
            }
            Button(
                onClick = {
                    // A clip with no words is still worth keeping.
                    val words = text.trim().ifEmpty { res.getString(kind.voiceLabel) }
                    save(goalId, kind, words, voice.keepClip())
                },
                enabled = !busy && (text.isNotBlank() || voice.clip != null),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(res.getString(R.string.save)) }
        }
    }
}
