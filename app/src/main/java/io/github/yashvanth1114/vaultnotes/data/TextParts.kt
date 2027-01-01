package io.github.yashvanth1114.vaultnotes.data

/**
 * A text field lays out and redraws all of its text for every letter typed, so a very long text is edited as several
 * fields under each other: its parts. Only the editor knows parts: notes are saved with the text in one piece
 * ([join]), and every edit of the note's structure works on that ([joinAt]). Pure functions (unit-tested).
 *
 * Text blocks next to each other are always parts of one text, with a line break between them.
 */
object TextParts {
    /** Texts up to this long stay in one field. */
    const val LONG = 12_000
    /** About how long the parts of a longer one are. */
    const val PART = 8_000

    /** [blocks] with a place in them. */
    data class At(val blocks: List<Block>, val index: Int?, val cursor: Int, val cursorEnd: Int = cursor)

    /** Where the text from [from] on is cut: a line break, after an empty line if there is one, or -1 (one long line). */
    private fun cut(text: String, from: Int): Int {
        val gap = text.lastIndexOf("\n\n", from + PART)
        if (gap > from + PART / 2) return gap + 1
        val line = text.lastIndexOf('\n', from + PART)
        return if (line > from) line else text.indexOf('\n', from + PART)
    }

    /** Cuts long texts into parts; the place [index]/[cursor] moves along. Blocks that are short enough stay the same objects. */
    fun split(blocks: List<Block>, index: Int? = null, cursor: Int = 0, cursorEnd: Int = cursor): At {
        if (blocks.none { it is Block.Text && it.text.length > LONG }) return At(blocks, index, cursor, cursorEnd)
        val out = ArrayList<Block>()
        var at = At(out, null, cursor, cursorEnd)
        blocks.forEachIndexed { i, b ->
            if (i == index) at = At(out, out.size, cursor, cursorEnd)
            if (b !is Block.Text || b.text.length <= LONG) { out += b; return@forEachIndexed }
            var from = 0
            while (true) {
                val end = if (b.text.length - from > LONG) cut(b.text, from).let { if (it < 0) b.text.length else it } else b.text.length
                if (i == index && cursor >= from) at = At(out, out.size, minOf(cursor, end) - from, cursorEnd.coerceIn(from, end) - from)
                out += Block.Text(b.text.substring(from, end), SpanOps.slice(b.spans, from, end))
                if (end == b.text.length) break
                from = end + 1
            }
        }
        return at
    }

    /** The note as it is saved: parts put together again. */
    fun join(blocks: List<Block>): List<Block> = joinAt(blocks, null, 0).blocks

    /** [join], with the place [index]/[cursor] moved along. */
    fun joinAt(blocks: List<Block>, index: Int?, cursor: Int): At {
        if (blocks.zipWithNext().none { (a, b) -> a is Block.Text && b is Block.Text }) return At(blocks, index, cursor)
        val out = ArrayList<Block>()
        var place: Int? = null
        var c = cursor
        var i = 0
        while (i < blocks.size) {
            val first = i
            while (i + 1 < blocks.size && blocks[i] is Block.Text && blocks[i + 1] is Block.Text) i++
            if (i == first) {
                if (first == index) place = out.size
                out += blocks[i++]
                continue
            }
            val text = StringBuilder()
            val spans = ArrayList<Span>()
            for (k in first..i) {
                val b = blocks[k] as Block.Text
                if (k > first) {
                    // A style that went on over the cut covers the line break too.
                    val n = text.length
                    spans += spans.filter { e -> e.end == n && b.spans.any { it.start == 0 && it.style == e.style && it.ref == e.ref && it.web == e.web } }
                        .map { it.copy(start = n, end = n + 1) }
                    text.append('\n')
                }
                if (k == index) { place = out.size; c = text.length + cursor }
                spans += SpanOps.shift(b.spans, text.length)
                text.append(b.text)
            }
            out += Block.Text(text.toString(), SpanOps.clean(spans))
            i++
        }
        return At(out, place, c)
    }

    /** Backspace at the very start of part [index]: the line break before it goes. */
    fun backspaceAtStart(blocks: List<Block>, index: Int): BlockOps.Edit {
        val at = joinAt(blocks, index, 0)
        val i = at.index!!
        val b = at.blocks[i] as Block.Text
        val text = b.text.removeRange(at.cursor - 1, at.cursor)
        val spans = SpanOps.slice(b.spans, 0, at.cursor - 1) + SpanOps.shift(SpanOps.slice(b.spans, at.cursor, b.text.length), at.cursor - 1)
        return BlockOps.Edit(at.blocks.toMutableList().also { it[i] = Block.Text(text, SpanOps.clean(spans)) }, i, at.cursor - 1)
    }
}
