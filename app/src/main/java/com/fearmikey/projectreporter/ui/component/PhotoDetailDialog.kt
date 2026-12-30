package com.fearmikey.projectreporter.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fearmikey.projectreporter.data.entity.PhotoEntity

/**
 * Full-screen photo viewer: swipe left / right between the report's photos (same order as the
 * report grid, notes left out), pinch / double-tap zoom, and a note panel for the photo shown.
 *
 * Swiping is off while the photo is zoomed in or its note is being edited, and the zoom resets
 * when another photo comes up. The top bar's counter ("14 of 60"), menu actions and note panel
 * always act on the photo on screen.
 *
 * The note is edited in a draft and only written to the database when the user taps
 * **Done**, presses back, or closes the viewer — never on every keystroke.
 *
 * @param photos the photos to page through, in grid order.
 * @param currentPhotoId the photo on screen; the caller keeps it (saveable) so rotation keeps the page.
 * @param onCurrentPhotoChange called when a swipe brings up another photo.
 * @param onSaveNote called with the photo and the trimmed note text when it has changed.
 * @param onDelete moves the photo to the Recycle Bin; `nextPhotoId` is the neighbor to show next,
 *   or null when it was the last photo (the viewer should close).
 * @param onSaveToGallery saves a copy of the photo to the device gallery.
 * @param onShare opens the system share sheet for the photo.
 */
@Composable
fun PhotoDetailDialog(
    photos: List<PhotoEntity>,
    currentPhotoId: Long,
    onCurrentPhotoChange: (Long) -> Unit,
    onDismiss: () -> Unit,
    onSaveNote: (PhotoEntity, String) -> Unit,
    onDelete: (photo: PhotoEntity, nextPhotoId: Long?) -> Unit,
    onSaveToGallery: (PhotoEntity) -> Unit = {},
    onShare: (PhotoEntity) -> Unit = {}
) {
    if (photos.isEmpty()) return
    val ids = photos.map { it.photoId }
    val pagerState = rememberPagerState(initialPage = PhotoViewerLogic.pageFor(ids, currentPhotoId)) { photos.size }
    val pageIndex = pagerState.currentPage.coerceIn(0, photos.lastIndex)
    val photo = photos[pageIndex]

    // Tell the caller which photo is on screen (it saves it, so rotation reopens the same one).
    LaunchedEffect(photo.photoId) {
        if (photo.photoId != currentPhotoId) onCurrentPhotoChange(photo.photoId)
    }
    // Safety net when the list changes under the viewer (a delete, an Undo): stay on the same photo.
    val latestCurrentId by rememberUpdatedState(currentPhotoId)
    LaunchedEffect(ids) {
        val wanted = ids.indexOf(latestCurrentId)
        if (wanted >= 0 && wanted != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(wanted)
        }
    }

    var isEditing by rememberSaveable(photo.photoId) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showRemoveNoteConfirm by rememberSaveable { mutableStateOf(false) }
    // Zoom of the photo on screen; a new photo always starts unzoomed.
    var zoom by remember(photo.photoId) { mutableStateOf(PhotoZoom.NONE) }

    // A fresh draft is created each time editing starts and discarded when it ends.
    val editor: NoteEditorState? = if (isEditing) {
        key(photo.photoId) { rememberNoteEditorState(photo.annotation) }
    } else null

    fun commitDraft() {
        val draft = editor ?: return
        val text = draft.text.trimEnd()
        if (text != photo.annotation) onSaveNote(photo, text)
        isEditing = false
    }

    fun close() {
        commitDraft()
        onDismiss()
    }

    Dialog(
        onDismissRequest = { if (isEditing) commitDraft() else onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        DialogStatusBar(darkIcons = false)
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // The note panel may take at most this much, so the photo and the top bar stay
            // visible at large text sizes; the panel scrolls instead.
            val panelMaxHeight = maxHeight * 0.65f
            Column(modifier = Modifier.fillMaxSize()) {
                PhotoTopBar(
                    counter = PhotoViewerLogic.counterLabel(pageIndex, photos.size),
                    timestamp = photo.timeLabel,
                    isEditing = isEditing,
                    editor = editor,
                    hasNote = photo.annotation.isNotBlank(),
                    showMenu = showMenu,
                    onShowMenu = { showMenu = it },
                    onClose = ::close,
                    onDone = ::commitDraft,
                    onEdit = { isEditing = true },
                    onRemoveNote = { showRemoveNoteConfirm = true },
                    onDelete = { showDeleteConfirm = true },
                    onSaveToGallery = { onSaveToGallery(photo) },
                    onShare = { onShare(photo) }
                )

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    userScrollEnabled = PhotoViewerLogic.canSwipe(isEditing, zoom.isZoomed, photos.size),
                    pageSpacing = 16.dp,
                    key = { index -> photos[index].photoId }
                ) { index ->
                    val pagePhoto = photos[index]
                    val isCurrent = pagePhoto.photoId == photo.photoId
                    ZoomableImage(
                        model = pagePhoto.imageUri,
                        zoom = if (isCurrent) zoom else PhotoZoom.NONE,
                        onZoomChange = { if (isCurrent) zoom = it },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = panelMaxHeight),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (editor != null) {
                            PhotoNoteEditor(editor)
                        } else {
                            PhotoNoteSummary(
                                note = photo.annotation,
                                onEdit = { isEditing = true }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showRemoveNoteConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveNoteConfirm = false },
            icon = { Icon(Icons.Default.ClearAll, contentDescription = null) },
            title = { Text("Remove note?") },
            text = { Text("The note attached to this photo will be removed. The photo itself is kept.") },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveNoteConfirm = false
                    onSaveNote(photo, "")
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveNoteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete this photo?") },
            text = { Text("The photo and its note will be moved to the Recycle Bin, where it can be restored.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(photo, PhotoViewerLogic.neighborAfterDelete(ids, photo.photoId))
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PhotoTopBar(
    counter: String,
    timestamp: String,
    isEditing: Boolean,
    editor: NoteEditorState?,
    hasNote: Boolean,
    showMenu: Boolean,
    onShowMenu: (Boolean) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onEdit: () -> Unit,
    onRemoveNote: () -> Unit,
    onDelete: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit
) {
    val iconColors = IconButtonDefaults.iconButtonColors(
        contentColor = Color.White,
        disabledContentColor = Color.White.copy(alpha = 0.38f)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TooltipIconButton(label = "Close", onClick = onClose, colors = iconColors) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
        // While editing at large text sizes Undo / Redo / Done use the whole bar and the titles
        // could only show "…" (or break mid-word), so they are left out then.
        val showTitles = !(isEditing && isLargeTextScale())
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
            if (showTitles) Text(
                // "14 of 60" when there are several photos to swipe through.
                when {
                    isEditing -> "Photo note"
                    counter.isNotEmpty() -> counter
                    else -> "Photo"
                },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showTitles && timestamp.isNotBlank()) {
                // Wraps instead of cutting the time off ("Captured 2…") at large text sizes.
                Text(
                    timestamp, // "Captured …", or "Imported …" when the capture time is unknown
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isEditing && editor != null) {
            TooltipIconButton(label = "Undo", onClick = editor::undo, enabled = editor.history.canUndo, colors = iconColors) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            TooltipIconButton(label = "Redo", onClick = editor::redo, enabled = editor.history.canRedo, colors = iconColors) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            Button(
                onClick = onDone,
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Text("Done", maxLines = 1)
            }
        } else {
            TooltipIconButton(label = if (hasNote) "Edit note" else "Add note", onClick = onEdit, colors = iconColors) {
                Icon(
                    if (hasNote) Icons.Default.Edit else Icons.Default.AddComment,
                    contentDescription = if (hasNote) "Edit note" else "Add note"
                )
            }
            Box {
                TooltipIconButton(label = "More options", onClick = { onShowMenu(true) }, colors = iconColors) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { onShowMenu(false) }) {
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            onShowMenu(false)
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save to gallery") },
                        leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                        onClick = {
                            onShowMenu(false)
                            onSaveToGallery()
                        }
                    )
                    if (hasNote) {
                        DropdownMenuItem(
                            text = { Text("Remove note") },
                            leadingIcon = { Icon(Icons.Default.ClearAll, contentDescription = null) },
                            onClick = {
                                onShowMenu(false)
                                onRemoveNote()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete photo", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            onShowMenu(false)
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

/** Read-only view of the note, or a prompt to add one. Tapping either opens the editor. */
@Composable
private fun PhotoNoteSummary(note: String, onEdit: () -> Unit) {
    if (note.isBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Add note", onClick = onEdit)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.padding(8.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Add a note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Describe what this photo shows. Notes are included in exported reports.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Edit note", onClick = onEdit)
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.Notes,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Note",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit")
                }
            }
            val noteScrollState = rememberScrollState()
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .heightIn(max = 180.dp)
                        .verticalScroll(noteScrollState)
                )
                VerticalScrollbar(noteScrollState)
            }
        }
    }
}

/**
 * Inline photo-note editor (text field, quick inserts and formatting toolbar), shared by the
 * photo viewer and the camera's post-capture review screen.
 *
 * @param autoFocus focus the field and show the keyboard as soon as it appears.
 */
@Composable
internal fun PhotoNoteEditor(editor: NoteEditorState, autoFocus: Boolean = true) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val compact = isLargeTextScale()
    val dictate = rememberDictation("Describe this photo") { spoken ->
        editor.insertInline(spoken)
        focusRequester.requestFocus()
    }

    LaunchedEffect(Unit) {
        if (autoFocus) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
        OutlinedTextField(
            value = editor.value,
            onValueChange = editor::onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(min = if (compact) 72.dp else 112.dp, max = 220.dp)
                .focusRequester(focusRequester),
            label = { Text("Photo note") },
            placeholder = { Text("What does this photo show? Add observations, issues or actions…") },
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            trailingIcon = if (editor.text.isNotEmpty()) {
                {
                    IconButton(onClick = editor::clear) {
                        Icon(Icons.Default.Close, contentDescription = "Clear note")
                    }
                }
            } else null
        )
        // At large text sizes the chips move into the toolbar's Insert menu.
        if (!compact) NoteQuickInsertRow(editor, contentPadding = PaddingValues(horizontal = 16.dp))
        HorizontalDivider()
        NoteFormattingToolbar(editor, onDictate = dictate, showInsertMenu = compact)
    }
}

/**
 * Image with pinch-to-zoom, panning while zoomed, and double-tap to toggle zoom. The zoom lives
 * with the caller ([zoom] / [onZoomChange]) so the pager can turn swiping off while zoomed in.
 * A one-finger drag is only taken while zoomed; otherwise it is left to the pager.
 */
@Composable
private fun ZoomableImage(
    model: Any?,
    zoom: PhotoZoom,
    onZoomChange: (PhotoZoom) -> Unit,
    modifier: Modifier = Modifier
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val currentZoom by rememberUpdatedState(zoom)
    val updateZoom by rememberUpdatedState(onZoomChange)

    Box(
        modifier = modifier
            // A zoomed photo stays inside its area instead of drawing over the top bar's buttons.
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        updateZoom(currentZoom.doubleTap(tap.x, tap.y, size.width.toFloat(), size.height.toFloat()))
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.isConsumed }) break
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || currentZoom.isZoomed) {
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoomChange != 1f || pan != Offset.Zero) {
                                updateZoom(
                                    currentZoom.transform(
                                        pan.x, pan.y, zoomChange,
                                        size.width.toFloat(), size.height.toFloat()
                                    )
                                )
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Photo",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = zoom.scale,
                    scaleY = zoom.scale,
                    translationX = zoom.offsetX,
                    translationY = zoom.offsetY
                ),
            contentScale = ContentScale.Fit
        )
    }
}
