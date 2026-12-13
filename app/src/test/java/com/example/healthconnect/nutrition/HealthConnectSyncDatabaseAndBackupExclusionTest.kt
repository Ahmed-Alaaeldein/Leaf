package com.example.healthconnect.nutrition

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.backup.data.AppRestarter
import com.example.backup.data.BackupDocumentAccessor
import com.example.backup.data.BackupRestoreEngine
import com.example.backup.data.BackupRestorePaths
import com.example.backup.data.StorageSpaceChecker
import com.example.backup.domain.BackupArchiveSpec
import com.example.backup.domain.BackupOutcome
import com.example.customfoods.data.CustomFoodDatabase
import com.example.diary.data.UserDatabase
import com.example.healthconnect.nutrition.data.DefaultNutritionSyncRepository
import com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase
import com.example.healthconnect.nutrition.domain.NutritionSyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.zip.ZipFile

/**
 * Compile-only / Robolectric tests for [HealthConnectSyncDatabase] (`health_connect_sync.db`),
 * [com.example.healthconnect.nutrition.data.NutritionSyncDao], and [BackupRestoreEngine] exclusion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class HealthConnectSyncDatabaseAndBackupExclusionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private val openedDbs = mutableListOf<RoomDatabase>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupStorage()
    }

    @After
    fun tearDown() {
        openedDbs.forEach { if (it.isOpen) it.close() }
        openedDbs.clear()
        cleanupStorage()
    }

    private fun cleanupStorage() {
        context.deleteDatabase(BackupArchiveSpec.ENTRY_USER_DB)
        context.deleteDatabase(BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
        context.deleteDatabase(HealthConnectSyncDatabase.DATABASE_NAME)
        BackupRestorePaths.safetyRoot(context).deleteRecursively()
        BackupRestorePaths.pendingRoot(context).deleteRecursively()
        BackupRestorePaths.pendingStagingDir(context).deleteRecursively()
        BackupRestorePaths.cacheCreateDir(context).deleteRecursively()
        BackupRestorePaths.cacheValidateDir(context).deleteRecursively()
    }

    @Test
    fun `nutrition sync dao supports upsert, counts, pending queries, batch delete, and clearAll`() = runBlocking {
        val db = openSyncDb()
        val repo = DefaultNutritionSyncRepository(db.nutritionSyncDao())

        val s1 = NutritionSyncState(
            entryId = 1L,
            clientRecordId = "fit_diary_1",
            entryEpochDay = 20070L,
            contentHash = "hash1",
            lastWrittenVersionMs = 1_765_000_000_000L,
            lastSyncedAt = 1_765_000_000_000L,
            pending = false
        )
        val s2 = NutritionSyncState(
            entryId = 2L,
            clientRecordId = "fit_diary_2",
            entryEpochDay = 20070L,
            contentHash = "",
            lastWrittenVersionMs = 0L,
            lastSyncedAt = 0L,
            pending = true
        )

        repo.upsertAll(listOf(s1, s2))
        assertEquals(2, repo.countAllSync())
        assertEquals(1, repo.observePendingCount().first())
        assertEquals(1, repo.observeSyncedCount().first())
        assertEquals(s1, repo.getByEntryIdSync(1L))
        assertEquals(listOf(s2), repo.getPendingSync())

        repo.deleteByEntryIds(listOf(1L))
        assertNull(repo.getByEntryIdSync(1L))
        assertEquals(1, repo.countAllSync())

        repo.clearAll()
        assertEquals(0, repo.countAllSync())
    }

    @Test
    fun `backup engine never includes health_connect_sync_db in fitbak archive`() = runBlocking {
        val userDb = openUserDb()
        val customDb = openCustomDb()
        val syncDb = openSyncDb()
        val syncRepo = DefaultNutritionSyncRepository(syncDb.nutritionSyncDao())

        syncRepo.upsert(
            NutritionSyncState(
                entryId = 101L,
                clientRecordId = "fit_diary_101",
                entryEpochDay = 20070L,
                contentHash = "abc123",
                lastWrittenVersionMs = 1_765_100_000_000L,
                lastSyncedAt = 1_765_100_000_000L,
                pending = false
            )
        )
        assertTrue(context.getDatabasePath(HealthConnectSyncDatabase.DATABASE_NAME).exists())

        val outFile = tempFolder.newFile("phase26_exclusion_check.fitbak")
        val uri = Uri.fromFile(outFile)
        val engine = BackupRestoreEngine(
            context = context,
            documentAccessor = TestDocAccessor(uri to outFile),
            storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
            appRestarter = AppRestarter {},
            clock = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC),
            expectedAppId = BuildConfig.APPLICATION_ID,
            userDbProvider = { userDb },
            customFoodDbProvider = { customDb }
        )

        val outcome = engine.createBackup(uri) {}
        assertTrue("Expected BackupOutcome.BackupSuccess, got $outcome", outcome is BackupOutcome.BackupSuccess)

        val entryNames = ZipFile(outFile).use { zip ->
            zip.entries().asSequence().map { it.name }.toSet()
        }
        assertEquals(
            setOf(
                BackupArchiveSpec.ENTRY_MANIFEST,
                BackupArchiveSpec.ENTRY_USER_DB,
                BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB,
                BackupArchiveSpec.ENTRY_APP_SETTINGS,
                BackupArchiveSpec.ENTRY_NUTRIENT_TARGETS
            ),
            entryNames
        )
        assertFalse(HealthConnectSyncDatabase.DATABASE_NAME in entryNames)

        // Verify user_data.db inside archive has no hc_nutrition_sync_state table
        val extractedUserDb = tempFolder.newFile("extracted_user.db")
        ZipFile(outFile).use { zip ->
            zip.getInputStream(zip.getEntry(BackupArchiveSpec.ENTRY_USER_DB)).use { input ->
                FileOutputStream(extractedUserDb).use { output -> input.copyTo(output) }
            }
        }
        SQLiteDatabase.openDatabase(extractedUserDb.path, null, SQLiteDatabase.OPEN_READONLY).use { sql ->
            sql.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='hc_nutrition_sync_state'",
                null
            ).use { cursor ->
                assertFalse("user_data.db must not contain hc_nutrition_sync_state", cursor.moveToFirst())
            }
        }

        // Sync database remains completely intact locally
        assertNotNull(syncRepo.getByEntryIdSync(101L))
    }

    private fun openSyncDb(): HealthConnectSyncDatabase =
        Room.databaseBuilder(context, HealthConnectSyncDatabase::class.java, HealthConnectSyncDatabase.DATABASE_NAME)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

    private fun openUserDb(): UserDatabase =
        Room.databaseBuilder(context, UserDatabase::class.java, BackupArchiveSpec.ENTRY_USER_DB)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

    private fun openCustomDb(): CustomFoodDatabase =
        Room.databaseBuilder(context, CustomFoodDatabase::class.java, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

    private class TestDocAccessor(vararg pairs: Pair<Uri, File>) : BackupDocumentAccessor {
        private val map = pairs.toMap()
        override fun resolveDisplayName(uri: Uri, fallbackName: String): String =
            map[uri]?.name ?: fallbackName
        override fun openInputStream(uri: Uri): InputStream? =
            map[uri]?.let { FileInputStream(it) }
        override fun openOutputStream(uri: Uri): OutputStream? =
            map[uri]?.let { FileOutputStream(it) }
        override fun deletePartialFile(uri: Uri): Boolean =
            map[uri]?.delete() ?: false
    }
}
