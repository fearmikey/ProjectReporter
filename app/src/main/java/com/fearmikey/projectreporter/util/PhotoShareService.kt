package com.fearmikey.projectreporter.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shares photos with other apps (messages, email, cloud storage) through the system share sheet.
 *
 * Each photo is shared as the app stores it (watermark included, like Save to gallery), from a
 * temporary copy with a readable name in `cache/shared_photos`, the only folder the FileProvider
 * exposes. Old copies are cleared before every share, so the folder never grows.
 */
@Singleton
class PhotoShareService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photoGalleryService: PhotoGalleryService
) {

    /**
     * Copies [photos] into the share folder and returns a chooser intent for them
     * (ACTION_SEND for one photo, ACTION_SEND_MULTIPLE for several), or a failure when none of
     * them could be copied. Photos whose file is missing are skipped.
     */
    suspend fun createShareIntent(photos: List<PhotoEntity>, projectName: String): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(photos.isNotEmpty()) { "No photos to share" }
                val dir = File(context.cacheDir, PhotoShareFiles.SHARE_DIR)
                dir.deleteRecursively()
                if (!dir.mkdirs() && !dir.isDirectory) throw IOException("Can't create $dir")

                val names = PhotoShareFiles.shareFileNames(
                    photos.map { photo ->
                        PhotoShareFiles.ShareSource(
                            projectName = projectName,
                            timestamp = photo.timestamp,
                            storedFileName = photo.imageUri.toUri().lastPathSegment ?: "photo.jpg"
                        )
                    }
                )
                val shared = photos.zip(names).mapNotNull { (photo, name) -> copyForShare(photo, File(dir, name)) }
                if (shared.isEmpty()) throw IOException("None of the photos could be read")
                buildChooser(shared.map { it.first }, PhotoShareFiles.shareMimeType(shared.map { it.second }))
            }.onFailure { Log.e(TAG, "Preparing ${photos.size} photo(s) to share failed", it) }
        }

    /** Copies one photo; returns its content uri and file name, or null when it can't be read. */
    private fun copyForShare(photo: PhotoEntity, target: File): Pair<Uri, String>? = try {
        val input = photoGalleryService.openPhoto(photo.imageUri.toUri())
            ?: throw IOException("Photo file is missing")
        input.use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
        FileProvider.getUriForFile(context, authority(context), target) to target.name
    } catch (e: Exception) {
        Log.w(TAG, "Skipping photo ${photo.photoId} in share", e)
        target.delete()
        null
    }

    private fun buildChooser(uris: List<Uri>, mimeType: String): Intent {
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        send.type = mimeType
        // ClipData makes the read grant cover every uri, not just the first one.
        send.clipData = ClipData.newRawUri(null, uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val title = if (uris.size == 1) "Share photo" else "Share ${uris.size} photos"
        // createChooser carries the target's ClipData and grant flags over to the chooser.
        return Intent.createChooser(send, title)
    }

    companion object {
        private const val TAG = "PhotoShare"

        /** FileProvider authority declared in the manifest (`${applicationId}.fileprovider`). */
        fun authority(context: Context): String = "${context.packageName}.fileprovider"
    }
}
