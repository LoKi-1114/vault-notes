package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/** What a scroll bar needs to know about the thing it scrolls. Values are read from Compose state. */
@Stable
interface ScrollbarAdapter {
    /** How far down it is scrolled: 0 = top, 1 = bottom. */
    val position: Float
    /** The part of the content that fits on the screen (0..1): sets the thumb's length. */
    val visiblePart: Float
    /** False when everything fits on the screen (then there is no scroll bar). */
    val canScroll: Boolean
    val isScrolling: Boolean
    /** Jump to [fraction] (0 = top, 1 = bottom). */
    suspend fun jumpTo(fraction: Float)
}

@Composable
fun rememberScrollbarAdapter(state: ScrollState): ScrollbarAdapter = remember(state) {
    object : ScrollbarAdapter {
        override val position get() = if (state.maxValue > 0) state.value.toFloat() / state.maxValue else 0f
        override val visiblePart: Float
            get() {
                val view = state.viewportSize
                return if (view <= 0) 1f else view.toFloat() / (state.maxValue + view)
            }
        override val canScroll get() = state.maxValue > 0
        override val isScrolling get() = state.isScrollInProgress
        override suspend fun jumpTo(fraction: Float) {
            state.scrollTo((fraction * state.maxValue).roundToInt())
        }
    }
}

/**
 * Staggered grid: the content height is estimated from the cards on screen (cards differ in height), so the thumb
 * is approximate in the middle and exact at the top and bottom.
 */
@Composable
fun rememberScrollbarAdapter(state: LazyStaggeredGridState): ScrollbarAdapter = remember(state) {
    object : ScrollbarAdapter {
        private fun estimate(): Triple<Float, Float, Float>? { // scrolled, content, viewport (px)
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty() || info.totalItemsCount == 0) return null
            val lanes = visible.map { it.lane }.filter { it >= 0 }.distinct().size.coerceAtLeast(1)
            val row = visible.map { it.size.height }.average().toFloat() + info.mainAxisItemSpacing
            val content = ceil(info.totalItemsCount / lanes.toFloat()) * row + info.beforeContentPadding + info.afterContentPadding
            val scrolled = state.firstVisibleItemIndex / lanes * row + state.firstVisibleItemScrollOffset
            return Triple(scrolled, content, info.viewportSize.height.toFloat())
        }

        override val position: Float
            get() {
                if (!state.canScrollBackward) return 0f
                if (!state.canScrollForward) return 1f
                val (scrolled, content, view) = estimate() ?: return 0f
                return if (content <= view) 0f else (scrolled / (content - view)).coerceIn(0f, 1f)
            }
        override val visiblePart: Float
            get() {
                val (_, content, view) = estimate() ?: return 1f
                return if (content <= 0f) 1f else (view / content).coerceIn(0f, 1f)
            }
        override val canScroll get() = state.canScrollForward || state.canScrollBackward
        override val isScrolling get() = state.isScrollInProgress
        override suspend fun jumpTo(fraction: Float) {
            val total = state.layoutInfo.totalItemsCount
            if (total == 0) return
            val index = if (fraction >= 0.999f) total - 1 else (fraction * total).toInt().coerceIn(0, total - 1)
            state.scrollToItem(index)
        }
    }
}

/**
 * A thin scroll bar at the right edge: shows while scrolling and fades out shortly after, only when the content
 * is longer than the screen. Its thumb can be dragged to jump through long content; the touch area is wider than
 * the bar. Put it in a Box over the scrolling content, aligned to the end. The bar sits in the last [edge] of the
 * width, so keep at least that much padding at the content's right side.
 */
@Composable
fun VerticalScrollbar(
    adapter: ScrollbarAdapter,
    modifier: Modifier = Modifier,
    edge: Dp = 4.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(false) }
    val scrolling = adapter.isScrolling
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) shown = true
        else {
            delay(1200)
            shown = false
        }
    }
    val canScroll = adapter.canScroll
    val alpha by animateFloatAsState(
        if (shown && canScroll) 1f else 0f,
        tween(if (shown) 120 else 450),
        label = "scrollbar",
    )
    if (!canScroll && alpha == 0f) return

    BoxWithConstraints(modifier.fillMaxHeight().width(28.dp).padding(vertical = 4.dp)) {
        val density = LocalDensity.current
        val track = constraints.maxHeight.toFloat()
        val minThumb = with(density) { 40.dp.toPx() }
        val thumb = (track * adapter.visiblePart).coerceIn(minThumb.coerceAtMost(track), track)
        val pos = if (dragging) dragPos else adapter.position
        val y = (track - thumb) * pos.coerceIn(0f, 1f)
        val room by rememberUpdatedState((track - thumb).coerceAtLeast(1f))
        val active = alpha > 0f
        Box(
            Modifier
                .offset { IntOffset(0, y.roundToInt()) }
                .fillMaxWidth()
                .height(with(density) { thumb.toDp() })
                .then(
                    if (active) Modifier.pointerInput(adapter) {
                        detectVerticalDragGestures(
                            onDragStart = { dragPos = adapter.position; dragging = true },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { change, dy ->
                            change.consume()
                            dragPos = (dragPos + dy / room).coerceIn(0f, 1f)
                            val target = dragPos
                            scope.launch { adapter.jumpTo(target) }
                        }
                    } else Modifier,
                ),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = edge)
                    .width(if (dragging) 6.dp else 4.dp)
                    .fillMaxHeight()
                    .graphicsLayer { this.alpha = alpha }
                    .background(
                        if (dragging) scheme.primary else scheme.primary.copy(alpha = .55f),
                        RoundedCornerShape(3.dp),
                    ),
            )
        }
    }
}
