package io.github.yashvanth1114.vaultnotes.data

/** Linking names to notes with the notes search, and finding the place a link leads to. Pure functions (unit-tested). */
object NoteLinks {

    /** A line of a note that has the name; [exact] = it holds nothing else (a heading). */
    data class Place(val block: Int, val range: IntRange, val line: String, val exact: Boolean)

    sealed interface Match {
        data object None : Match
        /** Several notes (or several places in the only note) fit: the owner has to choose. */
        data object Ask : Match
        data class One(val ref: NoteRef) : Match
    }

    private fun parse(name: String): Search.Query? =
        Search.parse(name.replace('"', ' ')).takeIf { !it.isEmpty && !it.literal && it.sequence.isNotEmpty() }

    private fun words(folded: String) = folded.split(' ').filter { it.isNotEmpty() }

    /** Numbers only (see [NoteRef]); spelled the same on every device. */
    fun lineHash(line: String): Int = line.trim().lowercase(java.util.Locale.ROOT).hashCode()

    /** Whether [title] is [name], apart from case, accents and punctuation. */
    fun sameName(name: String, title: String): Boolean {
        val q = parse(name) ?: return false
        return words(Search.fold(title).text) == q.sequence
    }

    /** Every line of [blocks] with the whole [name] in it, in reading order. */
    fun places(name: String, blocks: List<Block>): List<Place> {
        val q = parse(name) ?: return emptyList()
        val out = ArrayList<Place>()
        blocks.forEachIndexed { i, b ->
            var start = 0
            for (line in b.text.split('\n')) {
                if (line.isNotBlank()) Search.together(q, line, wholeOnly = true)?.let { r ->
                    out += Place(i, (start + r.first)..(start + r.last), line.trim(), words(Search.fold(line).text) == q.sequence)
                }
                start += line.length + 1
            }
        }
        return out
    }

    /** A link to [note], at place [index] of [places] (null = the best match when it is opened). */
    fun refTo(note: Note, places: List<Place> = emptyList(), index: Int? = null): NoteRef =
        if (index == null) NoteRef(note.id, note.created)
        else NoteRef(note.id, note.created, lineHash(places[index].line), index)

    fun refToTop(note: Note) = NoteRef(note.id, note.created, null, NoteRef.TOP)

    /**
     * The note [name] belongs to: the notes called exactly that, else those with it in the title, else those with it
     * in their text. Only whole names count, never guesses at typos. More than one in the closest group = [Match.Ask].
     */
    fun match(name: String, notes: List<Note>, haystack: (Note) -> Search.Haystack = Search::haystack): Match {
        val q = parse(name) ?: return Match.None
        val inTitle = notes.filter { Search.tier(q, haystack(it).foldedTitle) == 5 }
        val called = inTitle.filter { words(haystack(it).foldedTitle.text) == q.sequence }
        if (called.isNotEmpty()) return if (called.size == 1) Match.One(refToTop(called[0])) else Match.Ask
        if (inTitle.isNotEmpty()) {
            if (inTitle.size > 1) return Match.Ask
            // "Kohli and Root": go to the heading with the name, if there is one.
            val p = places(name, inTitle[0].blocks)
            val heading = p.indices.filter { p[it].exact }
            return Match.One(if (heading.size == 1) refTo(inTitle[0], p, heading[0]) else refToTop(inTitle[0]))
        }
        val inText = notes.filter { Search.tier(q, haystack(it).foldedBody) == 5 }
        if (inText.isEmpty()) return Match.None
        if (inText.size > 1) return Match.Ask
        val p = places(name, inText[0].blocks)
        val heading = p.indices.filter { p[it].exact }
        return when {
            p.isEmpty() -> Match.One(refTo(inText[0]))
            p.size == 1 -> Match.One(refTo(inText[0], p, 0))
            heading.size == 1 -> Match.One(refTo(inText[0], p, heading[0]))
            else -> Match.Ask
        }
    }

    /** The note [ref] leads to: the same id and creation time, else the creation time alone. */
    fun resolve(ref: NoteRef, name: String, notes: List<Note>): Note? {
        notes.firstOrNull { it.id == ref.id && it.created == ref.created }?.let { return it }
        val same = notes.filter { it.created == ref.created }
        // Notes imported together can share a creation time: then the one with the name.
        return if (same.size <= 1) same.firstOrNull() else same.firstOrNull { match(name, listOf(it)) != Match.None }
    }

    /** Where to scroll to in the opened note; null = the top. */
    fun locate(ref: NoteRef, name: String, title: String, blocks: List<Block>): FindInNote.Hit? {
        if (ref.nth == NoteRef.TOP) return null
        if (ref.line != null) {
            val q = parse(name)
            blocks.forEachIndexed { i, b ->
                var start = 0
                for (line in b.text.split('\n')) {
                    if (line.isNotBlank() && lineHash(line) == ref.line) {
                        val r = q?.let { Search.together(it, line, wholeOnly = true) } ?: (0 until line.length)
                        return FindInNote.Hit(i, (start + r.first)..(start + r.last))
                    }
                    start += line.length + 1
                }
            }
            places(name, blocks).getOrNull(ref.nth)?.let { return FindInNote.Hit(it.block, it.range) }
        }
        return FindInNote.best(name, title, blocks.map { if (it.isMedia) null else it.text })
    }
}
