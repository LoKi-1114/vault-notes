package io.github.yashvanth1114.vaultnotes.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import android.text.TextPaint
import androidx.core.content.FileProvider
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteColors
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

/** Turns a note into files in `cache/share/` and builds the share intent. Call off the main thread. */
object Exporter {

    fun shareDir(context: Context) = File(context.cacheDir, "share")

    /** Old exports are removed when the app starts, so copies don't pile up. */
    fun clearOld(context: Context) {
        shareDir(context).deleteRecursively()
    }

    fun shareIntent(context: Context, note: Note, format: ShareFormat): Intent {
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
                File(dir, "$name.html").apply { writeText(TextFormats.html(note, hex(paper(note)))) },
            )
            ShareFormat.PDF -> listOf(File(dir, "$name.pdf").also { writePdf(note, it) })
            ShareFormat.IMAGE -> writeImages(note, dir, name)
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

    /** One paragraph of the rendered note. */
    private class Row(val layout: StaticLayout, val x: Float, val gapBefore: Float, val check: Boolean? = null)

    /** Lays the note out [width] units wide; [u] = size of one "dp" in output units. */
    private fun layoutNote(note: Note, width: Int, u: Float): List<Row> {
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
        if (note.title.isNotBlank()) rows += Row(lay(note.title.trim(), titlePaint, width), 0f, 0f)
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(note.updated))
        rows += Row(lay(date, datePaint, width), 0f, if (rows.isEmpty()) 0f else 4 * u)
        val boxSpace = 28 * u
        note.blocks.forEachIndexed { i, b ->
            val gap = if (i == 0) 14 * u else if (b is Block.Check) 5 * u else 8 * u
            when (b) {
                is Block.Text -> if (b.text.isNotEmpty() || note.blocks.size == 1) {
                    rows += Row(lay(b.text, body, width), 0f, gap)
                }
                is Block.Check -> rows += Row(lay(b.text.ifEmpty { " " }, if (b.done) done else body, (width - boxSpace).toInt()), boxSpace, gap, b.done)
            }
        }
        return rows
    }

    /** A line of a row placed on a page at [y] (top of the line). */
    private class Placed(val row: Row, val line: Int, val y: Float)
    private class Page(val lines: List<Placed>, val bottom: Float)

    /** Breaks rows into pages between lines. [first] = first page, later pages are [pageH] tall. */
    private fun paginate(rows: List<Row>, top: Float, bottom: Float): List<Page> {
        val pages = ArrayList<Page>()
        var cur = ArrayList<Placed>()
        var y = top
        for (row in rows) {
            y += row.gapBefore
            val l = row.layout
            for (i in 0 until l.lineCount) {
                val h = (l.getLineBottom(i) - l.getLineTop(i)).toFloat()
                if (y + h > bottom && cur.isNotEmpty()) {
                    pages += Page(cur, y); cur = ArrayList(); y = top
                }
                cur += Placed(row, i, y)
                y += h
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
        for (p in page.lines) {
            val l = p.row.layout
            val lineTop = l.getLineTop(p.line).toFloat()
            val lineBottom = l.getLineBottom(p.line).toFloat()
            canvas.save()
            canvas.translate(left + p.row.x, p.y - lineTop)
            canvas.clipRect(0f, lineTop, l.width.toFloat(), lineBottom)
            l.draw(canvas)
            canvas.restore()
            val checked = p.row.check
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

    fun writePdf(note: Note, out: File) {
        val w = 595; val h = 842 // A4 in points
        val margin = 54f
        val u = 0.75f // 1 "dp" ≈ 0.75 pt keeps 15dp body text at ~11pt
        val rows = layoutNote(note, (w - 2 * margin).toInt(), u)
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
        }
    }

    // ---------------------------------------------------------------- image

    /** A phone-width PNG; a very long note becomes several images. */
    fun writeImages(note: Note, dir: File, name: String): List<File> {
        val w = 1080
        val u = 2.75f
        val margin = 64f
        val maxH = 6000f
        val rows = layoutNote(note, (w - 2 * margin).toInt(), u)
        val pages = paginate(rows, margin, maxH - margin)
        return pages.mapIndexed { i, page ->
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
        }
    }
}
