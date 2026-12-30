package com.fearmikey.projectreporter

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fearmikey.projectreporter.data.db.ReportDatabase
import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import com.fearmikey.projectreporter.data.repository.AppPhotoFileStore
import com.fearmikey.projectreporter.data.repository.ReportRepositoryImpl
import com.fearmikey.projectreporter.data.repository.SettingsRepository
import com.fearmikey.projectreporter.util.BackupService
import com.fearmikey.projectreporter.util.NotABackupException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Backup -> add a photo and a note -> restore, against a real Room database and real files.
 * Also covers deleting photo files for good (Recycle Bin purge paths).
 */
@RunWith(AndroidJUnit4::class)
class BackupRestoreRoundTripTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: ReportDatabase
    private lateinit var repository: ReportRepositoryImpl
    private lateinit var backupService: BackupService
    private val photoDir get() = context.getExternalFilesDir(null) ?: context.filesDir
    private val createdFiles = mutableListOf<File>()
    private lateinit var filesBefore: Set<String>

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, ReportDatabase::class.java).build()
        repository = ReportRepositoryImpl(db.reportDao(), AppPhotoFileStore(context))
        backupService = BackupService(repository, SettingsRepository(context), context)
        filesBefore = photoDir.list().orEmpty().toSet()
    }

    @After
    fun tearDown() {
        db.close()
        createdFiles.forEach { it.delete() }
        // Remove anything a restore put in the photo folder during the test.
        photoDir.listFiles().orEmpty().filter { it.name !in filesBefore }.forEach { it.delete() }
    }

    private fun newPhotoFile(name: String, seed: Int): File =
        File(photoDir, name).apply { writeBytes(ByteArray(2048 + seed) { (it * seed).toByte() }) }.also { createdFiles += it }

    private fun photo(file: File, time: Long, note: String = "") = PhotoEntity(
        projectId = "P1", imageUri = android.net.Uri.fromFile(file).toString(),
        timestampOverlay = "2026-12-29", timestamp = time, annotation = note
    )

    private fun newFiles(): List<File> = photoDir.listFiles().orEmpty().filter { it.name !in filesBefore && it !in createdFiles }

    private fun backup(): ByteArray = runBlocking {
        val out = ByteArrayOutputStream()
        backupService.exportBackup(out).getOrThrow()
        out.toByteArray()
    }

    @Test
    fun restoreKeepsEverythingAddedSinceTheBackup() = runBlocking<Unit> {
        repository.insertProject(ProjectEntity("P1", "Patterson roof", 1000, "Dale"))
        val file1 = newPhotoFile("rt_1.jpg", 3)
        repository.insertPhoto(photo(file1, 2000, "ridge"))
        repository.insertNote(NoteEntity(projectId = "P1", content = "Flashing loose", timestamp = 3000))
        val zip = backup()

        // After the backup: one more photo and note, and the first note edited.
        val file2 = newPhotoFile("rt_2.jpg", 5)
        repository.insertPhoto(photo(file2, 4000, "valley"))
        repository.insertNote(NoteEntity(projectId = "P1", content = "Gutter bent", timestamp = 5000))
        val note1 = repository.getNotesForProject("P1").first().first { it.timestamp == 3000L }
        repository.updateNote(note1.copy(content = "Flashing loose - fixed"))

        val result = backupService.importBackup(ByteArrayInputStream(zip)).getOrThrow()

        assertEquals(0, result.projectsAdded + result.photosAdded + result.notesAdded)
        assertEquals(1, result.projectsKept)
        assertEquals(1, result.photosKept)
        assertEquals(1, result.notesKept)
        val photos = repository.getPhotosForProject("P1").first()
        assertEquals(listOf("ridge", "valley"), photos.map { it.annotation })
        val notes = repository.getNotesForProject("P1").first().map { it.content }.sorted()
        assertEquals(listOf("Flashing loose - fixed", "Gutter bent"), notes)
        assertTrue(file1.exists() && file2.exists())
        assertTrue("no photo copied again: ${newFiles()}", newFiles().isEmpty())
    }

    @Test
    fun restoreOnAnEmptyPhoneBringsBackIdenticalPhotosOnce() = runBlocking<Unit> {
        repository.insertProject(ProjectEntity("P1", "Patterson roof", 1000, "Dale"))
        val file1 = newPhotoFile("rt_3.jpg", 7)
        val bytes = file1.readBytes()
        repository.insertPhoto(photo(file1, 2000))
        repository.insertNote(NoteEntity(projectId = "P1", content = "n", timestamp = 3000))
        val zip = backup()

        // Deleting the project for good also deletes its photo file (A2).
        repository.deleteProjectPermanently(repository.getProjectByIdDirect("P1")!!)
        assertFalse(file1.exists())

        val first = backupService.importBackup(ByteArrayInputStream(zip)).getOrThrow()
        assertEquals(1, first.projectsAdded)
        assertEquals(1, first.photosAdded)
        assertEquals(1, first.notesAdded)
        val restored = repository.getPhotosForProject("P1").first().single()
        val restoredFile = File(android.net.Uri.parse(restored.imageUri).path!!)
        assertArrayEquals(bytes, restoredFile.readBytes())

        val second = backupService.importBackup(ByteArrayInputStream(zip)).getOrThrow()
        assertEquals(0, second.projectsAdded + second.photosAdded + second.notesAdded)
        assertEquals(1, repository.getPhotosForProject("P1").first().size)
        assertEquals(1, newFiles().size)
    }

    @Test
    fun otherFilesAreRefusedWithAFriendlyError() = runBlocking<Unit> {
        val notZip = backupService.importBackup(ByteArrayInputStream("hello, not a backup".toByteArray()))
        assertTrue(notZip.exceptionOrNull() is NotABackupException)

        val otherJson = backupService.importBackup(ByteArrayInputStream("{\"name\":\"x\"}".toByteArray()))
        assertTrue(otherJson.exceptionOrNull() is NotABackupException)

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { it.putNextEntry(ZipEntry("readme.txt")); it.write(1); it.closeEntry() }
        val otherZip = backupService.importBackup(ByteArrayInputStream(zipOut.toByteArray()))
        assertTrue(otherZip.exceptionOrNull() is NotABackupException)
    }

    @Test
    fun deletingPhotosForGoodDeletesTheirFiles() = runBlocking<Unit> {
        repository.insertProject(ProjectEntity("P1", "Patterson roof", 1000, "Dale"))
        val single = newPhotoFile("rt_del_1.jpg", 1)
        val binned = newPhotoFile("rt_del_2.jpg", 2)
        val old = newPhotoFile("rt_del_3.jpg", 4)
        val kept = newPhotoFile("rt_del_4.jpg", 6)
        repository.insertPhoto(photo(single, 1))
        repository.insertPhoto(photo(binned, 2))
        repository.insertPhoto(photo(old, 3))
        repository.insertPhoto(photo(kept, 4))
        val rows = repository.getPhotosForProject("P1").first().associateBy { it.timestamp }

        // Delete forever from the Recycle Bin.
        repository.softDeletePhoto(rows.getValue(1))
        repository.deletePhotoPermanently(repository.getDeletedPhotosForProject("P1").first().single())
        assertFalse(single.exists())

        // Empty this report's bin.
        repository.softDeletePhoto(rows.getValue(2))
        repository.purgeDeletedItemsForProject("P1")
        assertFalse(binned.exists())

        // 30-day purge: only the expired item goes.
        db.reportDao().updatePhoto(rows.getValue(3).copy(isDeleted = true, deletedTimestamp = 10))
        repository.purgeOldDeletedItems(threshold = 100)
        assertFalse(old.exists())
        assertTrue(kept.exists())
        assertEquals(1, repository.getPhotosForProject("P1").first().size)
    }

    @Test
    fun aFileSharedByAnotherRowOrOutsideTheAppIsKept() = runBlocking<Unit> {
        repository.insertProject(ProjectEntity("P1", "Patterson roof", 1000, "Dale"))
        val shared = newPhotoFile("rt_shared.jpg", 9)
        repository.insertPhoto(photo(shared, 1))
        repository.insertPhoto(photo(shared, 2))
        repository.insertPhoto(photo(shared, 3).copy(imageUri = "content://media/external/images/media/999999"))
        val rows = repository.getPhotosForProject("P1").first()
        repository.deletePhotoPermanently(rows.first { it.timestamp == 1L })
        assertTrue(shared.exists())
        repository.deletePhotoPermanently(rows.first { it.timestamp == 3L })
        repository.deletePhotoPermanently(rows.first { it.timestamp == 2L })
        assertFalse(shared.exists())
    }
}
