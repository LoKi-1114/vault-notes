package io.github.yashvanth1114.vaultnotes.share

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps

/**
 * Turning shared text and .txt files (for example from the phone's own notes app) into notes,
 * keeping emoji.
 */
object TextImport {

    /**
     * Text of a file, whatever it was saved as: UTF-8 (with or without BOM), UTF-16 (BOM, or no BOM but
     * zero bytes), CESU-8 / "Java modified UTF-8" (emoji written as two 3-byte halves; some apps save files
     * like this and other apps then show those emoji as boxes), and as a last resort Windows-1252.
     */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return utf8(bytes, 3) ?: String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        utf16Guess(bytes)?.let { return it } // before UTF-8: zero bytes are valid UTF-8 but never in real text
        utf8(bytes, 0)?.let { return it }
        return legacy(bytes)
    }

    /** Older encodings, most common first among the names Android knows. */
    private val legacyCharsets: List<java.nio.charset.Charset> = listOf(
        listOf("GB18030", "GBK"),                     // Chinese (simplified)
        listOf("Big5-HKSCS", "Big5"),                 // Chinese (traditional)
        listOf("windows-31j", "Shift_JIS"),           // Japanese
        listOf("EUC-JP"),
        listOf("x-windows-949", "windows-949", "EUC-KR"), // Korean
        listOf("x-windows-874", "windows-874", "TIS-620"), // Thai
        listOf("windows-1252"),
    ).mapNotNull { names -> names.firstNotNullOfOrNull { n -> runCatching { charset(n) }.getOrNull() } }

    private val commonHanzi: Set<Char> = (
        "的一是不了人我在有他这中大来上个国到说们为子和你地出道也时年得就那要下以生会自着去之过家学对可她里后小么" +
            "心多天而能好都然没日于起还发成事只作当想看文无开手十用主行方又如前所本见经头面公同三已老从动两长知民样现" +
            "分将外但身些与高意进把法此实回二理美点月明其种声全工己话儿者向情部正名定女问力机给等几很业最间新什打便位" +
            "因重被走电四第门相次东政海口使教西再平真听世气信北少关并内加化由却代军产入先山五太水万市眼体别处总才场师" +
            "书比住员九笑性通目华报立马命张活难神数件安表原车白应路期叫死常提感金何更反合放做系计或司利受光王果亲界及" +
            "今京务制解各任至清物台象记边共风战干接它许八特觉望直服毛林题建南度统色字请交爱让认算论百吃义科怎元社术结" +
            "六功指思非流每青管夫连远资队跟带花快条院变联言权往展该领传近留红治决周保达办运武半候七必城父强步完革深区" +
            "即求品士转量空甚众技轻程告江语英基派满式李息写呢识极令黄德收脸钱党倒未持取设始版双历越史商千片容研像找友" +
            "孩站广改议形委早房音火际则首单据导影失拿网香似斯专石若兵弟谁校读志飞观争究包组造落视济喜离虽坐集编宝谈府" +
            "拉黑且随格尽讲布杀微怕母调局根曾准团段终乐切级克精哪官示冷域吗啊吧呀哦嗯买卖菜饭茶喝睡醒累忙" +
            // traditional forms of the most frequent ones
            "這個國們為說時會來對過學後麼還發開見經頭從動兩長現樣將進實話兒點種聲與裡間當於無與東親邊電車門問聽體" +
            "愛讓認說請書買賣飯貓氣錢黨關係號應題記數權產業總條萬區臺灣"
        ).toSet()

    private val commonHangul: Set<Char> = (
        "이다의는에가을를고하한지기서사로도대리자수아나그있어게정시제것일들인부보해만으주상전성우소면장신구라중여동" +
            "무조원내마요화연모공세방위회문물법국생관경거실분적때말발두러오유비작교통더진미없학간저까네께니드든라랑" +
            "려력령례록료루르른를리린릴립마만많매머며명몇모목못무문물미민바반받발밤방배번별병보본부분불비빠사산살삼" +
            "새생서선설섬성세소속손수순술스습시식신실심아안않알야약양어언얼업없었에여역연열영예오온올와요용우운울원" +
            "월위유육으은을음응의이익인일임입있자작잘장재저적전점정제조족좀종좋주준중즘지직진질집짜차참창책처천청체초" +
            "최추출충치친카커코크키타터토통트파판편평포표품프피하학한할함합항해했행향허현형호화확환활회후히드라마봤어요"
        ).toSet()

    /**
     * How much [t] looks like real text, per byte of the file (so a 1-byte-per-letter guess like Thai doesn't win
     * just by having twice as many letters as a 2-byte Chinese/Korean/Japanese reading). Wrong guesses give rare
     * characters, boxes and odd symbols.
     */
    internal fun plausibility(t: String): Int {
        var score = 0
        var prev = ' '
        for (ch in t) {
            val c = ch.code
            val p = prev
            prev = ch
            score += when {
                c in 0x0E01..0x0E5B -> thai(c, p.code)                       // 1 byte each
                ch == '\n' || ch == '\r' || ch == '\t' || c in 0x20..0x7E -> 5
                c < 0x20 || c == 0xFFFD || c in 0xE000..0xF8FF || c in 0x80..0x9F -> -50
                c in 0x3040..0x30FF -> 12                                   // kana (2 bytes)
                c in 0xAC00..0xD7A3 -> if (ch in commonHangul) 13 else 5    // Korean (2 bytes)
                c in 0x4E00..0x9FFF -> if (ch in commonHanzi) 13 else 5     // Chinese characters (2 bytes)
                c in 0x3000..0x303F || c in 0xFF01..0xFF5E -> 8             // CJK punctuation, full-width
                Character.isLetter(ch) -> 5
                else -> -5
            }
        }
        return score
    }

    /** Thai: marks must sit on a letter; digits and old or rare letters are unusual (a wrong guess is full of them). */
    private fun thai(c: Int, prev: Int): Int {
        val mark = c == 0x0E31 || c in 0x0E34..0x0E3A || c in 0x0E47..0x0E4E
        val rare = c == 0x0E2F || c == 0x0E3A || c == 0x0E45 || c in 0x0E4E..0x0E5B || c == 0x0E3F ||
            c == 0x0E03 || c == 0x0E05 || c == 0x0E24 || c == 0x0E26 || c == 0x0E0C || c == 0x0E11 || c == 0x0E2C
        return when {
            rare -> -15
            mark && prev !in 0x0E01..0x0E30 && !(prev == 0x0E31 || prev in 0x0E34..0x0E39) -> -15
            else -> 5
        }
    }

    private fun legacy(bytes: ByteArray): String {
        var best: String? = null
        var bestScore = Int.MIN_VALUE
        for (cs in legacyCharsets) {
            val text = try {
                cs.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            } catch (e: java.nio.charset.CharacterCodingException) {
                continue
            }
            val score = plausibility(text)
            if (score > bestScore) { best = text; bestScore = score }
        }
        return best ?: String(bytes, charset("windows-1252"))
    }

    /** Strict UTF-8 that also accepts surrogate halves encoded on their own (CESU-8). Null if not valid. */
    private fun utf8(b: ByteArray, from: Int): String? {
        val sb = StringBuilder(b.size)
        var i = from
        fun cont(k: Int): Int? = if (k < b.size && (b[k].toInt() and 0xC0) == 0x80) b[k].toInt() and 0x3F else null
        while (i < b.size) {
            val c = b[i].toInt() and 0xFF
            when {
                c < 0x80 -> { sb.append(c.toChar()); i++ }
                c in 0xC2..0xDF -> {
                    val c1 = cont(i + 1) ?: return null
                    sb.append(((c and 0x1F) shl 6 or c1).toChar()); i += 2
                }
                c in 0xE0..0xEF -> {
                    val c1 = cont(i + 1) ?: return null
                    val c2 = cont(i + 2) ?: return null
                    val v = (c and 0x0F) shl 12 or (c1 shl 6) or c2
                    if (v < 0x800) return null
                    sb.append(v.toChar()); i += 3
                }
                c in 0xF0..0xF4 -> {
                    val c1 = cont(i + 1) ?: return null
                    val c2 = cont(i + 2) ?: return null
                    val c3 = cont(i + 3) ?: return null
                    val v = (c and 0x07) shl 18 or (c1 shl 12) or (c2 shl 6) or c3
                    if (v !in 0x10000..0x10FFFF) return null
                    sb.appendCodePoint(v); i += 4
                }
                else -> return null
            }
        }
        // Lone surrogate halves left over are not text: give up on this reading.
        val s = sb.toString()
        for (k in s.indices) {
            val ch = s[k]
            if (Character.isHighSurrogate(ch) && (k + 1 >= s.length || !Character.isLowSurrogate(s[k + 1]))) return null
            if (Character.isLowSurrogate(ch) && (k == 0 || !Character.isHighSurrogate(s[k - 1]))) return null
        }
        return s
    }

    private fun utf16Guess(b: ByteArray): String? {
        if (b.size < 4 || b.size % 2 != 0) return null
        var evenZeros = 0; var oddZeros = 0
        for (i in b.indices) if (b[i].toInt() == 0) { if (i % 2 == 0) evenZeros++ else oddZeros++ }
        val half = b.size / 2
        return when {
            oddZeros > half / 3 && evenZeros < oddZeros / 4 -> String(b, Charsets.UTF_16LE)
            evenZeros > half / 3 && oddZeros < evenZeros / 4 -> String(b, Charsets.UTF_16BE)
            else -> null
        }
    }

    private val unchecked = listOf("- [ ] ", "* [ ] ", "[ ] ", "☐ ", "□ ", "○ ", "◯ ", "☐", "□")
    private val checked = listOf("- [x] ", "- [X] ", "* [x] ", "[x] ", "[X] ", "☑ ", "☒ ", "✅ ", "✓ ", "✔ ", "☑", "☒")

    /**
     * A note from shared text. The first line becomes the title when it is short and more text follows
     * (or [subject] is used when given and the text does not start with it). Lines that look like checklist
     * items (☐ / ☑ / [ ] / [x]) become checklist items. [spans] = bold / underline / highlight… of [raw]
     * (from styled shared text); they stay on the body text (the title and checklist items are plain).
     */
    fun toNote(
        raw: String,
        subject: String? = null,
        fileName: String? = null,
        now: Long = System.currentTimeMillis(),
        spans: List<Span> = emptyList(),
    ): Note {
        val (norm, normSpans) = normalizeNewlines(raw, spans)
        val trimChars = charArrayOf('\n', ' ', '﻿')
        val lead = norm.length - norm.trimStart(*trimChars).length
        val text = norm.trim(*trimChars)
        val tSpans = SpanOps.slice(normSpans, lead, lead + text.length)
        // lines with their start offsets in text
        val lines = ArrayList<Pair<Int, String>>()
        var at = 0
        for (l in text.split('\n')) { lines += at to l; at += l.length + 1 }
        var title = ""
        var body: List<Pair<Int, String>> = lines
        val subj = subject?.trim().orEmpty()
        val first = lines.firstOrNull()?.second?.trim().orEmpty()
        when {
            subj.isNotEmpty() && !first.equals(subj, ignoreCase = true) -> title = subj
            subj.isNotEmpty() -> { title = first; body = lines.drop(1) }
            lines.size > 1 && first.isNotEmpty() && first.length <= 80 && !isCheckLine(first) -> {
                title = first; body = lines.drop(1)
            }
            text.isEmpty() && fileName != null -> title = fileName
        }
        if (title.isEmpty() && fileName != null && body.size <= 1 && first.length > 80) title = fileName
        while (body.isNotEmpty() && body.first().second.isBlank()) body = body.drop(1)
        return Note(title = title, blocks = blocksOf(text, body, tSpans), created = now, updated = now)
    }

    /** CR LF and lone CR become LF; [spans] move with the text. */
    internal fun normalizeNewlines(raw: String, spans: List<Span>): Pair<String, List<Span>> {
        if ('\r' !in raw) return raw to spans
        val sb = StringBuilder(raw.length)
        val map = IntArray(raw.length + 1) // old offset -> new offset
        for (i in raw.indices) {
            map[i] = sb.length
            val c = raw[i]
            if (c == '\r') { if (i + 1 >= raw.length || raw[i + 1] != '\n') sb.append('\n') } else sb.append(c)
        }
        map[raw.length] = sb.length
        val out = spans.map { it.copy(start = map[it.start.coerceIn(0, raw.length)], end = map[it.end.coerceIn(0, raw.length)]) }
        return sb.toString() to SpanOps.clean(out, sb.length)
    }

    private fun isCheckLine(line: String) = check(line) != null

    /** (done, text) when [line] is a checklist item. */
    private fun check(line: String): Pair<Boolean, String>? {
        val t = line.trimStart()
        for (p in unchecked) if (t.startsWith(p)) return false to t.removePrefix(p).trim()
        for (p in checked) if (t.startsWith(p)) return true to t.removePrefix(p).trim()
        return null
    }

    fun toBlocks(lines: List<String>): List<Block> {
        val text = lines.joinToString("\n")
        val withStarts = ArrayList<Pair<Int, String>>()
        var at = 0
        for (l in lines) { withStarts += at to l; at += l.length + 1 }
        return blocksOf(text, withStarts, emptyList())
    }

    /** Blocks from [lines] (start offset in [text], line); text blocks get their part of [spans]. */
    private fun blocksOf(text: String, lines: List<Pair<Int, String>>, spans: List<Span>): List<Block> {
        val out = ArrayList<Block>()
        var from = -1
        var to = -1
        fun flush() {
            if (from >= 0) {
                val t = text.substring(from, to).trimEnd('\n')
                out += Block.Text(t, SpanOps.clean(SpanOps.slice(spans, from, from + t.length), t.length))
                from = -1
            }
        }
        for ((start, l) in lines) {
            val c = check(l)
            if (c != null) {
                flush(); out += Block.Check(c.second, c.first)
            } else {
                if (from < 0) from = start
                to = start + l.length
            }
        }
        flush()
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    /** File name without the extension, for a title. */
    fun titleFromFileName(name: String?): String? =
        name?.substringAfterLast('/')?.substringBeforeLast('.')?.replace('_', ' ')?.trim()?.ifEmpty { null }
}
