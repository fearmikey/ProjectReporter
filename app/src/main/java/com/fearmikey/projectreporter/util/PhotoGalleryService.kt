package com.fearmikey.projectreporter.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A gallery photo copied into the app's own storage, ready to be added to a project.
 * [captureTimeKnown] is false when [capturedAt] is only the import time.
 */
data class ImportedPhoto(val uri: Uri, val capturedAt: Long, val captureTimeKnown: Boolean = true)

/**
 * Imports photos from, and saves photos to, the device gallery.
 *
 * Neither direction needs a storage permission: imports come from the system photo picker
 * (a one-time read grant), and exports go through MediaStore into `Pictures/ProjectReporter`,
 * which apps may write to without permission on Android 10+.
 */
@Singleton
class PhotoGalleryService @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /**
     * Copies a picked photo into the app's photo folder (the picker's grant is temporary, so the
     * report must own its copy). The capture time comes from EXIF, else the file's date from the
     * picker (DATE_TAKEN / modified date), else it's the import time, flagged as unknown.
     * Imported photos are not watermarked: the app didn't take them.
     */
    suspend fun importPhoto(source: Uri): Result<ImportedPhoto> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val extension = PhotoGalleryFiles.extensionForMime(resolver.getType(source))
            val outputDir = context.getExternalFilesDir(null) ?: context.filesDir
            val file = uniqueFile(outputDir, "import_${System.currentTimeMillis()}", extension)
            try {
                val input = resolver.openInputStream(source) ?: throw IOException("Can't open $source")
                input.use { inp -> file.outputStream().use { out -> inp.copyTo(out) } }
                if (file.length() == 0L) throw IOException("Picked photo is empty")
            } catch (e: Exception) {
                file.delete()
                throw e
            }
            val (dateTaken, dateModified) = queryFileDates(source)
            val time = PhotoGalleryFiles.importCaptureTime(readCaptureTime(file), dateTaken, dateModified, System.currentTimeMillis())
            ImportedPhoto(Uri.fromFile(file), time.millis, time.known)
        }.onFailure { Log.e(TAG, "Photo import failed", it) }
    }

    /** Saves a copy of [photo] (as stored, watermark included) to `Pictures/ProjectReporter`. */
    suspend fun saveToGallery(photo: PhotoEntity, projectName: String): Result<Uri> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var target: Uri? = null
        runCatching {
            val source = photo.imageUri.toUri()
            val sourceName = source.lastPathSegment ?: "photo.jpg"
            val mimeType = PhotoGalleryFiles.mimeForFileName(sourceName)
            val extension = PhotoGalleryFiles.extensionForMime(mimeType)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, PhotoGalleryFiles.galleryFileName(projectName, photo.timestamp, extension))
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${PhotoGalleryFiles.GALLERY_FOLDER}")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Couldn't create a gallery entry")
            target = uri
            val input = openPhoto(source) ?: throw IOException("Photo file is missing")
            input.use { inp ->
                val out = resolver.openOutputStream(uri) ?: throw IOException("Can't write to the gallery")
                out.use { inp.copyTo(it) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            uri
        }.onFailure {
            Log.e(TAG, "Saving photo ${photo.photoId} to the gallery failed", it)
            target?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
        }
    }

    /** Opens a stored photo (`file://` path or content uri); null when the file is missing. */
    internal fun openPhoto(uri: Uri): InputStream? {
        if (uri.scheme != "file" && uri.scheme != null) return context.contentResolver.openInputStream(uri)
        val path = uri.path ?: return null
        return File(path).takeIf { it.exists() }?.inputStream()
    }

    /**
     * Shutter time of a photo the in-app camera just saved: from its file name (set at the
     * shutter press), else its EXIF capture time. Null when neither is available.
     */
    suspend fun cameraCaptureTime(uri: Uri): Long? = withContext(Dispatchers.IO) {
        val name = uri.lastPathSegment.orEmpty()
        PhotoGalleryFiles.shutterTimeFromFileName(name)
            ?: uri.path?.let { path -> File(path).takeIf { it.exists() }?.let(::readCaptureTime) }
    }

    /**
     * The picked item's dates as its provider reports them: MediaStore DATE_TAKEN (ms) and the
     * modified date (documents: ms; MediaStore: seconds). Nulls when the provider has neither.
     */
    private fun queryFileDates(source: Uri): Pair<Long?, Long?> = runCatching {
        context.contentResolver.query(source, null, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun long(column: String): Long? {
                val index = cursor.getColumnIndex(column)
                return if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
            }
            val taken = long(MediaStore.MediaColumns.DATE_TAKEN)
            val modified = long(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                ?: long(MediaStore.MediaColumns.DATE_MODIFIED)?.times(1000)
            taken to modified
        }
    }.onFailure { Log.w(TAG, "Couldn't read the picked photo's dates", it) }.getOrNull() ?: (null to null)

    private fun readCaptureTime(file: File): Long? = runCatching {
        val exif = ExifInterface(file)
        PhotoGalleryFiles.parseExifDateTime(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
            ?: PhotoGalleryFiles.parseExifDateTime(exif.getAttribute(ExifInterface.TAG_DATETIME))
    }.getOrNull()

    private fun uniqueFile(dir: File, base: String, extension: String): File {
        var file = File(dir, "$base.$extension")
        var n = 1
        while (file.exists()) file = File(dir, "${base}_${n++}.$extension")
        return file
    }

    private companion object {
        const val TAG = "PhotoGallery"
    }
}
