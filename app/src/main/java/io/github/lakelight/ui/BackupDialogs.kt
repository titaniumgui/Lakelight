package io.github.lakelight.ui

import io.github.lakelight.R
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
    val res = words()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(res.getString(R.string.backup)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(res.getString(R.string.backup_what))
                Text(res.getString(R.string.backup_encrypted))
                Button(export, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text(res.getString(R.string.export_backup)) }
                OutlinedButton(import, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text(res.getString(R.string.import_backup)) }
                forgetFingerprint?.let { forget -> TextButton(forget) { Text(res.getString(R.string.forget_fingerprint)) } }
                if (busy) Text(res.getString(R.string.working))
                status?.let { Text(it, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = { TextButton(dismiss) { Text(res.getString(R.string.close)) } }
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
    val res = words()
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
        title = { Text(res.getString(if (creating) R.string.protect_backup else R.string.enter_password)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                useFingerprint?.let {
                    Button(it, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text(res.getString(R.string.use_fingerprint)) }
                    Text(res.getString(if (creating) R.string.or_different else R.string.or_type))
                }
                if (creating) {
                    Text(res.getString(R.string.no_recovery), color = Ember)
                }
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (creating) res.getString(R.string.password_min, BackupCrypto.MIN_PASSWORD.toString()) else res.getString(R.string.password)) },
                    visualTransformation = hidden, keyboardOptions = keyboard
                )
                if (creating) {
                    OutlinedTextField(
                        again, { again = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(res.getString(R.string.repeat_password)) },
                        visualTransformation = hidden, keyboardOptions = keyboard,
                        isError = again.isNotEmpty() && again != password
                    )
                }
                TextButton({ show = !show }) { Text(res.getString(if (show) R.string.hide_password else R.string.show_password)) }
                if (canRemember) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(rememberIt, { rememberIt = it })
                        Text(res.getString(R.string.remember_fingerprint))
                    }
                    Text(res.getString(R.string.keep_password), fontSize = 13.sp)
                }
                if (busy) Text(res.getString(R.string.working))
                error?.let { Text(it, color = Ember, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = {
            TextButton({ confirm(password.toCharArray(), rememberIt) }, enabled = ready) { Text(res.getString(if (creating) R.string.continue_ else R.string.open)) }
        },
        dismissButton = { TextButton(cancel) { Text(res.getString(R.string.cancel)) } }
    )
}


/** Shows what is in the chosen file before anything changes. */
@Composable
fun ImportDialog(data: BackupData, busy: Boolean, merge: () -> Unit, replace: () -> Unit, cancel: () -> Unit) {
    val res = words()
    var confirmReplace by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(res.getString(R.string.import_backup)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(res.getString(R.string.made_on, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(data.createdAt))))
                Text(
                    res.getString(
                        R.string.backup_summary, data.goals.size.toString(), data.milestones.size.toString(),
                        data.notes.size.toString(), data.clipNames.size.toString()
                    ),
                    fontWeight = FontWeight.Bold
                )
                Text(res.getString(R.string.merge_explain))
                Button(merge, Modifier.fillMaxWidth().height(50.dp), enabled = !busy) { Text(res.getString(R.string.merge)) }
                Text(res.getString(R.string.replace_explain))
                OutlinedButton(
                    { if (confirmReplace) replace() else confirmReplace = true },
                    Modifier.fillMaxWidth(), enabled = !busy
                ) { Text(res.getString(if (confirmReplace) R.string.replace_confirm else R.string.replace), color = Ember) }
            }
        },
        confirmButton = { TextButton(cancel, enabled = !busy) { Text(res.getString(R.string.cancel)) } }
    )
}
