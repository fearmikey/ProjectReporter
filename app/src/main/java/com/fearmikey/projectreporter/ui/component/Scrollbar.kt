package com.fearmikey.projectreporter.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure scrollbar geometry, kept free of Compose so it can be unit tested.
 * All values are pixels.
 */
internal object ScrollbarMath {

    /**
     * Scroll geometry of a container.
     *
     * @param rowStridePx average height of one row including the spacing after it
     *        (lazy containers only, 0 for plain scroll containers).
     */
    data class Metrics(
        val contentPx: Float,
        val viewportPx: Float,
        val scrollPx: Float,
        val rowStridePx: Float = 0f
    ) {
        val maxScrollPx: Float get() = (contentPx - viewportPx).coerceAtLeast(0f)

        /** Anything less than a pixel of overflow isn't worth a scrollbar. */
        val isScrollable: Boolean get() = maxScrollPx >= 1f
    }

    /** Thumb length: viewport / content of the track, never shorter than [minThumbPx]. */
    fun thumbLength(viewportPx: Float, contentPx: Float, trackPx: Float, minThumbPx: Float): Float {
        if (trackPx <= 0f) return 0f
        if (contentPx <= viewportPx || contentPx <= 0f) return trackPx
        val min = minThumbPx.coerceIn(0f, trackPx)
        return (trackPx * viewportPx / contentPx).coerceIn(min, trackPx)
    }

    /** Thumb offset from the top of the track: scroll / max scroll of the free track length. */
    fun thumbOffset(scrollPx: Float, maxScrollPx: Float, trackPx: Float, thumbPx: Float): Float {
        val room = trackPx - thumbPx
        if (room <= 0f || maxScrollPx <= 0f) return 0f
        return room * (scrollPx / maxScrollPx).coerceIn(0f, 1f)
    }

    /** Inverse of [thumbOffset]: the scroll position a dragged thumb asks for. */
    fun scrollForThumbOffset(thumbOffsetPx: Float, maxScrollPx: Float, trackPx: Float, thumbPx: Float): Float {
        val room = trackPx - thumbPx
        if (room <= 0f || maxScrollPx <= 0f) return 0f
        return maxScrollPx * (thumbOffsetPx / room).coerceIn(0f, 1f)
    }

    /**
     * Estimates the geometry of a lazy list or grid from its visible rows.
     *
     * Rows above and below the viewport are assumed to be as tall as the visible ones on average
     * (spacing included). Offsets are relative to the start of the content after the leading
     * content padding, like `LazyListItemInfo.offset`. [atStart]/[atEnd] come from
     * `canScrollBackward`/`canScrollForward` and pin the thumb to the ends exactly.
     */
    fun lazyMetrics(
        totalRows: Int,
        firstRow: Int,
        firstRowStartPx: Float,
        lastRow: Int,
        lastRowEndPx: Float,
        spacingPx: Float,
        beforePaddingPx: Float,
        afterPaddingPx: Float,
        viewportPx: Float,
        atStart: Boolean,
        atEnd: Boolean
    ): Metrics? {
        if (totalRows <= 0 || lastRow < firstRow || viewportPx <= 0f) return null
        val visibleRows = lastRow - firstRow + 1
        val stride = (lastRowEndPx - firstRowStartPx + spacingPx) / visibleRows
        if (stride <= 0f) return null
        var content = beforePaddingPx + totalRows * stride - spacingPx + afterPaddingPx
        content = if (atStart && atEnd) {
            content.coerceAtMost(viewportPx)
        } else {
            // The list says it can scroll; keep the estimate scrollable too.
            content.coerceAtLeast(viewportPx + 1f)
        }
        val max = content - viewportPx
        val scroll = when {
            atStart -> 0f
            atEnd -> max
            else -> (firstRow * stride - firstRowStartPx).coerceIn(0f, max)
        }
        return Metrics(content, viewportPx, scroll.coerceAtLeast(0f), stride)
    }

    /** Converts a target scroll position into the (row, offset in row) to scroll a lazy container to. */
    fun lazyScrollTarget(targetScrollPx: Float, rowStridePx: Float, totalRows: Int): Pair<Int, Int> {
        if (totalRows <= 0 || rowStridePx <= 0f || targetScrollPx <= 0f) return 0 to 0
        val row = floor(targetScrollPx / rowStridePx).toInt().coerceIn(0, totalRows - 1)
        val offset = (targetScrollPx - row * rowStridePx).roundToInt().coerceAtLeast(0)
        return row to offset
    }

    /**
     * Index of the first item of every row of a vertical grid with [columns] columns, given each
     * item's span. Same line breaking as LazyVerticalGrid: an item that doesn't fit into what's
     * left of the current row starts a new row.
     */
    fun gridRowStarts(spans: List<Int>, columns: Int): List<Int> {
        if (columns <= 0) return emptyList()
        val starts = ArrayList<Int>()
        var used = columns
        spans.forEachIndexed { index, rawSpan ->
            val span = rawSpan.coerceIn(1, columns)
            if (used + span > columns) {
                starts += index
                used = 0
            }
            used += span
        }
        return starts
    }
}

/** End padding to give a scroll container so the scrollbar doesn't sit on top of its content. */
val ScrollbarGutter = 12.dp

private val TouchWidth = 24.dp
private val ThumbWidth = 4.dp
private val ThumbWidthDragging = 8.dp
private val EdgeMargin = 2.dp
private val MinThumbLength = 40.dp
private const val HIDE_DELAY_MS = 1500L

/** Scrollbar for a [androidx.compose.foundation.verticalScroll] container filling this Box. */
@Composable
fun BoxScope.VerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val metrics = remember(state) {
        derivedStateOf {
            val viewport = state.viewportSize.toFloat()
            if (viewport <= 0f) null
            else ScrollbarMath.Metrics(
                contentPx = viewport + state.maxValue,
                viewportPx = viewport,
                scrollPx = state.value.toFloat()
            )
        }
    }
    ScrollbarOverlay(
        metrics = metrics,
        isScrollInProgress = state.isScrollInProgress,
        onDragTo = { target -> scope.launch { state.scrollTo(target.roundToInt()) } },
        modifier = modifier
    )
}

/** Scrollbar for a LazyColumn filling this Box. */
@Composable
fun BoxScope.VerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val metrics = remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val last = info.visibleItemsInfo.lastOrNull()
            if (first == null || last == null) null
            else ScrollbarMath.lazyMetrics(
                totalRows = info.totalItemsCount,
                firstRow = first.index,
                firstRowStartPx = first.offset.toFloat(),
                lastRow = last.index,
                lastRowEndPx = (last.offset + last.size).toFloat(),
                spacingPx = info.mainAxisItemSpacing.toFloat(),
                beforePaddingPx = info.beforeContentPadding.toFloat(),
                afterPaddingPx = info.afterContentPadding.toFloat(),
                viewportPx = info.viewportSize.height.toFloat(),
                atStart = !state.canScrollBackward,
                atEnd = !state.canScrollForward
            )
        }
    }
    ScrollbarOverlay(
        metrics = metrics,
        isScrollInProgress = state.isScrollInProgress,
        onDragTo = { target ->
            val m = metrics.value ?: return@ScrollbarOverlay
            val (row, offset) = ScrollbarMath.lazyScrollTarget(target, m.rowStridePx, state.layoutInfo.totalItemsCount)
            scope.launch { state.scrollToItem(row, offset) }
        },
        modifier = modifier
    )
}

/**
 * Scrollbar for a LazyVerticalGrid filling this Box.
 *
 * @param rowStartIndices index of the first item of each grid row, see [ScrollbarMath.gridRowStarts].
 *        Needed because items can span several columns, so rows can't be derived from the item count.
 */
@Composable
fun BoxScope.VerticalScrollbar(
    state: LazyGridState,
    rowStartIndices: List<Int>,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val rows by rememberUpdatedState(rowStartIndices)
    val metrics = remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            if (items.isEmpty() || rows.isEmpty()) return@derivedStateOf null
            val firstRow = items.minOf { it.row }
            val lastRow = items.maxOf { it.row }
            ScrollbarMath.lazyMetrics(
                totalRows = rows.size,
                firstRow = firstRow,
                firstRowStartPx = items.filter { it.row == firstRow }.minOf { it.offset.y }.toFloat(),
                lastRow = lastRow,
                lastRowEndPx = items.filter { it.row == lastRow }.maxOf { it.offset.y + it.size.height }.toFloat(),
                spacingPx = info.mainAxisItemSpacing.toFloat(),
                beforePaddingPx = info.beforeContentPadding.toFloat(),
                afterPaddingPx = info.afterContentPadding.toFloat(),
                viewportPx = info.viewportSize.height.toFloat(),
                atStart = !state.canScrollBackward,
                atEnd = !state.canScrollForward
            )
        }
    }
    ScrollbarOverlay(
        metrics = metrics,
        isScrollInProgress = state.isScrollInProgress,
        onDragTo = { target ->
            val m = metrics.value ?: return@ScrollbarOverlay
            val starts = rows
            if (starts.isEmpty()) return@ScrollbarOverlay
            val (row, offset) = ScrollbarMath.lazyScrollTarget(target, m.rowStridePx, starts.size)
            scope.launch { state.scrollToItem(starts[row], offset) }
        },
        modifier = modifier
    )
}

/**
 * Draws the track and thumb at the end edge of the enclosing Box. Only the thumb takes touches,
 * and only while the bar is shown, so swipes and taps elsewhere (and on a hidden bar) reach the
 * content underneath.
 */
@Composable
private fun BoxScope.ScrollbarOverlay(
    metrics: State<ScrollbarMath.Metrics?>,
    isScrollInProgress: Boolean,
    onDragTo: (targetScrollPx: Float) -> Unit,
    modifier: Modifier
) {
    val m = metrics.value
    var dragging by remember { mutableStateOf(false) }
    var dragThumbOffset by remember { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(isScrollInProgress, dragging, pressed) {
        if (isScrollInProgress || dragging || pressed) {
            visible = true
        } else {
            delay(HIDE_DELAY_MS)
            visible = false
        }
    }

    if (m == null || !m.isScrollable) return

    // Touchable only while shown, so a hidden bar never blocks taps on the content below.
    val active = visible || dragging || pressed
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = if (active) 150 else 400),
        label = "scrollbarAlpha"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (dragging || pressed) ThumbWidthDragging else ThumbWidth,
        label = "scrollbarWidth"
    )
    val colors = MaterialTheme.colorScheme
    val thumbColor = if (dragging || pressed) colors.primary else colors.onSurface.copy(alpha = 0.45f)
    val trackColor = colors.onSurface.copy(alpha = 0.08f)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .matchParentSize()
            .then(modifier)
            .padding(vertical = EdgeMargin)
    ) {
        val trackPx = constraints.maxHeight.toFloat()
        val minThumbPx = with(density) { MinThumbLength.toPx() }
        val thumbPx = ScrollbarMath.thumbLength(m.viewportPx, m.contentPx, trackPx, minThumbPx)
        val computedOffset = ScrollbarMath.thumbOffset(m.scrollPx, m.maxScrollPx, trackPx, thumbPx)
        val thumbOffset = if (dragging) dragThumbOffset else computedOffset

        val latestMetrics by rememberUpdatedState(m)
        val latestThumbPx by rememberUpdatedState(thumbPx)
        val latestTrackPx by rememberUpdatedState(trackPx)
        val latestComputedOffset by rememberUpdatedState(computedOffset)
        val latestOnDragTo by rememberUpdatedState(onDragTo)

        if (alpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = EdgeMargin)
                    .width(ThumbWidth)
                    .fillMaxHeight()
                    .graphicsLayer { this.alpha = alpha }
                    .background(trackColor, RoundedCornerShape(50))
            )
        }

        // The touch target is wider than the drawn thumb but only as tall as the thumb.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, thumbOffset.roundToInt()) }
                .width(TouchWidth)
                .height(with(density) { thumbPx.toDp() })
                .then(
                    if (active) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                // Pressing the thumb keeps the bar shown, so it can't fade away
                                // under the finger before the drag passes the touch slop.
                                pressed = true
                                try {
                                    fun moveThumbBy(delta: Float) {
                                        val room = (latestTrackPx - latestThumbPx).coerceAtLeast(0f)
                                        dragThumbOffset = (dragThumbOffset + delta).coerceIn(0f, room)
                                        latestOnDragTo(
                                            ScrollbarMath.scrollForThumbOffset(
                                                dragThumbOffset, latestMetrics.maxScrollPx, latestTrackPx, latestThumbPx
                                            )
                                        )
                                    }
                                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                        change.consume()
                                        dragThumbOffset = latestComputedOffset
                                        dragging = true
                                        moveThumbBy(overSlop)
                                    }
                                    if (start != null) {
                                        verticalDrag(start.id) { change ->
                                            // Read the delta before consuming: consumed changes report zero.
                                            moveThumbBy(change.positionChange().y)
                                            change.consume()
                                        }
                                    }
                                } finally {
                                    dragging = false
                                    pressed = false
                                }
                            }
                        }
                    } else Modifier
                )
                .graphicsLayer { this.alpha = alpha }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = EdgeMargin)
                    .width(thumbWidth)
                    .fillMaxHeight()
                    .background(thumbColor, RoundedCornerShape(50))
            )
        }
    }
}
