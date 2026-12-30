package com.fearmikey.projectreporter.ui.component

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fearmikey.projectreporter.util.ExportedReport

/** Snackbar content for a finished export: the file name plus Share and Open buttons. */
class ExportSnackbarVisuals(val report: ExportedReport) : SnackbarVisuals {
    override val message: String = "Saved ${report.displayName} to Downloads"
    override val actionLabel: String = "Open"
    override val withDismissAction: Boolean = true
    // Stays until dismissed or replaced: the buttons are the point, and ten seconds is too short
    // to read a long file name and decide (users with large fonts or a screen reader need longer).
    override val duration: SnackbarDuration = SnackbarDuration.Indefinite
}

/**
 * Snackbar host content for the project screen: export results get Share + Open (buttons on
 * their own line so long file names and large fonts still fit); everything else is the
 * standard snackbar.
 */
@Composable
fun ReportScreenSnackbar(data: SnackbarData) {
    val visuals = data.visuals
    if (visuals !is ExportSnackbarVisuals) {
        Snackbar(data, modifier = Modifier.padding(12.dp))
        return
    }
    val context = LocalContext.current
    Snackbar(
        modifier = Modifier.padding(12.dp),
        actionOnNewLine = true,
        action = {
            Row {
                TextButton(onClick = {
                    data.dismiss()
                    ExportIntents.share(context, visuals.report)
                }) { Text("Share", color = MaterialTheme.colorScheme.inversePrimary) }
                TextButton(onClick = {
                    data.performAction()
                    ExportIntents.open(context, visuals.report)
                }) { Text("Open", color = MaterialTheme.colorScheme.inversePrimary) }
            }
        },
        dismissAction = {
            IconButton(onClick = { data.dismiss() }) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss")
            }
        }
    ) {
        Text(visuals.message)
    }
}

/** Share sheet / viewer intents for an exported report (a MediaStore Downloads uri the app owns). */
object ExportIntents {
    fun shareIntent(report: ExportedReport): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = report.mimeType
            putExtra(Intent.EXTRA_STREAM, report.uri)
            putExtra(Intent.EXTRA_SUBJECT, report.displayName.substringBeforeLast('.'))
            clipData = ClipData.newRawUri(report.displayName, report.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Share report")
    }

    fun openIntent(report: ExportedReport): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(report.uri, report.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun share(context: Context, report: ExportedReport) =
        start(context, shareIntent(report), "No app available to share with")

    fun open(context: Context, report: ExportedReport) =
        start(context, openIntent(report), "No app can open this file. It's in your Downloads folder.")

    private fun start(context: Context, intent: Intent, fallback: String) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, fallback, Toast.LENGTH_LONG).show()
        }
    }
}
