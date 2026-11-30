package io.github.lakelight.ui

import android.content.res.Resources
import io.github.lakelight.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.lakelight.data.LogEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val commonUnits = listOf("minutes", "pages", "words", "times")

fun Resources.dayLabel(epochDay: Long, today: LocalDate = LocalDate.now()): String = when (epochDay) {
    today.toEpochDay() -> getString(R.string.today)
    today.toEpochDay() - 1 -> getString(R.string.yesterday)
    else -> LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy"))
}

/**
 * Add or change one log entry. [start] holds the values to begin with, whether from an
 * existing entry, the spoken words, or nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogDialog(
    start: LogEntry,
    /** Activities and units already used in this goal, offered as shortcuts. */
    pastActivities: List<String>,
    pastUnits: List<String>,
    dismiss: () -> Unit,
    delete: (() -> Unit)?,
    play: ((String) -> Unit)?,
    save: (LogEntry) -> Unit
) {
    var activity by remember { mutableStateOf(start.activity) }
    var amount by remember { mutableStateOf(if (start.amount > 0) start.amount.toString() else "") }
    var unit by remember { mutableStateOf(start.unit) }
    var note by remember { mutableStateOf(start.note) }
    var day by remember { mutableLongStateOf(start.epochDay) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()
    val res = words()

    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(res.getString(if (delete == null) R.string.log_title else R.string.edit_entry)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    activity, { activity = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(res.getString(R.string.activity_label)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                if (pastActivities.isNotEmpty()) Chips(pastActivities, activity, { it }) { activity = it }
                OutlinedTextField(
                    amount, { amount = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(res.getString(R.string.amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Chips((commonUnits + pastUnits + unit).filter { it.isNotBlank() }.distinct(), unit, res::unitName) { unit = it }
                OutlinedTextField(
                    // A built-in unit is shown translated but stored under its one English name.
                    res.unitName(unit),
                    { typed -> unit = commonUnits.firstOrNull { res.unitName(it) == typed } ?: typed.take(20) },
                    Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(res.getString(R.string.unit_label)) }
                )
                OutlinedTextField(
                    note, { note = it }, Modifier.fillMaxWidth(),
                    label = { Text(res.getString(R.string.log_note_label)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                start.audioFile?.let { clip -> play?.let { TextButton({ it(clip) }) { Text(res.getString(R.string.play_clip)) } } }
                Text(res.getString(R.string.when_, res.dayLabel(day)), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(day == today, { day = today }, { Text(res.getString(R.string.today)) })
                    FilterChip(day == today - 1, { day = today - 1 }, { Text(res.getString(R.string.yesterday)) })
                    FilterChip(day < today - 1, { picking = true }, { Text(res.getString(R.string.other_day)) })
                }
                if (delete != null) {
                    TextButton({ if (confirmDelete) delete() else confirmDelete = true }) {
                        Text(res.getString(if (confirmDelete) R.string.tap_again_delete else R.string.delete_entry), color = Ember)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                {
                    val number = amount.toIntOrNull() ?: 0
                    save(
                        start.copy(
                            activity = activity.trim(), amount = number,
                            unit = unit.trim().lowercase().ifEmpty { "times" }, note = note.trim(), epochDay = day
                        )
                    )
                },
                enabled = activity.isNotBlank()
            ) { Text(res.getString(R.string.save)) }
        },
        dismissButton = { TextButton(dismiss) { Text(res.getString(R.string.cancel)) } }
    )

    if (picking) {
        val millisPerDay = 86_400_000L
        val state = rememberDatePickerState(
            initialSelectedDateMillis = day * millisPerDay,
            selectableDates = object : SelectableDates {
                // Progress cannot be logged for days that have not happened.
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / millisPerDay <= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { day = it / millisPerDay }
                    picking = false
                }) { Text(res.getString(R.string.ok)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(res.getString(R.string.cancel)) } }
        ) { DatePicker(state) }
    }
}

@Composable
private fun Chips(options: List<String>, selected: String, name: (String) -> String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { pick(it) }, { Text(name(it)) }) }
    }
