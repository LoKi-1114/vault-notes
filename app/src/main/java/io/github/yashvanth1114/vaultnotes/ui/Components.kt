package io.github.yashvanth1114.vaultnotes.ui

import android.content.Context
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import io.github.yashvanth1114.vaultnotes.data.Search
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.isMedia
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteColors
import io.github.yashvanth1114.vaultnotes.share.ShareFormat
import io.github.yashvanth1114.vaultnotes.ui.theme.noteBackground
import io.github.yashvanth1114.vaultnotes.ui.theme.noteSwatch
import java.util.Calendar

fun friendlyDate(context: Context, time: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = time }
    return when {
        DateUtils.isToday(time) -> DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_TIME)
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) ->
            DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR)
        else -> DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumb: (suspend () -> androidx.compose.ui.graphics.ImageBitmap?)? = null,
    searching: Boolean = false,
    // Worked out in the background with the list: the card itself never scans the note's text.
    match: Search.CardMatch? = null,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val scheme = MaterialTheme.colorScheme
    // Room at the right of the first line for the pin mark in the corner.
    val pinRoom = if (note.pinned) Modifier.padding(end = 18.dp) else Modifier
    Box(modifier) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(noteBackground(note.color))
            .then(
                if (selected) Modifier.border(2.5.dp, scheme.primary, shape)
                else if (note.color == 0) Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = .6f), shape)
                else Modifier,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (thumb != null && !note.locked && note.blocks.any { it is Block.Image }) {
            val bmp by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, note.id, note.updated) { value = thumb() }
            bmp?.let {
                androidx.compose.foundation.Image(
                    it, null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        if (note.locked && note.title.isBlank()) {
            // Title hidden (Settings → hide titles of locked notes).
        } else if (note.title.isNotBlank()) {
            val title = note.title.trim()
            Text(
                if (match == null || match.title.isEmpty()) AnnotatedString(title) else highlighted(title, match.title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = pinRoom,
            )
            Spacer(Modifier.height(4.dp))
        }
        // Without a title the body starts at the top: keep it clear of the pin too.
        val bodyRoom = if (note.title.isBlank()) pinRoom else Modifier
        if (note.locked) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = bodyRoom) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("Locked note", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        } else {
            val snip = if (searching) match?.snippet else null
            if (snip != null) {
                Text(
                    highlighted(snip.first, snip.second),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface.copy(alpha = .85f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = bodyRoom,
                )
            } else Column(bodyRoom) { NotePreview(note) }
        }
        Spacer(Modifier.height(8.dp))
        // While searching: how many places in the note match (the note opens at the closest one, with arrows for the rest).
        val matches = if (searching && !note.locked) match?.count ?: 0 else 0
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                friendlyDate(ctx, note.updated),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (matches > 1) {
                Text(
                    "$matches matches",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                )
                Spacer(Modifier.width(8.dp))
            }
            if (note.reminder != null && note.reminder > System.currentTimeMillis()) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Alarm, "Reminder", Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
            }
            if (note.folder != null) {
                Icon(Icons.Outlined.Folder, null, Modifier.size(13.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
            }
        }
    }
    if (note.pinned) {
        // Pin mark in the top corner (also in search results, where pinned notes aren't grouped).
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
                .size(22.dp)
                .background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PushPin, "Pinned",
                Modifier.size(13.dp).graphicsLayer { rotationZ = 45f },
                tint = scheme.onPrimaryContainer,
            )
        }
    }
    }
}

/** [text] with [ranges] marked like a highlighter pen. */
@Composable
private fun highlighted(text: String, ranges: List<IntRange>): AnnotatedString {
    val mark = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        fontWeight = FontWeight.SemiBold,
    )
    return buildAnnotatedString {
        append(text)
        for (r in ranges) if (r.first >= 0 && r.last < text.length) addStyle(mark, r.first, r.last + 1)
    }
}

/** Most characters of one block a card lays out. */
private const val PREVIEW_CHARS = 1500

@Composable
private fun NotePreview(note: Note) {
    val scheme = MaterialTheme.colorScheme
    val blocks = note.blocks.filter { it.textNotBlank() }
    if (blocks.isEmpty() && note.title.isBlank() && note.blocks.none { it.isMedia }) {
        Text("Empty note", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        return
    }
    var lines = 0
    val maxLines = 9
    for (b in blocks) {
        if (lines >= maxLines) break
        when (b) {
            is Block.Text -> {
                val take = (maxLines - lines).coerceAtMost(7)
                // A card shows a few lines: lay out only the start of a long note, not all of it.
                val shown = b.text.take(PREVIEW_CHARS).trim()
                Text(
                    shown,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface.copy(alpha = .85f),
                    maxLines = take,
                    overflow = TextOverflow.Ellipsis,
                )
                lines += minOf(take, shown.count { it == '\n' } + 1)
            }
            is Block.Image -> Unit
            is Block.Wheel -> {
                Text("Random picker", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                lines++
            }
            is Block.Check -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                    Icon(
                        if (b.done) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        null,
                        Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        b.text.take(PREVIEW_CHARS),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (b.done) TextDecoration.LineThrough else null,
                        ),
                        color = scheme.onSurface.copy(alpha = if (b.done) .5f else .85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                lines++
            }
        }
    }
    val hiddenChecks = note.blocks.count { it is Block.Check } - blocks.take(maxLines).count { it is Block.Check }
    if (lines >= maxLines && hiddenChecks > 0) {
        Text("+$hiddenChecks more", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

private fun Block.textNotBlank() = when (this) {
    is Block.Text -> text.isNotBlank()
    is Block.Check -> true
    is Block.Image -> false
    is Block.Wheel -> true
}

// ------------------------------------------------------------------ colour picker

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorSheet(current: Int?, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("Note colour", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                NoteColors.all.indices.forEach { i ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(noteSwatch(i))
                                .border(
                                    if (current == i) 3.dp else 1.dp,
                                    if (current == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                )
                                .clickable { onPick(i) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (current == i) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(NoteColors.all[i].name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ share sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(protectedNote: Boolean, onPick: (ShareFormat) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            item {
                Text("Share as", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            }
            if (protectedNote) item {
                Row(
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "The shared copy is not encrypted. Anyone who gets it can read it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            items(ShareFormat.entries) { f ->
                ListItem(
                    headlineContent = { Text(f.label) },
                    supportingContent = { Text(f.detail) },
                    leadingContent = { Icon(shareIcon(f), null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { onPick(f) },
                )
            }
        }
    }
}

private fun shareIcon(f: ShareFormat): ImageVector = when (f) {
    ShareFormat.MESSAGE -> Icons.Outlined.Message
    ShareFormat.IMAGE -> Icons.Outlined.Image
    ShareFormat.PDF -> Icons.Outlined.PictureAsPdf
    ShareFormat.TXT -> Icons.Outlined.Description
    ShareFormat.MARKDOWN -> Icons.Outlined.Article
    ShareFormat.HTML -> Icons.Outlined.Code
}

// ------------------------------------------------------------------ folders

@Composable
fun FolderPickerDialog(folders: List<String>, current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("New folder", "", "Create", onDone = { onPick(it) }, onDismiss = onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to folder") },
        text = {
            LazyColumn {
                item {
                    FolderRow(Icons.Outlined.FolderOff, "No folder", current == null) { onPick(null) }
                }
                items(folders) { f -> FolderRow(Icons.Outlined.Folder, f, current == f) { onPick(f) } }
                item {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    FolderRow(Icons.Outlined.CreateNewFolder, "New folder…", false) { creating = true }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FolderRow(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Text(label, modifier = Modifier.weight(1f), color = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified)
        if (selected) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it.replace("\n", "").take(40) },
                singleLine = true,
                placeholder = { Text("Name") },
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onDone(text.trim()) }, enabled = text.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Shown when the list is empty. */
@Composable
fun EmptyState(icon: ImageVector, title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

val NotesIcon = Icons.AutoMirrored.Outlined.Notes
