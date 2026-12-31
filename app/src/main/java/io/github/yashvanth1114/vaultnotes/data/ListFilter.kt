package io.github.yashvanth1114.vaultnotes.data

/**
 * "Filter by lists": the titles of lists are categories ("Cricket", "30s", "Men"), and a name can be in many of them.
 * Finds the names of a note that are in all (or any) of the ticked ones. Pure functions (unit-tested).
 */
object ListFilter {

    /** The lists with the title [name]; [key] = the title without case, accents and punctuation. [names] are name keys. */
    data class Category(val key: String, val name: String, val names: Set<String>)

    /** What is ticked: names in all ticked lists, or in [any] of them. */
    data class Choice(val ticked: Set<String> = emptySet(), val any: Boolean = false)

    private fun key(text: String) = Search.fold(text).text.trim()

    /** The name without a remark: "Jasprit Bumrah - 32" → "Jasprit Bumrah". */
    private fun nameOf(e: NameLists.Entry) = NameLists.shortName(e.text) ?: e.text

    private class Read(val lists: List<List<NameLists.Entry>>, val categories: List<Category>)

    private fun read(title: String, blocks: List<Block>): Read {
        val lists = NameLists.all(blocks)
        val out = LinkedHashMap<String, Category>()
        for (l in lists) {
            // A note that is one list without a title of its own: the note's title says what it is.
            val name = NameLists.heading(blocks, l) ?: title.trim().trimEnd(':').takeIf { lists.size == 1 } ?: continue
            val k = key(name).ifEmpty { null } ?: continue
            val names = l.mapNotNullTo(LinkedHashSet()) { key(nameOf(it)).ifEmpty { null } }
            out[k] = out[k]?.let { it.copy(names = it.names + names) } ?: Category(k, name, names)
        }
        return Read(lists, out.values.toList())
    }

    /** The titled lists of a note. */
    fun categories(title: String, blocks: List<Block>): List<Category> = read(title, blocks).categories

    /**
     * Shorter spellings → the full name: "bumrah" → "jasprit bumrah", when only one longer name has those words.
     * "harmanpreet" with a Harmanpreet Kaur and a Harmanpreet Singh stays on its own: never a guess.
     */
    private fun fullNames(all: Set<String>): Map<String, String> {
        val byWord = HashMap<String, ArrayList<String>>()
        for (n in all) for (w in n.split(' ').toSet()) byWord.getOrPut(w) { ArrayList() } += n
        val out = HashMap<String, String>()
        for (n in all) {
            val longer = byWord[n.substringBefore(' ')].orEmpty().filter { it.length > n.length && " $it ".contains(" $n ") }
            if (longer.size == 1) out[n] = longer[0]
        }
        return out
    }

    /**
     * The filter of the note with [title] and [blocks]. [others]: the lists of other notes; those that share a name with
     * this note's lists are offered too, so "30s" can be a note of its own.
     */
    fun of(title: String, blocks: List<Block>, others: List<Category> = emptyList()): Filter {
        val own = read(title, blocks)
        val entries = own.lists.flatten()
        val raw = entries.map { key(nameOf(it)) }
        val full = fullNames((raw + own.categories.flatMap { it.names } + others.flatMap { it.names }).filterTo(HashSet()) { it.isNotEmpty() })
        fun Category.whole() = copy(names = names.mapTo(LinkedHashSet()) { full[it] ?: it })
        val places = entries.indices.filter { raw[it].isNotEmpty() }.map { (full[raw[it]] ?: raw[it]) to entries[it] }
        val here = places.mapTo(LinkedHashSet()) { it.first }
        val mine = LinkedHashMap<String, Category>()
        own.categories.forEach { mine[it.key] = it.whole() }
        val more = LinkedHashMap<String, Category>()
        for (c in others.map { it.whole() }) {
            if (c.names.none { it in here }) continue
            val into = if (c.key in mine) mine else more
            into[c.key] = into[c.key]?.let { it.copy(names = it.names + c.names) } ?: c
        }
        return Filter(mine.values.toList(), more.values.toList(), places, here)
    }

    /** [own]: this note's lists; [more]: lists of other notes; [places]: every name in this note's lists, in reading order. */
    class Filter internal constructor(
        val own: List<Category>, val more: List<Category>,
        private val places: List<Pair<String, NameLists.Entry>>, private val here: Set<String>,
    ) {
        val categories get() = own + more

        /** Keys of this note's names that fit. Ticked lists that are gone don't count. */
        fun matches(choice: Choice): Set<String> {
            val sets = categories.filter { it.key in choice.ticked }.map { it.names }
            if (sets.isEmpty()) return emptySet()
            return here.filterTo(LinkedHashSet()) { n -> if (choice.any) sets.any { n in it } else sets.all { n in it } }
        }

        /** How many names there would be with [c] ticked as well (with "any": how many it has). */
        fun count(c: Category, choice: Choice): Int =
            if (choice.any) here.count { it in c.names } else matches(choice.copy(ticked = choice.ticked + c.key)).size

        /** The names that fit, as written where they are longest, in reading order. */
        fun names(choice: Choice): List<Pair<String, String>> {
            val fit = matches(choice)
            val out = LinkedHashMap<String, String>()
            for ((k, e) in places) if (k in fit) nameOf(e).let { t -> if (t.length > (out[k]?.length ?: 0)) out[k] = t }
            return out.toList()
        }

        /** Every place where a fitting name is in this note's lists; only the place(s) of [name] if given. */
        fun hits(choice: Choice, name: String? = null): List<FindInNote.Hit> {
            val fit = matches(choice)
            return places.filter { (k, _) -> k in fit && (name == null || k == name) }.map { hit(it.second) }
        }

        /** Where the arrows stop: the first place of every fitting name (its other places are only marked). */
        fun stops(choice: Choice): List<FindInNote.Hit> {
            val fit = matches(choice)
            return places.filter { it.first in fit }.distinctBy { it.first }.map { hit(it.second) }
        }

        private fun hit(e: NameLists.Entry) = FindInNote.Hit(e.block, e.start until e.start + nameOf(e).length)

        /** "Cricket + 30s", or "Cricket or 30s". */
        fun label(choice: Choice): String =
            categories.filter { it.key in choice.ticked }.joinToString(if (choice.any) " or " else " + ") { it.name }
    }
}
