package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.FindInNote
import io.github.yashvanth1114.vaultnotes.data.NaturalOrder
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.data.searchFor
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** 0.2.6: the whole typed phrase ranks first ("ABC-482" before "ABC-4823"); title sort counts numbers. */
class WholeMatchAndTitleSortTest {
    private fun note(id: Long, body: String, title: String = "", pinned: Boolean = false) =
        Note(id = id, title = title, blocks = listOf(Block.Text(body)), pinned = pinned)

    @Test fun ticketNumberAsTypedComesFirst() {
        val notes = listOf(
            note(1, "ABC-4823 open"),
            note(2, "ABC-1482"),
            note(3, "ABC-123 done, 482 left", title = "ABC-123 and 482"),
            note(4, "ABC-4820"),
            note(5, "see ticket ABC-482 for the fix"),
            note(6, "482 then ABC-1"),
        )
        for (q in listOf("ABC-482", "abc 482", "ABC482", "abc‐482")) {
            val ids = notes.searchFor(q).map { it.id }
            assertEquals(q, 5L, ids.first())
            assertEquals(q, setOf(1L, 4L), ids.subList(1, 3).toSet()) // started the same: next
            if (q != "ABC482") assertEquals(q, 6, ids.size) // the rest are still listed below (one typed word needs that word)
        }
        // Written without the dash in the note also counts as the whole thing.
        assertEquals(setOf(5L, 7L), (notes + note(7, "ABC482")).searchFor("ABC-482").take(2).map { it.id }.toSet())
    }

    @Test fun whileTypingAPrefixStillFindsTheLongerNumbers() {
        val notes = listOf(note(1, "ABC-4823"), note(2, "ABC-48"))
        assertEquals(listOf(2L, 1L), notes.searchFor("ABC-48").map { it.id })
    }

    @Test fun jumpGoesToTheWholeMatchNotTheLongerOne() {
        val texts = listOf("first ABC-4823", "then ABC-482 here")
        val best = FindInNote.best("ABC-482", "", texts)!!
        assertEquals(1, best.block)
        assertEquals("ABC-482", texts[1].substring(best.range.first, best.range.last + 1))
    }

    @Test fun titleSortCountsNumbers() {
        val titles = listOf("Note 10", "Note 2", "Note 1", "Note 14", "note 3", "Apple", "Note 11", "Note 02")
        val sorted = titles.mapIndexed { i, t -> note(i.toLong(), "x", t) }.sortedFor(SortOrder.TITLE).map { it.title }
        assertEquals(listOf("Apple", "Note 1", "Note 2", "Note 02", "note 3", "Note 10", "Note 11", "Note 14"), sorted)
    }

    @Test fun naturalOrderBasics() {
        val o = NaturalOrder()
        assert(o.compare("a9", "a10") < 0)
        assert(o.compare("v1.2", "v1.10") < 0)
        assert(o.compare("가 2", "가 10") < 0)
        assert(o.compare("2", "abc") < 0 || o.compare("2", "abc") > 0)
        assertEquals(0, o.compare("Note 5", "Note 5"))
    }

    @Test fun pinnedStillFirstWithTitleSort() {
        val notes = listOf(note(1, "x", "Note 2"), note(2, "x", "Note 10", pinned = true))
        assertEquals(listOf(2L, 1L), notes.sortedFor(SortOrder.TITLE).map { it.id })
    }
}
