package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import io.github.yashvanth1114.vaultnotes.data.WebNames
import io.github.yashvanth1114.vaultnotes.data.WebSites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebNamesTest {
    private fun names(s: String, item: Boolean = false) = WebNames.find(s, item).map { it.text }
    private fun words(s: String) = names(s).map { WebNames.words(it) }
    private fun search(name: String) = "https://en.wikipedia.org/w/index.php?title=Special:Search&go=Go&search=$name"

    // ---- what counts as a name

    @Test fun theUsersFormat() {
        assertEquals(listOf("Virat kohli", "Jasprit Bumrah", "Glenn Maxwell"), words("Virat-kohli/ Jasprit-Bumrah/ Glenn-Maxwell(Aus),etc"))
        assertEquals(listOf("virat-kohli", "jasprit-bumrah"), names("virat-kohli/jasprit-bumrah"))
        assertEquals(listOf("Virat-kohli", "Bumrah"), names("Players: Virat-kohli / Bumrah"))
        assertEquals(listOf("Virat Kohli", "Joe Root"), names("Virat Kohli/Joe Root"))
    }

    @Test fun placesAreThoseInTheText() {
        val t = "Top\n____\n1. Glenn-Maxwell(Aus)\n  • Virat Kohli - batsman\nABC-482 and Jasprit-Bumrah"
        for (n in WebNames.find(t)) assertEquals(n.text, t.substring(n.start, n.end))
        assertEquals(listOf("Glenn-Maxwell", "Virat Kohli", "ABC-482", "Jasprit-Bumrah"), names(t))
    }

    @Test fun listEntries() {
        assertEquals(listOf("kohli", "Joe Root", "Pelé", "AB de Villiers"), names("1. kohli\n2) Joe Root (England)\n• Pelé: striker\n- AB de Villiers, 41"))
        assertEquals(listOf("ABC-482", "XY12345"), names("1. ABC-482\n2. XY12345"))
        assertEquals(listOf("Virat Kohli"), names("  Virat Kohli ", item = true))
        assertEquals(listOf("Virat-Kohli", "Joe-Root"), names("1. Virat-Kohli/ Joe-Root"))
    }

    @Test fun ordinaryTextIsLeftAlone() {
        for (t in listOf(
            "", "____________", "12/10/2026", "yes and/or no", "90 km/h", "A well-known follow-up", "Meeting at 10:30",
            "https://site.com/Virat-Kohli", "www.site.com/Joe-Root/ABC-482", "me@Virat-Kohli.com",
            "1. Buy milk and bread and then go to the gym in the evening",
        )) assertEquals(t, emptyList<String>(), names(t))
    }

    @Test fun shortNamesOpenTheFullOne() {
        fun full(name: String, text: String) = WebNames.find(text).first { it.text == name }.let { WebNames.fullName(it.text, listOf(Block.Text(text)), 0, it.start) }
        assertEquals("Virat Kohli", full("kohli", "1. Virat Kohli\n2. Joe Root\n____\n1. kohli"))
        assertEquals("Virat Kohli", full("Kohli", "1. Kohli\n\nVirat-Kohli/ Joe-Root"))
        // Two of them: no guess.
        assertEquals("Kohli", full("Kohli", "1. Kohli\n2. Virat Kohli\n3. Taruwar Kohli"))
        // ...unless only one is in the same part of the note.
        assertEquals("Virat Kohli", full("Kohli", "1. Taruwar Kohli\n________\n1. Kohli\n2. Virat Kohli\n________\n1. Joe Root"))
        assertEquals("ABC-482", full("ABC-482", "1. ABC-482\n2. ABC-482 Blue"))
    }

    // ---- addresses

    @Test fun wikipediaGoesToThePage() {
        for (s in listOf("en.wikipedia.org", "https://en.wikipedia.org/", "wikipedia.org", "https://en.wikipedia.org/wiki/Virat_Kohli"))
            assertEquals(s, search("Virat%20kohli"), WebSites.page(WebSites.learn(s, listOf("Virat Kohli"))!!, "Virat-kohli")!!.address)
        assertEquals("https://de.wikipedia.org/w/index.php?title=Special:Search&go=Go&search=Mbapp%C3%A9", WebSites.page("de.wikipedia.org", "Mbappé")!!.address)
    }

    @Test fun learnsFromThePageOfOneName() {
        fun open(typed: String, name: String) = WebSites.page(WebSites.learn(typed, listOf("Joe Root", "Virat Kohli", "ABC-482"))!!, name)!!
        assertEquals("https://site.com/players/pat-cummins/", open("site.com/players/virat-kohli/", "Pat Cummins").address)
        assertEquals("https://site.com/Pat_Cummins", open("https://site.com/Virat_Kohli", "Pat Cummins").address)
        assertEquals("https://site.com/?q=Pat%20Cummins", open("https://site.com/?q=Virat%20Kohli", "Pat Cummins").address)
        assertEquals("https://site.com/item/xyz-9", open("https://site.com/item/abc-482", "XYZ-9").address)
        assertEquals("https://site.com/item/XYZ-9", open("https://site.com/item/ABC-482", "XYZ-9").address)
        assertEquals("https://site.com/a/Pat%20Cummins/b", open("https://site.com/a/{name}/b", "Pat Cummins").address)
        assertEquals("https://site.com/Pat%20Cummins", open("https://site.com/%s", "Pat Cummins").address)
    }

    @Test fun aPageWithItsOwnNumberIsSearchedInstead() {
        val p = WebSites.page(WebSites.learn("https://www.site.com/cricketers/virat-kohli-253802", listOf("Virat Kohli"))!!, "Joe Root")!!
        assertFalse(p.direct)
        assertEquals("https://duckduckgo.com/?q=site%3Asite.com%20Joe%20Root", p.address)
    }

    @Test fun whatIsNoAddress() {
        for (s in listOf("", "wiki", "Virat Kohli", "me@site.com", "see site.com")) assertNull(s, WebSites.learn(s, emptyList()))
        assertNull(WebSites.open("Virat Kohli", null))
        assertEquals("https://site.com/a", WebSites.open("site.com/a", null)!!.address)
        assertEquals(search("Virat%20Kohli"), WebSites.open("Virat Kohli", "en.wikipedia.org")!!.address)
    }

    // ---- kept with the note

    @Test fun storedWithTheNote() {
        val spans = listOf(Span(0, 5, Style.LINK, web = "https://site.com/a,b"), Span(6, 9, Style.LINK, NoteRef(7, 1000, 55, 2)))
        val n = Note(title = "T", blocks = listOf(Block.Text("kohli abc", spans), Block.Check("kohli", links = listOf(Span(0, 5, Style.LINK, web = "Virat Kohli")))), site = "en.wikipedia.org", sections = true)
        assertEquals(n.blocks, NoteCodec.blocksFromJson(NoteCodec.blocksToJson(n.blocks)))
        assertEquals(NoteCodec.Locked("T", n.blocks, n.site, true), NoteCodec.fromLockedPayload(NoteCodec.lockedPayload(n)))
        assertEquals(n.site, NoteCodec.fromVaultPayload(NoteCodec.vaultPayload(n), Note()).site)
        assertEquals(n.site to true, NoteCodec.noteFromJson(NoteCodec.noteToJson(n)).let { it.site to it.sections })
        assertTrue(NoteCodec.fromVaultPayload(NoteCodec.vaultPayload(n), Note()).sections)
        assertNull(NoteCodec.noteFromJson(NoteCodec.noteToJson(n.copy(site = null))).site)
    }

    @Test fun webLinksReplaceAndStayApart() {
        val a = SpanOps.linkWeb(listOf(Span(0, 5, Style.LINK, NoteRef(1, 2))), 0, 5, "a.com")
        assertEquals(listOf(Span(0, 5, Style.LINK, web = "a.com")), a)
        assertEquals(2, SpanOps.linkWeb(a, 5, 9, "b.com").size)
    }

    // ---- long notes

    @Test fun twelveThousandCharactersAreQuick() {
        val part = (1..25).joinToString("\n") { "$it. Player Number$it" } + "\nVirat-kohli/ Jasprit-Bumrah/ Glenn-Maxwell(Aus)\nSome text that is no list at all, just words.\n" + "_".repeat(49) + "\n"
        val note = buildString { var i = 0; while (length < 120_000) append(part.replace("Player", "Player${i++}")) }
        WebNames.find(note.take(12_000)) // warm up
        WebNames.forget()
        val first = System.nanoTime()
        val n = WebNames.find(note.take(12_000)).size
        val cold = (System.nanoTime() - first) / 1e6
        val again = System.nanoTime()
        repeat(50) { WebNames.find(note.take(12_000) + it) }
        val typed = (System.nanoTime() - again) / 1e6 / 50
        println("12,000 characters: $n names, first look %.1f ms, per letter typed %.2f ms".format(cold, typed))
        assertTrue("$n", n > 300)
        assertTrue("$cold", cold < 300)
        assertTrue("$typed", typed < 10)
    }
}
