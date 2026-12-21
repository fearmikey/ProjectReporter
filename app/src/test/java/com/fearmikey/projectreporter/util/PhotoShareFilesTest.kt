package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.util.PhotoShareFiles.ShareSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class PhotoShareFilesTest {

    private fun localMillis(text: String): Long =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(text)!!.time

    @Test
    fun photoIdsInSelection_keepsPhotosAndIgnoresNotes() {
        val ids = PhotoShareFiles.photoIdsInSelection(listOf("photo_12", "note_3", "photo_7", "note_12"))
        assertEquals(listOf(12L, 7L), ids.toList())
    }

    @Test
    fun photoIdsInSelection_ignoresMalformedIdsAndEmptySelection() {
        assertEquals(emptySet<Long>(), PhotoShareFiles.photoIdsInSelection(emptyList()))
        assertEquals(emptySet<Long>(), PhotoShareFiles.photoIdsInSelection(listOf("note_1", "note_2")))
        assertEquals(setOf(5L), PhotoShareFiles.photoIdsInSelection(listOf("photo_", "photo_x", "photos_4", "5", "photo_5")))
    }

    @Test
    fun shareFileNames_useProjectNameCaptureTimeAndStoredExtension() {
        val ts = localMillis("2026-12-10 14:30:05")
        val names = PhotoShareFiles.shareFileNames(
            listOf(
                ShareSource("Bridge Inspection", ts, "1733850000000.jpg"),
                ShareSource("Bridge Inspection", localMillis("2026-12-11 08:00:00"), "import_1.PNG"),
                ShareSource("", ts, "no_extension")
            )
        )
        assertEquals(
            listOf("Bridge_Inspection_20261210_143005.jpg", "Bridge_Inspection_20261211_080000.png", "Photo_20261210_143005.jpg"),
            names
        )
    }

    @Test
    fun shareFileNames_makeSameSecondPhotosUnique() {
        val ts = localMillis("2026-12-10 14:30:05")
        val names = PhotoShareFiles.shareFileNames(
            listOf(
                ShareSource("Roof", ts, "a.jpg"),
                ShareSource("Roof", ts, "b.jpg"),
                ShareSource("Roof", ts, "c.png"),
                ShareSource("Roof", ts, "d.jpg")
            )
        )
        assertEquals(
            listOf("Roof_20261210_143005.jpg", "Roof_20261210_143005_2.jpg", "Roof_20261210_143005.png", "Roof_20261210_143005_3.jpg"),
            names
        )
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun shareMimeType_isCommonTypeOrImageWildcard() {
        assertEquals("image/jpeg", PhotoShareFiles.shareMimeType(listOf("a.jpg")))
        assertEquals("image/jpeg", PhotoShareFiles.shareMimeType(listOf("a.jpg", "b.JPG", "c.jpeg")))
        assertEquals("image/png", PhotoShareFiles.shareMimeType(listOf("a.png", "b.png")))
        assertEquals("image/*", PhotoShareFiles.shareMimeType(listOf("a.jpg", "b.png")))
        assertEquals("image/*", PhotoShareFiles.shareMimeType(emptyList()))
    }

    @Test
    fun gallerySaveMessage_countsSavedAndFailedPhotos() {
        assertEquals("1 photo saved to Pictures/ProjectReporter", PhotoShareFiles.gallerySaveMessage(1, 0))
        assertEquals("3 photos saved to Pictures/ProjectReporter", PhotoShareFiles.gallerySaveMessage(3, 0))
        assertEquals("2 photos saved to Pictures/ProjectReporter, 1 couldn't be saved", PhotoShareFiles.gallerySaveMessage(2, 1))
        assertEquals("Couldn't save the photo to the gallery", PhotoShareFiles.gallerySaveMessage(0, 1))
        assertEquals("Couldn't save the photos to the gallery", PhotoShareFiles.gallerySaveMessage(0, 4))
    }
}
