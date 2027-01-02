package io.github.yashvanth1114.vaultnotes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.ui.theme.VaultTheme

@Composable
fun AppRoot(vm: AppViewModel) {
    val prefs by vm.prefs.collectAsState()
    VaultTheme(prefs.theme, prefs.palette) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) {
            vm.messages.collect { m ->
                val r = snackbar.showSnackbar(m.text, m.action, withDismissAction = false, duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) m.onAction?.invoke()
            }
        }
        BackHandler(enabled = vm.stack.size > 1) { vm.back() }

        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = vm.stack.last(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen",
            ) { screen ->
                when (screen) {
                    Screen.Home -> NotesScreen(vm, vault = false)
                    Screen.Vault -> NotesScreen(vm, vault = true)
                    is Screen.Trash -> TrashScreen(vm, screen.vault)
                    is Screen.Wipe -> WipeScreen(vm, screen.vault)
                    Screen.Editor -> CapitalsInLists { EditorScreen(vm) }
                    Screen.Settings -> SettingsScreen(vm)
                }
            }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 8.dp),
            )
        }

        vm.keyLost?.let { space ->
            AlertDialog(
                onDismissRequest = { vm.keyLost = null },
                title = { Text("Can't open your ${space.label}") },
                text = {
                    Text(
                        "Android erased the key that protects your ${space.label} (this happens when the phone's screen lock " +
                            "is removed), and they can't be opened without the recovery password. Without it they can't be decrypted any more, by anyone.\n\n" +
                            "If you have a backup file, you can restore them from it (Settings → Restore). " +
                            "Erase the unreadable ones so you can use ${space.label} again?",
                    )
                },
                confirmButton = {
                    TextButton(onClick = { vm.resetSpace(space) }) { Text("Erase", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { vm.keyLost = null }) { Text("Not now") } },
            )
        }
        vm.recoveryFor?.let { space ->
            RecoverDialog(
                space,
                error = vm.recoverError,
                onRecover = { vm.recover(space, it) },
                onTyped = { vm.recoverError = null },
                onForgot = { vm.recoveryFor = null; vm.keyLost = space },
                onDismiss = { vm.recoveryFor = null; vm.recoverError = null },
            )
        }
        var settingRecovery by remember { mutableStateOf(false) }
        if (vm.suggestRecovery && !settingRecovery) {
            SuggestRecoveryDialog(onSet = { settingRecovery = true }, onDismiss = { vm.suggestRecovery = false })
        }
        if (settingRecovery) RecoveryPasswordDialog(vm, onDismiss = { settingRecovery = false; vm.suggestRecovery = false })
        vm.busy?.let { BusyDialog(it) }
    }
}

@Composable
fun RecoveryPasswordDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    PasswordDialog(
        title = "Recovery password",
        message = "Used only if your screen lock is ever removed and Android erases the keys of your private and locked notes. " +
            "Pick something long that you won't forget, and write it down. It can't be reset.",
        confirm = "Set",
        confirmTwice = true,
        onDone = { _, pw -> onDismiss(); vm.setupRecovery(pw) },
        onDismiss = onDismiss,
    )
}
