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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.security.Space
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
                    Screen.Editor -> EditorScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                }
            }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 8.dp),
            )
        }

        vm.keyLost?.let { space ->
            val what = if (space == Space.PRIVATE) "private notes" else "locked notes"
            AlertDialog(
                onDismissRequest = { vm.keyLost = null },
                title = { Text("Can't open $what") },
                text = {
                    Text(
                        "Android erased the key that protects your $what (this happens when the phone's screen lock " +
                            "is removed). They can't be decrypted any more, by anyone.\n\n" +
                            "Erase them so you can start using $what again?",
                    )
                },
                confirmButton = {
                    TextButton(onClick = { vm.resetSpace(space) }) { Text("Erase", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { vm.keyLost = null }) { Text("Not now") } },
            )
        }
    }
}
