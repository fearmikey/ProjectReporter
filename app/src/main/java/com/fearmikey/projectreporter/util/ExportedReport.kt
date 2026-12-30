package com.fearmikey.projectreporter.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.fearmikey.projectreporter.data.model.ExportFormat
import java.io.OutputStream

/** A report written to Downloads: what the snackbar and the notification need. */
data class ExportedReport(
    val uri: Uri,
    val displayName: String,
    val format: ExportFormat
) {
    val mimeType: String get() = mimeTypeFor(format)

    companion object {
        const val MIME_PDF = "application/pdf"
        const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

        fun mimeTypeFor(format: ExportFormat): String = if (format == ExportFormat.PDF) MIME_PDF else MIME_DOCX
        fun extensionFor(format: ExportFormat): String = if (format == ExportFormat.PDF) "pdf" else "docx"
    }
}

/** Saves export files into the public Downloads folder through MediaStore (no permission needed). */
object DownloadsWriter {
    /**
     * Inserts [fileName] into Downloads, writes it with [write] while the entry is pending, and
     * returns the entry with the name MediaStore actually used (it appends " (1)" etc. when the
     * name is taken). The half-written entry is removed if writing fails.
     */
    fun save(context: Context, fileName: String, format: ExportFormat, write: (OutputStream) -> Unit): Result<ExportedReport> {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, ExportedReport.mimeTypeFor(format))
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("Couldn't create the file in Downloads"))
        return try {
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Couldn't open the file in Downloads")
            stream.use(write)
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            Result.success(ExportedReport(uri, queryDisplayName(context, uri) ?: fileName, format))
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(e)
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
