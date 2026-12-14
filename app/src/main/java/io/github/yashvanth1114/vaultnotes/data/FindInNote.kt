package io.github.yashvanth1114.vaultnotes.data

/**
 * "Find in note": every place in the open note that matches a query, with the same forgiving matching as the
 * notes search (case, accents, brackets, small typos). Works the same for normal, locked and private notes,
 * because it only looks at the note that is open.
 */
object FindInNote {

    /**
     * One hit: [block] is the block index ([TITLE] for the title), [range] is in that block's text, [closeness] is
     * how close it is to the query (Search.HIT_*: the query as typed > words together > a whole word > part of a word).
     */
    data class Hit(val block: Int, val range: IntRange, val closeness: Int = Search.HIT_WORD)

    const val TITLE = -1

    /**
     * Every hit, closest match first: the query as typed (all of those, in reading order), then the words
     * together, then single words, then parts of words / typos. Inside each group: the title, then each block's text.
     */
    fun find(query: String, title: String, texts: List<String?>): List<Hit> {
        val q = Search.parse(query)
        if (q.isEmpty) return emptyList()
        val out = ArrayList<Hit>()
        Search.rankedHits(q, title).forEach { (r, c) -> out += Hit(TITLE, r, c) }
        texts.forEachIndexed { i, t -> if (!t.isNullOrEmpty()) Search.rankedHits(q, t).forEach { (r, c) -> out += Hit(i, r, c) } }
        return out.sortedWith(compareByDescending<Hit> { it.closeness }.thenBy { it.block }.thenBy { it.range.first })
    }

    /**
     * The best place to show for a note opened from the search results: where the query sits as typed (words
     * together; the query as a whole piece first), else the first hit in the first part (title or block) that has all the words, else the first hit.
     */
    fun best(query: String, title: String, texts: List<String?>): Hit? {
        val q = Search.parse(query)
        if (q.isEmpty) return null
        val parts = listOf(TITLE to title) + texts.mapIndexedNotNull { i, t -> if (t.isNullOrEmpty()) null else i to t }
        for ((i, t) in parts) Search.together(q, t, wholeOnly = true)?.let { return Hit(i, it) }
        for ((i, t) in parts) Search.together(q, t)?.let { return Hit(i, it) }
        val hits = find(query, title, texts)
        if (!q.literal && q.sequence.isNotEmpty()) for ((i, t) in parts) {
            if (Search.tier(q, Search.fold(t)) > 0) hits.firstOrNull { it.block == i }?.let { return it }
        }
        return hits.firstOrNull()
    }

    /**
     * The hit to start at: among the closest matches, the first one at or after [block]/[offset] (where the reader
     * is), else the first.
     */
    fun startAt(hits: List<Hit>, block: Int, offset: Int): Int {
        val best = hits.firstOrNull()?.closeness ?: return 0
        val i = hits.indexOfFirst { it.closeness == best && (it.block > block || (it.block == block && it.range.last >= offset)) }
        return if (i < 0) 0 else i
    }
}
