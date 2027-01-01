package io.github.yashvanth1114.vaultnotes.data

/** Inline text styles of a text block. LINK = words linked to another note or to a web page (see [Span]). */
enum class Style(val code: String) {
    BOLD("b"), ITALIC("i"), UNDERLINE("u"), STRIKE("s"), HIGHLIGHT("h"), BIG("g"), LINK("l");

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code }
    }
}

/**
 * [style] applies to characters start until end (exclusive). Where a LINK leads: [ref] = a note, or [web] = a web address,
 * or a name to look up on the note's [Note.site].
 */
data class Span(val start: Int, val end: Int, val style: Style, val ref: NoteRef? = null, val web: String? = null)

/** A note's content is a list of blocks: text, a checklist item, a picture / drawing, or a random picker. */
sealed interface Block {
    data class Text(val text: String, val spans: List<Span> = emptyList()) : Block
    /** [links]: names in the item linked to other notes (LINK spans only). */
    data class Check(val text: String, val done: Boolean = false, val links: List<Span> = emptyList()) : Block

    /** A picture stored as a separate (possibly encrypted) file. [sketch] = drawing strokes, so it can be edited again. */
    data class Image(val id: String, val width: Int, val height: Int, val sketch: String? = null) : Block

    /** A random picker (spin wheel). [items] null = the names of the list next to it, as they are when it is used. */
    data class Wheel(
        val items: List<String>? = null,
        /** Don't pick the same name twice; [picked] = who has been, in order. */
        val once: Boolean = false, val picked: List<String> = emptyList(),
    ) : Block
}

val Block.text: String
    get() = when (this) {
        is Block.Text -> text
        is Block.Check -> text
        is Block.Image, is Block.Wheel -> ""
    }

/** A block without text of its own: a picture or a random picker. */
val Block.isMedia: Boolean get() = this is Block.Image || this is Block.Wheel

data class Note(
    val id: Long = 0,
    val title: String = "",
    val blocks: List<Block> = listOf(Block.Text("")),
    /** Index into NoteColors (0 = plain). */
    val color: Int = 0,
    val pinned: Boolean = false,
    val folder: String? = null,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    /** When it went to the trash; null = not deleted. */
    val deleted: Long? = null,
    /** Public notes only: content is encrypted and needs fingerprint to open. In lists a locked note has no blocks. */
    val locked: Boolean = false,
    /** Reminder time (epoch ms) or null. */
    val reminder: Long? = null,
    /** Ids of the note's pictures. Kept outside the encrypted content so files can be cleaned up without a key. */
    val imageIds: List<String> = emptyList(),
    /** The web page this note's names and codes open (see [WebSites]), or null. Part of the secret content of a locked note. */
    val site: String? = null,
    /** Names in this note open the note, or the part of a note, that is about them (see [Sections]). */
    val sections: Boolean = false,
) {
    val plainText: String get() = blocks.filter { !it.isMedia }.joinToString("\n") { it.text }

    /** Length of [plainText], without building it. */
    val textLength: Int get() = blocks.sumOf { if (it.isMedia) 0 else it.text.length + 1 }.let { if (it > 0) it - 1 else 0 }

    val isBlank: Boolean get() = title.isBlank() && blocks.all { !it.isMedia && it.text.isBlank() }

    val isChecklist: Boolean get() = blocks.any { it is Block.Check }

    /** Picture ids found in the blocks (for a note with its content loaded). */
    val blockImageIds: List<String> get() = blocks.filterIsInstance<Block.Image>().map { it.id }
}

enum class SortOrder(val label: String) {
    EDITED("Date edited"),
    CREATED("Date created"),
    TITLE("Title"),
}

fun List<Note>.sortedFor(order: SortOrder): List<Note> {
    val byOrder = when (order) {
        SortOrder.EDITED -> sortedByDescending { it.updated }
        SortOrder.CREATED -> sortedByDescending { it.created }
        // Each note's key is built once, not again for every comparison (plainText joins the whole note).
        SortOrder.TITLE -> NaturalOrder().let { order ->
            map { it to it.title.ifBlank { it.plainText }.trim() }.sortedWith(compareBy(order) { it.second }).map { it.first }
        }
    }
    return byOrder.sortedByDescending { it.pinned } // stable: pinned first, order kept inside groups
}

/**
 * Title order the way people count: "Note 2" before "Note 10". Runs of digits compare by their value (leading zeros
 * ignored, then fewer zeros first); the text between them compares with a Collator, so every language keeps its
 * proper alphabetical order (가나다, あいう, Thai, accents...).
 */
class NaturalOrder : Comparator<String> {
    private val col = java.text.Collator.getInstance().apply { strength = java.text.Collator.SECONDARY }

    private fun chunks(s: String): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val digit = Character.isDigit(s[i])
            var j = i + 1
            while (j < s.length && Character.isDigit(s[j]) == digit) j++
            out += s.substring(i, j); i = j
        }
        return out
    }

    override fun compare(a: String, b: String): Int {
        val x = chunks(a); val y = chunks(b)
        for (k in 0 until minOf(x.size, y.size)) {
            val p = x[k]; val q = y[k]
            val c = if (Character.isDigit(p[0]) && Character.isDigit(q[0])) compareNumbers(p, q) else col.compare(p, q)
            if (c != 0) return c
        }
        return if (x.size != y.size) x.size.compareTo(y.size) else col.compare(a, b)
    }

    private fun compareNumbers(p: String, q: String): Int {
        val a = p.trimStart('0', '٠', '०'); val b = q.trimStart('0', '٠', '०')
        if (a.length != b.length) return a.length.compareTo(b.length)
        for (i in a.indices) {
            val c = Character.digit(a[i], 10).compareTo(Character.digit(b[i], 10))
            if (c != 0) return c
        }
        return p.length.compareTo(q.length)
    }
}

/** True if this note matches [query] (see [Search]). */
fun Note.matches(query: String): Boolean {
    val q = Search.parse(query)
    return q.isEmpty || Search.level(q, Search.haystack(this)) != Search.Level.NONE
}
