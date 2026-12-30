package com.fearmikey.projectreporter.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Share sheet for an exported report.
 *
 * The report itself lives in Downloads as a MediaStore entry, whose content uri ends in a
 * number (`.../downloads/1000000023`). Android 14's share sheet and several receiving apps show
 * that number instead of the file name, so the report is shared from a copy in
 * `cache/shared_report` through the app's FileProvider (see res/xml/file_paths.xml): its uri
 * ends in the real file name and its DISPLAY_NAME is the file name too. The copy is replaced on
 * every share, so at most one report sits in the cache.
 */
object ReportShare {
    const val SHARE_DIR = "shared_report"
    private const val TAG = "ReportShare"

    /**
     * File name for the shared copy: the name the report got in Downloads (e.g.
     * `Project_2026-12-29 (1).pdf`), made safe for a file, always ending in the format's extension.
     */
    fun shareFileName(displayName: String?, extension: String): String {
        val ext = extension.trimStart('.').lowercase()
        val stem = displayName?.trim().orEmpty().let { name ->
            if (name.endsWith(".$ext", ignoreCase = true)) name.dropLast(ext.length + 1) else name
        }.trim()
        val safe = if (stem.isEmpty()) "Report" else ReportExportRules.sanitizeFileStem(stem)
        return "$safe.$ext"
    }

    /** Copies [report] into the share folder and returns a chooser intent that carries its real name. */
    suspend fun createShareIntent(context: Context, report: ExportedReport): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, SHARE_DIR)
            dir.deleteRecursively()
            if (!dir.mkdirs() && !dir.isDirectory) throw IOException("Can't create $dir")
            val target = File(dir, shareFileName(report.displayName, ExportedReport.extensionFor(report.format)))
            val input = context.contentResolver.openInputStream(report.uri)
                ?: throw IOException("The exported report can't be read")
            input.use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
            if (target.length() == 0L) throw IOException("The exported report is empty")

            val uri = FileProvider.getUriForFile(context, PhotoShareService.authority(context), target)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = report.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, target.name)
                putExtra(Intent.EXTRA_SUBJECT, target.nameWithoutExtension)
                clipData = ClipData(ClipDescription(target.name, arrayOf(report.mimeType)), ClipData.Item(uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(send, "Share report")
        }.onFailure { Log.e(TAG, "Preparing the report to share failed", it) }
    }
}
