package com.fearmikey.projectreporter.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * "Send to another app" for a data backup the user just saved: copies the zip into
 * `cache/shared_backup` (exposed by the FileProvider, see res/xml/file_paths.xml) and builds a
 * share-sheet intent, so it can go to Drive, email, Nextcloud and so on. The copy is replaced
 * on every send, so at most one backup sits in the cache.
 */
object BackupShare {
    const val SHARE_DIR = "shared_backup"
    private const val DEFAULT_NAME = "ProjectReporter_Backup.zip"
    private const val TAG = "BackupShare"

    /** A safe file name for the shared copy, always ending in `.zip`. */
    fun shareFileName(displayName: String?): String {
        val stem = displayName?.trim()?.removeSuffix(".zip")?.removeSuffix(".ZIP").orEmpty()
        if (stem.isEmpty()) return DEFAULT_NAME
        return ReportExportRules.sanitizeFileStem(stem) + ".zip"
    }

    suspend fun createShareIntent(context: Context, backupUri: Uri): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, SHARE_DIR)
            dir.deleteRecursively()
            if (!dir.mkdirs() && !dir.isDirectory) throw IOException("Can't create $dir")
            val target = File(dir, shareFileName(displayName(context, backupUri)))
            val input = context.contentResolver.openInputStream(backupUri)
                ?: throw IOException("The saved backup can't be read")
            input.use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
            if (target.length() == 0L) throw IOException("The saved backup is empty")

            val uri = FileProvider.getUriForFile(context, PhotoShareService.authority(context), target)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, target.name)
                putExtra(Intent.EXTRA_SUBJECT, target.nameWithoutExtension)
                clipData = ClipData.newRawUri(target.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(send, "Send backup")
        }.onFailure { Log.e(TAG, "Preparing the backup to send failed", it) }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}
