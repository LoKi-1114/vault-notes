package io.github.yashvanth1114.vaultnotes.share

import android.graphics.Color
import android.graphics.Typeface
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
import io.github.yashvanth1114.vaultnotes.data.Span
import io.github.yashvanth1114.vaultnotes.data.SpanOps
import io.github.yashvanth1114.vaultnotes.data.Style

/**
 * Bold / italic / underline / strike / highlight / big text coming in from other apps (shared text, pasted
 * text) and going out on copy. Android keeps such styling as spans on a CharSequence, or as HTML.
 */
object RichText {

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
        val sp = try { Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT) } catch (e: Exception) { return null }
        val spans = spansOf(sp)
        if (spans.isEmpty()) return null
        // object replacement chars (pictures) would show as boxes; fromHtml ends paragraphs with a line break
        val text = sp.toString().replace('￼', ' ').trimEnd('\n')
        if (plain == null) return Styled(text, SpanOps.clean(spans, text.length))
        val aligned = SpanOps.alignTo(text, spans, plain) ?: return null
        return Styled(plain, aligned)
    }

    /** What was shared: styled EXTRA_TEXT first, else EXTRA_HTML_TEXT that matches it, else plain. */
    fun incoming(text: CharSequence?, html: String?): Styled? {
        val plain = text?.toString()
        val spans = spansOf(text)
        if (spans.isNotEmpty() && plain != null) return Styled(plain, spans)
        fromHtml(html, plain?.takeIf { it.isNotBlank() })?.let { return it }
        return plain?.let { Styled(it, emptyList()) }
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
