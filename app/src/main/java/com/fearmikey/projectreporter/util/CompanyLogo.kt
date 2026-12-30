package com.fearmikey.projectreporter.util

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * The company logo is always stored as `files/company_logo.png`. Its settings uri carries the
 * file's modification time as `?v=`, so a replaced logo gets a new uri: image loaders that cache
 * by uri (the Settings row thumbnail, the home screen) then show the new logo instead of the old
 * one. File readers ignore the query.
 */
object CompanyLogo {
    const val FILE_NAME = "company_logo.png"

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    /** Settings uri for the logo file as it is now (call after writing the file). */
    fun versionedUri(file: File): String =
        Uri.fromFile(file).buildUpon().encodedQuery(versionQuery(file.lastModified())).build().toString()

    /** `v=<millis>` (pure, JVM-tested). */
    fun versionQuery(lastModified: Long): String = "v=$lastModified"
}
