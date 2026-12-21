package com.fearmikey.projectreporter.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollbarMathTest {

    private val eps = 0.01f

    @Test
    fun thumbLength_isViewportShareOfTrack() {
        // 1000 px viewport over 4000 px content: a quarter of the 800 px track.
        assertEquals(200f, ScrollbarMath.thumbLength(1000f, 4000f, 800f, 40f), eps)
    }

    @Test
    fun thumbLength_neverShorterThanMinimum() {
        assertEquals(40f, ScrollbarMath.thumbLength(1000f, 1_000_000f, 800f, 40f), eps)
    }

    @Test
    fun thumbLength_fillsTrackWhenContentFits() {
        assertEquals(800f, ScrollbarMath.thumbLength(1000f, 900f, 800f, 40f), eps)
        assertEquals(800f, ScrollbarMath.thumbLength(1000f, 1000f, 800f, 40f), eps)
    }

    @Test
    fun thumbLength_minimumCappedToShortTrack() {
        assertEquals(30f, ScrollbarMath.thumbLength(100f, 10_000f, 30f, 40f), eps)
        assertEquals(0f, ScrollbarMath.thumbLength(100f, 10_000f, 0f, 40f), eps)
    }

    @Test
    fun thumbOffset_followsScrollFraction() {
        // Track 800, thumb 200 -> 600 px of travel.
        assertEquals(0f, ScrollbarMath.thumbOffset(0f, 3000f, 800f, 200f), eps)
        assertEquals(300f, ScrollbarMath.thumbOffset(1500f, 3000f, 800f, 200f), eps)
        assertEquals(600f, ScrollbarMath.thumbOffset(3000f, 3000f, 800f, 200f), eps)
    }

    @Test
    fun thumbOffset_clampsOverscrollAndDegenerateInput() {
        assertEquals(600f, ScrollbarMath.thumbOffset(5000f, 3000f, 800f, 200f), eps)
        assertEquals(0f, ScrollbarMath.thumbOffset(-10f, 3000f, 800f, 200f), eps)
        assertEquals(0f, ScrollbarMath.thumbOffset(100f, 0f, 800f, 200f), eps)
        assertEquals(0f, ScrollbarMath.thumbOffset(100f, 3000f, 800f, 800f), eps)
    }

    @Test
    fun scrollForThumbOffset_isInverseOfThumbOffset() {
        for (scroll in listOf(0f, 123f, 1500f, 2999f, 3000f)) {
            val offset = ScrollbarMath.thumbOffset(scroll, 3000f, 800f, 200f)
            assertEquals(scroll, ScrollbarMath.scrollForThumbOffset(offset, 3000f, 800f, 200f), 0.5f)
        }
        // Dragging past either end stays within the scroll range.
        assertEquals(3000f, ScrollbarMath.scrollForThumbOffset(900f, 3000f, 800f, 200f), eps)
        assertEquals(0f, ScrollbarMath.scrollForThumbOffset(-50f, 3000f, 800f, 200f), eps)
    }

    @Test
    fun metrics_scrollableOnlyWithAtLeastOnePixelOverflow() {
        assertFalse(ScrollbarMath.Metrics(1000f, 1000f, 0f).isScrollable)
        assertFalse(ScrollbarMath.Metrics(1000.5f, 1000f, 0f).isScrollable)
        assertTrue(ScrollbarMath.Metrics(1001f, 1000f, 0f).isScrollable)
    }

    /** 50 rows of 100 px with 10 px spacing and 16 px padding on both ends, 1000 px viewport. */
    private fun listMetrics(firstRow: Int, firstStart: Float, lastRow: Int, lastEnd: Float, atStart: Boolean = false, atEnd: Boolean = false) =
        ScrollbarMath.lazyMetrics(
            totalRows = 50,
            firstRow = firstRow,
            firstRowStartPx = firstStart,
            lastRow = lastRow,
            lastRowEndPx = lastEnd,
            spacingPx = 10f,
            beforePaddingPx = 16f,
            afterPaddingPx = 16f,
            viewportPx = 1000f,
            atStart = atStart,
            atEnd = atEnd
        )

    @Test
    fun lazyMetrics_exactForUniformRows() {
        // Scrolled 1150 px: row 10 starts at 10 * 110 = 1100, so it sits 50 px above the content start.
        val m = listMetrics(firstRow = 10, firstStart = -50f, lastRow = 19, lastEnd = 1040f)
        assertNotNull(m)
        m!!
        assertEquals(110f, m.rowStridePx, eps)
        assertEquals(16f + 50 * 110f - 10f + 16f, m.contentPx, eps)
        assertEquals(1150f, m.scrollPx, eps)
    }

    @Test
    fun lazyMetrics_pinsToEnds() {
        val top = listMetrics(firstRow = 0, firstStart = 0f, lastRow = 8, lastEnd = 980f, atStart = true)!!
        assertEquals(0f, top.scrollPx, eps)
        val bottom = listMetrics(firstRow = 41, firstStart = -30f, lastRow = 49, lastEnd = 960f, atEnd = true)!!
        assertEquals(bottom.maxScrollPx, bottom.scrollPx, eps)
    }

    @Test
    fun lazyMetrics_staysScrollableWhenListCanScrollDespiteLowEstimate() {
        // Visible rows are much shorter than the rest: the estimate says it fits, the list says it doesn't.
        val m = ScrollbarMath.lazyMetrics(3, 0, 0f, 2, 90f, 0f, 0f, 0f, 1000f, atStart = true, atEnd = false)!!
        assertTrue(m.isScrollable)
    }

    @Test
    fun lazyMetrics_notScrollableWhenEverythingFits() {
        val m = ScrollbarMath.lazyMetrics(3, 0, 0f, 2, 330f, 10f, 16f, 16f, 1000f, atStart = true, atEnd = true)!!
        assertFalse(m.isScrollable)
    }

    @Test
    fun lazyMetrics_nullWithoutVisibleRows() {
        assertNull(ScrollbarMath.lazyMetrics(0, 0, 0f, 0, 0f, 0f, 0f, 0f, 1000f, true, true))
        assertNull(ScrollbarMath.lazyMetrics(10, 5, 0f, 4, 100f, 0f, 0f, 0f, 1000f, false, false))
        assertNull(ScrollbarMath.lazyMetrics(10, 0, 0f, 0, 100f, 0f, 0f, 0f, 0f, false, false))
    }

    @Test
    fun lazyScrollTarget_splitsIntoRowAndOffset() {
        assertEquals(0 to 0, ScrollbarMath.lazyScrollTarget(0f, 110f, 50))
        assertEquals(10 to 50, ScrollbarMath.lazyScrollTarget(1150f, 110f, 50))
        // Beyond the last row: clamp to the last row, the list clamps the offset itself.
        assertEquals(49, ScrollbarMath.lazyScrollTarget(100_000f, 110f, 50).first)
        assertEquals(0 to 0, ScrollbarMath.lazyScrollTarget(500f, 0f, 50))
        assertEquals(0 to 0, ScrollbarMath.lazyScrollTarget(500f, 110f, 0))
    }

    @Test
    fun lazyScrollTarget_roundTripsWithLazyMetrics() {
        val m = listMetrics(firstRow = 10, firstStart = -50f, lastRow = 19, lastEnd = 1040f)!!
        val (row, offset) = ScrollbarMath.lazyScrollTarget(m.scrollPx, m.rowStridePx, 50)
        assertEquals(10, row)
        assertEquals(50, offset)
    }

    @Test
    fun gridRowStarts_photosFillRowsAndNotesTakeWholeRow() {
        // P P P P N P P N N P  with 3 columns
        val spans = listOf(1, 1, 1, 1, 3, 1, 1, 3, 3, 1)
        assertEquals(listOf(0, 3, 4, 5, 7, 8, 9), ScrollbarMath.gridRowStarts(spans, 3))
    }

    @Test
    fun gridRowStarts_uniformGrid() {
        assertEquals(listOf(0, 3, 6), ScrollbarMath.gridRowStarts(List(7) { 1 }, 3))
        assertEquals(emptyList<Int>(), ScrollbarMath.gridRowStarts(emptyList(), 3))
        assertEquals(emptyList<Int>(), ScrollbarMath.gridRowStarts(listOf(1, 1), 0))
    }

    @Test
    fun gridRowStarts_clampsOversizedSpans() {
        assertEquals(listOf(0, 1, 2), ScrollbarMath.gridRowStarts(listOf(5, 1, 0), 1))
    }
}
