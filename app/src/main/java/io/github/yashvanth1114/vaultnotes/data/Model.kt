package io.github.yashvanth1114.vaultnotes.data

/** A note's content is a list of blocks: free text, or one checklist item. */
sealed interface Block {
    data class Text(val text: String) : Block
    data class Check(val text: String, val done: Boolean = false) : Block
}

val Block.text: String
    get() = when (this) {
        is Block.Text -> text
        is Block.Check -> text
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
) {
    val plainText: String get() = blocks.joinToString("\n") { it.text }

    val isBlank: Boolean get() = title.isBlank() && blocks.all { it.text.isBlank() }

    val isChecklist: Boolean get() = blocks.any { it is Block.Check }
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
        SortOrder.TITLE -> sortedBy { it.title.ifBlank { it.plainText }.lowercase() }
    }
    return byOrder.sortedByDescending { it.pinned } // stable: pinned first, order kept inside groups
}

/** Search used for private notes (which are only ever decrypted in memory). */
fun Note.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return title.contains(q, ignoreCase = true) || blocks.any { it.text.contains(q, ignoreCase = true) }
}
