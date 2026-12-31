package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.NameLists
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import kotlinx.coroutines.delay

/**
 * Chooses the note [name] links to (with the notes search, starting with the name), then the place in it when the name
 * is there more than once. [onNone]: the name shall have no link.
 */
@Composable
fun LinkDialog(
    vm: AppViewModel, name: String,
    onPick: (NoteRef, Note) -> Unit, onNone: (() -> Unit)? = null, onDismiss: () -> Unit,
) {
    var query by remember(name) { mutableStateOf(name) }
    var found by remember(name) { mutableStateOf<List<LinkCandidate>?>(null) }
    var chosen by remember(name) { mutableStateOf<Pair<Note, List<NoteLinks.Place>>?>(null) }
    LaunchedEffect(name, query) {
        if (found != null) delay(150)
        found = vm.linkCandidates(query)
    }

    fun pick(note: Note) {
        val places = if (note.locked) emptyList() else NoteLinks.places(name, note.blocks)
        when {
            NoteLinks.sameName(name, note.title) -> onPick(NoteLinks.refToTop(note), note)
            places.isEmpty() -> onPick(NoteLinks.refTo(note), note)
            places.size == 1 && NoteLinks.match(name, listOf(note.copy(blocks = emptyList()))) == NoteLinks.Match.None ->
                onPick(NoteLinks.refTo(note, places, 0), note)
            else -> chosen = note to places
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (chosen == null) "Link “$name” to" else "Where in the note?", maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            val c = chosen
            if (c != null) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                item { ChoiceRow("Top of the note", titleOf(c.first)) { onPick(NoteLinks.refToTop(c.first), c.first) } }
                itemsIndexed(c.second) { i, p ->
                    HorizontalDivider()
                    ChoiceRow(p.line, null) { onPick(NoteLinks.refTo(c.first, c.second, i), c.first) }
                }
            } else Column {
                OutlinedTextField(
                    query, { query = it.replace("\n", " ") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = if (query.isEmpty()) null else ({
                        IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear") }
                    }),
                    placeholder = { Text("Search notes") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                val list = found
                if (list != null && list.isEmpty()) Text(
                    "No note found. Try other words, or write that note first.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(list.orEmpty(), key = { it.note.id }) { l ->
                        ChoiceRow(titleOf(l.note), detailOf(l), locked = l.note.locked) { pick(l.note) }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { if (onNone != null && chosen == null) TextButton(onClick = onNone) { Text("No link") } },
        dismissButton = {
            if (chosen != null) TextButton(onClick = { chosen = null }) { Text("Back") }
            else TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun titleOf(n: Note): String =
    n.title.trim().ifEmpty { n.plainText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: if (n.locked) "Locked note" else "Untitled note" }

@Composable
private fun detailOf(l: LinkCandidate): String {
    val date = friendlyDate(LocalContext.current, l.note.updated)
    val text = l.match?.snippet?.first ?: l.note.plainText.take(200)
    return listOfNotNull(date, l.note.folder, text.replace('\n', ' ').trim().ifEmpty { null }).joinToString(" · ")
}

@Composable
private fun ChoiceRow(title: String, detail: String?, locked: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (locked) Icon(Icons.Outlined.Lock, "Locked", Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
    }
}

/** One name of the review before linking. [before] = the link it has now, [ref] = the one it will have (to [note]). */
data class LinkRow(val entry: NameLists.Entry, val found: NoteLinks.Match?, val before: NoteRef?, val ref: NoteRef?, val note: Note?)

/** Shows where every name would lead, before anything is linked. Tapping a name chooses its note by hand. */
@Composable
fun ReviewLinksDialog(vm: AppViewModel, found: List<LinkRow>, onLink: (List<LinkRow>) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var rows by remember { mutableStateOf(found) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    val unsure = found.indices.filter { found[it].ref == null }
    val sure = found.indices.filter { found[it].ref != null }
    val changed = rows.filter { it.ref != it.before }

    @Composable
    fun row(i: Int) {
        val r = rows[i]
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Choose the note") { choosing = i }
                .heightIn(min = 56.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(r.entry.text, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        r.ref != null && r.note != null -> "→ " + titleOf(r.note) + (if (r.ref.nth >= 0 && r.ref.line != null) " (in the text)" else "") + if (r.ref == r.before) " · linked already" else ""
                        (r.found == NoteLinks.Match.Guess || r.found == NoteLinks.Match.Ask) && r.note != null -> "Maybe “${titleOf(r.note)}”? Tap to choose"
                        r.found == NoteLinks.Match.Ask || r.found == NoteLinks.Match.Guess -> "Several notes fit. Tap to choose"
                        r.found == NoteLinks.Match.None -> "No note found. Tap to choose"
                        else -> "No link"
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (r.ref != null) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Outlined.Edit, "Change", Modifier.padding(start = 8.dp).size(18.dp), tint = scheme.onSurfaceVariant)
        }
    }

    @Composable
    fun header(text: String) = Text(
        text, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check the links") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                if (unsure.isNotEmpty()) item { header("Need you (${unsure.size})") }
                items(unsure) { row(it) }
                if (sure.isNotEmpty()) item { header("Found (${sure.size})") }
                items(sure) { row(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onLink(changed) }, enabled = changed.isNotEmpty()) {
                val n = changed.count { it.ref != null }
                Text(if (changed.isEmpty()) "Link" else if (n == 0) "Save" else if (n == 1) "Link 1 name" else "Link $n names")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    choosing?.let { i ->
        fun set(ref: NoteRef?, note: Note?) {
            rows = rows.toMutableList().also { it[i] = it[i].copy(ref = ref, note = note, found = if (ref == null) null else it[i].found) }
            choosing = null
        }
        LinkDialog(vm, rows[i].entry.text, onPick = { ref, note -> set(ref, note) }, onNone = { set(null, null) }, onDismiss = { choosing = null })
    }
}

/** A list in the note, as shown when choosing which ones to link. */
class ListChoice(val names: List<NameLists.Entry>, val heading: String?, val ticked: Boolean)

/** Ticks the lists whose names are to be linked. */
@Composable
fun ChooseListsDialog(lists: List<ListChoice>, onLink: (List<NameLists.Entry>) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var ticked by remember { mutableStateOf(lists.indices.filter { lists[it].ticked }.toSet()) }
    val count = ticked.sumOf { lists[it].names.size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link names in which lists?") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                itemsIndexed(lists) { i, l ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .toggleable(i in ticked, role = Role.Checkbox) { on -> ticked = if (on) ticked + i else ticked - i }
                            .heightIn(min = 56.dp).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(i in ticked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(
                                "${l.heading ?: "List ${i + 1}"} (${l.names.size})",
                                style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                l.names.take(4).joinToString(", ") { it.text },
                                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onLink(ticked.sorted().flatMap { lists[it].names }) }, enabled = count > 0) {
                Text(if (count == 0) "Link" else if (count == 1) "Link 1 name" else "Link $count names")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A linked name was tapped, but its note is gone. */
@Composable
fun MissingLinkDialog(name: String, onRelink: () -> Unit, onUnlink: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Can't find that note") },
        text = {
            Text(
                "The note “$name” was linked to isn't here any more. It may be in the trash, or have been moved between " +
                    "your normal and private notes.",
            )
        },
        confirmButton = { TextButton(onClick = onRelink) { Text("Link to another note") } },
        dismissButton = { TextButton(onClick = onUnlink) { Text("Remove link") } },
    )
}
