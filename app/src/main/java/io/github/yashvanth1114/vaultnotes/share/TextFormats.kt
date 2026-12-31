package io.github.yashvanth1114.vaultnotes.share

import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style
import java.util.Base64

/** Text forms of a note (pure Kotlin, unit-tested). */
object TextFormats {

    /**
     * What leaves the app: a random picker with its own entries becomes a line of text, one that uses the note's list is
     * left out (the list is there). Links to other notes stay plain text.
     */
    fun forSharing(note: Note): Note =
        if (note.blocks.none { it is Block.Wheel }) note
        else note.copy(blocks = note.blocks.mapNotNull { b ->
            if (b !is Block.Wheel) b
            else b.items?.takeIf { it.isNotEmpty() }?.let { Block.Text("Random picker: " + it.joinToString(", ")) }
        })

    /** The text cut where styles change: (piece, styles of that piece). */
    fun segments(text: String, all: List<Span>): List<Pair<String, Set<Style>>> {
        val spans = all.filter { it.style != Style.LINK }
        val cuts = (spans.flatMap { listOf(it.start, it.end) } + 0 + text.length)
            .filter { it in 0..text.length }.toSortedSet().toList()
        return cuts.zipWithNext().filter { (a, b) -> b > a }.map { (a, b) ->
            text.substring(a, b) to spans.filter { it.start <= a && it.end >= b }.map { it.style }.toSet()
        }
    }

    fun plain(note: Note): String = styled(note).first

    /** The whole note as one text with its styles and links (for "Copy all text"). */
    fun styled(note: Note): Pair<String, List<Span>> {
        val spans = ArrayList<Span>()
        val text = buildString {
            if (note.title.isNotBlank()) append(note.title.trim()).append("\n\n")
            forSharing(note).blocks.forEachIndexed { i, b ->
                if (i > 0) append('\n')
                when (b) {
                    is Block.Text -> { spans += SpanOps.shift(b.spans, length); append(b.text) }
                    is Block.Check -> { append(if (b.done) "☑ " else "☐ "); spans += SpanOps.shift(b.links, length); append(b.text) }
                    is Block.Image -> append(if (b.sketch != null) "[Drawing]" else "[Picture]")
                    is Block.Wheel -> Unit
                }
            }
        }.trimEnd()
        return text to SpanOps.clean(spans, text.length)
    }

    fun markdown(note: Note): String = buildString {
        if (note.title.isNotBlank()) append("# ").append(note.title.trim()).append("\n\n")
        forSharing(note).blocks.forEachIndexed { i, b ->
            if (i > 0) append('\n')
            when (b) {
                // Markdown joins single line breaks; two trailing spaces keep them.
                is Block.Text -> append(markdownText(b).split('\n').joinToString("  \n"))
                is Block.Check -> append(if (b.done) "- [x] " else "- [ ] ").append(b.text)
                is Block.Image -> append(if (b.sketch != null) "*[Drawing]*" else "*[Picture]*")
                is Block.Wheel -> Unit
            }
        }
    }.trimEnd() + "\n"

    private fun markdownText(b: Block.Text): String = segments(b.text, b.spans).joinToString("") { (piece, styles) ->
        // Markers go around each line's words; spaces stay outside (Markdown ignores "** x**").
        piece.split('\n').joinToString("\n") { line ->
            val core = line.trim()
            if (core.isEmpty()) return@joinToString line
            var open = ""
            if (Style.BOLD in styles || Style.BIG in styles) open += "**"
            if (Style.ITALIC in styles) open += "*"
            if (Style.STRIKE in styles) open += "~~"
            val lead = line.substring(0, line.indexOf(core))
            lead + open + core + open.reversed() + line.substring(lead.length + core.length)
        }
    }

    /** [image] gives a picture's bytes (JPEG/PNG) to embed, or null to leave it out. */
    fun html(note: Note, background: String, image: (Block.Image) -> ByteArray? = { null }): String = buildString {
        val title = esc(note.title.ifBlank { "Note" })
        append("<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        append("<title>").append(title).append("</title><style>")
        append("body{font-family:system-ui,-apple-system,Roboto,sans-serif;background:").append(background)
        append(";color:#1c1b1f;max-width:720px;margin:0 auto;padding:32px 20px;line-height:1.55}")
        append("h1{font-size:1.6em;margin:0 0 .8em}p{margin:0;white-space:pre-wrap}")
        append("ul{list-style:none;padding:0;margin:.2em 0}li{margin:.25em 0}")
        append("li.done span{text-decoration:line-through;opacity:.6}input{margin-right:.6em}")
        append("img{max-width:100%;border-radius:12px;margin:.5em 0;display:block}")
        append("mark{background:#ffe866}.big{font-size:1.35em;font-weight:600}")
        append("</style></head><body>\n")
        if (note.title.isNotBlank()) append("<h1>").append(esc(note.title.trim())).append("</h1>\n")
        var inList = false
        for (b in forSharing(note).blocks) {
            if (b is Block.Check) {
                if (!inList) { append("<ul>\n"); inList = true }
                append(if (b.done) "<li class=\"done\">" else "<li>")
                append("<input type=\"checkbox\" disabled").append(if (b.done) " checked" else "").append(">")
                append("<span>").append(esc(b.text)).append("</span></li>\n")
                continue
            }
            if (inList) { append("</ul>\n"); inList = false }
            when (b) {
                is Block.Text -> {
                    append("<p>")
                    for ((piece, styles) in segments(b.text, b.spans)) {
                        val tags = Style.entries.filter { it in styles }
                        tags.forEach { append(openTag(it)) }
                        append(esc(piece))
                        tags.reversed().forEach { append(closeTag(it)) }
                    }
                    append("</p>\n")
                }
                is Block.Image -> image(b)?.let { bytes ->
                    val mime = if (bytes.size > 3 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()) "image/png" else "image/jpeg"
                    append("<img alt=\"\" src=\"data:").append(mime).append(";base64,")
                    append(Base64.getEncoder().encodeToString(bytes)).append("\">\n")
                }
                else -> Unit
            }
        }
        if (inList) append("</ul>\n")
        append("</body></html>\n")
    }

    private fun openTag(s: Style) = when (s) {
        Style.BOLD -> "<b>"; Style.ITALIC -> "<i>"; Style.UNDERLINE -> "<u>"; Style.STRIKE -> "<s>"
        Style.HIGHLIGHT -> "<mark>"; Style.BIG -> "<span class=\"big\">"; Style.LINK -> ""
    }

    private fun closeTag(s: Style) = when (s) {
        Style.BOLD -> "</b>"; Style.ITALIC -> "</i>"; Style.UNDERLINE -> "</u>"; Style.STRIKE -> "</s>"
        Style.HIGHLIGHT -> "</mark>"; Style.BIG -> "</span>"; Style.LINK -> ""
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
