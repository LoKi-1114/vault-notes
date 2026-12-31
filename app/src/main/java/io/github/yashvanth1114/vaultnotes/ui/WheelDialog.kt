package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.WheelMath
import kotlinx.coroutines.launch
import java.security.SecureRandom

/** One slice of the wheel; [ref] when that name is linked to a note. */
data class WheelEntry(val text: String, val ref: NoteRef? = null)

/** The random picker in the note: tap to open the wheel. */
@Composable
fun WheelCard(count: Int, ownEntries: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, color = scheme.secondaryContainer, shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Casino, null, Modifier.size(24.dp), tint = scheme.onSecondaryContainer)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Random picker", style = MaterialTheme.typography.titleSmall, color = scheme.onSecondaryContainer)
                Text(
                    when {
                        count == 0 -> "Nothing to pick from yet. Tap to add names"
                        ownEntries -> "$count of your own entries. Tap to spin"
                        else -> "$count from the list. Tap to spin"
                    },
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer,
                )
            }
        }
    }
}

private val sliceColors = listOf(
    Color(0xFFFFB4A8), Color(0xFFFFD98A), Color(0xFFB9E4A6), Color(0xFF9FDCD8), Color(0xFFAECBFA), Color(0xFFD7BBF5), Color(0xFFF7B5D6),
)
private val sliceInk = Color(0xFF1C1B1F)

/**
 * The spin wheel. [own] = it has its own entries, else [entries] come from the note's list; [listSize] is how many
 * names that list has now. [onItems] saves own entries (null = use the list).
 */
@Composable
fun WheelDialog(
    entries: List<WheelEntry>, own: Boolean, listSize: Int,
    onItems: (List<String>?) -> Unit, onOpen: (WheelEntry) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(entries.isEmpty()) }
    var text by remember { mutableStateOf(entries.joinToString("\n") { it.text }) }
    var picked by remember(entries) { mutableStateOf<WheelEntry?>(null) }
    var spinning by remember { mutableStateOf(false) }
    val angle = remember { Animatable(0f) }
    val random = remember { SecureRandom() }

    fun spin() {
        if (spinning || entries.size < 2) return
        spinning = true
        picked = null
        // The winner is drawn first, every entry with the same chance; the wheel then turns to it.
        val index = random.nextInt(entries.size)
        val stop = WheelMath.stopAngle(angle.value, index, entries.size, turns = 5, offset = random.nextFloat() * 0.8f - 0.4f)
        scope.launch {
            try {
                angle.animateTo(stop, tween(4200, easing = CubicBezierEasing(.12f, .7f, .1f, 1f)))
                angle.snapTo(stop % 360f)
                picked = entries[index]
            } finally {
                spinning = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp), color = scheme.surfaceContainerHigh,
            modifier = Modifier.imePadding().padding(16.dp).widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Random picker", style = MaterialTheme.typography.titleLarge)
                        Text(
                            when {
                                editing -> "One name or phrase per line"
                                own -> "${entries.size} of your own entries"
                                else -> "${entries.size} from the list in this note"
                            },
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        )
                    }
                    if (!editing) {
                        IconButton(onClick = { text = entries.joinToString("\n") { it.text }; editing = true }, enabled = !spinning) { Icon(Icons.Outlined.Edit, "Change entries") }
                        IconButton(onClick = onRemove) { Icon(Icons.Outlined.Delete, "Remove random picker") }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                if (editing) {
                    OutlinedTextField(
                        text, { text = it },
                        placeholder = { Text("Pizza\nPasta\nDosa") },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 160.dp, max = 320.dp),
                    )
                    if (own && listSize > 0) TextButton(onClick = { editing = false; onItems(null) }, modifier = Modifier.padding(top = 4.dp)) {
                        Text("Use the list in the note ($listSize)")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { if (entries.isEmpty()) onDismiss() else editing = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        val items = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        Button(
                            onClick = {
                                editing = false
                                if (items != entries.map { it.text }) onItems(items) // unchanged: keep following the list
                            },
                            enabled = items.size >= 2,
                        ) { Text("Save") }
                    }
                } else {
                    Box(Modifier.padding(top = 12.dp).widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f)) {
                        Wheel(entries, Modifier.fillMaxSize().padding(top = 10.dp).graphicsLayer { rotationZ = angle.value }.clip(androidx.compose.foundation.shape.CircleShape).clickable(enabled = !spinning) { spin() })
                        val pointer = scheme.primary
                        Canvas(Modifier.size(26.dp).align(Alignment.TopCenter)) {
                            drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, pointer)
                        }
                    }
                    Text(
                        picked?.text ?: if (spinning) "…" else if (entries.size < 2) "Add at least two names" else "Tap Spin",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = if (picked != null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (picked != null) scheme.primary else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Row {
                        picked?.takeIf { it.ref != null }?.let { p ->
                            OutlinedButton(onClick = { onOpen(p) }) { Text("Open note") }
                            Spacer(Modifier.width(12.dp))
                        }
                        Button(onClick = { spin() }, enabled = !spinning && entries.size >= 2) { Text(if (picked == null) "Spin" else "Spin again") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Wheel(entries: List<WheelEntry>, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 80)
    val n = entries.size
    val font = when { n <= 10 -> 14.sp; n <= 22 -> 12.sp; n <= 36 -> 9.sp; else -> 7.sp }
    Canvas(modifier) {
        if (n == 0) return@Canvas
        val sweep = 360f / n
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        for (i in 0 until n) {
            // The last slice touches the first one: never the same colour.
            val color = sliceColors[if (n > 1 && i == n - 1 && i % sliceColors.size == 0) 3 else i % sliceColors.size]
            val start = i * sweep - 90f
            drawArc(color, start, sweep, useCenter = true, topLeft = Offset(c.x - r, c.y - r), size = Size(2 * r, 2 * r))
            if (n in 2..60) drawArc(
                Color.White, start, sweep, useCenter = true, topLeft = Offset(c.x - r, c.y - r), size = Size(2 * r, 2 * r),
                style = Stroke(1.dp.toPx()),
            )
        }
        if (n <= 60) for (i in 0 until n) {
            val label = measurer.measure(
                entries[i].text, TextStyle(fontSize = font, color = sliceInk, fontWeight = FontWeight.Medium),
                overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
                constraints = Constraints(maxWidth = (r * 0.72f).toInt().coerceAtLeast(1)),
            )
            rotate((i + 0.5f) * sweep - 90f, c) {
                drawText(label, topLeft = Offset(c.x + r - 10.dp.toPx() - label.size.width, c.y - label.size.height / 2f))
            }
        }
        drawCircle(Color.White, r * 0.1f, c)
    }
}
