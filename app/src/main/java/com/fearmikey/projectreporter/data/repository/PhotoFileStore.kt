package com.fearmikey.projectreporter.data.repository

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/** Deletes the image file behind a photo row once the row is gone for good. */
interface PhotoFileStore {
    /** Deletes the file if it lives in the app's own storage. Returns true when a file was deleted. */
    fun deletePhotoFile(imageUri: String): Boolean
}

@Singleton
class AppPhotoFileStore @Inject constructor(
    @ApplicationContext private val context: Context
) : PhotoFileStore {

    override fun deletePhotoFile(imageUri: String): Boolean {
        val roots = listOfNotNull(context.getExternalFilesDir(null), context.filesDir)
        val file = PhotoFiles.appOwnedFile(imageUri, roots) ?: return false
        val deleted = file.delete()
        if (!deleted && file.exists()) Log.w(TAG, "Couldn't delete photo file ${file.name}")
        return deleted
    }

    private companion object {
        const val TAG = "PhotoFileStore"
    }
}

/** Pure path rules for photo files (no Android types, so JVM tests cover them). */
object PhotoFiles {

    /**
     * The file behind [imageUri] when it is a `file://` uri (or a plain path) inside one of
     * [roots], the app's own storage folders. Content uris and files anywhere else (gallery,
     * other apps) return null: the app must never delete those.
     */
    fun appOwnedFile(imageUri: String, roots: List<File>): File? {
        val path = when {
            imageUri.startsWith("file:") -> runCatching { URI(imageUri).path }.getOrNull()
            imageUri.startsWith("/") -> imageUri
            else -> null
        } ?: return null
        val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        val inRoot = roots.any { root ->
            val rootPath = runCatching { root.canonicalPath }.getOrNull() ?: return@any false
            file.path.startsWith(rootPath + File.separator)
        }
        return file.takeIf { inRoot }
    }
}
