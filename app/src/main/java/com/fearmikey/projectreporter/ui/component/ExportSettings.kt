package com.fearmikey.projectreporter.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.projectreporter.data.repository.SettingsRepository
import com.fearmikey.projectreporter.util.ReportPageSize
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/** Backs the report page size row in Settings. */
@HiltViewModel
class ReportPageSizeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val pageSize: StateFlow<ReportPageSize> = settingsRepository.reportPageSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportPageSize.defaultFor(Locale.getDefault()))

    fun setPageSize(size: ReportPageSize) {
        viewModelScope.launch { settingsRepository.setReportPageSize(size) }
    }
}

/** Settings row: paper size for PDF and Word reports (Letter or A4). */
@Composable
fun ReportPageSizeSetting(viewModel: ReportPageSizeViewModel = hiltViewModel()) {
    val pageSize by viewModel.pageSize.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text("Report Page Size") },
        supportingContent = { Text("${pageSize.label}, for PDF and Word reports") },
        leadingContent = { Icon(Icons.Default.Description, contentDescription = null) },
        modifier = Modifier.clickable { showDialog = true }
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Report Page Size") },
            text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                    ReportPageSize.entries.forEach { size ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = size == pageSize,
                                    role = Role.RadioButton,
                                    onClick = {
                                        viewModel.setPageSize(size)
                                        showDialog = false
                                    }
                                )
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(selected = size == pageSize, onClick = null)
                            Text(size.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Shown after a data backup was saved: says what is in it and offers to send it to another
 * app (Drive, email, ...), because a backup that only lives on the phone is lost with it.
 */
@Composable
fun BackupSavedDialog(projectCount: Int, onSend: () -> Unit, onDismiss: () -> Unit) {
    // At large text sizes AlertDialog's button row drew the two-line Send button over Done,
    // so the buttons are stacked explicitly then.
    val stackButtons = LocalDensity.current.fontScale >= 1.5f
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup Saved") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "The backup has ${if (projectCount == 1) "1 project" else "$projectCount projects"} " +
                        "with all photos, notes, your profile and settings."
                )
                Text("Keep a copy off this phone", style = MaterialTheme.typography.titleSmall)
                Text(
                    "If this phone is lost or broken, a backup stored on it is gone too. " +
                        "Send it to Google Drive, email, Nextcloud or another app."
                )
            }
        },
        confirmButton = {
            if (stackButtons) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSend) { Text("Send to another app") }
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            } else {
                Button(onClick = onSend) { Text("Send to another app") }
            }
        },
        dismissButton = if (stackButtons) null else {
            { TextButton(onClick = onDismiss) { Text("Done") } }
        }
    )
}
