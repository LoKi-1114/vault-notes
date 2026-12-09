package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.share.TextImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Formatting kept when styled text is shared or pasted in. */
class RichImportTest {

    @Test fun sharedSpansStayOnTheBody() {
        // "Shopping\nbuy milk now" : title line, "milk" bold in the body
        val raw = "Shopping\nbuy milk now"
        val note = TextImport.toNote(raw, spans = listOf(Span(13, 17, Style.BOLD), Span(0, 8, Style.HIGHLIGHT)), now = 1)
        assertEquals("Shopping", note.title)
        val b = note.blocks.single() as Block.Text
        assertEquals("buy milk now", b.text)
        assertEquals(listOf(Span(4, 8, Style.BOLD)), b.spans) // the title's highlight is dropped (titles are plain)
    }

    @Test fun spansSurviveCrLfAndTrimming() {
        val raw = "\r\n  Title\r\nline one\r\nbig word\r\n"
        val big = raw.indexOf("big")
        val note = TextImport.toNote(raw, spans = listOf(Span(big, big + 3, Style.BIG)), now = 1)
        val b = note.blocks.single() as Block.Text
        assertEquals("line one\nbig word", b.text)
        assertEquals(listOf(Span(9, 12, Style.BIG)), b.spans)
    }

    @Test fun checklistSplitsTextBlocksAndKeepsTheirSpans() {
        val raw = "List\nintro bold\n☐ eggs\nafter under"
        val i = raw.indexOf("bold"); val u = raw.indexOf("under")
        val note = TextImport.toNote(raw, spans = listOf(Span(i, i + 4, Style.BOLD), Span(u, u + 5, Style.UNDERLINE)), now = 1)
        assertEquals(3, note.blocks.size)
        assertEquals(Block.Text("intro bold", listOf(Span(6, 10, Style.BOLD))), note.blocks[0])
        assertEquals(Block.Check("eggs", false), note.blocks[1])
        assertEquals(Block.Text("after under", listOf(Span(6, 11, Style.UNDERLINE))), note.blocks[2])
    }

    @Test fun plainImportUnchanged() {
        assertEquals(listOf(Block.Text("a\n\nb")), TextImport.toBlocks(listOf("a", "", "b")))
        val n = TextImport.toNote("Hello\r\nworld", now = 1)
        assertEquals("Hello", n.title); assertEquals(listOf(Block.Text("world")), n.blocks)
    }

    @Test fun alignHtmlSpansOntoPlainText() {
        // HTML version "Hi bold\n" vs plain "Hi  bold" (two spaces)
        val spans = SpanOps.alignTo("Hi bold\n", listOf(Span(3, 7, Style.BOLD)), "Hi  bold")
        assertEquals(listOf(Span(4, 8, Style.BOLD)), spans)
        assertNull(SpanOps.alignTo("Hi bold", listOf(Span(3, 7, Style.BOLD)), "Hi bald"))
        // a span across a line break covers the plain text's spaces in between
        assertEquals(listOf(Span(0, 7, Style.ITALIC)), SpanOps.alignTo("ab\ncd", listOf(Span(0, 5, Style.ITALIC)), "ab   cd"))
    }

    @Test fun insertedAtFindsThePaste() {
        assertEquals(3, SpanOps.insertedAt("abcdef", "abcXYdef", "XY"))
        assertEquals(0, SpanOps.insertedAt("", "XY", "XY"))
        // replacing a selection "cd" with "XY"
        assertEquals(2, SpanOps.insertedAt("abcdef", "abXYef", "XY"))
        // piece that repeats the text around it: "aa" pasted into "aa" at the end
        assertEquals(listOf(true), listOf(SpanOps.insertedAt("aa", "aaaa", "aa") != null))
        // replacing a selection with text that starts the same ("cd" -> "cX")
        assertEquals(2, SpanOps.insertedAt("abcdef", "abcXef", "cX"))
        // typing one letter is not that paste
        assertNull(SpanOps.insertedAt("abc", "abcd", "XY"))
        assertNull(SpanOps.insertedAt("abc", "abXYc!", "XY"))
    }
}
