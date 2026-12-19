package com.example.bodymeasurements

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
import com.example.backup.data.StartupRestoreApplier
import com.example.backup.data.StorageSpaceChecker
import com.example.backup.domain.BackupArchiveSpec
import com.example.backup.domain.BackupDatabaseManifest
import com.example.backup.domain.BackupManifest
import com.example.backup.domain.BackupPrefsManifest
import com.example.backup.domain.BackupZipCodec
import com.example.backup.domain.PrefStore
import com.example.backup.domain.StartupRestoreResult
import com.example.bodymeasurements.data.DefaultBodyMeasurementRepository
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.customfoods.data.CustomFoodDatabase
import com.example.diary.data.UserDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class BodyMeasurementBackupAndMigrationTest {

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
        context.deleteDatabase("bm_mig_v5_v6.db")
        BackupRestorePaths.safetyRoot(context).deleteRecursively()
        BackupRestorePaths.pendingRoot(context).deleteRecursively()
        BackupRestorePaths.pendingStagingDir(context).deleteRecursively()
        BackupRestorePaths.cacheCreateDir(context).deleteRecursively()
        BackupRestorePaths.cacheValidateDir(context).deleteRecursively()
        File(context.cacheDir, "startup_verify").deleteRecursively()
        File(context.cacheDir, "startup_rollback_verify").deleteRecursively()
    }

    @Test
    fun `user database auto-migrates cleanly from v5 to v6 while preserving weight_entries`() = runBlocking {
        val dbName = "bm_mig_v5_v6.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        buildV5UserDb(dbFile)

        val migrated = Room.databaseBuilder(context, UserDatabase::class.java, dbName)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val version = migrated.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(resolveCurrentUserDbVersion(), version)

        // Existing v5 weight_entries survived untouched
        val weight = migrated.weightEntryDao().getByDateSync(20050L)
        assertEquals(74.2, weight!!.weightKg, 0.0001)
        assertEquals("am", weight.note)

        // body_measurements table and DAO work with status lifecycle + idempotency
        val repo = DefaultBodyMeasurementRepository(migrated.bodyMeasurementDao())
        repo.insertManual(
            metricType = BodyMeasurementMetricType.WAIST_CIRCUMFERENCE,
            canonicalValue = 82.5,
            measuredAtMs = 1_732_800_000_000L,
            epochDay = 20050L,
            note = "morning",
            createdAt = 1_732_800_000_000L
        )
        val pendingRow = BodyMeasurementRecord(
            metricType = BodyMeasurementMetricType.BODY_FAT,
            valueCanonical = 18.4,
            measuredAtMs = 1_732_800_010_000L,
            epochDay = 20050L,
            sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
            sourcePackage = "com.scale.app",
            sourceLabel = "Scale",
            hcRecordId = "hc-bf-1",
            importStatus = BodyMeasurementImportStatus.PENDING,
            isUnusual = false,
            createdAt = 1_732_800_020_000L
        )
        val firstInsert = repo.insertPendingImportsIgnore(listOf(pendingRow))
        val dupInsert = repo.insertPendingImportsIgnore(listOf(pendingRow))
        assertTrue(firstInsert.single() > 0L)
        assertEquals(-1L, dupInsert.single())

        assertEquals(1, repo.observeAllAdopted().first().size)
        assertEquals(1, repo.observePending().first().size)

        val pendingId = repo.observePending().first().single().id
        repo.updateImportStatus(pendingId, BodyMeasurementImportStatus.ADOPTED)
        assertEquals(2, repo.observeAllAdopted().first().size)
        assertEquals(0, repo.observePending().first().size)
    }

    @Test
    fun `v5 fitbak archive restores cleanly into v6 and migrates schema`() = runBlocking {
        val archiveFile = buildV5FitbakArchive()
        val liveUser = openUserDb()
        val liveCustom = openCustomDb()

        val uri = Uri.fromFile(archiveFile)
        val engine = BackupRestoreEngine(
            context = context,
            documentAccessor = TestDocAccessor(uri to archiveFile),
            storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
            appRestarter = AppRestarter {},
            clock = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC),
            userDbProvider = { liveUser },
            customFoodDbProvider = { liveCustom }
        )

        val summary = engine.validateBackup(uri, "v5_backup.fitbak") {}
        assertEquals(5, summary.userDbVersion)

        engine.stageValidatedRestore(summary) {}
        liveUser.close()
        liveCustom.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, engine.consumeStartupRestoreResult())

        val restoredUser = openUserDb()
        val restoredVersion = restoredUser.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(resolveCurrentUserDbVersion(), restoredVersion)
        assertEquals(74.2, restoredUser.weightEntryDao().getByDateSync(20050L)!!.weightKg, 0.0001)
        assertEquals(0, restoredUser.bodyMeasurementDao().countAllSync())
    }

    private fun openUserDb(): UserDatabase {
        return Room.databaseBuilder(context, UserDatabase::class.java, BackupArchiveSpec.ENTRY_USER_DB)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
    }

    private fun openCustomDb(): CustomFoodDatabase {
        return Room.databaseBuilder(context, CustomFoodDatabase::class.java, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
    }

    private fun buildV5UserDb(dbFile: File): String {
        val root = resolveProjectRoot()
        val schemaFile = File(root, "app/schemas/com.example.diary.data.UserDatabase/5.json")
        return buildDbFromSchema(schemaFile, dbFile) { db ->
            db.execSQL(
                "INSERT INTO weight_entries (id, date, weight_kg, note, created_at) " +
                    "VALUES (1, 20050, 74.2, 'am', 1732800000000)"
            )
        }
    }

    private fun buildV5FitbakArchive(): File {
        val dir = tempFolder.newFolder("v5_src")
        val userDbFile = File(dir, BackupArchiveSpec.ENTRY_USER_DB)
        val customDbFile = File(dir, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
        val root = resolveProjectRoot()

        val userV5Hash = buildV5UserDb(userDbFile)
        val customV5Hash = buildDbFromSchema(
            File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/5.json"),
            customDbFile
        ) {}

        val appPrefsFile = File(dir, BackupArchiveSpec.ENTRY_APP_SETTINGS).apply {
            writeText(BackupZipCodec.serializePreferences(PrefStore.APP_SETTINGS, mapOf("theme_mode" to "LIGHT")).first)
        }
        val targetsFile = File(dir, BackupArchiveSpec.ENTRY_NUTRIENT_TARGETS).apply {
            writeText(BackupZipCodec.serializePreferences(PrefStore.NUTRIENT_TARGETS, mapOf("targets_data" to "{}")).first)
        }

        val manifest = BackupManifest(
            formatVersion = BackupArchiveSpec.FORMAT_VERSION,
            appId = BuildConfig.APPLICATION_ID,
            appVersionName = "1.0",
            appVersionCode = 1,
            createdUtc = "2026-12-12T10:00:00Z",
            databases = mapOf(
                BackupArchiveSpec.ENTRY_USER_DB to BackupDatabaseManifest(
                    schemaVersion = 5,
                    identityHash = userV5Hash,
                    sha256 = BackupZipCodec.sha256Hex(userDbFile),
                    byteSize = userDbFile.length(),
                    tableRowCounts = mapOf(
                        "diary_entries" to 0L,
                        "routine_exercises" to 0L,
                        "routines" to 0L,
                        "saved_meal_items" to 0L,
                        "saved_meals" to 0L,
                        "weight_entries" to 1L,
                        "workout_exercises" to 0L,
                        "workout_sessions" to 0L,
                        "workout_sets" to 0L
                    )
                ),
                BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB to BackupDatabaseManifest(
                    schemaVersion = 5,
                    identityHash = customV5Hash,
                    sha256 = BackupZipCodec.sha256Hex(customDbFile),
                    byteSize = customDbFile.length(),
                    tableRowCounts = mapOf(
                        "bundled_recipe_log" to 0L,
                        "custom_food_nutrients" to 0L,
                        "custom_food_portions" to 0L,
                        "custom_foods" to 0L,
                        "recipe_ingredients" to 0L,
                        "recipes" to 0L
                    )
                )
            ),
            preferences = mapOf(
                BackupArchiveSpec.ENTRY_APP_SETTINGS to BackupPrefsManifest(
                    sha256 = BackupZipCodec.sha256Hex(appPrefsFile),
                    byteSize = appPrefsFile.length(),
                    keys = listOf("theme_mode")
                ),
                BackupArchiveSpec.ENTRY_NUTRIENT_TARGETS to BackupPrefsManifest(
                    sha256 = BackupZipCodec.sha256Hex(targetsFile),
                    byteSize = targetsFile.length(),
                    keys = listOf("targets_data")
                )
            )
        )
        val manifestFile = File(dir, BackupArchiveSpec.ENTRY_MANIFEST).apply {
            writeText(BackupZipCodec.serializeManifest(manifest))
        }
        val outArchive = tempFolder.newFile("v5_archive.fitbak")
        BackupZipCodec.writeZip(
            outputFile = outArchive,
            entries = mapOf(
                BackupArchiveSpec.ENTRY_MANIFEST to manifestFile,
                BackupArchiveSpec.ENTRY_USER_DB to userDbFile,
                BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB to customDbFile,
                BackupArchiveSpec.ENTRY_APP_SETTINGS to appPrefsFile,
                BackupArchiveSpec.ENTRY_NUTRIENT_TARGETS to targetsFile
            )
        )
        return outArchive
    }

    private fun buildDbFromSchema(
        schemaFile: File,
        dbFile: File,
        populate: (SQLiteDatabase) -> Unit
    ): String {
        val dbObj = JSONObject(schemaFile.readText(Charsets.UTF_8)).getJSONObject("database")
        val version = dbObj.getInt("version")
        val actualHash = dbObj.getString("identityHash")
        val entities = dbObj.getJSONArray("entities")
        val setupQueries = dbObj.getJSONArray("setupQueries")

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (j in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                    }
                }
            }
            for (i in 0 until setupQueries.length()) {
                db.execSQL(setupQueries.getString(i))
            }
            populate(db)
            db.version = version
        }
        return actualHash
    }

    private fun resolveCurrentUserDbVersion(): Int {
        // @Database has BINARY/CLASS retention, so reflection cannot read it at runtime.
        val userDbFile = File(resolveProjectRoot(), "app/src/main/java/com/example/diary/data/UserDatabase.kt")
        val match = Regex("""@Database\s*\([\s\S]*?\bversion\s*=\s*(\d+)""")
            .find(userDbFile.readText(Charsets.UTF_8))
            ?: error("Could not read @Database(version = ...) from ${userDbFile.path}")
        return match.groupValues[1].toInt()
    }

    private fun resolveProjectRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".")
        while (cur != null) {
            if (File(cur, "app/schemas").isDirectory) return cur
            cur = cur.parentFile
        }
        return File(System.getProperty("user.dir") ?: ".")
    }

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
