package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Search
import io.github.yashvanth1114.vaultnotes.data.matches
import io.github.yashvanth1114.vaultnotes.data.searchFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun note(body: String, title: String = "", id: Long = 1) =
        Note(id = id, title = title, blocks = listOf(Block.Text(body)))

    private fun hit(body: String, q: String) = note(body).matches(q)

    @Test fun bracketsDoNotGetInTheWay() {
        assertTrue(hit("Hello(world)", "hello world"))
        assertTrue(hit("Hello(world)", "Hello(world)"))
        assertTrue(hit("Hello(world)", "world hello"))
        assertTrue(hit("Hello (world)", "helloworld"))
        assertTrue(hit("[todo]: buy-milk!", "todo buy milk"))
        assertTrue(hit("call mom @ 5pm", "call mom 5pm"))
        assertFalse(hit("Hello(world)", "hello there"))
    }

    @Test fun punctuationAndSpacesIgnored() {
        assertTrue(hit("my e-mail address", "email"))
        assertTrue(hit("my email address", "e mail"))
        assertTrue(hit("it's done", "its"))
        assertTrue(hit("Wi-Fi password: abc", "wifi password"))
        assertTrue(hit("phone 98450-12345", "9845012345"))
    }

    @Test fun caseAndAccents() {
        assertTrue(hit("Café RÉSUMÉ", "cafe resume"))
        assertTrue(hit("cafe resume", "café résumé"))
        assertTrue(hit("Straße", "strasse"))
    }

    @Test fun otherScriptsKeepTheirMarks() {
        assertTrue(hit("नमस्ते दुनिया", "नमस्ते"))
        assertTrue(hit("வணக்கம் உலகம்", "உலகம்"))
        // A different vowel sign is a different word (found only as a possible typo).
        assertEquals(Search.Level.TYPO, Search.level(Search.parse("कामल"), Search.haystack(note("कमल"))))
        assertFalse(hit("कमल", "कोई"))
    }

    @Test fun emoji() {
        assertTrue(hit("Party 🎉🎉 tonight", "🎉"))
        assertTrue(hit("I ❤️ you", "❤"))
        assertTrue(hit("I ❤ you", "❤️"))
        assertTrue(hit("👍🏽 ok", "👍"))
        assertTrue(hit("party🎉time", "party time"))
        assertFalse(hit("Party tonight", "🎉"))
    }

    @Test fun typos() {
        assertTrue(hit("Grocery list", "grocrey"))   // swapped letters
        assertTrue(hit("Grocery list", "grocey"))    // missing letter
        assertTrue(hit("Meeting notes", "meetting")) // extra letter
        assertTrue(hit("Restaurant bookings", "resturant"))
        assertFalse(hit("cat", "cut"))               // too short to guess
        assertFalse(hit("Grocery list", "gallery"))
    }

    @Test fun partialWordsWhileTyping() {
        assertTrue(hit("Birthday party", "birth"))
        assertTrue(hit("Birthday party", "bir par"))
        assertTrue(hit("Birthday party", "birthd"))
    }

    @Test fun quotedPhrase() {
        assertTrue(hit("buy red apples", "\"red apples\""))
        assertFalse(hit("red car and green apples", "\"red apples\""))
        assertTrue(hit("red car and green apples", "red apples"))
    }

    @Test fun symbolsOnlySearchedAsTyped() {
        assertTrue(hit("price: $50", "$"))
        assertTrue(hit("a (b)", "("))
        assertFalse(hit("plain", "#"))
    }

    @Test fun titleAndChecklistSearched() {
        assertTrue(Note(title = "Shopping (weekly)", blocks = listOf(Block.Text(""))).matches("shopping weekly"))
        val check = Note(blocks = listOf(Block.Check("​Buy milk(2L)")))
        assertTrue(check.matches("milk 2l"))
    }

    @Test fun ranking() {
        val a = note("hello world in the body", id = 1)
        val b = note("nothing", title = "Hello world", id = 2)
        val c = note("helo wrold", id = 3)
        val d = note("unrelated", id = 4)
        assertEquals(listOf(2L, 1L), listOf(a, b, c, d).searchFor("hello world").filter { it.id != 3L }.map { it.id })
        assertEquals(listOf(2L, 1L, 3L), listOf(c, a, b, d).searchFor("hello world").map { it.id })
        assertEquals(4, listOf(a, b, c, d).searchFor("  ").size)
    }

    @Test fun highlightsPointAtOriginalText() {
        val text = "Say Hello(world) to Café"
        val q = Search.parse("hello world cafe")
        val parts = Search.highlights(q, text).map { text.substring(it) }
        assertEquals(listOf("Hello", "world", "Café"), parts)
        val compact = Search.highlights(Search.parse("helloworld"), text).map { text.substring(it) }
        assertEquals(listOf("Hello(world"), compact)
        val emoji = "go 🎉 now"
        assertEquals(listOf("🎉"), Search.highlights(Search.parse("🎉"), emoji).map { emoji.substring(it) })
        val typo = Search.highlights(Search.parse("grocrey"), "my grocery list").map { "my grocery list".substring(it) }
        assertEquals(listOf("grocery"), typo)
    }

    @Test fun snippetAroundMatch() {
        val long = "First line\n" + "filler words ".repeat(30) + "\nthe secret (code) is here"
        val s = Search.snippet(Search.parse("secret code"), long)
        assertNotNull(s)
        val (piece, ranges) = s!!
        assertTrue(piece.startsWith("… the secret"))
        assertEquals(listOf("secret (code"), ranges.map { piece.substring(it) }) // the phrase is one hit
    }

    @Test fun distance() {
        assertEquals(0, Search.distance("abc", "abc"))
        assertEquals(1, Search.distance("abc", "acb"))
        assertEquals(1, Search.distance("abc", "abcd"))
        assertEquals(2, Search.distance("kitten", "sittin"))
    }
}
