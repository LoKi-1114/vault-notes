package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.FindInNote
import io.github.yashvanth1114.vaultnotes.data.Search
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RankedFindTest {
    private val list = "Refer Mydramalist app\n187.Lost You Forever S1\n353.My Happy Marriage\n400.You Are My Glory (C-drama)\n401.Are you sure"

    @Test fun phraseIsOneHitAndComesFirst() {
        val hits = FindInNote.find("you are my glory", "Asian Dramas", listOf(list))
        val first = hits.first()
        assertEquals("You Are My Glory", list.substring(first.range))
        assertEquals(Search.HIT_WHOLE, first.closeness)
        // the words inside the phrase are not counted again
        assertTrue(hits.drop(1).none { it.range.first in first.range })
        // then whole words (Lost You…, My Happy…, Are you…) before parts of words (Mydramalist)
        val rest = hits.drop(1).map { list.substring(it.range) to it.closeness }
        val firstPart = rest.indexOfFirst { it.second == Search.HIT_PART }
        assertTrue(rest.take(firstPart).all { it.second == Search.HIT_WORD })
        assertEquals("My", rest.last().first) // Mydramalist
    }

    @Test fun snippetShowsTheClosestMatch() {
        val q = Search.parse("you are my glory")
        val (piece, marks) = Search.snippet(q, "Refer Mydramalist app " + "x ".repeat(100) + "400.You Are My Glory")!!
        assertTrue(piece, piece.contains("You Are My Glory"))
        assertTrue(marks.any { piece.substring(it.first, it.last + 1) == "You Are My Glory" })
    }

    @Test fun singleWordWholeBeforePart() {
        val hits = FindInNote.find("glory", "", listOf("glorybox, glory"))
        assertEquals(listOf(10..14, 0..4), hits.map { it.range })
    }
}
