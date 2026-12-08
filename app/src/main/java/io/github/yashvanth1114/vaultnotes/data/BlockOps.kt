package io.github.yashvanth1114.vaultnotes.data

/**
 * Structural edits of a note's blocks, used by the editor. Pure functions (unit-tested):
 * each returns the new blocks plus where the cursor goes (block index + offset in its text).
 */
object BlockOps {

    data class Edit(val blocks: List<Block>, val focus: Int, val cursor: Int)

    /** Merge neighbouring text blocks and make sure there is at least one block. */
    fun normalize(blocks: List<Block>): List<Block> {
        val out = ArrayList<Block>()
        for (b in blocks) {
            val last = out.lastOrNull()
            if (b is Block.Text && last is Block.Text) out[out.lastIndex] = Block.Text(last.text + "\n" + b.text)
            else out += b
        }
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    /** The line of text block [index] that holds [cursor] becomes a checklist item. */
    fun lineToCheck(blocks: List<Block>, index: Int, cursor: Int): Edit {
        val text = (blocks[index] as Block.Text).text
        val c = cursor.coerceIn(0, text.length)
        val ls = if (c == 0) 0 else text.lastIndexOf('\n', c - 1) + 1
        val le = text.indexOf('\n', c).let { if (it < 0) text.length else it }
        val before = if (ls > 0) Block.Text(text.substring(0, ls - 1)) else null
        val after = if (le < text.length) Block.Text(text.substring(le + 1)) else null
        val out = blocks.subList(0, index) + listOfNotNull(before, Block.Check(text.substring(ls, le)), after) +
            blocks.subList(index + 1, blocks.size)
        return Edit(out, index + if (before != null) 1 else 0, c - ls)
    }

    /** Checklist item [index] becomes a plain text line, joined with the text around it. */
    fun checkToText(blocks: List<Block>, index: Int, cursorInItem: Int = Int.MAX_VALUE): Edit {
        val item = blocks[index] as Block.Check
        val prev = blocks.getOrNull(index - 1) as? Block.Text
        val next = blocks.getOrNull(index + 1) as? Block.Text
        val start = if (prev != null) index - 1 else index
        val end = if (next != null) index + 1 else index
        val merged = listOfNotNull(prev?.text, item.text, next?.text).joinToString("\n")
        val cursor = (prev?.text?.length?.plus(1) ?: 0) + cursorInItem.coerceIn(0, item.text.length)
        val out = blocks.subList(0, start) + Block.Text(merged) + blocks.subList(end + 1, blocks.size)
        return Edit(out, start, cursor)
    }

    /**
     * The text of checklist item [index] was changed to [newText], which may contain line breaks
     * (Enter, or pasted lines): every line becomes its own item. Enter on an empty item ends the list.
     */
    fun checkTextChanged(blocks: List<Block>, index: Int, newText: String, selection: Int): Edit {
        val item = blocks[index] as Block.Check
        if ('\n' !in newText) {
            val out = blocks.toMutableList().also { it[index] = item.copy(text = newText) }
            return Edit(out, index, selection)
        }
        val lines = newText.split('\n')
        if (lines.size == 2 && lines.all { it.isEmpty() }) {
            // Enter on an empty item: leave the checklist (the item turns into an empty text line).
            val cleared = blocks.toMutableList().also { it[index] = item.copy(text = "") }
            return checkToText(cleared, index, 0)
        }
        val items = lines.mapIndexed { i, s -> if (i == 0) item.copy(text = s) else Block.Check(s) }
        val out = blocks.subList(0, index) + items + blocks.subList(index + 1, blocks.size)
        val lastStart = newText.lastIndexOf('\n') + 1
        val cursor = (selection - lastStart).coerceIn(0, lines.last().length)
        return Edit(out, index + lines.size - 1, cursor)
    }

    /** Backspace at the very start of checklist item [index]. */
    fun backspaceAtStart(blocks: List<Block>, index: Int): Edit {
        val item = blocks[index] as Block.Check
        if (item.text.isNotEmpty()) return checkToText(blocks, index, 0)
        val prev = blocks.getOrNull(index - 1)
            ?: return Edit(normalize(listOf(Block.Text("")) + blocks.drop(1)), 0, 0)
        val removed = blocks.subList(0, index) + blocks.subList(index + 1, blocks.size)
        // Removing the item may bring two text blocks together; the previous one comes first, so the cursor stays.
        return Edit(normalize(removed), index - 1, prev.text.length)
    }

    /** Delete checklist item [index] (its delete button). */
    fun removeItem(blocks: List<Block>, index: Int): Edit {
        val removed = blocks.subList(0, index) + blocks.subList(index + 1, blocks.size)
        val focus = (index - 1).coerceAtLeast(0)
        val norm = normalize(removed)
        val f = focus.coerceAtMost(norm.lastIndex)
        return Edit(norm, f, norm[f].text.length)
    }
}
