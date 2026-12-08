package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.security.Space

const val MIN_PASSWORD = 8

@Composable
private fun PasswordField(value: String, label: String, onChange: (String) -> Unit, error: String? = null) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { onChange(it.replace("\n", "")) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (visible) "Hide" else "Show")
            }
        },
    )
}

/**
 * Ask for a new password twice ([confirmTwice]) or an existing one once.
 * [old] = also ask for the current password (changing it): onDone(old, new).
 */
@Composable
fun PasswordDialog(
    title: String,
    message: String,
    confirm: String,
    confirmTwice: Boolean,
    askOld: Boolean = false,
    error: String? = null,
    onTyped: () -> Unit = {},
    onDone: (old: String, password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var old by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val tooShort = confirmTwice && pw.isNotEmpty() && pw.length < MIN_PASSWORD
    val mismatch = confirmTwice && again.isNotEmpty() && again != pw
    val ok = pw.isNotEmpty() && (!confirmTwice || (pw.length >= MIN_PASSWORD && pw == again)) && (!askOld || old.isNotEmpty())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                if (askOld) PasswordField(old, "Current password", { old = it })
                PasswordField(pw, if (askOld) "New password" else "Password", { pw = it; onTyped() },
                    if (tooShort) "At least $MIN_PASSWORD characters" else error)
                if (confirmTwice) PasswordField(again, "Type it again", { again = it }, if (mismatch) "Doesn't match" else null)
            }
        },
        confirmButton = { TextButton(onClick = { onDone(old, pw) }, enabled = ok) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A key was erased (screen lock removed) but can be recovered. */
@Composable
fun RecoverDialog(
    space: Space,
    error: String?,
    onRecover: (String) -> Unit,
    onTyped: () -> Unit,
    onForgot: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock your ${space.label} again") },
        text = {
            Column {
                Text(
                    "Android erased the key for your ${space.label} (this happens when the screen lock is turned off; changing it to a new PIN, pattern or password is fine). " +
                        "Your notes are still here. Enter your recovery password to get them back; " +
                        "they will then open with your current screen lock.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                PasswordField(pw, "Recovery password", { pw = it; onTyped() })
                // Shown in the dialog: a snackbar would sit behind it, dimmed.
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onRecover(pw) }, enabled = pw.isNotEmpty()) { Text("Recover") } },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = onForgot) { Text("Forgot it", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        },
    )
}

/** Suggest a recovery password after the first protected note. */
@Composable
fun SuggestRecoveryDialog(onSet: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Never lose your protected notes") },
        text = {
            Text(
                "Private and locked notes are opened with your phone's screen lock. Changing it is fine, but if it is ever turned off, " +
                    "Android erases the keys.\n\nSet a recovery password now: with it you can always get your notes back. " +
                    "Write it down somewhere safe; nobody (not even this app) can reset it.",
            )
        },
        confirmButton = { TextButton(onClick = onSet) { Text("Set recovery password") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Later") } },
    )
}
