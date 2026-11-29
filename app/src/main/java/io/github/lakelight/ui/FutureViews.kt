package io.github.lakelight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.lakelight.future.Outlook
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val MILLIS_PER_DAY = 86_400_000L

fun targetLabel(targetDay: Long): String = if (targetDay == 0L) "No target date"
else "Target: " + LocalDate.ofEpochDay(targetDay).format(DateTimeFormatter.ofPattern("d MMMM yyyy"))

/**
 * A future goal and the road to it. Used for one goal's page and, across all goals, for the
 * big picture on the home screen. An empty [text] invites setting one.
 */
@Composable
fun FutureCard(
    heading: String,
    invitation: String,
    text: String,
    targetDay: Long,
    outlook: Outlook,
    detail: String,
    card: Color,
    ink: Color,
    accent: Color,
    edit: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().background(card, shape).border(3.dp, accent, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(heading, color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        if (text.isEmpty()) {
            Text(invitation, color = ink)
        } else {
            Text(text, color = ink, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(targetLabel(targetDay), color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { outlook.share },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = accent,
                trackColor = Color(0x1A000000),
                drawStopIndicator = {}
            )
            Text(detail, color = ink, fontSize = 13.sp)
            Text(outlook.message, color = ink, fontSize = 13.sp)
        }
        OutlinedButton(
            edit, Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ink)
        ) { Text(if (text.isEmpty()) "Set it" else "Edit", fontWeight = FontWeight.Bold) }
    }
}

/** Saving empty text removes the future goal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FutureDialog(
    title: String,
    label: String,
    initialText: String,
    initialDay: Long,
    dismiss: () -> Unit,
    save: (String, Long) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var day by remember { mutableLongStateOf(initialDay) }
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()

    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), label = { Text(label) }, minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                Text(targetLabel(day), fontWeight = FontWeight.Bold)
                OutlinedButton({ picking = true }) { Text(if (day == 0L) "Pick a target date" else "Change date") }
                if (day != 0L) TextButton({ day = 0L }) { Text("Remove date") }
                if (initialText.isNotEmpty()) Text("To remove it, clear the text and save.", fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton({ save(text.trim(), if (text.isBlank()) 0L else day) }, enabled = text.isNotBlank() || initialText.isNotEmpty()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } }
    )

    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (day == 0L) null else day * MILLIS_PER_DAY,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / MILLIS_PER_DAY >= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { day = it / MILLIS_PER_DAY }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}
