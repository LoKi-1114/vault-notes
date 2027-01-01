package io.github.yashvanth1114.vaultnotes

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.ListFilter
import io.github.yashvanth1114.vaultnotes.data.NameLists
import io.github.yashvanth1114.vaultnotes.data.WheelMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Virat Kohli (Cricketer)" is Virat Kohli, for the filter and the random picker. */
class RemarkTest {
    private fun remarks(r: String) = listOf("($r)", "[$r]", "{$r}", "- $r", "-$r", "– $r", "= $r", "/ $r", "| $r").map { "Virat Kohli $it" } +
        listOf("Virat Kohli($r)", "Virat Kohli: $r", "Virat Kohli, $r", "virat-kohli ($r) (Ind)")

    @Test fun filterMatchesWhateverTheRemark() {
        val others = listOf("Virat Kohli", "Kohli (Ind)") + remarks("Batsman")
        for (a in remarks("Cricketer")) for (b in others) {
            val f = ListFilter.of("", listOf(Block.Text("Cricket:\n1. $a\n2. Joe Root\n\n30s:\n1. $b\n2. Pelé")))
            val all = f.categories.map { it.key }.toSet()
            assertEquals("$a / $b", 1, f.matches(ListFilter.Choice(all)).size)
            assertEquals("$a / $b", 2, f.hits(ListFilter.Choice(all)).size)
            assertEquals("$a / $b", listOf("Joe Root"), f.names(ListFilter.Choice(setOf("cricket"), excluded = setOf("30s"))).map { it.second })
        }
    }

    @Test fun pickerNeverTakesTheSameOneTwice() {
        fun left(all: List<String>, vararg picked: String) = WheelMath.left(all, picked.toList()) { it }
        for (a in remarks("Cricketer")) {
            assertEquals(a, listOf("Joe Root"), left(listOf(a, "Joe Root"), "Virat Kohli"))
            assertEquals(a, listOf("Joe Root"), left(listOf("Virat Kohli", "Joe Root"), a))
            assertEquals(a, listOf("Joe Root"), left(listOf(a, "Joe Root"), a))
        }
        assertEquals(listOf("Pizza (small)"), left(listOf("Pizza (small)", "Pizza (large)"), "Pizza (large)"))
    }

    @Test fun hyphensAndSlashesInNamesStay() {
        for (n in listOf("Virat-Kohli", "Emile Smith-Rowe", "AC/DC", "ABC-482", "Joe Root")) assertNull(n, NameLists.shortName(n))
    }
}
