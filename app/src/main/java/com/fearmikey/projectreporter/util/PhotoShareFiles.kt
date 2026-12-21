package com.fearmikey.projectreporter.util

/**
 * Pure helpers for sharing photos and saving several of them to the gallery (no Android types,
 * so JVM tests cover them).
 */
object PhotoShareFiles {

    /** Cache subfolder holding the temporary copies handed to other apps (exposed by the FileProvider). */
    const val SHARE_DIR = "shared_photos"

    /** Report grid selection ids look like `photo_12` / `note_3`. */
    private const val PHOTO_ID_PREFIX = "photo_"

    /** One photo to share: its project's name, capture time and the stored file's name. */
    data class ShareSource(val projectName: String, val timestamp: Long, val storedFileName: String)

    /** Photo ids in a report grid selection; notes and malformed ids are ignored. */
    fun photoIdsInSelection(selectedIds: Collection<String>): Set<Long> =
        selectedIds.mapNotNullTo(LinkedHashSet()) { id ->
            id.takeIf { it.startsWith(PHOTO_ID_PREFIX) }?.removePrefix(PHOTO_ID_PREFIX)?.toLongOrNull()
        }

    /**
     * Readable, unique file names for the shared copies, in the same order as [sources], e.g.
     * `Bridge_Inspection_20261210_143005.jpg`. Photos taken in the same second get `_2`, `_3`, ...
     * so no copy overwrites another.
     */
    fun shareFileNames(sources: List<ShareSource>): List<String> {
        val used = HashSet<String>()
        return sources.map { source ->
            val extension = PhotoGalleryFiles.extensionForMime(PhotoGalleryFiles.mimeForFileName(source.storedFileName))
            val name = PhotoGalleryFiles.galleryFileName(source.projectName, source.timestamp, extension)
            var candidate = name
            var n = 2
            while (!used.add(candidate.lowercase())) {
                candidate = "${name.substringBeforeLast('.')}_${n++}.$extension"
            }
            candidate
        }
    }

    /** MIME type for a share intent: the common type when every file has the same one, else the image wildcard. */
    fun shareMimeType(fileNames: List<String>): String =
        fileNames.map { PhotoGalleryFiles.mimeForFileName(it) }.distinct().singleOrNull() ?: "image/*"

    /** Toast after saving several photos to the gallery, e.g. "3 photos saved to Pictures/ProjectReporter". */
    fun gallerySaveMessage(saved: Int, failed: Int): String {
        val folder = "Pictures/${PhotoGalleryFiles.GALLERY_FOLDER}"
        return when {
            failed == 0 -> "${photos(saved)} saved to $folder"
            saved == 0 -> if (failed == 1) "Couldn't save the photo to the gallery" else "Couldn't save the photos to the gallery"
            else -> "${photos(saved)} saved to $folder, $failed couldn't be saved"
        }
    }

    private fun photos(count: Int) = if (count == 1) "1 photo" else "$count photos"
}
