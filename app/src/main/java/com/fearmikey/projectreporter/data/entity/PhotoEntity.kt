package com.fearmikey.projectreporter.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["projectId"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true)
    val photoId: Long = 0,
    val projectId: String,
    val imageUri: String,
    val timestampOverlay: String,
    val timestamp: Long = System.currentTimeMillis(),
    val annotation: String,
    val isDeleted: Boolean = false,
    val deletedTimestamp: Long? = null,
    /**
     * True when the photo's real capture time isn't known (an imported photo with no EXIF date
     * and no file date). [timestamp] then holds the import time, labeled "Imported" in the UI.
     */
    @ColumnInfo(defaultValue = "0")
    val captureTimeUnknown: Boolean = false
) {
    /** Viewer label for [timestampOverlay]: "Captured …", or "Imported …" when the capture time is unknown. */
    val timeLabel: String
        get() = when {
            timestampOverlay.isBlank() -> ""
            captureTimeUnknown -> "Imported $timestampOverlay"
            else -> "Captured $timestampOverlay"
        }
}
