package io.github.yashvanth1114.vaultnotes.ui

import android.Manifest
import android.content.ClipData
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.text.input.ImeAction
import io.github.yashvanth1114.vaultnotes.data.FindInNote
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import io.github.yashvanth1114.vaultnotes.share.RichText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import io.github.yashvanth1114.vaultnotes.data.Links
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.content.FileProvider
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import io.github.yashvanth1114.vaultnotes.data.Caret
import io.github.yashvanth1114.vaultnotes.data.EditHistory
import io.github.yashvanth1114.vaultnotes.data.fitTo
import io.github.yashvanth1114.vaultnotes.data.keptSelection
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.ListOps
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.ui.theme.LocalDark
import io.github.yashvanth1114.vaultnotes.ui.theme.noteBackground
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelChildren
import java.io.File

/** Checklist fields start with this invisible character, so a backspace at the start can be noticed. */
private const val ZW = '​'

@Stable
private class UiBlock(val key: Long, val source: Block, value: TextFieldValue, done: Boolean, spans: List<Span>) {
    val isCheck = source is Block.Check
    val isImage = source is Block.Image
    var value by mutableStateOf(value)
    var done by mutableStateOf(done)
    var spans by mutableStateOf(spans)
    val focus = FocusRequester()
    /** Set by the field: where its text is laid out, so a tap or the cursor can be found on screen. */
    var layout: TextLayoutResult? = null
    var coords: LayoutCoordinates? = null
    var hasFocus by mutableStateOf(false)
    val text: String get() = if (isCheck) value.text.removePrefix(ZW.toString()) else value.text
    /** Cursor position in [text]. */
    val cursor: Int get() = if (isCheck) (value.selection.start - 1).coerceAtLeast(0) else value.selection.start
    /** Selection end in [text]. */
    val selectionEnd: Int get() = if (isCheck) (value.selection.end - 1).coerceAtLeast(0) else value.selection.end

    fun toBlock(): Block = when (source) {
        is Block.Image -> source
        is Block.Check -> Block.Check(text, done)
        is Block.Text -> Block.Text(text, SpanOps.clean(spans, text.length))
    }
}

private data class Snap(val title: String, val blocks: List<Block>)

private class EditorState(note: Note) {
    var title by mutableStateOf(TextFieldValue(note.title))
    var titleFocused = false
    val blocks = mutableStateListOf<UiBlock>()
    var focused by mutableIntStateOf(-1)
    var focusRequest by mutableStateOf<Long?>(null)
    /** Asks the screen to put the keyboard in the title. */
    var titleFocusRequest by mutableIntStateOf(0)
    /** Styles for the next typed characters (follow the cursor; toggled by the format buttons). */
    var typing by mutableStateOf(emptySet<Style>())
    /** The link the cursor was put on by a tap: shows Open / Copy / Share. */
    var link by mutableStateOf<Links.Link?>(null)
    /** Styled text the editor last read from the clipboard for a paste (its styles go onto the pasted text). */
    var pasted: RichText.Styled? = null
    /**
     * The clipboard's styled text, for pastes that don't go through the app (a keyboard's clipboard bar types
     * the text in as plain text). Null when the clipboard holds nothing styled.
     */
    var clipStyled: (() -> RichText.Styled?)? = null
    /** Tells Settings → "Formatting check" what a paste carried. */
    var report: ((String) -> Unit)? = null

    /** The selected part of the focused text block with its styles, when its text is [copied]. */
    fun selectedStyled(copied: String): RichText.Styled? {
        val b = blocks.getOrNull(focused)?.takeIf { it.source is Block.Text && it.hasFocus } ?: return null
        val sel = b.value.selection
        if (sel.collapsed || b.value.text.substring(sel.min, sel.max) != copied) return null
        return RichText.Styled(copied, SpanOps.slice(b.spans, sel.min, sel.max))
    }
    private var nextKey = 0L

    // undo / redo, each step with the cursor before and after it
    private val history: EditHistory<Snap>
    var historyVersion by mutableIntStateOf(0)
    val canUndo get() = historyVersion >= 0 && history.canUndo
    val canRedo get() = historyVersion >= 0 && history.canRedo

    init {
        load(note.blocks, null, 0)
        history = EditHistory(Snap(note.title, model()))
    }

    /**
     * Rebuilds the blocks from [list]. Block [focus] gets the cursor at [cursor] (to [cursorEnd] if given);
     * every other block keeps the cursor it had if its text is unchanged (else the end of its text).
     */
    fun load(list: List<Block>, focus: Int?, cursor: Int, cursorEnd: Int = cursor) {
        val old = blocks.toList()
        blocks.clear()
        list.forEachIndexed { i, b ->
            val prev = old.getOrNull(i)?.takeIf { !it.isImage && it.isCheck == (b is Block.Check) }
            fun range(text: String): Pair<Int, Int> =
                if (i == focus) cursor.coerceIn(0, text.length) to cursorEnd.coerceIn(0, text.length)
                else keptSelection(prev?.text, prev?.cursor ?: 0, prev?.selectionEnd ?: 0, text)
            blocks += when (b) {
                is Block.Text -> {
                    val (s, e) = range(b.text)
                    UiBlock(nextKey++, b, TextFieldValue(b.text, TextRange(s, e)), false, b.spans)
                }
                is Block.Check -> {
                    val (s, e) = range(b.text)
                    UiBlock(nextKey++, b, TextFieldValue(ZW + b.text, TextRange(s + 1, e + 1)), b.done, emptyList())
                }
                is Block.Image -> UiBlock(nextKey++, b, TextFieldValue(), false, emptyList())
            }
        }
        if (focus != null) {
            focused = focus
            focusRequest = blocks.getOrNull(focus)?.takeIf { !it.isImage }?.key
        }
    }

    fun apply(edit: BlockOps.Edit) = load(edit.blocks, edit.focus, edit.cursor)

    fun model(): List<Block> = blocks.map { it.toBlock() }

    /** Where the cursor is now (null when neither the title nor a block has it). */
    fun caret(): Caret? {
        val b = blocks.getOrNull(focused)
        return when {
            b != null && !b.isImage -> Caret(focused, b.cursor, b.selectionEnd)
            titleFocused -> Caret(Caret.TITLE, title.selection.start, title.selection.end)
            else -> null
        }
    }

    /** Call when only the cursor moved (tap, focus), so undo knows where later changes start. */
    fun noteCaret() = history.moveCaret(caret())

    /** Call after every change. */
    fun record(structural: Boolean) {
        if (history.record(Snap(title.text, model()), structural, caret())) historyVersion++
    }

    fun undo() {
        val (s, c) = history.undo() ?: return
        restore(s, c)
    }

    fun redo() {
        val (s, c) = history.redo() ?: return
        restore(s, c)
    }

    /** Shows [s] with the cursor at [c], where that change happened (the screen scrolls there). */
    private fun restore(s: Snap, c: Caret?) {
        val at = c?.fitTo(s.blocks, s.title.length)
        title = TextFieldValue(
            s.title,
            if (at?.block == Caret.TITLE) TextRange(at.start, at.end)
            else title.selection.let { TextRange(it.start.coerceAtMost(s.title.length), it.end.coerceAtMost(s.title.length)) },
        )
        if (at == null || at.block == Caret.TITLE) {
            load(s.blocks, null, 0)
            focused = -1
            if (at != null) titleFocusRequest++
        } else {
            load(s.blocks, at.block, at.start, at.end)
        }
        history.moveCaret(at)
        historyVersion++
    }
}

private fun spanStyle(style: Style, dark: Boolean): SpanStyle = when (style) {
    Style.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    Style.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    Style.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    Style.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
    Style.HIGHLIGHT -> SpanStyle(background = if (dark) Color(0x80B8860B) else Color(0xFFFFE866))
    Style.BIG -> SpanStyle(fontSize = 1.35.em, fontWeight = FontWeight.SemiBold)
}

/** "Find in note" hits to mark in one field ([ranges] in the field's own text), [current] stronger. */
private data class FindMarks(val ranges: List<IntRange>, val current: IntRange?, val bg: Color, val currentBg: Color, val currentFg: Color) {
    fun styles(len: Int): List<AnnotatedString.Range<SpanStyle>> = ranges.mapNotNull { r ->
        val s = r.first.coerceIn(0, len); val e = (r.last + 1).coerceIn(0, len)
        if (e <= s) null
        else if (r == current) AnnotatedString.Range(SpanStyle(background = currentBg, color = currentFg), s, e)
        else AnnotatedString.Range(SpanStyle(background = bg), s, e)
    }

    fun shifted(by: Int) = copy(ranges = ranges.map { (it.first + by)..(it.last + by) }, current = current?.let { (it.first + by)..(it.last + by) })

    companion object { val NONE = FindMarks(emptyList(), null, Color.Unspecified, Color.Unspecified, Color.Unspecified) }
}

/** Draws a text block's styles (the text field itself only holds plain text). */
private class SpanTransformation(
    private val spans: List<Span>,
    private val dark: Boolean,
    private val linkColor: Color,
    private val find: FindMarks = FindMarks.NONE,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val len = text.length
        val ranges = spans.mapNotNull {
            val s = it.start.coerceIn(0, len); val e = it.end.coerceIn(0, len)
            if (e > s) AnnotatedString.Range(spanStyle(it.style, dark), s, e) else null
        } + linkRanges(text.text, linkColor) + find.styles(len)
        return TransformedText(AnnotatedString(text.text, spanStyles = ranges), OffsetMapping.Identity)
    }

    override fun equals(other: Any?) =
        other is SpanTransformation && other.spans == spans && other.dark == dark && other.linkColor == linkColor && other.find == find
    override fun hashCode() = ((spans.hashCode() * 31 + dark.hashCode()) * 31 + linkColor.hashCode()) * 31 + find.hashCode()
}

/** The title: find hits only. */
private class FindTransformation(private val find: FindMarks) : VisualTransformation {
    override fun filter(text: AnnotatedString) =
        TransformedText(AnnotatedString(text.text, spanStyles = find.styles(text.length)), OffsetMapping.Identity)

    override fun equals(other: Any?) = other is FindTransformation && other.find == find
    override fun hashCode() = find.hashCode()
}

private fun linkRanges(text: String, color: Color) = Links.find(text).map {
    AnnotatedString.Range(SpanStyle(color = color, textDecoration = TextDecoration.Underline), it.start, it.end)
}

/** Checklist items: links (and find hits) only. */
private class LinkTransformation(private val color: Color, private val find: FindMarks = FindMarks.NONE) : VisualTransformation {
    override fun filter(text: AnnotatedString) =
        TransformedText(AnnotatedString(text.text, spanStyles = linkRanges(text.text, color) + find.styles(text.length)), OffsetMapping.Identity)

    override fun equals(other: Any?) = other is LinkTransformation && other.color == color && other.find == find
    override fun hashCode() = color.hashCode() * 31 + find.hashCode()
}

/** Bar shown when a link in the note is tapped. */
@Composable
private fun LinkBar(link: Links.Link, onOpen: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
            Icon(
                if (link.isEmail) Icons.Outlined.Email else Icons.Outlined.Link, null,
                tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp),
            )
            Text(
                link.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSecondaryContainer,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            TextButton(onClick = onOpen) { Text("Open") }
            TextButton(onClick = onCopy) { Text("Copy") }
            IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, "Share link", tint = scheme.onSecondaryContainer) }
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close", Modifier.size(18.dp), tint = scheme.onSecondaryContainer) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: AppViewModel) {
    val session = vm.editor ?: return
    val note = session.note
    val state = remember(session) { EditorState(session.note) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var imageMenu by remember { mutableStateOf(false) }
    var colorSheet by remember { mutableStateOf(false) }
    var folderDialog by remember { mutableStateOf(false) }
    var shareSheet by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableStateOf(false) }
    var formatBar by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf<Pair<Int?, String?>?>(null) } // (block index to replace, sketch)
    var viewing by remember { mutableStateOf<Int?>(null) }
    var cameraFile by remember { mutableStateOf<File?>(null) }
    val titleFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    var viewport by remember { mutableIntStateOf(0) }
    val content = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val caretMargin = with(LocalDensity.current) { 48.dp.toPx() }

    fun push(structural: Boolean = false) {
        state.record(structural)
        vm.editDraft { it.copy(title = state.title.text, blocks = state.model()) }
    }

    fun insertImage(img: Block.Image) {
        val i = state.focused.takeIf { it in state.blocks.indices }
        state.apply(BlockOps.insertImage(state.model(), i, i?.let { state.blocks[it].cursor } ?: 0, img))
        push(true)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { vm.importImage(uri)?.let { insertImage(it) } }
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile
        if (ok && f != null) scope.launch {
            vm.importImage(Uri.fromFile(f))?.let { insertImage(it) }
            f.delete()
        } else f?.delete()
        cameraFile = null
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // New notes open with the keyboard in the title (Enter there moves on to the body).
    LaunchedEffect(session) {
        if (session.isNew) {
            withFrameNanos { }
            runCatching { titleFocus.requestFocus() }
        }
    }
    // Keep the cursor on screen: after typing, moving it, undo/redo and when the keyboard opens.
    LaunchedEffect(state) {
        snapshotFlow {
            val b = state.blocks.getOrNull(state.focused)
            listOf(b?.key, b?.hasFocus, b?.value?.selection, b?.value?.text?.length, viewport)
        }.collect {
            withFrameNanos { } // let the new text be laid out first
            state.scrollToCaret(scroll, viewport, content[0], caretMargin)
        }
    }
    LaunchedEffect(state.titleFocusRequest) {
        if (state.titleFocusRequest == 0) return@LaunchedEffect
        withFrameNanos { }
        runCatching { titleFocus.requestFocus() }
    }
    LaunchedEffect(state.focusRequest) {
        val key = state.focusRequest ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { state.blocks.firstOrNull { it.key == key }?.focus?.requestFocus() }
        state.focusRequest = null
    }

    val bg = noteBackground(note.color)
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val textColor = scheme.onSurface
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.1f)
    val focusedBlock = state.blocks.getOrNull(state.focused)
    val canFormat = focusedBlock != null && !focusedBlock.isCheck && !focusedBlock.isImage

    fun toggleStyle(style: Style) {
        val b = focusedBlock ?: return
        if (b.isCheck || b.isImage) return
        val sel = b.value.selection
        if (sel.collapsed) {
            state.typing = if (style in state.typing) state.typing - style else state.typing + style
        } else {
            b.spans = SpanOps.toggle(b.spans, sel.min, sel.max, style)
            push(true)
        }
    }

    fun toggleList(numbered: Boolean) {
        val b = focusedBlock ?: return
        if (b.isCheck || b.isImage) return
        val sel = b.value.selection
        val r = ListOps.toggle(b.text, b.spans, sel.min, sel.max, numbered)
        b.value = TextFieldValue(r.text, TextRange(r.cursor))
        b.spans = r.spans
        push(true)
    }

    // ---- find in note
    var finding by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var findAt by remember { mutableIntStateOf(0) }
    val findFocus = remember { FocusRequester() }
    val hits by remember(state) {
        derivedStateOf {
            if (!finding || findText.isBlank()) emptyList()
            else FindInNote.find(findText, state.title.text, state.blocks.map { if (it.isImage) null else it.text })
        }
    }
    val currentHit = hits.getOrNull(findAt.coerceIn(0, (hits.size - 1).coerceAtLeast(0)))
    val hitBg = scheme.tertiaryContainer
    val hitCurrentBg = scheme.tertiary
    val hitCurrentFg = scheme.onTertiary
    // ---- opened from the search results: jump to the match and flash it for a moment
    var flash by remember { mutableStateOf<FindInNote.Hit?>(null) }
    val flashAlpha = remember { Animatable(0f) }
    val flashBg = scheme.tertiary
    fun marksFor(block: Int): FindMarks {
        val f = flash
        if (!finding && f != null && f.block == block) {
            val bg = flashBg.copy(alpha = .45f * flashAlpha.value)
            return FindMarks(listOf(f.range), f.range, bg, bg, Color.Unspecified)
        }
        if (!finding || hits.isEmpty()) return FindMarks.NONE
        val mine = hits.filter { it.block == block }
        if (mine.isEmpty()) return FindMarks.NONE
        return FindMarks(mine.map { it.range }, currentHit?.takeIf { it.block == block }?.range, hitBg, hitCurrentBg, hitCurrentFg)
    }
    fun closeFind() { finding = false; findText = "" }
    BackHandler(enabled = finding) { closeFind() }
    // A new search starts at the first hit at or after the cursor.
    LaunchedEffect(findText) {
        val c = state.caret()
        findAt = if (c == null) 0 else FindInNote.startAt(hits, c.block, c.start)
    }
    LaunchedEffect(finding) { if (finding) { withFrameNanos { }; runCatching { findFocus.requestFocus() } } }
    /** Scrolls [h] on screen (a third from the top). False when the block isn't laid out yet. */
    suspend fun showHit(h: FindInNote.Hit, animate: Boolean = true): Boolean {
        if (h.block == FindInNote.TITLE) { if (animate) scroll.animateScrollTo(0) else scroll.scrollTo(0); return true }
        val b = state.blocks.getOrNull(h.block) ?: return true
        val layout = b.layout ?: return false
        val field = b.coords?.takeIf { it.isAttached } ?: return false
        val box = content[0]?.takeIf { it.isAttached } ?: return false
        if (viewport <= 0) return false
        val at = (h.range.first + if (b.isCheck) 1 else 0).coerceIn(0, (layout.layoutInput.text.length - 1).coerceAtLeast(0))
        val rect = layout.getBoundingBox(at)
        val top = box.localPositionOf(field, Offset(0f, rect.top)).y
        val bottom = box.localPositionOf(field, Offset(0f, rect.bottom)).y
        if (top >= scroll.value + caretMargin && bottom <= scroll.value + viewport - caretMargin) return true
        val to = (top - viewport / 3f).toInt().coerceIn(0, scroll.maxValue)
        if (animate) scroll.animateScrollTo(to) else scroll.scrollTo(to)
        return true
    }
    // Bring the current hit on screen.
    LaunchedEffect(currentHit, viewport) {
        val h = currentHit ?: return@LaunchedEffect
        withFrameNanos { }
        showHit(h)
    }
    // Opened from the search results: go to the best match once, flash it, then let it fade.
    LaunchedEffect(session) {
        val q = session.jumpTo ?: return@LaunchedEffect
        session.jumpTo = null
        val h = FindInNote.best(q, state.title.text, state.blocks.map { if (it.isImage) null else it.text }) ?: return@LaunchedEffect
        var placed = false
        for (i in 0 until 60) { // wait (up to ~1 s) for the note to be laid out
            withFrameNanos { }
            if (showHit(h, animate = false)) { placed = true; break }
        }
        if (!placed) return@LaunchedEffect
        val textNow = if (h.block == FindInNote.TITLE) state.title.text else state.blocks.getOrNull(h.block)?.text
        flashAlpha.snapTo(1f)
        flash = h
        launch {
            // Typing in that place ends the flash at once (the marked range would no longer fit the text).
            snapshotFlow { if (h.block == FindInNote.TITLE) state.title.text else state.blocks.getOrNull(h.block)?.text }
                .first { it != textNow }
            flash = null
        }
        delay(1800)
        flashAlpha.animateTo(0f, tween(900))
        flash = null
        coroutineContext.cancelChildren()
    }

    val baseClipboard = LocalClipboard.current
    val clipboard = remember(state, baseClipboard) { StyledClipboard(baseClipboard, state) }
    remember(state) {
        val watcher = ClipWatcher(ctx.getSystemService(android.content.ClipboardManager::class.java)) { vm.noteFormatReport(it) }
        state.clipStyled = watcher::styled
        state.report = { vm.noteFormatReport(it) }
    }
    CompositionLocalProvider(LocalClipboard provides clipboard) {
    Scaffold(
        containerColor = bg,
        topBar = {
            if (finding) TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg),
                navigationIcon = { IconButton(onClick = { closeFind() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Close find") } },
                title = {
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (findText.isEmpty()) Text("Find in note", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant.copy(alpha = .7f))
                        BasicTextField(
                            findText,
                            onValueChange = { findText = it.replace("\n", " ") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(color = textColor),
                            cursorBrush = SolidColor(scheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { if (hits.isNotEmpty()) findAt = (findAt + 1) % hits.size }),
                            modifier = Modifier.fillMaxWidth().focusRequester(findFocus),
                        )
                    }
                },
                actions = {
                    if (findText.isNotBlank()) Text(
                        if (hits.isEmpty()) "0" else "${findAt.coerceIn(0, hits.size - 1) + 1}/${hits.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hits.isEmpty()) scheme.error else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = { findAt = (findAt - 1 + hits.size) % hits.size }, enabled = hits.size > 1) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "Previous match")
                    }
                    IconButton(onClick = { findAt = (findAt + 1) % hits.size }, enabled = hits.size > 1) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "Next match")
                    }
                },
            ) else TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = {
                    if (session.vault) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, null, Modifier.size(18.dp), tint = scheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { finding = true }) { Icon(Icons.Outlined.Search, "Find in note") }
                    IconButton(onClick = { state.undo(); push(true) }, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo")
                    }
                    IconButton(onClick = { state.redo(); push(true) }, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, "Redo")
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
                        DropdownMenuItem(
                            text = { Text(if (note.pinned) "Unpin" else "Pin to top") },
                            leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                            onClick = { menu = false; vm.editDraft { it.copy(pinned = !it.pinned) } },
                        )
                        DropdownMenuItem(
                            text = { Text(if (note.reminder == null) "Set reminder" else "Change reminder") },
                            leadingIcon = { Icon(Icons.Outlined.Alarm, null) },
                            onClick = { menu = false; reminderDialog = true },
                        )
                        DropdownMenuItem(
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
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
                state.link?.let { l ->
                    LinkBar(
                        l,
                        onOpen = {
                            vm.externalActivity()
                            val ok = runCatching {
                                ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(l.target)))
                            }.isSuccess
                            if (!ok) android.widget.Toast.makeText(ctx, "No app here can open this link", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onCopy = {
                            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                            cm.setPrimaryClip(android.content.ClipData.newPlainText(if (l.isEmail) "E-mail address" else "Link", l.text))
                            // Android 13+ shows its own "copied" message.
                            if (Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(ctx, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
                            state.link = null
                        },
                        onShare = {
                            vm.externalActivity()
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(android.content.Intent.EXTRA_TEXT, l.text)
                            ctx.startActivity(android.content.Intent.createChooser(send, null))
                        },
                        onClose = { state.link = null },
                    )
                }
                if (formatBar) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val active = focusedBlock?.let { b ->
                            val sel = b.value.selection
                            if (sel.collapsed) state.typing
                            else Style.entries.filter { SpanOps.covers(b.spans, sel.min, sel.max, it) }.toSet()
                        } ?: emptySet()
                        listOf(
                            Style.BOLD to Icons.Outlined.FormatBold,
                            Style.ITALIC to Icons.Outlined.FormatItalic,
                            Style.UNDERLINE to Icons.Outlined.FormatUnderlined,
                            Style.STRIKE to Icons.Outlined.FormatStrikethrough,
                            Style.HIGHLIGHT to Icons.Outlined.BorderColor,
                            Style.BIG to Icons.Outlined.FormatSize,
                        ).forEach { (style, icon) ->
                            FormatButton(icon, style.name.lowercase(), style in active, canFormat) { toggleStyle(style) }
                        }
                        FormatButton(Icons.Outlined.FormatListBulleted, "Bullets", false, canFormat) { toggleList(false) }
                        FormatButton(Icons.Outlined.FormatListNumbered, "Numbering", false, canFormat) { toggleList(true) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { toggleChecklist(state); push(true) }) { Icon(Icons.Outlined.Checklist, "Checklist") }
                    Box {
                        IconButton(onClick = { imageMenu = true }) { Icon(Icons.Outlined.AddPhotoAlternate, "Add picture") }
                        DropdownMenu(imageMenu, { imageMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Choose a picture") },
                                leadingIcon = { Icon(Icons.Outlined.Image, null) },
                                onClick = {
                                    imageMenu = false
                                    vm.externalActivity()
                                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Take a photo") },
                                leadingIcon = { Icon(Icons.Outlined.CameraAlt, null) },
                                onClick = {
                                    imageMenu = false
                                    val f = File(File(ctx.filesDir, "tmp/camera").apply { mkdirs() }, "photo-${System.currentTimeMillis()}.jpg")
                                    cameraFile = f
                                    vm.externalActivity()
                                    runCatching { takePhoto.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".share", f)) }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Draw") },
                                leadingIcon = { Icon(Icons.Outlined.Brush, null) },
                                onClick = { imageMenu = false; drawing = null to null },
                            )
                        }
                    }
                    IconToggleButton(checked = formatBar, onCheckedChange = { formatBar = it }) {
                        Icon(Icons.Outlined.TextFormat, "Text format", tint = if (formatBar) scheme.primary else scheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { colorSheet = true }) { Icon(Icons.Outlined.Palette, "Colour") }
                    Spacer(Modifier.weight(1f))
                    val count = note.plainText.length + note.title.length
                    Text(
                        (if (note.id == 0L) "New" else friendlyDate(ctx, note.updated)) + " · $count",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewport = it.height }
                .verticalScroll(scroll)
                .onGloballyPositioned { content[0] = it }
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
                        val changed = v.text != state.title.text
                        if ('\n' in v.text) {
                            state.title = TextFieldValue(v.text.replace("\n", ""), TextRange(v.text.indexOf('\n')))
                            state.focusRequest = state.blocks.firstOrNull { !it.isImage }?.key
                        } else state.title = v
                        if (changed) push() else state.noteCaret()
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = textColor, fontWeight = FontWeight.SemiBold),
                    visualTransformation = if (finding) FindTransformation(marksFor(FindInNote.TITLE)) else VisualTransformation.None,
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocus)
                        .onFocusChanged {
                            state.titleFocused = it.isFocused
                            if (it.isFocused) { state.focused = -1; state.link = null; state.noteCaret() }
                        },
                )
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (note.locked) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = scheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text("Locked · encrypted", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                    Spacer(Modifier.width(10.dp))
                }
                note.reminder?.let { r ->
                    AssistChip(
                        onClick = { reminderDialog = true },
                        label = {
                            Text(
                                reminderText(ctx, r),
                                textDecoration = if (r < System.currentTimeMillis()) TextDecoration.LineThrough else null,
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.Alarm, null, Modifier.size(AssistChipDefaults.IconSize)) },
                        trailingIcon = {
                            Icon(
                                Icons.Outlined.Close, "Remove reminder",
                                Modifier.size(AssistChipDefaults.IconSize).clickable { vm.editDraft { it.copy(reminder = null) } },
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---- body blocks
            state.blocks.forEachIndexed { index, b ->
                key(b.key) {
                    when {
                        b.isImage -> ImageBlockView(vm, b.source as Block.Image) { viewing = index }
                        b.isCheck -> CheckRow(state, index, b, bodyStyle, marksFor(index)) { s -> push(s) }
                        else -> TextBlock(
                            state, index, b, bodyStyle, dark,
                            showHint = state.blocks.size == 1, find = marksFor(index), push = { s -> push(s) },
                        )
                    }
                }
            }

            // Tap below the text to keep writing at the end.
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
                    .clickableNoRipple {
                        val last = state.blocks.lastOrNull()
                        if (last == null || last.isCheck || last.isImage) {
                            state.apply(BlockOps.Edit(state.model() + Block.Text(""), state.blocks.size, 0))
                            push(true)
                        } else {
                            last.value = last.value.copy(selection = TextRange(last.value.text.length))
                            state.focusRequest = last.key
                        }
                    },
            )
        }
        VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd))
        }
    }
    }

    if (colorSheet) ColorSheet(note.color, onPick = { c -> vm.editDraft { it.copy(color = c) }; colorSheet = false }, onDismiss = { colorSheet = false })
    if (folderDialog) FolderPickerDialog(
        if (session.vault) vm.vaultFolders else vm.folders, note.folder,
        onPick = { f -> if (f != null) vm.addFolder(session.vault, f); vm.editDraft { it.copy(folder = f) }; folderDialog = false },
        onDismiss = { folderDialog = false },
    )
    if (shareSheet) ShareSheet(
        protectedNote = session.vault || note.locked,
        onPick = { f -> shareSheet = false; vm.shareEditor(session.note.copy(title = state.title.text, blocks = state.model()), f) },
        onDismiss = { shareSheet = false },
    )
    if (reminderDialog) ReminderDialog(
        note.reminder,
        onPick = { t ->
            if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            vm.editDraft { it.copy(reminder = t) }
        },
        onRemove = if (note.reminder != null) ({ vm.editDraft { it.copy(reminder = null) } }) else null,
        onDismiss = { reminderDialog = false },
    )
    drawing?.let { (replace, sketch) ->
        DrawingDialog(
            sketch,
            onDone = { png, w, h, json ->
                drawing = null
                scope.launch {
                    val img = vm.saveDrawing(png, w, h, json) ?: return@launch
                    if (replace != null && replace in state.blocks.indices) {
                        val list = state.model().toMutableList().also { it[replace] = img }
                        state.apply(BlockOps.Edit(list, (replace + 1).coerceAtMost(list.lastIndex), 0))
                        push(true)
                    } else insertImage(img)
                }
            },
            onDismiss = { drawing = null },
        )
    }
    viewing?.let { index ->
        val img = state.blocks.getOrNull(index)?.source as? Block.Image
        if (img == null) viewing = null
        else {
            val bitmap by produceState<ImageBitmap?>(null, img.id) { value = vm.editorImage(img, 2400) }
            ImageViewer(
                bitmap, isDrawing = img.sketch != null,
                onDelete = {
                    viewing = null
                    state.apply(BlockOps.removeItem(state.model(), index))
                    push(true)
                },
                onEditDrawing = { viewing = null; drawing = index to img.sketch },
                onDismiss = { viewing = null },
            )
        }
    }
}

@Composable
private fun FormatButton(icon: ImageVector, label: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (active) scheme.secondaryContainer else Color.Transparent),
    ) { Icon(icon, label, tint = if (active) scheme.onSecondaryContainer else scheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else .4f)) }
}

private fun toggleChecklist(state: EditorState) {
    val i = state.focused
    val model = state.model()
    val edit = when {
        i !in model.indices || state.blocks[i].isImage -> {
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
private fun ImageBlockView(vm: AppViewModel, img: Block.Image, onClick: () -> Unit) {
    val bitmap by produceState<ImageBitmap?>(null, img.id) { value = vm.editorImage(img) }
    val ratio = if (img.width > 0 && img.height > 0) img.width.toFloat() / img.height else 4f / 3f
    Box(
        Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .aspectRatio(ratio.coerceIn(0.3f, 4f))
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        bitmap?.let { Image(it, if (img.sketch != null) "Drawing" else "Picture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun TextBlock(
    state: EditorState, index: Int, b: UiBlock, style: TextStyle, dark: Boolean, showHint: Boolean,
    find: FindMarks, push: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        if (showHint && b.value.text.isEmpty()) {
            Text("Start writing…", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f)))
        }
        BasicTextField(
            b.value,
            onValueChange = { v -> if (onTextChanged(state, b, v)) push(false) },
            onTextLayout = { b.layout = it },
            textStyle = style,
            visualTransformation = SpanTransformation(b.spans, dark, MaterialTheme.colorScheme.primary, find),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(b.focus)
                .onGloballyPositioned { b.coords = it }
                .onFocusChanged {
                    b.hasFocus = it.isFocused
                    if (it.isFocused) {
                        state.focused = index
                        state.typing = SpanOps.stylesAt(b.spans, b.value.selection.start)
                        state.link = b.value.selection.takeIf { s -> s.collapsed }?.let { s -> Links.at(b.value.text, s.start) }
                        state.noteCaret()
                    }
                }
                .tapPlacesCursor(state, b),
        )
    }
}

/** Returns true when the text changed. */
private fun onTextChanged(state: EditorState, b: UiBlock, v: TextFieldValue): Boolean {
    val old = b.value
    if (v.text == old.text) {
        if (v.selection != old.selection) {
            // Only the cursor moved (a tap): on a link, offer Open / Copy / Share.
            state.link = if (v.selection.collapsed) Links.at(v.text, v.selection.start) else null
            if (v.selection.collapsed) state.typing = SpanOps.stylesAt(b.spans, v.selection.start)
        }
        b.value = v
        if (v.selection != old.selection) state.noteCaret()
        return false
    }
    state.link = null
    var nv = v
    // Enter on a "• " / "1. " line continues (or ends) the list.
    if (v.text.length == old.text.length + 1 && v.selection.collapsed && v.selection.start > 0 && v.text[v.selection.start - 1] == '\n') {
        ListOps.afterEnter(v.text, v.selection.start)?.let { r -> nv = TextFieldValue(r.text, TextRange(r.cursor)) }
    }
    // A paste of styled text (from Vault Notes or another app) keeps its own styles.
    var paste = state.pasted?.let { p -> SpanOps.insertedAt(old.text, nv.text, p.text)?.let { at -> p to at } }
    state.pasted = null
    if (paste == null && nv.text.length > old.text.length) {
        // Pasted from the keyboard's clipboard bar? Only checked for longer pieces (not typed words).
        val piece = SpanOps.insertedPiece(old.text, nv.text)
        if (piece.length >= 8 || (piece.length >= 2 && '\n' in piece)) {
            paste = state.clipStyled?.invoke()?.let { p -> SpanOps.insertedAt(old.text, nv.text, p.text)?.let { at -> p to at } }
        }
    }
    if (paste != null) {
        b.spans = SpanOps.clean(SpanOps.adjust(b.spans, old.text, nv.text, emptySet()) + SpanOps.shift(paste.first.spans, paste.second), nv.text.length)
    } else b.spans = SpanOps.adjust(b.spans, old.text, nv.text, state.typing)
    b.value = nv
    return true
}

/**
 * Compose's clipboard with styles: copying from a text block also puts the bold / highlight… on the clipboard
 * (as styled text and HTML, so other apps get it too); a paste notes the clipboard's styles for [onTextChanged].
 */
private class StyledClipboard(private val base: Clipboard, private val state: EditorState) : Clipboard {
    override val nativeClipboard get() = base.nativeClipboard

    override suspend fun getClipEntry(): ClipEntry? {
        val entry = base.getClipEntry()
        val data = entry?.clipData
        val styled = try { data?.let { styledOf(it) } } catch (e: Exception) { null }
        state.pasted = styled?.takeIf { it.spans.isNotEmpty() && it.text.isNotEmpty() }
        if (data != null) runCatching { state.report?.invoke(clipReport("Pasted with Paste", data, styled)) }
        return entry
    }

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val data = clipEntry?.clipData
        val copied = data?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text?.toString()
        val styled = copied?.let { state.selectedStyled(it) }?.takeIf { it.spans.isNotEmpty() }
        if (styled == null) { base.setClipEntry(clipEntry); return }
        val rich = ClipData.newHtmlText(
            data.description.label ?: "Note text",
            RichText.toSpanned(styled.text, styled.spans),
            RichText.toHtml(styled.text, styled.spans),
        )
        base.setClipEntry(ClipEntry(rich))
    }
}

private fun styledOf(data: ClipData): RichText.Styled? =
    data.takeIf { it.itemCount > 0 }?.getItemAt(0)?.let { RichText.incoming(it.text, it.htmlText) }

/** What a clipboard text carried (formatting only, no words): for Settings → "Formatting check". */
private fun clipReport(how: String, data: ClipData, styled: RichText.Styled?): String = buildString {
    val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
    appendLine("$how at $time")
    val d = data.description
    appendLine("Clipboard types: ${(0 until d.mimeTypeCount).joinToString { d.getMimeType(it) }}" +
        if (Build.VERSION.SDK_INT >= 31) ", styled: ${d.isStyledText}" else "")
    if (data.itemCount > 0) {
        val it0 = data.getItemAt(0)
        appendLine("Text: ${RichText.spanSummary(it0.text)}")
        appendLine("HTML: ${io.github.yashvanth1114.vaultnotes.share.HtmlStyles.summary(it0.htmlText)}")
    }
    append("Result: ")
    append(
        when {
            styled == null -> "no text"
            styled.spans.isEmpty() -> "no formatting found, pasted as plain text"
            else -> "kept ${styled.spans.size} formatted part(s): " + styled.spans.map { it.style.name.lowercase() }.distinct().joinToString()
        },
    )
}

/**
 * Reads the clipboard's styled text for [EditorState.clipStyled]: only when the clipboard says it holds HTML or
 * styled text (so Android's "pasted from your clipboard" note is not shown for plain clips), once per new clip.
 */
private class ClipWatcher(private val cm: android.content.ClipboardManager, private val report: (String) -> Unit) {
    private var stamp = Long.MIN_VALUE
    private var cached: RichText.Styled? = null

    fun styled(): RichText.Styled? = try {
        val d = cm.primaryClipDescription
        when {
            d == null -> null
            d.timestamp == stamp -> cached
            else -> {
                stamp = d.timestamp
                val rich = d.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_HTML) || (Build.VERSION.SDK_INT >= 31 && d.isStyledText)
                cached = if (!rich) null else cm.primaryClip?.let { data ->
                    val s = styledOf(data)
                    runCatching { report(clipReport("Pasted from the keyboard's clipboard", data, s)) }
                    s?.takeIf { it.spans.isNotEmpty() && it.text.isNotEmpty() }
                }
                cached
            }
        }
    } catch (e: Exception) { null }
}

@Composable
private fun CheckRow(state: EditorState, index: Int, b: UiBlock, style: TextStyle, find: FindMarks, push: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = b.done,
            onCheckedChange = { b.done = it; push(true) },
            colors = CheckboxDefaults.colors(checkedColor = scheme.primary, uncheckedColor = scheme.onSurfaceVariant),
            modifier = Modifier.size(40.dp).padding(end = 4.dp),
        )
        BasicTextField(
            b.value,
            onValueChange = { v ->
                // After a split/merge every block is rebuilt, but the old field can still deliver the same edit
                // once more (seen with Gboard: one Enter made two new items). Ignore fields that are gone.
                if (state.blocks.getOrNull(index) === b) onCheckChanged(state, index, b, v)?.let { push(it) }
            },
            textStyle = style.copy(
                textDecoration = if (b.done) TextDecoration.LineThrough else null,
                color = if (b.done) style.color.copy(alpha = .55f) else style.color,
            ),
            onTextLayout = { b.layout = it },
            visualTransformation = LinkTransformation(scheme.primary, find.shifted(1)), // after the ZW marker
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp)
                .focusRequester(b.focus)
                .onGloballyPositioned { b.coords = it }
                .onFocusChanged {
                    focused = it.isFocused
                    b.hasFocus = it.isFocused
                    if (it.isFocused) {
                        state.focused = index
                        state.link = b.value.selection.takeIf { s -> s.collapsed }?.let { s -> Links.at(b.text, (s.start - 1).coerceAtLeast(0)) }
                        state.noteCaret()
                    }
                }
                .tapPlacesCursor(state, b),
        )
        IconButton(
            onClick = { state.apply(BlockOps.removeItem(state.model(), index)); push(true) },
            modifier = Modifier.size(40.dp).alpha(if (focused) 1f else 0f),
            enabled = focused,
        ) { Icon(Icons.Outlined.Close, "Remove item", Modifier.size(18.dp), tint = scheme.onSurfaceVariant) }
    }
}

/** Returns null when nothing changed, else whether it was a structural change. */
private fun onCheckChanged(state: EditorState, index: Int, b: UiBlock, v: TextFieldValue): Boolean? {
    val old = b.value
    if (!v.text.startsWith(ZW)) {
        if (old.text.startsWith(ZW) && v.text == old.text.substring(1)) {
            // Backspace at the start of the item.
            state.apply(BlockOps.backspaceAtStart(state.model(), index))
            return true
        }
        // The marker was replaced (e.g. select-all + type): put it back.
        b.value = TextFieldValue(ZW + v.text, TextRange(v.selection.start + 1, v.selection.end + 1))
        return false
    }
    val text = v.text.substring(1)
    if ('\n' in text) {
        state.apply(BlockOps.checkTextChanged(state.model(), index, text, v.selection.start - 1))
        return true
    }
    // Keep the cursor after the invisible marker.
    val sel = TextRange(v.selection.start.coerceAtLeast(1), v.selection.end.coerceAtLeast(1))
    state.link = if (v.text == old.text && sel.collapsed) Links.at(text, sel.start - 1) else null
    b.value = v.copy(selection = sel)
    if (v.text == old.text && sel != old.selection) state.noteCaret()
    return if (v.text != old.text) false else null
}

/**
 * A tap on a field that doesn't have the keyboard yet puts the cursor where the finger was BEFORE the field gets
 * focus. Left to itself the field first scrolls the screen to its old cursor (often the end of a long note) and only
 * then moves the cursor to the tap, so the note jumped to the bottom. Fields that have focus handle taps themselves;
 * drags (scrolling) and long presses (selecting) are left alone.
 */
private fun Modifier.tapPlacesCursor(state: EditorState, b: UiBlock): Modifier = pointerInput(b) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (b.hasFocus) return@awaitEachGesture
        var up: PointerInputChange? = null
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (ev.changes.size > 1 || c.isConsumed) break
                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                if (!c.pressed) {
                    up = c
                    break
                }
            }
        }
        val tap = up ?: return@awaitEachGesture
        val layout = b.layout ?: return@awaitEachGesture
        tap.consume()
        val min = if (b.isCheck) 1 else 0
        val offset = layout.getOffsetForPosition(tap.position).coerceIn(min, b.value.text.length)
        b.value = b.value.copy(selection = TextRange(offset))
        state.focusRequest = b.key
    }
}

/**
 * Scrolls the note so the cursor of the focused block is on screen (above the keyboard), with a little room
 * around it. Does nothing when it already is.
 */
private suspend fun EditorState.scrollToCaret(scroll: ScrollState, viewport: Int, content: LayoutCoordinates?, margin: Float) {
    val b = blocks.getOrNull(focused) ?: return
    if (!b.hasFocus || viewport <= 0) return
    val layout = b.layout ?: return
    val field = b.coords?.takeIf { it.isAttached } ?: return
    val box = content?.takeIf { it.isAttached } ?: return
    val offset = b.value.selection.end.coerceIn(0, layout.layoutInput.text.length)
    val rect = layout.getCursorRect(offset)
    val top = box.localPositionOf(field, Offset(0f, rect.top)).y
    val bottom = box.localPositionOf(field, Offset(0f, rect.bottom)).y
    val m = margin.coerceAtMost(viewport / 4f)
    val target = when {
        top < scroll.value + m -> top - m
        bottom > scroll.value + viewport - m -> bottom - viewport + m
        else -> return
    }.toInt().coerceIn(0, scroll.maxValue)
    if (kotlin.math.abs(target - scroll.value) > viewport) scroll.animateScrollTo(target) else scroll.scrollTo(target)
}
