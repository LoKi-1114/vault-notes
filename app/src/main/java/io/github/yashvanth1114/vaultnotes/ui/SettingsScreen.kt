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

            Section("Privacy")
            Text(
                "Lock private notes and locked notes after leaving the app",
                modifier = Modifier.padding(horizontal = 20.dp),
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
                    "• Private notes are encrypted (AES-256). The key is kept in your phone's secure hardware and only " +
                    "released after your fingerprint or screen lock. Leaving private notes locks them again.\n" +
                    "• A locked note's content is encrypted the same way, with its own key. Its title stays visible in the list.\n" +
                    "• Screenshots and the recent-apps preview are blocked while private or locked notes are open.",
            )
            Info(
                "Important",
                "If you remove your phone's screen lock (PIN, pattern or password), Android erases the keys, and private " +
                    "and locked notes can no longer be opened. Adding or removing fingerprints is fine. " +
                    "Before resetting or changing phones, move notes out of private notes or share them as files.",
                warning = true,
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
