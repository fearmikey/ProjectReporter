package com.fearmikey.projectreporter.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.fearmikey.projectreporter.data.entity.ProjectEntity
import com.fearmikey.projectreporter.ui.component.EditProjectDialog
import com.fearmikey.projectreporter.ui.component.ScrollbarGutter
import com.fearmikey.projectreporter.ui.component.StringSetSaver
import com.fearmikey.projectreporter.ui.component.TooltipIconButton
import com.fearmikey.projectreporter.ui.component.VerticalScrollbar
import com.fearmikey.projectreporter.ui.component.rememberAppHaptics
import com.fearmikey.projectreporter.ui.theme.StatusBarContentFor
import com.fearmikey.projectreporter.ui.viewmodel.MainViewModel
import com.fearmikey.projectreporter.ui.viewmodel.SettingsViewModel
import com.fearmikey.projectreporter.util.RoleLabels
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    onProjectClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onRecycleBinClick: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val themeSettings by settingsViewModel.themeSettings.collectAsStateWithLifecycle()
    val deletedItemCount by viewModel.deletedItemCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var projectToEdit by remember { mutableStateOf<ProjectEntity?>(null) }
    val projectListState = rememberLazyListState()

    // Saveable, so a selection survives rotation.
    var isSelectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedProjectIds by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(setOf<String>()) }
    var showMenu by remember { mutableStateOf(false) }
    var showSelectionMenu by remember { mutableStateOf(false) }
    // Measured FAB height, used to pad the end of the list so the last card can scroll clear of it.
    var fabHeightPx by remember { mutableIntStateOf(0) }
    val fabHeight = with(LocalDensity.current) { fabHeightPx.toDp() }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedProjectIds = emptySet()
    }

    val selectedProjects = projects.filter { it.projectId in selectedProjectIds }

    /** Soft-deletes projects into the Recycle Bin and offers an Undo snackbar. */
    fun moveToRecycleBin(toDelete: List<ProjectEntity>) {
        if (toDelete.isEmpty()) return
        viewModel.softDeleteProjects(toDelete)
        haptics.movedToBin()
        val message = if (toDelete.size == 1) {
            "\"${toDelete.first().projectName}\" moved to Recycle Bin"
        } else {
            "${toDelete.size} reports moved to Recycle Bin"
        }
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreProjects(toDelete)
                haptics.restored()
            }
        }
    }

    StatusBarContentFor(
        if (isSelectionMode) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (isSelectionMode) {
                        Text("${selectedProjectIds.size} selected", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (themeSettings.companyLogoUri != null) {
                                AsyncImage(
                                    model = themeSettings.companyLogoUri,
                                    contentDescription = "Company Logo",
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(MaterialTheme.shapes.small),
                                    contentScale = ContentScale.Fit
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Text(
                                "Site Service Reports",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        TooltipIconButton(label = "Clear selection", onClick = {
                            isSelectionMode = false
                            selectedProjectIds = emptySet()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection")
                        }
                    }
                },
                actions = {
                    // The right-most slot is the labeled overflow menu in selection mode and Settings
                    // otherwise, so Delete never lands where Settings or the Recycle Bin used to be.
                    if (isSelectionMode) {
                        TooltipIconButton(
                            label = "Delete selected",
                            onClick = { showDeleteConfirm = true },
                            enabled = selectedProjectIds.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected")
                        }
                        Box {
                            TooltipIconButton(label = "More options", onClick = { showSelectionMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(expanded = showSelectionMenu, onDismissRequest = { showSelectionMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Select all") },
                                    leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                                    onClick = {
                                        showSelectionMenu = false
                                        selectedProjectIds = projects.map { it.projectId }.toSet()
                                        haptics.selectionChanged()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit report details") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    enabled = selectedProjectIds.size == 1,
                                    onClick = {
                                        showSelectionMenu = false
                                        projectToEdit = projects.find { it.projectId == selectedProjectIds.first() }
                                    }
                                )
                            }
                        }
                    } else {
                        Box {
                            TooltipIconButton(label = "More options", onClick = { showMenu = true }) {
                                BadgedBox(
                                    badge = { if (deletedItemCount > 0) Badge() }
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                                }
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Select reports") },
                                    leadingIcon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                                    enabled = projects.isNotEmpty(),
                                    onClick = {
                                        showMenu = false
                                        isSelectionMode = true
                                        selectedProjectIds = emptySet()
                                        haptics.selectionChanged()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (deletedItemCount > 0) "Recycle Bin (${if (deletedItemCount > 99) "99+" else deletedItemCount})"
                                            else "Recycle Bin"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onRecycleBinClick()
                                    }
                                )
                            }
                        }
                        TooltipIconButton(label = "Settings", onClick = onSettingsClick) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isSelectionMode) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                    titleContentColor = if (isSelectionMode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = if (isSelectionMode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = if (isSelectionMode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            // Hidden on the empty screen (it has its own button) and while selecting.
            if (projects.isNotEmpty() && !isSelectionMode) ExtendedFloatingActionButton(
                onClick = { showDialog = true },
                modifier = Modifier.onSizeChanged { fabHeightPx = it.height },
                icon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(28.dp)) },
                text = { Text("New Report", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(8.dp)
            )
        }
    ) { padding ->
        if (projects.isEmpty()) {
            EmptyDashboard(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onCreateClick = { showDialog = true }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                LazyColumn(
                    state = projectListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 16.dp,
                        end = 16.dp,
                        bottom = if (isSelectionMode) 16.dp else fabHeight + 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects, key = { it.projectId }) { project ->
                        val isSelected = selectedProjectIds.contains(project.projectId)
                        ProjectCard(
                            project = project,
                            role = profile?.role ?: "",
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedProjectIds = if (isSelected) selectedProjectIds - project.projectId else selectedProjectIds + project.projectId
                                    haptics.selectionToggled(!isSelected)
                                } else {
                                    onProjectClick(project.projectId)
                                }
                            },
                            onLongClick = {
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedProjectIds = setOf(project.projectId)
                                } else {
                                    selectedProjectIds = if (isSelected) selectedProjectIds - project.projectId else selectedProjectIds + project.projectId
                                }
                            },
                            onEditClick = {
                                projectToEdit = project
                            }
                        )
                    }
                }
                VerticalScrollbar(
                    projectListState,
                    Modifier.padding(bottom = if (isSelectionMode) 0.dp else fabHeight + 16.dp)
                )
            }
        }

        if (showDeleteConfirm) {
            val single = selectedProjects.size == 1
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                title = {
                    Text(
                        if (single) "Delete \"${selectedProjects.first().projectName}\"?"
                        else "Delete ${selectedProjects.size} reports?"
                    )
                },
                text = {
                    Text(
                        if (single) {
                            "This report and all its photos and notes will be moved to the Recycle Bin, where you can restore it for 30 days."
                        } else {
                            "These reports and all their photos and notes will be moved to the Recycle Bin, where you can restore them for 30 days."
                        }
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            moveToRecycleBin(selectedProjects)
                            selectedProjectIds = emptySet()
                            isSelectionMode = false
                            showDeleteConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showDialog) {
            CreateProjectDialog(
                initialEngineerName = profile?.engineerName ?: "",
                initialEngineerPhone = profile?.engineerPhone ?: "",
                role = profile?.role ?: "",
                onDismiss = { showDialog = false },
                onCheckExists = { checkId, callback -> viewModel.checkProjectExists(checkId, callback) },
                onConfirm = { id, name, engineer, engPhone, client, poc, phone, notes ->
                    viewModel.createProject(id, name, engineer, engPhone, client, poc, phone, notes)
                    showDialog = false
                    onProjectClick(id)
                }
            )
        }

        projectToEdit?.let { project ->
            EditProjectDialog(
                project = project,
                role = profile?.role ?: "",
                onDismiss = { projectToEdit = null },
                onConfirm = { oldId, newId, newName, newEngineer, newEngineerPhone, newClientCompany, newPoc, newPhone, newNotes, onResult ->
                    viewModel.updateProject(oldId, newId, newName, newEngineer, newEngineerPhone, newClientCompany, newPoc, newPhone, newNotes) { success ->
                        if (success) {
                            if (selectedProjectIds.contains(oldId)) {
                                selectedProjectIds = (selectedProjectIds - oldId) + newId
                            }
                            projectToEdit = null
                        }
                        onResult(success)
                    }
                }
            )
        }
    }
}

@Composable
fun EmptyDashboard(
    modifier: Modifier = Modifier,
    onCreateClick: () -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Assignment,
            contentDescription = null,
            modifier = Modifier.size(100.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "No Reports Yet",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "It looks like you haven't documented any site visits. Create your first report to get started.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onCreateClick,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create First Report")
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectCard(
    project: ProjectEntity,
    role: String = "",
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEditClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = project.projectName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelectionMode) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Not selected",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    } else {
                        TooltipIconButton(
                            label = "Edit report details",
                            onClick = onEditClick
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit report details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                project.displayProjectNumber?.let { projectNumber ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ID: $projectNumber",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                // Wraps the date onto its own line when both don't fit (large text), instead of
                // squeezing it into a one-character-wide column.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (project.engineerName.isNotBlank()) {
                        Text(
                            text = "${RoleLabels.cardPrefix(role)}: ${project.engineerName}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                    val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(project.timestamp))
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun CreateProjectDialog(
    initialEngineerName: String,
    initialEngineerPhone: String = "",
    role: String = "",
    onDismiss: () -> Unit,
    onCheckExists: (String, (Boolean) -> Unit) -> Unit,
    onConfirm: (String, String, String, String, String, String, String, String) -> Unit
) {
    var id by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var engineer by remember { mutableStateOf(initialEngineerName) }
    var engineerPhone by remember { mutableStateOf(initialEngineerPhone) }
    var clientCompany by remember { mutableStateOf("") }
    var poc by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Site Report") },
        text = {
            val formScrollState = rememberScrollState()
            Box {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .padding(end = ScrollbarGutter)
                        .verticalScroll(formScrollState)
                ) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = {
                            id = it
                            errorMessage = null
                        },
                        label = { Text("Project Number (Optional)") },
                        isError = errorMessage != null,
                        supportingText = errorMessage?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = clientCompany,
                        onValueChange = { clientCompany = it },
                        label = { Text("Client Company") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = poc,
                        onValueChange = { poc = it },
                        label = { Text("Point of Contact (POC)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("POC Phone Number") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
                    )
                    OutlinedTextField(
                        value = engineer,
                        onValueChange = { engineer = it },
                        label = { Text(RoleLabels.nameLabel(role)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = engineerPhone,
                        onValueChange = { engineerPhone = it },
                        label = { Text(RoleLabels.phoneLabel(role)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (e.g. Visitor access)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }
                VerticalScrollbar(formScrollState)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedId = id.trim()
                    val trimmedName = name.trim()
                    val trimmedEngineer = engineer.trim()
                    if (trimmedName.isNotBlank()) {
                        if (trimmedId.isNotBlank()) {
                            onCheckExists(trimmedId) { exists ->
                                if (exists) {
                                    errorMessage = "Project Number already in use (check the Recycle Bin too)"
                                } else {
                                    onConfirm(trimmedId, trimmedName, trimmedEngineer, engineerPhone.trim(), clientCompany.trim(), poc.trim(), phoneNumber.trim(), notes.trim())
                                }
                            }
                        } else {
                            val autoId = "proj_${UUID.randomUUID()}"
                            onConfirm(autoId, trimmedName, trimmedEngineer, engineerPhone.trim(), clientCompany.trim(), poc.trim(), phoneNumber.trim(), notes.trim())
                        }
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
