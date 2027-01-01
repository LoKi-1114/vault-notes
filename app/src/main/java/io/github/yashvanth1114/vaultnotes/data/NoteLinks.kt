package io.github.yashvanth1114.vaultnotes.data

/** Linking names to notes with the notes search, and finding the place a link leads to. Pure functions (unit-tested). */
object NoteLinks {

    /** A line of a note that has the name; [exact] = it holds nothing else (a heading). */
    data class Place(val block: Int, val range: IntRange, val line: String, val exact: Boolean)

    sealed interface Match {
        data object None : Match
        /** Several notes (or several places in the only note) fit: the owner has to choose. */
        data object Ask : Match
        /** Only notes that may be meant (a typo, an initial, half the name): the owner has to say. */
        data object Guess : Match
        data class One(val ref: NoteRef) : Match
    }

    private fun parse(name: String): Search.Query? =
        Search.parse(name.replace('"', ' ')).takeIf { !it.isEmpty && !it.literal && it.sequence.isNotEmpty() }

    private fun words(folded: String) = folded.split(' ').filter { it.isNotEmpty() }

    /** Numbers only (see [NoteRef]); spelled the same on every device. */
    fun lineHash(line: String): Int = line.trim().lowercase(java.util.Locale.ROOT).hashCode()

    /** Whether [title] is [name], apart from case, accents, punctuation, word order and how it is spelled ([NameSounds]). */
    fun sameName(name: String, title: String): Boolean {
        val q = parse(name) ?: return false
        return NameSounds.key(words(Search.fold(title).text)) == NameSounds.key(q.sequence)
    }

    /** Where [q] is in [line] as same-sounding words in any order, or null. */
    private fun soundsIn(q: Search.Query, line: String): IntRange? {
        val f = Search.fold(line)
        val at = f.words
        val i = NameSounds.find(NameSounds.key(q.sequence), q.sequence.size, at.map { it.second })
        if (i < 0) return null
        val last = at[i + q.sequence.size - 1]
        return f.original(at[i].first, last.first + last.second.length)
    }

    private fun rangeIn(q: Search.Query, line: String): IntRange? = Search.together(q, line, wholeOnly = true) ?: soundsIn(q, line)

    /** Every line of [blocks] with the whole [name] in it, in reading order; if there is none, those with it spelled differently. */
    fun places(name: String, blocks: List<Block>): List<Place> {
        val q = parse(name) ?: return emptyList()
        return places(q, blocks) { Search.together(q, it, wholeOnly = true) }.ifEmpty { places(q, blocks) { soundsIn(q, it) } }
    }

    private fun places(q: Search.Query, blocks: List<Block>, find: (String) -> IntRange?): List<Place> {
        val key = NameSounds.key(q.sequence)
        val out = ArrayList<Place>()
        blocks.forEachIndexed { i, b ->
            var start = 0
            for (line in b.text.split('\n')) {
                if (line.isNotBlank()) find(line)?.let { r ->
                    out += Place(i, (start + r.first)..(start + r.last), line.trim(), NameSounds.key(words(Search.fold(line).text)) == key)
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

    fun match(name: String, notes: List<Note>, haystack: (Note) -> Search.Haystack = Search::haystack): Match =
        Matcher(notes, haystack).match(name)

    /** Finds the notes for many names; what it works out about [notes] is kept from one name to the next. */
    class Matcher(private val notes: List<Note>, haystack: (Note) -> Search.Haystack = Search::haystack) {
        private val hay by lazy { notes.map(haystack) }
        private val titles by lazy { hay.map { words(it.foldedTitle.text) } }
        /** The parts of notes alone: titles are looked at first. */
        private val sections by lazy { Sections.Index(notes.map { it.copy(title = "") }) }
        private val titleKeys by lazy { titles.map { NameSounds.key(it) } }
        private val bodySounds by lazy { hay.map { h -> words(h.foldedBody.text).toSet().mapTo(HashSet()) { NameSounds.sound(it) } } }

        /**
         * The note [name] belongs to, closest first: the notes called exactly that; called that in another word order or a
         * spelling that sounds the same; with a part about it ([Sections]); with it in the title; with it in their text. More than one in the closest group =
         * [Match.Ask]. Titles that only come close are never linked by themselves: [Match.Guess].
         */
        fun match(name: String): Match {
            val q = parse(name) ?: return Match.None
            exactTitle(q)?.let { return it }
            val key = NameSounds.key(q.sequence)
            val same = notes.indices.filter { titleKeys[it] == key }
            // One word alone ("Shah" and "Saha") says too little to be sure.
            if (same.isNotEmpty()) return if (same.size > 1) Match.Ask else if (q.sequence.size == 1) Match.Guess else Match.One(refToTop(notes[same[0]]))
            sections.full(q.sequence).let { if (it.isNotEmpty()) return it.singleOrNull()?.let { t -> Match.One(t.ref) } ?: Match.Ask }
            inTitle(name, q)?.let { return it }
            val size = q.sequence.size
            val part = if (size < 2) emptyList() else notes.indices.filter { NameSounds.find(key, size, titles[it]) >= 0 }
            if (part.isNotEmpty()) return if (part.size > 1) Match.Ask else Match.One(refToTop(notes[part[0]]))
            val close = titles.any { NameSounds.close(q.sequence, it) }
            val text = inText(name, q)
            // Another note only mentions the name, and one may be about it with a typo in its title.
            if (close) return if (text == Match.None) Match.Guess else Match.Ask
            return text
        }

        /** The notes that [name] may mean by their titles, surest first. */
        fun near(name: String): List<Note> {
            val q = parse(name) ?: return emptyList()
            val key = NameSounds.key(q.sequence)
            fun rank(i: Int) = when {
                titles[i] == q.sequence -> 0
                titleKeys[i] == key -> 1
                NameSounds.find(key, q.sequence.size, titles[i]) >= 0 -> 2
                NameSounds.close(q.sequence, titles[i]) -> 3
                else -> 9
            }
            return notes.indices.map { it to rank(it) }.filter { it.second < 9 }.sortedBy { it.second }.map { notes[it.first] }
        }

        private fun exactTitle(q: Search.Query): Match? {
            val called = notes.indices.filter { titles[it] == q.sequence }
            return if (called.isEmpty()) null else if (called.size == 1) Match.One(refToTop(notes[called[0]])) else Match.Ask
        }

        private fun inTitle(name: String, q: Search.Query): Match? {
            val inTitle = notes.filterIndexed { i, _ -> Search.tier(q, hay[i].foldedTitle) == 5 }
            if (inTitle.isEmpty()) return null
            if (inTitle.size > 1) return Match.Ask
            // "Kohli and Root": go to the heading with the name, if there is one.
            val p = places(name, inTitle[0].blocks)
            val heading = p.indices.filter { p[it].exact }
            return Match.One(if (heading.size == 1) refTo(inTitle[0], p, heading[0]) else refToTop(inTitle[0]))
        }

        /** The places of [name] in [n] that say something: being on another list ("30s: 1. Joe Root") doesn't. */
        private fun telling(name: String, key: String, n: Note): List<IndexedValue<Place>> = places(name, n.blocks).withIndex().filter { (_, p) ->
            if (n.blocks[p.block] is Block.Check) !p.exact
            else NameLists.itemText(p.line)?.let { NameSounds.key(words(Search.fold(it).text)) != key } ?: true
        }

        private fun inText(name: String, q: Search.Query): Match {
            val sounds = q.sequence.map { NameSounds.sound(it) }
            val key = NameSounds.key(q.sequence)
            val found = notes.indices.filter { Search.tier(q, hay[it].foldedBody) == 5 || (sounds.size > 1 && bodySounds[it].containsAll(sounds)) }
                .map { notes[it] to telling(name, key, notes[it]) }.filter { it.second.isNotEmpty() }
            if (found.isEmpty()) return Match.None
            if (found.size > 1) return Match.Ask
            val (note, p) = found[0]
            val all = places(name, note.blocks)
            val heading = p.filter { it.value.exact }
            return when {
                p.size == 1 -> Match.One(refTo(note, all, p[0].index))
                heading.size == 1 -> Match.One(refTo(note, all, heading[0].index))
                else -> Match.Ask
            }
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
            // The same line can be there twice, in an overview and above the part about it: then the part.
            val part = Sections.headings(blocks).firstOrNull { lineHash(it.line) == ref.line }
            blocks.forEachIndexed { i, b ->
                var start = 0
                for (line in b.text.split('\n')) {
                    if (line.isNotBlank() && lineHash(line) == ref.line && (part == null || (part.block == i && part.start == start))) {
                        val r = q?.let { rangeIn(it, line) } ?: (0 until line.length)
                        return FindInNote.Hit(i, (start + r.first)..(start + r.last))
                    }
                    start += line.length + 1
                }
            }
            // The line was changed: the part that is (still) about the name, else the same mention as before.
            Sections.headings(blocks).filter { sameName(name, it.name) }.singleOrNull()?.let { h ->
                return FindInNote.Hit(h.block, h.start until h.start + blocks[h.block].text.substring(h.start).substringBefore('\n').trimEnd().length)
            }
            places(name, blocks).getOrNull(ref.nth)?.let { return FindInNote.Hit(it.block, it.range) }
        }
        return FindInNote.best(name, title, blocks.map { if (it.isMedia) null else it.text })
    }
}
