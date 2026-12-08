package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.ui.theme.noteBackground

/** Checklist fields start with this invisible character, so a backspace at the start can be noticed. */
private const val ZW = '​'

@Stable
private class UiBlock(val key: Long, val isCheck: Boolean, value: TextFieldValue, done: Boolean) {
    var value by mutableStateOf(value)
    var done by mutableStateOf(done)
    val focus = FocusRequester()
    val text: String get() = if (isCheck) value.text.removePrefix(ZW.toString()) else value.text
    /** Cursor position in [text]. */
    val cursor: Int get() = if (isCheck) (value.selection.start - 1).coerceAtLeast(0) else value.selection.start
}

private class EditorState(note: Note) {
    var title by mutableStateOf(TextFieldValue(note.title))
    val blocks = mutableStateListOf<UiBlock>()
    var focused by mutableIntStateOf(-1)
    var focusRequest by mutableStateOf<Long?>(null)
    private var nextKey = 0L

    init {
        load(note.blocks, null, 0)
    }

    fun load(list: List<Block>, focus: Int?, cursor: Int) {
        blocks.clear()
        list.forEachIndexed { i, b ->
            val c = if (i == focus) cursor else (b as? Block.Text)?.text?.length ?: (b as Block.Check).text.length
            blocks += when (b) {
                is Block.Text -> UiBlock(nextKey++, false, TextFieldValue(b.text, TextRange(c.coerceIn(0, b.text.length))), false)
                is Block.Check -> UiBlock(nextKey++, true, TextFieldValue(ZW + b.text, TextRange(c.coerceIn(0, b.text.length) + 1)), b.done)
            }
        }
        if (focus != null) {
            focused = focus
            focusRequest = blocks.getOrNull(focus)?.key
        }
    }

    fun apply(edit: BlockOps.Edit) = load(edit.blocks, edit.focus, edit.cursor)

    fun model(): List<Block> = blocks.map { if (it.isCheck) Block.Check(it.text, it.done) else Block.Text(it.text) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: AppViewModel) {
    val session = vm.editor ?: return
    val note = session.note
    val state = remember(session) { EditorState(session.note) }
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var colorSheet by remember { mutableStateOf(false) }
    var folderDialog by remember { mutableStateOf(false) }
    var shareSheet by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    fun push() = vm.editDraft { it.copy(title = state.title.text, blocks = state.model()) }

    // New notes open with the keyboard in the body.
    LaunchedEffect(session) {
        if (session.isNew) state.focusRequest = state.blocks.firstOrNull()?.key
    }
    LaunchedEffect(state.focusRequest) {
        val key = state.focusRequest ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { state.blocks.firstOrNull { it.key == key }?.focus?.requestFocus() }
        state.focusRequest = null
    }

    val bg = noteBackground(note.color)
    val scheme = MaterialTheme.colorScheme
    val textColor = scheme.onSurface
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.1f)

    Scaffold(
        containerColor = bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = {
                    if (session.vault) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, null, Modifier.size(18.dp), tint = scheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Private", style = MaterialTheme.typography.titleSmall, color = scheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { vm.editDraft { it.copy(pinned = !it.pinned) } }) {
                        Icon(
                            if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            if (note.pinned) "Unpin" else "Pin",
                            tint = if (note.pinned) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                    if (!session.vault) IconButton(onClick = { vm.toggleEditorLock() }) {
                        Icon(
                            if (note.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            if (note.locked) "Remove lock" else "Lock note",
                            tint = if (note.locked) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { shareSheet = true }) { Icon(Icons.Outlined.Share, "Share") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                    DropdownMenu(menu, { menu = false }) {
                        if (!session.vault) DropdownMenuItem(
                            text = { Text(if (note.folder == null) "Add to folder" else "Folder: ${note.folder}") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) },
                            onClick = { menu = false; folderDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text(if (session.vault) "Move out to notes" else "Move to private notes") },
                            leadingIcon = { Icon(if (session.vault) Icons.Outlined.Unarchive else Icons.Outlined.Shield, null) },
                            onClick = { menu = false; push(); vm.moveEditorNote() },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete", color = scheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = scheme.error) },
                            onClick = { menu = false; push(); vm.deleteEditorNote() },
                        )
                    }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    toggleChecklist(state)
                    push()
                }) { Icon(Icons.Outlined.Checklist, "Checklist") }
                IconButton(onClick = { colorSheet = true }) { Icon(Icons.Outlined.Palette, "Colour") }
                Spacer(Modifier.weight(1f))
                val count = note.plainText.length + note.title.length
                Text(
                    (if (note.id == 0L) "New note" else "Edited " + friendlyDate(ctx, note.updated)) + " · $count characters",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // ---- title
            Box {
                if (state.title.text.isEmpty()) {
                    Text("Title", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurfaceVariant.copy(alpha = .6f))
                }
                BasicTextField(
                    state.title,
                    onValueChange = { v ->
                        if ('\n' in v.text) {
                            state.title = TextFieldValue(v.text.replace("\n", ""), TextRange(v.text.indexOf('\n')))
                            state.focusRequest = state.blocks.firstOrNull()?.key
                        } else state.title = v
                        push()
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = textColor, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocus)
                        .onFocusChanged { if (it.isFocused) state.focused = -1 },
                )
            }
            if (note.locked) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = scheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text("Locked · content is encrypted", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                }
            }
            Spacer(Modifier.height(12.dp))

            // ---- body blocks
            state.blocks.forEachIndexed { index, b ->
                key(b.key) {
                    if (b.isCheck) CheckRow(state, index, b, bodyStyle, ::push)
                    else TextBlock(state, index, b, bodyStyle, showHint = state.blocks.size == 1, push = ::push)
                }
            }

            // Tap below the text to keep writing at the end.
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
                    .clickableNoRipple {
                        val last = state.blocks.lastOrNull()
                        if (last == null || last.isCheck) {
                            state.apply(BlockOps.Edit(state.model() + Block.Text(""), state.blocks.size, 0))
                            push()
                        } else {
                            last.value = last.value.copy(selection = TextRange(last.value.text.length))
                            state.focusRequest = last.key
                        }
                    },
            )
        }
    }

    if (colorSheet) ColorSheet(note.color, onPick = { c -> vm.editDraft { it.copy(color = c) }; colorSheet = false }, onDismiss = { colorSheet = false })
    if (folderDialog) FolderPickerDialog(
        vm.folders, note.folder,
        onPick = { f -> if (f != null) vm.addFolder(f); vm.editDraft { it.copy(folder = f) }; folderDialog = false },
        onDismiss = { folderDialog = false },
    )
    if (shareSheet) ShareSheet(
        protectedNote = session.vault || note.locked,
        onPick = { f -> shareSheet = false; vm.share(session.note.copy(title = state.title.text, blocks = state.model()), f) },
        onDismiss = { shareSheet = false },
    )
}

private fun toggleChecklist(state: EditorState) {
    val i = state.focused
    val model = state.model()
    val edit = when {
        i !in model.indices -> {
            // Nothing focused: start a checklist item at the end.
            val base = if ((model.lastOrNull() as? Block.Text)?.text?.isEmpty() == true) model.dropLast(1) else model
            val list = base + Block.Check("")
            BlockOps.Edit(list, list.lastIndex, 0)
        }
        state.blocks[i].isCheck -> BlockOps.checkToText(model, i, state.blocks[i].cursor)
        else -> BlockOps.lineToCheck(model, i, state.blocks[i].cursor)
    }
    state.apply(edit)
}

@Composable
private fun TextBlock(state: EditorState, index: Int, b: UiBlock, style: TextStyle, showHint: Boolean, push: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        if (showHint && b.value.text.isEmpty()) {
            Text("Start writing…", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f)))
        }
        BasicTextField(
            b.value,
            onValueChange = { b.value = it; push() },
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(b.focus)
                .onFocusChanged { if (it.isFocused) state.focused = index },
        )
    }
}

@Composable
private fun CheckRow(state: EditorState, index: Int, b: UiBlock, style: TextStyle, push: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = b.done,
            onCheckedChange = { b.done = it; push() },
            colors = CheckboxDefaults.colors(checkedColor = scheme.primary, uncheckedColor = scheme.onSurfaceVariant),
            modifier = Modifier.size(40.dp).padding(end = 4.dp),
        )
        BasicTextField(
            b.value,
            onValueChange = { v -> onCheckChanged(state, index, b, v); push() },
            textStyle = style.copy(
                textDecoration = if (b.done) TextDecoration.LineThrough else null,
                color = if (b.done) style.color.copy(alpha = .55f) else style.color,
            ),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp)
                .focusRequester(b.focus)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) state.focused = index
                },
        )
        IconButton(
            onClick = { state.apply(BlockOps.removeItem(state.model(), index)); push() },
            modifier = Modifier.size(40.dp).alpha(if (focused) 1f else 0f),
            enabled = focused,
        ) { Icon(Icons.Outlined.Close, "Remove item", Modifier.size(18.dp), tint = scheme.onSurfaceVariant) }
    }
}

private fun onCheckChanged(state: EditorState, index: Int, b: UiBlock, v: TextFieldValue) {
    val old = b.value
    if (!v.text.startsWith(ZW)) {
        if (old.text.startsWith(ZW) && v.text == old.text.substring(1)) {
            // Backspace at the start of the item.
            state.apply(BlockOps.backspaceAtStart(state.model(), index))
        } else {
            // The marker was replaced (e.g. select-all + type): put it back.
            b.value = TextFieldValue(ZW + v.text, TextRange(v.selection.start + 1, v.selection.end + 1))
        }
        return
    }
    val text = v.text.substring(1)
    if ('\n' in text) {
        state.apply(BlockOps.checkTextChanged(state.model(), index, text, v.selection.start - 1))
        return
    }
    // Keep the cursor after the invisible marker.
    val sel = TextRange(v.selection.start.coerceAtLeast(1), v.selection.end.coerceAtLeast(1))
    b.value = v.copy(selection = sel)
}
