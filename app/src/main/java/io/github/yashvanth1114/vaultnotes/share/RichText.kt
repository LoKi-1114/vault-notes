package io.github.yashvanth1114.vaultnotes.share

import android.graphics.Color
import android.graphics.Typeface
import android.text.Annotation
import android.text.Html
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.text.style.URLSpan
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style

/**
 * Bold / italic / underline / strike / highlight / big text coming in from other apps (shared text, pasted
 * text) and going out on copy. Android keeps such styling as spans on a CharSequence, or as HTML.
 */
object RichText {

    private const val LINK_KEY = "vaultnotes.link"

    /** Plain text with styles. */
    data class Styled(val text: String, val spans: List<Span>)

    /** The styles Vault Notes knows in [cs] (none when it is a plain String). */
    fun spansOf(cs: CharSequence?): List<Span> {
        if (cs !is Spanned) return emptyList()
        val out = ArrayList<Span>()
        for (what in cs.getSpans(0, cs.length, Any::class.java)) {
            val s = cs.getSpanStart(what)
            val e = cs.getSpanEnd(what)
            if (s < 0 || e <= s) continue
            fun add(style: Style) { out += Span(s, e, style) }
            when (what) {
                // A name linked to a note, copied inside Vault Notes (numbers only, other apps ignore it).
                is Annotation -> if (what.key == LINK_KEY) NoteRef.decode(what.value.orEmpty())?.let { out += Span(s, e, Style.LINK, it) }
                is StyleSpan -> when (what.style) {
                    Typeface.BOLD -> add(Style.BOLD)
                    Typeface.ITALIC -> add(Style.ITALIC)
                    Typeface.BOLD_ITALIC -> { add(Style.BOLD); add(Style.ITALIC) }
                }
                // Links are underlined by the editor anyway; keyboards also mark the word being typed with
                // an underline (composing text), which must not become real formatting.
                is URLSpan -> Unit
                is UnderlineSpan -> if (what.javaClass == UnderlineSpan::class.java &&
                    cs.getSpanFlags(what) and Spanned.SPAN_COMPOSING == 0
                ) add(Style.UNDERLINE)
                is StrikethroughSpan -> add(Style.STRIKE)
                is BackgroundColorSpan -> {
                    val c = what.backgroundColor
                    val white = Color.red(c) > 245 && Color.green(c) > 245 && Color.blue(c) > 245
                    if (Color.alpha(c) > 40 && !white) add(Style.HIGHLIGHT)
                }
                is RelativeSizeSpan -> if (what.sizeChange >= 1.15f) add(Style.BIG)
                is AbsoluteSizeSpan -> if (if (what.dip) what.size >= 20 else what.size >= 54) add(Style.BIG)
            }
        }
        return SpanOps.clean(out, cs.length)
    }

    /**
     * Styled text from [html] (a share's EXTRA_HTML_TEXT, a clipboard's HTML). With [plain] given, the result is
     * exactly [plain] with the HTML's styles put on it, and null when the two say different things (spaces and
     * line breaks aside), so nothing the app received as text changes or gets lost.
     */
    fun fromHtml(html: String?, plain: String?): Styled? {
        if (html.isNullOrBlank()) return null
        // CSS formatting (font-weight, text-decoration, background-color…) → tags Html.fromHtml knows
        val sp = try { Html.fromHtml(HtmlStyles.normalize(html), Html.FROM_HTML_MODE_COMPACT) } catch (e: Exception) { return null }
        val spans = spansOf(sp)
        if (spans.isEmpty()) return null
        // object replacement chars (pictures) would show as boxes; fromHtml ends paragraphs with a line break
        val text = sp.toString().replace('￼', ' ').trimEnd('\n')
        if (plain == null) return Styled(text, SpanOps.clean(spans, text.length))
        val aligned = SpanOps.alignLoose(text, spans, plain) ?: return null
        return Styled(plain, aligned)
    }

    /**
     * What was shared or copied: styled text first, else HTML that matches it, else plain. [moreText] /
     * [moreHtml] are a second copy of the same content (a share's ClipData), tried when the first has no styles.
     */
    fun incoming(text: CharSequence?, html: String?, moreText: CharSequence? = null, moreHtml: String? = null): Styled? {
        val plain = text?.toString()?.takeIf { it.isNotEmpty() } ?: moreText?.toString()
        val target = plain?.takeIf { it.isNotBlank() }
        for (cs in listOf(text, moreText)) {
            val spans = spansOf(cs)
            if (spans.isEmpty() || cs == null) continue
            if (cs.toString() == plain) return Styled(plain, spans)
            if (target != null) SpanOps.alignLoose(cs.toString(), spans, target)?.takeIf { it.isNotEmpty() }?.let { return Styled(target, it) }
        }
        for (h in listOf(html, moreHtml)) fromHtml(h, target)?.let { return it }
        return plain?.let { Styled(it, emptyList()) }
    }

    /** What styling [cs] carries, by span class (no text): for the "formatting check" report. */
    fun spanSummary(cs: CharSequence?): String {
        if (cs == null) return "none"
        if (cs !is Spanned) return "${cs.length} chars, plain (no formatting)"
        val counts = LinkedHashMap<String, Int>()
        for (what in cs.getSpans(0, cs.length, Any::class.java)) {
            val name = when (what) {
                is StyleSpan -> when (what.style) { Typeface.BOLD -> "bold"; Typeface.ITALIC -> "italic"; Typeface.BOLD_ITALIC -> "bold+italic"; else -> "StyleSpan" }
                is BackgroundColorSpan -> "background #%08X".format(what.backgroundColor)
                is RelativeSizeSpan -> "size ×${what.sizeChange}"
                else -> what.javaClass.name.removePrefix("android.text.style.")
            }
            counts[name] = (counts[name] ?: 0) + 1
        }
        if (counts.isEmpty()) return "${cs.length} chars, plain (no formatting)"
        val kept = spansOf(cs).size
        return "${cs.length} chars, spans: " + counts.entries.joinToString(", ") { if (it.value > 1) "${it.key} ×${it.value}" else it.key } +
            " → $kept usable"
    }

    /** Spanned text other apps understand (also kept when pasted back into Vault Notes). */
    fun toSpanned(text: String, spans: List<Span>): CharSequence {
        if (spans.isEmpty()) return text
        val s = SpannableString(text)
        for (sp in spans) {
            val a = sp.start.coerceIn(0, text.length)
            val b = sp.end.coerceIn(0, text.length)
            if (b <= a) continue
            val what: Any = when (sp.style) {
                Style.BOLD -> StyleSpan(Typeface.BOLD)
                Style.ITALIC -> StyleSpan(Typeface.ITALIC)
                Style.UNDERLINE -> UnderlineSpan()
                Style.STRIKE -> StrikethroughSpan()
                Style.HIGHLIGHT -> BackgroundColorSpan(0xFFFFE866.toInt())
                Style.BIG -> RelativeSizeSpan(1.35f)
                Style.LINK -> Annotation(LINK_KEY, sp.ref?.encode() ?: continue)
            }
            s.setSpan(what, a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return s
    }

    /** HTML for the clipboard, so mail and document apps keep the styling too. */
    fun toHtml(text: String, spans: List<Span>): String {
        val sp = toSpanned(text, spans)
        return if (sp is Spanned) Html.toHtml(sp, Html.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
        else android.text.TextUtils.htmlEncode(text).replace("\n", "<br>")
    }
}
