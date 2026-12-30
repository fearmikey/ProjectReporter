package com.fearmikey.projectreporter.ui.screen

import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerPhotosTest {

    private fun photo(id: Long, time: Long) =
        PhotoEntity(photoId = id, projectId = "p", imageUri = "file:///p$id.jpg", timestampOverlay = "", timestamp = time, annotation = "")

    private fun note(id: Long, time: Long) = NoteEntity(noteId = id, projectId = "p", content = "n$id", timestamp = time)

    @Test
    fun viewerPagesFollowTheGridAndSkipNotes() {
        val photos = listOf(photo(1, 100), photo(2, 400), photo(3, 300), photo(4, 300))
        val notes = listOf(note(1, 350), note(2, 50))
        val grid = reportGridItems(photos, notes)
        // Grid: newest first, notes mixed in.
        assertEquals(
            listOf("photo_2", "note_1", "photo_3", "photo_4", "photo_1", "note_2"),
            grid.map { it.id }
        )
        // Viewer: the same photos in the same order, notes left out (equal times keep grid order).
        assertEquals(listOf(2L, 3L, 4L, 1L), viewerPhotos(grid).map { it.photoId })
    }

    @Test
    fun noPhotosMeansNothingToSwipe() {
        assertEquals(emptyList<PhotoEntity>(), viewerPhotos(reportGridItems(emptyList(), listOf(note(1, 1)))))
    }
}
