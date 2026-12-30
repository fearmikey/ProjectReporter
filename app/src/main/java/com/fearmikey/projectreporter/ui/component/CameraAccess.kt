package com.fearmikey.projectreporter.ui.component

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** What a tap on "Take Photo" should do, given the camera permission state. */
enum class CameraTapAction { OPEN_CAMERA, REQUEST_PERMISSION }

/** Why the camera can't be used after a request was answered. */
enum class CameraDenial {
    /** Android will ask again next time. */
    CAN_ASK_AGAIN,

    /** "Don't ask again" (or denied twice): only App settings can turn it back on. */
    BLOCKED
}

/** Pure decisions behind the camera permission flow, kept out of the composables for tests. */
object CameraPermissionLogic {
    fun onTap(granted: Boolean): CameraTapAction =
        if (granted) CameraTapAction.OPEN_CAMERA else CameraTapAction.REQUEST_PERMISSION

    /**
     * After a denied request: Android only shows a rationale when it will still prompt again.
     * With no rationale right after a denial, the prompt is gone for good.
     */
    fun afterDenial(shouldShowRationale: Boolean): CameraDenial =
        if (shouldShowRationale) CameraDenial.CAN_ASK_AGAIN else CameraDenial.BLOCKED
}

fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** Opens this app's page in Android settings, where permissions can be turned back on. */
fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

internal tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

/** True when Android will show its permission prompt again for [permission]. */
fun Context.canAskAgain(permission: String): Boolean =
    findActivityOrNull()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } ?: true

/**
 * Returns a function that opens the camera when allowed, or asks for the camera permission
 * first. When the user says no, a dialog explains that gallery import and notes still work and
 * offers "Try again" or, once Android stops asking, "Open App settings".
 */
@Composable
fun rememberCameraGate(onGranted: () -> Unit, onImportInstead: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnGranted by rememberUpdatedState(onGranted)
    var denial by rememberSaveable { mutableStateOf<CameraDenial?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            denial = null
            currentOnGranted()
        } else {
            denial = CameraPermissionLogic.afterDenial(context.canAskAgain(Manifest.permission.CAMERA))
        }
    }

    denial?.let { reason ->
        CameraDeniedDialog(
            denial = reason,
            onTryAgain = {
                denial = null
                launcher.launch(Manifest.permission.CAMERA)
            },
            onOpenSettings = {
                denial = null
                context.openAppSettings()
            },
            onImportInstead = {
                denial = null
                onImportInstead()
            },
            onDismiss = { denial = null }
        )
    }

    return {
        when (CameraPermissionLogic.onTap(context.hasCameraPermission())) {
            CameraTapAction.OPEN_CAMERA -> currentOnGranted()
            CameraTapAction.REQUEST_PERMISSION -> launcher.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
private fun CameraDeniedDialog(
    denial: CameraDenial,
    onTryAgain: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportInstead: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.NoPhotography, contentDescription = null) },
        title = { Text("Camera is off") },
        text = {
            // Scrolls at large text sizes so the buttons below stay visible.
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    if (denial == CameraDenial.BLOCKED) {
                        "Camera access is turned off for ProjectReporter. To take photos here, open App settings, " +
                            "tap Permissions, then Camera, and choose Allow."
                    } else {
                        "ProjectReporter needs camera access to take photos for your reports."
                    }
                )
                Text("You can still add photos from your gallery and write notes without it.")
                // Lives in the scrolling body (not with the dialog buttons) so all actions stay
                // reachable at large text sizes.
                OutlinedButton(onClick = onImportInstead, modifier = Modifier.fillMaxWidth()) {
                    Text("Add from gallery")
                }
            }
        },
        confirmButton = {
            if (denial == CameraDenial.BLOCKED) {
                Button(onClick = onOpenSettings) { Text("Open App settings") }
            } else {
                Button(onClick = onTryAgain) { Text("Try again") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        }
    )
}
