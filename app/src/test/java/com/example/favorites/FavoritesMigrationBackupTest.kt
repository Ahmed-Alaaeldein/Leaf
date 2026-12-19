package com.example.favorites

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
import com.example.customfoods.data.DefaultCustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.diary.data.UserDatabase
import com.example.favorites.data.DefaultFavoritesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class FavoritesMigrationBackupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private val openedDbs = mutableListOf<RoomDatabase>()

    private class MutableClock(private var nowMs: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(nowMs)
        fun setMillis(value: Long) { nowMs = value }
    }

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
        context.deleteDatabase("fav_mig_v7.db")
        BackupRestorePaths.safetyRoot(context).deleteRecursively()
        BackupRestorePaths.pendingRoot(context).deleteRecursively()
        BackupRestorePaths.pendingStagingDir(context).deleteRecursively()
        BackupRestorePaths.cacheCreateDir(context).deleteRecursively()
        BackupRestorePaths.cacheValidateDir(context).deleteRecursively()
        File(context.cacheDir, "startup_verify").deleteRecursively()
        File(context.cacheDir, "startup_rollback_verify").deleteRecursively()
    }

    @Test
    fun `auto migrate v7 to v8 keeps rows`() = runBlocking {
        val dbName = "fav_mig_v7.db"
        val dbFile = context.getDatabasePath(dbName).apply {
            parentFile?.mkdirs()
            delete()
        }
        buildV7UserDb(dbFile)

        val migrated = Room.databaseBuilder(context, UserDatabase::class.java, dbName)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val version = migrated.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(8, version)
        assertEquals(74.2, migrated.weightEntryDao().getByDateSync(20050L)!!.weightKg, 0.0001)
        assertEquals(300, migrated.waterLogDao().getTotalMlByDateSync(20050L))
        assertEquals(1, migrated.bodyMeasurementDao().getAdoptedByMetricSync("WAIST_CIRCUMFERENCE").size)
        assertTrue(migrated.favoriteFoodDao().getAllOrderedSync().isEmpty())
    }

    @Test
    fun `v7 fitbak restores and opens as v8`() = runBlocking {
        val archiveFile = buildV7FitbakArchive()
        val liveUser = openUserDb()
        val liveCustom = openCustomDb()

        val uri = Uri.fromFile(archiveFile)
        val engine = newEngine(uri to archiveFile, liveUser, liveCustom)

        val summary = engine.validateBackup(uri, "v7_backup.fitbak") {}
        assertEquals(7, summary.userDbVersion)

        engine.stageValidatedRestore(summary) {}
        liveUser.close()
        liveCustom.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, engine.consumeStartupRestoreResult())

        val restoredUser = openUserDb()
        val version = restoredUser.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(8, version)
        assertEquals(74.2, restoredUser.weightEntryDao().getByDateSync(20050L)!!.weightKg, 0.0001)
        assertEquals(300, restoredUser.waterLogDao().getTotalMlByDateSync(20050L))
        assertTrue(restoredUser.favoriteFoodDao().getAllOrderedSync().isEmpty())
    }

    @Test
    fun `backup round trip keeps fav order`() = runBlocking {
        val clock = MutableClock(1_000L)
        val liveUser = openUserDb()
        val liveCustom = openCustomDb()
        val repo = DefaultFavoritesRepository(liveUser.favoriteFoodDao(), clock)

        repo.toggleFavorite("168483")
        clock.setMillis(2_000L)
        repo.toggleFavorite("CUSTOM:abc")
        clock.setMillis(3_000L)
        repo.toggleFavorite("2346404")

        val outFile = tempFolder.newFile("fav_rt.fitbak")
        val uri = Uri.fromFile(outFile)
        val engine = newEngine(uri to outFile, liveUser, liveCustom)

        engine.createBackup(uri) {}
        val summary = engine.validateBackup(uri, "fav_rt.fitbak") {}
        assertEquals(8, summary.userDbVersion)
        ZipFile(outFile).use { zip ->
            val manifestEntry = zip.getEntry(BackupArchiveSpec.ENTRY_MANIFEST)
            val raw = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
            val favCount = JSONObject(raw)
                .getJSONObject("databases")
                .getJSONObject(BackupArchiveSpec.ENTRY_USER_DB)
                .getJSONObject("tableRowCounts")
                .getLong("favorite_foods")
            assertEquals(3L, favCount)
        }

        repo.removeFavorite("168483")
        repo.removeFavorite("CUSTOM:abc")
        repo.removeFavorite("2346404")
        assertTrue(repo.observeFavoritesOrdered().first().isEmpty())

        engine.stageValidatedRestore(summary) {}
        liveUser.close()
        liveCustom.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, engine.consumeStartupRestoreResult())

        val restoredUser = openUserDb()
        val restoredRepo = DefaultFavoritesRepository(restoredUser.favoriteFoodDao(), clock)
        assertEquals(
            listOf("2346404", "CUSTOM:abc", "168483"),
            restoredRepo.observeFavoritesOrdered().first().map { it.foodId }
        )
    }

    @Test
    fun `toggle twice removes favorite`() = runBlocking {
        val db = openUserDb()
        val repo = DefaultFavoritesRepository(db.favoriteFoodDao(), MutableClock(5_000L))

        assertTrue(repo.toggleFavorite("168483"))
        assertTrue(repo.isFavorite("168483").first())
        assertEquals(setOf("168483"), repo.observeFavoriteIds().first())

        assertFalse(repo.toggleFavorite("168483"))
        assertFalse(repo.isFavorite("168483").first())
        assertTrue(repo.observeFavoriteIds().first().isEmpty())
    }

    @Test
    fun `order desc with fake clock`() = runBlocking {
        val clock = MutableClock(100L)
        val db = openUserDb()
        val repo = DefaultFavoritesRepository(db.favoriteFoodDao(), clock)

        repo.toggleFavorite("first")
        clock.setMillis(200L)
        repo.toggleFavorite("second")
        clock.setMillis(300L)
        repo.toggleFavorite("third")

        val ordered = repo.observeFavoritesOrdered().first()
        assertEquals(listOf("third", "second", "first"), ordered.map { it.foodId })
        assertEquals(listOf(300L, 200L, 100L), ordered.map { it.createdAt })
    }

    @Test
    fun `two different ids stay separate`() = runBlocking {
        val clock = MutableClock(10L)
        val db = openUserDb()
        val repo = DefaultFavoritesRepository(db.favoriteFoodDao(), clock)

        repo.toggleFavorite("168483")
        clock.setMillis(20L)
        repo.toggleFavorite("CUSTOM:soup-1")

        assertEquals(setOf("168483", "CUSTOM:soup-1"), repo.observeFavoriteIds().first())
        repo.removeFavorite("168483")
        assertEquals(setOf("CUSTOM:soup-1"), repo.observeFavoriteIds().first())
        assertFalse(repo.isFavorite("168483").first())
        assertTrue(repo.isFavorite("CUSTOM:soup-1").first())
    }

    @Test
    fun `delete custom food prunes favorite`() = runBlocking {
        val userDb = openUserDb()
        val customDb = openCustomDb()
        val favRepo = DefaultFavoritesRepository(userDb.favoriteFoodDao(), MutableClock(50L))
        val customRepo = DefaultCustomFoodsRepository(
            customFoodDao = customDb.customFoodDao(),
            onFoodDeleted = { id -> favRepo.removeFavorite(id) }
        )

        val foodId = customRepo.saveCustomFood(
            CustomFoodDraft(name = "Fav Oats", category = "Grains", servingGrams = 100.0)
        )
        favRepo.toggleFavorite(foodId)
        assertTrue(favRepo.isFavorite(foodId).first())

        customRepo.deleteCustomFood(foodId)
        assertFalse(favRepo.isFavorite(foodId).first())
    }

    private fun newEngine(
        doc: Pair<Uri, File>,
        liveUser: UserDatabase,
        liveCustom: CustomFoodDatabase
    ): BackupRestoreEngine = BackupRestoreEngine(
        context = context,
        documentAccessor = TestDocAccessor(doc),
        storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
        appRestarter = AppRestarter {},
        clock = Clock.fixed(Instant.parse("2026-12-19T09:00:00Z"), ZoneOffset.UTC),
        userDbProvider = { liveUser },
        customFoodDbProvider = { liveCustom }
    )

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

    private fun buildV7UserDb(dbFile: File): String {
        val schemaFile = File(resolveProjectRoot(), "app/schemas/com.example.diary.data.UserDatabase/7.json")
        return buildDbFromSchema(schemaFile, dbFile) { db ->
            db.execSQL(
                "INSERT INTO weight_entries (id, date, weight_kg, note, created_at) " +
                    "VALUES (1, 20050, 74.2, 'am', 1732800000000)"
            )
            db.execSQL(
                "INSERT INTO water_log (id, date, amount_ml, logged_at, label) " +
                    "VALUES (1, 20050, 300, 1732800100000, 'Morning')"
            )
            db.execSQL(
                "INSERT INTO body_measurements " +
                    "(id, metric_type, value_canonical, unit_code, measured_at_ms, epoch_day, source_type, import_status, is_unusual, created_at) " +
                    "VALUES (1, 'WAIST_CIRCUMFERENCE', 82.0, 'cm', 1732800200000, 20050, 'MANUAL', 'ADOPTED', 0, 1732800200000)"
            )
        }
    }

    private fun buildV7FitbakArchive(): File {
        val dir = tempFolder.newFolder("v7_src")
        val userDbFile = File(dir, BackupArchiveSpec.ENTRY_USER_DB)
        val customDbFile = File(dir, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
        val root = resolveProjectRoot()

        val userV7Hash = buildV7UserDb(userDbFile)
        val customV6Hash = buildDbFromSchema(
            File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/6.json"),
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
            createdUtc = "2026-12-19T09:00:00Z",
            databases = mapOf(
                BackupArchiveSpec.ENTRY_USER_DB to BackupDatabaseManifest(
                    schemaVersion = 7,
                    identityHash = userV7Hash,
                    sha256 = BackupZipCodec.sha256Hex(userDbFile),
                    byteSize = userDbFile.length(),
                    tableRowCounts = mapOf(
                        "body_measurements" to 1L,
                        "diary_entries" to 0L,
                        "routine_exercises" to 0L,
                        "routines" to 0L,
                        "saved_meal_items" to 0L,
                        "saved_meals" to 0L,
                        "water_log" to 1L,
                        "weight_entries" to 1L,
                        "workout_exercises" to 0L,
                        "workout_sessions" to 0L,
                        "workout_sets" to 0L
                    )
                ),
                BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB to BackupDatabaseManifest(
                    schemaVersion = 6,
                    identityHash = customV6Hash,
                    sha256 = BackupZipCodec.sha256Hex(customDbFile),
                    byteSize = customDbFile.length(),
                    tableRowCounts = mapOf(
                        "bundled_recipe_log" to 0L,
                        "custom_food_nutrients" to 0L,
                        "custom_food_portions" to 0L,
                        "custom_food_safety_tags" to 0L,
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
        return tempFolder.newFile("v7_archive.fitbak").also { outArchive ->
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
        }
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
