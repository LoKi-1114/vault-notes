package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.Links
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Search
import io.github.yashvanth1114.vaultnotes.data.SearchCache
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.TextParts
import io.github.yashvanth1114.vaultnotes.data.searchFor
import io.github.yashvanth1114.vaultnotes.share.TextFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Long notes are edited in parts and searched with less work: neither may change what is saved or found. */
class LongNoteTest {
    private fun text(r: Random, length: Int, lineMax: Int = 120): String = buildString {
        while (this.length < length) {
            repeat(r.nextInt(lineMax)) { append("abc de.fg 1".random(r)) }
            append(if (r.nextInt(5) == 0) "\n\n" else "\n")
        }
    }

    private fun spans(r: Random, len: Int) = SpanOps.clean(List(40) {
        val a = r.nextInt(len); val style = Style.entries.random(r)
        Span(a, (a + 1 + r.nextInt(3000)).coerceAtMost(len), style, if (style == Style.LINK) NoteRef(r.nextLong(9), 1) else null)
    })

    @Test fun partsPutTogetherAreTheSameNote() {
        repeat(60) { seed ->
            val r = Random(seed)
            val t = text(r, r.nextInt(5_000, 60_000), listOf(5, 120, 3000).random(r))
            val note = listOf(Block.Check("x"), Block.Text(t, spans(r, t.length)), Block.Wheel(), Block.Text("end"))
            val parts = TextParts.split(note).blocks
            assertEquals(note, TextParts.join(parts))
            assertTrue(parts.all { it !is Block.Text || it.text.length <= TextParts.LONG || '\n' !in it.text.take(TextParts.LONG) })
            assertEquals(parts, TextParts.split(parts).blocks) // stays the same when the editor loads it again
            if (t.length > TextParts.LONG && t.lines().all { it.length < 4000 }) assertTrue(parts.size > 4)
        }
    }

    @Test fun cursorStaysAtItsCharacter() {
        val r = Random(3)
        val t = text(r, 50_000)
        val note = listOf(Block.Check("c"), Block.Text(t))
        repeat(500) {
            val c = r.nextInt(t.length + 1)
            val at = TextParts.split(note, 1, c)
            val part = (at.blocks[at.index!!] as Block.Text).text
            assertTrue(at.cursor in 0..part.length)
            val back = TextParts.joinAt(at.blocks, at.index, at.cursor)
            assertEquals(1, back.index); assertEquals(c, back.cursor)
        }
    }

    @Test fun shortNotesAreLeftAlone() {
        val b = listOf(Block.Text("short", listOf(Span(0, 2, Style.BOLD))), Block.Check("x"))
        assertSame(b, TextParts.split(b).blocks)
        assertSame(b, TextParts.join(b))
        assertEquals(1, TextParts.split(listOf(Block.Text("x".repeat(50_000)))).blocks.size) // no line break to cut at
    }

    @Test fun backspaceAtTheStartOfAPartRemovesOneLineBreak() {
        val t = text(Random(5), 30_000)
        val s = spans(Random(5), t.length)
        val parts = TextParts.split(listOf(Block.Text(t, s))).blocks
        val at = TextParts.joinAt(parts, 1, 0).cursor
        val e = TextParts.backspaceAtStart(parts, 1)
        val whole = e.blocks.single() as Block.Text
        assertEquals(t.removeRange(at - 1, at), whole.text)
        assertEquals(at - 1, e.cursor)
        assertEquals(SpanOps.adjust(s, t, whole.text, emptySet()).filter { it.style != Style.LINK }.size, whole.spans.filter { it.style != Style.LINK }.size)
    }

    @Test fun structureEditsWorkOnTheWholeText() {
        val t = text(Random(8), 40_000)
        val parts = TextParts.split(listOf(Block.Text(t), Block.Check("a"), Block.Check(""))).blocks
        val at = TextParts.joinAt(parts, parts.lastIndex, 0)
        val e = BlockOps.backspaceAtStart(at.blocks, at.index!!)
        assertEquals(listOf(Block.Text(t), Block.Check("a")), e.blocks)
        assertEquals(1, e.focus)
    }

    @Test fun textLengthIsThatOfThePlainText() {
        for (b in listOf(emptyList(), listOf(Block.Text("")), listOf(Block.Text("ab"), Block.Wheel(), Block.Check("c")), listOf(Block.Wheel())))
            assertEquals(Note(blocks = b).plainText.length, Note(blocks = b).textLength)
    }

    @Test fun copyingAllTextKeepsWordsStylesAndLinks() {
        val t = text(Random(4), 30_000)
        val ref = NoteRef(7, 8)
        val note = Note(title = " Title ", blocks = listOf(
            Block.Text(t, listOf(Span(10, 20, Style.BOLD), Span(20_000, 20_050, Style.LINK, ref))),
            Block.Check("Joe Root", done = true, links = listOf(Span(0, 8, Style.LINK, ref))),
            Block.Wheel(), Block.Image("x", 1, 1), Block.Text("end  \n\n", listOf(Span(0, 6, Style.ITALIC))),
        ))
        val (all, spans) = TextFormats.styled(note)
        assertEquals("Title\n\n$t\n☑ Joe Root\n[Picture]\nend", all)
        assertEquals(
            setOf(Style.BOLD to t.substring(10, 20), Style.LINK to t.substring(20_000, 20_050), Style.LINK to "Joe Root", Style.ITALIC to "end"),
            spans.map { it.style to all.substring(it.start, it.end) }.toSet(),
        )
        // The editor's parts give the same as the saved note.
        assertEquals(all to spans, TextFormats.styled(note.copy(blocks = TextParts.join(TextParts.split(note.blocks).blocks))))
        assertEquals("" to emptyList<Span>(), TextFormats.styled(Note()))
    }

    // ---- links: the same as looking at the whole text at once

    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}""")

    @Test fun linksAreFoundAsBefore() {
        val words = listOf("www.a.com", "https://x.org/a?b=c.", "(see b.in)", "3.5", "1.", "end.", ".net", "a@b.co", "me@x.y.com,z.io", "x..com", "\"q.com\"", "http://nodot", "a.com/<b.com>", "plain", "e.g.", "@c.com")
        val r = Random(11)
        repeat(300) {
            val list = List(12) { words.random(r) }
            val t = list.joinToString("") { it + listOf(" ", "\n", "\t", "  ").random(r) }
            val found = Links.find(t)
            // Each word on its own gives the same links, at its place in the text.
            var at = 0
            val expected = list.flatMap { w ->
                val s = t.indexOf(w, at); at = s + w.length
                Links.find(w).map { it.copy(start = it.start + s, end = it.end + s) }
            }
            assertEquals(expected, found)
            assertEquals(email.findAll(t).map { it.value }.toList(), found.filter { it.isEmail }.map { it.text })
            found.forEach { assertEquals(it.text, t.substring(it.start, it.end)) }
        }
        assertEquals(listOf("www.a.com", "b.in"), Links.find("www.a.com (see b.in)").map { it.text })
    }

    // ---- search

    @Test fun manyHitsAreCountedQuickly() {
        val t = "driver market tomorrow story\n".repeat(17_000) // 500,000 characters
        val h = Search.Haystack("Long", t)
        val q = Search.parse("market")
        h.foldedBody.compact
        val start = System.nanoTime()
        assertEquals(17_000, Search.cardMatch(q, h, false).count)
        val ms = (System.nanoTime() - start) / 1_000_000
        println("500k characters, 17,000 hits: $ms ms")
        assertTrue("took $ms ms", ms < 1500)
    }

    @Test fun anOutdatedSearchStops() {
        var checked = 0
        val notes = List(10) { Note(id = it + 1L, title = "n$it") }
        val stopped = runCatching { notes.searchFor("n1", SearchCache()) { if (++checked == 3) error("stop") } }
        assertTrue(stopped.isFailure)
        assertEquals(3, checked)
    }
}
