package io.github.yashvanth1114.vaultnotes.data

/**
 * Names written another way: other word order and spellings that sound the same ("Virat Kohli", "Koli Virat",
 * "Kholi Virat"). Works on folded words (lower case, no accents). Pure functions (unit-tested).
 */
object NameSounds {

    /** How a word sounds, roughly: "kohli", "koli" and "kholi" are all "koli". Words with digits stay as they are. */
    fun sound(word: String): String {
        if (word.any(Char::isDigit)) return word
        val s = word.replace("ph", "f").replace("ck", "k").replace("ee", "i").replace("oo", "u")
        val out = StringBuilder(s.length)
        s.forEachIndexed { i, ch ->
            val c = when (ch) { 'w' -> 'v'; 'y' -> 'i'; 'c', 'q' -> 'k'; 'z' -> 's'; else -> ch }
            if (c == 'h' && i > 0) return@forEachIndexed
            if (out.isEmpty() || out.last() != c) out.append(c)
        }
        return out.toString()
    }

    /** The same for names with the same-sounding words in any order. */
    fun key(words: List<String>): String = words.map(::sound).sorted().joinToString(" ")

    /** Where [size] words next to each other in [words] have the [key]: index of the first one, or -1. */
    fun find(key: String, size: Int, words: List<String>): Int =
        if (size == 0) -1 else (0..words.size - size).firstOrNull { key(words.subList(it, it + size)) == key } ?: -1

    /**
     * Whether [title] could be meant by [name], but only the owner can tell: a typo ("Virat Kohkli", but "Sandeep Singh"
     * is no typo of "Mandeep Singh"), an initial ("V Kohli"), or only a part of the name ("Kohli").
     */
    fun close(name: List<String>, title: List<String>): Boolean {
        if (name.isEmpty() || title.isEmpty() || title.size > name.size) return false
        val left = title.toMutableList()
        var same = 0
        fun take(test: (String) -> Boolean): Boolean = left.indexOfFirst(test).let { if (it < 0) false else { left.removeAt(it); true } }
        val rest = name.filter { w -> !take { sound(it) == sound(w) }.also { if (it) same += w.length } }
        if (left.isEmpty()) return same >= 4 // every word of the title is in the name
        if (title.size != name.size || (name.size > 1 && same < 3)) return false
        return rest.all { w -> take { t -> typo(w, t) || (name.size > 1 && (w.length == 1 || t.length == 1) && w[0] == t[0] && w[0].isLetter()) } }
    }

    private fun typo(a: String, b: String): Boolean {
        if (minOf(a.length, b.length) < 4 || a.any(Char::isDigit) || b.any(Char::isDigit)) return false
        val max = if (a.length < 8) 1 else 2
        val sa = sound(a); val sb = sound(b)
        val soundMax = if (minOf(sa.length, sb.length) < 6) 1 else 2 // "mohamed", "muhammad"
        return Search.distance(a, b, max) <= max || Search.distance(sa, sb, soundMax) <= soundMax
    }
}
