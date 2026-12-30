package com.fearmikey.projectreporter.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure naming and date helpers for gallery import/export (no Android types, so JVM tests cover them).
 */
object PhotoGalleryFiles {

    /** Folder under the shared Pictures directory that exported photos are saved to. */
    const val GALLERY_FOLDER = "ProjectReporter"

    private const val MAX_NAME_PART = 40

    /** File extension for an image MIME type; unknown or missing types fall back to `jpg`. */
    fun extensionForMime(mimeType: String?): String = when (mimeType?.lowercase(Locale.US)) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        "image/gif" -> "gif"
        "image/avif" -> "avif"
        else -> "jpg"
    }

    /** MIME type for a stored photo's file name; unknown extensions are treated as JPEG. */
    fun mimeForFileName(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "heic" -> "image/heic"
        "heif" -> "image/heif"
        "gif" -> "image/gif"
        "avif" -> "image/avif"
        else -> "image/jpeg"
    }

    /**
     * Parses an EXIF date (`DateTimeOriginal`/`DateTime`, "yyyy:MM:dd HH:mm:ss", device local time).
     * Returns null for missing, blank, zeroed ("0000:00:00 00:00:00") or malformed values.
     */
    fun parseExifDateTime(value: String?): Long? {
        val text = value?.trim()?.takeIf { it.length >= 19 }?.substring(0, 19) ?: return null
        if (text.startsWith("0000")) return null
        val format = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply { isLenient = false }
        return try {
            format.parse(text)?.time
        } catch (_: ParseException) {
            null
        }
    }

    /** Times before this (2000-01-01 UTC) are treated as unset clocks, not real capture times. */
    private const val MIN_PLAUSIBLE_TIME = 946_684_800_000L
    private const val ONE_DAY = 24L * 60 * 60 * 1000

    /** A photo's time and whether it is the real capture time (false: import time). */
    data class CaptureTime(val millis: Long, val known: Boolean)

    private fun plausible(value: Long?, now: Long): Long? =
        value?.takeIf { it >= MIN_PLAUSIBLE_TIME && it <= now + ONE_DAY }

    /**
     * Time for an imported photo: EXIF capture time first, then the file's date as reported by
     * the picker (MediaStore DATE_TAKEN, then its modified date). Without any of them the photo
     * gets [now] (the import time) marked as unknown, so it's labeled "Imported", not "Captured".
     */
    fun importCaptureTime(exifTime: Long?, dateTaken: Long?, dateModified: Long?, now: Long): CaptureTime {
        val known = plausible(exifTime, now) ?: plausible(dateTaken, now) ?: plausible(dateModified, now)
        return if (known != null) CaptureTime(known, true) else CaptureTime(now, false)
    }

    /**
     * Shutter time of a photo the in-app camera took: the camera names its files
     * `<System.currentTimeMillis() at the shutter press>.jpg`. Null for any other name.
     */
    fun shutterTimeFromFileName(fileName: String): Long? =
        fileName.substringBeforeLast('.').takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?.toLongOrNull()?.takeIf { it >= MIN_PLAUSIBLE_TIME }

    /** The "Captured" label stored with every photo (same format the camera uses). */
    fun formatTimestamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(millis))

    /**
     * Display name for a photo saved to the gallery, e.g. `Bridge_Inspection_20261210_143005.jpg`.
     * Characters that aren't safe in file names become `_`; a blank project name becomes "Photo".
     */
    fun galleryFileName(projectName: String, timestamp: Long, extension: String): String {
        val safeName = projectName.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
            .take(MAX_NAME_PART)
            .trimEnd('_', '.')
            .ifEmpty { "Photo" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        return "${safeName}_$stamp.$extension"
    }
}
