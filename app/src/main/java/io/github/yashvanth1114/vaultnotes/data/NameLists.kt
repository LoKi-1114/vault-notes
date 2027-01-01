package io.github.yashvanth1114.vaultnotes.data

/**
 * Finds the lists written in a note ("1. Name", "• Name", "- Name" lines and checklist items), for linking every name
 * at once and for the random picker. Pure functions (unit-tested).
 */
object NameLists {

    /** A name in the note: characters [start] until [end] of block [block]. */
    data class Entry(val block: Int, val start: Int, val end: Int, val text: String)

    private val item = Regex("""^\s*(?:[•◦▪*\-–—]\s+|(\d{1,4})[.)](?:\s+|(?=[^\s\d])))(\S.*?)\s*$""")
    private val emptyItem = Regex("""^\s*(?:[•◦▪*\-–—]|\d{1,4}[.)])?\s*$""")

    private enum class Kind { ITEM, BLANK, OTHER }

    /** One line; [start]..[end] is the whole line, [entry] the name in it (for items). */
    private class Line(val kind: Kind, val block: Int, val start: Int, val end: Int, val number: Int?, val entry: Entry?)

    private fun lineOf(block: Int, text: String, start: Int, end: Int): Line {
        val s = text.substring(start, end)
        val m = item.matchEntire(s)
        if (m != null) {
            val g = m.groups[2]!!
            return Line(
                Kind.ITEM, block, start, end, m.groups[1]?.value?.toInt(),
                Entry(block, start + g.range.first, start + g.range.last + 1, g.value),
            )
        }
        return Line(if (emptyItem.matches(s)) Kind.BLANK else Kind.OTHER, block, start, end, null, null)
    }

    private fun checkLine(i: Int, b: Block.Check): Line {
        val t = b.text.trim()
        val at = b.text.indexOf(t)
        return if (t.isEmpty()) Line(Kind.BLANK, i, 0, b.text.length, null, null)
        else Line(Kind.ITEM, i, 0, b.text.length, null, Entry(i, at, at + t.length, t))
    }

    /** Lines from the top of block [from] down. Worked out one by one, so a long note is only read as far as needed. */
    private fun down(blocks: List<Block>, from: Int): Sequence<Line> = sequence {
        for (i in from until blocks.size) when (val b = blocks[i]) {
            is Block.Check -> yield(checkLine(i, b))
            is Block.Text -> {
                var s = 0
                while (true) {
                    val e = b.text.indexOf('\n', s).let { if (it < 0) b.text.length else it }
                    yield(lineOf(i, b.text, s, e))
                    if (e == b.text.length) break
                    s = e + 1
                }
            }
            is Block.Image, is Block.Wheel -> Unit
        }
    }

    /** Lines from the end of block [from] (or from the line that ends at [end] in it) up. */
    private fun up(blocks: List<Block>, from: Int, end: Int? = null): Sequence<Line> = sequence {
        for (i in from downTo 0) when (val b = blocks[i]) {
            is Block.Check -> yield(checkLine(i, b))
            is Block.Text -> {
                var e = end?.takeIf { i == from } ?: b.text.length
                while (true) {
                    val s = if (e == 0) 0 else b.text.lastIndexOf('\n', e - 1) + 1
                    yield(lineOf(i, b.text, s, e))
                    if (s == 0) break
                    e = s - 1
                }
            }
            is Block.Image, is Block.Wheel -> Unit
        }
    }

    /** After an empty line, numbering that starts again is another list. */
    private fun restarts(upper: Line, lower: Line): Boolean =
        upper.number != null && lower.number != null && lower.number <= upper.number

    /** The first list in [lines] (read upwards or downwards), in reading order. */
    private fun firstList(lines: Sequence<Line>, upwards: Boolean): List<Entry> {
        val out = ArrayList<Entry>()
        var last: Line? = null
        var gap = false
        for (l in lines) {
            val before = last
            when (l.kind) {
                Kind.ITEM -> {
                    if (before != null && gap && (if (upwards) restarts(l, before) else restarts(before, l))) break
                    out += l.entry!!
                    last = l
                    gap = false
                }
                Kind.BLANK -> gap = true
                Kind.OTHER -> if (before != null) break
            }
        }
        return if (upwards) out.reversed() else out
    }

    /** What a list line ("1. Joe Root", "• Joe Root") holds, or null when [line] is none. */
    fun itemText(line: String): String? = item.matchEntire(line)?.groups?.get(2)?.value

    /** Every list in the note. */
    fun all(blocks: List<Block>): List<List<Entry>> {
        val lines = down(blocks, 0).toList()
        val out = ArrayList<List<Entry>>()
        var i = 0
        while (i < lines.size) {
            if (lines[i].kind != Kind.ITEM) { i++; continue }
            val list = firstList(lines.subList(i, lines.size).asSequence(), upwards = false)
            out += list
            val end = list.last()
            while (lines[i].entry != end) i++
            i++
        }
        return out
    }

    /**
     * The list the cursor is in, else the one it is a heading of (the next one below, with nothing but the heading's
     * paragraph in between), else none.
     */
    fun at(blocks: List<Block>, block: Int, cursor: Int): List<Entry> {
        val lines = down(blocks, 0).toList()
        val i = lines.indexOfFirst { it.block == block && cursor in it.start..it.end }
        if (i < 0) return emptyList()
        val lists = all(blocks)
        fun listOf(l: Line) = lists.firstOrNull { list -> l.entry in list }.orEmpty()
        if (lines[i].kind == Kind.ITEM) return listOf(lines[i])
        // An empty line right after a list (where typing goes on) belongs to that list.
        if (lines[i].kind == Kind.BLANK) lines.getOrNull(i - 1)?.takeIf { it.kind == Kind.ITEM }?.let { return listOf(it) }
        var others = 0
        for (l in lines.drop(i)) {
            if (l.kind == Kind.ITEM) return listOf(l)
            if (l.kind == Kind.OTHER && ++others > 3) break
        }
        return emptyList()
    }

    /**
     * What a list is called: the short line above it ("Hockey:" → "Hockey"). Of up to three such lines the closest one
     * ending in ":" wins ("Cricket:" over a "V=" under it), else the closest. A ruler ("____") or another list ends the
     * search. Null = no heading.
     */
    fun heading(blocks: List<Block>, list: List<Entry>): String? {
        val first = list.firstOrNull() ?: return null
        val found = ArrayList<String>()
        val lineEnd = blocks[first.block].text.let { t -> t.indexOf('\n', first.start).let { if (it < 0) t.length else it } }
        for (l in up(blocks, first.block, lineEnd).drop(1)) {
            if (l.kind == Kind.ITEM) break
            if (l.kind == Kind.BLANK) continue
            val t = blocks[l.block].text.substring(l.start, l.end).trim()
            if (t.none(Char::isLetterOrDigit) || t.length > 40) break
            found += t
            if (found.size == 3) break
        }
        val h = found.firstOrNull { it.endsWith(':') } ?: found.firstOrNull() ?: return null
        return h.trimEnd(':', '=', ' ').ifEmpty { null }
    }

    /** The list a random picker at block [index] takes its names from: the nearest one above it, else below it. */
    fun near(blocks: List<Block>, index: Int): List<Entry> =
        firstList(up(blocks, index - 1), upwards = true).ifEmpty { firstList(down(blocks, index + 1), upwards = false) }

    /** The words of the line at the cursor without its "1. " or "• " (what a link made there covers), or null. */
    fun nameAt(blocks: List<Block>, block: Int, cursor: Int): Entry? {
        when (val b = blocks.getOrNull(block)) {
            is Block.Check -> return checkLine(block, b).entry
            is Block.Text -> {
                val c = cursor.coerceIn(0, b.text.length)
                val s = if (c == 0) 0 else b.text.lastIndexOf('\n', c - 1) + 1
                val e = b.text.indexOf('\n', c).let { if (it < 0) b.text.length else it }
                val l = lineOf(block, b.text, s, e)
                if (l.kind == Kind.BLANK) return null
                l.entry?.let { return it }
                val t = b.text.substring(s, e).trim()
                val at = b.text.indexOf(t, s)
                return Entry(block, at, at + t.length, t)
            }
            else -> return null
        }
    }

    /** The plain lines (no "1. " or "• ") right above the cursor's place, for a picker where there is no list. */
    fun paragraphAt(blocks: List<Block>, block: Int, cursor: Int): List<String> {
        val t = (blocks.getOrNull(block) as? Block.Text)?.text ?: return emptyList()
        val lines = t.substring(0, t.indexOf('\n', cursor.coerceIn(0, t.length)).let { if (it < 0) t.length else it }).split('\n')
        val names = lines.dropLastWhile { it.isBlank() }.takeLastWhile { it.isNotBlank() }.map { it.trim() }
            .filter { !it.endsWith(':') && !it.endsWith('=') }
        return if (names.size >= 2) names else emptyList()
    }

    /** "Virat Kohli - batsman", "Marta (Brazil)", "Pelé: striker" → the part before the remark; null when there is none. */
    fun shortName(name: String): String? {
        val cut = listOf(" - ", " – ", " — ", " -", " = ", " / ", " | ", ":", "(", "[", "{", ",").map { name.indexOf(it) }.filter { it > 0 }.minOrNull() ?: return null
        return name.substring(0, cut).trim().ifEmpty { null }
    }
}
