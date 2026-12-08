package io.github.yashvanth1114.vaultnotes.data

/** Web links and e-mail addresses written in a note's text. */
object Links {

    /** [text] is the link as written (what Copy copies); [target] is what Open opens. */
    data class Link(val start: Int, val end: Int, val text: String, val target: String, val isEmail: Boolean)

    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}""")

    private const val TLDS = "com|org|net|in|io|co|dev|app|me|edu|gov|info|xyz|ly|gg|tv|kr|jp|cn|th|uk|us|ca|au|de|fr|" +
        "nz|sg|my|id|ph|vn|tw|hk|ru|br|es|it|nl|se|ch|be|at|pl|ai|so|to|fm|news|shop|store|blog|site|online|link|page"

    private val url = Regex(
        """(?i)(?:https?://|www\.)[^\s<>"'`]+|(?<![@\w.-])(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+(?:$TLDS)\b(?:[/?#][^\s<>"'`]*)?""",
    )

    fun find(text: String): List<Link> {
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
