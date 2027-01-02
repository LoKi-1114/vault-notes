package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Block.Check
import io.github.yashvanth1114.vaultnotes.data.Block.Image
import io.github.yashvanth1114.vaultnotes.data.Block.Text
import io.github.yashvanth1114.vaultnotes.data.BlockOps
import io.github.yashvanth1114.vaultnotes.data.ImageStore
import io.github.yashvanth1114.vaultnotes.data.ListOps
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.Style.BOLD
import io.github.yashvanth1114.vaultnotes.data.Style.ITALIC
import io.github.yashvanth1114.vaultnotes.security.Recovery
import io.github.yashvanth1114.vaultnotes.security.Space
import io.github.yashvanth1114.vaultnotes.security.WrongPasswordException
import io.github.yashvanth1114.vaultnotes.share.BackupFile
import io.github.yashvanth1114.vaultnotes.share.TextFormats
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec

class SpanOpsTest {
    @Test fun typingInsideBoldStaysBold() {
        val s = listOf(Span(0, 5, BOLD))
        assertEquals(listOf(Span(0, 6, BOLD)), SpanOps.adjust(s, "hello", "helxlo", emptySet()))
    }

    @Test fun typingAtEndUsesTypingStyles() {
        val s = listOf(Span(0, 5, BOLD))
        // without BOLD in typing styles the span doesn't grow
        assertEquals(listOf(Span(0, 5, BOLD)), SpanOps.adjust(s, "hello", "hello!", emptySet()))
        assertEquals(listOf(Span(0, 6, BOLD)), SpanOps.adjust(s, "hello", "hello!", setOf(BOLD)))
    }

    @Test fun typingBeforeSpanShiftsIt() {
        assertEquals(listOf(Span(3, 6, BOLD)), SpanOps.adjust(listOf(Span(2, 5, BOLD)), "abcde", "Xabcde", emptySet()))
    }

    @Test fun deletingAcrossSpan() {
        // "ab[cde]f" delete "bcd" → "a[e]f"
        assertEquals(listOf(Span(1, 2, ITALIC)), SpanOps.adjust(listOf(Span(2, 5, ITALIC)), "abcdef", "aef", emptySet()))
        // deleting the whole styled part removes the span
        assertEquals(emptyList<Span>(), SpanOps.adjust(listOf(Span(1, 3, ITALIC)), "abcd", "ad", emptySet()))
    }

    @Test fun toggleAddsMergesRemoves() {
        val a = SpanOps.toggle(emptyList(), 0, 3, BOLD)
        assertEquals(listOf(Span(0, 3, BOLD)), a)
        val b = SpanOps.toggle(a, 2, 6, BOLD)
        assertEquals(listOf(Span(0, 6, BOLD)), b)
        val c = SpanOps.toggle(b, 2, 4, BOLD) // fully covered → removed from the middle
        assertEquals(listOf(Span(0, 2, BOLD), Span(4, 6, BOLD)), c)
    }

    @Test fun coversAndStylesAt() {
        val s = listOf(Span(0, 2, BOLD), Span(2, 5, BOLD), Span(1, 3, ITALIC))
        assertTrue(SpanOps.covers(s, 0, 5, BOLD))
        assertFalse(SpanOps.covers(s, 0, 5, ITALIC))
        assertEquals(setOf(BOLD, ITALIC), SpanOps.stylesAt(s, 2))
        assertEquals(setOf(BOLD), SpanOps.stylesAt(s, 5))
        assertEquals(setOf(BOLD), SpanOps.stylesAt(s, 0))
    }

    @Test fun sliceAndClean() {
        assertEquals(listOf(Span(0, 2, BOLD)), SpanOps.slice(listOf(Span(1, 5, BOLD)), 3, 9))
        assertEquals(listOf(Span(0, 4, BOLD)), SpanOps.clean(listOf(Span(2, 4, BOLD), Span(0, 2, BOLD), Span(3, 3, ITALIC))))
    }
}

class ListOpsTest {
    @Test fun bulletContinues() {
        val r = ListOps.afterEnter("• milk\n", 7)!!
        assertEquals("• milk\n• ", r.text)
        assertEquals(9, r.cursor)
    }

    @Test fun numberingCounts() {
        val r = ListOps.afterEnter("1. a\n2. b\n", 10)!!
        assertEquals("1. a\n2. b\n3. ", r.text)
    }

    @Test fun emptyItemEndsList() {
        val r = ListOps.afterEnter("• a\n• \n", 7)!!
        assertEquals("• a\n", r.text)
        assertEquals(4, r.cursor)
    }

    @Test fun plainLineIsNotAList() {
        assertNull(ListOps.afterEnter("hello\n", 6))
    }

    @Test fun toggleBulletsKeepsStyles() {
        val r = ListOps.toggle("ab\ncd", listOf(Span(3, 5, BOLD)), 0, 5, false)
        assertEquals("• ab\n• cd", r.text)
        assertEquals(listOf(Span(7, 9, BOLD)), r.spans)
        val back = ListOps.toggle(r.text, r.spans, 0, r.text.length, false)
        assertEquals("ab\ncd", back.text)
        assertEquals(listOf(Span(3, 5, BOLD)), back.spans)
    }

    @Test fun toggleNumbers() {
        assertEquals("1. x\n2. y", ListOps.toggle("x\ny", emptyList(), 0, 3, true).text)
    }
}

class BlockOps2Test {
    @Test fun splitKeepsStyles() {
        val e = BlockOps.lineToCheck(listOf(Text("ab\ncd\nef", listOf(Span(0, 2, BOLD), Span(6, 8, ITALIC)))), 0, 4)
        assertEquals(listOf(Text("ab", listOf(Span(0, 2, BOLD))), Check("cd"), Text("ef", listOf(Span(0, 2, ITALIC)))), e.blocks)
        val back = BlockOps.checkToText(e.blocks, 1)
        assertEquals(listOf(Text("ab\ncd\nef", listOf(Span(0, 2, BOLD), Span(6, 8, ITALIC)))), back.blocks)
    }

    @Test fun insertImageSplitsText() {
        val img = Image("p1", 10, 20)
        val e = BlockOps.insertImage(listOf(Text("one\ntwo", listOf(Span(4, 7, BOLD)))), 0, 4, img)
        assertEquals(listOf(Text("one"), img, Text("two", listOf(Span(0, 3, BOLD)))), e.blocks)
        assertEquals(2, e.focus)
    }

    @Test fun insertImageAtEndAndRemove() {
        val img = Image("p1", 10, 20)
        val e = BlockOps.insertImage(listOf(Text("hi")), null, 0, img)
        assertEquals(listOf(Text("hi"), img, Text("")), e.blocks)
        val r = BlockOps.removeItem(e.blocks, 1)
        assertEquals(listOf(Text("hi\n")), r.blocks)
    }

    @Test fun normalizeKeepsTextAfterPicture() {
        assertEquals(listOf(Image("a", 1, 1), Text("")), BlockOps.normalize(listOf(Image("a", 1, 1))))
    }
}

class Codec2Test {
    private val note = Note(
        title = "T", blocks = listOf(Text("bold it", listOf(Span(0, 4, BOLD))), Image("id1", 100, 50, "{\"a\":1}"), Check("x", true)),
        color = 2, pinned = true, folder = "Work", created = 10, updated = 20, reminder = 99, locked = true,
    )

    @Test fun blocksWithSpansAndImages() {
        assertEquals(note.blocks, NoteCodec.blocksFromJson(NoteCodec.blocksToJson(note.blocks)))
    }

    @Test fun lockedPayload() {
        val (t, b) = NoteCodec.fromLockedPayload(NoteCodec.lockedPayload(note))
        assertEquals("T", t); assertEquals(note.blocks, b)
        // the old format (blocks array only) still reads
        val (t2, b2) = NoteCodec.fromLockedPayload(NoteCodec.blocksToJson(note.blocks))
        assertNull(t2); assertEquals(note.blocks, b2)
    }

    @Test fun wholeNote() {
        val back = NoteCodec.noteFromJson(NoteCodec.noteToJson(note))
        assertEquals(note.copy(imageIds = listOf("id1")), back)
    }

    @Test fun vaultPayloadKeepsFolder() {
        val back = NoteCodec.fromVaultPayload(NoteCodec.vaultPayload(note), Note(id = 1))
        assertEquals("Work", back.folder)
        assertEquals(note.blocks, back.blocks)
    }
}

class RecoveryTest {
    private fun tmp(): File = Files.createTempDirectory("vn").toFile()
    private val dekA = SecretKeySpec(ByteArray(32) { 1 }, "AES")
    private val dekB = SecretKeySpec(ByteArray(32) { 2 }, "AES")

    @Test fun recoverAfterKeystoreLoss() {
        val dir = tmp()
        assertFalse(Recovery.isSet(dir))
        Recovery.setup(dir, "correct horse".toCharArray(), mapOf(Space.PRIVATE to dekA), bits = 2048)
        assertTrue(Recovery.isSet(dir))
        assertTrue(Recovery.hasRecord(dir, Space.PRIVATE))
        assertFalse(Recovery.hasRecord(dir, Space.LOCKED_NOTES))
        // A space created later is protected without the password (public key only).
        Recovery.addRecord(dir, Space.LOCKED_NOTES, dekB)
        assertArrayEquals(dekA.encoded, Recovery.recover(dir, Space.PRIVATE, "correct horse".toCharArray()).encoded)
        assertArrayEquals(dekB.encoded, Recovery.recover(dir, Space.LOCKED_NOTES, "correct horse".toCharArray()).encoded)
    }

    @Test fun wrongPasswordAndChange() {
        val dir = tmp()
        Recovery.setup(dir, "first-pass".toCharArray(), mapOf(Space.PRIVATE to dekA), bits = 2048)
        try {
            Recovery.recover(dir, Space.PRIVATE, "nope".toCharArray()); fail("wrong password accepted")
        } catch (e: WrongPasswordException) {
        }
        assertFalse(Recovery.verify(dir, "nope".toCharArray()))
        Recovery.changePassword(dir, "first-pass".toCharArray(), "second-pass".toCharArray())
        assertFalse(Recovery.verify(dir, "first-pass".toCharArray()))
        assertArrayEquals(dekA.encoded, Recovery.recover(dir, Space.PRIVATE, "second-pass".toCharArray()).encoded)
    }

    @Test fun noPlaintextKeyOnDisk() {
        val dir = tmp()
        Recovery.setup(dir, "pw-pw-pw-pw".toCharArray(), mapOf(Space.PRIVATE to dekA), bits = 2048)
        dir.listFiles()!!.forEach { f ->
            val bytes = f.readBytes()
            assertFalse("${f.name} holds the raw key", bytes.toList().windowed(32).any { it == dekA.encoded.toList() })
        }
    }

    @Test fun passwordSealRoundTrip() {
        val data = "hello".toByteArray()
        val sealed = Recovery.passwordSeal("pw".toCharArray(), data, iterations = 1000)
        assertArrayEquals(data, Recovery.passwordOpen("pw".toCharArray(), sealed))
        try {
            Recovery.passwordOpen("px".toCharArray(), sealed); fail()
        } catch (e: WrongPasswordException) {
        }
    }
}

class BackupTest {
    @Test fun roundTrip() {
        val pic = ByteArray(5000) { (it % 251).toByte() }
        val content = BackupFile.Content(
            notes = listOf(Note(title = "a", blocks = listOf(Text("x"), Image("p", 1, 1)), created = 5, updated = 6, imageIds = listOf("p"))),
            privateNotes = listOf(Note(title = "secret", created = 7, updated = 8)),
            folders = listOf("Work"), privateFolders = listOf("Diary"),
            images = mapOf("p" to pic),
        )
        val bytes = BackupFile.write(content, "backup-pass".toCharArray())
        assertTrue(BackupFile.isBackup(bytes))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("secret"))
        val back = BackupFile.read(bytes, "backup-pass".toCharArray())
        assertEquals(content.notes, back.notes)
        assertEquals(content.privateNotes, back.privateNotes)
        assertEquals(listOf("Work"), back.folders)
        assertEquals(listOf("Diary"), back.privateFolders)
        assertArrayEquals(pic, back.images["p"])
        try {
            BackupFile.read(bytes, "wrong".toCharArray()); fail()
        } catch (e: WrongPasswordException) {
        }
    }
}

class ImageStoreTest {
    @Test fun plainEncryptedAndMove() {
        val a = ImageStore(Files.createTempDirectory("img").toFile())
        val b = ImageStore(Files.createTempDirectory("img").toFile())
        val k = SecretKeySpec(ByteArray(32) { 3 }, "AES")
        val data = "picture".toByteArray()
        val id = a.save(data, null)
        assertArrayEquals(data, a.load(id, null))
        // lock: same store, encrypted
        a.moveTo(id, null, a, k)
        assertNull(a.load(id, null))
        assertArrayEquals(data, a.load(id, k))
        // move to the other store, encrypted the same
        a.moveTo(id, k, b, k)
        assertFalse(a.exists(id))
        assertArrayEquals(data, b.load(id, k))
        // unlock
        b.moveTo(id, k, b, null)
        assertArrayEquals(data, b.load(id, null))
    }
}

class ListCapitalsTest {
    @Test fun aNewItemStartsWithACapital() {
        for (s in listOf("1. milk\n2. ", "• milk\n• ", "  10. ", "a\n", "", "\u200B")) assertTrue(s, ListOps.startsItem(s))
        val r = ListOps.afterEnter("1. milk\n", 8)!!
        assertTrue(ListOps.startsItem(r.text.substring(0, r.cursor)))
    }

    @Test fun enterGoesOnWithTheList() {
        assertEquals(ListOps.EnterStep("\n2. ", 0), ListOps.enterStep("a\n1. milk"))
        assertEquals(ListOps.EnterStep("\n  10. ", 0), ListOps.enterStep("  9. milk"))
        assertEquals(ListOps.EnterStep("\n• ", 0), ListOps.enterStep("\u200B• milk"))
        assertNull(ListOps.enterStep("1. a\nmilk"))
        assertNull(ListOps.enterStep("1. milk", cut = true))
    }

    @Test fun enterOnAnEmptyItemEndsTheList() {
        assertEquals(ListOps.EnterStep("", 3), ListOps.enterStep("1. a\n2. "))
        assertEquals(ListOps.EnterStep("", 2), ListOps.enterStep("\u200B• "))
        // The keyboard has just written the item's text, in the same go.
        assertEquals(ListOps.EnterStep("\n3. ", 0), ListOps.enterStep("1. a\n2. ", more = true))
    }

    @Test fun insideAnItemItDoesNot() {
        for (s in listOf("1. milk\n2. b", "• milk ", "milk 2. ", "\u200Bmilk ")) assertFalse(s, ListOps.startsItem(s))
        assertFalse(ListOps.startsItem("2. ", cut = true)) // the line's beginning is not known
    }
}

class Formats2Test {
    @Test fun htmlStylesAndPictures() {
        val n = Note(blocks = listOf(Text("ab cd", listOf(Span(0, 2, BOLD), Span(3, 5, Style.HIGHLIGHT))), Image("i", 1, 1)))
        val h = TextFormats.html(n, "#fff") { byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()) }
        assertTrue(h.contains("<b>ab</b> <mark>cd</mark>"))
        assertTrue(h.contains("data:image/png;base64,"))
    }

    @Test fun markdownStyles() {
        val n = Note(blocks = listOf(Text("make it bold ", listOf(Span(8, 13, BOLD))), Block.Image("i", 1, 1)))
        assertEquals("make it **bold** \n*[Picture]*\n", TextFormats.markdown(n))
    }

    @Test fun plainHasPicturePlaceholder() {
        assertEquals("x\n[Drawing]", TextFormats.plain(Note(blocks = listOf(Text("x"), Image("i", 1, 1, "{}")))))
    }
}
