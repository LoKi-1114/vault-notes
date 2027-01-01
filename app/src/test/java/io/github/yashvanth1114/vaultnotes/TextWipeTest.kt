package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.Sections
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.TextWipe
import io.github.yashvanth1114.vaultnotes.data.text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextWipeTest {
    private val ic = "International Cricketer"
    private fun note(text: String, title: String = "") = Note(title = title, blocks = listOf(Block.Text(text)))
    private fun wiped(text: String, what: String = ic, case: Boolean = true) = note(text).let { TextWipe.remove(it, TextWipe.find(it, what, case)).blocks[0].text }

    @Test fun onlyTheExactText() {
        assertEquals("Virat Kohli\nJoe Root", wiped("Virat Kohli (International Cricketer)\nJoe Root", "(International Cricketer)"))
        assertEquals("Virat Kohli ()", wiped("Virat Kohli (International Cricketer)"))
        assertEquals("an international cricketer, International  Cricketer", wiped("an international cricketer, International  Cricketer"))
        assertEquals("an, x", wiped("an international cricketer, x", case = false))
        assertEquals("naker egory", wiped("catnaker category", "cat"))
        assertEquals("a.b", wiped("a.*b", "*").also { assertTrue(TextWipe.find(note("axb"), ".*", true).isEmpty()) })
    }

    @Test fun spacesLeftTidy() {
        assertEquals("He is, and was", wiped("He is International Cricketer, and was"))
        assertEquals("one two", wiped("one International Cricketer two"))
        assertEquals("two", wiped("International Cricketer two"))
        assertEquals("1. \n2. Joe", wiped("1. International Cricketer\n2. Joe"))
        assertEquals("a\n\nb", wiped("a\nInternational Cricketer\nb"))
        assertEquals("", wiped("$ic $ic"))
        assertEquals("x", wiped("x $ic $ic"))
    }

    @Test fun titleChecklistStylesAndUnticked() {
        val n = Note(
            title = "Kohli $ic",
            blocks = listOf(
                Block.Text("Kohli $ic bold", listOf(Span(0, 5, Style.LINK, web = "a.com"), Span(6, 6 + ic.length, Style.ITALIC), Span(7 + ic.length, 11 + ic.length, Style.BOLD))),
                Block.Check("$ic Root", true, listOf(Span(ic.length + 1, ic.length + 5, Style.LINK, web = "b.com"))),
            ),
        )
        val hits = TextWipe.find(n, ic, true)
        assertEquals(listOf(-1, 0, 1), hits.map { it.block })
        val r = TextWipe.remove(n, hits)
        assertEquals("Kohli", r.title)
        assertEquals(Block.Text("Kohli bold", listOf(Span(0, 5, Style.LINK, web = "a.com"), Span(6, 10, Style.BOLD))), r.blocks[0])
        assertEquals(Block.Check("Root", true, listOf(Span(0, 4, Style.LINK, web = "b.com"))), r.blocks[1])
        assertEquals(n.blocks[0], TextWipe.remove(n, listOf(hits[0], hits[2])).blocks[0])
    }

    @Test fun whatTheListShows() {
        val n = note("first\n" + "long ".repeat(30) + "Kohli $ic " + "tail ".repeat(30) + "\nlast")
        for (h in TextWipe.find(n, ic, true)) {
            val (s, at) = TextWipe.snippet(n, h)
            assertEquals(ic, s.substring(at.first, at.last + 1))
            assertTrue(s, s.startsWith("…") && s.endsWith("…") && '\n' !in s)
        }
        assertEquals("Kohli $ic" to (6 until 6 + ic.length), note("a\nKohli $ic\nb").let { TextWipe.snippet(it, TextWipe.find(it, ic, true)[0]) })
    }

    @Test fun linksToAPartSurviveItsHeadingChanging() {
        val n = Note(id = 1, title = "Indians", created = 5, blocks = listOf(Block.Text("Overview: Virat Kohli\n____\nVirat Kohli ($ic)\nx")))
        val ref = Sections.Index(listOf(n)).find("Virat Kohli").single().ref
        val after = TextWipe.remove(n, TextWipe.find(n, "($ic)", true))
        assertEquals(27, NoteLinks.locate(ref, "Virat Kohli", after.title, after.blocks)!!.range.first)
    }
}
