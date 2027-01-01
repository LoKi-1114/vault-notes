package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.TextWipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Finds one exact text in all normal (or all private) notes and deletes it where it is ticked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WipeScreen(vm: AppViewModel, vault: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val s = vm.wipe
    var typed by remember { mutableStateOf("") }
    var sameCase by remember { mutableStateOf(true) }
    var found by remember { mutableStateOf<List<Pair<Note, List<TextWipe.Hit>>>>(emptyList()) }
    /** The text [found] is for. */
    var foundFor by remember { mutableStateOf("") }
    var off by remember { mutableStateOf(emptySet<Pair<Long, TextWipe.Hit>>()) } // not ticked
    var confirm by remember { mutableStateOf(false) }
    val text = typed.trim()
    val notes = s?.notes

    LaunchedEffect(text, sameCase, notes) {
        if (text.length < 2 || notes == null) { found = emptyList(); foundFor = ""; return@LaunchedEffect }
        delay(150)
        val f = withContext(Dispatchers.Default) { notes.map { it to TextWipe.find(it, text, sameCase) }.filter { it.second.isNotEmpty() } }
        off = emptySet()
        found = f
        foundFor = text
    }
    val ready = foundFor == text && text.isNotEmpty()
    val picked = if (!ready) emptyList() else found.map { (n, h) -> n to h.filter { (n.id to it) !in off } }.filter { it.second.isNotEmpty() }
    val count = picked.sumOf { it.second.size }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text(if (vault) "Delete text in private notes" else "Delete text in all notes", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                s?.done?.let { d ->
                    Surface(color = scheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.text, Modifier.weight(1f).padding(vertical = 12.dp), color = scheme.onSecondaryContainer, style = MaterialTheme.typography.bodyMedium)
                            if (d.before.isNotEmpty()) TextButton(onClick = { vm.undoWipe() }, enabled = !s.working) { Text("Undo") }
                        }
                    }
                }
                Button(
                    onClick = { confirm = true }, enabled = count > 0 && s?.working == false,
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (count == 0) "Delete" else "Delete in ${places(count)}") }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    OutlinedTextField(
                        typed, { typed = it.replace("\n", " ") },
                        singleLine = true,
                        label = { Text("Text to delete") },
                        placeholder = { Text("International Cricketer") },
                        trailingIcon = if (typed.isEmpty()) null else ({ IconButton(onClick = { typed = "" }) { Icon(Icons.Outlined.Close, "Clear") } }),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        Modifier.fillMaxWidth().toggleable(sameCase, role = Role.Switch) { sameCase = it }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Same capital letters only", Modifier.weight(1f))
                        Switch(sameCase, onCheckedChange = null)
                    }
                    if (s != null && s.lockedLeft > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (s.lockedLeft == 1) "1 locked note isn't searched." else "${s.lockedLeft} locked notes aren't searched.",
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { vm.wipeLockedToo() }) { Text("Include") }
                    }
                    Text(
                        when {
                            text.length < 2 -> "Only this exact text is deleted, the rest of the note stays. You see every place before anything goes."
                            !ready -> "Searching…"
                            found.isEmpty() -> "“$text” isn't in any note."
                            else -> "Found in ${places(found.sumOf { it.second.size })}, ${notesCount(found.size)}. Untick what should stay."
                        },
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            if (ready) found.forEach { (n, hits) ->
                item(key = "n${n.id}") {
                    val all = hits.none { (n.id to it) in off }
                    CheckLine(all, { on -> hits.map { n.id to it }.let { off = if (on) off - it.toSet() else off + it } }) {
                        Text(
                            n.title.trim().ifEmpty { "Untitled note" } + " (${hits.size})",
                            style = MaterialTheme.typography.titleSmall, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                items(hits, key = { "${n.id}:${it.block}:${it.start}" }) { h ->
                    val (line, at) = TextWipe.snippet(n, h)
                    CheckLine((n.id to h) !in off, { on -> (n.id to h).let { off = if (on) off - it else off + it } }, Modifier.padding(start = 24.dp)) {
                        Text(
                            buildAnnotatedString {
                                if (h.block == TextWipe.TITLE) append("Title: ")
                                val lead = length
                                append(line)
                                addStyle(SpanStyle(background = scheme.errorContainer, color = scheme.onErrorContainer, fontWeight = FontWeight.Medium), lead + at.first, lead + at.last + 1)
                            },
                            style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete “$text”?", maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = { Text("It goes from ${places(count)} in ${notesCount(picked.size)}. You can undo this until you leave this screen.") },
        confirmButton = {
            TextButton(onClick = { confirm = false; vm.wipeText(picked) }) { Text("Delete", color = scheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

internal fun places(n: Int) = if (n == 1) "1 place" else "$n places"
internal fun notesCount(n: Int) = if (n == 1) "1 note" else "$n notes"

@Composable
private fun CheckLine(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        content()
    }
}
