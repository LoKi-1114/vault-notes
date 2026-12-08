package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.share.TextImport
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class TextImportTest {
    private val sample = "Trip 🏖️ plan\nPack 🎒 and ❤️ sunscreen 😎 👍🏽"

    @Test fun utf8WithAndWithoutBom() {
        assertEquals(sample, TextImport.decode(sample.toByteArray()))
        assertEquals(sample, TextImport.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + sample.toByteArray()))
    }

    @Test fun utf16() {
        assertEquals(sample, TextImport.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + sample.toByteArray(Charsets.UTF_16LE)))
        assertEquals(sample, TextImport.decode(sample.toByteArray(Charsets.UTF_16BE)))
        assertEquals("Hello note", TextImport.decode("Hello note".toByteArray(Charsets.UTF_16LE)))
    }

    /** Emoji saved as two 3-byte halves (CESU-8 / Java modified UTF-8): other apps show these as boxes. */
    @Test fun cesu8EmojiRecovered() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).writeUTF(sample)
        val bytes = out.toByteArray().drop(2).toByteArray() // writeUTF puts a 2-byte length first
        assertEquals(sample, TextImport.decode(bytes))
    }

    @Test fun legacyFallback() {
        val bytes = "Café – 5€".toByteArray(charset("windows-1252"))
        assertEquals("Café – 5€", TextImport.decode(bytes))
    }

    @Test fun firstLineBecomesTitle() {
        val n = TextImport.toNote("Shopping 🛒\r\nmilk\r\nbread 🍞\n")
        assertEquals("Shopping 🛒", n.title)
        assertEquals(listOf(Block.Text("milk\nbread 🍞")), n.blocks)
    }

    @Test fun singleLongLineStaysBody() {
        val long = "x".repeat(120)
        val n = TextImport.toNote(long, fileName = "My note")
        assertEquals("My note", n.title)
        assertEquals(listOf(Block.Text(long)), n.blocks)
        val short = TextImport.toNote("just one line")
        assertEquals("", short.title)
        assertEquals(listOf(Block.Text("just one line")), short.blocks)
    }

    @Test fun subject() {
        val same = TextImport.toNote("Title\nbody", subject = "Title")
        assertEquals("Title", same.title); assertEquals(listOf(Block.Text("body")), same.blocks)
        val other = TextImport.toNote("line one\nline two", subject = "Subject")
        assertEquals("Subject", other.title); assertEquals(listOf(Block.Text("line one\nline two")), other.blocks)
    }

    @Test fun checklistLines() {
        val n = TextImport.toNote("To do\n☐ eggs 🥚\n☑ milk\n- [ ] bread\n[x] jam\nnotes after")
        assertEquals("To do", n.title)
        assertEquals(
            listOf(
                Block.Check("eggs 🥚", false), Block.Check("milk", true), Block.Check("bread", false),
                Block.Check("jam", true), Block.Text("notes after"),
            ),
            n.blocks,
        )
    }

    @Test fun fileNameTitle() {
        assertEquals("Grocery list", TextImport.titleFromFileName("Grocery_list.txt"))
        assertEquals(null, TextImport.titleFromFileName(null))
    }
}
