package io.github.yashvanth1114.vaultnotes.data

/** Deleting one piece of text in many notes: exactly those characters, nothing like them. Pure functions (unit-tested). */
object TextWipe {

    const val TITLE = -1

    /** The text at [start] until [end] of block [block] ([TITLE] = the title). */
    data class Hit(val block: Int, val start: Int, val end: Int)

    /** Every place of [text] in [note], in reading order, also inside longer words. */
    fun find(note: Note, text: String, sameCase: Boolean): List<Hit> {
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<Hit>()
        fun look(block: Int, s: String) {
            var at = s.indexOf(text, 0, ignoreCase = !sameCase)
            while (at >= 0) {
                out += Hit(block, at, at + text.length)
                at = s.indexOf(text, at + text.length, ignoreCase = !sameCase)
            }
        }
        look(TITLE, note.title)
        note.blocks.forEachIndexed { i, b -> if (!b.isMedia) look(i, b.text) }
        return out
    }

    private val marker = Regex("""^\s*(?:[•◦▪*\-–—]|\d{1,4}[.)]) $""")

    /** What goes for [h]: with it the space that would be left double, or at the start or end of a line. */
    private fun cut(s: String, h: Hit): IntRange {
        val before = s.getOrNull(h.start - 1)
        val after = s.getOrNull(h.end)
        val line = s.lastIndexOf('\n', h.start - 1) + 1
        return when {
            h.start == 0 || before == '\n' -> if (after == ' ') h.start..h.end else h.start until h.end
            // "1. " stays a list line when its text goes.
            before == ' ' && (after == null || after in " \n,.;:!?)") && !marker.matches(s.substring(line, h.start)) -> h.start - 1 until h.end
            else -> h.start until h.end
        }
    }

    /** [note] without [hits] (from [find] on the same note). Styles and links stay on the rest. */
    fun remove(note: Note, hits: List<Hit>): Note {
        var title = note.title
        val blocks = note.blocks.toMutableList()
        for (h in hits.sortedWith(compareBy({ it.block }, { it.start })).asReversed()) {
            if (h.block == TITLE) { title = title.removeRange(cut(title, h)); continue }
            val b = blocks[h.block]
            val r = cut(b.text, h)
            val text = b.text.removeRange(r)
            fun move(p: Int) = if (p <= r.first) p else if (p > r.last) p - (r.last - r.first + 1) else r.first
            fun moved(spans: List<Span>) = SpanOps.clean(spans.map { it.copy(start = move(it.start), end = move(it.end)) }, text.length)
            blocks[h.block] = when (b) {
                is Block.Text -> b.copy(text = text, spans = moved(b.spans))
                is Block.Check -> b.copy(text = text, links = moved(b.links))
                is Block.Image, is Block.Wheel -> b
            }
        }
        return note.copy(title = title, blocks = blocks)
    }

    /** The line around [h] for the list: (text, where the match is in it). */
    fun snippet(note: Note, h: Hit): Pair<String, IntRange> {
        val s = if (h.block == TITLE) note.title else note.blocks[h.block].text
        val from = maxOf(s.lastIndexOf('\n', h.start - 1) + 1, h.start - 40)
        val to = minOf(s.indexOf('\n', h.end).let { if (it < 0) s.length else it }, h.end + 60)
        val lead = if (from > 0 && s[from - 1] != '\n') "…" else ""
        val tail = if (to < s.length && s[to] != '\n') "…" else ""
        val at = lead.length + h.start - from
        return lead + s.substring(from, to) + tail to (at until at + h.end - h.start)
    }
}
