package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Search
import io.github.yashvanth1114.vaultnotes.data.SearchCache
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.data.searchFor
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cards used to scan each note's whole text on the screen's thread for every letter typed. Now [Search.cardMatch]
 * does it once in the background with the cached folded text. These tests check the cards show exactly what they did
 * before, and time a very long note.
 */
class SearchSpeedTest {
    private val words = listOf(
        "driver", "for", "tomorrow", "Lost", "You", "Forever", "Mydramalist", "café", "glory", "e-mail",
        "불시착", "사랑의", "ABC-482", "ABC-4823", "shopping", "(weekly)", "hello", "world", "note", "a",
    )

    private fun longText(chars: Int, seed: Int = 7): String {
        val r = java.util.Random(seed.toLong())
        val sb = StringBuilder()
        while (sb.length < chars) {
            sb.append(words[r.nextInt(words.size)])
            sb.append(if (r.nextInt(12) == 0) "\n" else " ")
        }
        return sb.toString()
    }

    /** What the card showed before: worked out straight from the note's text. */
    private fun oldCard(q: Search.Query, n: Note): Search.CardMatch {
        val title = n.title.trim()
        return Search.CardMatch(
            Search.highlights(q, title),
            if (n.locked) null else Search.snippet(q, n.plainText),
            if (n.locked) 0 else Search.rankedHits(q, n.title).size + Search.rankedHits(q, n.plainText).size,
        )
    }

    private fun assertSame(a: Search.CardMatch, b: Search.CardMatch, what: String) {
        assertEquals("title $what", a.title, b.title)
        assertEquals("snippet $what", a.snippet, b.snippet)
        assertEquals("count $what", a.count, b.count)
    }

    @Test fun cardsShowTheSameAsBefore() {
        val notes = (1..12).map { i ->
            Note(
                id = i.toLong(),
                title = listOf("Driver for tomorrow", "Lost You Forever", "", "  ABC-482 list ", "café notes")[i % 5],
                blocks = listOf(Block.Text(longText(3000 + i * 500, i)), Block.Check("​buy milk(2L)", i % 2 == 0)),
            )
        }
        val queries = listOf(
            "driver for tomorrow", "you", "my", "cafe", "abc-482", "abc 482", "\"lost you\"", "glroy", "불시",
            "ㅂㅅㅊ", "e mail", "(", "helloworld", "a", "milk", "zzzz",
        )
        val cache = SearchCache()
        for (raw in queries) {
            val q = Search.parse(raw)
            for (n in notes) assertSame(oldCard(q, n), Search.cardMatch(q, cache.get(n), n.locked), "for \"$raw\" in note ${n.id}")
        }
        // Locked notes: title marks only, as before.
        val locked = Note(id = 99, title = "Driver secret", blocks = emptyList(), locked = true)
        val q = Search.parse("driver")
        assertSame(oldCard(q, locked), Search.cardMatch(q, cache.get(locked), true), "locked")
    }

    @Test fun titleSortIsUnchanged() {
        val notes = listOf("Note 10", "", "note 2", "Note 1", "", "가나", "Ápple").mapIndexed { i, t ->
            Note(id = i.toLong(), title = t, blocks = listOf(Block.Text("body ${7 - i}")))
        }
        val order = io.github.yashvanth1114.vaultnotes.data.NaturalOrder()
        val expected = notes.sortedWith(compareBy(order) { it.title.ifBlank { it.plainText }.trim() })
        assertEquals(expected.map { it.id }, notes.sortedFor(SortOrder.TITLE).map { it.id })
    }

    @Test fun longNoteIsFastToShowOnACard() {
        val n = Note(id = 1, title = "Long note", blocks = listOf(Block.Text(longText(500_000))))
        val notes = listOf(n)
        val cache = SearchCache()
        for (raw in listOf("driver for tomorrow", "glroy", "a")) {
            val q = Search.parse(raw)
            // Warm up the JIT so the numbers mean something.
            repeat(2) { oldCard(q, n); Search.cardMatch(q, cache.get(n), false) }
            val t0 = System.nanoTime()
            val before = oldCard(q, n)
            val t1 = System.nanoTime()
            notes.searchFor(raw, cache) // the list search folds the note (once, cached)
            val t2 = System.nanoTime()
            val after = Search.cardMatch(q, cache.get(n), false)
            val t3 = System.nanoTime()
            assertSame(before, after, "long note \"$raw\"")
            println(
                "500k-char note, \"$raw\": card on screen thread before ${(t1 - t0) / 1_000_000} ms; " +
                    "now 0 ms on the screen thread (background: list ${(t2 - t1) / 1_000_000} ms + card ${(t3 - t2) / 1_000_000} ms), ${after.count} hits",
            )
            assertTrue((t3 - t2) <= (t1 - t0))
        }
    }
}
