package io.github.yashvanth1114.vaultnotes.data

/** Web links and e-mail addresses written in a note's text. */
object Links {

    /** [text] is the link as written (what Copy copies); [target] is what Open opens. */
    data class Link(
        val start: Int, val end: Int, val text: String, val target: String, val isEmail: Boolean,
        /** For a name that leads to a web page: what the bar shows instead of [text], and under it where it leads. */
        val shown: String = text, val where: String? = null,
        /** The notes (or parts of notes) a name leads to; [target] is empty when it leads to no web page. */
        val notes: List<Sections.Target> = emptyList(),
    )

    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}""")

    private const val TLDS = "com|org|net|in|io|co|dev|app|me|edu|gov|info|xyz|ly|gg|tv|kr|jp|cn|th|uk|us|ca|au|de|fr|" +
        "nz|sg|my|id|ph|vn|tw|hk|ru|br|es|it|nl|se|ch|be|at|pl|ai|so|to|fm|news|shop|store|blog|site|online|link|page"

    private val url = Regex(
        """(?i)(?:https?://|www\.)[^\s<>"'`]+|(?<![@\w.-])(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+(?:$TLDS)\b(?:[/?#][^\s<>"'`]*)?""",
    )

    /**
     * Every link in [text]. No link has a space in it and every link has a dot inside, so only words like that are looked
     * at closely: this runs on the whole text for every letter typed.
     */
    fun find(text: String): List<Link> {
        var out: ArrayList<Link>? = null
        var checked = 0 // everything before this is done
        var dot = text.indexOf('.')
        while (dot >= 0) {
            if (dot >= checked && dot > 0 && dot + 1 < text.length && !isGap(text[dot - 1]) && !isGap(text[dot + 1])) {
                var s = dot
                while (s > 0 && !isGap(text[s - 1])) s--
                var e = dot
                while (e < text.length && !isGap(text[e])) e++
                val found = findIn(text.substring(s, e))
                if (found.isNotEmpty()) {
                    val list = out ?: ArrayList<Link>().also { out = it }
                    found.mapTo(list) { it.copy(start = it.start + s, end = it.end + s) }
                }
                checked = e
            }
            dot = text.indexOf('.', maxOf(dot + 1, checked))
        }
        return out ?: emptyList()
    }

    private fun isGap(c: Char) = c == ' ' || c == '\n' || c == '\t' || c == '\r'

    private fun findIn(text: String): List<Link> {
        val out = ArrayList<Link>()
        for (m in email.findAll(text)) {
            out += Link(m.range.first, m.range.last + 1, m.value, "mailto:" + m.value, true)
        }
        for (m in url.findAll(text)) {
            val start = m.range.first
            if (out.any { start < it.end && m.range.last + 1 > it.start }) continue
            val raw = trimEnd(m.value)
            if (raw.isEmpty() || !raw.contains('.')) continue
            val target = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
            out += Link(start, start + raw.length, raw, target, false)
        }
        return out.sortedBy { it.start }
    }

    /** The link at [offset] (cursor position), if any. A cursor right after the last character still counts. */
    fun at(text: String, offset: Int): Link? = find(text).firstOrNull { offset in it.start..it.end }

    /** Drop punctuation that ends a sentence, and a ")" that closes a bracket opened before the link. */
    private fun trimEnd(s: String): String {
        var r = s
        while (r.isNotEmpty()) {
            val c = r.last()
            r = when {
                c in ".,;:!?'\"*" -> r.dropLast(1)
                c == ')' && r.count { it == '(' } < r.count { it == ')' } -> r.dropLast(1)
                c == ']' && r.count { it == '[' } < r.count { it == ']' } -> r.dropLast(1)
                else -> return r
            }
        }
        return r
    }
}
