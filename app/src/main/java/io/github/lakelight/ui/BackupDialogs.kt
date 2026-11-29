package io.github.lakelight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.window.DialogProperties
import io.github.lakelight.backup.BackupCrypto
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.lakelight.backup.BackupData
import java.text.DateFormat
import java.util.Date

@Composable
fun BackupDialog(
    status: String?,
    busy: Boolean,
    export: () -> Unit,
    import: () -> Unit,
    forgetFingerprint: (() -> Unit)?,
    dismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Backup") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("One file with your goals, milestones, notes, practice days, voice clips and settings.")
                Text("The file is encrypted with a password you choose.")
                Button(export, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text("Export backup") }
                OutlinedButton(import, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text("Import backup") }
                forgetFingerprint?.let { forget -> TextButton(forget) { Text("Forget fingerprint unlock") } }
                if (busy) Text("Working…")
                status?.let { Text(it, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = { TextButton(dismiss) { Text("Close") } }
    )
}

/** Asks for a password: twice when creating a backup, once when opening one. */
@Composable
fun PasswordDialog(
    creating: Boolean,
    error: String?,
    busy: Boolean,
    /** Opens the fingerprint prompt, or null when no password is remembered. */
    useFingerprint: (() -> Unit)?,
    /** Whether to offer remembering the password behind a fingerprint. */
    canRemember: Boolean,
    confirm: (CharArray, Boolean) -> Unit,
    cancel: () -> Unit
) {
    var rememberIt by remember { mutableStateOf(false) }
    // Deliberately not saveable: the password is never written anywhere.
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val ready = !busy && if (creating) {
        password.length >= BackupCrypto.MIN_PASSWORD && password == again
    } else password.isNotEmpty()
    val hidden = if (show) VisualTransformation.None else PasswordVisualTransformation()
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)

    AlertDialog(
        onDismissRequest = cancel,
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(if (creating) "Protect this backup" else "Enter the backup password") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                useFingerprint?.let {
                    Button(it, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text("Use fingerprint") }
                    Text(if (creating) "Or choose a different password:" else "Or type the password:")
                }
                if (creating) {
                    Text("There is no way to recover a forgotten password.", color = Ember)
                }
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (creating) "Password (at least ${BackupCrypto.MIN_PASSWORD})" else "Password") },
                    visualTransformation = hidden, keyboardOptions = keyboard
                )
                if (creating) {
                    OutlinedTextField(
                        again, { again = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Repeat password") },
                        visualTransformation = hidden, keyboardOptions = keyboard,
                        isError = again.isNotEmpty() && again != password
                    )
                }
                TextButton({ show = !show }) { Text(if (show) "Hide password" else "Show password") }
                if (canRemember) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(rememberIt, { rememberIt = it })
                        Text("Unlock with fingerprint next time")
                    }
                    Text("Keep the password somewhere too: a new phone will need it.", fontSize = 13.sp)
                }
                if (busy) Text("Working…")
                error?.let { Text(it, color = Ember, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = {
            TextButton({ confirm(password.toCharArray(), rememberIt) }, enabled = ready) { Text(if (creating) "Continue" else "Open") }
        },
        dismissButton = { TextButton(cancel) { Text("Cancel") } }
    )
}

private fun count(number: Int, word: String) = "$number $word${if (number == 1) "" else "s"}"

/** Shows what is in the chosen file before anything changes. */
@Composable
fun ImportDialog(data: BackupData, busy: Boolean, merge: () -> Unit, replace: () -> Unit, cancel: () -> Unit) {
    var confirmReplace by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text("Import backup") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Made ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(data.createdAt))}")
                Text(
                    "${count(data.goals.size, "goal")}, ${count(data.milestones.size, "milestone")}, " +
                        "${count(data.notes.size, "note")}, ${count(data.clipNames.size, "voice clip")}",
                    fontWeight = FontWeight.Bold
                )
                Text("Merge adds what this phone is missing and changes nothing already here.")
                Button(merge, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text("Merge") }
                Text("Replace deletes everything on this phone and puts the backup in its place.")
                OutlinedButton(
                    { if (confirmReplace) replace() else confirmReplace = true },
                    Modifier.fillMaxWidth(), enabled = !busy
                ) { Text(if (confirmReplace) "Tap again to delete and replace" else "Replace", color = Ember) }
            }
        },
        confirmButton = { TextButton(cancel, enabled = !busy) { Text("Cancel") } }
    )
}
