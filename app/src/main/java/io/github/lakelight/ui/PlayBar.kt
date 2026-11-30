package io.github.lakelight.ui

import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.R
import io.github.lakelight.playback.ClipPlayer
import io.github.lakelight.playback.NowPlaying
import kotlinx.coroutines.delay

private fun time(ms: Int) = "%d:%02d".format(Locale.US, ms / 60000, ms / 1000 % 60)

/** Pause, stop and move around in the clip that is playing. */
@Composable
fun PlayBar(now: NowPlaying, modifier: Modifier = Modifier) {
    var position by remember(now.clip) { mutableIntStateOf(0) }
    var dragged by remember(now.clip) { mutableStateOf<Float?>(null) }
    LaunchedEffect(now) {
        while (true) {
            position = ClipPlayer.positionMs
            delay(200)
        }
    }
    val colors = IconButtonDefaults.filledIconButtonColors(containerColor = Glow, contentColor = NightBar)

    Column(modifier.fillMaxWidth().background(NightBar, RoundedCornerShape(24.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(now.title, color = Cream, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val shown = dragged?.toInt() ?: position
                Text("\u2066${time(shown)} / ${time(now.durationMs)}\u2069", color = Cream, fontSize = 13.sp)
            }
            FilledIconButton(ClipPlayer::toggle, Modifier.size(48.dp), shape = CircleShape, colors = colors) {
                Icon(
                    painterResource(if (now.playing) R.drawable.ic_pause else R.drawable.ic_play),
                    contentDescription = words().getString(if (now.playing) R.string.pause else R.string.play)
                )
            }
            FilledIconButton(ClipPlayer::stop, Modifier.size(48.dp), shape = CircleShape, colors = colors) {
                Icon(painterResource(R.drawable.ic_stop), contentDescription = words().getString(R.string.stop))
            }
        }
        Slider(
            value = dragged ?: position.toFloat(),
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let {
                    ClipPlayer.seekTo(it.toInt())
                    position = it.toInt()
                }
                dragged = null
            },
            valueRange = 0f..now.durationMs.coerceAtLeast(1).toFloat(),
            colors = SliderDefaults.colors(thumbColor = Glow, activeTrackColor = Glow, inactiveTrackColor = Night)
        )
    }
}
