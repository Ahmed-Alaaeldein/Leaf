package com.example.hydration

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
import com.example.customfoods.data.CustomFoodDatabase
import com.example.diary.data.UserDatabase
import com.example.hydration.data.DefaultWaterLogRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class HydrationBackupAndMigrationTest {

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
        context.deleteDatabase("hydration_mig_v6_v7.db")
        context.deleteDatabase("hydration_dao_queries.db")
        BackupRestorePaths.safetyRoot(context).deleteRecursively()
        BackupRestorePaths.pendingRoot(context).deleteRecursively()
        BackupRestorePaths.pendingStagingDir(context).deleteRecursively()
        BackupRestorePaths.cacheCreateDir(context).deleteRecursively()
        BackupRestorePaths.cacheValidateDir(context).deleteRecursively()
        File(context.cacheDir, "startup_verify").deleteRecursively()
        File(context.cacheDir, "startup_rollback_verify").deleteRecursively()
    }

    @Test
    fun `v6 to latest migration keeps user data`() = runBlocking {
        val dbName = "hydration_mig_v6_v7.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        buildV6UserDb(dbFile)

        val migrated = Room.databaseBuilder(context, UserDatabase::class.java, dbName)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val version = migrated.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(readLatestSchemaFixture("com.example.diary.data.UserDatabase").first, version)

        // Verify v6 tables survived untouched
        val diaryRows = migrated.diaryDao().getEntriesForDateSync(20050L)
        assertEquals(1, diaryRows.size)
        assertEquals("Oatmeal", diaryRows.single().foodName)
        assertEquals(80.0, diaryRows.single().grams, 0.0001)

        val weight = migrated.weightEntryDao().getByDateSync(20050L)
        assertEquals(74.2, weight!!.weightKg, 0.0001)
        assertEquals("morning", weight.note)

        val measurements = migrated.bodyMeasurementDao().getAdoptedByMetricSync("WAIST_CIRCUMFERENCE")
        assertEquals(1, measurements.size)
        assertEquals(81.5, measurements.single().valueCanonical, 0.0001)

        // New water_log table works immediately after migration
        val repo = DefaultWaterLogRepository(migrated.waterLogDao())
        val insertedId = repo.insert(
            epochDay = 20050L,
            amountMl = 250,
            loggedAtMs = 1_732_800_100_000L,
            label = "  Morning glass  "
        )
        assertTrue(insertedId > 0L)
        assertEquals(250, repo.getTotalMlByDateSync(20050L))
        assertEquals("Morning glass", repo.getLatestByDateSync(20050L)?.label)
    }

    @Test
    fun `v6 fitbak restores and migrates`() = runBlocking {
        val archiveFile = buildV6FitbakArchive()
        val liveUser = openUserDb()
        val liveCustom = openCustomDb()

        val uri = Uri.fromFile(archiveFile)
        val engine = BackupRestoreEngine(
            context = context,
            documentAccessor = TestDocAccessor(uri to archiveFile),
            storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
            appRestarter = AppRestarter {},
            clock = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC),
            userDbProvider = { liveUser },
            customFoodDbProvider = { liveCustom }
        )

        val summary = engine.validateBackup(uri, "v6_backup.fitbak") {}
        assertEquals(6, summary.userDbVersion)
        assertEquals(1L, summary.diaryEntriesCount)

        engine.stageValidatedRestore(summary) {}
        liveUser.close()
        liveCustom.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, engine.consumeStartupRestoreResult())

        val restoredUser = openUserDb()
        assertEquals("Oatmeal", restoredUser.diaryDao().getEntriesForDateSync(20050L).single().foodName)
        assertEquals(74.2, restoredUser.weightEntryDao().getByDateSync(20050L)!!.weightKg, 0.0001)
        assertEquals(
            1,
            restoredUser.bodyMeasurementDao().getAdoptedByMetricSync("WAIST_CIRCUMFERENCE").size
        )
        assertEquals(0, restoredUser.waterLogDao().countAllSync())
    }

    @Test
    fun `water log dao queries`() = runBlocking {
        val db = Room.databaseBuilder(context, UserDatabase::class.java, "hydration_dao_queries.db")
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
        val repo = DefaultWaterLogRepository(db.waterLogDao())

        // Empty day returns 0 sum, empty list, null latest
        assertEquals(0, repo.getTotalMlByDateSync(20050L))
        assertEquals(0, repo.observeTotalMlByDate(20050L).first())
        assertTrue(repo.observeByDate(20050L).first().isEmpty())
        assertNull(repo.observeLatestByDate(20050L).first())
        assertNull(repo.getLatestByDateSync(20050L))

        // Day 20050: insert out-of-order timestamps + tiebreak on equal logged_at
        val idLater = repo.insert(20050L, 300, 2_000L, "Bottle")
        val idEarlier = repo.insert(20050L, 250, 1_000L, "Cup")
        val idTieFirst = repo.insert(20050L, 400, 3_000L, "First at 3s")
        val idTieSecond = repo.insert(20050L, 150, 3_000L, "Second at 3s")
        // Different day
        val idNextDay = repo.insert(20051L, 500, 1_500L, "Day+1")

        // Ordered ASC by logged_at, then id
        val day50List = repo.observeByDate(20050L).first()
        assertEquals(listOf(idEarlier, idLater, idTieFirst, idTieSecond), day50List.map { it.id })
        assertEquals(day50List, repo.getByDateSync(20050L))

        // Sum by date
        assertEquals(1100, repo.observeTotalMlByDate(20050L).first())
        assertEquals(1100, repo.getTotalMlByDateSync(20050L))
        assertEquals(500, repo.getTotalMlByDateSync(20051L))

        // Latest by date breaks equal logged_at ties by higher id
        assertEquals(idTieSecond, repo.observeLatestByDate(20050L).first()?.id)
        assertEquals(idTieSecond, repo.getLatestByDateSync(20050L)?.id)

        // Range query across both days
        val rangeList = repo.getInRangeSync(20050L, 20051L)
        assertEquals(listOf(idEarlier, idLater, idTieFirst, idTieSecond, idNextDay), rangeList.map { it.id })
        assertEquals(5, repo.countAllSync())

        // Update modifies amount and sanitizes label
        val target = repo.getByIdSync(idLater)!!
        repo.update(target.copy(amountMl = 600, label = "  Updated bottle  "))
        assertEquals(600, repo.getByIdSync(idLater)?.amountMl)
        assertEquals("Updated bottle", repo.getByIdSync(idLater)?.label)
        assertEquals(1400, repo.getTotalMlByDateSync(20050L))

        // Delete shifts latest back to idTieFirst
        assertEquals(1, repo.deleteById(idTieSecond))
        assertEquals(0, repo.deleteById(999_999L))
        assertEquals(idTieFirst, repo.getLatestByDateSync(20050L)?.id)
        assertEquals(1250, repo.getTotalMlByDateSync(20050L))
        assertEquals(4, repo.countAllSync())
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

    private fun buildV6UserDb(dbFile: File): String {
        val root = resolveProjectRoot()
        val schemaFile = File(root, "app/schemas/com.example.diary.data.UserDatabase/6.json")
        return buildDbFromSchema(schemaFile, dbFile) { db ->
            db.execSQL(
                "INSERT INTO diary_entries (id, date, meal, food_id, food_name, grams, serving_label, serving_amount, logged_at) " +
                    "VALUES (1, 20050, 'BREAKFAST', 'f_1', 'Oatmeal', 80.0, 'serving', 1.0, 1732800000000)"
            )
            db.execSQL(
                "INSERT INTO weight_entries (id, date, weight_kg, note, created_at) " +
                    "VALUES (1, 20050, 74.2, 'morning', 1732800000000)"
            )
            db.execSQL(
                "INSERT INTO body_measurements (id, metric_type, value_canonical, unit_code, measured_at_ms, epoch_day, source_type, source_package, source_label, hc_record_id, import_status, is_unusual, note, created_at) " +
                    "VALUES (1, 'WAIST_CIRCUMFERENCE', 81.5, 'CM', 1732800000000, 20050, 'MANUAL', NULL, NULL, NULL, 'ADOPTED', 0, 'tape', 1732800000000)"
            )
        }
    }

    private fun buildV6FitbakArchive(): File {
        val dir = tempFolder.newFolder("v6_src")
        val userDbFile = File(dir, BackupArchiveSpec.ENTRY_USER_DB)
        val customDbFile = File(dir, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
        val root = resolveProjectRoot()

        val userV6Hash = buildV6UserDb(userDbFile)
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
            createdUtc = "2026-12-14T10:00:00Z",
            databases = mapOf(
                BackupArchiveSpec.ENTRY_USER_DB to BackupDatabaseManifest(
                    schemaVersion = 6,
                    identityHash = userV6Hash,
                    sha256 = BackupZipCodec.sha256Hex(userDbFile),
                    byteSize = userDbFile.length(),
                    tableRowCounts = mapOf(
                        "body_measurements" to 1L,
                        "diary_entries" to 1L,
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
        val outArchive = tempFolder.newFile("v6_archive.fitbak")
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

    private fun readLatestSchemaFixture(dbClassFqn: String): Pair<Int, String> {
        val root = resolveProjectRoot()
        val schemaDir = File(root, "app/schemas/$dbClassFqn")
        assertTrue("Missing schema dir: ${schemaDir.absolutePath}", schemaDir.isDirectory)
        val latestFile = schemaDir.listFiles { file ->
            file.isFile && file.extension == "json" && file.nameWithoutExtension.toIntOrNull() != null
        }?.maxByOrNull { it.nameWithoutExtension.toInt() }
            ?: error("No numbered schema JSON found in ${schemaDir.absolutePath}")
        val dbObj = JSONObject(latestFile.readText(Charsets.UTF_8)).getJSONObject("database")
        return dbObj.getInt("version") to dbObj.getString("identityHash")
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
