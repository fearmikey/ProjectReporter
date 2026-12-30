package com.fearmikey.projectreporter.ui.screen

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fearmikey.projectreporter.ui.component.CameraDenial
import com.fearmikey.projectreporter.ui.component.CameraPermissionLogic
import com.fearmikey.projectreporter.ui.component.VerticalScrollbar
import com.fearmikey.projectreporter.ui.component.canAskAgain
import com.fearmikey.projectreporter.ui.component.openAppSettings

/** Runtime permissions requested during onboarding, in order. */
private enum class PermissionStep {
    CAMERA,
    LOCATION,
    NOTIFICATIONS;

    val permissions: Array<String>
        get() = when (this) {
            CAMERA -> arrayOf(Manifest.permission.CAMERA)
            LOCATION -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                emptyArray() // Granted implicitly before Android 13
            }
        }

    /** A step is done if every permission is granted (or not applicable on this OS version). */
    fun isSatisfied(context: Context): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

/** Returns the first step at or after [from] that still needs user action, or null if all are done. */
private fun nextPendingStep(context: Context, from: Int): PermissionStep? =
    PermissionStep.entries.drop(from).firstOrNull { !it.isSatisfied(context) }

@Composable
fun PermissionScreen(
    onPermissionsGranted: () -> Unit
) {
    val context = LocalContext.current
    var currentStep by remember { mutableStateOf(nextPendingStep(context, 0)) }
    // Set once the camera was refused; BLOCKED means only App settings can turn it on again.
    var cameraDenial by remember { mutableStateOf<CameraDenial?>(null) }

    fun advance() {
        val step = currentStep ?: return
        currentStep = nextPendingStep(context, step.ordinal + 1)
        if (currentStep == null) onPermissionsGranted()
    }

    // Everything already granted (e.g. returning user) – nothing to show.
    LaunchedEffect(Unit) {
        if (currentStep == null) onPermissionsGranted()
    }

    // Coming back from App settings with the camera turned on moves on by itself.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (currentStep == PermissionStep.CAMERA && PermissionStep.CAMERA.isSatisfied(context)) {
            cameraDenial = null
            advance()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val denied = results.isNotEmpty() && results.values.any { !it }
        if (currentStep == PermissionStep.CAMERA && denied) {
            // Stay on this step and explain; the user can still skip it.
            cameraDenial = CameraPermissionLogic.afterDenial(context.canAskAgain(Manifest.permission.CAMERA))
        } else {
            advance()
        }
    }

    when (val step = currentStep) {
        PermissionStep.CAMERA -> {
            val blocked = cameraDenial == CameraDenial.BLOCKED
            PermissionStepContent(
                icon = Icons.Default.CameraAlt,
                title = "Camera Access",
                description = "ProjectReporter uses the camera to take site photos for your reports.",
                note = when (cameraDenial) {
                    CameraDenial.BLOCKED ->
                        "Camera access is turned off. To turn it on, open App settings, tap Permissions, then Camera, " +
                            "and choose Allow. You can also skip this: gallery photos and notes work without the camera."
                    CameraDenial.CAN_ASK_AGAIN ->
                        "Without camera access you can still add photos from your gallery and write notes."
                    null -> "You can skip this for now and still add photos from your gallery and write notes."
                },
                buttonText = if (blocked) "Open App settings" else "Allow Camera",
                onGrant = {
                    if (blocked) context.openAppSettings() else launcher.launch(step.permissions)
                },
                onSkip = {
                    cameraDenial = null
                    advance()
                }
            )
        }
        PermissionStep.LOCATION -> PermissionStepContent(
            icon = Icons.Default.LocationOn,
            title = "Location Access (Optional)",
            description = "Location access is used to stamp GPS coordinates onto your photos. It is only needed " +
                "if you turn on the GPS watermark.",
            buttonText = "Allow Location",
            onGrant = { launcher.launch(step.permissions) },
            onSkip = ::advance
        )
        PermissionStep.NOTIFICATIONS -> PermissionStepContent(
            icon = Icons.Default.Notifications,
            title = "Notifications (Optional)",
            description = "Get notified when a PDF or Word report finishes exporting, with shortcuts to open the file or its folder.",
            buttonText = "Allow Notifications",
            onGrant = { launcher.launch(step.permissions) },
            onSkip = ::advance
        )
        null -> Unit
    }
}

/**
 * One permission step: the explanation scrolls (large text sizes need several screens), while
 * the Allow / Skip buttons stay pinned at the bottom so they are always reachable.
 */
@Composable
private fun PermissionStepContent(
    icon: ImageVector,
    title: String,
    description: String,
    buttonText: String,
    onGrant: () -> Unit,
    onSkip: () -> Unit,
    note: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
    ) {
        val scrollState = rememberScrollState()
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (note != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            VerticalScrollbar(scrollState)
        }
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
                Text(buttonText, textAlign = TextAlign.Center)
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text("Skip for now", textAlign = TextAlign.Center)
            }
        }
    }
}
