package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.FindInNote
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.searchFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** Notes that have the query as typed come first; tapping a result jumps to that place. */
class SearchOrderTest {
    private fun note(id: Long, body: String, title: String = "") = Note(id = id, title = title, blocks = listOf(Block.Text(body)))

    @Test fun wordsTogetherAsTypedComeFirst() {
        val notes = listOf(
            note(1, "the river is cold"),
            note(2, "flowers for tom, driver later"),
            note(3, "for t... driver? tomorrow"),
            note(4, "Call the driver for tomorrow at 9"),
        )
        // Typing in progress and fully typed: the note with the words together is first.
        assertEquals(4L, notes.searchFor("driver for t").first().id)
        assertEquals(4L, notes.searchFor("driver for tomorrow").first().id)
        assertEquals(4L, notes.searchFor("Driver, for tomorrow!").first().id)
    }

    @Test fun typedOrderBeatsAnyOrder() {
        val notes = listOf(note(1, "tomorrow I need a driver"), note(2, "driver needed tomorrow"))
        assertEquals(listOf(2L, 1L), notes.searchFor("driver tomorrow").map { it.id })
    }

    @Test fun exactBeatsTypoAndWordStartBeatsMiddle() {
        val notes = listOf(note(1, "the driver"), note(2, "the river"))
        assertEquals(listOf(2L, 1L), notes.searchFor("river").map { it.id })
        assertEquals(1L, listOf(note(1, "drivers"), note(2, "dirver")).searchFor("driver").first().id)
    }

    @Test fun titleStillCountsInsideATier() {
        val notes = listOf(note(1, "driver for tomorrow"), note(2, "x", title = "Driver for tomorrow"))
        assertEquals(listOf(2L, 1L), notes.searchFor("driver for tomorrow").map { it.id })
    }

    @Test fun jumpGoesToTheWordsTogether() {
        val texts = listOf("For the trip: tomorrow.", "Book a driver early", "Ask the Driver (for tomorrow) please")
        val best = FindInNote.best("driver for tomorrow", "Trip", texts)!!
        assertEquals(2, best.block)
        assertEquals("Driver (for tomorrow", texts[2].substring(best.range.first, best.range.last + 1))
    }

    @Test fun jumpFallsBackToTheBlockWithAllWords() {
        val texts = listOf("before anything", "milk", "driver needed, see you tomorrow")
        val best = FindInNote.best("tomorrow driver", "", texts)!!
        assertEquals(2, best.block)
        assertEquals(FindInNote.TITLE, FindInNote.best("trip", "Trip plan", listOf("trip details"))!!.block)
    }
}
