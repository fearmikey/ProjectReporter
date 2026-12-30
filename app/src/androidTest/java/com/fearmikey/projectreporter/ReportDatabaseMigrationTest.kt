package com.fearmikey.projectreporter

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fearmikey.projectreporter.data.db.ReportDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Upgrades a real version 6 database (as 1.6.0 created it) to version 7. */
@RunWith(AndroidJUnit4::class)
class ReportDatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dbName = "migration-test.db"

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate6To7KeepsPhotosAndMarksThemAsKnownTime() {
        context.deleteDatabase(dbName)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName), null).use { db ->
            // Schema exactly as Room generated it for version 6 (1.6.0).
            db.execSQL("CREATE TABLE IF NOT EXISTS `projects` (`projectId` TEXT NOT NULL, `projectName` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `engineerName` TEXT NOT NULL, `engineerPhone` TEXT NOT NULL, `clientCompany` TEXT NOT NULL, `poc` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `isDeleted` INTEGER NOT NULL, `deletedTimestamp` INTEGER, PRIMARY KEY(`projectId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `photos` (`photoId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` TEXT NOT NULL, `imageUri` TEXT NOT NULL, `timestampOverlay` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `annotation` TEXT NOT NULL, `isDeleted` INTEGER NOT NULL, `deletedTimestamp` INTEGER, FOREIGN KEY(`projectId`) REFERENCES `projects`(`projectId`) ON UPDATE CASCADE ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_photos_projectId` ON `photos` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`noteId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `deletedTimestamp` INTEGER, FOREIGN KEY(`projectId`) REFERENCES `projects`(`projectId`) ON UPDATE CASCADE ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_projectId` ON `notes` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `profile` (`id` INTEGER NOT NULL, `engineerName` TEXT NOT NULL, `engineerPhone` TEXT NOT NULL, `company` TEXT NOT NULL, `role` TEXT NOT NULL, `logoUri` TEXT, PRIMARY KEY(`id`))")
            db.execSQL("INSERT INTO projects VALUES ('P1', 'Patterson roof', 1000, 'Dale', '', '', '', '', '', 0, NULL)")
            db.execSQL("INSERT INTO photos VALUES (7, 'P1', 'file:///x/7.jpg', '2026-12-29 12:00:00', 2000, 'ridge', 0, NULL)")
            db.execSQL("INSERT INTO notes VALUES (3, 'P1', 'Flashing loose', 3000, 0, NULL)")
            db.version = 6
        }

        val room = Room.databaseBuilder(context, ReportDatabase::class.java, dbName)
            .addMigrations(*ReportDatabase.ALL_MIGRATIONS)
            .build()
        try {
            val dao = room.reportDao()
            val photo = runBlocking { dao.getPhotosForProject("P1").first() }.single()
            assertEquals(7L, photo.photoId)
            assertEquals("ridge", photo.annotation)
            assertFalse(photo.captureTimeUnknown)
            assertEquals("Flashing loose", runBlocking { dao.getNotesForProject("P1").first() }.single().content)
            assertEquals(7, room.openHelper.readableDatabase.version)
        } finally {
            room.close()
        }
    }
}
