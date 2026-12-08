package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Block.Check
import io.github.yashvanth1114.vaultnotes.data.Block.Text
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.data.matches
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import io.github.yashvanth1114.vaultnotes.security.Crypto
import io.github.yashvanth1114.vaultnotes.share.TextFormats
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class BlockOpsTest {
    @Test fun lineToCheckMiddleLine() {
        val e = BlockOps.lineToCheck(listOf(Text("a\nbb\nc")), 0, 3)
        assertEquals(listOf(Text("a"), Check("bb"), Text("c")), e.blocks)
        assertEquals(1, e.focus)
        assertEquals(1, e.cursor)
    }

    @Test fun lineToCheckOnlyLine() {
        val e = BlockOps.lineToCheck(listOf(Text("milk")), 0, 4)
        assertEquals(listOf(Check("milk")), e.blocks)
        assertEquals(0, e.focus)
        assertEquals(4, e.cursor)
    }

    @Test fun lineToCheckFirstAndLast() {
        assertEquals(listOf(Check("a"), Text("b")), BlockOps.lineToCheck(listOf(Text("a\nb")), 0, 0).blocks)
        assertEquals(listOf(Text("a"), Check("b")), BlockOps.lineToCheck(listOf(Text("a\nb")), 0, 3).blocks)
        // Cursor right after a line break belongs to the next (empty) line.
        assertEquals(listOf(Text("a"), Check("")), BlockOps.lineToCheck(listOf(Text("a\n")), 0, 2).blocks)
    }

    @Test fun checkToTextMergesNeighbours() {
        val e = BlockOps.checkToText(listOf(Text("a"), Check("b"), Text("c")), 1, 1)
        assertEquals(listOf(Text("a\nb\nc")), e.blocks)
        assertEquals(0, e.focus)
        assertEquals(3, e.cursor)
    }

    @Test fun roundTripLineCheckText() {
        val start = listOf<Block>(Text("one\ntwo\nthree"))
        val a = BlockOps.lineToCheck(start, 0, 5)
        val b = BlockOps.checkToText(a.blocks, a.focus, a.cursor)
        assertEquals(start, b.blocks)
        assertEquals(5, b.cursor)
    }

    @Test fun enterSplitsItem() {
        val e = BlockOps.checkTextChanged(listOf(Check("milkbread", true)), 0, "milk\nbread", 5)
        assertEquals(listOf(Check("milk", true), Check("bread")), e.blocks)
        assertEquals(1, e.focus)
        assertEquals(0, e.cursor)
    }

    @Test fun pasteManyLines() {
        val e = BlockOps.checkTextChanged(listOf(Text("x"), Check("")), 1, "a\nb\nc", 5)
        assertEquals(listOf(Text("x"), Check("a"), Check("b"), Check("c")), e.blocks)
        assertEquals(3, e.focus)
        assertEquals(1, e.cursor)
    }

    @Test fun enterOnEmptyItemEndsList() {
        val e = BlockOps.checkTextChanged(listOf(Check("a"), Check("")), 1, "\n", 1)
        assertEquals(listOf(Check("a"), Text("")), e.blocks)
        assertEquals(1, e.focus)
        assertEquals(0, e.cursor)
    }

    @Test fun backspaceOnEmptyItemRemovesIt() {
        val e = BlockOps.backspaceAtStart(listOf(Text("x"), Check(""), Text("y")), 1)
        assertEquals(listOf(Text("x\ny")), e.blocks)
        assertEquals(0, e.focus)
        assertEquals(1, e.cursor)
        val f = BlockOps.backspaceAtStart(listOf(Check("a"), Check("")), 1)
        assertEquals(listOf(Check("a")), f.blocks)
        assertEquals(0, f.focus)
        assertEquals(1, f.cursor)
    }

    @Test fun backspaceOnFirstEmptyItem() {
        val e = BlockOps.backspaceAtStart(listOf(Check("")), 0)
        assertEquals(listOf(Text("")), e.blocks)
    }

    @Test fun backspaceOnTextItemTurnsItIntoText() {
        val e = BlockOps.backspaceAtStart(listOf(Text("x"), Check("abc")), 1)
        assertEquals(listOf(Text("x\nabc")), e.blocks)
        assertEquals(2, e.cursor)
    }

    @Test fun removeItem() {
        val e = BlockOps.removeItem(listOf(Check("a"), Check("b")), 0)
        assertEquals(listOf(Check("b")), e.blocks)
        assertEquals(0, e.focus)
        val f = BlockOps.removeItem(listOf(Check("a")), 0)
        assertEquals(listOf(Text("")), f.blocks)
    }
}

class CodecTest {
    private val note = Note(
        id = 7, title = "Shopping \"list\" ✓",
        blocks = listOf(Text("line 1\nline 2 ünïcødé 😀"), Check("milk", true), Check("eggs")),
        color = 3, pinned = true, created = 1000, updated = 2000,
    )

    @Test fun blocksRoundTrip() {
        assertEquals(note.blocks, NoteCodec.blocksFromJson(NoteCodec.blocksToJson(note.blocks)))
        assertEquals(listOf(Text("")), NoteCodec.blocksFromJson(null))
        assertEquals(listOf(Text("")), NoteCodec.blocksFromJson("[]"))
    }

    @Test fun vaultPayloadRoundTrip() {
        val base = Note(id = 7, pinned = true, created = 1000, updated = 2000)
        val back = NoteCodec.fromVaultPayload(NoteCodec.vaultPayload(note), base)
        assertEquals(note, back)
    }
}

class CryptoTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    @Test fun sealOpen() {
        val text = "secret ✓ " + "x".repeat(5000)
        val sealed = Crypto.sealText(key, text)
        assertEquals(text, Crypto.openText(key, sealed))
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains("secret"))
    }

    @Test fun freshIvEveryTime() {
        val a = Crypto.sealText(key, "same")
        val b = Crypto.sealText(key, "same")
        assertNotEquals(a.toList(), b.toList())
    }

    @Test fun tamperingIsDetected() {
        val sealed = Crypto.sealText(key, "hello")
        sealed[sealed.size - 1] = (sealed[sealed.size - 1].toInt() xor 1).toByte()
        try {
            Crypto.openText(key, sealed); fail("tampered data was accepted")
        } catch (e: Exception) {
            // AEADBadTagException
        }
    }

    @Test fun wrongKeyFails() {
        val sealed = Crypto.seal(key, byteArrayOf(1, 2, 3))
        val other = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        assertArrayEquals(byteArrayOf(1, 2, 3), Crypto.open(key, sealed))
        try {
            Crypto.open(other, sealed); fail("opened with the wrong key")
        } catch (e: Exception) {
        }
    }
}

class FormatsTest {
    private val note = Note(title = "Trip <plan>", blocks = listOf(Text("Pack\nbags"), Check("tickets", true), Check("passport")))

    @Test fun plain() {
        assertEquals("Trip <plan>\n\nPack\nbags\n☑ tickets\n☐ passport", TextFormats.plain(note))
    }

    @Test fun markdown() {
        assertEquals("# Trip <plan>\n\nPack  \nbags\n- [x] tickets\n- [ ] passport\n", TextFormats.markdown(note))
    }

    @Test fun htmlEscapesAndLists() {
        val h = TextFormats.html(note, "#FFFFFF")
        assertTrue(h.contains("<h1>Trip &lt;plan&gt;</h1>"))
        assertTrue(h.contains("<li class=\"done\"><input type=\"checkbox\" disabled checked><span>tickets</span></li>"))
        assertEquals(1, Regex("<ul>").findAll(h).count())
    }

    @Test fun fileNames() {
        assertEquals("Trip plan", TextFormats.fileName(note))
        assertEquals("a b", TextFormats.fileName(Note(title = "a/b")))
        assertEquals("first line", TextFormats.fileName(Note(blocks = listOf(Text("\nfirst line\nsecond")))))
        assertEquals("Note", TextFormats.fileName(Note()))
    }
}

class ListTest {
    @Test fun pinnedFirstThenOrder() {
        val a = Note(id = 1, title = "b", updated = 3)
        val b = Note(id = 2, title = "a", updated = 1, pinned = true)
        val c = Note(id = 3, title = "c", updated = 2)
        assertEquals(listOf(2L, 1L, 3L), listOf(a, b, c).sortedFor(SortOrder.EDITED).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), listOf(a, b, c).sortedFor(SortOrder.TITLE).map { it.id })
    }

    @Test fun search() {
        val n = Note(title = "Groceries", blocks = listOf(Check("Oat milk")))
        assertTrue(n.matches("milk"))
        assertTrue(n.matches("GROC"))
        assertTrue(n.matches("  "))
        assertFalse(n.matches("bread"))
    }
}
