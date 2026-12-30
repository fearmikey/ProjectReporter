package com.fearmikey.projectreporter.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fearmikey.projectreporter.ui.component.ScrollbarGutter
import com.fearmikey.projectreporter.ui.component.TooltipIconButton
import com.fearmikey.projectreporter.ui.component.VerticalScrollbar
import com.fearmikey.projectreporter.ui.theme.StatusBarContentFor
import com.fearmikey.projectreporter.ui.viewmodel.MainViewModel
import com.fearmikey.projectreporter.ui.viewmodel.ProfileState
import com.fearmikey.projectreporter.util.RoleLabels
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val FieldsSaver = Saver<ProjectFormFields?, ArrayList<String>>(
    save = { it?.let { fields -> ArrayList(fields.toList()) } },
    restore = { ProjectFormFields.fromList(it) }
)

/**
 * Full-screen form for a new site report ([projectId] null) or for editing one. Replaces the old
 * New Site Report / Edit Site Report dialogs, which got cramped on small phones with large text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectFormScreen(
    projectId: String?,
    onClose: () -> Unit,
    onCreated: (projectId: String) -> Unit,
    onSaved: (oldId: String, newId: String) -> Unit,
    viewModel: MainViewModel = hiltViewModel()
) {
    val isEdit = projectId != null
    // Both saveable, so typed text and the dirty check survive rotation and process death.
    var fields by rememberSaveable(stateSaver = FieldsSaver) { mutableStateOf<ProjectFormFields?>(null) }
    var original by rememberSaveable(stateSaver = FieldsSaver) { mutableStateOf<ProjectFormFields?>(null) }
    var role by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var nameHadFocus by remember { mutableStateOf(false) }
    var numberError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(projectId) {
        val profile = (viewModel.profileState.first { it is ProfileState.Success } as ProfileState.Success).profile
        role = profile?.role.orEmpty()
        if (fields != null) return@LaunchedEffect // restored after rotation
        if (projectId == null) {
            val start = ProjectFormLogic.newReportFields(profile?.engineerName, profile?.engineerPhone)
            original = start
            fields = start
        } else {
            viewModel.loadProject(projectId) { project ->
                if (project == null) {
                    onClose() // deleted meanwhile
                } else {
                    val start = ProjectFormLogic.editFields(
                        displayProjectNumber = project.displayProjectNumber,
                        projectName = project.projectName,
                        clientCompany = project.clientCompany,
                        poc = project.poc,
                        pocPhone = project.phoneNumber,
                        preparedBy = project.engineerName,
                        preparedByPhone = project.engineerPhone,
                        summary = project.notes
                    )
                    original = start
                    fields = start
                }
            }
        }
    }

    val current = fields
    val dirty = current != null && original != null && ProjectFormLogic.isDirty(current, original!!)
    val canSubmit = current != null && ProjectFormLogic.canSubmit(current) && !submitting

    fun requestClose() {
        if (dirty) showDiscardConfirm = true else onClose()
    }

    fun submit() {
        val f = current?.trimmed() ?: return
        if (!ProjectFormLogic.canSubmit(f) || submitting) return
        submitting = true
        fun showNumberError() {
            submitting = false
            numberError = ProjectFormLogic.PROJECT_NUMBER_IN_USE
            scope.launch { scrollState.animateScrollTo(0) }
        }
        if (projectId == null) {
            val newId = ProjectFormLogic.newProjectId(f.projectNumber)
            val create = {
                viewModel.createProject(newId, f.projectName, f.preparedBy, f.preparedByPhone, f.clientCompany, f.poc, f.pocPhone, f.summary)
                onCreated(newId)
            }
            if (f.projectNumber.isNotBlank()) {
                viewModel.checkProjectExists(newId) { exists -> if (exists) showNumberError() else create() }
            } else {
                create()
            }
        } else {
            val newId = ProjectFormLogic.editedProjectId(
                typedNumber = f.projectNumber,
                currentProjectId = projectId,
                currentDisplayNumber = projectId.takeUnless { it.startsWith("proj_") }
            )
            viewModel.updateProject(projectId, newId, f.projectName, f.preparedBy, f.preparedByPhone, f.clientCompany, f.poc, f.pocPhone, f.summary) { success ->
                if (success) onSaved(projectId, newId) else showNumberError()
            }
        }
    }

    BackHandler { requestClose() }
    StatusBarContentFor(MaterialTheme.colorScheme.primary)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isEdit) "Edit site report" else "New site report",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    TooltipIconButton(label = "Close", onClick = { requestClose() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { submit() },
                        enabled = canSubmit,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.55f)
                        )
                    ) {
                        Text(
                            if (isEdit) "Save" else "Create",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                // Shrinks the form above the keyboard, so the focused field scrolls into view.
                .imePadding()
        ) {
            if (current == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp + ScrollbarGutter, top = 16.dp, bottom = 24.dp)
                ) {
                    val next = KeyboardOptions(imeAction = ImeAction.Next)
                    OutlinedTextField(
                        value = current.projectNumber,
                        onValueChange = {
                            fields = current.copy(projectNumber = it)
                            numberError = null
                        },
                        label = { FieldLabel("Project Number") },
                        isError = numberError != null,
                        supportingText = { Text(numberError ?: "Optional") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next
                    )
                    val nameHint = ProjectFormLogic.nameSupportingText(current, nameTouched, isEdit)
                    OutlinedTextField(
                        value = current.projectName,
                        onValueChange = {
                            fields = current.copy(projectName = it)
                            nameTouched = true
                        },
                        label = { FieldLabel("Project Name") },
                        isError = nameHint != null,
                        supportingText = nameHint?.let { { Text(it) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (nameHadFocus && !state.isFocused) nameTouched = true
                                nameHadFocus = state.isFocused
                            },
                        singleLine = true,
                        keyboardOptions = next.copy(capitalization = KeyboardCapitalization.Words)
                    )
                    OutlinedTextField(
                        value = current.clientCompany,
                        onValueChange = { fields = current.copy(clientCompany = it) },
                        label = { FieldLabel("Client Company") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next.copy(capitalization = KeyboardCapitalization.Words)
                    )
                    OutlinedTextField(
                        value = current.poc,
                        onValueChange = { fields = current.copy(poc = it) },
                        label = { FieldLabel("Point of Contact") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next.copy(capitalization = KeyboardCapitalization.Words)
                    )
                    OutlinedTextField(
                        value = current.pocPhone,
                        onValueChange = { fields = current.copy(pocPhone = it) },
                        label = { FieldLabel("POC Phone") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next.copy(keyboardType = KeyboardType.Phone)
                    )
                    OutlinedTextField(
                        value = current.preparedBy,
                        onValueChange = { fields = current.copy(preparedBy = it) },
                        label = { FieldLabel(RoleLabels.nameLabel(role)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next.copy(capitalization = KeyboardCapitalization.Words)
                    )
                    OutlinedTextField(
                        value = current.preparedByPhone,
                        onValueChange = { fields = current.copy(preparedByPhone = it) },
                        label = { FieldLabel(RoleLabels.phoneLabel(role)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = next.copy(keyboardType = KeyboardType.Phone)
                    )
                    OutlinedTextField(
                        value = current.summary,
                        onValueChange = { fields = current.copy(summary = it) },
                        label = { FieldLabel("Project summary") },
                        supportingText = { Text("Printed on the report") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                }
                VerticalScrollbar(scrollState)
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard changes?") },
            text = {
                Text(
                    if (isEdit) "Your unsaved changes to this report will be lost."
                    else "This report hasn't been created yet. What you typed will be lost."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onClose()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep editing") }
            }
        )
    }
}

/**
 * One-line field label. A label that wraps hangs into the field once it floats onto the border
 * (large text), so labels match the report's short wording and end in "…" if they still don't fit.
 */
@Composable
private fun FieldLabel(text: String) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
