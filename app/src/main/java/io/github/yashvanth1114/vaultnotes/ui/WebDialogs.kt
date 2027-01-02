package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.yashvanth1114.vaultnotes.data.Prefs
import io.github.yashvanth1114.vaultnotes.data.Sections
import io.github.yashvanth1114.vaultnotes.data.WebSites
import io.github.yashvanth1114.vaultnotes.system.WebOpen

/** "Brave, private window" */
@Composable
fun browserLabel(prefs: Prefs): String {
    val ctx = LocalContext.current
    val id = prefs.browser ?: return "The phone's default browser"
    val name = remember(id) {
        runCatching { ctx.packageManager.let { it.getApplicationLabel(it.getApplicationInfo(id, 0)).toString() } }.getOrNull()
    } ?: return "The chosen browser isn't installed any more"
    return if (prefs.privateTabs) "$name, private window" else name
}

private const val BRAVE_SWITCH = "This needs a switch in Brave to be on: Settings → Brave Shields & privacy → " +
    "“Open external links in Brave”. While it is off, Brave opens every link in a normal window."

/** The browser opened a private page in a normal window: says why, and opens it again only when asked. */
@Composable
fun NotPrivateDialog(vm: AppViewModel, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val prefs by vm.prefs.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Not opened privately") },
        text = {
            Text(
                "The browser opened the last private page in a normal window, so it may be in its history.\n\n" +
                    if (WebOpen.isBrave(prefs.browser)) BRAVE_SWITCH + "\n\nTurn it on first, then try again."
                    else "Look in the browser's settings for links from other apps, or choose another browser in Settings → Web links.",
            )
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("Try again") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Chooses the browser for web links, and whether they open in a private window. */
@Composable
fun BrowserDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val prefs by vm.prefs.collectAsState()
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val all = remember { WebOpen.browsers(ctx) }
    val chosen = all.firstOrNull { it.id == prefs.browser }

    @Composable
    fun choice(selected: Boolean, name: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
            icon()
            Spacer(Modifier.width(12.dp))
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open web links with") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                choice(prefs.browser == null, "Phone's default", { Icon(Icons.Outlined.Language, null, Modifier.size(28.dp), tint = scheme.onSurfaceVariant) }) {
                    vm.updatePrefs { it.copy(browser = null, privateTabs = false) }
                }
                all.forEach { b ->
                    choice(
                        prefs.browser == b.id, b.name,
                        {
                            val icon = remember(b.id) { b.icon?.let { d -> runCatching { d.toBitmap(96, 96).asImageBitmap() }.getOrNull() } }
                            if (icon != null) Image(icon, null, Modifier.size(28.dp)) else Icon(Icons.Outlined.Language, null, Modifier.size(28.dp))
                        },
                    ) { vm.updatePrefs { it.copy(browser = b.id, privateTabs = it.privateTabs && b.private != WebOpen.Private.NO) } }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                val can = chosen != null && chosen.private != WebOpen.Private.NO
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(prefs.privateTabs && can, enabled = can, role = Role.Switch) { on -> vm.updatePrefs { it.copy(privateTabs = on) } }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Private window", color = if (can) scheme.onSurface else scheme.onSurfaceVariant)
                        Text(
                            when (chosen?.private) {
                                null -> "Choose a browser first."
                                WebOpen.Private.TAB -> "Pages open in a private tab."
                                WebOpen.Private.ONE_TIME_PAGE ->
                                    "Pages open in a one-time private window over your note. Nothing stays in the history, " +
                                        "and you aren't signed in. Back closes it." +
                                        if (WebOpen.isBrave(chosen.id)) "\n\n" + BRAVE_SWITCH else ""
                                WebOpen.Private.NO -> "${chosen.name} doesn't let other apps open private pages."
                            },
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(prefs.privateTabs && can, onCheckedChange = null, enabled = can)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** The line that says where pages open, with a button to change it. */
@Composable
private fun BrowserLine(vm: AppViewModel) {
    val prefs by vm.prefs.collectAsState()
    var choose by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Opens in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(browserLabel(prefs), style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(onClick = { choose = true }) { Text("Change") }
    }
    if (choose) BrowserDialog(vm) { choose = false }
}

private val quick = listOf("Wikipedia" to "en.wikipedia.org", "Google" to "google.com", "YouTube" to "youtube.com")

/** What the names of a note open: their part of another note, a web page, or both. [names] = the names found in it. */
@Composable
fun SiteDialog(vm: AppViewModel, site: String?, sections: Boolean, names: List<String>, onSave: (String?, Boolean) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var typed by remember { mutableStateOf(site.orEmpty()) }
    var parts by remember { mutableStateOf(sections) }
    var known by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { known = vm.sectionsOfOtherNotes().let { i -> names.count { i.find(it).isNotEmpty() } } }
    val learned = remember(typed, names) { WebSites.learn(typed, names) }
    val example = names.firstOrNull() ?: "Virat Kohli"
    val page = learned?.let { WebSites.page(it, example) }
    AlertDialog(
        onDismissRequest = onDismiss,
        // Ends above the keyboard, so its buttons can be reached.
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text("What names open") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "For the names and codes in this note's lists, and names like Virat-Kohli/ Jasprit-Bumrah.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(parts, role = Role.Switch) { parts = it }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Their part in my notes")
                        Text(
                            "The note with that title, or the part of a note that starts with the name after a line like ______." +
                                when (known) { null -> ""; 0 -> " None found yet."; else -> " Found for $known of ${names.size}." },
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(parts, onCheckedChange = null)
                }
                HorizontalDivider()
                OutlinedTextField(
                    typed, { typed = it.replace("\n", "") },
                    singleLine = true,
                    label = { Text("Web page (optional)") },
                    placeholder = { Text("en.wikipedia.org") },
                    isError = typed.isNotBlank() && learned == null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (learned != null || typed.isBlank()) onSave(learned, parts) }),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    quick.forEach { (name, address) -> SuggestionChip(onClick = { typed = address }, label = { Text(name) }) }
                }
                if (page != null) {
                    Text("“$example” opens", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    Text(page.address, style = MaterialTheme.typography.bodySmall, color = scheme.primary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (!page.direct) Text(
                        "I don't know this site's pages, so names open a web search inside it. If the address of a page has " +
                            "only the name in it, paste the address of one name from this note here: the others then open the same way.",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    when (names.size) {
                        0 -> "No names found in this note yet. You can also select a word and link it yourself."
                        1 -> "1 name or code found in this note."
                        else -> "${names.size} names and codes found in this note."
                    },
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                if (typed.isNotBlank()) BrowserLine(vm)
            }
        },
        // An empty address and the switch off: names open nothing.
        confirmButton = { TextButton(onClick = { onSave(learned, parts) }, enabled = learned != null || typed.isBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Several notes are about [name]: which one to open. */
@Composable
fun ChooseNoteDialog(name: String, notes: List<Sections.Target>, onPick: (Sections.Target) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open “$name” in", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                notes.forEach { t ->
                    Text(
                        t.note, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(t) }.padding(vertical = 14.dp),
                    )
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Links [word] to a web page: an address, or a name to look up on the note's [site]. */
@Composable
fun WebLinkDialog(vm: AppViewModel, word: String, now: String, site: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var typed by remember { mutableStateOf(now) }
    val page = typed.trim().takeIf { it.isNotEmpty() }?.let { WebSites.open(it, site) }
    AlertDialog(
        onDismissRequest = onDismiss,
        // Ends above the keyboard, so its buttons can be reached.
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text("Link “$word” to a web page", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    typed, { typed = it.replace("\n", "") },
                    singleLine = true,
                    label = { Text(if (site == null) "Web address" else "Web address or full name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = if (site == null) KeyboardType.Uri else KeyboardType.Text, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (page != null) onSave(typed.trim()) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        page != null -> page.address
                        site == null -> "For example en.wikipedia.org/wiki/Virat_Kohli"
                        else -> "A full name opens on ${WebSites.host(site)}, for example Virat Kohli"
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (page != null) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                )
                BrowserLine(vm)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(typed.trim()) }, enabled = page != null) { Text("Link") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
