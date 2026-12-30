package com.fearmikey.projectreporter.ui.component

import kotlin.math.max

/**
 * Pure rules for the swipeable photo viewer (no Compose or Android types, so JVM tests cover
 * them). Pages are identified by photo id; the viewer shows the report's photos in the same
 * order as the report grid, notes left out.
 */
object PhotoViewerLogic {

    /** Top bar counter, e.g. "14 of 60"; empty for a single photo (nothing to count). */
    fun counterLabel(index: Int, count: Int): String =
        if (count <= 1 || index !in 0 until count) "" else "${index + 1} of $count"

    /** Page to open for [photoId], or the first page when it isn't in [ids]. */
    fun pageFor(ids: List<Long>, photoId: Long?): Int = ids.indexOf(photoId).coerceAtLeast(0)

    /**
     * Photo to show after [deletedId] leaves the list: the next one (it slides into the same
     * page), the previous one when the last photo was deleted, or null when none are left.
     */
    fun neighborAfterDelete(ids: List<Long>, deletedId: Long): Long? {
        val index = ids.indexOf(deletedId)
        if (index < 0) return ids.firstOrNull()
        return ids.getOrNull(index + 1) ?: ids.getOrNull(index - 1)
    }

    /** Swiping to another photo is off while the photo is zoomed in or its note is being edited. */
    fun canSwipe(isEditing: Boolean, isZoomed: Boolean, count: Int): Boolean =
        !isEditing && !isZoomed && count > 1
}

/**
 * Zoom and pan of the photo on the current page, in pixels of the image area. Pan is clamped
 * so the scaled image always covers the area's center (no empty band at the edges).
 */
data class PhotoZoom(val scale: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {

    val isZoomed: Boolean get() = scale > 1f

    /** Applies one pinch / pan step ([zoom] is the factor of this step, 1 = unchanged). */
    fun transform(panX: Float, panY: Float, zoom: Float, width: Float, height: Float): PhotoZoom {
        val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
        if (newScale <= 1f) return NONE
        return clamped(newScale, offsetX + panX, offsetY + panY, width, height)
    }

    /** Double tap: back to fit when zoomed, else zoom in on the tapped point. */
    fun doubleTap(tapX: Float, tapY: Float, width: Float, height: Float): PhotoZoom {
        if (isZoomed) return NONE
        val target = DOUBLE_TAP_SCALE
        return clamped(target, (width / 2f - tapX) * (target - 1f), (height / 2f - tapY) * (target - 1f), width, height)
    }

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 5f
        const val DOUBLE_TAP_SCALE = 2.5f
        val NONE = PhotoZoom()

        private fun clamped(s: Float, x: Float, y: Float, width: Float, height: Float): PhotoZoom {
            val maxX = max(0f, width * (s - 1f) / 2f)
            val maxY = max(0f, height * (s - 1f) / 2f)
            // NaN (e.g. from an unspecified pointer position) must never reach the layer.
            val safeX = if (x.isNaN()) 0f else x.coerceIn(-maxX, maxX)
            val safeY = if (y.isNaN()) 0f else y.coerceIn(-maxY, maxY)
            return PhotoZoom(s, safeX, safeY)
        }
    }
}
