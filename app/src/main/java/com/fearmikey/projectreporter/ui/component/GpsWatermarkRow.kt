package com.fearmikey.projectreporter.ui.component

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.fearmikey.projectreporter.util.LocationAccess

/**
 * Settings row for the GPS watermark. Turning it on asks for location first; it only turns on
 * when access is granted. After a "Don't allow" it explains why, and once Android stops asking
 * it offers App settings instead. The switch shows off while location access is missing.
 */
@Composable
fun GpsWatermarkRow(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var hasLocation by remember { mutableStateOf(LocationAccess.isGranted(context)) }
    var denial by rememberSaveable { mutableStateOf<LocationAccess.Denial?>(null) }

    // Re-check when coming back, e.g. from App settings.
    LifecycleResumeEffect(Unit) {
        hasLocation = LocationAccess.isGranted(context)
        onPauseOrDispose { }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            hasLocation = true
            onEnabledChange(true)
        } else {
            val activity = context.findActivity()
            val rationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
            denial = LocationAccess.denial(rationale)
        }
    }

    ListItem(
        headlineContent = { Text("GPS Location Watermark") },
        supportingContent = {
            Text(
                if (enabled && !hasLocation) "Location access is off. Turn this on to allow it."
                else "Burn latitude & longitude coordinates onto photos"
            )
        },
        trailingContent = {
            Switch(
                checked = enabled && hasLocation,
                onCheckedChange = { on ->
                    when {
                        !on -> onEnabledChange(false)
                        hasLocation -> onEnabledChange(true)
                        else -> permissionLauncher.launch(LocationAccess.PERMISSIONS)
                    }
                }
            )
        }
    )

    denial?.let { reason ->
        val blocked = reason == LocationAccess.Denial.BLOCKED
        AlertDialog(
            onDismissRequest = { denial = null },
            title = { Text("Location needed for GPS watermarks") },
            text = {
                Text(
                    "To print GPS coordinates on your photos, ProjectReporter reads your location when you " +
                        "take a photo. It stays on your phone." +
                        if (blocked) "\n\nLocation is turned off for this app. Open App settings, tap Permissions, " +
                            "then Location, and choose \"Allow only while using the app\"." else "",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    denial = null
                    if (blocked) {
                        context.startActivity(LocationAccess.appSettingsIntent(context))
                    } else {
                        permissionLauncher.launch(LocationAccess.PERMISSIONS)
                    }
                }) { Text(if (blocked) "Open App settings" else "Try again") }
            },
            dismissButton = {
                TextButton(onClick = { denial = null }) { Text("Not now") }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
