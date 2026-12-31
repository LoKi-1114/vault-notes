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
 * Results, best first: the query as a whole piece ("ABC-482", not "ABC-4823"; "driver for tomorrow") > the words
 * together but the last one longer in the note ("ABC-4823") > all words in the order typed > all words somewhere >
 * typo matches. Inside each of these, a match in the title ranks higher.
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

        /** Only the first consonant of each Korean syllable; everything else is a space (for 초성 search). */
        val initials: Folded by lazy {
            val sb = StringBuilder()
            val s = IntArray(text.length); val e = IntArray(text.length)
            for (i in text.indices) {
                val c = text[i]
                val keep = isChoseong(c) && i + 1 < text.length && text[i + 1].code in 0x1161..0x1175
                if (keep) { s[sb.length] = start[i]; e[sb.length] = end[i]; sb.append(c) }
                else if (c.code !in 0x1161..0x11FF && sb.isNotEmpty() && sb[sb.length - 1] != ' ') {
                    s[sb.length] = start[i]; e[sb.length] = end[i]; sb.append(' ')
                }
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
        /** Other spelling of a word still being typed (Korean: 불싳 on the way to 불시착 → also try 불시ᄎ). */
        val alt: Map<String, String> = emptyMap(),
        /** The query words in the order typed (repeats kept), for ranking notes that have them together. */
        val sequence: List<String> = words,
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
        val sequence = fold(rest.toString()).text.split(' ').filter { it.isNotEmpty() }
        val words = sequence.distinct()
        val last = words.lastOrNull()
        val alt = if (last != null && !raw.endsWith(" ")) koreanAlt(last)?.let { mapOf(last to it) } ?: emptyMap() else emptyMap()
        return Query(raw, words, phrases, alt, sequence)
    }

    /** Final consonant jamo → (part that stays final, part that may start the next syllable). */
    private val finalSplit: Map<Char, Pair<Char?, Char>> = run {
        val t = intArrayOf(
            0x11A8, 0, 0x1100, 0x11A9, 0, 0x1101, 0x11AA, 0x11A8, 0x1109, 0x11AB, 0, 0x1102, 0x11AC, 0x11AB, 0x110C,
            0x11AD, 0x11AB, 0x1112, 0x11AE, 0, 0x1103, 0x11AF, 0, 0x1105, 0x11B0, 0x11AF, 0x1100, 0x11B1, 0x11AF, 0x1106,
            0x11B2, 0x11AF, 0x1107, 0x11B3, 0x11AF, 0x1109, 0x11B4, 0x11AF, 0x1110, 0x11B5, 0x11AF, 0x1111,
            0x11B6, 0x11AF, 0x1112, 0x11B7, 0, 0x1106, 0x11B8, 0, 0x1107, 0x11B9, 0x11B8, 0x1109, 0x11BA, 0, 0x1109,
            0x11BB, 0, 0x110A, 0x11BC, 0, 0x110B, 0x11BD, 0, 0x110C, 0x11BE, 0, 0x110E, 0x11BF, 0, 0x110F,
            0x11C0, 0, 0x1110, 0x11C1, 0, 0x1111, 0x11C2, 0, 0x1112,
        )
        (t.indices step 3).associate { i -> t[i].toChar() to ((if (t[i + 1] == 0) null else t[i + 1].toChar()) to t[i + 2].toChar()) }
    }

    private fun koreanAlt(w: String): String? {
        val (keep, lead) = finalSplit[w.lastOrNull() ?: return null] ?: return null
        return w.dropLast(1) + (keep?.toString() ?: "") + lead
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

    /**
     * One letter, folded. NFKD makes full-width ＡＢＣ/１２３ plain, half-width ｶﾅ full, splits Korean syllables
     * into jamo (so "한구", typed on the way to "한국", already matches) and turns ㄱ-style jamo into the same
     * jamo. Katakana becomes hiragana, so カワイイ and かわいい find each other.
     */
    private fun foldLetter(cp: Int): String {
        val lower = String(Character.toChars(cp)).lowercase(Locale.ROOT)
        if (lower.length == 1) special[lower[0]]?.let { return it }
        val strip = stripsMarks(cp)
        val sb = StringBuilder(4)
        for (c in Normalizer.normalize(lower, Normalizer.Form.NFKD)) {
            val t = Character.getType(c)
            val mark = t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() ||
                t == Character.ENCLOSING_MARK.toInt()
            when {
                mark && strip -> Unit
                mark || Character.isLetterOrDigit(c) -> sb.append(if (c.code in 0x30A1..0x30F6) (c.code - 0x60).toChar() else c)
            }
        }
        return if (sb.isEmpty()) lower else sb.toString().lowercase(Locale.ROOT)
    }

    /** Leading consonant of a Korean syllable (ᄀ..ᄒ). */
    private fun isChoseong(c: Char) = c.code in 0x1100..0x1112

    /** A query word of only Korean initial consonants, like "ㅎㄱ" for 한국 (초성 search). */
    private fun choseongOnly(w: String) = w.length >= 2 && w.all(::isChoseong)

    /**
     * Scripts written without spaces or where one character is a whole syllable/word (Thai, Lao, Khmer, Myanmar,
     * Korean, Chinese, Japanese): no typo guessing there, one wrong character is a different word.
     */
    private fun allowsTypos(w: String) = w.none { ch ->
        val c = ch.code
        c in 0x0E00..0x0EFF || c in 0x1000..0x109F || c in 0x1100..0x11FF || c in 0x1780..0x17FF ||
            c in 0x2E80..0xA4CF || c in 0xA960..0xA97F || c in 0xAC00..0xD7FF || c in 0xD800..0xDFFF ||
            c in 0xF900..0xFAFF || c in 0xFF00..0xFFEF
    }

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
                cp == 0x309B || cp == 0x309C -> put((cp - 2).toChar(), a, b) // spacing (han)dakuten → combining
                Character.isLetterOrDigit(cp) || type == Character.COMBINING_SPACING_MARK.toInt() -> {
                    lastBase = cp
                    for (ch in foldLetter(cp)) put(ch, a, b)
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
            val a = q.alt[w]
            if (a != null && (exact(t, a) || exact(b, a))) continue
            if (typo(t, w) || typo(b, w)) level = Level.TYPO else return Level.NONE
        }
        return level
    }

    /**
     * Ranking value: higher first. 0 = no match, 2 = typo match, 4..11 = exact: 10-11 the query as a whole piece,
     * 8-9 the words together as typed but the last one only the start of a longer word, 6-7 all words in the typed
     * order, 4-5 all words somewhere; the odd value = in the title.
     */
    fun rank(q: Query, h: Haystack): Int = when (level(q, h)) {
        Level.NONE -> 0
        Level.TYPO -> 2
        Level.EXACT -> {
            if (q.literal || q.sequence.isEmpty()) 4
            else {
                val inTitle = tier(q, h.foldedTitle)
                val tier = maxOf(inTitle, tier(q, h.foldedBody), 2)
                tier * 2 + if (inTitle >= tier) 1 else 0
            }
        }
    }

    /**
     * How closely [f] alone holds the query words: 5 = the query as a whole piece (whole words, together, in order;
     * spaces and punctuation between them don't matter), 4 = together as typed (starting at a word start), 3 = in
     * the typed order, 2 = all of them somewhere, 0 = not all of them.
     */
    internal fun tier(q: Query, f: Folded): Int {
        val seq = q.sequence
        val last = seq.last()
        fun has(w: String) = exact(f, w) || q.alt[w]?.let { exact(f, it) } == true
        if (!seq.all(::has)) return 0
        val lastAlt = q.alt[last]
        val joined = seq.joinToString(" ")
        val joinedAlt = lastAlt?.let { (seq.dropLast(1) + it).joinToString(" ") }
        if (wholePiece(f.text, joined) != null || (joinedAlt != null && wholePiece(f.text, joinedAlt) != null)) return 5
        fun together(p: String) = atWordStart(f.text, p) || (seq.size > 1 && atWordStart(f.compact.text, p.replace(" ", ""), anywhere = true))
        if (together(joined) || (joinedAlt != null && together(joinedAlt))) return 4
        if (seq.size > 1 && (inOrder(f.text, seq) || (lastAlt != null && inOrder(f.text, seq.dropLast(1) + lastAlt)))) return 3
        return 2
    }

    /**
     * Where [p] (folded query words, space-separated) sits in folded [text] as whole words: starting at a word start,
     * ending at a word end, with or without spaces between its letters ("abc 482" finds "abc 482" and "abc482",
     * not "abc 4823" or "xabc 482"). Folded range [first, last], or null.
     */
    internal fun wholePiece(text: String, p: String): IntRange? {
        val m = wholeRegex(p)?.matcher(text) ?: return null
        return if (m.find()) m.start() until m.end() else null
    }

    /** The patterns of the last searches: one search uses the same few for every note. */
    private val patterns = object : LinkedHashMap<String, java.util.regex.Pattern>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, java.util.regex.Pattern>?) = size > 64
    }

    private fun wholeRegex(p: String): java.util.regex.Pattern? {
        synchronized(patterns) { patterns[p] }?.let { return it }
        val letters = p.replace(" ", "")
        if (letters.isEmpty()) return null
        val body = letters.map { Regex.escape(it.toString()) }.joinToString(" ?")
        return java.util.regex.Pattern.compile("(?<![^ ])$body(?![^ ])").also { synchronized(patterns) { patterns[p] = it } }
    }

    /** How close one hit is to the query; higher is closer. */
    const val HIT_WHOLE = 4   // the query as a whole piece ("you are my glory")
    const val HIT_TOGETHER = 3 // the words together, the last one longer or spaces ignored ("you are my glorys")
    const val HIT_WORD = 2    // one query word as a whole word ("my")
    const val HIT_PART = 1    // a query word inside a longer word ("Mydramalist") or a typo

    /**
     * Every hit of [q] in [text] (original indexes) with how close it is (HIT_*): the query as typed counts as ONE
     * hit, and the single words inside it are not counted again. Sorted best first, then in reading order.
     */
    fun rankedHits(q: Query, text: String, folded: Folded? = null): List<Pair<IntRange, Int>> {
        if (q.isEmpty || text.isEmpty()) return emptyList()
        val found = ArrayList<Pair<IntRange, Int>>()
        // Hits kept so far, by start (they never overlap): a long note can have thousands of hits, so check the
        // one neighbour that could overlap instead of every hit.
        val taken = java.util.TreeMap<Int, Int>()
        fun free(r: IntRange): Boolean {
            val near = taken.floorEntry(r.last) ?: return true
            return near.value < r.first
        }
        fun add(r: IntRange, hit: Int) {
            found += r to hit
            if (!r.isEmpty()) taken[r.first] = r.last
        }
        val f by lazy { folded ?: fold(text) }
        if (!q.literal && q.sequence.isNotEmpty()) {
            val seq = q.sequence
            val tries = listOfNotNull(seq, q.alt[seq.last()]?.let { seq.dropLast(1) + it }).map { it.joinToString(" ") }
            for (p in tries) {
                if (!f.compact.text.contains(p.replace(" ", ""))) continue
                // Not Regex.findAll: that copies the whole text again for every hit.
                val m = wholeRegex(p)?.matcher(f.text) ?: continue
                while (m.find()) {
                    val r = f.original(m.start(), m.end())
                    if (free(r)) add(r, HIT_WHOLE)
                }
            }
            for (p in tries) {
                var i = f.text.indexOf(p)
                while (i >= 0) {
                    val r = f.original(i, i + p.length)
                    if (free(r)) add(r, HIT_TOGETHER)
                    i = f.text.indexOf(p, i + p.length)
                }
                if (seq.size > 1) {
                    val c = p.replace(" ", "")
                    var j = f.compact.text.indexOf(c)
                    while (j >= 0) {
                        val r = f.compact.original(j, j + c.length)
                        if (free(r)) add(r, HIT_TOGETHER)
                        j = f.compact.text.indexOf(c, j + c.length)
                    }
                }
            }
        }
        for (r in highlights(q, text, if (q.literal) null else f)) if (free(r)) add(r, if (wholeWord(text, r)) HIT_WORD else HIT_PART)
        return found.sortedWith(compareByDescending<Pair<IntRange, Int>> { it.second }.thenBy { it.first.first })
    }

    private fun wholeWord(text: String, r: IntRange): Boolean {
        fun letter(i: Int) = i in text.indices && Character.isLetterOrDigit(text[i])
        return !letter(r.first - 1) && !letter(r.last + 1)
    }

    /** [p] found in [text] starting at the start of a word (or anywhere, when [anywhere]). */
    private fun atWordStart(text: String, p: String, anywhere: Boolean = false): Boolean {
        if (p.isEmpty()) return false
        var i = text.indexOf(p)
        while (i >= 0) {
            if (anywhere || i == 0 || text[i - 1] == ' ') return true
            i = text.indexOf(p, i + 1)
        }
        return false
    }

    /** Every word of [seq] found in [text], each after the one before it. */
    private fun inOrder(text: String, seq: List<String>): Boolean {
        var from = 0
        for (w in seq) {
            val i = text.indexOf(w, from)
            if (i < 0) return false
            from = i + w.length
        }
        return true
    }

    /**
     * Where the query as typed sits in [text] (original indexes): the words together, else null. Used to jump to the
     * best place in a note opened from the search results.
     */
    fun together(q: Query, text: String, wholeOnly: Boolean = false): IntRange? {
        if (q.literal || q.sequence.isEmpty() || text.isEmpty()) return null
        val f = fold(text)
        val seq = q.sequence
        val tries = listOfNotNull(seq, q.alt[seq.last()]?.let { seq.dropLast(1) + it })
        for (s in tries) wholePiece(f.text, s.joinToString(" "))?.let { return f.original(it.first, it.last + 1) }
        if (wholeOnly) return null
        for (s in tries) {
            val p = s.joinToString(" ")
            var i = f.text.indexOf(p)
            var fallback = -1
            while (i >= 0) {
                if (i == 0 || f.text[i - 1] == ' ') return f.original(i, i + p.length)
                if (fallback < 0) fallback = i
                i = f.text.indexOf(p, i + 1)
            }
            if (fallback >= 0) return f.original(fallback, fallback + p.length)
            if (s.size > 1) {
                val c = p.replace(" ", "")
                val j = f.compact.text.indexOf(c)
                if (j >= 0) return f.compact.original(j, j + c.length)
            }
        }
        return null
    }

    private fun containsPhrase(f: Folded, p: String) = f.text.contains(p) || f.compact.text.contains(p.replace(" ", ""))

    private fun exact(f: Folded, w: String) =
        f.text.contains(w) || f.compact.text.contains(w) || (choseongOnly(w) && f.initials.text.contains(w))

    private fun allowed(len: Int) = when {
        len < 4 -> 0
        len < 8 -> 1
        else -> 2
    }

    private fun typo(f: Folded, w: String): Boolean = typoHits(f, w).isNotEmpty()

    /** Folded ranges of words that [w] is a typo of (or a typo of the start of, while still typing). */
    private fun typoHits(f: Folded, w: String): List<IntRange> {
        val max = if (allowsTypos(w)) allowed(w.length) else 0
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
    fun highlights(q: Query, text: String, folded: Folded? = null): List<IntRange> {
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
        val f = folded ?: fold(text)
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
            if (choseongOnly(w) && addAll(f.initials, w)) continue
            val a = q.alt[w]
            if (a != null && (addAll(f, a) || addAll(f.compact, a))) continue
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
    fun snippet(q: Query, text: String, before: Int = 40, length: Int = 180): Pair<String, List<IntRange>>? =
        snippetOf(rankedHits(q, text), text, before, length)

    private fun snippetOf(ranked: List<Pair<IntRange, Int>>, text: String, before: Int = 40, length: Int = 180): Pair<String, List<IntRange>>? {
        if (ranked.isEmpty()) return null
        // Around the closest match (the query as typed, if the text has it), not just the first word found.
        val top = ranked[0].first
        val hits = ranked.map { it.first }.sortedBy { it.first }
        var from = (top.first - before).coerceAtLeast(0)
        // Start at a line or word start when close by.
        val nl = text.lastIndexOf('\n', top.first - 1)
        if (nl >= from - 1 && nl >= 0) from = nl + 1
        else if (from > 0) text.indexOf(' ', from).let { if (it in from until top.first) from = it + 1 }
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

    /** What a list card shows for a search: title highlights, a piece of the body around the best hit, hit count. */
    class CardMatch(val title: List<IntRange>, val snippet: Pair<String, List<IntRange>>?, val count: Int)

    /**
     * [CardMatch] for one note, worked out away from the screen's thread. Uses the folded text kept in [h], so a long
     * note is not folded again for every card on every letter typed.
     */
    fun cardMatch(q: Query, h: Haystack, locked: Boolean): CardMatch {
        val title = h.title.trim()
        val titleMarks = highlights(q, title)
        if (locked) return CardMatch(titleMarks, null, 0)
        val body = rankedHits(q, h.body, if (q.literal) null else h.foldedBody)
        val titleHits = rankedHits(q, h.title, if (q.literal) null else h.foldedTitle).size
        return CardMatch(titleMarks, snippetOf(body, h.body), titleHits + body.size)
    }
}

/**
 * Search notes, best matches first (stable inside a rank, so the caller's order is kept). [check] runs before each note:
 * it can throw to stop a search that is out of date.
 */
fun List<Note>.searchFor(query: String, cache: SearchCache? = null, check: () -> Unit = {}): List<Note> {
    val q = Search.parse(query)
    if (q.isEmpty) return this
    return map { check(); it to Search.rank(q, cache?.get(it) ?: Search.haystack(it)) }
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
