package io.github.yashvanth1114.vaultnotes.share

/**
 * Android's Html.fromHtml only understands simple tags (<b>, <i>, <u>, <s>, <big>…) and a few CSS properties.
 * Notes and office apps usually write formatting as CSS instead: `<span style="font-weight:700">`,
 * `text-decoration: underline`, `background-color: rgb(…)`, `<mark>`… [normalize] turns those into the simple
 * tags, so the formatting is not lost. Pure Kotlin (unit-tested).
 */
object HtmlStyles {

    private const val HIGHLIGHT_OPEN = "<span style=\"background-color:#FFE866\">"
    private const val HIGHLIGHT_CLOSE = "</span>"

    private val voidTags = setOf("br", "img", "hr", "meta", "link", "input", "col", "area", "base", "wbr", "source", "param", "embed")
    private val tagRe = Regex("<(/?)([a-zA-Z][a-zA-Z0-9:-]*)([^>]*)>|<!--.*?-->|<![^>]*>|<\\?[^>]*>", RegexOption.DOT_MATCHES_ALL)
    private val styleRe = Regex("""\bstyle\s*=\s*("([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)

    private class Open(val name: String, val close: String)

    fun normalize(html: String): String {
        val out = StringBuilder(html.length + 64)
        val stack = ArrayList<Open>()
        var last = 0
        for (m in tagRe.findAll(html)) {
            out.append(html, last, m.range.first)
            last = m.range.last + 1
            val name = m.groups[2]?.value?.lowercase()
            if (name == null) { out.append(m.value); continue } // comment, doctype
            val closing = m.groups[1]!!.value == "/"
            if (closing) {
                val at = stack.indexOfLast { it.name == name }
                if (at >= 0) {
                    for (k in stack.lastIndex downTo at) {
                        val o = stack.removeAt(k)
                        // close the wrappers of every element closed here (mis-nested HTML closes inner ones too)
                        if (k == at) out.append(o.close).append(m.value) else out.append(o.close)
                    }
                } else out.append(m.value)
                continue
            }
            val attrs = m.groups[3]?.value.orEmpty()
            val wrap = wrappers(name, styleRe.find(attrs)?.let { s -> s.groups[2]?.value ?: s.groups[3]?.value ?: s.groups[4]?.value }.orEmpty())
            out.append(m.value)
            val selfClosing = attrs.trimEnd().endsWith("/")
            if (name in voidTags || selfClosing) continue
            out.append(wrap.first)
            stack += Open(name, wrap.second)
        }
        out.append(html, last, html.length)
        for (k in stack.lastIndex downTo 0) out.append(stack[k].close)
        return out.toString()
    }

    /** (opening tags, closing tags) that say what [name] with CSS [style] means. */
    private fun wrappers(name: String, style: String): Pair<String, String> {
        val open = StringBuilder()
        val close = ArrayList<String>()
        fun add(tag: String, end: String) { open.append(tag); close.add(0, end) }
        if (name == "mark") add(HIGHLIGHT_OPEN, HIGHLIGHT_CLOSE)
        if (name == "strong") add("<b>", "</b>")
        if (name == "em" || name == "cite" || name == "var") add("<i>", "</i>")
        if (name == "ins") add("<u>", "</u>")
        if (name == "del" || name == "strike") add("<s>", "</s>")
        if (style.isNotBlank()) {
            val props = parseCss(style)
            props["font-weight"]?.let { if (isBold(it)) add("<b>", "</b>") }
            props["font-style"]?.let { if (it.startsWith("italic") || it.startsWith("oblique")) add("<i>", "</i>") }
            val deco = listOfNotNull(props["text-decoration"], props["text-decoration-line"]).joinToString(" ")
            if ("underline" in deco) add("<u>", "</u>")
            if ("line-through" in deco) add("<s>", "</s>")
            (props["background-color"] ?: props["background"])?.let { if (isHighlight(it)) add(HIGHLIGHT_OPEN, HIGHLIGHT_CLOSE) }
            props["font-size"]?.let { if (isBig(it)) add("<big>", "</big>") }
        }
        return open.toString() to close.joinToString("")
    }

    fun parseCss(style: String): Map<String, String> = style
        .replace("&quot;", "\"").replace("&#39;", "'")
        .split(';')
        .mapNotNull { d ->
            val i = d.indexOf(':')
            if (i <= 0) null else d.substring(0, i).trim().lowercase() to d.substring(i + 1).trim().lowercase().removeSuffix("!important").trim()
        }
        .toMap()

    fun isBold(v: String): Boolean = when {
        v.startsWith("bold") -> true // bold, bolder
        else -> v.toIntOrNull()?.let { it >= 600 } ?: false
    }

    /** Text 15% or more bigger than normal (16 px / 12 pt / 1 em). */
    fun isBig(v: String): Boolean {
        when (v) {
            "large", "x-large", "xx-large", "xxx-large", "larger" -> return true
        }
        val num = Regex("^([0-9]*\\.?[0-9]+)\\s*(px|pt|em|rem|%)?$").find(v) ?: return false
        val n = num.groupValues[1].toFloatOrNull() ?: return false
        return when (num.groupValues[2]) {
            "pt" -> n >= 13.8f
            "em", "rem" -> n >= 1.15f
            "%" -> n >= 115f
            else -> n >= 18.4f // px or no unit
        }
    }

    /** A background colour that shows: not white, not see-through, not "none". */
    fun isHighlight(v: String): Boolean {
        val token = colorToken.findAll(v).map { it.value }.firstOrNull { !it[0].isLetter() || it.startsWith("rgb") || it in named } ?: return false
        val rgba = color(token) ?: return false
        val (r, g, b, a) = rgba
        if (a < 0.16f) return false
        return !(r > 245 && g > 245 && b > 245)
    }

    private val colorToken = Regex("#[0-9a-f]{3,8}\\b|rgba?\\([^)]*\\)|[a-z]+")

    private val named = mapOf(
        "yellow" to intArrayOf(255, 255, 0), "orange" to intArrayOf(255, 165, 0), "red" to intArrayOf(255, 0, 0),
        "green" to intArrayOf(0, 128, 0), "lime" to intArrayOf(0, 255, 0), "aqua" to intArrayOf(0, 255, 255),
        "cyan" to intArrayOf(0, 255, 255), "blue" to intArrayOf(0, 0, 255), "pink" to intArrayOf(255, 192, 203),
        "magenta" to intArrayOf(255, 0, 255), "fuchsia" to intArrayOf(255, 0, 255), "gold" to intArrayOf(255, 215, 0),
        "white" to intArrayOf(255, 255, 255), "black" to intArrayOf(0, 0, 0), "gray" to intArrayOf(128, 128, 128),
        "grey" to intArrayOf(128, 128, 128), "lightyellow" to intArrayOf(255, 255, 224), "khaki" to intArrayOf(240, 230, 140),
    )

    private data class Rgba(val r: Int, val g: Int, val b: Int, val a: Float)

    private fun color(raw: String): Rgba? {
        val v = raw.trim().trimEnd(',', ';')
        named[v]?.let { return Rgba(it[0], it[1], it[2], 1f) }
        if (v.startsWith("#")) {
            val h = v.substring(1)
            fun hx(s: String) = s.toIntOrNull(16)
            return when (h.length) {
                3, 4 -> Rgba(hx("${h[0]}${h[0]}") ?: return null, hx("${h[1]}${h[1]}") ?: return null, hx("${h[2]}${h[2]}") ?: return null,
                    if (h.length == 4) (hx("${h[3]}${h[3]}") ?: 255) / 255f else 1f)
                6, 8 -> Rgba(hx(h.substring(0, 2)) ?: return null, hx(h.substring(2, 4)) ?: return null, hx(h.substring(4, 6)) ?: return null,
                    if (h.length == 8) (hx(h.substring(6, 8)) ?: 255) / 255f else 1f)
                else -> null
            }
        }
        if (v.startsWith("rgb")) {
            val inside = v.substringAfter('(', "").substringBefore(')')
            val parts = inside.split(',', ' ', '/').filter { it.isNotBlank() }
            if (parts.size < 3) return null
            fun ch(s: String) = if (s.endsWith("%")) (s.dropLast(1).toFloatOrNull()?.times(2.55f))?.toInt() else s.toFloatOrNull()?.toInt()
            val a = parts.getOrNull(3)?.let { if (it.endsWith("%")) it.dropLast(1).toFloatOrNull()?.div(100f) else it.toFloatOrNull() } ?: 1f
            return Rgba(ch(parts[0]) ?: return null, ch(parts[1]) ?: return null, ch(parts[2]) ?: return null, a)
        }
        return null
    }

    /**
     * What an HTML text carries, without any of its words: tag names and the formatting CSS, counted.
     * For the "formatting check" report.
     */
    fun summary(html: String?): String {
        if (html.isNullOrEmpty()) return "none"
        val tags = LinkedHashMap<String, Int>()
        val css = LinkedHashMap<String, Int>()
        for (m in tagRe.findAll(html)) {
            val name = m.groups[2]?.value?.lowercase() ?: continue
            if (m.groups[1]!!.value == "/") continue
            tags[name] = (tags[name] ?: 0) + 1
            val style = styleRe.find(m.groups[3]?.value.orEmpty())?.let { s -> s.groups[2]?.value ?: s.groups[3]?.value ?: s.groups[4]?.value }
            if (style != null) for ((k, v) in parseCss(style)) {
                if (k in setOf("font-weight", "font-style", "text-decoration", "text-decoration-line", "background-color", "background", "font-size", "color")) {
                    val key = "$k:$v"
                    css[key] = (css[key] ?: 0) + 1
                }
            }
        }
        fun fmt(m: Map<String, Int>) = m.entries.joinToString(", ") { if (it.value > 1) "${it.key} ×${it.value}" else it.key }
        return "${html.length} chars; tags: ${fmt(tags).ifEmpty { "none" }}; styles: ${fmt(css).ifEmpty { "none" }}"
    }
}
