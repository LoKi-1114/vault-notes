package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Sections
import io.github.yashvanth1114.vaultnotes.data.text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {
    private val line = "_".repeat(40)
    private fun note(id: Long, title: String, text: String) = Note(id = id, title = title, blocks = listOf(Block.Text(text)), created = id * 1000, updated = 1)
    private val indians = note(
        1, "Indian cricketers",
        " Virat Kholi \n(details) plays with Jasprit Bumrah\n $line \nJasprit bumrah \n(details)\n$line\n\nRavindra-Jadeja (Ind):\nSpin\n$line\n1. Some\n2. List\n",
    )

    private fun names(n: Note) = Sections.headings(n.blocks).map { it.name }

    /** The line a target opens at. */
    private fun opens(name: String, n: Note, ref: NoteRef): String {
        val at = NoteLinks.locate(ref, name, n.title, n.blocks)!!
        val t = n.blocks[at.block].text
        assertTrue(at.range.last < t.length)
        return t.substring(0, at.range.first).count { it == '\n' }.let { "$it:" + t.split('\n')[it].trim() }
    }

    @Test fun theUsersNote() {
        assertEquals(listOf("Virat Kholi", "Jasprit bumrah", "Ravindra Jadeja"), names(indians))
        val index = Sections.Index(listOf(indians, note(2, "Shopping", "milk\nVirat Kohli called")))
        for ((name, at) in listOf("Virat Kohli" to "0:Virat Kholi", "Jasprit-Bumrah" to "3:Jasprit bumrah", "Bumrah" to "3:Jasprit bumrah", "Ravindra Jadeja" to "7:Ravindra-Jadeja (Ind):")) {
            val t = index.find(name).single()
            assertEquals("Indian cricketers", t.note)
            assertEquals(at, opens(name, indians, t.ref))
        }
        assertTrue(index.find("Joe Root").isEmpty())
    }

    @Test fun noRulersNoParts() {
        assertTrue(names(note(1, "x", "Virat Kohli\ndetails")).isEmpty())
        assertEquals(listOf("Joe Root", "Pelé"), Sections.headings(listOf(Block.Text("Joe Root\nx"), Block.Text("----"), Block.Text("Pelé\ny"))).map { it.name })
    }

    @Test fun severalNotesAndTitles() {
        val own = note(3, "Virat Kohli", "text")
        val index = Sections.Index(listOf(indians, own))
        // The title is spelled exactly like that: it comes first, alone.
        assertEquals(listOf(NoteRef(3, 3000, null, NoteRef.TOP)), index.find("Virat Kohli").map { it.ref })
        val two = Sections.Index(listOf(indians, note(4, "Captains", "Jasprit Bumrah\na\n$line\nJoe Root\nb")))
        assertEquals(listOf("Indian cricketers", "Captains"), two.find("Jasprit Bumrah").map { it.note })
        // Two Kohlis: no guess for "Kohli".
        assertTrue(Sections.Index(listOf(note(5, "K", "Virat Kohli\n$line\nTaruwar Kohli"))).find("Kohli").isEmpty())
    }

    @Test fun linkingAListPrefersTheirPart() {
        val others = listOf(indians, note(2, "News", "Jasprit Bumrah took five"), note(6, "More news", "Jasprit Bumrah again"))
        val m = NoteLinks.match("Jasprit Bumrah", others) as NoteLinks.Match.One
        assertEquals(1L, m.ref.id)
        assertEquals("3:Jasprit bumrah", opens("Jasprit Bumrah", indians, m.ref))
    }

    @Test fun thePartNotTheOverview() {
        val n = note(7, "All", "Overview\nJoe Root\nPat Cummins\n$line\nJoe Root\ndetails\n$line\nPat Cummins\ndetails")
        assertEquals("4:Joe Root", opens("Joe Root", n, Sections.Index(listOf(n)).find("Joe Root").single().ref))
    }

    @Test fun manyLongNotesAreQuick() {
        val big = (1L..100L).map { i -> note(i, "Note $i", (1..40).joinToString("\n$line\n") { "Person$i Number$it\n" + "details ".repeat(35) }) }
        val t = System.nanoTime()
        val index = Sections.Index(big)
        val built = (System.nanoTime() - t) / 1e6
        assertEquals("Note 50", index.find("Person50 Number7").single().note)
        println("100 notes, ${big.sumOf { it.textLength } / 1000}k characters: index %.0f ms".format(built))
        assertTrue("$built", built < 3000)
    }
}
