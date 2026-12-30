package com.fearmikey.projectreporter.util

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProfileEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import com.fearmikey.projectreporter.data.repository.ReportRepository
import com.fearmikey.projectreporter.data.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupService @Inject constructor(
    private val reportRepository: ReportRepository,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) {

    suspend fun exportBackup(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val zipOut = ZipOutputStream(BufferedOutputStream(outputStream))

            val activeProjects = reportRepository.getAllProjects().first()
            val deletedProjects = reportRepository.getDeletedProjects().first()
            val allProjects = (activeProjects + deletedProjects).distinctBy { it.projectId }

            val allPhotos = mutableListOf<PhotoEntity>()
            val allNotes = mutableListOf<NoteEntity>()

            for (project in allProjects) {
                val photos = reportRepository.getPhotosForProject(project.projectId).first()
                val deletedPhotos = reportRepository.getDeletedPhotosForProject(project.projectId).first()
                allPhotos.addAll((photos + deletedPhotos).distinctBy { it.photoId })

                val notes = reportRepository.getNotesForProject(project.projectId).first()
                val deletedNotes = reportRepository.getDeletedNotesForProject(project.projectId).first()
                allNotes.addAll((notes + deletedNotes).distinctBy { it.noteId })
            }

            val profile = reportRepository.getProfile()
            val settings = settingsRepository.themeSettings.first()

            val photoZipNameMap = mutableMapOf<Long, String>()
            for (photo in allPhotos) {
                val zipFileName = "photos/photo_${photo.photoId}_${photo.timestamp}.jpg"
                val photoStream = openInputStreamForUri(photo.imageUri)
                if (photoStream != null) {
                    try {
                        zipOut.putNextEntry(ZipEntry(zipFileName))
                        photoStream.copyTo(zipOut)
                        zipOut.closeEntry()
                        photoZipNameMap[photo.photoId] = zipFileName
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        runCatching { photoStream.close() }
                    }
                }
            }

            // Export company logo if present
            var hasLogo = false
            val logoFile = CompanyLogo.file(context)
            if (logoFile.exists() && settings.companyLogoUri != null) {
                try {
                    zipOut.putNextEntry(ZipEntry(CompanyLogo.FILE_NAME))
                    logoFile.inputStream().use { it.copyTo(zipOut) }
                    zipOut.closeEntry()
                    hasLogo = true
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val rootJson = JSONObject().apply {
                put("version", 1)
                put("timestamp", System.currentTimeMillis())

                if (profile != null) {
                    put("profile", JSONObject().apply {
                        put("engineerName", profile.engineerName)
                        put("engineerPhone", profile.engineerPhone)
                        put("company", profile.company)
                        put("role", profile.role)
                    })
                }

                put("settings", JSONObject().apply {
                    put("appTheme", settings.appTheme.name)
                    put("useDynamicColor", settings.useDynamicColor)
                    put("amoledMode", settings.amoledMode)
                    put("highContrast", settings.highContrast)
                    put("colorSchemeOption", settings.colorSchemeOption.name)
                    put("defaultFlashMode", settings.defaultFlashMode.name)
                    put("watermarkTimestamp", settings.watermarkTimestamp)
                    put("watermarkGps", settings.watermarkGps)
                    put("watermarkProjectDetails", settings.watermarkProjectDetails)
                    put("hasCompanyLogo", hasLogo)
                    if (settings.logoPrimaryColor != null) put("logoPrimaryColor", settings.logoPrimaryColor)
                    if (settings.logoSecondaryColor != null) put("logoSecondaryColor", settings.logoSecondaryColor)
                })

                val projectsArray = JSONArray()
                for (p in allProjects) {
                    projectsArray.put(JSONObject().apply {
                        put("projectId", p.projectId)
                        put("projectName", p.projectName)
                        put("timestamp", p.timestamp)
                        put("engineerName", p.engineerName)
                        put("engineerPhone", p.engineerPhone)
                        put("clientCompany", p.clientCompany)
                        put("poc", p.poc)
                        put("phoneNumber", p.phoneNumber)
                        put("notes", p.notes)
                        put("isDeleted", p.isDeleted)
                        if (p.deletedTimestamp != null) put("deletedTimestamp", p.deletedTimestamp)
                    })
                }
                put("projects", projectsArray)

                val photosArray = JSONArray()
                for (ph in allPhotos) {
                    photosArray.put(JSONObject().apply {
                        put("photoId", ph.photoId)
                        put("projectId", ph.projectId)
                        put("timestampOverlay", ph.timestampOverlay)
                        put("timestamp", ph.timestamp)
                        put("annotation", ph.annotation)
                        put("isDeleted", ph.isDeleted)
                        if (ph.deletedTimestamp != null) put("deletedTimestamp", ph.deletedTimestamp)
                        if (ph.captureTimeUnknown) put("captureTimeUnknown", true)
                        photoZipNameMap[ph.photoId]?.let { put("zipFileName", it) }
                    })
                }
                put("photos", photosArray)

                val notesArray = JSONArray()
                for (n in allNotes) {
                    notesArray.put(JSONObject().apply {
                        put("noteId", n.noteId)
                        put("projectId", n.projectId)
                        put("content", n.content)
                        put("timestamp", n.timestamp)
                        put("isDeleted", n.isDeleted)
                        if (n.deletedTimestamp != null) put("deletedTimestamp", n.deletedTimestamp)
                    })
                }
                put("notes", notesArray)
            }

            zipOut.putNextEntry(ZipEntry("backup_data.json"))
            zipOut.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
            zipOut.closeEntry()

            zipOut.finish()
            zipOut.flush()

            allProjects.size
        }
    }

    /**
     * Restores a backup by merging it into the data on this phone (rules in [BackupMerge]):
     * only what's missing here is added, nothing here is overwritten or deleted, photos already
     * here aren't copied again, and app settings are left as they are. The company logo is
     * restored only when no logo is set.
     */
    suspend fun importBackup(inputStream: InputStream): Result<BackupImportResult> = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "restore_${System.currentTimeMillis()}")
        val movedFiles = mutableListOf<File>()
        runCatching {
            if (!workDir.mkdirs()) throw IOException("Can't create ${workDir.name}")
            val archive = readArchive(inputStream, workDir)
            val rootJson = parseBackupJson(archive.json)

            val projects = rootJson.optJSONArray("projects").objects().map(::projectFromJson)
            val incomingPhotos = rootJson.optJSONArray("photos").objects().map { phObj ->
                val zipEntry = phObj.optString("zipFileName", "").takeIf { it in archive.photoFiles }
                BackupMerge.IncomingPhoto(
                    photo = photoFromJson(phObj),
                    zipEntry = zipEntry,
                    fileSize = zipEntry?.let { archive.photoFiles.getValue(it).length() }
                )
            }
            val notes = rootJson.optJSONArray("notes").objects().map(::noteFromJson)

            val localPhotos = reportRepository.getAllPhotosDirect().map { photo ->
                val size = localFileSize(photo.imageUri)
                BackupMerge.LocalPhoto(photo, fileExists = size != null, fileSize = size?.takeIf { it >= 0 })
            }
            val plan = BackupMerge.plan(
                localProjectIds = reportRepository.getAllProjectIds(),
                localPhotos = localPhotos,
                localNotes = reportRepository.getAllNotesDirect(),
                projects = projects,
                photos = incomingPhotos,
                notes = notes
            )

            // Move only the photo files that are needed into the photo folder.
            val outputDirectory = context.getExternalFilesDir(null) ?: context.filesDir
            fun placeFile(zipEntry: String): String {
                val source = archive.photoFiles.getValue(zipEntry)
                val target = uniqueFile(outputDirectory, "restored_${source.nameWithoutExtension}", source.extension.ifBlank { "jpg" })
                if (!source.renameTo(target)) {
                    source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
                }
                movedFiles += target
                return Uri.fromFile(target).toString()
            }
            val newPhotos = plan.newPhotos.map { it.photo.copy(imageUri = placeFile(it.zipEntry!!)) }
            val repairs = plan.photoRepairs.associate { (local, incoming) -> local.photoId to placeFile(incoming.zipEntry!!) }

            reportRepository.applyRestore(plan.newProjects, newPhotos, plan.newNotes, repairs)
            movedFiles.clear() // Owned by the database rows now.

            val profileFilled = rootJson.optJSONObject("profile")?.let { restoreProfile(it) } ?: false
            val logoRestored = restoreLogoIfNoneSet(archive.logoFile, rootJson.optJSONObject("settings"))

            BackupImportResult(
                projectsAdded = plan.newProjects.size,
                photosAdded = newPhotos.size,
                notesAdded = plan.newNotes.size,
                projectsKept = plan.keptProjects,
                photosKept = plan.keptPhotos,
                notesKept = plan.keptNotes,
                photosRepaired = repairs.size,
                skipped = plan.skipped,
                logoRestored = logoRestored,
                profileFilled = profileFilled
            )
        }.onFailure {
            Log.e(TAG, "Restore failed", it)
            movedFiles.forEach { file -> file.delete() }
        }.also {
            workDir.deleteRecursively()
        }
    }

    private class BackupArchive(val json: String, val photoFiles: Map<String, File>, val logoFile: File?)

    /**
     * Copies the picked file into [workDir] and extracts it: photos and logo into [workDir],
     * `backup_data.json` into memory. A plain JSON file (no zip) is accepted as JSON only.
     */
    private fun readArchive(inputStream: InputStream, workDir: File): BackupArchive {
        val upload = File(workDir, "upload.bin")
        inputStream.use { input -> upload.outputStream().use { input.copyTo(it) } }
        val photoFiles = mutableMapOf<String, File>()
        var logo: File? = null
        var json: String? = null
        val isZip = try {
            ZipFile(upload).use { zip ->
                for (entry in zip.entries()) {
                    if (entry.isDirectory) continue
                    val name = entry.name
                    when {
                        name == "backup_data.json" ->
                            json = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                        name == CompanyLogo.FILE_NAME -> {
                            val file = File(workDir, "logo.png")
                            zip.getInputStream(entry).use { input -> file.outputStream().use { input.copyTo(it) } }
                            logo = file
                        }
                        name.startsWith("photos/") -> {
                            val baseName = name.substringAfterLast('/')
                            if (baseName.isBlank() || baseName.startsWith(".")) continue
                            val photosDir = File(workDir, "photos").apply { mkdirs() }
                            val file = uniqueFile(photosDir, baseName.substringBeforeLast('.'), baseName.substringAfterLast('.', "jpg"))
                            zip.getInputStream(entry).use { input -> file.outputStream().use { input.copyTo(it) } }
                            photoFiles[name] = file
                        }
                    }
                }
            }
            true
        } catch (_: ZipException) {
            false
        }
        if (!isZip) {
            // Not a zip: accept a bare backup_data.json, refuse anything else.
            if (upload.length() > MAX_PLAIN_JSON_BYTES) throw NotABackupException()
            json = upload.readText(Charsets.UTF_8)
        }
        upload.delete()
        return BackupArchive(json ?: throw NotABackupException(), photoFiles, logo)
    }

    private fun parseBackupJson(text: String): JSONObject {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw NotABackupException(e)
        }
        if (!root.has("projects")) throw NotABackupException()
        return root
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optLongOrNull(name: String): Long? =
        if (has(name) && !isNull(name)) getLong(name) else null

    private fun projectFromJson(pObj: JSONObject) = ProjectEntity(
        projectId = pObj.getString("projectId"),
        projectName = pObj.getString("projectName"),
        timestamp = pObj.getLong("timestamp"),
        engineerName = pObj.optString("engineerName", ""),
        engineerPhone = pObj.optString("engineerPhone", ""),
        clientCompany = pObj.optString("clientCompany", ""),
        poc = pObj.optString("poc", ""),
        phoneNumber = pObj.optString("phoneNumber", ""),
        notes = pObj.optString("notes", ""),
        isDeleted = pObj.optBoolean("isDeleted", false),
        deletedTimestamp = pObj.optLongOrNull("deletedTimestamp")
    )

    private fun photoFromJson(phObj: JSONObject) = PhotoEntity(
        photoId = phObj.optLong("photoId", 0L),
        projectId = phObj.getString("projectId"),
        imageUri = "",
        timestampOverlay = phObj.optString("timestampOverlay", ""),
        timestamp = phObj.optLong("timestamp", 0L),
        annotation = phObj.optString("annotation", ""),
        isDeleted = phObj.optBoolean("isDeleted", false),
        deletedTimestamp = phObj.optLongOrNull("deletedTimestamp"),
        captureTimeUnknown = phObj.optBoolean("captureTimeUnknown", false)
    )

    private fun noteFromJson(nObj: JSONObject) = NoteEntity(
        noteId = nObj.optLong("noteId", 0L),
        projectId = nObj.getString("projectId"),
        content = nObj.getString("content"),
        timestamp = nObj.optLong("timestamp", 0L),
        isDeleted = nObj.optBoolean("isDeleted", false),
        deletedTimestamp = nObj.optLongOrNull("deletedTimestamp")
    )

    /** Fills blank profile fields from the backup. Returns true when something was filled in. */
    private suspend fun restoreProfile(profileObj: JSONObject): Boolean {
        val backupProfile = ProfileEntity(
            id = 0,
            engineerName = profileObj.optString("engineerName", ""),
            engineerPhone = profileObj.optString("engineerPhone", ""),
            company = profileObj.optString("company", ""),
            role = profileObj.optString("role", "")
        )
        val merged = BackupMerge.mergeProfile(reportRepository.getProfile(), backupProfile) ?: return false
        reportRepository.insertProfile(merged)
        return true
    }

    /** Restores the backup's company logo (and its colors) only when this phone has no logo. */
    private suspend fun restoreLogoIfNoneSet(logo: File?, settingsObj: JSONObject?): Boolean {
        if (logo == null || settingsRepository.themeSettings.first().companyLogoUri != null) return false
        val target = CompanyLogo.file(context)
        logo.inputStream().use { input -> FileOutputStream(target).use { input.copyTo(it) } }
        val primaryColor = settingsObj?.takeIf { it.has("logoPrimaryColor") }?.getInt("logoPrimaryColor")
        val secondaryColor = settingsObj?.takeIf { it.has("logoSecondaryColor") }?.getInt("logoSecondaryColor")
        settingsRepository.setCompanyLogo(CompanyLogo.versionedUri(target), primaryColor, secondaryColor)
        return true
    }

    /** Size of a stored photo's file; null when it's missing, -1 when it exists but the size is unknown. */
    private fun localFileSize(uriString: String): Long? {
        if (uriString.isBlank()) return null
        val uri = uriString.toUri()
        if (uri.scheme == "file" || uri.scheme == null) {
            val file = File(uri.path ?: return null)
            return if (file.exists()) file.length() else null
        }
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length.takeIf { len -> len >= 0 } ?: -1L }
        } catch (_: Exception) {
            null
        }
    }

    private fun uniqueFile(dir: File, base: String, extension: String): File {
        var file = File(dir, "$base.$extension")
        var n = 1
        while (file.exists()) file = File(dir, "${base}_${n++}.$extension")
        return file
    }

    private fun openInputStreamForUri(uriString: String): InputStream? {
        return try {
            val uri = uriString.toUri()
            context.contentResolver.openInputStream(uri)
                ?: if (uri.scheme == "file" || uri.scheme == null) {
                    val file = File(uri.path ?: uriString)
                    if (file.exists()) file.inputStream() else null
                } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private companion object {
        const val TAG = "BackupService"
        /** A non-zip file larger than this can't be a JSON-only backup. */
        const val MAX_PLAIN_JSON_BYTES = 20L * 1024 * 1024
    }
}
