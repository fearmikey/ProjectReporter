package com.fearmikey.projectreporter.data.repository

import com.fearmikey.projectreporter.data.dao.ReportDao
import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProfileEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface ReportRepository {
    fun getAllProjects(): Flow<List<ProjectEntity>>
    fun getProjectById(projectId: String): Flow<ProjectEntity?>
    suspend fun getProjectByIdDirect(projectId: String): ProjectEntity?
    /** True if the id is used by an active project or one in the Recycle Bin. */
    suspend fun isProjectIdInUse(projectId: String): Boolean
    suspend fun updateProjectDetails(oldId: String, newId: String, newName: String, newEngineer: String, engineerPhone: String, clientCompany: String, poc: String, phoneNumber: String, notes: String): Boolean
    suspend fun insertProject(project: ProjectEntity)
    suspend fun softDeleteProject(project: ProjectEntity)
    suspend fun restoreProject(project: ProjectEntity)
    suspend fun deleteProjectPermanently(project: ProjectEntity)
    
    fun getPhotosForProject(projectId: String): Flow<List<PhotoEntity>>
    suspend fun insertPhoto(photo: PhotoEntity)
    suspend fun updatePhoto(photo: PhotoEntity)
    suspend fun softDeletePhoto(photo: PhotoEntity)
    suspend fun restorePhoto(photo: PhotoEntity)
    suspend fun deletePhotoPermanently(photo: PhotoEntity)
    
    // Notes
    fun getNotesForProject(projectId: String): Flow<List<NoteEntity>>
    suspend fun insertNote(note: NoteEntity)
    suspend fun updateNote(note: NoteEntity)
    suspend fun softDeleteNote(note: NoteEntity)
    suspend fun restoreNote(note: NoteEntity)
    suspend fun deleteNotePermanently(note: NoteEntity)
    
    // Profile
    suspend fun getProfile(): ProfileEntity?
    fun getProfileFlow(): Flow<ProfileEntity?>
    suspend fun insertProfile(profile: ProfileEntity)

    // Recycle Bin
    fun getDeletedPhotos(): Flow<List<PhotoEntity>>
    fun getDeletedNotes(): Flow<List<NoteEntity>>
    fun getDeletedProjects(): Flow<List<ProjectEntity>>
    suspend fun purgeOldDeletedItems(threshold: Long)

    // Per-project Recycle Bin
    fun getDeletedPhotosForProject(projectId: String): Flow<List<PhotoEntity>>
    fun getDeletedNotesForProject(projectId: String): Flow<List<NoteEntity>>
    suspend fun purgeDeletedItemsForProject(projectId: String)

    // Backup restore (adds missing rows only; see BackupMerge)
    suspend fun getAllProjectIds(): Set<String>
    suspend fun getAllPhotosDirect(): List<PhotoEntity>
    suspend fun getAllNotesDirect(): List<NoteEntity>
    suspend fun applyRestore(
        projects: List<ProjectEntity>,
        photos: List<PhotoEntity>,
        notes: List<NoteEntity>,
        photoUriRepairs: Map<Long, String>
    )
}

@Singleton
class ReportRepositoryImpl @Inject constructor(
    private val reportDao: ReportDao,
    private val photoFiles: PhotoFileStore
) : ReportRepository {
    override fun getAllProjects(): Flow<List<ProjectEntity>> = reportDao.getAllProjects()

    override fun getProjectById(projectId: String): Flow<ProjectEntity?> =
        reportDao.getProjectById(projectId)

    override suspend fun getProjectByIdDirect(projectId: String): ProjectEntity? =
        reportDao.getProjectByIdDirect(projectId)

    override suspend fun isProjectIdInUse(projectId: String): Boolean =
        reportDao.projectIdInUse(projectId)

    override suspend fun updateProjectDetails(oldId: String, newId: String, newName: String, newEngineer: String, engineerPhone: String, clientCompany: String, poc: String, phoneNumber: String, notes: String): Boolean {
        // Include projects in the Recycle Bin: their ids are still taken (primary key).
        if (oldId != newId && reportDao.projectIdInUse(newId)) {
            return false
        }
        reportDao.updateProjectDetails(oldId, newId, newName, newEngineer, engineerPhone, clientCompany, poc, phoneNumber, notes)
        return true
    }

    override suspend fun insertProject(project: ProjectEntity) =
        reportDao.insertProject(project)

    override suspend fun softDeleteProject(project: ProjectEntity) =
        reportDao.updateProject(project.copy(isDeleted = true, deletedTimestamp = System.currentTimeMillis()))

    override suspend fun restoreProject(project: ProjectEntity) =
        reportDao.updateProject(project.copy(isDeleted = false, deletedTimestamp = null))

    override suspend fun deleteProjectPermanently(project: ProjectEntity) {
        // The delete cascades to every photo of the project, so collect their files first.
        val photos = reportDao.getAllPhotosForProjectDirect(project.projectId)
        reportDao.deleteProjectPermanently(project)
        deleteFilesOf(photos)
    }

    override fun getPhotosForProject(projectId: String): Flow<List<PhotoEntity>> =
        reportDao.getPhotosForProject(projectId)

    override suspend fun insertPhoto(photo: PhotoEntity) =
        reportDao.insertPhoto(photo)

    override suspend fun updatePhoto(photo: PhotoEntity) =
        reportDao.updatePhoto(photo)

    override suspend fun softDeletePhoto(photo: PhotoEntity) =
        reportDao.updatePhoto(photo.copy(isDeleted = true, deletedTimestamp = System.currentTimeMillis()))

    override suspend fun restorePhoto(photo: PhotoEntity) =
        reportDao.updatePhoto(photo.copy(isDeleted = false, deletedTimestamp = null))

    override suspend fun deletePhotoPermanently(photo: PhotoEntity) {
        reportDao.deletePhotoPermanently(photo)
        deleteFilesOf(listOf(photo))
    }

    override fun getNotesForProject(projectId: String): Flow<List<NoteEntity>> =
        reportDao.getNotesForProject(projectId)

    override suspend fun insertNote(note: NoteEntity) =
        reportDao.insertNote(note)

    override suspend fun updateNote(note: NoteEntity) =
        reportDao.updateNote(note)

    override suspend fun softDeleteNote(note: NoteEntity) =
        reportDao.updateNote(note.copy(isDeleted = true, deletedTimestamp = System.currentTimeMillis()))

    override suspend fun restoreNote(note: NoteEntity) =
        reportDao.updateNote(note.copy(isDeleted = false, deletedTimestamp = null))

    override suspend fun deleteNotePermanently(note: NoteEntity) =
        reportDao.deleteNotePermanently(note)

    override suspend fun getProfile(): ProfileEntity? =
        reportDao.getProfile()

    override fun getProfileFlow(): Flow<ProfileEntity?> =
        reportDao.getProfileFlow()

    override suspend fun insertProfile(profile: ProfileEntity) =
        reportDao.insertProfile(profile)

    override fun getDeletedPhotos(): Flow<List<PhotoEntity>> =
        reportDao.getDeletedPhotos()

    override fun getDeletedNotes(): Flow<List<NoteEntity>> =
        reportDao.getDeletedNotes()

    override fun getDeletedProjects(): Flow<List<ProjectEntity>> =
        reportDao.getDeletedProjects()

    override suspend fun purgeOldDeletedItems(threshold: Long) {
        val photos = reportDao.getPhotosToPurge(threshold)
        reportDao.purgeDeletedPhotos(threshold)
        reportDao.purgeDeletedNotes(threshold)
        reportDao.purgeDeletedProjects(threshold)
        deleteFilesOf(photos)
    }

    override fun getDeletedPhotosForProject(projectId: String): Flow<List<PhotoEntity>> =
        reportDao.getDeletedPhotosForProject(projectId)

    override fun getDeletedNotesForProject(projectId: String): Flow<List<NoteEntity>> =
        reportDao.getDeletedNotesForProject(projectId)

    override suspend fun purgeDeletedItemsForProject(projectId: String) {
        val photos = reportDao.getDeletedPhotosForProjectDirect(projectId)
        reportDao.purgeDeletedPhotosForProject(projectId)
        reportDao.purgeDeletedNotesForProject(projectId)
        deleteFilesOf(photos)
    }

    /**
     * Deletes the image files of photo rows that were just removed for good. A file still
     * referenced by another row is kept.
     */
    private suspend fun deleteFilesOf(photos: List<PhotoEntity>) {
        photos.map { it.imageUri }.distinct().forEach { uri ->
            if (uri.isNotBlank() && reportDao.countPhotosWithUri(uri) == 0) {
                photoFiles.deletePhotoFile(uri)
            }
        }
    }

    override suspend fun getAllProjectIds(): Set<String> = reportDao.getAllProjectIds().toSet()

    override suspend fun getAllPhotosDirect(): List<PhotoEntity> = reportDao.getAllPhotosDirect()

    override suspend fun getAllNotesDirect(): List<NoteEntity> = reportDao.getAllNotesDirect()

    override suspend fun applyRestore(
        projects: List<ProjectEntity>,
        photos: List<PhotoEntity>,
        notes: List<NoteEntity>,
        photoUriRepairs: Map<Long, String>
    ) = reportDao.applyRestore(projects, photos, notes, photoUriRepairs)
}
