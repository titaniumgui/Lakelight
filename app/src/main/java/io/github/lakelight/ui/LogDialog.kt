package io.github.lakelight.ui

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

fun dayLabel(epochDay: Long, today: LocalDate = LocalDate.now()): String = when (epochDay) {
    today.toEpochDay() -> "Today"
    today.toEpochDay() - 1 -> "Yesterday"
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

    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(if (delete == null) "Log progress" else "Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    activity, { activity = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("What did you do? e.g. Speaking") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                if (pastActivities.isNotEmpty()) Chips(pastActivities, activity) { activity = it }
                OutlinedTextField(
                    amount, { amount = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("How much? (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Chips((commonUnits + pastUnits + unit).filter { it.isNotBlank() }.distinct(), unit) { unit = it }
                OutlinedTextField(
                    unit, { unit = it.take(20) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Unit, or type your own") }
                )
                OutlinedTextField(
                    note, { note = it }, Modifier.fillMaxWidth(),
                    label = { Text("Note, e.g. with a native speaker") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                start.audioFile?.let { clip -> play?.let { TextButton({ it(clip) }) { Text("▶ Play voice clip") } } }
                Text("When: ${dayLabel(day)}", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(day == today, { day = today }, { Text("Today") })
                    FilterChip(day == today - 1, { day = today - 1 }, { Text("Yesterday") })
                    FilterChip(day < today - 1, { picking = true }, { Text("Other day") })
                }
                if (delete != null) {
                    TextButton({ if (confirmDelete) delete() else confirmDelete = true }) {
                        Text(if (confirmDelete) "Tap again to delete" else "Delete entry", color = Ember)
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
            ) { Text("Save") }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } }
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
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}

@Composable
private fun Chips(options: List<String>, selected: String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { pick(it) }, { Text(it) }) }
    }
