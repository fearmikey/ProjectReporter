package com.fearmikey.projectreporter.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoViewerLogicTest {

    private val eps = 0.01f

    @Test
    fun counterShowsPositionOutOfTotal() {
        assertEquals("14 of 60", PhotoViewerLogic.counterLabel(13, 60))
        assertEquals("1 of 2", PhotoViewerLogic.counterLabel(0, 2))
        // A single photo has nothing to count; out-of-range pages show nothing.
        assertEquals("", PhotoViewerLogic.counterLabel(0, 1))
        assertEquals("", PhotoViewerLogic.counterLabel(5, 3))
    }

    @Test
    fun opensAtTheTappedPhoto() {
        val ids = listOf(30L, 20L, 10L)
        assertEquals(1, PhotoViewerLogic.pageFor(ids, 20L))
        assertEquals(0, PhotoViewerLogic.pageFor(ids, 99L))
        assertEquals(0, PhotoViewerLogic.pageFor(ids, null))
    }

    @Test
    fun deleteMovesToTheNextPhotoThenThePreviousThenCloses() {
        val ids = listOf(1L, 2L, 3L)
        assertEquals(3L, PhotoViewerLogic.neighborAfterDelete(ids, 2L))
        assertEquals(2L, PhotoViewerLogic.neighborAfterDelete(ids, 1L))
        // The last photo: go back one.
        assertEquals(2L, PhotoViewerLogic.neighborAfterDelete(ids, 3L))
        // Nothing left: the viewer closes.
        assertNull(PhotoViewerLogic.neighborAfterDelete(listOf(7L), 7L))
        // Unknown id: fall back to the first photo.
        assertEquals(1L, PhotoViewerLogic.neighborAfterDelete(ids, 42L))
    }

    @Test
    fun swipingIsOffWhileZoomedOrEditing() {
        assertTrue(PhotoViewerLogic.canSwipe(isEditing = false, isZoomed = false, count = 5))
        assertFalse(PhotoViewerLogic.canSwipe(isEditing = true, isZoomed = false, count = 5))
        assertFalse(PhotoViewerLogic.canSwipe(isEditing = false, isZoomed = true, count = 5))
        assertFalse(PhotoViewerLogic.canSwipe(isEditing = false, isZoomed = false, count = 1))
    }

    @Test
    fun pinchZoomsAndClampsPan() {
        val z = PhotoZoom.NONE.transform(panX = 0f, panY = 0f, zoom = 2f, width = 1000f, height = 2000f)
        assertEquals(2f, z.scale, eps)
        assertTrue(z.isZoomed)
        // At 2x the image may move half its size each way, no further.
        val panned = z.transform(panX = 5000f, panY = -5000f, zoom = 1f, width = 1000f, height = 2000f)
        assertEquals(500f, panned.offsetX, eps)
        assertEquals(-1000f, panned.offsetY, eps)
        // Never beyond 5x, and pinching back below 1x resets to fit.
        assertEquals(5f, z.transform(0f, 0f, 10f, 1000f, 2000f).scale, eps)
        assertEquals(PhotoZoom.NONE, panned.transform(0f, 0f, 0.3f, 1000f, 2000f))
    }

    @Test
    fun panAtFitDoesNothing() {
        assertEquals(PhotoZoom.NONE, PhotoZoom.NONE.transform(300f, 0f, 1f, 1000f, 2000f))
    }

    @Test
    fun doubleTapZoomsOnThePointAndBack() {
        val z = PhotoZoom.NONE.doubleTap(tapX = 250f, tapY = 1000f, width = 1000f, height = 2000f)
        assertEquals(PhotoZoom.DOUBLE_TAP_SCALE, z.scale, eps)
        // The tapped point (left of center) moves toward the center: positive x offset.
        assertEquals(375f, z.offsetX, eps)
        assertEquals(0f, z.offsetY, eps)
        assertEquals(PhotoZoom.NONE, z.doubleTap(250f, 1000f, 1000f, 2000f))
    }

    @Test
    fun nanPositionNeverReachesTheOffset() {
        val z = PhotoZoom.NONE.transform(Float.NaN, Float.NaN, 2f, 1000f, 2000f)
        assertEquals(0f, z.offsetX, eps)
        assertEquals(0f, z.offsetY, eps)
    }
}
