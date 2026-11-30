package io.github.lakelight.ui

import io.github.lakelight.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import io.github.lakelight.sound.Ambience
import io.github.lakelight.sound.SILENT

/** Picks a background sound. The empty choice means "the usual one", named by [usual]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundChoice(selected: String, usual: String, withHome: Boolean = true, pick: (String) -> Unit) {
    val res = words()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected.isEmpty(), { pick("") }, { Text(usual) })
        Ambience.entries.filter { withHome || it != Ambience.HOME }.forEach { FilterChip(selected == it.name, { pick(it.name) }, { Text(res.soundName(it)) }) }
        FilterChip(selected == SILENT, { pick(SILENT) }, { Text(res.getString(R.string.silent)) })
    }
}
