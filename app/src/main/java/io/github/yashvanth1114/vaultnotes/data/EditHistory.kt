package io.github.yashvanth1114.vaultnotes.data

/**
 * Where the cursor is in the editor: [block] index in the note's body (-1 = the title) and the selection
 * [start]..[end] in that block's text (equal when nothing is selected).
 */
data class Caret(val block: Int, val start: Int, val end: Int = start) {
    companion object {
        const val TITLE = -1
    }
}

/**
 * Undo / redo history of the editor. Each step remembers where the cursor was before and after the change,
 * so undo puts the cursor back where the change happened (like other editors), not at the end of the note.
 *
 * Typing is grouped into one step while it goes on without a pause of more than [groupMillis] and the cursor
 * has not been moved somewhere else in between. Structural changes (checklist, pictures, styles…) are always
 * steps of their own.
 */
class EditHistory<S>(
    initial: S,
    private val limit: Int = 100,
    private val groupMillis: Long = 1000,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Step<S>(val before: S, var after: S, val caretBefore: Caret?, var caretAfter: Caret?)

    private val undoSteps = ArrayList<Step<S>>()
    private val redoSteps = ArrayList<Step<S>>()
    private var lastTyping = 0L

    /** The state the history last saw (after the last change, undo or redo). */
    var current: S = initial
        private set

    /** Where the cursor is now. Keep it up to date with [moveCaret] when only the cursor moves. */
    var caret: Caret? = null
        private set

    val canUndo get() = undoSteps.isNotEmpty()
    val canRedo get() = redoSteps.isNotEmpty()

    /** The cursor moved (tap, arrow keys, focus) without changing the text. */
    fun moveCaret(c: Caret?) {
        caret = c
    }

    /**
     * Call after every change, with the new [state] and the cursor after the change.
     * Returns false when nothing changed (then only the cursor is remembered).
     */
    fun record(state: S, structural: Boolean, caretAfter: Caret?): Boolean {
        if (state == current) {
            caret = caretAfter
            return false
        }
        val now = clock()
        val top = undoSteps.lastOrNull()
        val continues = !structural && top != null && lastTyping != 0L && now - lastTyping <= groupMillis &&
            caret == top.caretAfter
        if (continues) {
            top!!.after = state
            top.caretAfter = caretAfter
        } else {
            undoSteps += Step(current, state, caret, caretAfter)
            if (undoSteps.size > limit) undoSteps.removeAt(0)
        }
        redoSteps.clear()
        current = state
        caret = caretAfter
        lastTyping = if (structural) 0L else now
        return true
    }

    /** Goes one step back. Returns the state to show and where to put the cursor, or null if there is nothing to undo. */
    fun undo(): Pair<S, Caret?>? {
        val step = undoSteps.removeLastOrNull() ?: return null
        redoSteps += step
        return moved(step.before, step.caretBefore)
    }

    /** Goes one step forward again. */
    fun redo(): Pair<S, Caret?>? {
        val step = redoSteps.removeLastOrNull() ?: return null
        undoSteps += step
        return moved(step.after, step.caretAfter)
    }

    private fun moved(state: S, c: Caret?): Pair<S, Caret?> {
        current = state
        caret = c
        lastTyping = 0L
        return state to c
    }
}

/** Text of a block the cursor can be in (null for pictures). */
private fun Block.editableText(): String? = when (this) {
    is Block.Text -> text
    is Block.Check -> text
    is Block.Image, is Block.Wheel -> null
}

/**
 * This caret moved into [blocks]: offsets clamped to the block's text. A caret on a picture (or past the end)
 * goes to the nearest block with text. Returns null when the note has no block with text.
 */
fun Caret.fitTo(blocks: List<Block>, titleLength: Int): Caret? {
    if (block == Caret.TITLE) return Caret(Caret.TITLE, start.coerceIn(0, titleLength), end.coerceIn(0, titleLength))
    val i = block.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    blocks.getOrNull(i)?.editableText()?.let { t ->
        return Caret(i, start.coerceIn(0, t.length), end.coerceIn(0, t.length))
    }
    // On a picture: the block after it (at its start), else the one before it (at its end).
    for (j in i + 1 until blocks.size) blocks[j].editableText()?.let { return Caret(j, 0) }
    for (j in i - 1 downTo 0) blocks[j].editableText()?.let { return Caret(j, it.length) }
    return null
}

/**
 * Cursor of a block after the note's blocks were rebuilt: if the block at the same place still has the same
 * text, its cursor stays where it was; otherwise it goes to the end of the text.
 */
fun keptSelection(oldText: String?, oldStart: Int, oldEnd: Int, newText: String): Pair<Int, Int> =
    if (oldText == newText) oldStart.coerceIn(0, newText.length) to oldEnd.coerceIn(0, newText.length)
    else newText.length to newText.length
