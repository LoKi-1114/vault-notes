package io.github.yashvanth1114.vaultnotes.data

/** Keeping inline styles in step with text edits. Pure functions (unit-tested). */
object SpanOps {

    /** Merge touching/overlapping spans of the same style, drop empty ones, sort. */
    fun clean(spans: List<Span>, length: Int = Int.MAX_VALUE): List<Span> {
        val out = ArrayList<Span>()
        for (list in spans.groupBy { Triple(it.style, it.ref, it.web) }.values) {
            val sorted = list.map { it.copy(start = it.start.coerceIn(0, length), end = it.end.coerceIn(0, length)) }
                .filter { it.end > it.start }.sortedBy { it.start }
            var cur: Span? = null
            for (s in sorted) {
                cur = if (cur == null) s
                else if (s.start <= cur.end) cur.copy(end = maxOf(cur.end, s.end))
                else { out += cur; s }
            }
            if (cur != null) out += cur
        }
        return out.sortedWith(compareBy({ it.start }, { it.style.ordinal }))
    }

    fun shift(spans: List<Span>, delta: Int) = spans.map { it.copy(start = it.start + delta, end = it.end + delta) }

    /** The spans inside [start, end), moved so that [start] becomes 0. */
    fun slice(spans: List<Span>, start: Int, end: Int): List<Span> =
        spans.mapNotNull {
            val s = maxOf(it.start, start); val e = minOf(it.end, end)
            if (e > s) it.copy(start = s - start, end = e - start) else null
        }

    /**
     * [spans] of [from] put onto [to], which has the same characters apart from spaces and line breaks
     * (HTML and plain versions of the same text). Null when the texts differ in anything else.
     */
    fun alignTo(from: String, spans: List<Span>, to: String): List<Span>? {
        val fi = from.indices.filter { !from[it].isWhitespace() }
        val ti = to.indices.filter { !to[it].isWhitespace() }
        if (fi.size != ti.size || fi.indices.any { from[fi[it]] != to[ti[it]] }) return null
        fun firstAtOrAfter(p: Int): Int { var lo = 0; var hi = fi.size; while (lo < hi) { val m = (lo + hi) / 2; if (fi[m] < p) lo = m + 1 else hi = m }; return lo }
        val out = spans.mapNotNull { sp ->
            val a = firstAtOrAfter(sp.start)
            val b = firstAtOrAfter(sp.end)
            if (b <= a) null else sp.copy(start = ti[a], end = ti[b - 1] + 1)
        }
        return clean(out, to.length)
    }

    /**
     * Like [alignTo], but the two texts may differ a little (a checkbox sign, a bullet or a picture placeholder
     * only one of them has): characters are matched in order, skipping over the differences, and styles go onto
     * the characters that match. Null when less than 60% of the characters match (then they are different texts).
     */
    fun alignLoose(from: String, spans: List<Span>, to: String): List<Span>? {
        alignTo(from, spans, to)?.let { return it }
        val fi = from.indices.filter { !from[it].isWhitespace() }
        val ti = to.indices.filter { !to[it].isWhitespace() }
        if (fi.isEmpty() || ti.isEmpty()) return null
        val map = IntArray(fi.size) { -1 }
        fun runMatches(a: Int, b: Int): Boolean {
            val k = minOf(4, fi.size - a, ti.size - b)
            if (k <= 0) return false
            for (j in 0 until k) if (from[fi[a + j]] != to[ti[b + j]]) return false
            return true
        }
        var a = 0
        var b = 0
        var matched = 0
        while (a < fi.size && b < ti.size) {
            if (from[fi[a]] == to[ti[b]]) { map[a] = ti[b]; a++; b++; matched++; continue }
            var moved = false
            for (d in 1..400) {
                when {
                    a + d < fi.size && runMatches(a + d, b) -> { a += d; moved = true }
                    b + d < ti.size && runMatches(a, b + d) -> { b += d; moved = true }
                    a + d < fi.size && b + d < ti.size && runMatches(a + d, b + d) -> { a += d; b += d; moved = true }
                }
                if (moved) break
            }
            if (!moved) { a++; b++ }
        }
        if (matched < 0.6 * maxOf(fi.size, ti.size)) return null
        fun firstAtOrAfter(p: Int): Int { var lo = 0; var hi = fi.size; while (lo < hi) { val m = (lo + hi) / 2; if (fi[m] < p) lo = m + 1 else hi = m }; return lo }
        val out = spans.mapNotNull { sp ->
            val s = firstAtOrAfter(sp.start)
            val e = firstAtOrAfter(sp.end)
            var first = -1
            var last = -1
            for (k in s until e) if (map[k] >= 0) { if (first < 0) first = map[k]; last = map[k] }
            if (first < 0) null else sp.copy(start = first, end = last + 1)
        }
        return clean(out, to.length)
    }

    /** The text put in when [old] became [new] (the changed middle part), or "" when nothing was added. */
    fun insertedPiece(old: String, new: String): String {
        var prefix = 0
        val maxPrefix = minOf(old.length, new.length)
        while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < old.length - prefix && suffix < new.length - prefix &&
            old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
        ) suffix++
        return new.substring(prefix, new.length - suffix)
    }

    /**
     * Where [piece] went in when the text changed from [old] to [new] by putting it in (in place of a selection,
     * or at the cursor); null when the change was anything else.
     */
    fun insertedAt(old: String, new: String, piece: String): Int? {
        if (piece.isEmpty() || new.length < piece.length) return null
        var prefix = 0
        val maxPrefix = minOf(old.length, new.length)
        while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < old.length - prefix && suffix < new.length - prefix &&
            old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
        ) suffix++
        val changedEnd = new.length - suffix
        // new = old[0, at) + piece + end of old. The diff can put the change point elsewhere when the piece
        // starts/ends like the text around it, so try every place the piece could sit that covers the change.
        for (at in maxOf(0, changedEnd - piece.length)..minOf(prefix, new.length - piece.length)) {
            val tail = new.length - at - piece.length
            if (at + tail <= old.length &&
                new.regionMatches(at, piece, 0, piece.length) &&
                old.regionMatches(0, new, 0, at) &&
                old.regionMatches(old.length - tail, new, at + piece.length, tail)
            ) return at
        }
        return null
    }

    /** Styles in effect at a cursor position (the character before it, like most editors). Typing never makes links. */
    fun stylesAt(spans: List<Span>, pos: Int): Set<Style> =
        spans.filter { if (pos == 0) it.start == 0 && it.end > 0 else it.start < pos && it.end >= pos }.filter { it.style != Style.LINK }.map { it.style }.toSet()

    /** Whether every character of [start, end) has [style]. */
    fun covers(spans: List<Span>, start: Int, end: Int, style: Style): Boolean {
        if (end <= start) return false
        var pos = start
        for (s in spans.filter { it.style == style }.sortedBy { it.start }) {
            if (s.start > pos) break
            if (s.end > pos) pos = s.end
            if (pos >= end) return true
        }
        return pos >= end
    }

    /** Apply [style] to [start, end), or take it away if the whole range already has it. */
    fun toggle(spans: List<Span>, start: Int, end: Int, style: Style): List<Span> =
        if (covers(spans, start, end, style)) remove(spans, start, end, style)
        else clean(spans + Span(start, end, style))

    /** The links alone. */
    fun links(spans: List<Span>): List<Span> = spans.filter { it.style == Style.LINK }

    /** Link [start, end) to [ref]. A link that was (partly) there is replaced as a whole. */
    fun link(spans: List<Span>, start: Int, end: Int, ref: NoteRef): List<Span> =
        clean(unlink(spans, start, end) + Span(start, end, Style.LINK, ref))

    /** Link [start, end) to the web page [web] (an address, or a name to look up). */
    fun linkWeb(spans: List<Span>, start: Int, end: Int, web: String): List<Span> =
        clean(unlink(spans, start, end) + Span(start, end, Style.LINK, web = web))

    /** Take away every link that touches [start, end). */
    fun unlink(spans: List<Span>, start: Int, end: Int): List<Span> =
        spans.filter { it.style != Style.LINK || it.end <= start || it.start >= end }

    fun remove(spans: List<Span>, start: Int, end: Int, style: Style): List<Span> =
        clean(spans.flatMap {
            if (it.style != style || it.end <= start || it.start >= end) listOf(it)
            else listOfNotNull(
                if (it.start < start) it.copy(end = start) else null,
                if (it.end > end) it.copy(start = end) else null,
            )
        })

    /**
     * The text changed from [old] to [new] (one contiguous edit, as typing/pasting/deleting does).
     * Spans move with the text; inserted characters get [typing] styles.
     */
    fun adjust(spans: List<Span>, old: String, new: String, typing: Set<Style>): List<Span> {
        if (old == new) return spans
        var prefix = 0
        val maxPrefix = minOf(old.length, new.length)
        while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < old.length - prefix && suffix < new.length - prefix &&
            old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
        ) suffix++
        val delStart = prefix
        val delEnd = old.length - suffix
        val inserted = new.length - suffix - prefix
        val delta = inserted - (delEnd - delStart)
        fun map(p: Int, isEnd: Boolean): Int = when {
            p < delStart -> p
            p > delEnd -> p + delta
            p == delEnd && !(isEnd && p == delStart) -> p + delta
            else -> delStart // inside the deleted part, or an end exactly at the edit point (insertion isn't styled by it)
        }
        val moved = spans.map { it.copy(start = map(it.start, false), end = map(it.end, true)) }
        val added = if (inserted > 0) typing.map { Span(delStart, delStart + inserted, it) } else emptyList()
        return clean(moved + added, new.length)
    }
}

/** Bullet and numbered lines inside text blocks ("• " and "1. "). Pure functions (unit-tested). */
object ListOps {
    private val bullet = Regex("^(\\s*)• (.*)$")
    private val numbered = Regex("^(\\s*)(\\d+)\\. (.*)$")

    data class Result(val text: String, val cursor: Int)

    /**
     * After the user typed Enter at [cursor] - 1 (so [text][cursor-1] == '\n'): continue the list on the new line,
     * or, if the line was an empty list item, end the list. Null = not a list line.
     */
    fun afterEnter(text: String, cursor: Int): Result? {
        if (cursor <= 0 || cursor > text.length || text[cursor - 1] != '\n') return null
        val lineStart = text.lastIndexOf('\n', cursor - 2) + 1
        val line = text.substring(lineStart, cursor - 1)
        bullet.matchEntire(line)?.let { m ->
            return if (m.groupValues[2].isEmpty()) endList(text, lineStart, cursor)
            else insertAt(text, cursor, m.groupValues[1] + "• ")
        }
        numbered.matchEntire(line)?.let { m ->
            return if (m.groupValues[3].isEmpty()) endList(text, lineStart, cursor)
            else insertAt(text, cursor, m.groupValues[1] + (m.groupValues[2].toInt() + 1) + ". ")
        }
        return null
    }

    /** What Enter does in a list: put in [insert] (line break and next marker), or take [delete] characters (the marker) away. */
    data class EnterStep(val insert: String, val delete: Int)

    /**
     * Enter with [before] in front of the cursor; null = not a list line. [cut] = [before] is not the whole text.
     * [more] = the item got text that [before] doesn't show yet, so it isn't empty.
     */
    fun enterStep(before: CharSequence, cut: Boolean = false, more: Boolean = false): EnterStep? {
        val at = before.lastIndexOf(NL)
        if (at < 0 && cut) return null
        val line = before.substring(at + 1).removePrefix("\u200B")
        val text = (if (more) line + "x" else line) + NL
        val r = afterEnter(text, text.length) ?: return null
        return if (r.cursor > text.length) EnterStep(NL + r.text.substring(text.length), 0) else EnterStep("", line.length)
    }

    private val itemStart = Regex("\\s*(?:• |\\d+\\. )?")

    /**
     * Does a list item (or a line) start right after [before], the text in front of the cursor? Then the next letter is a
     * capital. An invisible character in front of a checklist item doesn't count. [cut] = [before] is not the whole text.
     */
    fun startsItem(before: CharSequence, cut: Boolean = false): Boolean {
        val at = before.lastIndexOf(NL)
        if (at < 0 && cut) return false
        return itemStart.matches(before.substring(at + 1).removePrefix("\u200B"))
    }

    private fun insertAt(text: String, at: Int, s: String) = Result(text.substring(0, at) + s + text.substring(at), at + s.length)

    /** Empty item + Enter: remove the marker and the new line break. */
    private fun endList(text: String, lineStart: Int, cursor: Int) =
        Result(text.substring(0, lineStart) + text.substring(cursor), lineStart)

    private const val NL = '\n'

    data class Styled(val text: String, val spans: List<Span>, val cursor: Int)

    /**
     * Toggle "• " (or "1. " numbering when [numberedList]) on every line touched by [start]..[end].
     * Lines are changed one by one so the styles of their text move with it.
     */
    fun toggle(text: String, spans: List<Span>, start: Int, end: Int, numberedList: Boolean): Styled {
        val from = if (start == 0) 0 else text.lastIndexOf(NL, start - 1) + 1
        val toIdx = text.indexOf(NL, end).let { if (it < 0) text.length else it }
        val lineCount = text.substring(from, toIdx).count { it == NL } + 1
        val has = text.substring(from, toIdx).split(NL).all { if (numberedList) numbered.matches(it) else bullet.matches(it) }
        var t = text
        var sp = spans
        var lineStart = from
        for (n in 1..lineCount) {
            val lineEnd = t.indexOf(NL, lineStart).let { if (it < 0) t.length else it }
            val l = t.substring(lineStart, lineEnd)
            val bare = numbered.matchEntire(l)?.let { it.groupValues[1] + it.groupValues[3] }
                ?: bullet.matchEntire(l)?.let { it.groupValues[1] + it.groupValues[2] } ?: l
            val newLine = if (has) bare else if (numberedList) "$n. $bare" else "• $bare"
            val nt = t.substring(0, lineStart) + newLine + t.substring(lineEnd)
            sp = SpanOps.adjust(sp, t, nt, emptySet())
            t = nt
            lineStart += newLine.length + 1
        }
        return Styled(t, sp, (lineStart - 1).coerceIn(0, t.length))
    }
}
