package io.github.yashvanth1114.vaultnotes.data

/** Inline text styles of a text block. */
enum class Style(val code: String) {
    BOLD("b"), ITALIC("i"), UNDERLINE("u"), STRIKE("s"), HIGHLIGHT("h"), BIG("g");

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code }
    }
}

/** [style] applies to characters start until end (exclusive). */
data class Span(val start: Int, val end: Int, val style: Style)

/** A note's content is a list of blocks: text, a checklist item, or a picture / drawing. */
sealed interface Block {
    data class Text(val text: String, val spans: List<Span> = emptyList()) : Block
    data class Check(val text: String, val done: Boolean = false) : Block

    /** A picture stored as a separate (possibly encrypted) file. [sketch] = drawing strokes, so it can be edited again. */
    data class Image(val id: String, val width: Int, val height: Int, val sketch: String? = null) : Block
}

val Block.text: String
    get() = when (this) {
        is Block.Text -> text
        is Block.Check -> text
        is Block.Image -> ""
    }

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
) {
    val plainText: String get() = blocks.filter { it !is Block.Image }.joinToString("\n") { it.text }

    val isBlank: Boolean get() = title.isBlank() && blocks.all { it !is Block.Image && it.text.isBlank() }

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
        // Collator: proper alphabetical order for every language (가나다, あいう, Thai, accents...).
        SortOrder.TITLE -> java.text.Collator.getInstance().let { col ->
            col.strength = java.text.Collator.SECONDARY
            sortedWith(compareBy(col) { it.title.ifBlank { it.plainText }.trim() })
        }
    }
    return byOrder.sortedByDescending { it.pinned } // stable: pinned first, order kept inside groups
}

/** True if this note matches [query] (see [Search]). */
fun Note.matches(query: String): Boolean {
    val q = Search.parse(query)
    return q.isEmpty || Search.level(q, Search.haystack(this)) != Search.Level.NONE
}
