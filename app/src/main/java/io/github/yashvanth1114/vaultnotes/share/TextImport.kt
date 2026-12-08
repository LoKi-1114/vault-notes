package io.github.yashvanth1114.vaultnotes.share

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note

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
        return String(bytes, charset("windows-1252"))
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
     * items (☐ / ☑ / [ ] / [x]) become checklist items.
     */
    fun toNote(raw: String, subject: String? = null, fileName: String? = null, now: Long = System.currentTimeMillis()): Note {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n').trim('\n', ' ', '﻿')
        val lines = text.split('\n')
        var title = ""
        var body = lines
        val subj = subject?.trim().orEmpty()
        val first = lines.firstOrNull()?.trim().orEmpty()
        when {
            subj.isNotEmpty() && !first.equals(subj, ignoreCase = true) -> title = subj
            subj.isNotEmpty() -> { title = first; body = lines.drop(1) }
            lines.size > 1 && first.isNotEmpty() && first.length <= 80 && !isCheckLine(first) -> {
                title = first; body = lines.drop(1)
            }
            text.isEmpty() && fileName != null -> title = fileName
        }
        if (title.isEmpty() && fileName != null && body.size <= 1 && first.length > 80) title = fileName
        while (body.isNotEmpty() && body.first().isBlank()) body = body.drop(1)
        return Note(title = title, blocks = toBlocks(body), created = now, updated = now)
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
        val out = ArrayList<Block>()
        val text = ArrayList<String>()
        fun flush() {
            if (text.isNotEmpty()) {
                out += Block.Text(text.joinToString("\n").trimEnd('\n')); text.clear()
            }
        }
        for (l in lines) {
            val c = check(l)
            if (c != null) {
                flush(); out += Block.Check(c.second, c.first)
            } else text += l
        }
        flush()
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    /** File name without the extension, for a title. */
    fun titleFromFileName(name: String?): String? =
        name?.substringAfterLast('/')?.substringBeforeLast('.')?.replace('_', ' ')?.trim()?.ifEmpty { null }
}
