package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.ListFilter
import io.github.yashvanth1114.vaultnotes.data.ListFilter.Choice
import io.github.yashvanth1114.vaultnotes.data.NameLists
import io.github.yashvanth1114.vaultnotes.data.TextParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListFilterTest {
    private val note = """
        Cricket:
        V=

        1. Virat Kohli
        2. Joe Root
        3. Jasprit Bumrah
        4. Harmanpreet Kaur
        5. Shubman Gill
        ____________
        Hockey:
        1. Harmanpreet Singh
        2. Rani Rampal

        Men:
        - Virat Kohli
        - Joe Root
        - Bumrah
        - Shubman Gill
        - Harmanpreet Singh

        Women:
        - Harmanpreet Kaur
        - Rani Rampal

        20s:
        • Shubman Gill
        30s:
        • JASPRIT BUMRAH - 32
        • Virat Kohli
        • Joe Root
        • Harmanpreet
        Indian:
        1) Virat Kohli
        2) Jasprit Bumrah
        3) Shubman Gill
        4) Rani Rampal
    """.trimIndent()
    private val blocks = listOf(Block.Text(note))
    private fun ListFilter.Filter.of(any: Boolean, vararg t: String) = Choice(categories.filter { it.name in t }.map { it.key }.toSet(), any)
    private fun ListFilter.Filter.find(vararg t: String) = names(of(false, *t)).map { it.second }

    @Test fun titlesAreCategories() =
        assertEquals(listOf("Cricket", "Hockey", "Men", "Women", "20s", "30s", "Indian"), ListFilter.of("", blocks).own.map { it.name })

    @Test fun namesInAllTickedLists() {
        val f = ListFilter.of("", blocks)
        assertEquals(listOf("Virat Kohli", "Jasprit Bumrah"), f.find("Cricket", "30s", "Men", "Indian"))
        assertEquals(listOf("Virat Kohli", "Joe Root", "Jasprit Bumrah"), f.find("Cricket", "30s", "Men"))
        assertEquals(listOf("Rani Rampal"), f.find("Hockey", "Women"))
        assertEquals(emptyList<String>(), f.find("20s", "30s"))
        assertEquals(emptyList<String>(), f.find())
        assertEquals(2, f.names(f.of(true, "Women")).size)
        assertEquals(4, f.names(f.of(true, "Women", "Hockey", "20s")).size)
    }

    @Test fun shortNamesOnlyWhenThereIsNoDoubt() {
        val f = ListFilter.of("", blocks)
        assertTrue("Jasprit Bumrah" in f.find("Men")) // written "Bumrah" there
        assertEquals(emptyList<String>(), f.find("30s", "Hockey")) // "Harmanpreet" could be two people
    }

    @Test fun everyPlaceIsMarkedWithoutTheRemark() {
        val f = ListFilter.of("", blocks)
        val c = f.of(false, "Cricket", "30s", "Men", "Indian")
        val marked = f.hits(c).map { note.substring(it.range.first, it.range.last + 1) }
        assertEquals(listOf("Virat Kohli", "Jasprit Bumrah", "Virat Kohli", "Bumrah", "JASPRIT BUMRAH", "Virat Kohli", "Virat Kohli", "Jasprit Bumrah"), marked)
        // The arrows stop once per name, at its first place; those are marked places too.
        assertEquals(listOf("Virat Kohli", "Jasprit Bumrah"), f.stops(c).map { note.substring(it.range.first, it.range.last + 1) })
        assertTrue(f.hits(c).containsAll(f.stops(c)))
        for (any in listOf(true, false)) for (a in f.categories) for (b in f.categories) Choice(setOf(a.key, b.key), any).let { x ->
            assertEquals(f.names(x).size, f.stops(x).size)
            assertEquals(f.stops(x).sortedBy { it.range.first }, f.stops(x))
        }
        val bumrah = f.names(c).last().first
        assertEquals(4, f.hits(c, bumrah).size)
    }

    @Test fun countsSayWhatIsLeft() {
        val f = ListFilter.of("", blocks)
        val c = f.of(false, "Cricket", "30s")
        fun n(name: String) = f.count(f.categories.first { it.name == name }, c)
        assertEquals(listOf(3, 3, 0, 0, 2), listOf("Men", "30s", "Women", "20s", "Indian").map(::n))
        assertEquals("Cricket + 30s", f.label(c)); assertEquals("Cricket or 30s", f.label(c.copy(any = true)))
    }

    @Test fun excludedListsTakeNamesAway() {
        val f = ListFilter.of("", blocks)
        fun key(name: String) = f.categories.first { it.name == name }.key
        fun Choice.not(vararg t: String) = copy(excluded = t.map(::key).toSet())
        fun find(c: Choice) = f.names(c).map { it.second }
        val men30 = f.of(false, "Men", "30s")
        // Men in their 30s, but no Indians. "Bumrah" and "JASPRIT BUMRAH - 32" are the Indian list's Jasprit Bumrah.
        assertEquals(listOf("Virat Kohli", "Joe Root", "Jasprit Bumrah"), find(men30))
        assertEquals(listOf("Joe Root"), find(men30.not("Indian")))
        assertEquals("Men + 30s, not Indian", f.label(men30.not("Indian")))
        // Marks, arrows and the picker use the same names.
        assertEquals(1, f.stops(men30.not("Indian")).size); assertEquals(3, f.hits(men30.not("Indian")).size)
        // Match any, several excluded, only excluded, nothing left.
        assertEquals(listOf("Harmanpreet Kaur", "Harmanpreet Singh"), find(f.of(true, "Women", "Hockey").not("Indian")))
        assertEquals("Hockey or Women, not Men or Indian", f.label(f.of(true, "Women", "Hockey").not("Men", "Indian"))) // in the note's order
        assertEquals(listOf("Harmanpreet Kaur"), find(f.of(true, "Women", "Hockey").not("Indian", "Men")))
        assertTrue("Joe Root" in find(Choice().not("Indian")) && "Virat Kohli" !in find(Choice().not("Indian")))
        assertEquals("Not Indian", f.label(Choice().not("Indian")))
        assertEquals(emptyList<String>(), find(men30.not("Cricket")))
        // A list that is gone: an excluded one counts for nothing, a ticked one never becomes "all names".
        assertEquals(find(men30), find(men30.copy(excluded = setOf("gone"))))
        assertEquals(emptyList<String>(), find(Choice(setOf("gone")).not("Indian")))
    }

    @Test fun excludeOffersOnlyListsThatMatter() {
        val f = ListFilter.of("", blocks)
        fun offered(c: Choice) = f.excludable(c).map { it.first.name to it.second }
        val men30 = f.of(false, "Men", "30s")
        assertEquals(emptyList<Pair<String, Int>>(), offered(Choice()))
        assertEquals(listOf("Cricket" to 3, "Indian" to 2), offered(men30)) // no Women, Hockey or 20s among them
        val indian = f.categories.first { it.name == "Indian" }
        val c = men30.copy(excluded = setOf(indian.key))
        assertEquals(listOf("Cricket" to 1, "Indian" to 0), offered(c)) // the excluded one stays, to let it back in
        // The numbers at the other lists count what is left.
        assertEquals(1, f.count(f.categories.first { it.name == "Cricket" }, c)); assertEquals(0, f.count(indian, c))
        assertEquals(2, f.count(f.categories.first { it.name == "Cricket" }, c.copy(any = true))) // Joe Root, Harmanpreet Kaur
        for (x in f.categories) for (y in f.categories) if (x != y) Choice(setOf(x.key)).let { one ->
            val n = f.excludable(one).firstOrNull { it.first == y }?.second ?: 0
            assertEquals(f.matches(one).size - n, f.matches(one.copy(excluded = setOf(y.key))).size)
        }
    }

    @Test fun listsOfOtherNotes() {
        val cricket = listOf(Block.Text("1. Virat Kohli\n2. Shubman Gill\n3. Jasprit Bumrah"))
        val others = ListFilter.categories("30s", listOf(Block.Check("Bumrah"), Block.Check("Virat Kohli"), Block.Check("Lionel Messi"))) +
            ListFilter.categories("Shopping", listOf(Block.Text("- milk\n- eggs"))) +
            ListFilter.categories("Two lists", listOf(Block.Text("- Virat Kohli\n____\n1. x"))) + // which list the title means isn't clear
            ListFilter.categories("More", listOf(Block.Text("Cricket:\n- Joe Root")))
        val f = ListFilter.of("Cricket", cricket, others)
        assertEquals(listOf("Cricket"), f.own.map { it.name })
        assertEquals(listOf("30s"), f.more.map { it.name })
        assertEquals(listOf("Virat Kohli", "Jasprit Bumrah"), f.find("30s")) // only names of this note
        assertEquals(listOf("Virat Kohli", "Jasprit Bumrah"), f.find("30s", "Cricket"))
        assertEquals(listOf("Women"), ListFilter.of("", listOf(Block.Text("Women\n- A B\n- C D"))).own.map { it.name })
        assertEquals(0, ListFilter.of("Plain", listOf(Block.Text("no list here"))).categories.size)
    }

    @Test fun longNotesInPartsGiveTheSameNames() {
        val long = (1..400).joinToString("\n\n") { i -> "Group $i:\n1. Player A$i\n2. Player B${i % 7}\n3. Someone Else" }
        val whole = listOf(Block.Text(long)); val parts = TextParts.split(whole).blocks
        assertTrue(parts.size > 1)
        val start = System.nanoTime()
        val a = ListFilter.of("", whole); val b = ListFilter.of("", parts)
        println("filter of ${long.length} characters twice: ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals(400, a.own.size)
        assertEquals(a.own, b.own)
        val c = a.of(false, "Group 8", "Group 1")
        assertEquals(listOf("Player B1", "Someone Else"), a.names(c).map { it.second })
        assertEquals(a.names(c), b.names(c)); assertEquals(a.hits(c).size, b.hits(c).size)
        // The faster list reading finds the same headings.
        assertEquals(400, NameLists.all(whole).mapNotNull { NameLists.heading(whole, it) }.toSet().size)
    }
}
