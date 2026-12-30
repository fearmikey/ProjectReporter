package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.data.entity.NoteEntity
import com.fearmikey.projectreporter.data.entity.PhotoEntity
import com.fearmikey.projectreporter.data.entity.ProfileEntity
import com.fearmikey.projectreporter.data.entity.ProjectEntity

/**
 * Merge rules for restoring a backup into a phone that already has data (pure, JVM-tested).
 *
 * Restore only ADDS what this phone is missing; it never overwrites or deletes anything here:
 * - Projects: a project whose id already exists (active or in the Recycle Bin) is kept as it
 *   is on the phone, with all its photos and notes. Missing projects are added.
 * - Photos: one is "already here" when the same project has a photo with the same capture
 *   timestamp and either the same id or the same file size (or a size can't be compared).
 *   Already-here photos are skipped, so their files aren't copied again. If the phone's row
 *   lost its file, the backup's copy is put back under the existing row.
 * - Notes: one is "already here" when the same project has a note created at the same time;
 *   a note edited on the phone since the backup keeps the phone's text.
 * - New rows keep their backup id when it's free on this phone, else they get a new id.
 * - Photos and notes whose project is on neither side, and photos whose file is missing from
 *   the backup, are skipped.
 * - Profile: only blank fields are filled in. App settings are not touched.
 */
object BackupMerge {

    /**
     * A photo row on the phone: whether its file still exists, and the file's size (null when
     * missing or unknown).
     */
    data class LocalPhoto(val photo: PhotoEntity, val fileExists: Boolean, val fileSize: Long?)

    /**
     * A photo from the backup: its row (imageUri not meaningful yet), the zip entry holding its
     * file and that file's size (both null when the backup has no file for it).
     */
    data class IncomingPhoto(val photo: PhotoEntity, val zipEntry: String?, val fileSize: Long?)

    data class Plan(
        val newProjects: List<ProjectEntity>,
        val keptProjects: Int,
        /** Photos to add; their photoId is final (0 = let the database pick one). */
        val newPhotos: List<IncomingPhoto>,
        val keptPhotos: Int,
        /** Existing photo rows whose file is missing here, with the backup photo to take the file from. */
        val photoRepairs: List<Pair<PhotoEntity, IncomingPhoto>>,
        val newNotes: List<NoteEntity>,
        val keptNotes: Int,
        /** Backup items that couldn't be restored (unknown project, or no photo file in the backup). */
        val skipped: Int
    )

    fun plan(
        localProjectIds: Set<String>,
        localPhotos: List<LocalPhoto>,
        localNotes: List<NoteEntity>,
        projects: List<ProjectEntity>,
        photos: List<IncomingPhoto>,
        notes: List<NoteEntity>
    ): Plan {
        val newProjects = projects
            .filter { it.projectId !in localProjectIds }
            .distinctBy { it.projectId }
        val knownProjects = localProjectIds + newProjects.map { it.projectId }

        val localPhotosByKey = localPhotos.groupBy { it.photo.projectId to it.photo.timestamp }
        val usedPhotoIds = localPhotos.mapTo(HashSet()) { it.photo.photoId }
        val newPhotos = mutableListOf<IncomingPhoto>()
        val repairs = mutableListOf<Pair<PhotoEntity, IncomingPhoto>>()
        var keptPhotos = 0
        var skipped = 0
        for (incoming in photos) {
            val photo = incoming.photo
            if (photo.projectId !in knownProjects) {
                skipped++
                continue
            }
            val match = localPhotosByKey[photo.projectId to photo.timestamp]
                ?.firstOrNull { isSamePhoto(it, incoming) }
            if (match != null) {
                keptPhotos++
                if (!match.fileExists && incoming.zipEntry != null) repairs += match.photo to incoming
                continue
            }
            if (incoming.zipEntry == null) {
                skipped++
                continue
            }
            val id = photo.photoId.takeIf { it > 0 && usedPhotoIds.add(it) } ?: 0L
            newPhotos += incoming.copy(photo = photo.copy(photoId = id))
        }

        val localNoteKeys = localNotes.mapTo(HashSet()) { it.projectId to it.timestamp }
        val usedNoteIds = localNotes.mapTo(HashSet()) { it.noteId }
        val newNotes = mutableListOf<NoteEntity>()
        var keptNotes = 0
        for (note in notes) {
            when {
                note.projectId !in knownProjects -> skipped++
                !localNoteKeys.add(note.projectId to note.timestamp) -> keptNotes++
                else -> {
                    val id = note.noteId.takeIf { it > 0 && usedNoteIds.add(it) } ?: 0L
                    newNotes += note.copy(noteId = id)
                }
            }
        }

        return Plan(
            newProjects = newProjects,
            keptProjects = projects.distinctBy { it.projectId }.size - newProjects.size,
            newPhotos = newPhotos,
            keptPhotos = keptPhotos,
            photoRepairs = repairs,
            newNotes = newNotes,
            keptNotes = keptNotes,
            skipped = skipped
        )
    }

    private fun isSamePhoto(local: LocalPhoto, incoming: IncomingPhoto): Boolean =
        local.photo.photoId == incoming.photo.photoId ||
            local.fileSize == null || incoming.fileSize == null ||
            local.fileSize == incoming.fileSize

    /**
     * The profile after a restore: blank fields on the phone are filled from the backup, filled
     * ones are kept. Returns null when nothing changes.
     */
    fun mergeProfile(local: ProfileEntity?, backup: ProfileEntity?): ProfileEntity? {
        if (backup == null || backup.engineerName.isBlank() && local == null) return null
        if (local == null) return backup.copy(id = 0)
        val merged = local.copy(
            engineerName = local.engineerName.ifBlank { backup.engineerName },
            engineerPhone = local.engineerPhone.ifBlank { backup.engineerPhone },
            company = local.company.ifBlank { backup.company },
            role = local.role.ifBlank { backup.role }
        )
        return merged.takeIf { it != local }
    }
}
