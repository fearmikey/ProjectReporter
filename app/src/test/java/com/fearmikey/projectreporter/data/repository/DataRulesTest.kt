package com.fearmikey.projectreporter.data.repository

import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PhotoFilesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun fileUriInsideAppStorageIsDeletable() {
        val root = tmp.newFolder("files")
        val photo = File(root, "1798570763875.jpg").apply { writeText("x") }
        val found = PhotoFiles.appOwnedFile(photo.toURI().toString(), listOf(root))
        assertEquals(photo.canonicalFile, found)
        // Uri.fromFile style ("file:///...") and plain paths work too.
        assertEquals(photo.canonicalFile, PhotoFiles.appOwnedFile("file://" + photo.absolutePath, listOf(root)))
        assertEquals(photo.canonicalFile, PhotoFiles.appOwnedFile(photo.absolutePath, listOf(root)))
    }

    @Test
    fun encodedCharactersAreDecoded() {
        val root = tmp.newFolder("ext")
        val photo = File(root, "import 1.jpg").apply { writeText("x") }
        assertEquals(photo.canonicalFile, PhotoFiles.appOwnedFile("file://${root.absolutePath}/import%201.jpg", listOf(root)))
    }

    @Test
    fun filesOutsideAppStorageAndContentUrisAreNeverDeleted() {
        val root = tmp.newFolder("files")
        val outside = tmp.newFile("gallery.jpg")
        assertNull(PhotoFiles.appOwnedFile(outside.toURI().toString(), listOf(root)))
        assertNull(PhotoFiles.appOwnedFile("content://media/external/images/media/12", listOf(root)))
        assertNull(PhotoFiles.appOwnedFile("", listOf(root)))
        // Path tricks that leave the folder.
        assertNull(PhotoFiles.appOwnedFile("file://${root.absolutePath}/../gallery.jpg", listOf(root)))
        // A sibling folder whose name starts with the root's name.
        val sibling = File(root.parentFile, root.name + "2").apply { mkdirs() }
        assertNull(PhotoFiles.appOwnedFile(File(sibling, "a.jpg").absolutePath, listOf(root)))
        // The root itself.
        assertNull(PhotoFiles.appOwnedFile(root.absolutePath, listOf(root)))
    }
}

class NoteDraftsTest {

    private val note = NoteEntity(noteId = 4, projectId = "A", content = "saved", timestamp = 1)

    @Test
    fun keepsOnlyRealChanges() {
        assertFalse(NoteDrafts.shouldKeep("saved", "saved"))
        assertFalse(NoteDrafts.shouldKeep("   ", ""))
        assertTrue(NoteDrafts.shouldKeep("Shingles lifted on north slope", ""))
        // Clearing an existing note's text is a change worth keeping.
        assertTrue(NoteDrafts.shouldKeep("", "saved"))
    }

    @Test
    fun restoresIntoTheNoteItWasEditing() {
        val restore = NoteDrafts.restoreTarget(NoteDraft("A", 4, "saved + more"), "A", listOf(note))
        assertEquals(note, restore!!.note)
        assertEquals("saved + more", restore.content)
    }

    @Test
    fun newNoteDraftAndDeletedNoteReopenAsNewNote() {
        assertNull(NoteDrafts.restoreTarget(NoteDraft("A", null, "new"), "A", listOf(note))!!.note)
        assertNull(NoteDrafts.restoreTarget(NoteDraft("A", 99, "text"), "A", listOf(note))!!.note)
    }

    @Test
    fun draftOfAnotherProjectIsIgnored() {
        assertNull(NoteDrafts.restoreTarget(NoteDraft("B", null, "new"), "A", listOf(note)))
        assertNull(NoteDrafts.restoreTarget(null, "A", listOf(note)))
        assertFalse(NoteDrafts.isFor(NoteDraft("B", null, "x"), "A", null))
        assertTrue(NoteDrafts.isFor(NoteDraft("A", 4, "x"), "A", 4))
        assertFalse(NoteDrafts.isFor(NoteDraft("A", 4, "x"), "A", null))
    }
}

class PhotoTimeLabelTest {

    private fun photo(overlay: String, unknown: Boolean) = PhotoEntity(
        projectId = "A", imageUri = "", timestampOverlay = overlay, timestamp = 0, annotation = "", captureTimeUnknown = unknown
    )

    @Test
    fun labelSaysImportedWhenCaptureTimeIsUnknown() {
        assertEquals("Captured 2026-12-29 12:59:00", photo("2026-12-29 12:59:00", false).timeLabel)
        assertEquals("Imported 2026-12-29 12:59:00", photo("2026-12-29 12:59:00", true).timeLabel)
        assertEquals("", photo("", false).timeLabel)
    }
}
