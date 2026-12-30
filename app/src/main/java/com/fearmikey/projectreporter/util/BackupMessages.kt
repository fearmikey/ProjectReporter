package com.fearmikey.projectreporter.util

/** What a restore changed on this phone. */
data class BackupImportResult(
    val projectsAdded: Int,
    val photosAdded: Int,
    val notesAdded: Int,
    val projectsKept: Int = 0,
    val photosKept: Int = 0,
    val notesKept: Int = 0,
    /** Photos already here whose missing file was put back from the backup. */
    val photosRepaired: Int = 0,
    /** Backup items that couldn't be restored. */
    val skipped: Int = 0,
    val logoRestored: Boolean = false,
    val profileFilled: Boolean = false
) {
    val addedAnything: Boolean
        get() = projectsAdded + photosAdded + notesAdded + photosRepaired > 0 || logoRestored || profileFilled
}

/** The file picked for a restore isn't a ProjectReporter backup. */
class NotABackupException(cause: Throwable? = null) : Exception(BackupMessages.NOT_A_BACKUP, cause)

/** User-facing restore texts (pure, JVM-tested). */
object BackupMessages {

    const val NOT_A_BACKUP =
        "This file isn't a ProjectReporter backup. Choose the .zip file that \"Export Data Backup\" created."

    const val RESTORE_FAILED =
        "Couldn't restore this backup. The file may be damaged or incomplete. Nothing on this phone was changed."

    const val SETTINGS_KEPT = "Your current settings were kept."

    /** Message for a failed restore: never the raw exception text. */
    fun restoreError(error: Throwable): String =
        if (error is NotABackupException) NOT_A_BACKUP else RESTORE_FAILED

    /** Message for a finished restore, saying what was new and what was already here. */
    fun restoreSummary(result: BackupImportResult): String = buildList {
        val added = listOfCounts(
            result.projectsAdded to "report",
            result.photosAdded to "photo",
            result.notesAdded to "note"
        )
        if (added != null) {
            val total = result.projectsAdded + result.photosAdded + result.notesAdded
            add("Added $added that ${if (total == 1) "wasn't" else "weren't"} on this phone.")
        } else if (!result.addedAnything) {
            add("Everything in this backup is already on this phone. Nothing was changed.")
        }
        listOfCounts(
            result.projectsKept to "report",
            result.photosKept to "photo",
            result.notesKept to "note"
        )?.let { kept ->
            val total = result.projectsKept + result.photosKept + result.notesKept
            add("$kept ${if (total == 1) "was" else "were"} already here and stayed as ${if (total == 1) "it was" else "they were"}.")
        }
        if (result.photosRepaired > 0) {
            add("Put back ${count(result.photosRepaired, "missing photo file")}.")
        }
        if (result.logoRestored) add("Restored your company logo.")
        if (result.profileFilled) add("Filled in missing profile details.")
        if (result.skipped > 0) {
            add("${count(result.skipped, "item")} couldn't be restored.")
        }
        add(SETTINGS_KEPT)
    }.joinToString(" ")

    private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"

    /** "1 report, 3 photos and 2 notes" (zero counts left out), or null when all are zero. */
    private fun listOfCounts(vararg items: Pair<Int, String>): String? {
        val parts = items.filter { it.first > 0 }.map { count(it.first, it.second) }
        return when (parts.size) {
            0 -> null
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }
}
