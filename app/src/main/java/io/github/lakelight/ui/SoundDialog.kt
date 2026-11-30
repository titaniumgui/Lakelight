package io.github.lakelight.ui

import io.github.lakelight.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import io.github.lakelight.sound.Ambience
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Two volume sliders. Sliding either to zero turns that kind of sound off. */
@Composable
fun SoundDialog(
    startMusic: Int,
    startEffects: Int,
    startHomeSound: String,
    chooseHomeSound: (String) -> Unit,
    change: (Int, Int) -> Unit,
    tryEffect: () -> Unit,
    dismiss: () -> Unit
) {
    var music by remember { mutableIntStateOf(startMusic) }
    var effects by remember { mutableIntStateOf(startEffects) }
    var home by remember { mutableStateOf(startHomeSound) }
    fun apply(newMusic: Int, newEffects: Int) {
        music = newMusic
        effects = newEffects
        change(newMusic, newEffects)
    }
    val res = words()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(res.getString(R.string.sound)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(res.getString(R.string.background_level, if (music == 0) res.getString(R.string.off) else "$music%"), fontWeight = FontWeight.Bold)
                Slider(music / 100f, { apply((it * 100).roundToInt(), effects) })
                Text(res.getString(R.string.effects_level, if (effects == 0) res.getString(R.string.off) else "$effects%"), fontWeight = FontWeight.Bold)
                Slider(effects / 100f, { apply(music, (it * 100).roundToInt()) }, onValueChangeFinished = tryEffect)
                Text(res.getString(R.string.sound_quiet_note))
                Text(res.getString(R.string.home_sound), fontWeight = FontWeight.Bold)
                SoundChoice(home, usual = res.getString(R.string.sound_usual, res.soundName(Ambience.HOME)), withHome = false) {
                    home = it
                    chooseHomeSound(it)
                }
                Text(res.getString(R.string.goal_sound_note))
            }
        },
        confirmButton = { TextButton(dismiss) { Text(res.getString(R.string.done)) } },
        dismissButton = { TextButton({ apply(0, 0) }) { Text(res.getString(R.string.mute_all)) } }
    )
}
