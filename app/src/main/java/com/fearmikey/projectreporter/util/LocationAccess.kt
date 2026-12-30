package com.fearmikey.projectreporter.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Location permission checks for the GPS watermark. */
object LocationAccess {

    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** True when precise or approximate location is granted. */
    fun isGranted(context: Context): Boolean = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** What to show after the user said no to the location request. */
    enum class Denial {
        /** Android will still ask again: explain and offer to ask again. */
        CAN_ASK_AGAIN,
        /** Android won't show the request again: explain and offer App settings. */
        BLOCKED
    }

    /**
     * After a denied request, Android shows a rationale flag only while it would still show the
     * request; when it's false the user chose "Don't allow" twice (or "Don't ask again").
     */
    fun denial(shouldShowRationale: Boolean): Denial =
        if (shouldShowRationale) Denial.CAN_ASK_AGAIN else Denial.BLOCKED

    /** The app's page in Android settings, where permissions can be turned back on. */
    fun appSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
