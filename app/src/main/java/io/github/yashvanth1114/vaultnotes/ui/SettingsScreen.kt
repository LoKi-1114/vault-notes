package io.github.yashvanth1114.vaultnotes.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Wallpaper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.yashvanth1114.vaultnotes.share.BackupFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.Palette
import io.github.yashvanth1114.vaultnotes.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val prefs by vm.prefs.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var recoveryDialog by remember { mutableStateOf(0) } // 1 set, 2 change
    var browserDialog by remember { mutableStateOf(false) }
    if (browserDialog) BrowserDialog(vm) { browserDialog = false }
    var backupUri by remember { mutableStateOf<Uri?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { backupUri = it }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importFiles(it) }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Settings") },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Section("Theme")
            ThemeMode.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.updatePrefs { it.copy(theme = m) } }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(prefs.theme == m, onClick = { vm.updatePrefs { it.copy(theme = m) } })
                    Text(m.label)
                }
            }

            Section("Accent colour")
            FlowRow(
                Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Palette.entries.forEach { p ->
                    if (p == Palette.WALLPAPER && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@forEach
                    val selected = prefs.palette == p
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(60.dp)) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (p == Palette.WALLPAPER) Brush.sweepGradient(
                                        listOf(Color(0xFFE57373), Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFBA68C8), Color(0xFFE57373)),
                                    ) else Brush.linearGradient(listOf(Color(p.seed), Color(p.seed))),
                                )
                                .border(if (selected) 3.dp else 0.dp, if (selected) scheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { vm.updatePrefs { it.copy(palette = p) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                selected -> Icon(Icons.Outlined.Check, null, tint = Color.White)
                                p == Palette.WALLPAPER -> Icon(Icons.Outlined.Wallpaper, null, tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(p.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            Section("Layout")
            Row(
                Modifier.fillMaxWidth().clickable { vm.updatePrefs { it.copy(grid = !it.grid) } }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Grid view")
                    Text("Two columns of cards. Off: one note per row.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Switch(prefs.grid, onCheckedChange = { g -> vm.updatePrefs { it.copy(grid = g) } })
            }

            Section("Web links")
            Row(
                Modifier.fillMaxWidth().clickable { browserDialog = true }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Open web links with")
                    Text(browserLabel(prefs), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }

            Section("Never lose your notes")
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Recovery password")
                    Text(
                        if (vm.recoverySet) "Set. If your screen lock is removed, it gets your private and locked notes back."
                        else "Not set. Without it, removing your screen lock makes private and locked notes unreadable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (vm.recoverySet) scheme.onSurfaceVariant else scheme.error,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (vm.recoverySet) TextButton(onClick = { recoveryDialog = 2 }) { Text("Change") }
                else Button(onClick = { recoveryDialog = 1 }) { Text("Set") }
            }
            if (vm.recoverySet) TextButton(onClick = { recoveryDialog = 1 }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Forgot it? Set a new one (needs your fingerprint)")
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Backup file")
                    Text(
                        "All notes, private and locked ones and pictures included, in one file protected by a password. " +
                            "Save it to Google Drive or a computer: it also protects you if the phone is lost or reset.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    vm.externalActivity()
                    val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    createBackup.launch("Vault Notes backup $date.${BackupFile.EXTENSION}")
                }) { Text("Back up now") }
                OutlinedButton(onClick = { vm.externalActivity(); openBackup.launch(arrayOf("*/*")) }) { Text("Restore") }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Import from another notes app")
                    Text(
                        "In the other app, share a note (as text, .txt or picture) and pick Vault Notes. " +
                            "Or pick saved .txt files or pictures here: each becomes a note. Emoji are kept.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = { vm.externalActivity(); importFiles.launch(arrayOf("text/*", "image/*", "application/octet-stream")) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) { Text("Import files") }

            Section("Formatting check")
            Text(
                "Share or paste a note with bold / underline / highlight into Vault Notes, then come back here: this shows " +
                    "what the other app sent (only the kind of formatting, never the words). If it says “plain”, that app " +
                    "doesn't send formatting at all.",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            val report = vm.formatReport
            if (report == null) Text(
                "Nothing shared or pasted yet.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) else {
                androidx.compose.material3.Surface(
                    color = scheme.surfaceVariant, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(report, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
                OutlinedButton(
                    onClick = {
                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Formatting check", report))
                        if (Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { Text("Copy report") }
            }

            Section("Privacy")
            Row(
                Modifier.fillMaxWidth().clickable { vm.setHideLockedTitles(!prefs.hideLockedTitles) }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Hide titles of locked notes")
                    Text("Locked notes show as “Locked note”; their titles are encrypted too.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Switch(prefs.hideLockedTitles, onCheckedChange = { vm.setHideLockedTitles(it) })
            }
            Text(
                "Lock private notes and locked notes after leaving the app",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            listOf(0 to "Immediately", 30 to "After 30 seconds", 60 to "After 1 minute", 300 to "After 5 minutes").forEach { (s, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.updatePrefs { it.copy(autoLockSeconds = s) } }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(prefs.autoLockSeconds == s, onClick = { vm.updatePrefs { it.copy(autoLockSeconds = s) } })
                    Text(label)
                }
            }
            Info(
                "How your notes are protected",
                "• Normal notes and private notes are stored in two separate databases inside the app's private storage. " +
                    "File managers and other apps can't see them, and they are left out of phone backups.\n" +
                    "• Private notes (and their pictures) are encrypted with AES-256. The key is kept in your phone's secure hardware and only " +
                    "released after your fingerprint or screen lock. Leaving private notes locks them again.\n" +
                    "• A locked note's content and pictures are encrypted the same way, with their own key.\n" +
                    "• Screenshots and the recent-apps preview are blocked while private or locked notes are open.",
            )
            Info(
                "If you change or remove your screen lock",
                "Changing your PIN, pattern or password, or adding fingerprints, changes nothing. " +
                    "Removing the screen lock makes Android erase the keys: then the app asks for your recovery password, " +
                    "and your notes open again with your new screen lock. Keep a backup file too, for a lost or reset phone.",
                warning = !vm.recoverySet,
            )

            Section("About")
            Text(
                "Vault Notes " + (runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
    when (recoveryDialog) {
        1 -> RecoveryPasswordDialog(vm, onDismiss = { recoveryDialog = 0 })
        2 -> PasswordDialog(
            "Change recovery password", "Enter the current recovery password and a new one.", "Change",
            confirmTwice = true, askOld = true,
            onDone = { old, new -> recoveryDialog = 0; vm.changeRecovery(old, new) },
            onDismiss = { recoveryDialog = 0 },
        )
    }
    backupUri?.let { uri ->
        PasswordDialog(
            "Backup password",
            "The backup file is encrypted with this password. You need it to restore. It can be your recovery password.",
            "Back up", confirmTwice = true,
            onDone = { _, pw -> backupUri = null; vm.exportBackup(uri, pw) },
            onDismiss = { backupUri = null },
        )
    }
    restoreUri?.let { uri ->
        PasswordDialog(
            "Restore backup", "Enter the password of this backup file. Notes that are already here are skipped.",
            "Restore", confirmTwice = false,
            error = vm.restoreError,
            onTyped = { vm.restoreError = null },
            // Stays open on a wrong password so it can be typed again.
            onDone = { _, pw -> vm.importBackup(uri, pw) { restoreUri = null } },
            onDismiss = { restoreUri = null; vm.restoreError = null },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun Info(title: String, text: String, warning: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (warning) scheme.errorContainer else scheme.surfaceContainerHigh)
            .padding(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = if (warning) scheme.onErrorContainer else scheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (warning) scheme.onErrorContainer else scheme.onSurfaceVariant)
    }
}
