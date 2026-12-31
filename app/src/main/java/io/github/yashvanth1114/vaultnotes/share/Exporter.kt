package io.github.yashvanth1114.vaultnotes.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.core.content.FileProvider
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteColors
import io.github.yashvanth1114.vaultnotes.data.Style
import java.io.File
import java.text.DateFormat
import java.util.Date

enum class ShareFormat(val label: String, val detail: String, val ext: String, val mime: String) {
    MESSAGE("Text message", "Send the words, e.g. in WhatsApp", "", "text/plain"),
    IMAGE("Image", "A picture of the note (.png)", "png", "image/png"),
    PDF("PDF", "A document anyone can open (.pdf)", "pdf", "application/pdf"),
    TXT("Text file", "Plain text (.txt)", "txt", "text/plain"),
    MARKDOWN("Markdown", "For notes apps and editors (.md)", "md", "text/markdown"),
    HTML("Web page", "Opens in any browser (.html)", "html", "text/html"),
}

/** Turns a note into files in `files/tmp/share/` and builds the share intent. Call off the main thread. */
object Exporter {

    // Not cacheDir: Android empties the cache when storage runs low, even while another app is reading the file.
    fun shareDir(context: Context) = File(context.filesDir, "tmp/share")

    /** Old exports are removed when the app starts, so copies don't pile up. */
    fun clearOld(context: Context) {
        shareDir(context).deleteRecursively()
    }

    /** [image] returns a picture's bytes (decrypted if needed). */
    fun shareIntent(context: Context, note: Note, format: ShareFormat, image: (Block.Image) -> ByteArray?): Intent {
        if (format == ShareFormat.MESSAGE) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, TextFormats.plain(note))
                if (note.title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, note.title)
            }
            return Intent.createChooser(send, "Share note")
        }
        val dir = File(shareDir(context), System.nanoTime().toString()).apply { mkdirs() }
        val name = TextFormats.fileName(note)
        val files: List<File> = when (format) {
            ShareFormat.TXT -> listOf(File(dir, "$name.txt").apply { writeText(TextFormats.plain(note)) })
            ShareFormat.MARKDOWN -> listOf(File(dir, "$name.md").apply { writeText(TextFormats.markdown(note)) })
            ShareFormat.HTML -> listOf(
                File(dir, "$name.html").apply { writeText(TextFormats.html(note, hex(paper(note)), image)) },
            )
            ShareFormat.PDF -> listOf(File(dir, "$name.pdf").also { writePdf(note, it, image) })
            ShareFormat.IMAGE -> writeImages(note, dir, name, image)
            ShareFormat.MESSAGE -> error("handled above")
        }
        val uris = files.map { FileProvider.getUriForFile(context, context.packageName + ".share", it) }
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris)) }
        }
        send.type = format.mime
        if (note.title.isNotBlank()) send.putExtra(Intent.EXTRA_SUBJECT, note.title)
        send.clipData = ClipData.newRawUri(name, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "Share as ${format.label}")
    }

    // ---------------------------------------------------------------- layout

    private fun paper(note: Note): Int = if (note.color == 0) Color.WHITE else NoteColors.get(note.color).light
    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    /** One paragraph (text rows) or one picture of the rendered note. */
    private sealed class Row(val gapBefore: Float)
    private class TextRow(val layout: StaticLayout, val x: Float, gap: Float, val check: Boolean? = null) : Row(gap)
    private class PicRow(val bitmap: Bitmap, val w: Float, val h: Float, gap: Float) : Row(gap)

    private fun styled(b: Block.Text, u: Float): CharSequence {
        if (b.spans.isEmpty()) return b.text
        val s = SpannableString(b.text)
        for (sp in b.spans) {
            val what: Any = when (sp.style) {
                Style.BOLD -> StyleSpan(Typeface.BOLD)
                Style.ITALIC -> StyleSpan(Typeface.ITALIC)
                Style.UNDERLINE -> UnderlineSpan()
                Style.STRIKE -> StrikethroughSpan()
                Style.HIGHLIGHT -> BackgroundColorSpan(0xFFFFE866.toInt())
                Style.BIG -> RelativeSizeSpan(1.35f)
                Style.LINK -> continue
            }
            s.setSpan(what, sp.start.coerceIn(0, b.text.length), sp.end.coerceIn(0, b.text.length), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (sp.style == Style.BIG) s.setSpan(StyleSpan(Typeface.BOLD), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return s
    }

    private fun decode(bytes: ByteArray, maxW: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Lays the note out [width] units wide; [u] = size of one "dp" in output units; pictures at most [maxPicH] tall. */
    private fun layoutNote(full: Note, width: Int, u: Float, maxPicH: Float, image: (Block.Image) -> ByteArray?): List<Row> {
        val note = TextFormats.forSharing(full)
        val ink = 0xFF1C1B1F.toInt()
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; textSize = 22 * u; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6B6870.toInt(); textSize = 11.5f * u }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 15 * u }
        val done = TextPaint(body).apply { color = 0xFF8A8790.toInt(); isStrikeThruText = true }

        fun lay(text: CharSequence, paint: TextPaint, w: Int) =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, w.coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(3 * u, 1f)
                .setIncludePad(false)
                .build()

        val rows = ArrayList<Row>()
        if (note.title.isNotBlank()) rows += TextRow(lay(note.title.trim(), titlePaint, width), 0f, 0f)
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(note.updated))
        rows += TextRow(lay(date, datePaint, width), 0f, if (rows.isEmpty()) 0f else 4 * u)
        val boxSpace = 28 * u
        note.blocks.forEachIndexed { i, b ->
            val gap = if (i == 0) 14 * u else if (b is Block.Check) 5 * u else 8 * u
            when (b) {
                is Block.Text -> if (b.text.isNotEmpty() || note.blocks.size == 1) {
                    rows += TextRow(lay(styled(b, u), body, width), 0f, gap)
                }
                is Block.Check -> rows += TextRow(lay(b.text.ifEmpty { " " }, if (b.done) done else body, (width - boxSpace).toInt()), boxSpace, gap, b.done)
                is Block.Image -> {
                    val bmp = image(b)?.let { decode(it, width) } ?: return@forEachIndexed
                    var w = width.toFloat()
                    var h = w * bmp.height / bmp.width.coerceAtLeast(1)
                    if (h > maxPicH) { w *= maxPicH / h; h = maxPicH }
                    rows += PicRow(bmp, w, h, 10 * u)
                }
                is Block.Wheel -> Unit
            }
        }
        return rows
    }

    /** A line of a text row (or a whole picture, line = -1) placed on a page at [y]. */
    private class Placed(val row: Row, val line: Int, val y: Float)
    private class Page(val lines: List<Placed>, val bottom: Float)

    /** Breaks rows into pages between lines and pictures. */
    private fun paginate(rows: List<Row>, top: Float, bottom: Float): List<Page> {
        val pages = ArrayList<Page>()
        var cur = ArrayList<Placed>()
        var y = top
        fun place(row: Row, line: Int, h: Float) {
            if (y + h > bottom && cur.isNotEmpty()) {
                pages += Page(cur, y); cur = ArrayList(); y = top
            }
            cur += Placed(row, line, y)
            y += h
        }
        for (row in rows) {
            y += row.gapBefore
            when (row) {
                is TextRow -> {
                    val l = row.layout
                    for (i in 0 until l.lineCount) place(row, i, (l.getLineBottom(i) - l.getLineTop(i)).toFloat())
                }
                is PicRow -> place(row, -1, row.h)
            }
        }
        pages += Page(cur, y)
        return pages
    }

    private fun drawPage(canvas: Canvas, page: Page, left: Float, u: Float) {
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * u; color = 0xFF5F5C66.toInt() }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5F5C66.toInt() }
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * u; color = Color.WHITE
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val picPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (p in page.lines) {
            val row = p.row
            if (row is PicRow) {
                canvas.drawBitmap(row.bitmap, null, RectF(left, p.y, left + row.w, p.y + row.h), picPaint)
                continue
            }
            row as TextRow
            val l = row.layout
            val lineTop = l.getLineTop(p.line).toFloat()
            val lineBottom = l.getLineBottom(p.line).toFloat()
            canvas.save()
            canvas.translate(left + row.x, p.y - lineTop)
            canvas.clipRect(0f, lineTop, l.width.toFloat(), lineBottom)
            l.draw(canvas)
            canvas.restore()
            val checked = row.check
            if (checked != null && p.line == 0) {
                val s = 15 * u
                val cy = p.y + (l.getLineBaseline(0) - lineTop) - s * 0.42f
                val r = RectF(left + 2 * u, cy - s / 2, left + 2 * u + s, cy + s / 2)
                if (checked) {
                    canvas.drawRoundRect(r, 3 * u, 3 * u, fill)
                    val path = Path().apply {
                        moveTo(r.left + s * 0.24f, r.centerY())
                        lineTo(r.left + s * 0.43f, r.top + s * 0.70f)
                        lineTo(r.left + s * 0.78f, r.top + s * 0.30f)
                    }
                    canvas.drawPath(path, tick)
                } else {
                    canvas.drawRoundRect(r, 3 * u, 3 * u, box)
                }
            }
        }
    }

    // ---------------------------------------------------------------- PDF (A4)

    fun writePdf(note: Note, out: File, image: (Block.Image) -> ByteArray?) {
        val w = 595; val h = 842 // A4 in points
        val margin = 54f
        val u = 0.75f // 1 "dp" ≈ 0.75 pt keeps 15dp body text at ~11pt
        val rows = layoutNote(note, (w - 2 * margin).toInt(), u, h - 2 * margin, image)
        val pages = paginate(rows, margin, h - margin)
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { i, page ->
                val p = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                drawPage(p.canvas, page, margin, u)
                if (pages.size > 1) {
                    val num = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8A8790.toInt(); textSize = 9f; textAlign = Paint.Align.CENTER }
                    p.canvas.drawText("${i + 1} / ${pages.size}", w / 2f, h - margin / 2, num)
                }
                doc.finishPage(p)
            }
            out.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
            rows.forEach { (it as? PicRow)?.bitmap?.recycle() }
        }
    }

    // ---------------------------------------------------------------- image

    /** A phone-width PNG; a very long note becomes several images. */
    fun writeImages(note: Note, dir: File, name: String, image: (Block.Image) -> ByteArray?): List<File> {
        val w = 1080
        val u = 2.75f
        val margin = 64f
        val maxH = 6000f
        val rows = layoutNote(note, (w - 2 * margin).toInt(), u, maxH - 2 * margin, image)
        val pages = paginate(rows, margin, maxH - margin)
        return try { pages.mapIndexed { i, page ->
            val h = (page.bottom + margin).toInt().coerceAtLeast(200)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                val c = Canvas(bmp)
                c.drawColor(paper(note))
                drawPage(c, page, margin, u)
                val f = File(dir, if (pages.size == 1) "$name.png" else "$name (${i + 1} of ${pages.size}).png")
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                f
            } finally {
                bmp.recycle()
            }
        } } finally {
            rows.forEach { (it as? PicRow)?.bitmap?.recycle() }
        }
    }
}
