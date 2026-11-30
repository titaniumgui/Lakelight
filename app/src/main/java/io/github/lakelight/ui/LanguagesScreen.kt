package io.github.lakelight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.R
import io.github.lakelight.voice.Download
import io.github.lakelight.voice.LanguageStatus
import io.github.lakelight.voice.SpeechLanguages
import io.github.lakelight.voice.languageGroups
import io.github.lakelight.voice.matchesLanguage
import io.github.lakelight.voice.worldLanguages
import io.github.lakelight.voice.languageName

private val Paper = Color(0xFFFFFAF0)
private val Ink = Color(0xFF2A2140)

/**
 * Choose the languages you speak and fetch what is needed to transcribe them. Used in the
 * welcome steps, from Settings and from the recording panel.
 */
@Composable
fun LanguagesScreen(
    speech: SpeechLanguages,
    chosen: List<String>,
    setChosen: (List<String>) -> Unit,
    /** The phone's own language tags. */
    phone: List<String>,
    doneLabel: String,
    done: () -> Unit,
    contentPadding: PaddingValues,
    online: Boolean = false
) {
    val res = words()
    val display = LocalConfiguration.current.locales[0]
    val name = { tag: String -> languageName(tag, display) }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { speech.refresh() }

    val support = speech.support
    fun status(tag: String) = support?.statusOf(tag) ?: LanguageStatus.UNKNOWN
    val world = remember(phone) { worldLanguages() + phone }
    val groups = remember(chosen, support, world, display) { languageGroups(chosen, support, world, name) }
    // Searching looks through hundreds of names, so it is only redone when something changes.
    val sections = remember(groups, search, display) {
        listOf(
            R.string.section_chosen to groups.chosen,
            R.string.section_transcribe to groups.transcribable,
            R.string.section_clip to groups.recordingOnly
        ).map { (title, tags) -> title to tags.filter { matchesLanguage(it, search, display) } }
            .filter { it.second.isNotEmpty() }
    }
    val fetchable = chosen.filter {
        status(it) == LanguageStatus.CAN_DOWNLOAD && (speech.downloads[it] == null || speech.downloads[it] == Download.Failed)
    }

    Column(Modifier.fillMaxSize().background(Night).padding(contentPadding)) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(res.getString(R.string.spoken_languages), color = Cream, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text(res.getString(R.string.spoken_intro), color = Cream)
                    Text(res.getString(if (online) R.string.lang_online_on else R.string.spoken_download_note), color = Cream, fontSize = 13.sp)
                    if (!speech.available) Text(res.getString(R.string.no_on_device), color = Glow, fontWeight = FontWeight.Bold)
                    else if (speech.checkFailed && support == null) Text(res.getString(R.string.lang_unknown), color = Glow)
                    else if (support == null) Text(res.getString(R.string.lang_checking), color = Glow)
                    OutlinedTextField(
                        search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(res.getString(R.string.search_language)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Cream, unfocusedTextColor = Cream,
                            focusedLabelColor = Glow, unfocusedLabelColor = Cream,
                            focusedBorderColor = Glow, unfocusedBorderColor = Cream, cursorColor = Glow
                        )
                    )
                    TextButton({ speech.refresh() }, colors = ButtonDefaults.textButtonColors(contentColor = Glow)) {
                        Text(res.getString(R.string.check_again), fontWeight = FontWeight.Bold)
                    }
                }
            }
            sections.forEach { (title, tags) ->
            item(key = "title$title") {
                Column(Modifier.padding(top = 8.dp)) {
                    Text(res.getString(title), color = Glow, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    if (title == R.string.section_clip) {
                        Text(res.getString(R.string.section_clip_note), color = Cream, fontSize = 13.sp)
                    }
                }
            }
            items(tags, key = { it }) { tag ->
                val on = tag in chosen
                val download = speech.downloads[tag]
                val state = status(tag)
                // One language must stay chosen, so there is always something to record in.
                val toggle = { setChosen(if (on) (chosen - tag).ifEmpty { chosen } else chosen + tag) }
                Row(
                    Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(16.dp)).clickable(onClick = toggle)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(on, { toggle() })
                    Column(Modifier.weight(1f)) {
                        Text(name(tag), color = Ink, fontWeight = FontWeight.Bold)
                        val line = when {
                            state == LanguageStatus.READY -> res.getString(R.string.lang_ready)
                            download is Download.Percent -> res.getString(R.string.lang_downloading_percent, download.done.toString())
                            download == Download.Scheduled -> res.getString(R.string.lang_waiting)
                            download == Download.Failed -> res.getString(R.string.lang_failed)
                            download == Download.Requested || state == LanguageStatus.DOWNLOADING -> res.getString(R.string.lang_downloading)
                            state == LanguageStatus.CAN_DOWNLOAD -> res.getString(R.string.lang_can_download)
                            state == LanguageStatus.CLIP_ONLY -> res.getString(R.string.lang_clip_only)
                            else -> null
                        }
                        line?.let { Text(it, color = Ink, fontSize = 13.sp) }
                    }
                    if (state == LanguageStatus.CAN_DOWNLOAD && (download == null || download == Download.Failed)) {
                        TextButton({
                            if (!on) setChosen(chosen + tag)
                            speech.download(tag)
                        }) { Text(res.getString(R.string.download), fontWeight = FontWeight.Bold) }
                    }
                }
            }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (fetchable.isNotEmpty()) {
                OutlinedButton(
                    { fetchable.forEach(speech::download) }, Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Glow)
                ) { Text(res.getString(R.string.download_selected, fetchable.size.toString()), fontWeight = FontWeight.Bold) }
            }
            Button(done, Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Ember)) {
                Text(doneLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
