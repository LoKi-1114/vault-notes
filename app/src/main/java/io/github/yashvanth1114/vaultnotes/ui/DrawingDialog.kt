package io.github.yashvanth1114.vaultnotes.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** One pen stroke. Points are in units of the canvas width (x 0..1, y 0..aspect), so it redraws at any size. */
data class InkStroke(val color: Int, val width: Float, val points: List<Offset>)

/** A drawing: strokes on a white page [aspect] (height / width). Stored as JSON inside the note's picture block. */
data class Sketch(val aspect: Float, val strokes: List<InkStroke>) {
    fun toJson(): String = JSONObject().put("a", aspect.toDouble()).put("s", JSONArray().apply {
        strokes.forEach { s ->
            put(JSONObject().put("c", s.color).put("w", s.width.toDouble()).put("p", JSONArray().apply {
                s.points.forEach { put(round(it.x)); put(round(it.y)) }
            }))
        }
    }).toString()

    /** The drawing as a PNG [px] wide. */
    fun render(px: Int = 1080): Pair<ByteArray, Pair<Int, Int>> {
        val h = (px * aspect).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(px, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        for (s in strokes) {
            paint.color = s.color
            paint.strokeWidth = s.width * px
            c.drawPath(androidPath(s, px.toFloat()), paint)
        }
        val bytes = ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it); it.toByteArray() }
        bmp.recycle()
        return bytes to (px to h)
    }

    companion object {
        private fun round(v: Float) = (v * 10000).toInt() / 10000.0

        fun fromJson(json: String?): Sketch? = runCatching {
            val o = JSONObject(json!!)
            val arr = o.getJSONArray("s")
            Sketch(o.getDouble("a").toFloat(), (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val p = s.getJSONArray("p")
                InkStroke(s.getInt("c"), s.getDouble("w").toFloat(), (0 until p.length() / 2).map { j ->
                    Offset(p.getDouble(2 * j).toFloat(), p.getDouble(2 * j + 1).toFloat())
                })
            })
        }.getOrNull()

        private fun androidPath(s: InkStroke, scale: Float) = android.graphics.Path().apply {
            val pts = s.points
            if (pts.isEmpty()) return@apply
            moveTo(pts[0].x * scale, pts[0].y * scale)
            if (pts.size == 1) lineTo(pts[0].x * scale + 0.1f, pts[0].y * scale)
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]
                quadTo(a.x * scale, a.y * scale, (a.x + b.x) / 2 * scale, (a.y + b.y) / 2 * scale)
            }
            lineTo(pts.last().x * scale, pts.last().y * scale)
        }
    }
}

private fun composePath(s: InkStroke, scale: Float) = Path().apply {
    val pts = s.points
    if (pts.isEmpty()) return@apply
    moveTo(pts[0].x * scale, pts[0].y * scale)
    if (pts.size == 1) lineTo(pts[0].x * scale + 0.1f, pts[0].y * scale)
    for (i in 1 until pts.size) {
        val a = pts[i - 1]; val b = pts[i]
        quadraticTo(a.x * scale, a.y * scale, (a.x + b.x) / 2 * scale, (a.y + b.y) / 2 * scale)
    }
    lineTo(pts.last().x * scale, pts.last().y * scale)
}

private val INKS = listOf(0xFF1C1B1F, 0xFF1E63D6, 0xFFD32F2F, 0xFF2E7D32, 0xFFEF6C00, 0xFF7B1FA2, 0xFFF9A825).map { it.toInt() }
private val WIDTHS = listOf(0.004f, 0.009f, 0.018f)

/** Full-screen drawing pad. [onDone] gets the PNG, its size and the sketch JSON (to edit it again later). */
@Composable
fun DrawingDialog(
    initial: String?,
    onDone: (png: ByteArray, width: Int, height: Int, sketch: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = remember { Sketch.fromJson(initial) }
    val strokes = remember { mutableStateListOf<InkStroke>().apply { start?.strokes?.let { addAll(it) } } }
    val undone = remember { mutableStateListOf<List<InkStroke>>() }
    val history = remember { mutableStateListOf<List<InkStroke>>() }
    var current by remember { mutableStateOf<InkStroke?>(null) }
    var color by remember { mutableStateOf(INKS[0]) }
    var width by remember { mutableStateOf(WIDTHS[1]) }
    var eraser by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(start?.aspect) }

    fun snapshot() {
        history += strokes.toList(); undone.clear()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Cancel") }
                    Text("Drawing", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(enabled = history.isNotEmpty(), onClick = {
                        undone += strokes.toList()
                        strokes.clear(); strokes.addAll(history.removeAt(history.lastIndex))
                    }) { Icon(Icons.AutoMirrored.Outlined.Undo, "Undo") }
                    IconButton(enabled = undone.isNotEmpty(), onClick = {
                        history += strokes.toList()
                        strokes.clear(); strokes.addAll(undone.removeAt(undone.lastIndex))
                    }) { Icon(Icons.AutoMirrored.Outlined.Redo, "Redo") }
                    IconButton(enabled = strokes.isNotEmpty(), onClick = { snapshot(); strokes.clear() }) {
                        Icon(Icons.Outlined.DeleteSweep, "Clear")
                    }
                    TextButton(
                        enabled = strokes.isNotEmpty(),
                        onClick = {
                            val sketch = Sketch(aspect ?: 1f, strokes.toList())
                            val (png, size) = sketch.render()
                            onDone(png, size.first, size.second, sketch.toJson())
                        },
                    ) { Text("Done") }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    val a = aspect ?: (maxHeight.value / maxWidth.value).coerceIn(0.5f, 2f).also { aspect = it }
                    val strokeColor by rememberUpdatedState(color)
                    val strokeWidth by rememberUpdatedState(width)
                    val erasing by rememberUpdatedState(eraser)
                    Box(
                        Modifier
                            .aspectRatio(1f / a, matchHeightConstraintsFirst = maxHeight.value / maxWidth.value < a)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .clipToBounds()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val w = size.width.toFloat()
                                    val down = awaitFirstDown()
                                    snapshot()
                                    fun norm(o: Offset) = Offset(o.x / w, o.y / w)
                                    fun erase(p: Offset) {
                                        val r = 0.03f
                                        strokes.removeAll { s -> s.points.any { (it - p).getDistance() < r } }
                                    }
                                    if (erasing) erase(norm(down.position))
                                    else current = InkStroke(strokeColor, strokeWidth, listOf(norm(down.position)))
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        if (ch.positionChange() != Offset.Zero) {
                                            val p = norm(ch.position)
                                            if (erasing) erase(p) else current = current?.let { it.copy(points = it.points + p) }
                                            ch.consume()
                                        }
                                    }
                                    current?.let { strokes += it }
                                    current = null
                                }
                            },
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val w = size.width
                            (strokes + listOfNotNull(current)).forEach { s ->
                                drawPath(
                                    composePath(s, w), Color(s.color),
                                    style = Stroke(width = s.width * w, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    INKS.forEach { c ->
                        val selected = !eraser && color == c
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable { color = c; eraser = false },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WIDTHS.forEach { w ->
                        val selected = !eraser && width == w
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .clickable { width = w; eraser = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size((4 + w * 900).dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { eraser = false }) {
                        Icon(Icons.Outlined.Edit, "Pen", tint = if (!eraser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { eraser = true }) {
                        Icon(Icons.Outlined.AutoFixNormal, "Eraser", tint = if (eraser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
