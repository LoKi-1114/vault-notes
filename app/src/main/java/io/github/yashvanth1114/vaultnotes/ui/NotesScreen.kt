package io.github.yashvanth1114.vaultnotes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.NotesApp
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.share.ShareFormat

/** Normal notes ([vault] = false) or the private notes ([vault] = true). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(vm: AppViewModel, vault: Boolean) {
    val prefs by vm.prefs.collectAsState()
    val query = if (vault) vm.vaultQuery else vm.query
    // Both lists (and what each card highlights) are worked out in the background by the view model.
    val list: List<Note> = if (vault) vm.vaultList.notes else vm.notes
    val matches = if (vault) vm.vaultList.matches else vm.noteMatches
    SearchTrace.Results(if (vault) vm.vaultList.query else vm.notesQuery, list.size)
    var selection by remember(vault) { mutableStateOf(emptySet<Long>()) }
    val selecting = selection.isNotEmpty()
    // Drop selected ids that are gone (deleted, moved).
    val visibleIds = list.map { it.id }.toSet()
    if (selection.any { it !in visibleIds }) selection = selection intersect visibleIds

    var menu by remember { mutableStateOf(false) }
    var selMenu by remember { mutableStateOf(false) }
    var colorFor by remember { mutableStateOf<Set<Long>?>(null) }
    var folderFor by remember { mutableStateOf<Set<Long>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var folderEdit by remember { mutableStateOf<String?>(null) }
    var newFolder by rememberSaveable { mutableStateOf(false) }
    var shareNote by remember { mutableStateOf<Note?>(null) }
    var shareKey by remember { mutableStateOf<javax.crypto.SecretKey?>(null) }
    // Back leaves the search first (then a selection, handled below, wins over it).
    BackHandler(enabled = query.isNotEmpty()) { if (vault) vm.searchPrivate("") else vm.search("") }
    BackHandler(enabled = selecting) { selection = emptySet() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            if (selecting) {
                val sel = list.filter { it.id in selection }
                TopAppBar(
                    navigationIcon = { IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Outlined.Close, "Cancel") } },
                    title = { Text("${selection.size} selected") },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    actions = {
                        val allPinned = sel.all { it.pinned }
                        IconButton(onClick = { vm.setPinned(vault, selection, !allPinned); selection = emptySet() }) {
                            Icon(Icons.Outlined.PushPin, if (allPinned) "Unpin" else "Pin")
                        }
                        IconButton(onClick = { colorFor = selection }) { Icon(Icons.Outlined.Palette, "Colour") }
                        IconButton(onClick = { vm.moveToTrash(vault, selection); selection = emptySet() }) {
                            Icon(Icons.Outlined.Delete, "Delete")
                        }
                        IconButton(onClick = { selMenu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(selMenu, { selMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Select all") },
                                onClick = { selMenu = false; selection = visibleIds },
                            )
                            if (selection.size == 1) DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = {
                                    selMenu = false
                                    vm.noteForShare(vault, selection.first()) { n, k -> shareNote = n; shareKey = k }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Move to folder") },
                                leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) },
                                onClick = { selMenu = false; folderFor = selection },
                            )
                            if (!vault) {
                                val allLocked = sel.all { it.locked }
                                DropdownMenuItem(
                                    text = { Text(if (allLocked) "Remove lock" else "Lock with fingerprint") },
                                    leadingIcon = { Icon(if (allLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                                    onClick = { selMenu = false; vm.setLocked(selection, !allLocked); selection = emptySet() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Move to private notes") },
                                    leadingIcon = { Icon(Icons.Outlined.Shield, null) },
                                    onClick = { selMenu = false; vm.moveToVault(selection); selection = emptySet() },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Move out to notes") },
                                    leadingIcon = { Icon(Icons.Outlined.Unarchive, null) },
                                    onClick = { selMenu = false; vm.moveToPublic(selection); selection = emptySet() },
                                )
                            }
                        }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        if (vault) IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (vault) {
                                Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                if (vault) "Private notes" else "Notes",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.updatePrefs { it.copy(grid = !it.grid) } }) {
                            Icon(if (prefs.grid) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView, "Change layout")
                        }
                        if (vault) {
                            IconButton(onClick = { vm.lockVault() }) { Icon(Icons.Outlined.Lock, "Lock private notes") }
                        } else {
                            IconButton(onClick = { vm.openVault() }) { Icon(Icons.Outlined.Shield, "Private notes") }
                        }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Sort by") },
                                leadingIcon = { Icon(Icons.Outlined.Sort, null) },
                                onClick = { menu = false; sortMenu = true },
                            )
                            DropdownMenuItem(
                                text = { Text("New folder") },
                                leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                                onClick = { menu = false; newFolder = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete text in all notes") },
                                leadingIcon = { Icon(Icons.Outlined.FindReplace, null) },
                                onClick = { menu = false; vm.openWipe(vault) },
                            )
                            DropdownMenuItem(
                                text = { Text("Recently deleted") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menu = false; vm.push(Screen.Trash(vault)) },
                            )
                            if (!vault) DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                onClick = { menu = false; vm.push(Screen.Settings) },
                            )
                        }
                        DropdownMenu(sortMenu, { sortMenu = false }) {
                            // Normal and private notes each keep their own order.
                            val current = if (vault) prefs.vaultSort else prefs.sort
                            SortOrder.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label, fontWeight = if (s == current) FontWeight.Bold else null) },
                                    onClick = {
                                        sortMenu = false
                                        vm.updatePrefs { if (vault) it.copy(vaultSort = s) else it.copy(sort = s) }
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selecting) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SmallFloatingActionButton(
                    onClick = { vm.newNote(vault, checklist = true) },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) { Icon(Icons.Outlined.Checklist, "New checklist") }
                Spacer(Modifier.height(12.dp))
                FloatingActionButton(onClick = { vm.newNote(vault, checklist = false) }) {
                    Icon(Icons.Outlined.Add, "New note")
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SearchField(
                query,
                if (vault) "Search private notes" else "Search notes",
                onChange = { if (vault) vm.searchPrivate(it) else vm.search(it) },
            )
            val folderList = if (vault) vm.vaultFolders else vm.folders
            val currentFolder = if (vault) vm.vaultFolder else vm.folder
            if (vault) {
                Text(
                    "Encrypted. Only shown after your fingerprint, and locked again when you leave.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
                if (!vm.recoverySet) {
                    TextButton(
                        onClick = { vm.suggestRecovery = true },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) { Text("Set a recovery password so these notes are never lost") }
                }
            }
            if (folderList.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(currentFolder == null, onClick = { vm.selectFolder(vault, null) }, label = { Text("All") })
                    }
                    items(folderList) { f ->
                        FilterChip(
                            currentFolder == f,
                            onClick = { if (currentFolder == f) folderEdit = f else vm.selectFolder(vault, f) },
                            label = { Text(f) },
                        )
                    }
                }
                if (currentFolder != null) {
                    Text(
                        "Tap the folder again to rename or delete it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            if (list.isEmpty() && (vault || vm.loaded)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        query.isNotBlank() -> EmptyState(Icons.Outlined.SearchOff, "Nothing found", "No note matches “$query”.")
                        vault -> EmptyState(
                            Icons.Outlined.Shield, "No private notes yet",
                            "Notes you write here are encrypted and hidden from the normal list.",
                        )
                        currentFolder != null -> EmptyState(NotesIcon, "This folder is empty", "Add a note with the + button.")
                        else -> EmptyState(NotesIcon, "No notes yet", "Tap + to write your first note.")
                    }
                }
            } else {
                NotesGrid(
                    list, prefs.grid, selection,
                    onClick = { n ->
                        if (selecting) selection = if (n.id in selection) selection - n.id else selection + n.id
                        else vm.openNote(vault, n)
                    },
                    onLongClick = { n -> selection = selection + n.id },
                    thumb = { n -> vm.thumbnail(vault, n) },
                    query = if (vault) vm.vaultList.query else vm.notesQuery,
                    matches = matches,
                    position = if (vault) vm.vaultListPosition else vm.listPosition,
                )
            }
        }
    }

    colorFor?.let { ids ->
        val current = list.filter { it.id in ids }.map { it.color }.distinct().singleOrNull()
        ColorSheet(current, onPick = { vm.setColor(vault, ids, it); colorFor = null; selection = emptySet() }, onDismiss = { colorFor = null })
    }
    folderFor?.let { ids ->
        val current = list.filter { it.id in ids }.map { it.folder }.distinct().singleOrNull()
        FolderPickerDialog(if (vault) vm.vaultFolders else vm.folders, current, onPick = { vm.moveToFolder(vault, ids, it); folderFor = null; selection = emptySet() }, onDismiss = { folderFor = null })
    }
    if (newFolder) NameDialog("New folder", "", "Create", onDone = { vm.addFolder(vault, it); newFolder = false }, onDismiss = { newFolder = false })
    folderEdit?.let { f -> FolderEditDialog(f, vault, vm, onDismiss = { folderEdit = null }) }
    shareNote?.let { n ->
        ShareSheet(protectedNote = vault || n.locked, onPick = { vm.share(n, it, vault, shareKey); shareNote = null; shareKey = null; selection = emptySet() }, onDismiss = { shareNote = null })
    }
}

@Composable
private fun FolderEditDialog(name: String, vault: Boolean, vm: AppViewModel, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf(0) } // 0 choose, 1 rename, 2 delete
    when (mode) {
        1 -> NameDialog("Rename folder", name, "Rename", onDone = { vm.renameFolder(vault, name, it); onDismiss() }, onDismiss = onDismiss)
        2 -> ConfirmDialog(
            "Delete folder “$name”?", "The notes in it are kept; they just won't be in a folder any more.", "Delete folder",
            onConfirm = { vm.deleteFolder(vault, name) }, onDismiss = onDismiss,
        )
        else -> androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(name) },
            text = { Text("Rename this folder or delete it?") },
            confirmButton = { TextButton(onClick = { mode = 1 }) { Text("Rename") } },
            dismissButton = { TextButton(onClick = { mode = 2 }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        )
    }
}

@Composable
fun SearchField(value: String, hint: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    SearchTrace.Field(value)
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                value, { val v = it.replace("\n", ""); SearchTrace.typed(v); onChange(v) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close, "Clear",
                Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).clickableNoRipple { onChange(""); focus.clearFocus() },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** [query]: the search [list] was worked out for (not what is in the search bar, which is a moment ahead of it). */
@Composable
private fun NotesGrid(
    list: List<Note>,
    grid: Boolean,
    selection: Set<Long>,
    onClick: (Note) -> Unit,
    onLongClick: (Note) -> Unit,
    thumb: (suspend (Note) -> androidx.compose.ui.graphics.ImageBitmap?)? = null,
    query: String = "",
    matches: Map<Long, io.github.yashvanth1114.vaultnotes.data.Search.CardMatch> = emptyMap(),
    position: ListPosition = remember { ListPosition() },
) {
    // While searching the list is ranked (best match first), so it is not split into pinned / others.
    val searching = query.isNotBlank()
    val pinned = if (searching) emptyList() else list.filter { it.pinned }
    val others = if (searching) list else list.filter { !it.pinned }
    // Kept in the view model, so coming back from a note returns to the same place in the list. Search results scroll
    // on their own, so the whole list is still where it was when the search is cleared.
    val gridState = if (searching) position.searchGrid else position.grid
    androidx.compose.runtime.key(searching) { // pinned notes showing up again after a search are not newly pinned
    // A newly pinned note goes to the top: scroll there so it doesn't vanish above the screen.
    // Also back to the top when the search changes, so the best match is the first thing seen.
    val pinnedIds = pinned.map { it.id }.toSet()
    var lastPinned by remember { mutableStateOf(pinnedIds) }
    androidx.compose.runtime.LaunchedEffect(pinnedIds) {
        if ((pinnedIds - lastPinned).isNotEmpty()) gridState.animateScrollToItem(0)
        lastPinned = pinnedIds
    }
    androidx.compose.runtime.LaunchedEffect(query) {
        // Only when the search text really changed, not when the list comes back with the same search.
        if (position.query != null && position.query != query && query.isNotBlank()) gridState.scrollToItem(0)
        position.query = query
    }
    Box(Modifier.fillMaxSize()) {
    LazyVerticalStaggeredGrid(
        state = gridState,
        columns = StaggeredGridCells.Fixed(if (grid) 2 else 1),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 160.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 10.dp,
        modifier = Modifier.fillMaxSize(),
    ) {
        fun header(text: String) = item(key = "h-$text", span = StaggeredGridItemSpan.FullLine) {
            Text(
                text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp),
            )
        }
        if (pinned.isNotEmpty() && others.isNotEmpty()) header("Pinned")
        items(pinned, key = { it.id }) { n -> NoteCard(n, n.id in selection, { onClick(n) }, { onLongClick(n) }, thumb = thumb?.let { t -> { t(n) } }, searching = searching, match = matches[n.id]) }
        if (pinned.isNotEmpty() && others.isNotEmpty()) header("Others")
        items(others, key = { it.id }) { n -> NoteCard(n, n.id in selection, { onClick(n) }, { onLongClick(n) }, thumb = thumb?.let { t -> { t(n) } }, searching = searching, match = matches[n.id]) }
    }
    // In the 12 dp gap at the right of the cards, so it never covers a note.
    VerticalScrollbar(rememberScrollbarAdapter(gridState), Modifier.align(Alignment.CenterEnd))
    }
    }
}

// ------------------------------------------------------------------ trash

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: AppViewModel, vault: Boolean) {
    val list = if (vault) vm.vaultTrash else vm.trash
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    val visible = list.map { it.id }.toSet()
    if (selection.any { it !in visible }) selection = selection intersect visible
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tapped by remember { mutableStateOf<Note?>(null) }
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }

    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Outlined.Close, "Cancel") } },
                    title = { Text("${selection.size} selected") },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    actions = {
                        IconButton(onClick = { vm.restore(vault, selection); selection = emptySet() }) { Icon(Icons.Outlined.Restore, "Restore") }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteForever, "Delete forever") }
                    },
                )
            } else {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                    title = { Text(if (vault) "Deleted private notes" else "Recently deleted") },
                    actions = {
                        if (list.isNotEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text("Empty") }
                    },
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                "Notes are deleted for good after ${NotesApp.TRASH_DAYS} days. Tap a note to restore it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Outlined.Delete, "Trash is empty", "Deleted notes stay here for ${NotesApp.TRASH_DAYS} days.")
                }
            } else {
                NotesGrid(
                    list, grid = true, selection = selection,
                    onClick = { n ->
                        if (selection.isNotEmpty()) selection = if (n.id in selection) selection - n.id else selection + n.id
                        else tapped = n
                    },
                    onLongClick = { n -> selection = selection + n.id },
                )
            }
        }
    }
    tapped?.let { n ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { tapped = null },
            title = { Text(n.title.ifBlank { "Deleted note" }) },
            text = { Text("Restore this note, or delete it for good?") },
            confirmButton = { TextButton(onClick = { vm.restore(vault, setOf(n.id)); tapped = null }) { Text("Restore") } },
            dismissButton = {
                TextButton(onClick = { vm.deleteForever(vault, setOf(n.id)); tapped = null }) {
                    Text("Delete forever", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    if (confirmEmpty) ConfirmDialog(
        "Empty trash?", if (list.size == 1) "The note here will be deleted for good." else "All ${list.size} notes here will be deleted for good.", "Empty",
        onConfirm = { vm.emptyTrash(vault) }, onDismiss = { confirmEmpty = false },
    )
    if (confirmDelete) ConfirmDialog(
        "Delete for good?", "${selection.size} notes will be deleted. This can't be undone.", "Delete",
        onConfirm = { vm.deleteForever(vault, selection); selection = emptySet() }, onDismiss = { confirmDelete = false },
    )
}

@Composable
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
    indication = null,
    onClick = onClick,
)
