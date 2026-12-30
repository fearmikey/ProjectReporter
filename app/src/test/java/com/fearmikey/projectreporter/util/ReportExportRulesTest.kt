package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ReportExportRulesTest {

    private fun photo(id: Long, time: Long) =
        PhotoEntity(photoId = id, projectId = "p", imageUri = "file:///$id.jpg", timestampOverlay = "", timestamp = time, annotation = "")

    private fun note(id: Long, time: Long) = NoteEntity(noteId = id, projectId = "p", content = "n$id", timestamp = time)

    @Test
    fun photosAreOrderedOldestFirstWithTiesById() {
        // Import order (ids) differs from capture order, like gallery imports with EXIF times.
        val photos = listOf(photo(1, 300), photo(2, 100), photo(3, 200), photo(5, 100), photo(4, 100))
        assertEquals(listOf(2L, 4L, 5L, 3L, 1L), ReportExportRules.photosInReportOrder(photos).map { it.photoId })
    }

    @Test
    fun notesAreOrderedOldestFirst() {
        // The DAO hands notes over newest first.
        val notes = listOf(note(3, 300), note(2, 200), note(9, 200), note(1, 100))
        assertEquals(listOf(1L, 2L, 9L, 3L), ReportExportRules.notesInReportOrder(notes).map { it.noteId })
    }

    @Test
    fun fileNameIsProjectNameAndDate() {
        val cal = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 29, 13, 5) }
        assertEquals("Pump Station 4_2026-12-29.pdf", ReportExportRules.exportFileName("Pump Station 4", cal.timeInMillis, "pdf"))
        assertEquals("Pump Station 4_2026-12-29.docx", ReportExportRules.exportFileName("  Pump   Station 4 ", cal.timeInMillis, "docx"))
    }

    @Test
    fun fileNameReplacesCharactersFileSystemsReject() {
        assertEquals("Unit 3B_4C, Oak _Terrace_ Apts", ReportExportRules.sanitizeFileStem("Unit 3B/4C, Oak \"Terrace\" Apts"))
        assertEquals("a_b_c_d_e_f_g", ReportExportRules.sanitizeFileStem("a:b*c?d<e>f|g"))
        assertEquals("Mrs. Patterson, 1412 Elm St", ReportExportRules.sanitizeFileStem("Mrs. Patterson, 1412 Elm St."))
        assertEquals("Line one line two", ReportExportRules.sanitizeFileStem("Line one\nline two"))
        assertEquals("Report", ReportExportRules.sanitizeFileStem("  ...  "))
        assertEquals("Report", ReportExportRules.sanitizeFileStem(""))
        assertEquals(80, ReportExportRules.sanitizeFileStem("x".repeat(200)).length)
    }

    @Test
    fun fileNameDateUsesAsciiDigitsWhateverTheLocale() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val cal = Calendar.getInstance(TimeZone.getDefault()).apply { clear(); set(2026, Calendar.JANUARY, 2) }
            assertEquals("P_2026-01-02.pdf", ReportExportRules.exportFileName("P", cal.timeInMillis, "pdf"))
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun labelsAreFixedAndRoleOnlyFollowsTheName() {
        assertEquals("Prepared by", ReportExportRules.PREPARED_BY_LABEL)
        assertEquals("Phone", ReportExportRules.PHONE_LABEL)
        assertEquals("Priya Raman · Field Inspection Engineer", ReportExportRules.preparedByValue("Priya Raman", " Field Inspection Engineer "))
        assertEquals("Dale Kowalski", ReportExportRules.preparedByValue("Dale Kowalski ", ""))
        assertEquals("Dale Kowalski", ReportExportRules.preparedByValue("Dale Kowalski", null))
    }

    @Test
    fun pageSizeDefaultsByRegion() {
        for (c in listOf("US", "CA", "MX", "PH", "us")) assertEquals(c, ReportPageSize.LETTER, ReportPageSize.defaultForCountry(c))
        for (c in listOf("GB", "DE", "IN", "AU", "", null)) assertEquals("$c", ReportPageSize.A4, ReportPageSize.defaultForCountry(c))
        assertEquals(ReportPageSize.LETTER, ReportPageSize.defaultFor(Locale.US))
        assertEquals(ReportPageSize.A4, ReportPageSize.defaultFor(Locale.UK))
        assertEquals(ReportPageSize.A4, ReportPageSize.fromStored("A4", ReportPageSize.LETTER))
        assertEquals(ReportPageSize.LETTER, ReportPageSize.fromStored(null, ReportPageSize.LETTER))
        assertEquals(ReportPageSize.A4, ReportPageSize.fromStored("LEGAL", ReportPageSize.A4))
    }

    @Test
    fun pageSizesMatchThePaper() {
        assertEquals(612 to 792, ReportPageSize.LETTER.widthPt to ReportPageSize.LETTER.heightPt)
        assertEquals(595 to 842, ReportPageSize.A4.widthPt to ReportPageSize.A4.heightPt)
        // Word twips are points * 20 (A4 is rounded to whole twips like Word does).
        assertEquals(ReportPageSize.LETTER.widthPt * 20, ReportPageSize.LETTER.widthTwips)
        assertEquals(16838, ReportPageSize.A4.heightTwips)
    }

    @Test
    fun projectLabelKeepsTheProjectNumberWhole() {
        val fits40 = { s: String -> s.length <= 40 }
        assertEquals("Pump Station 4 · #WCWD-2026-PS04", ReportExportRules.projectLabel("Pump Station 4", "WCWD-2026-PS04", fits = fits40))
        val shortened = ReportExportRules.projectLabel(
            "Mrs. Patterson, 1412 Elm St roof tear-off", "WCWD-2026-PS04", prefix = "Kowalski Roofing  ·  ", fits = { it.length <= 60 }
        )
        assertTrue(shortened, shortened.endsWith("… · #WCWD-2026-PS04"))
        assertTrue(shortened, shortened.startsWith("Kowalski Roofing  ·  Mrs. Patterson"))
        assertTrue(shortened.length <= 60)
        // No number: just the (shortened) name.
        assertEquals("Unit 3B move…", ReportExportRules.projectLabel("Unit 3B move-out", null, fits = { it.length <= 13 }))
        // Too narrow even for the prefix: the prefix goes before the number does.
        assertEquals("P… · #ID-1", ReportExportRules.projectLabel("Project", "ID-1", prefix = "Company  ·  ", fits = { it.length <= 10 }))
    }

    @Test
    fun backupShareNameIsSafeZip() {
        assertEquals("ProjectReporter_Backup_20261229_1308.zip", BackupShare.shareFileName("ProjectReporter_Backup_20261229_1308.zip"))
        assertEquals("My backup.zip", BackupShare.shareFileName("My backup"))
        assertEquals("a_b.zip", BackupShare.shareFileName("a/b.zip"))
        assertEquals("ProjectReporter_Backup.zip", BackupShare.shareFileName(null))
        assertEquals("ProjectReporter_Backup.zip", BackupShare.shareFileName(" "))
    }

    @Test
    fun reportShareNameKeepsTheDownloadsName() {
        assertEquals("Project_2026-12-29.pdf", ReportShare.shareFileName("Project_2026-12-29.pdf", "pdf"))
        // MediaStore's " (1)" for a taken name stays, so the copy matches the file in Downloads.
        assertEquals("Project_2026-12-29 (1).docx", ReportShare.shareFileName("Project_2026-12-29 (1).docx", "docx"))
        assertEquals("Site.pdf", ReportShare.shareFileName("Site.PDF", ".pdf"))
        assertEquals("Site.pdf", ReportShare.shareFileName("Site", "pdf"))
        assertEquals("a_b.pdf", ReportShare.shareFileName("a/b.pdf", "pdf"))
        assertEquals("Report.pdf", ReportShare.shareFileName(null, "pdf"))
        assertEquals("Report.docx", ReportShare.shareFileName(" .docx", "docx"))
    }

    private fun timedPhoto(overlay: String, unknown: Boolean) = PhotoEntity(
        projectId = "p", imageUri = "file:///x.jpg", timestampOverlay = overlay,
        annotation = "", captureTimeUnknown = unknown
    )

    @Test
    fun exportCaptionSaysImportedWhenCaptureTimeIsUnknown() {
        val known = timedPhoto("2026-12-29 12:59:00", unknown = false)
        val imported = timedPhoto("2026-12-29 12:59:00", unknown = true)
        assertEquals("Captured 2026-12-29 12:59:00", ReportExportRules.photoTimeCaption(known, includeTimestamp = true))
        assertEquals("Imported 2026-12-29 12:59:00", ReportExportRules.photoTimeCaption(imported, includeTimestamp = true))
        assertEquals("", ReportExportRules.photoTimeCaption(imported, includeTimestamp = false))
        assertEquals("", ReportExportRules.photoTimeCaption(timedPhoto("", unknown = false), includeTimestamp = true))
    }

    @Test
    fun compactGridCaptionStillMarksImports() {
        val known = timedPhoto("2026-12-29 12:59:00", unknown = false)
        val imported = timedPhoto("2026-12-29 12:59:00", unknown = true)
        assertEquals("2026-12-29 12:59:00", ReportExportRules.compactPhotoTimeCaption(known, includeTimestamp = true))
        assertEquals("Imported 2026-12-29 12:59:00", ReportExportRules.compactPhotoTimeCaption(imported, includeTimestamp = true))
        assertEquals("", ReportExportRules.compactPhotoTimeCaption(known, includeTimestamp = false))
        assertEquals("", ReportExportRules.compactPhotoTimeCaption(timedPhoto(" ", unknown = true), includeTimestamp = true))
    }
}
