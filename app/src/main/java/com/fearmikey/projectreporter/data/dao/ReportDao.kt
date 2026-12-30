package com.fearmikey.projectreporter.data.dao

import androidx.room.*
import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProfileEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("SELECT * FROM projects WHERE isDeleted = 0 ORDER BY timestamp DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE projectId = :projectId AND isDeleted = 0")
    fun getProjectById(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE projectId = :projectId AND isDeleted = 0")
    suspend fun getProjectByIdDirect(projectId: String): ProjectEntity?

    /** True if any project (active or in the Recycle Bin) uses this id. */
    @Query("SELECT EXISTS(SELECT 1 FROM projects WHERE projectId = :projectId)")
    suspend fun projectIdInUse(projectId: String): Boolean

    @Query("UPDATE projects SET projectId = :newId, projectName = :newName, engineerName = :newEngineer, engineerPhone = :engineerPhone, clientCompany = :clientCompany, poc = :poc, phoneNumber = :phoneNumber, notes = :notes WHERE projectId = :oldId")
    suspend fun updateProjectDetails(oldId: String, newId: String, newName: String, newEngineer: String, engineerPhone: String, clientCompany: String, poc: String, phoneNumber: String, notes: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoEntity)

    @Update
    suspend fun updatePhoto(photo: PhotoEntity)

    @Query("SELECT * FROM photos WHERE projectId = :projectId AND isDeleted = 0 ORDER BY photoId ASC")
    fun getPhotosForProject(projectId: String): Flow<List<PhotoEntity>>

    @Delete
    suspend fun deletePhotoPermanently(photo: PhotoEntity)

    // Notes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("SELECT * FROM notes WHERE projectId = :projectId AND isDeleted = 0 ORDER BY timestamp DESC")
    fun getNotesForProject(projectId: String): Flow<List<NoteEntity>>

    @Delete
    suspend fun deleteNotePermanently(note: NoteEntity)

    // Profile
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity)

    @Query("SELECT * FROM profile WHERE id = 0")
    suspend fun getProfile(): ProfileEntity?

    @Query("SELECT * FROM profile WHERE id = 0")
    fun getProfileFlow(): Flow<ProfileEntity?>

    // Recycle Bin Queries
    @Query("SELECT * FROM photos WHERE isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedPhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM projects WHERE isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM photos WHERE projectId = :projectId AND isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedPhotosForProject(projectId: String): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM notes WHERE projectId = :projectId AND isDeleted = 1 ORDER BY deletedTimestamp DESC")
    fun getDeletedNotesForProject(projectId: String): Flow<List<NoteEntity>>

    @Query("DELETE FROM photos WHERE projectId = :projectId AND isDeleted = 1")
    suspend fun purgeDeletedPhotosForProject(projectId: String)

    @Query("DELETE FROM notes WHERE projectId = :projectId AND isDeleted = 1")
    suspend fun purgeDeletedNotesForProject(projectId: String)

    @Query("DELETE FROM photos WHERE isDeleted = 1 AND deletedTimestamp < :threshold")
    suspend fun purgeDeletedPhotos(threshold: Long)

    @Query("DELETE FROM notes WHERE isDeleted = 1 AND deletedTimestamp < :threshold")
    suspend fun purgeDeletedNotes(threshold: Long)

    @Query("DELETE FROM projects WHERE isDeleted = 1 AND deletedTimestamp < :threshold")
    suspend fun purgeDeletedProjects(threshold: Long)
    
    @Delete
    suspend fun deleteProjectPermanently(project: ProjectEntity)

    // --- Photo file cleanup (rows about to be deleted for good) ---

    /** Every photo of a project, active or in the Recycle Bin. */
    @Query("SELECT * FROM photos WHERE projectId = :projectId")
    suspend fun getAllPhotosForProjectDirect(projectId: String): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE projectId = :projectId AND isDeleted = 1")
    suspend fun getDeletedPhotosForProjectDirect(projectId: String): List<PhotoEntity>

    /** Photos [purgeDeletedPhotos] and [purgeDeletedProjects] (via cascade) would remove. */
    @Query(
        "SELECT * FROM photos WHERE (isDeleted = 1 AND deletedTimestamp < :threshold) " +
            "OR projectId IN (SELECT projectId FROM projects WHERE isDeleted = 1 AND deletedTimestamp < :threshold)"
    )
    suspend fun getPhotosToPurge(threshold: Long): List<PhotoEntity>

    @Query("SELECT COUNT(*) FROM photos WHERE imageUri = :imageUri")
    suspend fun countPhotosWithUri(imageUri: String): Int

    // --- Backup restore (merge: never replaces existing rows) ---

    @Query("SELECT projectId FROM projects")
    suspend fun getAllProjectIds(): List<String>

    @Query("SELECT * FROM photos")
    suspend fun getAllPhotosDirect(): List<PhotoEntity>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesDirect(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProjectIfAbsent(project: ProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewPhoto(photo: PhotoEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewNote(note: NoteEntity): Long

    @Query("UPDATE photos SET imageUri = :imageUri WHERE photoId = :photoId")
    suspend fun updatePhotoUri(photoId: Long, imageUri: String)

    /**
     * Adds restored rows in one transaction. Projects that already exist are left untouched
     * (IGNORE, so no REPLACE and no cascade delete of their photos and notes).
     */
    @Transaction
    suspend fun applyRestore(
        projects: List<ProjectEntity>,
        photos: List<PhotoEntity>,
        notes: List<NoteEntity>,
        photoUriRepairs: Map<Long, String>
    ) {
        projects.forEach { insertProjectIfAbsent(it) }
        photos.forEach { insertNewPhoto(it) }
        notes.forEach { insertNewNote(it) }
        photoUriRepairs.forEach { (id, uri) -> updatePhotoUri(id, uri) }
    }
}
