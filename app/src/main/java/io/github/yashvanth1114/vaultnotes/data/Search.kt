package io.github.yashvanth1114.vaultnotes.data

import java.text.Normalizer
import java.util.Locale

/**
 * Forgiving note search.
 *
 * Text and query are both "folded": lower case, accents removed (Latin/Greek/Cyrillic only, so Indic vowel signs
 * stay), punctuation and brackets turned into spaces, emoji kept as words of their own. Then:
 * - every word of the query must be found, in any order ("hello world" finds "Hello(world)" and "world, hello");
 * - a word may also be found with the spaces/punctuation of the text ignored ("helloworld" finds "hello-world",
 *   "e mail" finds "email");
 * - a word of 4+ letters not found exactly may be a typo of a word in the note (1 mistake, 2 for 8+ letters);
 * - "quoted words" must appear together, in that order;
 * - a query made only of symbols (like "(" or "#") is searched for as typed.
 * Results: notes where everything was found exactly come before typo matches; matches in the title rank higher.
 */
object Search {

    /** Folded text plus, for each folded char, the original range it came from (for highlighting). */
    class Folded(val text: String, val start: IntArray, val end: IntArray) {
        /** The same text without spaces. */
        val compact: Folded by lazy {
            val sb = StringBuilder(text.length)
            val s = IntArray(text.length); val e = IntArray(text.length)
            for (i in text.indices) if (text[i] != ' ') {
                s[sb.length] = start[i]; e[sb.length] = end[i]; sb.append(text[i])
            }
            Folded(sb.toString(), s.copyOf(sb.length), e.copyOf(sb.length))
        }

        /** Words with their folded start index. */
        val words: List<Pair<Int, String>> by lazy {
            buildList {
                var i = 0
                while (i < text.length) {
                    if (text[i] == ' ') { i++; continue }
                    val j = text.indexOf(' ', i).let { if (it < 0) text.length else it }
                    add(i to text.substring(i, j)); i = j
                }
            }
        }

        /** Original range for folded chars [from, to). */
        fun original(from: Int, to: Int): IntRange = start[from] until end[to - 1]
    }

    class Query internal constructor(
        val raw: String,
        val words: List<String>,
        val phrases: List<String>,
    ) {
        val isEmpty get() = words.isEmpty() && phrases.isEmpty() && raw.isEmpty()

        /** Nothing searchable left after folding: search the typed symbols literally. */
        val literal get() = words.isEmpty() && phrases.isEmpty()
    }

    enum class Level { NONE, TYPO, EXACT }

    fun parse(query: String): Query {
        val raw = query.trim()
        val phrases = ArrayList<String>()
        val rest = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '"' || c == '“' || c == '”') {
                val close = raw.indexOfAny(charArrayOf('"', '“', '”'), i + 1)
                if (close > i) {
                    val p = fold(raw.substring(i + 1, close)).text
                    if (p.isNotEmpty()) phrases += p
                    i = close + 1; rest.append(' '); continue
                }
            }
            rest.append(c); i++
        }
        val words = fold(rest.toString()).text.split(' ').filter { it.isNotEmpty() }.distinct()
        return Query(raw, words, phrases)
    }

    // ------------------------------------------------------------------ folding

    private fun isIgnorable(cp: Int) =
        cp == 0x200B || cp == 0x200C || cp == 0x200D || cp == 0xFEFF || cp == 0xFE0E || cp == 0xFE0F ||
            cp == 0x00AD || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F

    private fun isEmojiLike(cp: Int): Boolean {
        val t = Character.getType(cp)
        return t == Character.OTHER_SYMBOL.toInt() || cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF
    }

    /** Scripts whose accents are dropped (é → e). Others keep their combining marks (Hindi, Tamil, ...). */
    private fun stripsMarks(base: Int) = base < 0x0530 || base in 0x1E00..0x1FFF

    private val special = mapOf(
        'ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th",
        'ı' to "i", 'ŀ' to "l", '‐' to " ",
    )

    fun fold(s: String): Folded {
        val out = StringBuilder(s.length)
        val st = IntArray(s.length * 3 + 2); val en = IntArray(s.length * 3 + 2)
        var lastBase = 'a'.code
        fun put(c: Char, a: Int, b: Int) {
            if (c == ' ' && (out.isEmpty() || out[out.length - 1] == ' ')) return
            st[out.length] = a; en[out.length] = b; out.append(c)
        }
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            val n = Character.charCount(cp)
            val a = i; val b = i + n
            i += n
            if (isIgnorable(cp)) continue
            val type = Character.getType(cp)
            when {
                type == Character.NON_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt() -> {
                    if (!stripsMarks(lastBase)) for (ch in Character.toChars(cp)) put(ch, a, b)
                }
                Character.isLetterOrDigit(cp) || type == Character.COMBINING_SPACING_MARK.toInt() -> {
                    lastBase = cp
                    val lower = String(Character.toChars(cp)).lowercase(Locale.ROOT)
                    val mapped = if (lower.length == 1) special[lower[0]] else null
                    val text = mapped ?: if (stripsMarks(cp)) {
                        Normalizer.normalize(lower, Normalizer.Form.NFD).filter {
                            Character.getType(it) != Character.NON_SPACING_MARK.toInt()
                        }
                    } else lower
                    for (ch in text) put(ch, a, b)
                }
                isEmojiLike(cp) -> {
                    lastBase = cp
                    put(' ', a, a)
                    for (ch in Character.toChars(cp)) put(ch, a, b)
                    put(' ', b, b)
                }
                else -> put(' ', a, b)
            }
        }
        var len = out.length
        if (len > 0 && out[len - 1] == ' ') len--
        return Folded(out.substring(0, len), st.copyOf(len), en.copyOf(len))
    }

    // ------------------------------------------------------------------ matching

    /** A note's searchable text: title and body kept apart so title hits can rank higher. */
    class Haystack(val title: String, val body: String) {
        val foldedTitle by lazy { fold(title) }
        val foldedBody by lazy { fold(body) }
    }

    fun haystack(note: Note) = Haystack(note.title, note.plainText)

    /** How well [h] matches [q]. */
    fun level(q: Query, h: Haystack): Level {
        if (q.isEmpty) return Level.EXACT
        if (q.literal) {
            return if (h.title.contains(q.raw, true) || h.body.contains(q.raw, true)) Level.EXACT else Level.NONE
        }
        val t = h.foldedTitle; val b = h.foldedBody
        for (p in q.phrases) if (!containsPhrase(t, p) && !containsPhrase(b, p)) return Level.NONE
        var level = Level.EXACT
        for (w in q.words) {
            if (exact(t, w) || exact(b, w)) continue
            if (typo(t, w) || typo(b, w)) level = Level.TYPO else return Level.NONE
        }
        return level
    }

    /** Ranking value: higher first. 0 = no match. */
    fun rank(q: Query, h: Haystack): Int = when (level(q, h)) {
        Level.NONE -> 0
        Level.TYPO -> 1
        Level.EXACT -> if (!q.literal && q.words.isNotEmpty() && q.words.all { exact(h.foldedTitle, it) }) 3 else 2
    }

    private fun containsPhrase(f: Folded, p: String) = f.text.contains(p) || f.compact.text.contains(p.replace(" ", ""))

    private fun exact(f: Folded, w: String) = f.text.contains(w) || f.compact.text.contains(w)

    private fun allowed(len: Int) = when {
        len < 4 -> 0
        len < 8 -> 1
        else -> 2
    }

    private fun typo(f: Folded, w: String): Boolean = typoHits(f, w).isNotEmpty()

    /** Folded ranges of words that [w] is a typo of (or a typo of the start of, while still typing). */
    private fun typoHits(f: Folded, w: String): List<IntRange> {
        val max = allowed(w.length)
        if (max == 0) return emptyList()
        val hits = ArrayList<IntRange>()
        for ((at, word) in f.words) {
            if (kotlin.math.abs(word.length - w.length) > max && word.length < w.length) continue
            val whole = word.length - w.length <= max && distance(w, word, max) <= max
            val prefix = !whole && word.length > w.length &&
                (w.length - 1..w.length + 1).any { l -> l in 1..word.length && distance(w, word.substring(0, l), max) <= max }
            if (whole) hits += at until at + word.length
            else if (prefix) hits += at until at + w.length.coerceAtMost(word.length)
        }
        return hits
    }

    /** Optimal string alignment distance (Damerau-Levenshtein with adjacent swaps), stopping early above [max]. */
    fun distance(a: String, b: String, max: Int = Int.MAX_VALUE): Int {
        if (kotlin.math.abs(a.length - b.length) > max) return max + 1
        var prev2 = IntArray(b.length + 1)
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, prev2[j - 2] + 1)
                cur[j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > max) return max + 1
            val t = prev2; prev2 = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    // ------------------------------------------------------------------ highlighting

    /** Ranges of [text] (original indexes) to highlight for [q]; sorted, not overlapping. */
    fun highlights(q: Query, text: String): List<IntRange> {
        if (q.isEmpty || text.isEmpty()) return emptyList()
        val found = ArrayList<IntRange>()
        if (q.literal) {
            var i = text.indexOf(q.raw, ignoreCase = true)
            while (i >= 0 && q.raw.isNotEmpty()) {
                found += i until i + q.raw.length
                i = text.indexOf(q.raw, i + q.raw.length, ignoreCase = true)
            }
            return merge(found)
        }
        val f = fold(text)
        fun addAll(src: Folded, needle: String): Boolean {
            if (needle.isEmpty()) return false
            var any = false
            var i = src.text.indexOf(needle)
            while (i >= 0) {
                found += src.original(i, i + needle.length); any = true
                i = src.text.indexOf(needle, i + needle.length)
            }
            return any
        }
        for (p in q.phrases) if (!addAll(f, p)) addAll(f.compact, p.replace(" ", ""))
        for (w in q.words) {
            if (addAll(f, w)) continue
            if (addAll(f.compact, w)) continue
            for (r in typoHits(f, w)) found += f.original(r.first, r.last + 1)
        }
        return merge(found)
    }

    private fun merge(list: List<IntRange>): List<IntRange> {
        if (list.isEmpty()) return list
        val sorted = list.filter { !it.isEmpty() }.sortedBy { it.first }
        val out = ArrayList<IntRange>()
        for (r in sorted) {
            val last = out.lastOrNull()
            if (last != null && r.first <= last.last + 1) out[out.size - 1] = last.first..maxOf(last.last, r.last)
            else out += r
        }
        return out
    }

    /**
     * A short piece of [text] around the first highlight, for a list card: returns the piece and its highlights
     * (relative to the piece), or null if nothing in [text] matches.
     */
    fun snippet(q: Query, text: String, before: Int = 40, length: Int = 180): Pair<String, List<IntRange>>? {
        val hits = highlights(q, text)
        if (hits.isEmpty()) return null
        var from = (hits[0].first - before).coerceAtLeast(0)
        // Start at a line or word start when close by.
        val nl = text.lastIndexOf('\n', hits[0].first - 1)
        if (nl >= from - 1 && nl >= 0) from = nl + 1
        else if (from > 0) text.indexOf(' ', from).let { if (it in from until hits[0].first) from = it + 1 }
        val to = (from + length).coerceAtMost(text.length)
        val prefix = if (from > 0) "… " else ""
        val piece = prefix + text.substring(from, to).trimEnd() + if (to < text.length) " …" else ""
        val shift = prefix.length - from
        val rel = hits.mapNotNull { r ->
            val a = maxOf(r.first, from); val b = minOf(r.last, to - 1)
            if (a > b) null else (a + shift)..(b + shift)
        }
        return piece to rel
    }
}

/** Search notes, best matches first (stable inside a rank, so the caller's order is kept). */
fun List<Note>.searchFor(query: String, cache: SearchCache? = null): List<Note> {
    val q = Search.parse(query)
    if (q.isEmpty) return this
    return map { it to Search.rank(q, cache?.get(it) ?: Search.haystack(it)) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
}

/** Keeps folded text of notes between keystrokes. Key = id + last edit time, so edits refresh it. */
class SearchCache(private val max: Int = 3000) {
    private val map = object : LinkedHashMap<Long, Pair<Long, Search.Haystack>>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Pair<Long, Search.Haystack>>?) = size > max
    }

    @Synchronized
    fun get(note: Note): Search.Haystack {
        val stamp = note.updated * 31 + note.title.hashCode() + if (note.locked) 1 else 0
        map[note.id]?.let { if (it.first == stamp) return it.second }
        return Search.haystack(note).also { map[note.id] = stamp to it }
    }

    @Synchronized
    fun clear() = map.clear()
}
