package io.github.yashvanth1114.vaultnotes.data

/**
 * Where a linked name leads: a note, and a place in it. The note is known by [id], or by its creation time when the
 * id changed (moved between normal and private notes, restored from a backup). It holds numbers only, never words of
 * the other note, because the note with the link may be less protected than the one it leads to.
 *
 * The place: [nth] = [TOP] is the top of the note; [line] is the hash of the line to show ([NoteLinks.lineHash]) with
 * [nth] (which mention of the name it was) as a second try when that line was edited; [line] null = the best match.
 */
data class NoteRef(val id: Long, val created: Long, val line: Int? = null, val nth: Int = 0) {

    fun encode(): String = "$id,$created,${line ?: "-"},$nth"

    companion object {
        const val TOP = -1

        fun decode(s: String): NoteRef? {
            val p = s.split(',')
            if (p.size != 4) return null
            return NoteRef(
                p[0].toLongOrNull() ?: return null,
                p[1].toLongOrNull() ?: return null,
                if (p[2] == "-") null else p[2].toIntOrNull() ?: return null,
                p[3].toIntOrNull() ?: return null,
            )
        }
    }
}
