package com.example.safety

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
import com.example.backup.data.BackupRestoreMetaStore
import com.example.backup.data.BackupRestorePaths
import com.example.backup.data.StartupRestoreApplier
import com.example.backup.data.StorageSpaceChecker
import com.example.backup.domain.BackupArchiveSpec
import com.example.backup.domain.BackupDatabaseManifest
import com.example.backup.domain.BackupManifest
import com.example.backup.domain.BackupOutcome
import com.example.backup.domain.BackupPrefsManifest
import com.example.backup.domain.BackupZipCodec
import com.example.backup.domain.PrefStore
import com.example.backup.domain.StartupRestoreResult
import com.example.customfoods.data.CustomFoodDatabase
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.DefaultCustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.diary.data.UserDatabase
import com.example.foods.data.DefaultFoodsRepository
import com.example.foods.data.FoodDatabase
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodNutrientEntity
import com.example.foods.data.NutrientEntity
import com.example.foods.data.RoutingFoodsRepository
import com.example.settings.data.DefaultAppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class SafetyStorageAndBackupTest {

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
        context.deleteDatabase("safety_mig_v5_v6.db")
        context.deleteDatabase("safety_cascade.db")
        context.deleteDatabase("safety_tags_repo.db")
        context.deleteDatabase("safety_food_ref_query.db")
        BackupRestorePaths.safetyRoot(context).deleteRecursively()
        BackupRestorePaths.pendingRoot(context).deleteRecursively()
        BackupRestorePaths.pendingStagingDir(context).deleteRecursively()
        BackupRestorePaths.cacheCreateDir(context).deleteRecursively()
        BackupRestorePaths.cacheValidateDir(context).deleteRecursively()
        File(context.cacheDir, "startup_verify").deleteRecursively()
        File(context.cacheDir, "startup_rollback_verify").deleteRecursively()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("nutrient_targets", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("backup_restore_meta", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `custom food database auto-migrates cleanly from v5 to v6 preserving all 6 existing tables`() = runBlocking {
        val dbName = "safety_mig_v5_v6.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        buildV5CustomDb(dbFile)

        val migrated = Room.databaseBuilder(context, CustomFoodDatabase::class.java, dbName)
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val version = migrated.openHelper.readableDatabase.query("PRAGMA user_version").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }
        assertEquals(6, version)

        val dao = migrated.customFoodDao()
        val food = dao.getCustomFoodByIdDirect("CUSTOM:supp-v5")!!
        assertEquals("Liver Support Mix", food.name)
        assertTrue(food.isSupplement)
        assertEquals("capsule", food.supplementForm)

        val nutrients = dao.getNutrientsForFoodDirect("CUSTOM:supp-v5")
        assertEquals(1, nutrients.size)
        assertEquals("vitamin_b6_mg", nutrients.single().nutrientKey)
        assertEquals(50.0, nutrients.single().amountPer100g, 0.0001)

        val portions = dao.getPortionsForFoodDirect("CUSTOM:supp-v5")
        assertEquals(1, portions.size)
        assertEquals("1 capsule", portions.single().label)

        val recipeFood = dao.getCustomFoodByIdDirect("CUSTOM:recipe-v5")!!
        assertEquals("Protein Bowl", recipeFood.name)
        val recipe = migrated.recipeDao().getRecipeByFoodId("CUSTOM:recipe-v5")!!
        assertEquals(2, recipe.servings)
        val ingredients = migrated.recipeDao().getIngredientsForRecipe("CUSTOM:recipe-v5")
        assertEquals(1, ingredients.size)
        assertEquals("Oats", ingredients.single().ingredientName)

        val bundled = migrated.bundledRecipeDao().getAllLogs()
        assertEquals(1, bundled.size)
        assertEquals("pack_breakfast_oats", bundled.single().recipeKey)

        // Verify new index exists and safety tags table works immediately
        var hasIndex = false
        migrated.openHelper.readableDatabase.query("PRAGMA index_list('custom_food_safety_tags')").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIdx) == "index_custom_food_safety_tags_food_id") {
                    hasIndex = true
                }
            }
        }
        assertTrue("Expected index_custom_food_safety_tags_food_id after 5->6 migration", hasIndex)

        dao.replaceSafetyTagsForFood("CUSTOM:supp-v5", listOf("green_tea_extract", "kava"))
        assertEquals(listOf("green_tea_extract", "kava"), dao.getSafetyTagIdsForFoodDirect("CUSTOM:supp-v5"))
    }

    @Test
    fun `deleting a custom food cascades to custom_food_safety_tags while editing preserves tags`() = runBlocking {
        val db = Room.databaseBuilder(context, CustomFoodDatabase::class.java, "safety_cascade.db")
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
        val dao = db.customFoodDao()
        val repo = DefaultCustomFoodsRepository(dao)

        val foodId = "CUSTOM:cascade-supp"
        dao.saveCustomFoodWithDetails(
            food = CustomFoodEntity(
                id = foodId,
                name = "Test Supp",
                category = "Supplement",
                isSupplement = true,
                supplementForm = "powder"
            ),
            portions = listOf(CustomFoodPortionEntity(foodId = foodId, label = "1 scoop", gramWeight = 5.0, sortOrder = 0)),
            nutrients = listOf(CustomFoodNutrientEntity(foodId = foodId, nutrientKey = "energy_kcal", amountPer100g = 0.0))
        )
        repo.replaceSafetyTagsForFood(foodId, listOf("kava", "ashwagandha"))
        assertEquals(2, dao.getSafetyTagCount())

        // Editing the food updates in place and does not trigger CASCADE deletion on tags
        repo.saveCustomFood(
            draft = CustomFoodDraft(
                name = "Test Supp Renamed",
                category = "Supplement",
                isSupplement = true,
                supplementForm = "capsule",
                servingGrams = 5.0,
                enteredNutrients = mapOf("energy_kcal" to 10.0)
            ),
            existingId = foodId
        )
        assertEquals(listOf("ashwagandha", "kava"), repo.getSafetyTagIdsForFoodDirect(foodId))

        // Deleting parent custom food cascades to child safety tags
        repo.deleteCustomFood(foodId)
        assertNull(dao.getCustomFoodByIdDirect(foodId))
        assertEquals(0, dao.getSafetyTagCount())
        assertTrue(repo.getSafetyTagIdsForFoodDirect(foodId).isEmpty())
    }

    @Test
    fun `v5 fitbak archive restores cleanly into CustomFoodDatabase v6`() = runBlocking {
        val archiveFile = buildV5FitbakArchive()
        val liveUser = openUserDb()
        val liveCustom = openCustomDb()

        val uri = Uri.fromFile(archiveFile)
        val engine = BackupRestoreEngine(
            context = context,
            documentAccessor = TestDocAccessor(uri to archiveFile),
            storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
            appRestarter = AppRestarter {},
            clock = Clock.fixed(Instant.parse("2026-12-14T18:00:00Z"), ZoneOffset.UTC),
            ioDispatcher = Dispatchers.Unconfined,
            userDbProvider = { liveUser },
            customFoodDbProvider = { liveCustom }
        )

        val summary = engine.validateBackup(uri, "v5_backup.fitbak") {}
        assertEquals(5, summary.customFoodsDbVersion)
        assertEquals(2L, summary.customFoodsCount)

        engine.stageValidatedRestore(summary) {}
        liveUser.close()
        liveCustom.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, engine.consumeStartupRestoreResult())

        val restoredCustom = openCustomDb()
        val dao = restoredCustom.customFoodDao()
        assertEquals("Liver Support Mix", dao.getCustomFoodByIdDirect("CUSTOM:supp-v5")?.name)
        assertEquals(2, restoredCustom.recipeDao().getRecipeByFoodId("CUSTOM:recipe-v5")?.servings)
        assertEquals(1, restoredCustom.bundledRecipeDao().getAllLogs().size)
        assertEquals(0, dao.getSafetyTagCount())

        // Table is usable immediately post-restore
        dao.replaceSafetyTagsForFood("CUSTOM:supp-v5", listOf("black_cohosh"))
        assertEquals(listOf("black_cohosh"), dao.getSafetyTagIdsForFoodDirect("CUSTOM:supp-v5"))
    }

    @Test
    fun `backup round trip preserves custom_food_safety_tags and safety_condition_mode setting`() = runBlocking {
        val userDb = openUserDb()
        val customDb = openCustomDb()
        val customRepo = DefaultCustomFoodsRepository(customDb.customFoodDao())

        customDb.customFoodDao().saveCustomFoodWithDetails(
            food = CustomFoodEntity(
                id = "CUSTOM:rt-supp",
                name = "Curcumin Complex",
                category = "Supplement",
                isSupplement = true,
                supplementForm = "capsule"
            ),
            portions = emptyList(),
            nutrients = listOf(CustomFoodNutrientEntity("CUSTOM:rt-supp", "energy_kcal", 0.0))
        )
        customRepo.replaceSafetyTagsForFood("CUSTOM:rt-supp", listOf("turmeric_curcumin", "ashwagandha"))

        val appPrefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        appPrefs.edit().putBoolean("safety_condition_mode", true).commit()
        context.getSharedPreferences("nutrient_targets", Context.MODE_PRIVATE)
            .edit().putString("targets_data", "{}").commit()

        val backupFile = tempFolder.newFile("safety_roundtrip.fitbak")
        val uri = Uri.fromFile(backupFile)
        val engine = BackupRestoreEngine(
            context = context,
            documentAccessor = TestDocAccessor(uri to backupFile),
            storageSpaceChecker = StorageSpaceChecker { 512L * 1024L * 1024L },
            appRestarter = AppRestarter {},
            clock = Clock.fixed(Instant.parse("2026-12-14T18:05:00Z"), ZoneOffset.UTC),
            ioDispatcher = Dispatchers.Unconfined,
            userDbProvider = { userDb },
            customFoodDbProvider = { customDb }
        )

        val outcome = engine.createBackup(uri) {}
        assertTrue("Expected BackupSuccess, got $outcome", outcome is BackupOutcome.BackupSuccess)

        ZipFile(backupFile).use { zip ->
            val manifestJson = zip.getInputStream(zip.getEntry(BackupArchiveSpec.ENTRY_MANIFEST))
                .readBytes().toString(Charsets.UTF_8)
            val manifest = BackupZipCodec.parseAndValidateManifest(manifestJson, BuildConfig.APPLICATION_ID)
            val customManifest = manifest.databases.getValue(BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
            assertEquals(6, customManifest.schemaVersion)
            assertEquals(2L, customManifest.tableRowCounts["custom_food_safety_tags"])
            assertTrue(
                "safety_condition_mode must be exported in backup manifest",
                manifest.preferences.getValue(BackupArchiveSpec.ENTRY_APP_SETTINGS).keys.contains("safety_condition_mode")
            )
        }

        // Mutate live DB & setting before restore
        customDb.openHelper.writableDatabase.execSQL("DELETE FROM custom_foods")
        appPrefs.edit().putBoolean("safety_condition_mode", false).commit()

        val summary = engine.validateBackup(uri, "safety_roundtrip.fitbak") {}
        engine.stageValidatedRestore(summary) {}
        userDb.close()
        customDb.close()
        openedDbs.clear()

        StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(context)
        assertEquals(StartupRestoreResult.RESTORED, BackupRestoreMetaStore.consumeStartupRestoreResult(context))

        val restoredCustom = openCustomDb()
        assertEquals(
            listOf("ashwagandha", "turmeric_curcumin"),
            restoredCustom.customFoodDao().getSafetyTagIdsForFoodDirect("CUSTOM:rt-supp")
        )
        val restoredSettings = DefaultAppSettings(context)
        assertTrue(restoredSettings.safetyConditionMode.value)
    }

    @Test
    fun `safetyConditionMode defaults to false and persists changes in DefaultAppSettings`() {
        val settings1 = DefaultAppSettings(context)
        assertFalse(settings1.safetyConditionMode.value)

        settings1.setSafetyConditionMode(true)
        assertTrue(settings1.safetyConditionMode.value)

        val settings2 = DefaultAppSettings(context)
        assertTrue(settings2.safetyConditionMode.value)

        settings2.setSafetyConditionMode(false)
        assertFalse(DefaultAppSettings(context).safetyConditionMode.value)
    }

    @Test
    fun `filtered getNutrientsForFoodIdsByKeys returns only requested keys and keeps missing or null nutrients absent`() = runBlocking {
        val foodDb = Room.databaseBuilder(context, FoodDatabase::class.java, "safety_food_ref_query.db")
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
        val customDb = Room.databaseBuilder(context, CustomFoodDatabase::class.java, "safety_tags_repo.db")
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val foodDao = foodDb.foodDao()
        foodDao.insertNutrients(
            listOf(
                NutrientEntity("retinol_ug", "Retinol", "ug", "Vitamins", 1, hasData = true),
                NutrientEntity("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 2, hasData = true),
                NutrientEntity("water_g", "Water", "g", "General", 3, hasData = true),
                NutrientEntity("iron_mg", "Iron", "mg", "Minerals", 4, hasData = true),
                NutrientEntity("hidden_k", "Hidden", "mg", "Minerals", 5, hasData = false)
            )
        )
        foodDao.insertFoods(listOf(FoodEntity("USDA:1", "Egg yolk", "Dairy and Egg Products", "USDA_SR_LEGACY")))
        foodDao.insertFoodNutrients(
            listOf(
                FoodNutrientEntity("USDA:1", "retinol_ug", 371.0),
                FoodNutrientEntity("USDA:1", "vitamin_c_mg", 0.0),
                FoodNutrientEntity("USDA:1", "water_g", 52.3),
                FoodNutrientEntity("USDA:1", "iron_mg", null),
                FoodNutrientEntity("USDA:1", "hidden_k", 9.0)
            )
        )

        customDb.customFoodDao().saveCustomFoodWithDetails(
            food = CustomFoodEntity("CUSTOM:1", "Custom Multi", "Supplement", isSupplement = true),
            portions = emptyList(),
            nutrients = listOf(
                CustomFoodNutrientEntity("CUSTOM:1", "retinol_ug", 1500.0),
                CustomFoodNutrientEntity("CUSTOM:1", "vitamin_c_mg", 500.0)
            )
        )

        val defaultFoodsRepo = DefaultFoodsRepository(context, foodDb)
        val customRepo = DefaultCustomFoodsRepository(customDb.customFoodDao())
        val routingRepo = RoutingFoodsRepository(defaultFoodsRepo, customRepo, foodDao)

        // Request retinol_ug + iron_mg + selenium_ug + hidden_k: null/missing/has_data=0 stay absent
        val safetyFiltered = routingRepo.getNutrientsForFoodIdsByKeys(
            foodIds = listOf("USDA:1", "CUSTOM:1"),
            nutrientKeys = setOf("retinol_ug", "iron_mg", "selenium_ug", "hidden_k")
        )
        assertEquals(2, safetyFiltered.size)
        assertEquals(371.0, safetyFiltered.first { it.foodId == "USDA:1" && it.nutrientKey == "retinol_ug" }.amountPer100g, 0.0001)
        assertEquals(1500.0, safetyFiltered.first { it.foodId == "CUSTOM:1" && it.nutrientKey == "retinol_ug" }.amountPer100g, 0.0001)
        assertFalse(safetyFiltered.any { it.nutrientKey == "iron_mg" })
        assertFalse(safetyFiltered.any { it.nutrientKey == "selenium_ug" })
        assertFalse(safetyFiltered.any { it.nutrientKey == "hidden_k" })

        // Reusable for hydration water_g parameter
        val waterFiltered = routingRepo.getNutrientsForFoodIdsByKeys(
            foodIds = listOf("USDA:1", "CUSTOM:1"),
            nutrientKeys = setOf("water_g")
        )
        assertEquals(1, waterFiltered.size)
        assertEquals("USDA:1", waterFiltered.single().foodId)
        assertEquals(52.3, waterFiltered.single().amountPer100g, 0.0001)

        // Empty inputs are safe
        assertTrue(routingRepo.getNutrientsForFoodIdsByKeys(emptyList(), setOf("water_g")).isEmpty())
        assertTrue(routingRepo.getNutrientsForFoodIdsByKeys(listOf("USDA:1"), emptySet()).isEmpty())
    }

    @Test
    fun `tag CRUD and batch reads work through CustomFoodsRepository and RoutingFoodsRepository`() = runBlocking {
        val foodDb = Room.databaseBuilder(context, FoodDatabase::class.java, "safety_food_ref_query.db")
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }
        val customDb = Room.databaseBuilder(context, CustomFoodDatabase::class.java, "safety_tags_repo.db")
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
            .also { openedDbs.add(it) }

        val customRepo = DefaultCustomFoodsRepository(customDb.customFoodDao())
        val routingRepo = RoutingFoodsRepository(
            defaultFoodsRepository = DefaultFoodsRepository(context, foodDb),
            customFoodsRepository = customRepo,
            foodDao = foodDb.foodDao()
        )

        customDb.customFoodDao().insertCustomFood(CustomFoodEntity("CUSTOM:s1", "Supp 1", "Supplement", isSupplement = true))
        customDb.customFoodDao().insertCustomFood(CustomFoodEntity("CUSTOM:s2", "Supp 2", "Supplement", isSupplement = true))

        routingRepo.replaceSafetyTagsForFood("CUSTOM:s1", listOf("  kava ", "green_tea_extract", "kava", ""))
        routingRepo.replaceSafetyTagsForFood("CUSTOM:s2", listOf("caffeine"))
        // Non-custom USDA IDs are safely ignored
        routingRepo.replaceSafetyTagsForFood("USDA:99", listOf("kava"))

        assertEquals(listOf("green_tea_extract", "kava"), routingRepo.observeSafetyTagIdsForFood("CUSTOM:s1").first())
        assertEquals(listOf("green_tea_extract", "kava"), routingRepo.getSafetyTagIdsForFoodDirect("CUSTOM:s1"))
        assertTrue(routingRepo.getSafetyTagIdsForFoodDirect("USDA:99").isEmpty())

        val batch = routingRepo.getSafetyTagsForFoodIds(listOf("CUSTOM:s1", "CUSTOM:s2", "USDA:99", "CUSTOM:missing"))
        assertEquals(setOf("green_tea_extract", "kava"), batch["CUSTOM:s1"])
        assertEquals(setOf("caffeine"), batch["CUSTOM:s2"])
        assertNull(batch["USDA:99"])
        assertNull(batch["CUSTOM:missing"])

        routingRepo.deleteSafetyTagsForFood("CUSTOM:s1")
        assertTrue(customRepo.getSafetyTagIdsForFoodDirect("CUSTOM:s1").isEmpty())
        assertEquals(listOf("caffeine"), customRepo.getSafetyTagIdsForFoodDirect("CUSTOM:s2"))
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

    private fun buildV5CustomDb(dbFile: File): String {
        val root = resolveProjectRoot()
        val schemaFile = File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/5.json")
        return buildDbFromSchema(schemaFile, dbFile) { db ->
            db.execSQL(
                "INSERT INTO custom_foods (id, name, category, note, barcode, is_supplement, supplement_form, created_at, updated_at) " +
                    "VALUES ('CUSTOM:supp-v5', 'Liver Support Mix', 'Supplement', 'test', NULL, 1, 'capsule', 1000, 1000)"
            )
            db.execSQL(
                "INSERT INTO custom_food_nutrients (food_id, nutrient_key, amount_per_100g) " +
                    "VALUES ('CUSTOM:supp-v5', 'vitamin_b6_mg', 50.0)"
            )
            db.execSQL(
                "INSERT INTO custom_food_portions (id, food_id, label, gram_weight, sort_order) " +
                    "VALUES (1, 'CUSTOM:supp-v5', '1 capsule', 1.0, 0)"
            )
            db.execSQL(
                "INSERT INTO custom_foods (id, name, category, note, barcode, is_supplement, supplement_form, created_at, updated_at) " +
                    "VALUES ('CUSTOM:recipe-v5', 'Protein Bowl', 'Recipe', NULL, NULL, 0, NULL, 2000, 2000)"
            )
            db.execSQL(
                "INSERT INTO recipes (food_id, servings, cooked_weight_g, source, is_estimate, created_at, updated_at) " +
                    "VALUES ('CUSTOM:recipe-v5', 2, 400.0, 'USER', 0, 2000, 2000)"
            )
            db.execSQL(
                "INSERT INTO recipe_ingredients (id, recipe_food_id, position, ingredient_food_id, ingredient_name, grams) " +
                    "VALUES (1, 'CUSTOM:recipe-v5', 0, 'USDA:1', 'Oats', 100.0)"
            )
            db.execSQL(
                "INSERT INTO bundled_recipe_log (recipe_key, pack_id, food_id, imported_version, imported_at) " +
                    "VALUES ('pack_breakfast_oats', 'core_v1', 'CUSTOM:recipe-v5', 1, 2000)"
            )
        }
    }

    private fun buildV5FitbakArchive(): File {
        val dir = tempFolder.newFolder("v5_src")
        val userDbFile = File(dir, BackupArchiveSpec.ENTRY_USER_DB)
        val customDbFile = File(dir, BackupArchiveSpec.ENTRY_CUSTOM_FOODS_DB)
        val root = resolveProjectRoot()

        val userV7Hash = buildDbFromSchema(
            File(root, "app/schemas/com.example.diary.data.UserDatabase/7.json"),
            userDbFile
        ) {}
        val customV5Hash = buildV5CustomDb(customDbFile)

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
            createdUtc = "2026-12-14T18:00:00Z",
            databases = mapOf(
                BackupArchiveSpec.ENTRY_USER_DB to BackupDatabaseManifest(
                    schemaVersion = 7,
                    identityHash = userV7Hash,
                    sha256 = BackupZipCodec.sha256Hex(userDbFile),
                    byteSize = userDbFile.length(),
                    tableRowCounts = mapOf(
                        "body_measurements" to 0L,
                        "diary_entries" to 0L,
                        "routine_exercises" to 0L,
                        "routines" to 0L,
                        "saved_meal_items" to 0L,
                        "saved_meals" to 0L,
                        "water_log" to 0L,
                        "weight_entries" to 0L,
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
                        "bundled_recipe_log" to 1L,
                        "custom_food_nutrients" to 1L,
                        "custom_food_portions" to 1L,
                        "custom_foods" to 2L,
                        "recipe_ingredients" to 1L,
                        "recipes" to 1L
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
