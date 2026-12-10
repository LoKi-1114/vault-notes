package io.github.yashvanth1114.vaultnotes.data

/**
 * "Find in note": every place in the open note that matches a query, with the same forgiving matching as the
 * notes search (case, accents, brackets, small typos). Works the same for normal, locked and private notes,
 * because it only looks at the note that is open.
 */
object FindInNote {

    /** One hit: [block] is the block index ([TITLE] for the title), [range] is in that block's text. */
    data class Hit(val block: Int, val range: IntRange)

    const val TITLE = -1

    /** Hits in reading order: the title first, then each block's text (pictures have none). */
    fun find(query: String, title: String, texts: List<String?>): List<Hit> {
        val q = Search.parse(query)
        if (q.isEmpty) return emptyList()
        val out = ArrayList<Hit>()
        Search.highlights(q, title).forEach { out += Hit(TITLE, it) }
        texts.forEachIndexed { i, t -> if (!t.isNullOrEmpty()) Search.highlights(q, t).forEach { out += Hit(i, it) } }
        return out
    }

    /** The hit to start at: the first one at or after [block]/[offset] (where the reader is), else the first. */
    fun startAt(hits: List<Hit>, block: Int, offset: Int): Int {
        val i = hits.indexOfFirst { it.block > block || (it.block == block && it.range.last >= offset) }
        return if (i < 0) 0 else i
    }
}
