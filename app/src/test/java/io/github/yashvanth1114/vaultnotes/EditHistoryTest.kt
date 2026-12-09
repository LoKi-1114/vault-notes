package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Caret
import io.github.yashvanth1114.vaultnotes.data.EditHistory
import io.github.yashvanth1114.vaultnotes.data.fitTo
import io.github.yashvanth1114.vaultnotes.data.keptSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {
    private var now = 10_000L
    private fun history(initial: String) = EditHistory(initial, clock = { now })

    /** Types [s] one character at a time into block 0, starting at [from], 100 ms apart. */
    private fun EditHistory<String>.type(text: String, from: Int, s: String): String {
        var t = text
        s.forEachIndexed { k, ch ->
            now += 100
            t = t.substring(0, from + k) + ch + t.substring(from + k)
            record(t, false, Caret(0, from + k + 1))
        }
        return t
    }

    @Test fun undoPutsCursorWhereTheChangeWas() {
        val h = history("Hello world, this is a long note")
        h.moveCaret(Caret(0, 5)) // tapped after "Hello"
        val t = h.type("Hello world, this is a long note", 5, " there")
        assertEquals("Hello there world, this is a long note", t)
        val (state, caret) = h.undo()!!
        assertEquals("Hello world, this is a long note", state)
        assertEquals(Caret(0, 5), caret) // not the end of the note
        val (again, after) = h.redo()!!
        assertEquals(t, again)
        assertEquals(Caret(0, 11), after)
    }

    @Test fun typingBurstIsOneStep() {
        val h = history("")
        h.moveCaret(Caret(0, 0))
        h.type("", 0, "abc")
        assertEquals("" to Caret(0, 0), h.undo())
        assertFalse(h.canUndo)
    }

    @Test fun pauseStartsANewStep() {
        val h = history("")
        h.moveCaret(Caret(0, 0))
        val t = h.type("", 0, "ab")
        now += 2_000
        h.type(t, 2, "cd")
        assertEquals("ab" to Caret(0, 2), h.undo())
        assertEquals("" to Caret(0, 0), h.undo())
    }

    @Test fun movingTheCursorStartsANewStep() {
        val h = history("one two")
        h.moveCaret(Caret(0, 3))
        val t = h.type("one two", 3, "X") // "oneX two"
        h.moveCaret(Caret(0, 0)) // quick tap at the start, within the grouping time
        val t2 = h.type(t, 0, "Y")
        assertEquals("YoneX two", t2)
        assertEquals("oneX two" to Caret(0, 0), h.undo())
        assertEquals("one two" to Caret(0, 3), h.undo())
    }

    @Test fun structuralChangesAreSeparateSteps() {
        val h = history("a")
        h.moveCaret(Caret(0, 1))
        h.record("a!", true, Caret(1, 0))
        now += 100
        h.record("a!?", true, Caret(2, 0))
        assertEquals("a!" to Caret(1, 0), h.undo())
        assertEquals("a" to Caret(0, 1), h.undo())
    }

    @Test fun newChangeClearsRedo() {
        val h = history("a")
        h.record("ab", true, Caret(0, 2))
        h.undo()
        assertTrue(h.canRedo)
        h.record("ac", true, Caret(0, 2))
        assertFalse(h.canRedo)
        assertNull(h.redo())
    }

    @Test fun sameStateOnlyMovesCaret() {
        val h = history("a")
        assertFalse(h.record("a", false, Caret(0, 1)))
        assertEquals(Caret(0, 1), h.caret)
        assertFalse(h.canUndo)
    }

    @Test fun limitDropsOldest() {
        val h = EditHistory("0", limit = 3, clock = { now })
        for (i in 1..5) h.record("$i", true, null)
        assertEquals("4", h.undo()!!.first)
        assertEquals("3", h.undo()!!.first)
        assertEquals("2", h.undo()!!.first)
        assertNull(h.undo())
    }

    @Test fun caretFitsTheBlocks() {
        val blocks = listOf(Block.Text("hello"), Block.Image("p", 1, 1), Block.Check("milk"))
        assertEquals(Caret(0, 5), Caret(0, 99).fitTo(blocks, 0))
        assertEquals(Caret(2, 0), Caret(1, 3).fitTo(blocks, 0)) // picture → next item
        assertEquals(Caret(2, 4), Caret(7, 9).fitTo(blocks, 0)) // past the end → last block
        assertEquals(Caret(0, 5), Caret(1, 0).fitTo(listOf(Block.Text("hello"), Block.Image("p", 1, 1)), 0))
        assertNull(Caret(0, 0).fitTo(listOf(Block.Image("p", 1, 1)), 0))
        assertEquals(Caret(Caret.TITLE, 3), Caret(Caret.TITLE, 10).fitTo(blocks, 3))
    }

    @Test fun rebuiltBlocksKeepTheirCursor() {
        assertEquals(4 to 4, keptSelection("some text", 4, 4, "some text"))
        assertEquals(2 to 6, keptSelection("some text", 2, 6, "some text"))
        assertEquals(5 to 5, keptSelection("some text", 4, 4, "other"))
        assertEquals(3 to 3, keptSelection(null, 0, 0, "new"))
    }
}
