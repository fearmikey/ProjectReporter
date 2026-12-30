package com.fearmikey.projectreporter.util

import android.content.Context
import androidx.core.content.edit
import com.fearmikey.projectreporter.data.model.ExportFormat
import com.fearmikey.projectreporter.data.model.ExportOptions

/**
 * Remembers the last choices made in the export dialog (format, photos per page, notes,
 * timestamps) so the next export starts from them. Stored in a small SharedPreferences file of
 * its own; it is a UI convenience, not report data.
 */
class ExportChoicePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(): ExportOptions = ExportChoiceCodec.decode(prefs.getString(KEY, null))

    fun save(options: ExportOptions) {
        prefs.edit { putString(KEY, ExportChoiceCodec.encode(options)) }
    }

    private companion object {
        const val FILE = "export_choices"
        const val KEY = "last_export_options"
    }
}

/** Plain-text form of [ExportOptions], e.g. `PDF;2;1;0`. Unknown or broken values fall back to defaults. */
object ExportChoiceCodec {
    val PHOTOS_PER_PAGE_CHOICES = listOf(1, 2, 4)

    fun encode(options: ExportOptions): String = listOf(
        options.format.name,
        options.photosPerPage.toString(),
        if (options.includeNotes) "1" else "0",
        if (options.includeTimestamp) "1" else "0"
    ).joinToString(";")

    fun decode(raw: String?): ExportOptions {
        val defaults = ExportOptions()
        val parts = raw?.split(";") ?: return defaults
        if (parts.size != 4) return defaults
        val format = ExportFormat.entries.firstOrNull { it.name == parts[0] } ?: defaults.format
        val perPage = parts[1].toIntOrNull()?.takeIf { it in PHOTOS_PER_PAGE_CHOICES } ?: defaults.photosPerPage
        return ExportOptions(
            format = format,
            photosPerPage = perPage,
            includeNotes = parts[2].toFlag() ?: defaults.includeNotes,
            includeTimestamp = parts[3].toFlag() ?: defaults.includeTimestamp
        )
    }

    private fun String.toFlag(): Boolean? = when (this) {
        "1" -> true
        "0" -> false
        else -> null
    }
}
