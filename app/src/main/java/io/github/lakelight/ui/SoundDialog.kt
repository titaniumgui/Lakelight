package io.github.lakelight.ui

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
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Sound") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Background: ${if (music == 0) "off" else "$music%"}", fontWeight = FontWeight.Bold)
                Slider(music / 100f, { apply((it * 100).roundToInt(), effects) })
                Text("Effects: ${if (effects == 0) "off" else "$effects%"}", fontWeight = FontWeight.Bold)
                Slider(effects / 100f, { apply(music, (it * 100).roundToInt()) }, onValueChangeFinished = tryEffect)
                Text("The background stays quiet while other apps are playing audio and while you record.")
                Text("Home screen sound", fontWeight = FontWeight.Bold)
                SoundChoice(home, usual = Ambience.HOME.label + " (usual)", withHome = false) {
                    home = it
                    chooseHomeSound(it)
                }
                Text("Each goal has its own sound under Edit goal.")
            }
        },
        confirmButton = { TextButton(dismiss) { Text("Done") } },
        dismissButton = { TextButton({ apply(0, 0) }) { Text("Mute all") } }
    )
}
