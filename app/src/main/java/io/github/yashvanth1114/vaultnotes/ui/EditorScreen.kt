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
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FilterList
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
import io.github.yashvanth1114.vaultnotes.data.Sections
import io.github.yashvanth1114.vaultnotes.data.WebNames
import io.github.yashvanth1114.vaultnotes.data.WebSites
import io.github.yashvanth1114.vaultnotes.system.WebOpen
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
import androidx.compose.runtime.collectAsState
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
import io.github.yashvanth1114.vaultnotes.data.ListFilter
import io.github.yashvanth1114.vaultnotes.data.NameLists
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.isMedia
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.TextParts
import io.github.yashvanth1114.vaultnotes.data.WheelMath
import io.github.yashvanth1114.vaultnotes.ui.theme.LocalDark
import io.github.yashvanth1114.vaultnotes.ui.theme.noteBackground
import io.github.yashvanth1114.vaultnotes.share.TextFormats
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelChildren
import java.io.File

/** Checklist fields and later parts of a long text start with this invisible character, so a backspace at the start can be noticed. */
private const val ZW = '​'

@Stable
private class UiBlock(
    val key: Long, val source: Block, value: TextFieldValue, done: Boolean, spans: List<Span>,
    /** The text goes on from the block above (see [TextParts]). */
    val isPart: Boolean = false,
) {
    val isCheck = source is Block.Check
    /** 1 when the field starts with [ZW], which is not part of the text. */
    val pre = if (isCheck || isPart) 1 else 0
    /** A picture or random picker: no text of its own. */
    val isImage = source.isMedia
    var value by mutableStateOf(value)
    var done by mutableStateOf(done)
    var spans by mutableStateOf(spans)
    val focus = FocusRequester()
    /** Set by the field: where its text is laid out, so a tap or the cursor can be found on screen. */
    var layout: TextLayoutResult? = null
    var coords: LayoutCoordinates? = null
    var hasFocus by mutableStateOf(false)
    val text: String get() = if (pre == 1) value.text.removePrefix(ZW.toString()) else value.text
    /** Cursor position in [text]. */
    val cursor: Int get() = (value.selection.start - pre).coerceAtLeast(0)
    /** Selection end in [text]. */
    val selectionEnd: Int get() = (value.selection.end - pre).coerceAtLeast(0)
    /** The selection in [text], start before end. */
    val selected: TextRange get() = TextRange(minOf(cursor, selectionEnd), maxOf(cursor, selectionEnd))

    private var made: Block? = null
    private var madeFrom: Triple<AnnotatedString, Boolean, List<Span>>? = null

    /** The same object as last time when nothing changed: a letter typed in one block costs nothing for the others. */
    fun toBlock(): Block {
        val from = madeFrom
        made?.let { if (from != null && from.first === value.annotatedString && from.second == done && from.third === spans) return it }
        return make().also { made = it; madeFrom = Triple(value.annotatedString, done, spans) }
    }

    private fun make(): Block = when (source) {
        is Block.Image, is Block.Wheel -> source
        is Block.Check -> Block.Check(text, done, SpanOps.clean(spans, text.length))
        is Block.Text -> Block.Text(text, SpanOps.clean(spans, text.length))
    }
}

/** Which names are drawn as links: all, or those [index] knows. */
private data class NameTest(val index: Sections.Index?) {
    fun has(name: String) = index == null || index.find(name).isNotEmpty()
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
    /** The web page the note's names and codes open ([Note.site]). */
    var site by mutableStateOf(note.site)

    /** Names open the note, or the part of a note, about them ([Note.sections]); [index] = those there are. */
    var sections by mutableStateOf(note.sections)
    var index by mutableStateOf<Sections.Index?>(null)
    /** Which names are links: all of them with a [site], else those that [index] knows. Null = none. */
    val names: NameTest? by derivedStateOf { if (site != null) NameTest(null) else if (sections) index?.let { NameTest(it) } else null }

    /** The link at [offset] of [b]'s text: a written address, a word linked to a page, or a name that opens a note or [site]. */
    fun linkAt(b: UiBlock, offset: Int): Links.Link? {
        val text = b.text
        Links.at(text, offset)?.let { return it }
        fun link(start: Int, end: Int, name: String, page: WebSites.Page) = Links.Link(
            start, end, page.address, page.address, false, name,
            if (page.direct) WebSites.host(page.address) else "Search in " + WebSites.host(site.orEmpty()),
        )
        fun named(start: Int, end: Int, name: String, notes: List<Sections.Target>): Links.Link? {
            val page = site?.let { WebSites.page(it, name) }
            if (page == null && notes.isEmpty()) return null
            val places = listOfNotNull(
                notes.map { it.note }.distinct().let { if (it.isEmpty()) null else if (it.size == 1) it[0] else "${it.size} notes" },
                page?.let { link(start, end, name, it).where },
            )
            return Links.Link(start, end, page?.address ?: name, page?.address.orEmpty(), false, name, places.joinToString(" · "), notes)
        }
        SpanOps.links(b.spans).firstOrNull { offset in it.start..it.end }?.let { s ->
            if (s.ref != null) {
                // Linked to a note: opens at once, unless there is a web page to choose as well.
                if (site == null) return null
                val word = text.substring(s.start.coerceAtMost(text.length), s.end.coerceAtMost(text.length))
                return named(s.start, s.end, WebNames.fullName(word, model(), blocks.indexOf(b).coerceAtLeast(0), s.start), listOf(Sections.Target(s.ref, index?.titleOf(s.ref) ?: "Linked note")))
            }
            val to = s.web ?: return null
            val page = WebSites.open(to, site) ?: return null
            val name = if (WebSites.address(to) != null) text.substring(s.start.coerceAtMost(text.length), s.end.coerceAtMost(text.length)) else to
            return link(s.start, s.end, name, page)
        }
        if (names == null) return null
        val n = WebNames.find(text, b.isCheck).firstOrNull { offset in it.start..it.end } ?: return null
        val name = WebNames.fullName(n.text, model(), blocks.indexOf(b).coerceAtLeast(0), n.start)
        val notes = if (sections) index?.let { i -> i.find(name).ifEmpty { i.find(n.text) } }.orEmpty() else emptyList()
        return named(n.start, n.end, name, notes)
    }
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
        val sel = b.selected
        if (sel.collapsed || b.text.substring(sel.min, sel.max) != copied) return null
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
    fun load(list: List<Block>, focus: Int?, cursor: Int, cursorEnd: Int = cursor) =
        loadParts(TextParts.split(list, focus, cursor, cursorEnd))

    /**
     * Set for one [load]: the checklist item that gets the cursor takes over this block's field. Otherwise the field being
     * typed in goes away, and the keyboard closes and opens again with every Enter, losing the letters typed meanwhile.
     */
    var keepField: UiBlock? = null

    private fun loadParts(at: TextParts.At) {
        val keep = keepField?.takeIf { it.isCheck && it.hasFocus }
        keepField = null
        val (list, focus, cursor, cursorEnd) = at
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
                    if (list.getOrNull(i - 1) is Block.Text) UiBlock(nextKey++, b, TextFieldValue(ZW + b.text, TextRange(s + 1, e + 1)), false, b.spans, isPart = true)
                    else UiBlock(nextKey++, b, TextFieldValue(b.text, TextRange(s, e)), false, b.spans)
                }
                is Block.Check -> {
                    val (s, e) = range(b.text)
                    val key = if (i == focus && keep != null) keep.key else nextKey++
                    UiBlock(key, b, TextFieldValue(ZW + b.text, TextRange(s + 1, e + 1)), b.done, b.links)
                        .also { if (key == keep?.key) it.hasFocus = true }
                }
                is Block.Image, is Block.Wheel -> UiBlock(nextKey++, b, TextFieldValue(), false, emptyList())
            }
        }
        if (focus != null) {
            focused = focus
            focusRequest = blocks.getOrNull(focus)?.takeIf { !it.isImage }?.key
        }
    }

    fun apply(edit: BlockOps.Edit) = load(edit.blocks, edit.focus, edit.cursor)

    /** The blocks as edited (long texts in parts): indexes and offsets are those of [blocks]. */
    fun model(): List<Block> = blocks.map { it.toBlock() }

    /** The blocks as saved. */
    fun saved(): List<Block> = TextParts.join(model())

    /** The blocks as saved with a place in them: what [BlockOps] works on. */
    fun whole(index: Int?, cursor: Int = 0): TextParts.At = TextParts.joinAt(model(), index, cursor)

    /** Edits the note's structure at block [index] ([op] gets the blocks as saved). */
    fun change(index: Int, cursor: Int = 0, op: (List<Block>, Int, Int) -> BlockOps.Edit) =
        whole(index, cursor).let { apply(op(it.blocks, it.index!!, it.cursor)) }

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

private fun spanStyle(style: Style, dark: Boolean, linkColor: Color): SpanStyle = when (style) {
    Style.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    Style.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    Style.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    Style.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
    Style.HIGHLIGHT -> SpanStyle(background = if (dark) Color(0x80B8860B) else Color(0xFFFFE866))
    Style.BIG -> SpanStyle(fontSize = 1.35.em, fontWeight = FontWeight.SemiBold)
    Style.LINK -> SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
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
    private val names: NameTest? = null,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val len = text.length
        val ranges = spans.mapNotNull {
            val s = it.start.coerceIn(0, len); val e = it.end.coerceIn(0, len)
            if (e > s) AnnotatedString.Range(spanStyle(it.style, dark, linkColor), s, e) else null
        } + linkRanges(text.text, linkColor) + nameRanges(text.text, false, linkColor, names) + find.styles(len)
        return TransformedText(AnnotatedString(text.text, spanStyles = ranges), OffsetMapping.Identity)
    }

    override fun equals(other: Any?) =
        other is SpanTransformation && other.spans == spans && other.dark == dark && other.linkColor == linkColor && other.find == find && other.names == names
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

/** Names that open a note or the note's web page ([item]: a checklist item's text). */
private fun nameRanges(text: String, item: Boolean, color: Color, names: NameTest?): List<AnnotatedString.Range<SpanStyle>> {
    if (names == null) return emptyList()
    val lead = if (text.startsWith(ZW)) 1 else 0
    val style = SpanStyle(color = color, textDecoration = TextDecoration.Underline)
    return WebNames.find(text.substring(lead), item).filter { names.has(it.text) }.map { AnnotatedString.Range(style, it.start + lead, it.end + lead) }
}

/** Checklist items: links ([names] = names linked to notes) and find hits only. */
private class LinkTransformation(
    private val color: Color, private val find: FindMarks = FindMarks.NONE, private val names: List<Span> = emptyList(),
    private val web: NameTest? = null,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val len = text.length
        val linked = names.mapNotNull {
            val s = it.start.coerceIn(0, len); val e = it.end.coerceIn(0, len)
            if (e > s) AnnotatedString.Range(spanStyle(Style.LINK, false, color), s, e) else null
        }
        return TransformedText(AnnotatedString(text.text, spanStyles = linkRanges(text.text, color) + nameRanges(text.text, true, color, web) + linked + find.styles(len)), OffsetMapping.Identity)
    }

    override fun equals(other: Any?) = other is LinkTransformation && other.color == color && other.find == find && other.names == names && other.web == web
    override fun hashCode() = (color.hashCode() * 31 + find.hashCode()) * 31 + names.hashCode()
}

/** Bar shown when a link in the note is tapped. */
@Composable
private fun LinkBar(link: Links.Link, onNote: () -> Unit, onOpen: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        // A name that leads to a note has one button more: they go under the name.
        val wide = link.notes.isNotEmpty()
        @Composable
        fun buttons() {
            if (wide) TextButton(onClick = onNote) { Text("Open note") }
            if (link.target.isNotEmpty()) TextButton(onClick = onOpen) { Text(if (wide) "Web page" else "Open") }
            TextButton(onClick = onCopy) { Text("Copy") }
            IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, "Share link", tint = scheme.onSecondaryContainer) }
        }
        Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
            Icon(
                if (link.isEmail) Icons.Outlined.Email else Icons.Outlined.Link, null,
                tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    link.shown, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSecondaryContainer,
                )
                link.where?.let {
                    Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = scheme.onSecondaryContainer.copy(alpha = .75f))
                }
            }
            if (!wide) buttons()
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close", Modifier.size(18.dp), tint = scheme.onSecondaryContainer) }
        }
        if (wide) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) { buttons() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: AppViewModel) {
    val session = vm.editor ?: return
    // A linked note opens in this same screen: start afresh (scroll, menus, find bar) for every opened note.
    key(session) { Editor(vm, session) }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(vm: AppViewModel, session: EditorSession) {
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
        vm.editDraft { it.copy(title = state.title.text, blocks = state.saved()) }
    }

    fun insertImage(img: Block.Image) {
        val i = state.focused.takeIf { it in state.blocks.indices }
        val at = state.whole(i, i?.let { state.blocks[it].cursor } ?: 0)
        state.apply(BlockOps.insertImage(at.blocks, at.index, at.cursor, img))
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

    // ---- names linked to other notes
    var linkMenu by remember { mutableStateOf(false) }
    var chooseLists by remember { mutableStateOf<List<ListChoice>?>(null) }
    var linkFor by remember { mutableStateOf<NameLists.Entry?>(null) }
    var review by remember { mutableStateOf<List<LinkRow>?>(null) } // links to check before they are made
    var missing by remember { mutableStateOf<NameLists.Entry?>(null) }
    var siteDialog by remember { mutableStateOf(false) }
    var webLinkFor by remember { mutableStateOf<NameLists.Entry?>(null) }
    var browserDialog by remember { mutableStateOf(false) }
    var chooseNote by remember { mutableStateOf<Links.Link?>(null) } // a name that several notes are about
    LaunchedEffect(session, state.sections) { if (state.sections || state.site != null) state.index = vm.sectionsOfOtherNotes() }
    val prefs by vm.prefs.collectAsState()
    var flash by remember { mutableStateOf<FindInNote.Hit?>(null) }
    // Filter by lists: on = the names that fit are marked, with the same bar and arrows as "Find in note".
    var filterOn by remember { mutableStateOf(session.filter != null) }
    var filterSheet by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var filterChoice by remember { mutableStateOf(session.filter ?: ListFilter.Choice()) }
    var otherLists by remember { mutableStateOf<List<ListFilter.Category>>(emptyList()) }
    /** Just back from a linked note: stay where it was left, until the owner moves on. */
    var filterStill by remember { mutableStateOf(filterOn) }
    val filter by remember(state) {
        derivedStateOf { if (filterOn || filterSheet) ListFilter.of(state.title.text, state.model(), otherLists) else null }
    }
    LaunchedEffect(filterOn || filterSheet) { if (filterOn || filterSheet) otherLists = vm.listsOfOtherNotes() }
    LaunchedEffect(filterOn, filterChoice) { session.filter = filterChoice.takeIf { filterOn } }
    var wheelAt by remember { mutableStateOf<Long?>(null) } // key of the random picker that is open
    var wheelFilter by remember { mutableStateOf<Boolean?>(false) } // it picks from the filter's names; null = ask

    fun setLink(e: NameLists.Entry, ref: NoteRef?) {
        val b = state.blocks.getOrNull(e.block) ?: return
        if (e.end > b.text.length || b.text.substring(e.start, e.end) != e.text) return
        b.spans = if (ref == null) SpanOps.unlink(b.spans, e.start, e.end) else SpanOps.link(b.spans, e.start, e.end, ref)
    }

    fun openLink(e: NameLists.Entry, ref: NoteRef) = vm.openLink(ref, e.text, scroll.value) { missing = e }

    /** Opens the note a name in the bar leads to. */
    fun openTarget(l: Links.Link, t: Sections.Target) {
        vm.openLink(t.ref, l.shown, scroll.value) { vm.tell("That note isn't here any more") }
    }

    fun tapLink(b: UiBlock, link: Span) {
        val end = link.end.coerceAtMost(b.text.length)
        openLink(NameLists.Entry(state.blocks.indexOf(b), link.start, end, b.text.substring(link.start.coerceAtMost(end), end)), link.ref ?: return)
    }

    /** What a link made now covers: the selected words, else the link the cursor is in, else the name on its line. */
    fun linkSpot(): NameLists.Entry? {
        val b = state.blocks.getOrNull(state.focused)?.takeIf { !it.isImage } ?: return null
        val from = minOf(b.cursor, b.selectionEnd)
        val to = maxOf(b.cursor, b.selectionEnd)
        if (to > from) {
            val words = b.text.substring(from, to)
            val t = words.trim()
            if (t.isEmpty() || '\n' in t) return null
            val at = from + words.indexOf(t)
            return NameLists.Entry(state.focused, at, at + t.length, t)
        }
        SpanOps.links(b.spans).firstOrNull { from in it.start..it.end }?.let {
            return NameLists.Entry(state.focused, it.start, it.end, b.text.substring(it.start, it.end))
        }
        // One of several names on the line ("Virat-Kohli/ Jasprit-Bumrah"), when names open a web page.
        if (state.names != null) WebNames.find(b.text, b.isCheck).firstOrNull { from in it.start..it.end }?.let {
            return NameLists.Entry(state.focused, it.start, it.end, it.text)
        }
        return NameLists.nameAt(state.model(), state.focused, from)
    }

    /** Every list in the note; the one the cursor is in (or on the heading of) is ticked. */
    fun listChoices(): List<ListChoice> {
        val model = state.model()
        val b = state.blocks.getOrNull(state.focused)?.takeIf { !it.isImage }
        val here = if (b == null) emptyList() else NameLists.at(model, state.focused, b.cursor)
        return NameLists.all(model).map { ListChoice(it, NameLists.heading(model, it), it == here) }
    }

    /** Looks for the notes of all names in [list]; nothing is linked before the owner has checked them ([ReviewLinksDialog]). */
    fun linkList(list: List<NameLists.Entry>) {
        scope.launch {
            val refs = list.map { e -> SpanOps.links(state.blocks[e.block].spans).firstOrNull { it.start < e.end && it.end > e.start }?.ref }
            var entries = list
            var found = vm.matchNames(list.mapIndexed { i, e -> e.text to refs[i] })
            // "Virat Kohli - batsman": nothing (sure) by that name, so try the part before the remark.
            val shorter = list.indices.filter {
                (found[it].match == NoteLinks.Match.None || found[it].match == NoteLinks.Match.Guess) && NameLists.shortName(list[it].text) != null
            }
            if (shorter.isNotEmpty()) {
                entries = list.mapIndexed { i, e ->
                    if (i !in shorter) e else NameLists.shortName(e.text)!!.let { e.copy(end = e.start + it.length, text = it) }
                }
                val again = vm.matchNames(shorter.map { entries[it].text to null })
                found = found.toMutableList().also { f -> shorter.forEachIndexed { k, i -> f[i] = again[k] } }
            }
            review = entries.mapIndexed { i, e ->
                val m = found[i]
                // A link whose note is gone counts as no link.
                val now = refs[i].takeIf { m.match == null }
                LinkRow(e, m.match, now, (m.match as? NoteLinks.Match.One)?.ref ?: now, m.note)
            }
        }
    }

    fun addWheel() {
        val b = state.blocks.getOrNull(state.focused)
        val at = state.whole(state.focused.takeIf { b != null }, b?.cursor ?: 0)
        val edit = BlockOps.insertWheel(at.blocks, at.index, at.cursor)
        val added = edit.blocks.firstOrNull { w -> w is Block.Wheel && at.blocks.none { it === w } }
        state.load(edit.blocks, null, 0)
        state.focused = -1
        push(true)
        wheelAt = state.blocks.firstOrNull { it.source === added }?.key
        wheelFilter = if (filterOn) null else false
    }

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
        val sel = b.selected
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
        val sel = b.selected
        val r = ListOps.toggle(b.text, b.spans, sel.min, sel.max, numbered)
        b.value = b.field(r.text, r.cursor)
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
            if (filterOn) filter?.stops(filterChoice).orEmpty() // each name counts once
            else if (!finding || findText.isBlank()) emptyList()
            else FindInNote.find(findText, state.title.text, state.blocks.map { if (it.isImage) null else it.text })
        }
    }
    /** Every place of the filter's names: all are marked, also where the arrows don't stop. */
    val filterMarks by remember(state) { derivedStateOf { if (filterOn) filter?.hits(filterChoice).orEmpty() else emptyList() } }
    val currentHit = hits.getOrNull(findAt.coerceIn(0, (hits.size - 1).coerceAtLeast(0)))
    val hitBg = scheme.tertiaryContainer
    val hitCurrentBg = scheme.tertiary
    val hitCurrentFg = scheme.onTertiary
    fun marksFor(block: Int): FindMarks {
        flash?.let { if (!finding && !filterOn) return if (it.block == block) FindMarks(listOf(it.range), it.range, hitBg, hitCurrentBg, hitCurrentFg) else FindMarks.NONE }
        if ((!finding && !filterOn) || hits.isEmpty()) return FindMarks.NONE
        val mine = (if (filterOn) filterMarks else hits).filter { it.block == block }
        if (mine.isEmpty()) return FindMarks.NONE
        return FindMarks(mine.map { it.range }, currentHit?.takeIf { it.block == block }?.range, hitBg, hitCurrentBg, hitCurrentFg)
    }
    // Opened from the search results: the find bar starts filled in at the closest match, without the keyboard.
    var keepFindAt by remember { mutableStateOf(false) }
    var findQuietly by remember { mutableStateOf(false) }
    fun closeFind() { finding = false; findText = "" }
    BackHandler(enabled = finding) { closeFind() }
    BackHandler(enabled = filterOn) { filterOn = false }
    fun stepTo(i: Int) { filterStill = false; findAt = i }
    // A new search starts at the first hit at or after the cursor.
    LaunchedEffect(findText) {
        if (keepFindAt) { keepFindAt = false; return@LaunchedEffect }
        val c = state.caret()
        findAt = if (c == null) 0 else FindInNote.startAt(hits, c.block, c.start)
    }
    LaunchedEffect(finding) {
        if (findQuietly) { findQuietly = false; return@LaunchedEffect }
        if (finding) { withFrameNanos { }; runCatching { findFocus.requestFocus() } }
    }
    /** Scrolls [h] on screen (a third from the top). False when the block isn't laid out yet. */
    suspend fun showHit(h: FindInNote.Hit, animate: Boolean = true): Boolean {
        if (h.block == FindInNote.TITLE) { if (animate) scroll.animateScrollTo(0) else scroll.scrollTo(0); return true }
        val b = state.blocks.getOrNull(h.block) ?: return true
        val layout = b.layout ?: return false
        val field = b.coords?.takeIf { it.isAttached } ?: return false
        val box = content[0]?.takeIf { it.isAttached } ?: return false
        if (viewport <= 0) return false
        val at = (h.range.first + b.pre).coerceIn(0, (layout.layoutInput.text.length - 1).coerceAtLeast(0))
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
        if (filterOn && filterStill) return@LaunchedEffect
        withFrameNanos { }
        showHit(h)
    }
    // Opened from the search results: open the find bar with the search, all hits marked (closest first, n/m with
    // arrows), and go to the closest match.
    LaunchedEffect(session) {
        val q = session.jumpTo ?: return@LaunchedEffect
        session.jumpTo = null
        val texts = state.blocks.map { if (it.isImage) null else it.text }
        val all = FindInNote.find(q, state.title.text, texts)
        if (all.isEmpty()) return@LaunchedEffect
        val best = FindInNote.best(q, state.title.text, texts)
        keepFindAt = true
        findQuietly = true
        findText = q
        finding = true
        findAt = all.indexOfFirst { best != null && it.block == best.block && it.range.first == best.range.first }.coerceAtLeast(0)
        val h = all[findAt]
        for (i in 0 until 60) { // wait (up to ~1 s) for the note to be laid out
            withFrameNanos { }
            if (showHit(h, animate = false)) break
        }
    }

    // Opened by a linked name: go to the place it leads to and mark it for a moment.
    LaunchedEffect(session) {
        val (ref, name) = session.linkedFrom ?: return@LaunchedEffect
        session.linkedFrom = null
        val h = NoteLinks.locate(ref, name, state.title.text, state.model()) ?: return@LaunchedEffect
        flash = h
        for (i in 0 until 60) {
            withFrameNanos { }
            if (showHit(h, animate = false)) break
        }
        delay(2000)
        flash = null
    }
    // Back from a linked note: scroll to where this note was left.
    LaunchedEffect(session) {
        val to = session.scroll?.takeIf { it > 0 } ?: return@LaunchedEffect
        session.scroll = null
        for (i in 0 until 60) { // until the note is laid out and long enough
            withFrameNanos { }
            if (viewport > 0 && scroll.maxValue != Int.MAX_VALUE) {
                scroll.scrollTo(to)
                if (scroll.value >= to) break
            }
        }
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
            if (filterOn) TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg),
                navigationIcon = { IconButton(onClick = { filterOn = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Close filter") } },
                title = {
                    val f = filter
                    val n = f?.matches(filterChoice)?.size ?: 0
                    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Change filter") { filterSheet = true }) {
                        Text(f?.label(filterChoice).orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (n == 1) "1 name" else "$n names", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (hits.isNotEmpty()) Text(
                        "${findAt.coerceIn(0, hits.size - 1) + 1}/${hits.size}",
                        style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = { stepTo((findAt.coerceIn(0, hits.size - 1) - 1 + hits.size) % hits.size) }, enabled = hits.size > 1) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "Previous name")
                    }
                    IconButton(onClick = { stepTo((findAt.coerceIn(0, hits.size - 1) + 1) % hits.size) }, enabled = hits.size > 1) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "Next name")
                    }
                    IconButton(onClick = { filterSheet = true }) { Icon(Icons.Outlined.FilterList, "Change filter") }
                },
            ) else if (finding) TopAppBar(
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
                    ) else IconButton(onClick = { closeFind(); filterSheet = true }) { Icon(Icons.Outlined.FilterList, "Filter by lists") }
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
                        DropdownMenuItem(
                            text = { Text("Filter by lists") },
                            leadingIcon = { Icon(Icons.Outlined.FilterList, null) },
                            onClick = { menu = false; filterSheet = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Copy all text") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            enabled = !note.isBlank,
                            onClick = {
                                menu = false
                                val whole = session.note.copy(title = state.title.text, blocks = state.saved())
                                val copied = copyAll(ctx, whole, hidden = session.vault || note.locked)
                                // Android 13+ shows its own "copied" message.
                                if (!copied) vm.tell("This note is too long to copy. Share it as a file instead.")
                                else if (Build.VERSION.SDK_INT < 33) vm.tell("Text copied")
                            },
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
                        onNote = { l.notes.singleOrNull()?.let { openTarget(l, it) } ?: run { chooseNote = l } },
                        onOpen = {
                            when (vm.openWeb(ctx, l.target)) {
                                WebOpen.Result.OPENED -> Unit
                                // The chosen browser is gone or can't open private pages any more: choose again, never open it openly.
                                WebOpen.Result.NO_PRIVATE -> browserDialog = true
                                WebOpen.Result.NO_APP ->
                                    if (prefs.browser != null && !l.isEmail) browserDialog = true
                                    else android.widget.Toast.makeText(ctx, "No app here can open this link", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCopy = {
                            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                            cm.setPrimaryClip(android.content.ClipData.newPlainText(if (l.isEmail) "E-mail address" else if (l.target.isEmpty()) "Name" else "Link", l.text))
                            // Android 13+ shows its own "copied" message.
                            if (Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(ctx, if (l.target.isEmpty()) "Name copied" else "Link copied", android.widget.Toast.LENGTH_SHORT).show()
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
                            val sel = b.selected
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
                        IconButton(onClick = { imageMenu = true }) { Icon(Icons.Outlined.AddCircleOutline, "Add picture or random picker") }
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
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Random picker") },
                                leadingIcon = { Icon(Icons.Outlined.Casino, null) },
                                onClick = { imageMenu = false; addWheel() },
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { linkMenu = true }) { Icon(Icons.Outlined.Link, "Links") }
                        DropdownMenu(linkMenu, { linkMenu = false }) {
                            val spot = linkSpot()
                            val lists = listChoices()
                            // The cursor's list, or the only one: one tap links it.
                            val direct = lists.firstOrNull { it.ticked } ?: lists.singleOrNull()
                            val link = spot?.let { s -> SpanOps.links(state.blocks[s.block].spans).firstOrNull { it.start < s.end && it.end > s.start } }
                            val linked = link != null
                            DropdownMenuItem(
                                text = {
                                    if (spot == null) Text("Tap or select a name first")
                                    else Text(if (link?.ref != null) "Change link of “${spot.text}”" else "Link “${spot.text}” to a note", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                leadingIcon = { Icon(Icons.Outlined.Link, null) },
                                enabled = spot != null,
                                onClick = { linkMenu = false; linkFor = spot },
                            )
                            if (spot != null) DropdownMenuItem(
                                text = {
                                    Text(if (link?.web != null) "Change web page of “${spot.text}”" else "Link “${spot.text}” to a web page", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                leadingIcon = { Icon(Icons.Outlined.Language, null) },
                                onClick = { linkMenu = false; webLinkFor = spot },
                            )
                            if (linked) DropdownMenuItem(
                                text = { Text("Remove link") },
                                leadingIcon = { Icon(Icons.Outlined.LinkOff, null) },
                                onClick = { linkMenu = false; setLink(spot!!, null); push(true) },
                            )
                            if (direct != null || lists.isEmpty()) DropdownMenuItem(
                                text = {
                                    Text(
                                        if (direct == null) "No list in this note to link"
                                        else "Link all names in ${direct.heading?.let { "“$it”" } ?: "this list"} (${direct.names.size})",
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.PlaylistAddCheck, null) },
                                enabled = direct != null,
                                onClick = { linkMenu = false; if (direct != null) linkList(direct.names) },
                            )
                            if (lists.size > 1) DropdownMenuItem(
                                text = { Text("Choose lists to link…") },
                                leadingIcon = { Icon(Icons.Outlined.Checklist, null) },
                                onClick = { linkMenu = false; chooseLists = lists },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (state.site == null && !state.sections) "Let all names open…"
                                        else "Names open " + listOfNotNull(if (state.sections) "my notes" else null, state.site?.let { WebSites.host(it) }).joinToString(" + "),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.TravelExplore, null) },
                                onClick = { linkMenu = false; siteDialog = true },
                            )
                        }
                    }
                    IconToggleButton(checked = formatBar, onCheckedChange = { formatBar = it }) {
                        Icon(Icons.Outlined.TextFormat, "Text format", tint = if (formatBar) scheme.primary else scheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { colorSheet = true }) { Icon(Icons.Outlined.Palette, "Colour") }
                    val count = note.textLength + note.title.length
                    Text(
                        (if (note.id == 0L) "New" else friendlyDate(ctx, note.updated)) + " · $count",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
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
                    visualTransformation = if (finding || filterOn || flash != null) FindTransformation(marksFor(FindInNote.TITLE)) else VisualTransformation.None,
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
                        b.source is Block.Image -> ImageBlockView(vm, b.source) { viewing = index }
                        b.source is Block.Wheel -> {
                            val count by remember(b, index) {
                                derivedStateOf {
                                    val names = b.source.items ?: NameLists.near(state.model(), index).map { it.text }
                                    names.size to if (b.source.once) WheelMath.left(names, b.source.picked) { it }.size else null
                                }
                            }
                            WheelCard(count.first, b.source.items != null, count.second) { wheelAt = b.key; wheelFilter = if (filterOn) null else false }
                        }
                        b.isCheck -> CheckRow(state, index, b, bodyStyle, marksFor(index), { l -> tapLink(b, l) }) { s -> push(s) }
                        else -> TextBlock(
                            state, index, b, bodyStyle, dark,
                            showHint = state.blocks.size == 1, goesOn = state.blocks.getOrNull(index + 1)?.isPart == true, find = marksFor(index), onLink = { l -> tapLink(b, l) }, push = { s -> push(s) },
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

    linkFor?.let { e ->
        LinkDialog(vm, e.text, onPick = { ref, _ -> linkFor = null; setLink(e, ref); push(true) }, onDismiss = { linkFor = null })
    }
    if (browserDialog) BrowserDialog(vm) { browserDialog = false }
    vm.refusedPage?.let { page ->
        NotPrivateDialog(
            vm,
            onOpen = {
                vm.refusedPage = null
                if (vm.openWeb(ctx, page, sure = true) != WebOpen.Result.OPENED) browserDialog = true
            },
            onDismiss = { vm.refusedPage = null },
        )
    }
    chooseNote?.let { l ->
        ChooseNoteDialog(l.shown, l.notes, onPick = { chooseNote = null; openTarget(l, it) }, onDismiss = { chooseNote = null })
    }
    if (siteDialog) {
        val names = remember { WebNames.all(state.model()).map { WebNames.words(it.text) }.distinctBy { it.lowercase() } }
        SiteDialog(
            vm, state.site, state.sections, names,
            onSave = { s, parts ->
                siteDialog = false
                state.site = s
                state.sections = parts
                state.link = null
                vm.editDraft { it.copy(site = s, sections = parts) }
            },
            onDismiss = { siteDialog = false },
        )
    }
    webLinkFor?.let { e ->
        val b = state.blocks.getOrNull(e.block)
        val now = remember(e) {
            b?.let { SpanOps.links(it.spans).firstOrNull { s -> s.web != null && s.start < e.end && s.end > e.start }?.web }
                ?: if (state.site == null) "" else WebNames.fullName(e.text, state.model(), e.block, e.start)
        }
        WebLinkDialog(
            vm, e.text, now, state.site,
            onSave = { web ->
                webLinkFor = null
                state.link = null
                if (b != null && e.end <= b.text.length && b.text.substring(e.start, e.end) == e.text) {
                    b.spans = SpanOps.linkWeb(b.spans, e.start, e.end, web)
                    push(true)
                }
            },
            onDismiss = { webLinkFor = null },
        )
    }
    if (filterSheet) filter?.let { f ->
        FilterSheet(
            f, filterChoice,
            onChoice = { filterChoice = it; stepTo(0); if (f.matches(it).isEmpty()) filterOn = false },
            onShow = { name ->
                filterSheet = false
                filterOn = true
                focusManager.clearFocus() // no keyboard over the marked names
                val all = f.stops(filterChoice)
                stepTo(if (name == null) 0 else all.indexOf(f.hits(filterChoice, name).firstOrNull()).coerceAtLeast(0))
            },
            onDismiss = { filterSheet = false },
        )
    }
    chooseLists?.let { l ->
        ChooseListsDialog(l, onLink = { chooseLists = null; linkList(it) }, onDismiss = { chooseLists = null })
    }
    review?.let { r ->
        ReviewLinksDialog(
            vm, r,
            onLink = { rows ->
                review = null
                rows.forEach { setLink(it.entry, it.ref) }
                push(true)
                val n = rows.count { it.ref != null }
                vm.tell(if (n == 0) "Links removed" else if (n == 1) "1 name linked" else "$n names linked")
            },
            onDismiss = { review = null },
        )
    }
    missing?.let { e ->
        MissingLinkDialog(
            e.text,
            onRelink = { missing = null; linkFor = e },
            onUnlink = { missing = null; setLink(e, null); push(true) },
            onDismiss = { missing = null },
        )
    }
    wheelAt?.let { k ->
        val index = state.blocks.indexOfFirst { it.key == k }
        val wheel = state.blocks.getOrNull(index)?.source as? Block.Wheel
        if (wheel == null) wheelAt = null
        else {
            val list = NameLists.near(state.model(), index)
            fun change(changed: Block.Wheel) {
                val blocks = state.model().toMutableList().also { it[index] = changed }
                state.load(blocks, null, 0)
                state.focused = -1
                push(true)
                wheelAt = state.blocks.firstOrNull { it.source === changed }?.key
            }
            val f = filter.takeIf { filterOn }
            /** The filter's names, each with a place in this note and its link if one of its places has one. */
            fun filtered() = f?.names(filterChoice).orEmpty().map { (key, name) ->
                val places = f!!.hits(filterChoice, key).map { NameLists.Entry(it.block, it.range.first, it.range.last + 1, name) }
                val refs = places.map { e -> SpanOps.links(state.blocks[e.block].spans).firstOrNull { it.start < e.end && it.end > e.start }?.ref }
                val i = refs.indexOfFirst { it != null }.coerceAtLeast(0)
                places[i] to refs[i]
            }
            if (wheelFilter == null && f != null) PickFromDialog(
                listName = if (wheel.items != null) "This picker's own entries" else NameLists.heading(state.model(), list)?.let { "$it list" } ?: "The list next to it",
                listSize = wheel.items?.size ?: list.size,
                filter = f.label(filterChoice), filterSize = f.matches(filterChoice).size,
                onPick = { wheelFilter = it }, onDismiss = { wheelAt = null },
            ) else if (wheelFilter == true && f != null) {
                val found = remember(f, filterChoice) { filtered() }
                WheelDialog(
                    entries = remember(found) { found.map { (e, ref) -> WheelEntry(e.text, ref) } },
                    own = false, listSize = found.size, filter = f.label(filterChoice),
                    once = wheel.once, picked = wheel.picked, onOnce = { change(wheel.copy(once = it)) }, onPicked = { change(wheel.copy(picked = it)) },
                    onItems = {},
                    onOpen = { w ->
                        wheelAt = null
                        found.firstOrNull { it.first.text == w.text }?.let { (e, ref) -> ref?.let { openLink(e, it) } }
                    },
                    onRemove = {}, onDismiss = { wheelAt = null },
                )
            } else WheelDialog(
                entries = wheel.items?.map { WheelEntry(it) } ?: list.map { e ->
                    WheelEntry(e.text, SpanOps.links(state.blocks[e.block].spans).firstOrNull { it.start < e.end && it.end > e.start }?.ref)
                },
                own = wheel.items != null,
                listSize = list.size,
                once = wheel.once, picked = wheel.picked, onOnce = { change(wheel.copy(once = it)) }, onPicked = { change(wheel.copy(picked = it)) },
                onItems = { change(wheel.copy(items = it)) },
                onOpen = { w ->
                    wheelAt = null
                    list.firstOrNull { it.text == w.text }?.let { e -> w.ref?.let { openLink(e, it) } }
                },
                onRemove = {
                    wheelAt = null
                    state.load(state.whole(index).let { BlockOps.removeItem(it.blocks, it.index!!) }.blocks, null, 0)
                    state.focused = -1
                    push(true)
                },
                onDismiss = { wheelAt = null },
            )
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
        onPick = { f -> shareSheet = false; vm.shareEditor(session.note.copy(title = state.title.text, blocks = state.saved()), f) },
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
                    state.change(index) { l, i, _ -> BlockOps.removeItem(l, i) }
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
    val at = state.focused.takeIf { it in state.blocks.indices }
    val (model, i, cursor) = state.whole(at, at?.let { state.blocks[it].cursor } ?: 0)
    val edit = when {
        i == null || model[i].isMedia -> {
            // Nothing focused: start a checklist item at the end.
            val base = if ((model.lastOrNull() as? Block.Text)?.text?.isEmpty() == true) model.dropLast(1) else model
            val list = base + Block.Check("")
            BlockOps.Edit(list, list.lastIndex, 0)
        }
        model[i] is Block.Check -> BlockOps.checkToText(model, i, cursor)
        else -> BlockOps.lineToCheck(model, i, cursor)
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
    state: EditorState, index: Int, b: UiBlock, style: TextStyle, dark: Boolean, showHint: Boolean, goesOn: Boolean,
    find: FindMarks, onLink: (Span) -> Unit, push: (Boolean) -> Unit,
) {
    // Parts of one long text follow each other without a gap.
    Box(Modifier.fillMaxWidth().padding(top = if (b.isPart) 0.dp else 2.dp, bottom = if (goesOn) 0.dp else 2.dp)) {
        if (showHint && b.value.text.isEmpty()) {
            Text("Start writing…", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f)))
        }
        ListsGoOn { BasicTextField(
            b.value,
            onValueChange = { v ->
                if (state.blocks.getOrNull(index) === b) onTextChanged(state, index, b, v)?.let { push(it) }
            },
            onTextLayout = { b.layout = it },
            textStyle = style,
            visualTransformation = SpanTransformation(
                if (b.pre == 0) b.spans else SpanOps.shift(b.spans, b.pre), dark, MaterialTheme.colorScheme.primary,
                if (b.pre == 0) find else find.shifted(b.pre), names = state.names,
            ),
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
                        state.typing = SpanOps.stylesAt(b.spans, b.cursor)
                        state.link = if (b.value.selection.collapsed) state.linkAt(b, b.cursor) else null
                        state.noteCaret()
                    }
                }
                .tapPlacesCursor(state, b, onLink),
        ) }
    }
}

/** [text] with the cursor at [cursor], as this block's field holds it. */
private fun UiBlock.field(text: String, cursor: Int) =
    if (pre == 0) TextFieldValue(text, TextRange(cursor)) else TextFieldValue(ZW + text, TextRange(cursor + 1))

/** Returns null when the text didn't change, else whether it was a structural change. */
private fun onTextChanged(state: EditorState, index: Int, b: UiBlock, field: TextFieldValue): Boolean? {
    val before = b.value.text.length
    val changed = onFieldChanged(state, index, b, field)
    // Grown too long for one field (a big paste, or line after line typed): cut it into parts.
    if (changed == false && b.text.length > TextParts.LONG) {
        val added = b.value.text.length - before
        val newLine = added == 1 && b.cursor > 0 && b.text[b.cursor - 1] == '\n'
        if ((added > 500 || newLine) && TextParts.split(listOf(b.toBlock())).blocks.size > 1) {
            state.load(state.model(), index, b.cursor, b.selectionEnd)
            return true
        }
    }
    return changed
}

private fun onFieldChanged(state: EditorState, index: Int, b: UiBlock, field: TextFieldValue): Boolean? {
    if (b.pre == 0) return if (textChanged(state, b, b.value, field) { b.value = it }) false else null
    // A later part of a long text: the same without the invisible character in front.
    if (!field.text.startsWith(ZW)) {
        if (field.text == b.text) {
            state.apply(TextParts.backspaceAtStart(state.model(), index))
            return true
        }
        // The character was replaced (e.g. select all + type): put it back.
        val old = TextFieldValue(b.text, b.selected)
        return if (textChanged(state, b, old, field) { b.value = b.field(it.text, it.selection.end) }) false else null
    }
    fun bare(v: TextFieldValue) = TextFieldValue(v.text.substring(1), TextRange((v.selection.start - 1).coerceAtLeast(0), (v.selection.end - 1).coerceAtLeast(0)))
    val new = bare(field)
    val changed = textChanged(state, b, bare(b.value), new) {
        // Keep the keyboard's own value (with the word being composed) unless the text was changed further.
        b.value = if (it === new) field.copy(selection = TextRange(field.selection.start.coerceAtLeast(1), field.selection.end.coerceAtLeast(1)))
        else b.field(it.text, it.selection.end)
    }
    return if (changed) false else null
}

/** The text of [b] goes from [old] to [v]; [set] stores it. Returns true when it changed. */
private fun textChanged(state: EditorState, b: UiBlock, old: TextFieldValue, v: TextFieldValue, set: (TextFieldValue) -> Unit): Boolean {
    if (v.text == old.text) {
        if (v.selection != old.selection) {
            // Only the cursor moved (a tap): on a link, offer Open / Copy / Share.
            state.link = if (v.selection.collapsed) state.linkAt(b, v.selection.start) else null
            if (v.selection.collapsed) state.typing = SpanOps.stylesAt(b.spans, v.selection.start)
        }
        set(v)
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
    set(nv)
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
        if (styled == null) {
            // Selected from the very start of a checklist item or part: without the invisible character.
            if (copied != null && copied.startsWith(ZW)) base.setClipEntry(ClipEntry(ClipData.newPlainText(data.description.label, copied.substring(1))))
            else base.setClipEntry(clipEntry)
            return
        }
        val rich = ClipData.newHtmlText(
            data.description.label ?: "Note text",
            RichText.toSpanned(styled.text, styled.spans),
            RichText.toHtml(styled.text, styled.spans),
        )
        base.setClipEntry(ClipEntry(rich))
    }
}

/**
 * Puts the whole note on the clipboard, with its styles if they fit (Android refuses clips of about 1 MB).
 * [hidden]: the "copied" preview of Android 13+ doesn't show the text. False = too long.
 */
private fun copyAll(ctx: android.content.Context, note: Note, hidden: Boolean): Boolean {
    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
    val (text, spans) = TextFormats.styled(note)
    fun put(clip: ClipData) = runCatching {
        if (hidden) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        cm.setPrimaryClip(clip)
    }.isSuccess
    return (spans.isNotEmpty() && put(ClipData.newHtmlText("Note text", RichText.toSpanned(text, spans), RichText.toHtml(text, spans)))) ||
        put(ClipData.newPlainText("Note text", text))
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
private fun CheckRow(state: EditorState, index: Int, b: UiBlock, style: TextStyle, find: FindMarks, onLink: (Span) -> Unit, push: (Boolean) -> Unit) {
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
            visualTransformation = LinkTransformation(scheme.primary, find.shifted(1), SpanOps.shift(b.spans, 1), web = state.names), // after the ZW marker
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
                        state.link = if (b.value.selection.collapsed) state.linkAt(b, b.cursor) else null
                        state.noteCaret()
                    }
                }
                .tapPlacesCursor(state, b, onLink),
        )
        IconButton(
            onClick = { state.change(index) { l, i, _ -> BlockOps.removeItem(l, i) }; push(true) },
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
            state.change(index) { l, i, _ -> BlockOps.backspaceAtStart(l, i) }
            return true
        }
        // The marker was replaced (e.g. select-all + type): put it back.
        b.value = TextFieldValue(ZW + v.text, TextRange(v.selection.start + 1, v.selection.end + 1))
        return false
    }
    val text = v.text.substring(1)
    if ('\n' in text) {
        state.keepField = b
        state.change(index) { l, i, _ -> BlockOps.checkTextChanged(l, i, text, v.selection.start - 1) }
        return true
    }
    // Keep the cursor after the invisible marker.
    val sel = TextRange(v.selection.start.coerceAtLeast(1), v.selection.end.coerceAtLeast(1))
    state.link = if (v.text == old.text && sel.collapsed) state.linkAt(b, sel.start - 1) else null
    if (v.text != old.text && b.spans.isNotEmpty()) b.spans = SpanOps.adjust(b.spans, old.text.removePrefix(ZW.toString()), text, emptySet())
    b.value = v.copy(selection = sel)
    if (v.text == old.text && sel != old.selection) state.noteCaret()
    return if (v.text != old.text) false else null
}

/** The name linked to a note drawn at [pos] (with [slack] pixels around it), if any. */
private fun UiBlock.linkUnder(pos: Offset, slack: Float): Span? {
    if (spans.none { it.ref != null }) return null
    val layout = layout ?: return null
    val shift = pre
    val at = layout.getOffsetForPosition(pos)
    for (i in intArrayOf(at, at - 1)) {
        if (i < shift || i >= layout.layoutInput.text.length) continue
        val span = spans.firstOrNull { it.ref != null && i - shift >= it.start && i - shift < it.end } ?: continue
        if (layout.getBoundingBox(i).inflate(slack).contains(pos)) return span
    }
    return null
}

/**
 * A tap on a field that doesn't have the keyboard yet puts the cursor where the finger was BEFORE the field gets
 * focus. Left to itself the field first scrolls the screen to its old cursor (often the end of a long note) and only
 * then moves the cursor to the tap, so the note jumped to the bottom. Fields that have focus handle taps themselves;
 * drags (scrolling) and long presses (selecting) are left alone.
 *
 * A tap on a name linked to a note opens that note ([onLink]) instead, with or without the keyboard.
 */
private fun Modifier.tapPlacesCursor(state: EditorState, b: UiBlock, onLink: (Span) -> Unit): Modifier = pointerInput(b) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // With a web page for names as well, the bar lets the owner choose.
        val link = if (state.site == null) b.linkUnder(down.position, viewConfiguration.touchSlop) else null
        if (b.hasFocus && link == null) return@awaitEachGesture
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
        if (link != null) {
            tap.consume()
            onLink(link)
            return@awaitEachGesture
        }
        val layout = b.layout ?: return@awaitEachGesture
        tap.consume()
        val offset = layout.getOffsetForPosition(tap.position).coerceIn(b.pre, b.value.text.length)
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
