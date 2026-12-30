package com.fearmikey.projectreporter.ui.viewmodel

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import com.fearmikey.projectreporter.data.model.ExportFormat
import com.fearmikey.projectreporter.data.model.ExportOptions
import com.fearmikey.projectreporter.data.model.ReportBranding
import com.fearmikey.projectreporter.data.repository.NoteDraft
import com.fearmikey.projectreporter.data.repository.NoteDraftRestore
import com.fearmikey.projectreporter.data.repository.NoteDraftStore
import com.fearmikey.projectreporter.data.repository.NoteDrafts
import com.fearmikey.projectreporter.data.repository.ReportRepository
import com.fearmikey.projectreporter.data.repository.SettingsRepository
import com.fearmikey.projectreporter.util.ExportedReport
import com.fearmikey.projectreporter.util.PdfExportService
import com.fearmikey.projectreporter.util.ReportPageSize
import com.fearmikey.projectreporter.util.PhotoGalleryFiles
import com.fearmikey.projectreporter.util.PhotoGalleryService
import com.fearmikey.projectreporter.util.PhotoShareFiles
import com.fearmikey.projectreporter.util.PhotoShareService
import com.fearmikey.projectreporter.util.WordExportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val repository: ReportRepository,
    private val settingsRepository: SettingsRepository,
    private val pdfExportService: PdfExportService,
    private val wordExportService: WordExportService,
    private val notificationService: com.fearmikey.projectreporter.util.NotificationService,
    private val photoGalleryService: PhotoGalleryService,
    private val photoShareService: PhotoShareService,
    private val noteDraftStore: NoteDraftStore
) : ViewModel() {

    private val _projectId = MutableStateFlow<String?>(null)
    
    private val _pdfExportResult = MutableSharedFlow<Result<Unit>>()
    val pdfExportResult = _pdfExportResult.asSharedFlow()

    /** Reports saved to Downloads; the screen offers Share / Open in a snackbar. */
    private val _exportedReports = MutableSharedFlow<ExportedReport>()
    val exportedReports = _exportedReports.asSharedFlow()

    /** Short user-facing results of gallery imports/exports (shown as toasts). */
    private val _galleryMessages = MutableSharedFlow<String>()
    val galleryMessages = _galleryMessages.asSharedFlow()

    /** Share-sheet intents ready to launch (the screen starts them, it owns the activity). */
    private val _shareIntents = MutableSharedFlow<android.content.Intent>()
    val shareIntents = _shareIntents.asSharedFlow()
    private var shareJob: Job? = null
    private var saveJob: Job? = null
    
    val project: StateFlow<ProjectEntity?> = _projectId
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else repository.getProjectById(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val photos: StateFlow<List<PhotoEntity>> = _projectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.getPhotosForProject(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = _projectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.getNotesForProject(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Number of this project's photos/notes currently in the Recycle Bin. */
    val deletedItemCount: StateFlow<Int> = _projectId
        .flatMapLatest { id ->
            if (id == null) flowOf(0)
            else combine(
                repository.getDeletedPhotosForProject(id),
                repository.getDeletedNotesForProject(id)
            ) { photos, notes -> photos.size + notes.size }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /**
     * An unsaved note draft of this project left by a closed or killed app, with the note it
     * belongs to (read from the database, so it's never matched against a not-yet-loaded list).
     */
    val draftToRestore: StateFlow<NoteDraftRestore?> = _projectId
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else combine(noteDraftStore.draft, repository.getNotesForProject(id)) { draft, notes ->
                NoteDrafts.restoreTarget(draft, id, notes)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Saves the open note editor's text ([noteId] null = new note) so it survives the app being killed. */
    fun saveNoteDraft(noteId: Long?, content: String, initialContent: String) {
        val id = _projectId.value ?: return
        if (NoteDrafts.shouldKeep(content, initialContent)) {
            noteDraftStore.save(NoteDraft(id, noteId, content))
        } else if (NoteDrafts.isFor(noteDraftStore.draft.value, id, noteId)) {
            noteDraftStore.clear()
        }
    }

    /** True while this project has an unsaved note draft in the store. */
    fun hasNoteDraft(): Boolean = noteDraftStore.draft.value?.projectId.let { it != null && it == _projectId.value }

    /** The note editor was saved, discarded or closed: its draft is no longer needed. */
    fun clearNoteDraft() {
        noteDraftStore.clear()
    }

    fun setProjectId(id: String) {
        _projectId.value = id
    }

    fun updateProject(newId: String, newName: String, newEngineer: String, engineerPhone: String = "", clientCompany: String = "", poc: String = "", phoneNumber: String = "", notes: String = "", onResult: (Boolean) -> Unit) {
        val oldId = _projectId.value ?: return
        viewModelScope.launch {
            val success = repository.updateProjectDetails(oldId, newId, newName, newEngineer, engineerPhone, clientCompany, poc, phoneNumber, notes)
            if (success && oldId != newId) {
                _projectId.value = newId
            }
            onResult(success)
        }
    }

    /**
     * Adds a photo the in-app camera took. Its time is the shutter press, not the moment it's
     * saved (a note can be added in review first).
     */
    fun addPhoto(uri: String, annotation: String = "") {
        val id = _projectId.value ?: return
        viewModelScope.launch {
            val capturedAt = photoGalleryService.cameraCaptureTime(uri.toUri())
                ?: System.currentTimeMillis()
            val photo = PhotoEntity(
                projectId = id,
                imageUri = uri,
                timestampOverlay = PhotoGalleryFiles.formatTimestamp(capturedAt),
                timestamp = capturedAt,
                annotation = annotation
            )
            repository.insertPhoto(photo)
        }
    }

    /**
     * Copies photos picked from the gallery into the app and adds them to this project, keeping
     * the picker's order. Each photo keeps its EXIF capture time, else the file's date; with
     * neither it gets the import time and is labeled "Imported".
     */
    fun importPhotos(uris: List<android.net.Uri>) {
        val id = _projectId.value ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var imported = 0
            for (uri in uris) {
                photoGalleryService.importPhoto(uri).onSuccess { photo ->
                    repository.insertPhoto(
                        PhotoEntity(
                            projectId = id,
                            imageUri = photo.uri.toString(),
                            timestampOverlay = PhotoGalleryFiles.formatTimestamp(photo.capturedAt),
                            timestamp = photo.capturedAt,
                            annotation = "",
                            captureTimeUnknown = !photo.captureTimeKnown
                        )
                    )
                    imported++
                }
            }
            val failed = uris.size - imported
            _galleryMessages.emit(
                when {
                    failed == 0 -> if (imported == 1) "Photo imported" else "$imported photos imported"
                    imported == 0 -> if (failed == 1) "Couldn't import the photo" else "Couldn't import the photos"
                    else -> "$imported imported, $failed couldn't be imported"
                }
            )
        }
    }

    /** Saves a copy of [photo] to the device gallery (Pictures/ProjectReporter). */
    fun savePhotoToGallery(photo: PhotoEntity) {
        val projectName = project.value?.projectName.orEmpty()
        viewModelScope.launch {
            val result = photoGalleryService.saveToGallery(photo, projectName)
            _galleryMessages.emit(
                if (result.isSuccess) "Saved to Pictures/${PhotoGalleryFiles.GALLERY_FOLDER}"
                else "Couldn't save the photo to the gallery"
            )
        }
    }

    /**
     * Saves copies of several photos to the gallery, one after the other, then shows a single
     * toast with the count. A second tap while a save is running is ignored.
     */
    fun savePhotosToGallery(photos: List<PhotoEntity>) {
        if (photos.isEmpty() || saveJob?.isActive == true) return
        val projectName = project.value?.projectName.orEmpty()
        saveJob = viewModelScope.launch {
            val saved = photos.count { photoGalleryService.saveToGallery(it, projectName).isSuccess }
            _galleryMessages.emit(PhotoShareFiles.gallerySaveMessage(saved, photos.size - saved))
        }
    }

    /**
     * Prepares [photos] for the system share sheet (temporary copies with readable names) and
     * emits the chooser intent on [shareIntents]. A second tap while copying is ignored.
     */
    fun sharePhotos(photos: List<PhotoEntity>) {
        if (photos.isEmpty() || shareJob?.isActive == true) return
        val projectName = project.value?.projectName.orEmpty()
        shareJob = viewModelScope.launch {
            photoShareService.createShareIntent(photos, projectName)
                .onSuccess { _shareIntents.emit(it) }
                .onFailure {
                    _galleryMessages.emit(if (photos.size == 1) "Couldn't share the photo" else "Couldn't share the photos")
                }
        }
    }

    fun addNote(content: String) {
        val id = _projectId.value ?: return
        viewModelScope.launch {
            repository.insertNote(NoteEntity(projectId = id, content = content))
        }
    }

    fun updateAnnotation(photo: PhotoEntity, annotation: String) {
        viewModelScope.launch {
            repository.updatePhoto(photo.copy(annotation = annotation))
        }
    }

    fun updateNote(note: NoteEntity, content: String) {
        viewModelScope.launch {
            repository.updateNote(note.copy(content = content))
        }
    }
    
    fun softDeletePhoto(photo: PhotoEntity) {
        viewModelScope.launch {
            repository.softDeletePhoto(photo)
        }
    }

    fun softDeleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.softDeleteNote(note)
        }
    }

    /** Moves the given photos and notes to the Recycle Bin. */
    fun softDeleteItems(photos: List<PhotoEntity>, notes: List<NoteEntity>) {
        viewModelScope.launch {
            photos.forEach { repository.softDeletePhoto(it) }
            notes.forEach { repository.softDeleteNote(it) }
        }
    }

    /** Restores items previously moved to the Recycle Bin (used by the "Undo" snackbar). */
    fun restoreItems(photos: List<PhotoEntity>, notes: List<NoteEntity>) {
        viewModelScope.launch {
            photos.forEach { repository.restorePhoto(it) }
            notes.forEach { repository.restoreNote(it) }
        }
    }

    fun exportReport(options: ExportOptions = ExportOptions()) {
        val currentProject = project.value ?: return
        val currentPhotos = photos.value
        val currentNotes = notes.value
        viewModelScope.launch {
            val branding = loadBranding()
            val pageSize = runCatching { settingsRepository.reportPageSize.first() }
                .getOrDefault(ReportPageSize.defaultFor(Locale.getDefault()))
            val result = if (options.format == ExportFormat.PDF) {
                pdfExportService.exportToPdf(currentProject, currentPhotos, currentNotes, options, branding, pageSize)
            } else {
                wordExportService.exportToDocx(currentProject, currentPhotos, currentNotes, options, branding, pageSize)
            }

            result.onSuccess { report ->
                notificationService.showExportCompleteNotification(report)
                _exportedReports.emit(report)
            }

            _pdfExportResult.emit(result.map { })
        }
    }

    private suspend fun loadBranding(): ReportBranding {
        val settings = runCatching { settingsRepository.themeSettings.first() }.getOrNull()
        val profile = runCatching { repository.getProfile() }.getOrNull()
        return ReportBranding(
            companyName = profile?.company.orEmpty(),
            logoUri = settings?.companyLogoUri ?: profile?.logoUri,
            primaryColor = settings?.logoPrimaryColor,
            secondaryColor = settings?.logoSecondaryColor,
            preparedByRole = profile?.role.orEmpty()
        )
    }
}
