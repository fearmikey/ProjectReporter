package com.fearmikey.projectreporter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.json.JSONException
import org.junit.Test
import java.io.IOException

class BackupMessagesTest {

    @Test
    fun summarySaysWhatWasNewAndWhatWasAlreadyHere() {
        val text = BackupMessages.restoreSummary(
            BackupImportResult(
                projectsAdded = 1, photosAdded = 3, notesAdded = 2,
                projectsKept = 2, photosKept = 12, notesKept = 4
            )
        )
        assertEquals(
            "Added 1 report, 3 photos and 2 notes that weren't on this phone. " +
                "2 reports, 12 photos and 4 notes were already here and stayed as they were. " +
                BackupMessages.SETTINGS_KEPT,
            text
        )
    }

    @Test
    fun summaryForABackupThatAddsNothing() {
        val text = BackupMessages.restoreSummary(BackupImportResult(0, 0, 0, projectsKept = 1))
        assertEquals(
            "Everything in this backup is already on this phone. Nothing was changed. " +
                "1 report was already here and stayed as it was. " + BackupMessages.SETTINGS_KEPT,
            text
        )
    }

    @Test
    fun summaryMentionsRepairsLogoAndSkippedItems() {
        val text = BackupMessages.restoreSummary(
            BackupImportResult(0, 1, 0, photosRepaired = 2, skipped = 1, logoRestored = true)
        )
        assertTrue(text, text.startsWith("Added 1 photo that wasn't on this phone."))
        assertTrue(text, text.contains("Put back 2 missing photo files."))
        assertTrue(text, text.contains("Restored your company logo."))
        assertTrue(text, text.contains("1 item couldn't be restored."))
    }

    @Test
    fun addedAnythingCountsRepairsAndLogo() {
        assertFalse(BackupImportResult(0, 0, 0).addedAnything)
        assertTrue(BackupImportResult(0, 0, 0, photosRepaired = 1).addedAnything)
        assertTrue(BackupImportResult(0, 0, 0, logoRestored = true).addedAnything)
    }

    @Test
    fun errorsNeverShowRawExceptionText() {
        assertEquals(BackupMessages.NOT_A_BACKUP, BackupMessages.restoreError(NotABackupException(JSONException("Value PK of type java.lang.String"))))
        assertEquals(BackupMessages.RESTORE_FAILED, BackupMessages.restoreError(IOException("Resetting to invalid mark")))
        assertEquals(BackupMessages.NOT_A_BACKUP, NotABackupException().message)
    }
}
