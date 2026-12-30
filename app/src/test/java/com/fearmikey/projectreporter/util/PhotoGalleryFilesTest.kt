package com.fearmikey.projectreporter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class PhotoGalleryFilesTest {

    private fun localMillis(text: String): Long =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(text)!!.time

    @Test
    fun extensionForMime_mapsKnownTypesAndFallsBackToJpg() {
        assertEquals("jpg", PhotoGalleryFiles.extensionForMime("image/jpeg"))
        assertEquals("png", PhotoGalleryFiles.extensionForMime("image/png"))
        assertEquals("heic", PhotoGalleryFiles.extensionForMime("IMAGE/HEIC"))
        assertEquals("webp", PhotoGalleryFiles.extensionForMime("image/webp"))
        assertEquals("jpg", PhotoGalleryFiles.extensionForMime(null))
        assertEquals("jpg", PhotoGalleryFiles.extensionForMime("application/octet-stream"))
    }

    @Test
    fun mimeForFileName_roundTripsWithExtension() {
        assertEquals("image/jpeg", PhotoGalleryFiles.mimeForFileName("1733850000000.jpg"))
        assertEquals("image/png", PhotoGalleryFiles.mimeForFileName("import_1.PNG"))
        assertEquals("image/heic", PhotoGalleryFiles.mimeForFileName("import_2.heic"))
        assertEquals("image/jpeg", PhotoGalleryFiles.mimeForFileName("no_extension"))
        for (ext in listOf("jpg", "png", "webp", "heic", "heif", "gif", "avif")) {
            assertEquals(ext, PhotoGalleryFiles.extensionForMime(PhotoGalleryFiles.mimeForFileName("a.$ext")))
        }
    }

    @Test
    fun parseExifDateTime_parsesValidValues() {
        assertEquals(localMillis("2026-12-10 14:30:05"), PhotoGalleryFiles.parseExifDateTime("2026:12:10 14:30:05"))
        // Some cameras append a NUL or sub-second suffix.
        assertEquals(localMillis("2026-12-10 14:30:05"), PhotoGalleryFiles.parseExifDateTime("2026:12:10 14:30:05\u0000"))
    }

    @Test
    fun parseExifDateTime_rejectsMissingZeroedAndMalformedValues() {
        assertNull(PhotoGalleryFiles.parseExifDateTime(null))
        assertNull(PhotoGalleryFiles.parseExifDateTime(""))
        assertNull(PhotoGalleryFiles.parseExifDateTime("0000:00:00 00:00:00"))
        assertNull(PhotoGalleryFiles.parseExifDateTime("2026:13:45 99:00:00"))
        assertNull(PhotoGalleryFiles.parseExifDateTime("not a date at all!!"))
        assertNull(PhotoGalleryFiles.parseExifDateTime("2026:12:10"))
    }

    @Test
    fun galleryFileName_sanitizesProjectName() {
        val ts = localMillis("2026-12-10 14:30:05")
        assertEquals("Bridge_Inspection_20261210_143005.jpg", PhotoGalleryFiles.galleryFileName("Bridge Inspection", ts, "jpg"))
        assertEquals("Site_4_Roof_20261210_143005.png", PhotoGalleryFiles.galleryFileName("  Site #4 / Roof?  ", ts, "png"))
        assertEquals("Photo_20261210_143005.jpg", PhotoGalleryFiles.galleryFileName("", ts, "jpg"))
        assertEquals("Photo_20261210_143005.jpg", PhotoGalleryFiles.galleryFileName("///", ts, "jpg"))
        val long = PhotoGalleryFiles.galleryFileName("A".repeat(100), ts, "jpg")
        assertEquals("A".repeat(40) + "_20261210_143005.jpg", long)
    }

    private val now = localMillis("2026-12-29 13:00:00")

    @Test
    fun importCaptureTime_prefersExifThenFileDates() {
        val exif = localMillis("2026-12-20 09:00:00")
        val taken = localMillis("2026-12-21 09:00:00")
        val modified = localMillis("2026-12-22 09:00:00")
        assertEquals(PhotoGalleryFiles.CaptureTime(exif, true), PhotoGalleryFiles.importCaptureTime(exif, taken, modified, now))
        assertEquals(PhotoGalleryFiles.CaptureTime(taken, true), PhotoGalleryFiles.importCaptureTime(null, taken, modified, now))
        assertEquals(PhotoGalleryFiles.CaptureTime(modified, true), PhotoGalleryFiles.importCaptureTime(null, null, modified, now))
    }

    @Test
    fun importCaptureTime_withoutAnyDateIsImportTimeMarkedUnknown() {
        assertEquals(PhotoGalleryFiles.CaptureTime(now, false), PhotoGalleryFiles.importCaptureTime(null, null, null, now))
        // Unset clocks (1970, 0) and far-future dates aren't capture times.
        val future = now + 3L * 24 * 60 * 60 * 1000
        assertEquals(PhotoGalleryFiles.CaptureTime(now, false), PhotoGalleryFiles.importCaptureTime(0L, 1000L, future, now))
    }

    @Test
    fun shutterTimeFromFileName_readsCameraNamesOnly() {
        assertEquals(1798570763875L, PhotoGalleryFiles.shutterTimeFromFileName("1798570763875.jpg"))
        assertNull(PhotoGalleryFiles.shutterTimeFromFileName("import_1798570763875.jpg"))
        assertNull(PhotoGalleryFiles.shutterTimeFromFileName("restored_1798570763875_photo_10_1.jpg"))
        assertNull(PhotoGalleryFiles.shutterTimeFromFileName("12.jpg"))
        assertNull(PhotoGalleryFiles.shutterTimeFromFileName(".jpg"))
    }
}

class LocationAccessTest {
    @Test
    fun denialWithoutRationaleMeansAndroidStoppedAsking() {
        assertEquals(LocationAccess.Denial.CAN_ASK_AGAIN, LocationAccess.denial(shouldShowRationale = true))
        assertEquals(LocationAccess.Denial.BLOCKED, LocationAccess.denial(shouldShowRationale = false))
    }

    @Test
    fun logoVersionQueryChangesWithTheFile() {
        assertEquals("v=1798570763875", CompanyLogo.versionQuery(1798570763875L))
    }
}
