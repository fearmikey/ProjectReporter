package com.fearmikey.projectreporter.data.repository

import android.content.Context
import androidx.core.content.edit
import com.fearmikey.projectreporter.data.entity.NoteEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The text of the note editor while it's open, saved on every change so it survives the app
 * being closed or killed. [noteId] is null for a new note.
 */
data class NoteDraft(val projectId: String, val noteId: Long?, val content: String)

/** A draft to reopen: the note it belongs to (null = a new note) and its text. */
data class NoteDraftRestore(val note: NoteEntity?, val content: String)

/** Pure draft rules (JVM-tested). */
object NoteDrafts {

    /** A draft is worth keeping only when it differs from the saved note text. */
    fun shouldKeep(content: String, initialContent: String): Boolean =
        content != initialContent && (content.isNotBlank() || initialContent.isNotBlank())

    /**
     * Where to reopen [draft] in project [projectId]: the note it was editing if that note is
     * still there, else a new note with the same text (the note was deleted meanwhile).
     * Null when there's no draft for this project.
     */
    fun restoreTarget(draft: NoteDraft?, projectId: String, notes: List<NoteEntity>): NoteDraftRestore? {
        if (draft == null || draft.projectId != projectId) return null
        val note = draft.noteId?.let { id -> notes.find { it.noteId == id } }
        return NoteDraftRestore(note, draft.content)
    }

    /** True when [draft] is the draft of note [noteId] (null = new note) in [projectId]. */
    fun isFor(draft: NoteDraft?, projectId: String, noteId: Long?): Boolean =
        draft != null && draft.projectId == projectId && draft.noteId == noteId
}

/** Keeps the single open-editor draft in SharedPreferences (one editor is open at a time). */
@Singleton
class NoteDraftStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _draft = MutableStateFlow(load())
    val draft: StateFlow<NoteDraft?> = _draft.asStateFlow()

    fun save(draft: NoteDraft) {
        if (_draft.value == draft) return
        _draft.value = draft
        prefs.edit {
            putString(KEY_PROJECT, draft.projectId)
            putLong(KEY_NOTE, draft.noteId ?: NO_NOTE)
            putString(KEY_CONTENT, draft.content)
        }
    }

    fun clear() {
        if (_draft.value == null) return
        _draft.value = null
        prefs.edit { clear() }
    }

    private fun load(): NoteDraft? {
        val project = prefs.getString(KEY_PROJECT, null) ?: return null
        val content = prefs.getString(KEY_CONTENT, null) ?: return null
        val noteId = prefs.getLong(KEY_NOTE, NO_NOTE).takeIf { it != NO_NOTE }
        return NoteDraft(project, noteId, content)
    }

    private companion object {
        const val PREFS = "note_draft"
        const val KEY_PROJECT = "projectId"
        const val KEY_NOTE = "noteId"
        const val KEY_CONTENT = "content"
        const val NO_NOTE = -1L
    }
}
