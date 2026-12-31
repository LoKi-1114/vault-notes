package io.github.yashvanth1114.vaultnotes.data

/**
 * Structural edits of a note's blocks, used by the editor. Pure functions (unit-tested):
 * each returns the new blocks plus where the cursor goes (block index + offset in its text).
 */
object BlockOps {

    data class Edit(val blocks: List<Block>, val focus: Int, val cursor: Int)

    private fun join(a: Block.Text, b: Block.Text) =
        Block.Text(a.text + "\n" + b.text, a.spans + SpanOps.shift(b.spans, a.text.length + 1))

    /** Merge neighbouring text blocks, keep a text block after a picture at the end, and at least one block. */
    fun normalize(blocks: List<Block>): List<Block> {
        val out = ArrayList<Block>()
        for (b in blocks) {
            val last = out.lastOrNull()
            if (b is Block.Text && last is Block.Text) out[out.lastIndex] = join(last, b)
            else out += b
        }
        if (out.lastOrNull()?.isMedia == true) out += Block.Text("")
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    /** The line of text block [index] that holds [cursor] becomes a checklist item. */
    fun lineToCheck(blocks: List<Block>, index: Int, cursor: Int): Edit {
        val tb = blocks[index] as Block.Text
        val text = tb.text
        val c = cursor.coerceIn(0, text.length)
        val ls = if (c == 0) 0 else text.lastIndexOf('\n', c - 1) + 1
        val le = text.indexOf('\n', c).let { if (it < 0) text.length else it }
        val before = if (ls > 0) Block.Text(text.substring(0, ls - 1), SpanOps.slice(tb.spans, 0, ls - 1)) else null
        val after = if (le < text.length) Block.Text(text.substring(le + 1), SpanOps.slice(tb.spans, le + 1, text.length)) else null
        val out = blocks.subList(0, index) + listOfNotNull(before, Block.Check(text.substring(ls, le), links = SpanOps.links(SpanOps.slice(tb.spans, ls, le))), after) +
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
        var merged = Block.Text(item.text, item.links)
        if (prev != null) merged = join(prev, merged)
        if (next != null) merged = join(merged, next)
        val cursor = (prev?.text?.length?.plus(1) ?: 0) + cursorInItem.coerceIn(0, item.text.length)
        val out = blocks.subList(0, start) + merged + blocks.subList(end + 1, blocks.size)
        return Edit(out, start, cursor)
    }

    /**
     * The text of checklist item [index] was changed to [newText], which may contain line breaks
     * (Enter, or pasted lines): every line becomes its own item. Enter on an empty item ends the list.
     */
    fun checkTextChanged(blocks: List<Block>, index: Int, newText: String, selection: Int): Edit {
        val item = blocks[index] as Block.Check
        val links = SpanOps.adjust(item.links, item.text, newText, emptySet())
        if ('\n' !in newText) {
            val out = blocks.toMutableList().also { it[index] = item.copy(text = newText, links = links) }
            return Edit(out, index, selection)
        }
        val lines = newText.split('\n')
        if (lines.size == 2 && lines.all { it.isEmpty() }) {
            // Enter on an empty item: leave the checklist (the item turns into an empty text line).
            val cleared = blocks.toMutableList().also { it[index] = item.copy(text = "", links = emptyList()) }
            return checkToText(cleared, index, 0)
        }
        var at = 0
        val items = lines.mapIndexed { i, s ->
            val mine = SpanOps.slice(links, at, at + s.length)
            at += s.length + 1
            if (i == 0) item.copy(text = s, links = mine) else Block.Check(s, links = mine)
        }
        val out = blocks.subList(0, index) + items + blocks.subList(index + 1, blocks.size)
        val lastStart = newText.lastIndexOf('\n') + 1
        val cursor = (selection - lastStart).coerceIn(0, lines.last().length)
        return Edit(out, index + lines.size - 1, cursor)
    }

    /** Backspace at the very start of checklist item [index]. */
    fun backspaceAtStart(blocks: List<Block>, index: Int): Edit {
        val item = blocks[index] as Block.Check
        val prev = blocks.getOrNull(index - 1)
        if (item.text.isNotEmpty() || prev?.isMedia == true) return checkToText(blocks, index, 0)
        if (prev == null) return Edit(normalize(listOf(Block.Text("")) + blocks.drop(1)), 0, 0)
        val removed = blocks.subList(0, index) + blocks.subList(index + 1, blocks.size)
        // Removing the item may bring two text blocks together; the previous one comes first, so the cursor stays.
        return Edit(normalize(removed), index - 1, prev.text.length)
    }

    /** Delete block [index] (a checklist item's, picture's or random picker's delete button). */
    fun removeItem(blocks: List<Block>, index: Int): Edit {
        val removed = blocks.subList(0, index) + blocks.subList(index + 1, blocks.size)
        val norm = normalize(removed)
        var f = (index - 1).coerceIn(0, norm.lastIndex)
        if (norm[f].isMedia) f = (f + 1).coerceAtMost(norm.lastIndex)
        return Edit(norm, f, norm[f].text.length)
    }

    /**
     * Insert a random picker: after the list the cursor is in or on the heading of (never in the middle of it), else at
     * the cursor with the lines above it as its own entries. Null index = at the end, for the list above it.
     */
    fun insertWheel(blocks: List<Block>, index: Int?, cursor: Int): Edit {
        val i = index?.takeIf { it in blocks.indices }
        val last = i?.let { NameLists.at(blocks, it, cursor) }?.lastOrNull()
        val b = last?.let { blocks[it.block] }
        return when {
            b is Block.Text -> insertImage(blocks, last.block, b.text.indexOf('\n', last.end).let { if (it < 0) b.text.length else it }, Block.Wheel())
            b != null -> insertImage(blocks, last.block, 0, Block.Wheel())
            i == null -> insertImage(blocks, null, 0, Block.Wheel(if (NameLists.near(blocks, blocks.size).isEmpty()) emptyList() else null))
            else -> insertImage(blocks, i, cursor, Block.Wheel(NameLists.paragraphAt(blocks, i, cursor)))
        }
    }

    /** Insert a picture (or random picker) at the cursor of block [index] (splitting a text block there). Null index = at the end. */
    fun insertImage(blocks: List<Block>, index: Int?, cursor: Int, image: Block): Edit {
        val i = index?.takeIf { it in blocks.indices }
        val out: List<Block> = when (val b = i?.let { blocks[it] }) {
            is Block.Text -> {
                val c = cursor.coerceIn(0, b.text.length)
                val before = b.text.substring(0, c).removeSuffix("\n")
                val after = b.text.substring(c).removePrefix("\n")
                val pre = if (before.isEmpty()) null else Block.Text(before, SpanOps.slice(b.spans, 0, before.length))
                val post = Block.Text(after, SpanOps.slice(b.spans, b.text.length - after.length, b.text.length))
                blocks.subList(0, i) + listOfNotNull(pre, image, post) + blocks.subList(i + 1, blocks.size)
            }
            null -> {
                val base = if ((blocks.lastOrNull() as? Block.Text)?.text?.isEmpty() == true) blocks.dropLast(1) else blocks
                base + image + Block.Text("")
            }
            else -> blocks.subList(0, i + 1) + image + blocks.subList(i + 1, blocks.size)
        }
        val norm = normalize(out)
        val imgAt = norm.indexOfFirst { it === image }
        val f = (imgAt + 1).coerceAtMost(norm.lastIndex)
        return Edit(norm, f, 0)
    }
}
