package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.NameLists
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.WheelMath
import io.github.yashvanth1114.vaultnotes.share.TextFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksAndWheelTest {
    private val cricket = listOf(
        "Virat Kohli", "Rashid Khan", "Joe Root", "Pat Cummins", "Jasprit Bumrah", "Kane Williamson", "Ben Stokes",
        "Babar Azam", "Muthiah Muralidaran", "AB de Villiers", "Sikandar Raza", "Shubman Gill", "Mitchell Starc",
        "Ravichandran Ashwin", "Jacques Kallis", "Rahmanullah Gurbaz", "Trent Boult", "Harmanpreet Kaur",
        "Richard Hadlee", "Yashasvi Jaiswal",
    )
    private val football = listOf("Lionel Messi", "Kylian Mbappé", "Pelé", "Luka Modrić")
    private fun numbered(l: List<String>) = l.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
    private val sports = "Cricket:\nV=\n\n${numbered(cricket)}\n\n____________\nFootball:\n${numbered(football)}\n___\nHockey:\n\n1. Dhyan Chand\n2. Rani Rampal"
    private val ref = NoteRef(7, 1000, 55, 2)

    private fun note(id: Long, title: String, text: String = "", created: Long = id * 1000) =
        Note(id = id, title = title, blocks = listOf(Block.Text(text)), created = created, updated = created)

    // ---- lists

    @Test fun findsTheThreeListsOfTheSportsNote() {
        val all = NameLists.all(listOf(Block.Text(sports)))
        assertEquals(listOf(cricket, football, listOf("Dhyan Chand", "Rani Rampal")), all.map { l -> l.map { it.text } })
        all.flatten().forEach { assertEquals(it.text, sports.substring(it.start, it.end)) }
    }

    @Test fun listAtTheCursorOrUnderItsHeading() {
        val b = listOf(Block.Text(sports))
        assertEquals(cricket, NameLists.at(b, 0, sports.indexOf("Root")).map { it.text })
        assertEquals(cricket, NameLists.at(b, 0, 0).map { it.text })
        assertEquals(football, NameLists.at(b, 0, sports.indexOf("Football")).map { it.text })
        assertEquals(emptyList<String>(), NameLists.at(listOf(Block.Text("just words")), 0, 3).map { it.text })
    }

    @Test fun otherKindsOfListLines() {
        fun names(s: String) = NameLists.all(listOf(Block.Text(s))).map { l -> l.map { it.text } }
        assertEquals(listOf(listOf("A b", "C")), names("• A b\n- C \n21. "))
        assertEquals(listOf(listOf("Virat", "2pac")), names("1.Virat\n2) 2pac"))
        assertEquals(emptyList<List<String>>(), names("3.5 overs\nplain"))
        assertEquals(listOf(listOf("a", "b"), listOf("c")), names("1. a\n2. b\n\n1. c")) // numbering starts again
        assertEquals(listOf(listOf("a", "b")), names("1. a\n\n2. b"))
    }

    @Test fun checklistItemsAreAList() {
        val b = listOf(Block.Text("Films:"), Block.Check("Up"), Block.Check(" Heat ", true), Block.Text(""))
        val l = NameLists.at(b, 0, 2)
        assertEquals(listOf("Up", "Heat"), l.map { it.text })
        assertEquals(NameLists.Entry(2, 1, 5, "Heat"), l[1])
    }

    @Test fun nameOnTheLineAndRemarks() {
        val b = listOf(Block.Text("Cricket:\n1. Joe Root"))
        assertEquals("Joe Root", NameLists.nameAt(b, 0, 10)!!.text)
        assertEquals("Cricket:", NameLists.nameAt(b, 0, 0)!!.text)
        assertNull(NameLists.nameAt(listOf(Block.Text("a\n\nb")), 0, 2))
        assertEquals("Virat Kohli", NameLists.shortName("Virat Kohli - batsman"))
        assertEquals("Marta", NameLists.shortName("Marta (Brazil)"))
        assertNull(NameLists.shortName("Son Heung-min"))
    }

    @Test fun listsAreCalledAfterTheirHeading() {
        fun headings(vararg b: Block) = b.toList().let { l -> NameLists.all(l).map { NameLists.heading(l, it) } }
        assertEquals(listOf("Cricket", "Football", "Hockey"), headings(Block.Text(sports)))
        assertEquals(listOf<String?>(null, null), headings(Block.Text("1. a\n2. b\n____\n1. c")))
        assertEquals(listOf("Films"), headings(Block.Text("Films"), Block.Check("Up"), Block.Check("Heat")))
        assertEquals(listOf<String?>(null), headings(Block.Text("A long sentence that is clearly no heading at all, only words.\n- a")))
        // A picker between the lists doesn't hide the heading.
        assertEquals(listOf("A", "B"), headings(Block.Text("A:\n1. x"), Block.Wheel(), Block.Text("B:\n1. y")))
    }

    // ---- wheel

    @Test fun wheelGoesAfterTheListAndHasItsTwentyNames() {
        for (cursor in listOf(0, sports.indexOf("Root"), sports.indexOf("Jaiswal"))) {
            val e = BlockOps.insertWheel(listOf(Block.Text(sports)), 0, cursor)
            assertEquals(3, e.blocks.size)
            assertEquals(Block.Wheel(null), e.blocks[1])
            assertTrue((e.blocks[0] as Block.Text).text.endsWith("Yashasvi Jaiswal"))
            assertEquals(cricket, NameLists.near(e.blocks, 1).map { it.text })
        }
    }

    @Test fun wheelFollowsTheListWhenItChanges() {
        val b = listOf(Block.Text("1. a\n2. b"), Block.Wheel(), Block.Text(""))
        val more = listOf(Block.Text("1. a\n2. b\n3. c"), Block.Wheel(), Block.Text(""))
        assertEquals(2, NameLists.near(b, 1).size)
        assertEquals(3, NameLists.near(more, 1).size)
    }

    @Test fun twoWheelsEachWithItsOwnList() {
        val one = BlockOps.insertWheel(listOf(Block.Text(sports)), 0, 0).blocks
        val two = BlockOps.insertWheel(one, 2, (one[2] as Block.Text).text.indexOf("Football")).blocks
        val at = two.indices.filter { two[it] is Block.Wheel }
        assertEquals(listOf(cricket, football), at.map { i -> NameLists.near(two, i).map { it.text } })
    }

    @Test fun wheelInAChecklistAndWithoutAList() {
        val c = BlockOps.insertWheel(listOf(Block.Check("x"), Block.Check("y")), 0, 0).blocks
        assertTrue(c[2] is Block.Wheel)
        val own = BlockOps.insertWheel(listOf(Block.Text("Dinner:\nPizza\nDosa")), 0, 18).blocks.first { it is Block.Wheel }
        assertEquals(Block.Wheel(listOf("Pizza", "Dosa")), own)
        assertEquals(Block.Wheel(emptyList()), BlockOps.insertWheel(listOf(Block.Text("")), null, 0).blocks.first { it is Block.Wheel })
    }

    @Test fun wheelStopsOnTheDrawnName() {
        for (n in listOf(2, 3, 20, 57)) for (i in 0 until n) for (o in listOf(-.4f, 0f, .4f)) for (from in listOf(0f, 211f)) {
            val a = WheelMath.stopAngle(from, i, n, 5, o)
            assertTrue(a >= from + 5 * 360f && a <= from + 6 * 360f + 1f)
            assertEquals(i, WheelMath.sliceAt(a, n))
            assertEquals(i, WheelMath.sliceAt(a % 360f, n))
        }
    }

    @Test fun reelEndsWithTheWinner() {
        val r = kotlin.random.Random(2)
        for (n in listOf(2, 3, 21, 5000)) repeat(200) {
            val shown = List(5) { i -> i % n }
            val w = r.nextInt(n)
            val s = WheelMath.strip(shown, w, n, 45, 2) { r.nextInt(it) }
            assertEquals(shown, s.take(5)) // no jump at the start
            assertEquals(w, s[s.size - 3]) // the middle one of the last five rows
            assertEquals(5 + 45 + 3, s.size)
            assertTrue(s.all { it in 0 until n })
            if (n > 2) assertTrue(s.zipWithNext().all { (a, b) -> a != b })
        }
        assertTrue(WheelMath.fitsWheel(cricket)); assertTrue(!WheelMath.fitsWheel(cricket + "x")); assertTrue(!WheelMath.fitsWheel(listOf("a", "b".repeat(31))))
    }

    // ---- links

    @Test fun autoLinkTakesTheOnlyNoteAndAsksForDuplicates() {
        val list = listOf(note(1, "Virat Kohli"), note(2, "Best captains", "Virat Kohli, Pelé"), note(3, "Joe Root"), note(4, "joe  root"), note(5, "Players", "Intro\nPele\nborn 1940. Pelé scored a lot"))
        assertEquals(NoteLinks.Match.One(NoteRef(1, 1000, null, NoteRef.TOP)), NoteLinks.match("Virat Kohli", list))
        assertEquals(NoteLinks.Match.Ask, NoteLinks.match("Joe Root", list))
        assertEquals(NoteLinks.Match.Ask, NoteLinks.match("Pelé", list))
        assertEquals(NoteLinks.Match.None, NoteLinks.match("Rodri", list))
        // One note, several places: the heading wins.
        val m = NoteLinks.match("Pelé", list.filter { it.id == 5L }) as NoteLinks.Match.One
        val at = NoteLinks.locate(m.ref, "Pelé", "Players", list[4].blocks)!!
        assertEquals(6, at.range.first)
    }

    @Test fun shortNamesDontMatchInsideOtherWords() {
        assertEquals(NoteLinks.Match.None, NoteLinks.match("Rodri", listOf(note(1, "Rodrigo"))))
    }

    @Test fun pickedNamesAreLeftOut() {
        var picked = emptyList<String>()
        val r = kotlin.random.Random(4)
        while (true) { val left = WheelMath.left(cricket, picked) { it }; if (left.isEmpty()) break; picked = picked + left.random(r) }
        assertEquals(cricket.sorted(), picked.sorted()) // everyone once
        assertEquals(listOf("B"), WheelMath.left(listOf("Pelé", "B", "pele"), listOf("Pele", "gone")) { it })
        assertEquals(listOf("a", "a"), WheelMath.left(listOf("a", "a"), emptyList()) { it })
    }

    @Test fun namesSpelledDifferentlyAreLinked() {
        fun m(name: String, vararg n: Note) = NoteLinks.match(name, n.toList())
        val other = note(50, "Sachin Tendulkar", "born in Mumbai")
        for (t in listOf("virat kohli", "Koli Virat", "Kholi Virat", "Kohli, Virat", "VIRAT KOHLI", "Virat Kholi", "Virat Kohly", "Viraat Kohlli", "Kohli Virat"))
            assertEquals(t, NoteLinks.Match.One(NoteRef(1, 1000, null, NoteRef.TOP)), m("Virat Kohli", note(1, t), other))
        // and the other way round, and inside a longer title
        assertEquals(NoteLinks.Match.One(NoteRef(1, 1000, null, NoteRef.TOP)), m("Kholi Virat", note(1, "Virat Kohli"), other))
        assertEquals(NoteLinks.Match.One(NoteRef(1, 1000, null, NoteRef.TOP)), m("Virat Kohli", note(1, "Koli Virat stats 2024"), other))
        // The exact title wins; two other spellings: ask.
        assertEquals(NoteLinks.Match.One(NoteRef(2, 2000, null, NoteRef.TOP)), m("Virat Kohli", note(1, "Koli Virat"), note(2, "Virat Kohli")))
        assertEquals(NoteLinks.Match.Ask, m("Virat Kohli", note(1, "Koli Virat"), note(2, "Kholi Virat")))
        assertTrue(NoteLinks.sameName("Virat Kohli", "Kholi Virat"))
    }

    @Test fun onlyCloseTitlesAreAsked() {
        fun m(name: String, vararg n: Note) = NoteLinks.match(name, n.toList())
        for ((name, title) in listOf("Virat Kohli" to "Virat Kohkli", "Virat Kohli" to "V. Kohli", "Virat Kohli" to "Kohli", "Mandeep Singh" to "Sandeep Singh", "Shah" to "Saha", "Mohamed Salah" to "Muhammad Salah"))
            assertEquals("$name / $title", NoteLinks.Match.Guess, m(name, note(1, title)))
        for ((name, title) in listOf("Harmanpreet Singh" to "Harmanpreet Kaur", "Rani Rampal" to "Rana Ramlal", "Player 12" to "Player 21", "Player 1" to "Player 11", "Joe Root" to "Joe", "Rodri" to "Rodrigo", "Pat Cummins" to "Shopping", "Virat Kohli" to ""))
            assertEquals("$name / $title", NoteLinks.Match.None, m(name, note(1, title)))
        // A mention elsewhere doesn't beat a note that may be about him.
        assertEquals(NoteLinks.Match.Ask, m("Virat Kohli", note(1, "Virat Kohkli"), note(2, "Captains", "Virat Kohli led well")))
        assertEquals(listOf(4L, 3L, 1L), NoteLinks.Matcher(listOf(note(1, "Virat Kohkli"), note(2, "Captains", "Virat Kohli"), note(3, "Koli Virat"), note(4, "Virat Kohli"))).near("Virat Kohli").map { it.id })
    }

    @Test fun otherSpellingInTheText() {
        val text = "Batsmen\nKoli, Virat: captain\nRoot"
        val n = note(1, "India", text)
        val m = NoteLinks.match("Virat Kohli", listOf(n, note(2, "x", "Virat plays. Koli"))) as NoteLinks.Match.One
        val at = NoteLinks.locate(m.ref, "Virat Kohli", "India", n.blocks)!!
        assertEquals("Koli, Virat", text.substring(at.range.first, at.range.last + 1))
        // Being on another list says nothing about him; a line about him in the same note does.
        assertEquals(NoteLinks.Match.None, NoteLinks.match("Joe Root", listOf(note(4, "30s", "1. Joe Root\n2. Virat Kohli"), note(5, "Men", "- Root, Joe"), Note(id = 6, title = "x", blocks = listOf(Block.Check("Joe Root"))))))
        val both = note(4, "30s", "1. Joe Root\n2. Virat Kohli\n\nJoe Root bats at 4")
        val b = NoteLinks.match("Joe Root", listOf(both, note(5, "Men", "- Joe Root"))) as NoteLinks.Match.One
        assertEquals(both.plainText.lastIndexOf("Joe Root"), NoteLinks.locate(b.ref, "Joe Root", "30s", both.blocks)!!.range.first)
        // the whole cricket list against a list with its names turned round: each finds its own line
        val turned = cricket.joinToString("\n") { it.split(' ').reversed().joinToString(" ") }
        val big = note(3, "Reversed", turned)
        for (c in cricket) {
            val r = NoteLinks.match(c, listOf(big)) as NoteLinks.Match.One
            val h = NoteLinks.locate(r.ref, c, "Reversed", big.blocks)!!
            assertEquals(c.split(' ').toSet(), turned.substring(h.range.first, h.range.last + 1).split(' ').toSet())
        }
        // no two of them are taken for one another
        for (a in cricket) for (b in cricket) if (a != b) assertEquals("$a / $b", NoteLinks.Match.None, NoteLinks.match(a, listOf(note(1, b))))
    }

    @Test fun linkingManyNamesIsQuick() {
        val filler = (1..4000).joinToString("\n") { "line $it about market window story river" }
        val notes = List(30) { note(it + 1L, "Note $it", filler) }
        val start = System.nanoTime()
        val m = NoteLinks.Matcher(notes)
        cricket.forEach { assertEquals(NoteLinks.Match.None, m.match(it)) }
        val ms = (System.nanoTime() - start) / 1_000_000
        println("20 names in 30 notes of ${filler.length} characters: $ms ms")
        assertTrue("$ms ms", ms < 15_000)
    }

    @Test fun linkFindsItsPlaceAfterTheNoteChanged() {
        val text = "Kohli early life\nfiller\nKohli records"
        val n = note(5, "Players", text)
        val r = NoteLinks.refTo(n, NoteLinks.places("Kohli", n.blocks), 1)
        fun at(t: String) = NoteLinks.locate(r, "Kohli", "Players", listOf(Block.Text(t)))?.range?.first
        assertEquals(text.indexOf("Kohli records"), at(text))
        val moved = "new top\n$text"
        assertEquals(moved.indexOf("Kohli records"), at(moved))
        assertEquals(24, at("Kohli early life\nfiller\nKohli's many records")) // line edited: its second mention
        assertNull(NoteLinks.locate(NoteRef(5, 1, null, NoteRef.TOP), "Kohli", "Players", n.blocks))
    }

    @Test fun linkSurvivesANewIdButNotADeletedNote() {
        val r = NoteRef(3, 3000)
        assertEquals(9L, NoteLinks.resolve(r, "Joe Root", listOf(note(3, "Other", created = 5), note(9, "Joe Root", created = 3000)))!!.id)
        assertEquals(9L, NoteLinks.resolve(r, "Joe Root", listOf(note(8, "Pelé", created = 3000), note(9, "Joe Root", created = 3000)))!!.id)
        assertNull(NoteLinks.resolve(r, "Joe Root", listOf(note(3, "Joe Root", created = 5))))
    }

    @Test fun linksAndWheelsAreSaved() {
        val blocks = listOf(
            Block.Text("1. Joe Root", listOf(Span(3, 11, Style.BOLD), Span(3, 11, Style.LINK, ref))),
            Block.Wheel(), Block.Wheel(listOf("a", "b")), Block.Wheel(null, true), Block.Wheel(listOf("a", "b"), true, listOf("b", "é")),
            Block.Check("Pelé", true, listOf(Span(0, 4, Style.LINK, NoteRef(1, 2, null, NoteRef.TOP)))),
        )
        assertEquals(blocks, NoteCodec.blocksFromJson(NoteCodec.blocksToJson(blocks)))
        val n = Note(title = "t", blocks = blocks)
        assertEquals(blocks, NoteCodec.noteFromJson(NoteCodec.noteToJson(n)).blocks)
    }

    @Test fun linkStaysOnItsNameWhileTyping() {
        val old = "1. Joe Root"
        val s = SpanOps.link(emptyList(), 3, 11, ref)
        assertEquals(listOf(Span(5, 13, Style.LINK, ref)), SpanOps.adjust(s, old, "x\n$old", emptySet()))
        assertEquals(s, SpanOps.adjust(s, old, "$old!", SpanOps.stylesAt(s, 11))) // typing after a link isn't linked
        val two = SpanOps.link(s, 0, 2, ref.copy(id = 8))
        assertEquals(2, two.size)
        assertEquals(1, SpanOps.link(two, 0, 11, ref.copy(id = 9)).size)
        assertEquals(emptyList<Span>(), SpanOps.unlink(two, 0, 11))
    }

    @Test fun linkMovesBetweenTextAndChecklist() {
        val t = Block.Text("a\nJoe Root", SpanOps.link(emptyList(), 2, 10, ref))
        val c = BlockOps.lineToCheck(listOf(t), 0, 5).blocks
        assertEquals(Block.Check("Joe Root", links = listOf(Span(0, 8, Style.LINK, ref))), c[1])
        assertEquals(t, BlockOps.checkToText(c, 1).blocks.single())
        val split = BlockOps.checkTextChanged(c, 1, "Joe Root\n", 9).blocks
        assertEquals(1, (split[1] as Block.Check).links.size)
        assertEquals(0, (split[2] as Block.Check).links.size)
    }

    @Test fun sharingLeavesOutLinksAndListWheels() {
        val n = Note(title = "T", blocks = listOf(Block.Text("Joe", listOf(Span(0, 3, Style.LINK, ref))), Block.Wheel(), Block.Wheel(listOf("a", "b"))))
        assertEquals("T\n\nJoe\nRandom picker: a, b", TextFormats.plain(n))
        assertTrue("<p>Joe</p>" in TextFormats.html(n, "#fff"))
        assertNotNull(TextFormats.markdown(n))
    }
}
