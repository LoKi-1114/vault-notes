package io.github.yashvanth1114.vaultnotes.data

/**
 * Notes made of parts with a ruler ("______") between them, each about one name that stands on its first line:
 *
 *     Virat Kohli
 *     (details)
 *     ______________
 *     Jasprit Bumrah
 *
 * Finds the part (or the whole note) a name belongs to. Pure functions (unit-tested).
 */
object Sections {

    /** The first line of a part: [line] as written (trimmed), at [start] in block [block]. */
    data class Heading(val block: Int, val start: Int, val line: String, val name: String)

    /** Where a name leads: [ref], in the note called [note]. */
    data class Target(val ref: NoteRef, val note: String)

    private val ruler = Regex("""\s*[_=\-–—*~]{3,}\s*""")

    fun isRuler(line: String) = ruler.matches(line)

    /** The headings of the parts of a note; none when it has no ruler. */
    fun headings(blocks: List<Block>): List<Heading> {
        val out = ArrayList<Heading>()
        var rulers = 0
        var first: Heading? = null // of the part being read
        var firstIsItem = false
        var lines = 0
        fun close() { first?.let { out += it }; first = null; firstIsItem = false; lines = 0 }
        blocks.forEachIndexed { i, b ->
            if (b.isMedia) return@forEachIndexed
            var s = 0
            for (line in b.text.split('\n')) {
                val start = s
                s += line.length + 1
                if (line.isBlank()) continue
                if (isRuler(line)) { close(); rulers++; continue }
                val item = if (b is Block.Check) line.trim() else NameLists.itemText(line)
                lines++
                if (lines == 1) {
                    firstIsItem = item != null
                    first = nameOf(item ?: line.trim())?.let { Heading(i, start, line.trim(), it) }
                } else if (lines == 2 && firstIsItem && item != null) first = null // the part is a list
            }
        }
        close()
        return if (rulers == 0) emptyList() else out
    }

    /** "Virat-Kohli (Ind):" → "Virat Kohli"; null for a sentence. */
    private fun nameOf(line: String): String? {
        val t = WebNames.words((NameLists.shortName(line) ?: line).trim().trimEnd(':', '=', '.'))
        return t.takeIf { it.any(Char::isLetterOrDigit) && it.length <= 60 && it.count { c -> c == ' ' } < 6 }
    }

    private fun foldedWords(name: String) = Search.fold(name).text.split(' ').filter { it.isNotEmpty() }

    /** All names that [notes] are about: their titles and the headings of their parts. Locked notes only have a title. */
    class Index(notes: List<Note>) {
        private class Entry(val words: List<String>, val target: Target)

        private val exact = HashMap<String, ArrayList<Target>>()
        private val sounds = HashMap<String, ArrayList<Target>>()
        private val byWord = HashMap<String, ArrayList<Entry>>()
        private val titles = HashMap<Long, String>()
        private val asked = HashMap<String, List<Target>>()

        init {
            for (n in notes) {
                val title = n.title.trim().ifEmpty { if (n.locked) "Locked note" else n.plainText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60) ?: "Untitled note" }
                titles[n.created] = title
                if (n.title.isNotBlank()) add(WebNames.words(n.title.trim()), Target(NoteLinks.refToTop(n), title))
                // Two parts with the same line can't be told apart by a link: the first one stands for both.
                for (h in headings(n.blocks).distinctBy { it.line }) add(h.name, Target(NoteRef(n.id, n.created, NoteLinks.lineHash(h.line), 0), title))
            }
        }

        private fun add(name: String, t: Target) {
            val w = foldedWords(name)
            if (w.isEmpty()) return
            exact.getOrPut(w.joinToString(" ")) { ArrayList() } += t
            // One word alone ("Shah" and "Saha") says too little to be sure.
            if (w.size > 1) sounds.getOrPut(NameSounds.key(w)) { ArrayList() } += t
            for (x in w.toSet()) byWord.getOrPut(x) { ArrayList() } += Entry(w, t)
        }

        /**
         * Where [name] leads: called exactly that; else in another order or a spelling that sounds the same ("Virat
         * Kholi"); else, for one word ("Kohli"), the only name that has it. Several = the owner has to choose.
         */
        fun find(name: String): List<Target> = synchronized(asked) { asked.getOrPut(name) { look(name) } }

        private fun look(name: String): List<Target> {
            val w = foldedWords(WebNames.words(name))
            if (w.isEmpty()) return emptyList()
            full(w).ifEmpty { null }?.let { return it }
            if (w.size > 1 || w[0].length < 3 || w[0].any(Char::isDigit)) return emptyList()
            val longer = byWord[w[0]].orEmpty()
            return if (longer.map { NameSounds.key(it.words) }.distinct().size == 1) longer.map { it.target }.distinct() else emptyList()
        }

        /** Only whole names, no "Kohli" for "Virat Kohli". */
        internal fun full(words: List<String>): List<Target> =
            exact[words.joinToString(" ")] ?: (if (words.size > 1) sounds[NameSounds.key(words)] else null) ?: emptyList()

        /** The name of the note [ref] leads to. */
        fun titleOf(ref: NoteRef): String? = titles[ref.created]
    }
}
