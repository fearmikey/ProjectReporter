package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProfileEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import com.fearmikey.projectreporter.util.BackupMerge.IncomingPhoto
import com.fearmikey.projectreporter.util.BackupMerge.LocalPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergeTest {

    private fun project(id: String, name: String = "Roof $id", deleted: Boolean = false) =
        ProjectEntity(projectId = id, projectName = name, timestamp = 1_000L, engineerName = "Dale", isDeleted = deleted)

    private fun photo(id: Long, project: String, time: Long, annotation: String = "") =
        PhotoEntity(photoId = id, projectId = project, imageUri = "file:///x/$id.jpg", timestampOverlay = "t$time", timestamp = time, annotation = annotation)

    private fun note(id: Long, project: String, time: Long, content: String = "note $id") =
        NoteEntity(noteId = id, projectId = project, content = content, timestamp = time)

    private fun local(p: PhotoEntity, size: Long? = 100L, exists: Boolean = true) = LocalPhoto(p, exists, size)

    private fun incoming(p: PhotoEntity, size: Long? = 100L, entry: String? = "photos/photo_${p.photoId}_${p.timestamp}.jpg") =
        IncomingPhoto(p.copy(imageUri = ""), entry, size)

    @Test
    fun restoringOwnBackupAfterAddingDataChangesNothingAndKeepsNewItems() {
        // Backup taken with 2 photos + 1 note; since then a photo and a note were added.
        val backupPhotos = listOf(photo(1, "A", 10), photo(2, "A", 20))
        val backupNotes = listOf(note(1, "A", 15))
        val localPhotos = backupPhotos + photo(3, "A", 30)
        val localNotes = backupNotes + note(2, "A", 35)

        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = localPhotos.map { local(it) },
            localNotes = localNotes,
            projects = listOf(project("A")),
            photos = backupPhotos.map { incoming(it) },
            notes = backupNotes
        )

        assertTrue(plan.newProjects.isEmpty())
        assertTrue(plan.newPhotos.isEmpty())
        assertTrue(plan.newNotes.isEmpty())
        assertTrue(plan.photoRepairs.isEmpty())
        assertEquals(1, plan.keptProjects)
        assertEquals(2, plan.keptPhotos)
        assertEquals(1, plan.keptNotes)
        assertEquals(0, plan.skipped)
    }

    @Test
    fun existingProjectIsNeverReplacedEvenWhenBackupDiffers() {
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = listOf(project("A", name = "Old name from backup")),
            photos = emptyList(),
            notes = emptyList()
        )
        assertTrue(plan.newProjects.isEmpty())
        assertEquals(1, plan.keptProjects)
    }

    @Test
    fun projectInLocalRecycleBinStaysThere() {
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"), // "A" is in the Recycle Bin on the phone
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = listOf(project("A", deleted = false)),
            photos = emptyList(),
            notes = emptyList()
        )
        assertTrue(plan.newProjects.isEmpty())
    }

    @Test
    fun freshPhoneGetsEverythingWithOriginalIds() {
        val plan = BackupMerge.plan(
            localProjectIds = emptySet(),
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = listOf(project("A"), project("B")),
            photos = listOf(incoming(photo(5, "A", 10)), incoming(photo(6, "B", 20))),
            notes = listOf(note(7, "B", 30))
        )
        assertEquals(listOf("A", "B"), plan.newProjects.map { it.projectId })
        assertEquals(listOf(5L, 6L), plan.newPhotos.map { it.photo.photoId })
        assertEquals(listOf(7L), plan.newNotes.map { it.noteId })
        assertEquals(0, plan.keptPhotos + plan.keptNotes + plan.keptProjects)
    }

    @Test
    fun idCollidingWithDifferentLocalPhotoGetsNewIdInsteadOfReplacingIt() {
        // Phone was reset and has its own photo 1; backup's photo 1 is a different photo.
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A", "B"),
            localPhotos = listOf(local(photo(1, "B", 999))),
            localNotes = listOf(note(1, "B", 999)),
            projects = listOf(project("A")),
            photos = listOf(incoming(photo(1, "A", 10))),
            notes = listOf(note(1, "A", 10))
        )
        assertEquals(1, plan.newPhotos.size)
        assertEquals(0L, plan.newPhotos[0].photo.photoId)
        assertEquals(1, plan.newNotes.size)
        assertEquals(0L, plan.newNotes[0].noteId)
    }

    @Test
    fun samePhotoWithDifferentIdIsRecognizedByTimeAndSize() {
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = listOf(local(photo(42, "A", 10), size = 500)),
            localNotes = emptyList(),
            projects = listOf(project("A")),
            photos = listOf(incoming(photo(1, "A", 10), size = 500)),
            notes = emptyList()
        )
        assertTrue(plan.newPhotos.isEmpty())
        assertEquals(1, plan.keptPhotos)
    }

    @Test
    fun differentPhotosTakenInTheSameSecondAreBothKept() {
        // Imported burst: same EXIF second, different files.
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = listOf(local(photo(1, "A", 10), size = 500)),
            localNotes = emptyList(),
            projects = listOf(project("A")),
            photos = listOf(incoming(photo(1, "A", 10), size = 500), incoming(photo(2, "A", 10), size = 777)),
            notes = emptyList()
        )
        assertEquals(1, plan.keptPhotos)
        assertEquals(listOf(2L), plan.newPhotos.map { it.photo.photoId })
    }

    @Test
    fun photoWhoseFileWentMissingIsRepairedNotDuplicated() {
        val lost = photo(1, "A", 10)
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = listOf(local(lost, size = null, exists = false)),
            localNotes = emptyList(),
            projects = listOf(project("A")),
            photos = listOf(incoming(lost)),
            notes = emptyList()
        )
        assertTrue(plan.newPhotos.isEmpty())
        assertEquals(1, plan.photoRepairs.size)
        assertEquals(1L, plan.photoRepairs[0].first.photoId)
    }

    @Test
    fun noteEditedOnPhoneSinceBackupKeepsPhoneText() {
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = emptyList(),
            localNotes = listOf(note(1, "A", 15, content = "edited today")),
            projects = listOf(project("A")),
            photos = emptyList(),
            notes = listOf(note(1, "A", 15, content = "old text"))
        )
        assertTrue(plan.newNotes.isEmpty())
        assertEquals(1, plan.keptNotes)
    }

    @Test
    fun deletedItemsAreRestoredWithTheirRecycleBinState() {
        val binned = photo(9, "A", 10).copy(isDeleted = true, deletedTimestamp = 50)
        val plan = BackupMerge.plan(
            localProjectIds = emptySet(),
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = listOf(project("A")),
            photos = listOf(incoming(binned)),
            notes = emptyList()
        )
        assertTrue(plan.newPhotos.single().photo.isDeleted)
        assertEquals(50L, plan.newPhotos.single().photo.deletedTimestamp)
    }

    @Test
    fun orphansAndPhotosWithoutFilesAreSkipped() {
        val plan = BackupMerge.plan(
            localProjectIds = setOf("A"),
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = emptyList(),
            photos = listOf(incoming(photo(1, "GONE", 10)), incoming(photo(2, "A", 20), entry = null, size = null)),
            notes = listOf(note(1, "GONE", 10))
        )
        assertTrue(plan.newPhotos.isEmpty())
        assertTrue(plan.newNotes.isEmpty())
        assertEquals(3, plan.skipped)
    }

    @Test
    fun duplicateIdsInsideTheBackupDontCollide() {
        val plan = BackupMerge.plan(
            localProjectIds = emptySet(),
            localPhotos = emptyList(),
            localNotes = emptyList(),
            projects = listOf(project("A"), project("A")),
            photos = listOf(incoming(photo(1, "A", 10)), incoming(photo(1, "A", 20))),
            notes = emptyList()
        )
        assertEquals(1, plan.newProjects.size)
        assertEquals(listOf(1L, 0L), plan.newPhotos.map { it.photo.photoId })
    }

    @Test
    fun profileOnlyFillsBlankFields() {
        val local = ProfileEntity(engineerName = "Dale K", engineerPhone = "", company = "Kowalski Roofing", role = "")
        val backup = ProfileEntity(engineerName = "Old Name", engineerPhone = "815-555-0142", company = "Old Co", role = "Owner")
        val merged = BackupMerge.mergeProfile(local, backup)!!
        assertEquals("Dale K", merged.engineerName)
        assertEquals("815-555-0142", merged.engineerPhone)
        assertEquals("Kowalski Roofing", merged.company)
        assertEquals("Owner", merged.role)
    }

    @Test
    fun profileUnchangedWhenAlreadyComplete() {
        val local = ProfileEntity(engineerName = "Dale", engineerPhone = "1", company = "C", role = "R")
        assertNull(BackupMerge.mergeProfile(local, local.copy(engineerName = "Other")))
        assertNull(BackupMerge.mergeProfile(local, null))
    }

    @Test
    fun profileTakenFromBackupWhenPhoneHasNone() {
        val backup = ProfileEntity(id = 3, engineerName = "Dale")
        assertEquals(0, BackupMerge.mergeProfile(null, backup)!!.id)
        assertNull(BackupMerge.mergeProfile(null, ProfileEntity(engineerName = "")))
    }
}
