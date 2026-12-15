package com.example.safety

import com.example.backup.data.BackupRestoreEngine
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import com.example.customfoods.data.CustomFoodDao
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure-JVM tests verifying:
 * 1) Every existing table in CustomFoodDatabase 6.json is byte-identical to 5.json.
 * 2) custom_food_safety_tags schema & index exist in 6.json and v6 identityHash is registered.
 * 3) safety_condition_mode is registered as Included BOOLEAN in BackupPreferenceRegistry.
 * 4) Default interface implementations on FoodsRepository & CustomFoodsRepository compile and filter cleanly.
 */
class SafetySchemaAndRegistryTest {

    @Test
    fun `all existing tables in CustomFoodDatabase schema v6 are identical to schema v5`() {
        val root = resolveProjectRoot()
        val v5File = File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/5.json")
        val v6File = File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/6.json")
        assertTrue("Missing 5.json", v5File.isFile)
        assertTrue("Missing 6.json", v6File.isFile)

        val v5Text = v5File.readText(Charsets.UTF_8)
        val v6Text = v6File.readText(Charsets.UTF_8)

        val existingTables = listOf(
            "custom_foods",
            "custom_food_nutrients",
            "custom_food_portions",
            "recipes",
            "recipe_ingredients",
            "bundled_recipe_log"
        )
        for (table in existingTables) {
            val v5Block = extractEntityObjectBlock(v5Text, table)
            val v6Block = extractEntityObjectBlock(v6Text, table)
            assertNotNull("$table missing from 5.json", v5Block)
            assertNotNull("$table missing from 6.json", v6Block)
            assertEquals("Table $table changed between v5 and v6", v5Block, v6Block)
        }
    }

    @Test
    fun `CustomFoodDatabase schema v6 defines custom_food_safety_tags table and index and hash is registered`() {
        val root = resolveProjectRoot()
        val v6File = File(root, "app/schemas/com.example.customfoods.data.CustomFoodDatabase/6.json")
        val v6Text = v6File.readText(Charsets.UTF_8)

        val identityHash = Regex(""""identityHash"\s*:\s*"([a-f0-9]+)"""").find(v6Text)?.groupValues?.get(1)
        assertNotNull("v6 identityHash missing", identityHash)
        assertEquals(identityHash, BackupRestoreEngine.KNOWN_CUSTOM_FOOD_DB_SCHEMA_HASHES[6])

        val tagsBlock = extractEntityObjectBlock(v6Text, "custom_food_safety_tags")
        assertNotNull("custom_food_safety_tags entity missing from 6.json", tagsBlock)
        tagsBlock!!
        assertTrue(tagsBlock.contains(""""columnName": "food_id""""))
        assertTrue(tagsBlock.contains(""""columnName": "tag_id""""))
        assertTrue(tagsBlock.contains(""""onDelete": "CASCADE""""))
        assertTrue(tagsBlock.contains("index_custom_food_safety_tags_food_id"))
        assertTrue(
            tagsBlock.contains("CREATE INDEX IF NOT EXISTS `index_custom_food_safety_tags_food_id` ON `\${TABLE_NAME}` (`food_id`)")
        )
    }

    @Test
    fun `phase 49A safety_condition_mode setting is Included BOOLEAN in BackupPreferenceRegistry`() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "safety_condition_mode")
        assertTrue("Expected safety_condition_mode to be Included, was $entry", entry is BackupPrefClassification.Included)
        assertEquals(PrefValueType.BOOLEAN, (entry as BackupPrefClassification.Included).valueType)
    }

    @Test
    fun `repository interface default methods filter requested keys and provide safe no-op tag defaults`() = runBlocking {
        val foodsRepo = object : FoodsRepository {
            override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
            override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
            override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
            override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
            override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
            override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
            override suspend fun getMacrosForFoodIds(foodIds: List<String>) = emptyMap<String, com.example.foods.data.FoodMacros>()
            override suspend fun getFoodsByIds(foodIds: List<String>) = emptyMap<String, FoodEntity>()
            override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = listOf(
                FoodNutrientAmount("f1", "retinol_ug", 300.0),
                FoodNutrientAmount("f1", "vitamin_c_mg", 40.0)
            )
            override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
            override suspend fun initializeDatabase() {}
            override suspend fun seedIfEmpty() {}
        }

        val customRepo = object : CustomFoodsRepository {
            override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
            override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
            override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> = flowOf(null)
            override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? = null
            override suspend fun getCustomFoodsByIds(ids: List<String>) = emptyMap<String, CustomFoodEntity>()
            override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> = flowOf(emptyList())
            override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> = emptyList()
            override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> = flowOf(emptyList())
            override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> = emptyList()
            override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> = listOf(
                CustomFoodNutrientEntity("CUSTOM:1", "iron_mg", 18.0),
                CustomFoodNutrientEntity("CUSTOM:1", "water_g", 5.0)
            )
            override suspend fun getMacrosForFoodIds(foodIds: List<String>) = emptyMap<String, com.example.foods.data.FoodMacros>()
            override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> = emptySet()
            override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String = "CUSTOM:1"
            override suspend fun deleteCustomFood(id: String) {}
        }

        val filteredUsda = foodsRepo.getNutrientsForFoodIdsByKeys(listOf("f1"), setOf("retinol_ug", "missing_key"))
        assertEquals(1, filteredUsda.size)
        assertEquals("retinol_ug", filteredUsda.single().nutrientKey)
        assertTrue(foodsRepo.getNutrientsForFoodIdsByKeys(listOf("f1"), emptySet()).isEmpty())
        assertTrue(foodsRepo.getSafetyTagIdsForFoodDirect("f1").isEmpty())
        assertTrue(foodsRepo.getSafetyTagsForFoodIds(listOf("f1")).isEmpty())
        assertTrue(foodsRepo.observeSafetyTagIdsForFood("f1").first().isEmpty())

        val filteredCustom = customRepo.getNutrientsForFoodIdsByKeys(listOf("CUSTOM:1"), setOf("water_g"))
        assertEquals(1, filteredCustom.size)
        assertEquals("water_g", filteredCustom.single().nutrientKey)
        assertTrue(customRepo.getNutrientsForFoodIdsByKeys(emptyList(), setOf("water_g")).isEmpty())
        assertTrue(customRepo.getSafetyTagIdsForFoodDirect("CUSTOM:1").isEmpty())
        assertTrue(customRepo.getSafetyTagsForFoodIds(listOf("CUSTOM:1")).isEmpty())
        assertTrue(customRepo.observeSafetyTagIdsForFood("CUSTOM:1").first().isEmpty())
    }

    private fun extractEntityObjectBlock(schemaJson: String, tableName: String): String? {
        val marker = """"tableName": "$tableName""""
        val markerIdx = schemaJson.indexOf(marker)
        if (markerIdx < 0) return null

        var openIdx = markerIdx
        while (openIdx >= 0 && schemaJson[openIdx] != '{') {
            openIdx--
        }
        if (openIdx < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIdx until schemaJson.length) {
            val ch = schemaJson[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return schemaJson.substring(openIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun resolveProjectRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".")
        while (cur != null) {
            if (File(cur, "app/schemas").isDirectory) return cur
            cur = cur.parentFile
        }
        return File(System.getProperty("user.dir") ?: ".")
    }
}
