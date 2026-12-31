package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.FindInNote
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.share.BackupFile
import io.github.yashvanth1114.vaultnotes.share.HtmlStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FindInNoteTest {
    @Test fun findsInTitleAndBlocksInOrder() {
        val hits = FindInNote.find("milk", "Milk run", listOf("eggs, milk", null, "MILK again", "nothing"))
        assertEquals(listOf(FindInNote.TITLE, 0, 2), hits.map { it.block })
        assertEquals(6..9, hits[1].range)
    }

    @Test fun forgivingLikeTheListSearch() {
        // brackets / case / accents like the notes search
        assertEquals(1, FindInNote.find("hello world", "", listOf("Say Hello(World)!")).map { it.block }.distinct().size)
        assertTrue(FindInNote.find("cafe", "", listOf("Café")).isNotEmpty())
        assertTrue(FindInNote.find("   ", "x", listOf("x")).isEmpty())
    }

    @Test fun startsAtTheCursor() {
        val hits = FindInNote.find("a", "", listOf("a a", "a"))
        assertEquals(3, hits.size)
        assertEquals(1, FindInNote.startAt(hits, 0, 1))
        assertEquals(2, FindInNote.startAt(hits, 1, 0))
        assertEquals(0, FindInNote.startAt(hits, 5, 0)) // past the end: wrap to the first
    }
}

class HtmlStylesTest {
    @Test fun cssBecomesTags() {
        assertEquals("<span style=\"font-weight:700\"><b>x</b></span>", HtmlStyles.normalize("<span style=\"font-weight:700\">x</span>"))
        val n = HtmlStyles.normalize("<p style='text-decoration: underline line-through; font-style:italic'>a<br>b</p>")
        assertTrue(n, n.contains("<i><u><s>a<br>b</s></u></i></p>"))
        assertTrue(HtmlStyles.normalize("<mark>m</mark>").contains("background-color:#FFE866\">m</span></mark>"))
        assertTrue(HtmlStyles.normalize("<strong>s</strong>").contains("<b>s</b></strong>"))
    }

    @Test fun misNestedAndUnclosed() {
        val n = HtmlStyles.normalize("<span style=\"font-weight:bold\"><i>x</span> y")
        assertEquals("<span style=\"font-weight:bold\"><b><i>x</b></span> y", n)
        assertEquals("<div style=\"font-weight:bold\"><b>open", HtmlStyles.normalize("<div style=\"font-weight:bold\">open").removeSuffix("</b>"))
    }

    @Test fun colours() {
        assertTrue(HtmlStyles.isHighlight("rgb(255, 235, 59)"))
        assertTrue(HtmlStyles.isHighlight("#ff0"))
        assertTrue(HtmlStyles.isHighlight("yellow"))
        assertFalse(HtmlStyles.isHighlight("#ffffff"))
        assertFalse(HtmlStyles.isHighlight("rgba(255, 0, 0, 0)"))
        assertFalse(HtmlStyles.isHighlight("transparent"))
        assertFalse(HtmlStyles.isHighlight("white"))
    }

    @Test fun boldAndSize() {
        assertTrue(HtmlStyles.isBold("bold")); assertTrue(HtmlStyles.isBold("600")); assertFalse(HtmlStyles.isBold("400"))
        assertTrue(HtmlStyles.isBig("24px")); assertTrue(HtmlStyles.isBig("1.5em")); assertTrue(HtmlStyles.isBig("x-large"))
        assertFalse(HtmlStyles.isBig("16px")); assertFalse(HtmlStyles.isBig("small"))
    }

    @Test fun summaryHasNoWords() {
        val s = HtmlStyles.summary("<p><span style=\"font-weight:bold\">Secret words</span><b>more</b></p>")
        assertFalse(s.contains("Secret"))
        assertTrue(s, s.contains("font-weight:bold") && s.contains("b"))
        assertEquals("none", HtmlStyles.summary(null))
    }
}

class LooseAlignTest {
    @Test fun extraCheckboxSignStillKeepsStyles() {
        // HTML text has a "☐ " the shared plain text doesn't
        val from = "Shopping\n☐ milk bold here"
        val to = "Shopping\nmilk bold here"
        val at = from.indexOf("bold")
        val out = SpanOps.alignLoose(from, listOf(Span(at, at + 4, Style.BOLD)), to)!!
        assertEquals(listOf(Span(to.indexOf("bold"), to.indexOf("bold") + 4, Style.BOLD)), out)
    }

    @Test fun differentTextsGiveNull() {
        assertNull(SpanOps.alignLoose("completely different", listOf(Span(0, 3, Style.BOLD)), "nothing alike at all here"))
    }

    @Test fun insertedPiece() {
        assertEquals("XYZ", SpanOps.insertedPiece("abcd", "abXYZcd"))
        assertEquals("", SpanOps.insertedPiece("abcd", "abd"))
    }
}

class BackupKeepsFormattingTest {
    @Test fun everyStyleAndAttributeSurvives() {
        val allStyles = Style.entries.mapIndexed { i, s -> Span(i * 2, i * 2 + 2, s, if (s == Style.LINK) io.github.yashvanth1114.vaultnotes.data.NoteRef(4, 11, 99, 1) else null) }
        val text = "aabbccddeeff and the rest"
        val normal = Note(
            title = "Formatted", color = 3, pinned = true, folder = "Work", reminder = 1_900_000_000_000, created = 11, updated = 12,
            blocks = listOf(
                Block.Text(text, allStyles),
                Block.Check("done item", true), Block.Check("open item", false),
                Block.Text("• bullet\n1. numbered", listOf(Span(2, 8, Style.UNDERLINE))),
                Block.Image("pic", 10, 20, "{\"strokes\":[]}"),
            ),
            imageIds = listOf("pic"),
        )
        val locked = normal.copy(title = "Locked one", locked = true, created = 13, pinned = false)
        val private = normal.copy(title = "Private one", folder = "Diary", created = 14, locked = false)
        val content = BackupFile.Content(listOf(normal, locked), listOf(private), listOf("Work"), listOf("Diary"), mapOf("pic" to byteArrayOf(1, 2)))
        val back = BackupFile.read(BackupFile.write(content, "pw".toCharArray()), "pw".toCharArray())
        assertEquals(listOf(normal, locked), back.notes)
        assertEquals(listOf(private), back.privateNotes)
        assertEquals(allStyles, (back.notes[0].blocks[0] as Block.Text).spans)
    }
}
