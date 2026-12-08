package io.github.yashvanth1114.vaultnotes.share

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note

/** Text forms of a note (pure Kotlin, unit-tested). */
object TextFormats {

    fun plain(note: Note): String = buildString {
        if (note.title.isNotBlank()) append(note.title.trim()).append("\n\n")
        note.blocks.forEachIndexed { i, b ->
            if (i > 0) append('\n')
            when (b) {
                is Block.Text -> append(b.text)
                is Block.Check -> append(if (b.done) "☑ " else "☐ ").append(b.text)
            }
        }
    }.trimEnd()

    fun markdown(note: Note): String = buildString {
        if (note.title.isNotBlank()) append("# ").append(note.title.trim()).append("\n\n")
        note.blocks.forEachIndexed { i, b ->
            if (i > 0) append('\n')
            when (b) {
                // Markdown joins single line breaks; two trailing spaces keep them.
                is Block.Text -> append(b.text.split('\n').joinToString("  \n"))
                is Block.Check -> append(if (b.done) "- [x] " else "- [ ] ").append(b.text)
            }
        }
    }.trimEnd() + "\n"

    fun html(note: Note, background: String): String = buildString {
        val title = esc(note.title.ifBlank { "Note" })
        append("<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        append("<title>").append(title).append("</title><style>")
        append("body{font-family:system-ui,-apple-system,Roboto,sans-serif;background:").append(background)
        append(";color:#1c1b1f;max-width:720px;margin:0 auto;padding:32px 20px;line-height:1.55}")
        append("h1{font-size:1.6em;margin:0 0 .8em}p{margin:0;white-space:pre-wrap}")
        append("ul{list-style:none;padding:0;margin:.2em 0}li{margin:.25em 0}")
        append("li.done span{text-decoration:line-through;opacity:.6}input{margin-right:.6em}")
        append("</style></head><body>\n")
        if (note.title.isNotBlank()) append("<h1>").append(esc(note.title.trim())).append("</h1>\n")
        var inList = false
        for (b in note.blocks) {
            if (b is Block.Check) {
                if (!inList) { append("<ul>\n"); inList = true }
                append(if (b.done) "<li class=\"done\">" else "<li>")
                append("<input type=\"checkbox\" disabled").append(if (b.done) " checked" else "").append(">")
                append("<span>").append(esc(b.text)).append("</span></li>\n")
            } else {
                if (inList) { append("</ul>\n"); inList = false }
                append("<p>").append(esc((b as Block.Text).text)).append("</p>\n")
            }
        }
        if (inList) append("</ul>\n")
        append("</body></html>\n")
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** A file name from the title: no characters that file systems or apps reject. */
    fun fileName(note: Note): String {
        val base = note.title.ifBlank { note.plainText.lineSequence().firstOrNull { it.isNotBlank() } ?: "" }
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(60)
            .trim()
        return base.ifEmpty { "Note" }
    }
}
