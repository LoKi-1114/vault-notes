package io.github.yashvanth1114.vaultnotes.data

/**
 * Names and codes that open a web page, for notes with a web page for their names ([WebSites]): the entries of lists,
 * names written like "Virat-Kohli/ Jasprit-Bumrah/ Glenn-Maxwell(Aus)", names with a hyphen and codes like "ABC-482".
 * Pure functions (unit-tested).
 */
object WebNames {

    /** A name or code in a text: characters [start] until [end]. */
    data class Name(val start: Int, val end: Int, val text: String)

    private val remark = Regex("""\([^)]*\)?|\[[^\]]*]?""")
    private val cut = Regex("""[/,;|]""")
    private val dash = Regex("""\s[-–—=]\s|:\s""")
    /** "Virat-Kohli", "Jean-Luc-Picard": every part starts with a capital. */
    private val hyphenName = Regex("""(?<![\p{L}\p{N}_@.-])\p{Lu}\p{L}+(?:-\p{Lu}\p{L}+)+(?![\p{L}\p{N}_@-])""")
    /** The same between slashes, where "Virat-kohli" and "virat-kohli" count as well. */
    private val looseHyphenName = Regex("""(?<![\p{L}\p{N}_@.-])\p{L}{2,}(?:-\p{L}{2,})+(?![\p{L}\p{N}_@-])""")
    private val code = Regex("""(?<![\p{L}\p{N}_@.-])(?:\p{L}{2,10}-\d{2,8}|\p{Lu}{2,10}\d{2,8})(?![\p{L}\p{N}_@-])""")

    private const val CACHE = 4000
    /** Lines looked at before, as this runs on a whole field for every letter typed. Only the last used ones are kept. */
    private val seen = object : LinkedHashMap<Pair<String, Boolean>, List<Name>>(256, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, Boolean>, List<Name>>) = size > CACHE
    }

    /** Forgets the lines of notes that were open: they may be private. */
    fun forget() = synchronized(seen) { seen.clear() }

    /** Every name in [text]. [item]: the text is a checklist item, so all of it is a list entry. */
    fun find(text: String, item: Boolean = false): List<Name> {
        val out = ArrayList<Name>()
        var s = 0
        while (s <= text.length) {
            val e = text.indexOf('\n', s).let { if (it < 0) text.length else it }
            if (e - s > 1) {
                val line = text.substring(s, e)
                val names = synchronized(seen) { seen.getOrPut(line to item) { inLine(line, item) } }
                names.mapTo(out) { it.copy(start = it.start + s, end = it.end + s) }
            }
            s = e + 1
        }
        return out
    }

    /** Every name in the note, in reading order, each once per block. */
    fun all(blocks: List<Block>): List<Name> = blocks.flatMap { if (it.isMedia) emptyList() else find(it.text, it is Block.Check) }

    private fun inLine(line: String, item: Boolean): List<Name> {
        if (line.none(Char::isLetter)) return emptyList() // "______", "12/10/2026"
        val out = ArrayList<Name>()
        val links = Links.find(line)
        fun add(start: Int, end: Int) {
            if (end <= start || links.any { start < it.end && end > it.start } || out.any { start < it.end && end > it.start }) return
            out += Name(start, end, line.substring(start, end))
        }
        // Same length as the line, with "(Aus)" blanked out, so places in it are places in the line.
        val plain = remark.replace(line) { " ".repeat(it.value.length) }
        val entry = if (item) line.trim() else NameLists.itemText(line)
        val from = if (entry == null) 0 else line.lastIndexOf(entry).coerceAtLeast(0)
        if (entry != null || '/' in plain) {
            val slashes = plain.indexOf('/', from) >= 0
            var s = from
            var first = true
            while (s <= plain.length) {
                val e = cut.find(plain, s)?.range?.first ?: plain.length
                part(plain, s, e, entry = entry != null, first, slashes)?.let { add(it.first, it.last + 1) }
                first = false
                s = e + 1
            }
        }
        for (m in hyphenName.findAll(plain)) add(m.range.first, m.range.last + 1)
        for (m in code.findAll(plain)) add(m.range.first, m.range.last + 1)
        return out.sortedBy { it.start }
    }

    /** The name in one piece of a line (between slashes or commas), or null. */
    private fun part(line: String, from: Int, to: Int, entry: Boolean, first: Boolean, slashes: Boolean): IntRange? {
        var s = from
        var e = to
        fun trim() {
            while (s < e && !line[s].isLetterOrDigit()) s++
            while (e > s && !line[e - 1].isLetterOrDigit() && line[e - 1] != '.') e--
            while (e > s && line[e - 1] == '.' && !(e - s >= 2 && line[e - 2].isUpperCase())) e--
        }
        trim()
        if (entry && first) {
            // "Virat Kohli - batsman", "Pelé: striker"
            dash.find(line.substring(s, e))?.let { if (it.range.first > 0) e = s + it.range.first }
        } else {
            // "Players: Virat-kohli"
            line.lastIndexOf(": ", (e - 1).coerceAtLeast(0)).let { if (it >= s) s = it + 2 }
        }
        trim()
        val t = line.substring(s, e)
        if (t.count(Char::isLetter) < 2 && code.find(t) == null) return null
        val words = t.split(' ', '\t').filter { it.isNotEmpty() }
        if (entry && first && words.size <= 6 && t.length <= 60) return s until e
        // Further pieces, or a line that is no list: only what looks like a name.
        val capitals = words.all { it[0].isUpperCase() || it[0].isDigit() || it.length <= 3 } && words[0][0].isUpperCase()
        if (words.size <= 4 && (capitals || (words.size <= 2 && words[0][0].isUpperCase()))) return s until e
        if (slashes) looseHyphenName.find(t)?.let { return s + it.range.first..s + it.range.last }
        return null
    }

    /**
     * The words to look [name] up with: "Virat-kohli" → "Virat kohli", "Glenn-Maxwell(Aus)" → "Glenn Maxwell". Codes
     * ("ABC-482") and hyphens inside a name of several words ("Emile Smith-Rowe") stay as they are.
     */
    fun words(name: String): String {
        val t = remark.replace(name, " ").trim().replace(Regex("""\s+"""), " ")
        return if (t.any(Char::isDigit) || ' ' in t) t else t.replace('-', ' ').replace('_', ' ')
    }

    /**
     * The full name for a short one: "Kohli" → "Virat Kohli" when exactly one longer name in the note has it. The part of
     * the note around it, between two rulers ("______"), is asked first. Never a guess: with two Kohlis it stays "Kohli".
     */
    fun fullName(name: String, blocks: List<Block>, block: Int, at: Int): String {
        val short = words(name)
        val key = Search.fold(short).text.trim()
        if (key.isEmpty() || key.any(Char::isDigit)) return short
        val longer = LinkedHashMap<String, Pair<String, Boolean>>() // key → as written, and whether it is in this part
        val (from, to) = part(blocks, block, at)
        blocks.forEachIndexed { i, b ->
            if (b.isMedia) return@forEachIndexed
            for (n in find(b.text, b is Block.Check)) {
                val w = words(n.text)
                val k = Search.fold(w).text.trim()
                if (k.length <= key.length || k.any(Char::isDigit) || " $key " !in " $k ") continue
                val here = (i > from.first || (i == from.first && n.start >= from.second)) && (i < to.first || (i == to.first && n.end <= to.second))
                longer[k] = (longer[k]?.first ?: w) to (here || longer[k]?.second == true)
            }
        }
        val near = longer.values.filter { it.second }
        return near.singleOrNull()?.first ?: longer.values.singleOrNull()?.first ?: short
    }

    private val ruler = Regex("""(?m)^[ \t]*[_=\-–—*~]{3,}[ \t]*$""")

    /** From the ruler above [at] in [block] to the one below it, as (block, offset) pairs. */
    private fun part(blocks: List<Block>, block: Int, at: Int): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        var from = 0 to 0
        var to = blocks.size to 0
        for (i in block downTo 0) {
            val r = ruler.findAll(blocks[i].text).lastOrNull { i < block || it.range.last < at } ?: continue
            from = i to r.range.last + 1
            break
        }
        for (i in block until blocks.size) {
            val r = ruler.findAll(blocks[i].text).firstOrNull { i > block || it.range.first >= at } ?: continue
            to = i to r.range.first
            break
        }
        return from to to
    }
}
