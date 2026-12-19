package com.example.foods.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.recipes.bundled.domain.SimpleJsonReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

data class FoodMacros(
    val energyKcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0
)

sealed interface ImportState {
    data object Idle : ImportState
    data class Importing(val progress: Float? = null) : ImportState
    data object Success : ImportState
    data class Error(val message: String) : ImportState
}

data class ParsedFoodLine(
    val food: FoodEntity,
    val fts: FoodFtsEntity,
    val portions: List<FoodPortionEntity>,
    val nutrients: List<FoodNutrientEntity>
)

internal data class ParsedNutrientCatalog(
    val entities: List<NutrientEntity>,
    val keys: List<String>,
    val valueCount: Int,
    val validOrder: Boolean
)

/**
 * Pure-Kotlin parser and order validator for `assets/foodsdata/nutrients.json`.
 * Validation rule: `hasData=true` entries must be the first [valueCount] entries.
 */
internal fun parseAndValidateNutrients(nutrientsString: String): ParsedNutrientCatalog? {
    val root = SimpleJsonReader.parseObject(nutrientsString) ?: return null
    val orderRaw = root["order"] as? List<*> ?: return null
    if (orderRaw.isEmpty()) return null

    val nutrientEntities = ArrayList<NutrientEntity>(orderRaw.size)
    val nutrientKeys = ArrayList<String>(orderRaw.size)

    for (i in orderRaw.indices) {
        val obj = orderRaw[i] as? Map<*, *> ?: return null
        val key = obj["key"] as? String ?: return null
        val name = obj["name"] as? String ?: return null
        val unit = obj["unit"] as? String ?: return null
        val group = obj["group"] as? String ?: return null
        val hasData = obj["hasData"] as? Boolean ?: false
        val note = obj["note"] as? String
        nutrientKeys.add(key)
        nutrientEntities.add(
            NutrientEntity(
                key = key,
                name = name,
                unit = unit,
                group = group,
                displayOrder = i + 1,
                hasData = hasData,
                note = note
            )
        )
    }

    val valueCount = nutrientEntities.count { it.hasData }
    var validOrder = true
    for (i in 0 until valueCount) {
        if (!nutrientEntities[i].hasData) {
            validOrder = false
            break
        }
    }
    if (validOrder) {
        for (i in valueCount until nutrientEntities.size) {
            if (nutrientEntities[i].hasData) {
                validOrder = false
                break
            }
        }
    }

    return ParsedNutrientCatalog(
        entities = nutrientEntities,
        keys = nutrientKeys,
        valueCount = valueCount,
        validOrder = validOrder
    )
}

/**
 * Single-source-of-truth catalog sync from `nutrients.json` into `nutrients`.
 * Safe on repeat launches: [FoodNutrientEntity] has no foreign keys on `nutrients`,
 * so `OnConflictStrategy.REPLACE` updates labels/groups without cascading deletes.
 */
internal suspend fun syncNutrientsCatalog(
    foodDao: FoodDao,
    nutrientsString: String,
    onError: (String, Throwable?) -> Unit = { msg, tr -> Log.e("FoodsRepository", msg, tr) }
): Boolean {
    val parsed = parseAndValidateNutrients(nutrientsString)
    if (parsed == null) {
        onError("Invalid nutrients.json during catalog sync; skipping nutrient name sync.", null)
        return false
    }
    if (!parsed.validOrder) {
        onError("Invalid nutrient order: hasData=true nutrients must be the first ${parsed.valueCount} entries.", null)
        return false
    }
    foodDao.insertNutrients(parsed.entities)
    return true
}

/**
 * Pure function parsing one line of foods.jsonl.
 * - input: line string, nutrient keys, valueCount
 * - output: food + nutrient rows + portion rows, or null for a malformed line
 * - null nutrient entries are skipped (no food_nutrients row inserted)
 * - an n array longer than valueCount is truncated
 * - an n array shorter than valueCount is accepted
 * - portions are parsed into FoodPortionEntity
 */
fun parseFoodJsonLine(
    line: String,
    nutrientKeys: List<String>,
    valueCount: Int
): ParsedFoodLine? {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return null
    return try {
        val json = JSONObject(trimmed)
        val id = json.getString("id")
        val desc = json.getString("d")
        val category = json.optString("c", "")
        val source = json.optString("s", "USDA_SR_LEGACY")

        val food = FoodEntity(
            id = id,
            description = desc,
            category = category,
            source = source
        )
        val fts = FoodFtsEntity(description = desc, foodId = id)

        val nutrientEntities = mutableListOf<FoodNutrientEntity>()
        val nArray = json.optJSONArray("n")
        if (nArray != null) {
            val maxLen = minOf(nArray.length(), valueCount, nutrientKeys.size)
            for (i in 0 until maxLen) {
                if (!nArray.isNull(i)) {
                    val value = nArray.getDouble(i)
                    nutrientEntities.add(
                        FoodNutrientEntity(
                            foodId = id,
                            nutrientKey = nutrientKeys[i],
                            amountPer100g = value
                        )
                    )
                }
            }
        }

        val portionEntities = mutableListOf<FoodPortionEntity>()
        val pArray = json.optJSONArray("p")
        if (pArray != null) {
            for (i in 0 until pArray.length()) {
                val portionItem = pArray.optJSONArray(i)
                if (portionItem != null && portionItem.length() >= 2) {
                    val label = portionItem.getString(0)
                    val grams = portionItem.getDouble(1)
                    portionEntities.add(
                        FoodPortionEntity(
                            foodId = id,
                            label = label,
                            gramWeight = grams,
                            sortOrder = i
                        )
                    )
                }
            }
        }

        ParsedFoodLine(
            food = food,
            fts = fts,
            portions = portionEntities,
            nutrients = nutrientEntities
        )
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        null
    }
}

interface FoodsRepository {
    val importState: StateFlow<ImportState>
    fun searchFoods(query: String): Flow<List<FoodEntity>> = searchFoods(query, null)
    fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>>
    fun getFoodSourceCounts(): Flow<List<com.example.foods.domain.FoodSourceCount>>
    fun getFoodById(id: String): Flow<FoodEntity?>
    fun getPortions(foodId: String): Flow<List<FoodPortionEntity>>
    fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>>
    suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros>
    suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity>
    suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount>
    suspend fun getNutrientsForFoodIdsByKeys(
        foodIds: List<String>,
        nutrientKeys: Set<String>
    ): List<FoodNutrientAmount> {
        if (foodIds.isEmpty() || nutrientKeys.isEmpty()) return emptyList()
        return getNutrientsForFoodIds(foodIds).filter { it.nutrientKey in nutrientKeys }
    }
    fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>> = flowOf(emptyList())
    suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String> = emptyList()
    suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> = emptyMap()
    suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: Collection<String>) {}
    suspend fun deleteSafetyTagsForFood(foodId: String) {}
    suspend fun getAllReportableNutrients(): List<NutrientEntity>
    suspend fun getSupplementFoodIds(foodIds: List<String>): Set<String> = emptySet()
    suspend fun getPortionsForFoodIds(foodIds: List<String>): List<FoodPortionEntity> = emptyList()
    suspend fun getTopUsdaSuggestionRows(
        nutrientKey: String,
        eligibleCategories: Set<String>,
        limit: Int = 50
    ): List<UsdaNutrientSuggestionRow> = emptyList()
    suspend fun findByBarcode(barcode: String): FoodEntity? = null
    suspend fun initializeDatabase()
    suspend fun seedIfEmpty()
}

class DefaultFoodsRepository(
    private val context: Context,
    private val foodDatabase: FoodDatabase
) : FoodsRepository {

    private val foodDao: FoodDao = foodDatabase.foodDao()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Importing())
    override val importState: StateFlow<ImportState> = _importState.asStateFlow()

    companion object {
        fun buildFtsMatchQuery(query: String): String = com.example.foods.data.buildFtsMatchQuery(query)
    }

    override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> {
        val ftsMatch = buildFtsMatchQuery(query)
        if (ftsMatch.isEmpty()) {
            return flowOf(emptyList())
        }

        val trimmed = query.trim()
        // Escape % and _ in LIKE prefix
        val escapedPrefix = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        val prefixMatch = "$escapedPrefix%"

        return if (sourceFilter != null && !sourceFilter.equals("ALL", ignoreCase = true)) {
            foodDao.searchFoodsFtsBySource(ftsQuery = ftsMatch, prefixQuery = prefixMatch, source = sourceFilter)
        } else {
            foodDao.searchFoodsFts(ftsQuery = ftsMatch, prefixQuery = prefixMatch)
        }
    }

    override fun getFoodSourceCounts(): Flow<List<com.example.foods.domain.FoodSourceCount>> {
        return foodDao.getFoodSourceCounts()
    }

    override fun getFoodById(id: String): Flow<FoodEntity?> {
        return foodDao.getFoodById(id)
    }

    override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> {
        return foodDao.getPortionsForFood(foodId)
    }

    override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> {
        return foodDao.getNutrientsForFood(foodId)
    }

    override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> {
        if (foodIds.isEmpty()) return emptyMap()
        val entities = foodDao.getMacrosForFoodIds(foodIds.distinct())
        val resultMap = mutableMapOf<String, MutableMap<String, Double>>()

        entities.forEach { entity ->
            val macroMap = resultMap.getOrPut(entity.foodId) { mutableMapOf() }
            if (entity.amountPer100g != null) {
                macroMap[entity.nutrientKey] = entity.amountPer100g
            }
        }

        return resultMap.mapValues { (_, values) ->
            FoodMacros(
                energyKcal = values["energy_kcal"] ?: 0.0,
                proteinG = values["protein_g"] ?: 0.0,
                carbsG = values["carbs_g"] ?: 0.0,
                fatG = values["fat_g"] ?: 0.0
            )
        }
    }

    override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> {
        if (foodIds.isEmpty()) return emptyMap()
        return foodDao.getFoodsByIds(foodIds.distinct()).associateBy { it.id }
    }

    override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> {
        val distinct = foodIds.distinct()
        if (distinct.isEmpty()) return emptyList()
        // Query in chunks of at most 900 ids
        return distinct.chunked(900).flatMap { chunk ->
            foodDao.getNutrientsForFoodIds(chunk)
        }
    }

    override suspend fun getNutrientsForFoodIdsByKeys(
        foodIds: List<String>,
        nutrientKeys: Set<String>
    ): List<FoodNutrientAmount> {
        val distinctIds = foodIds.distinct()
        val distinctKeys = nutrientKeys.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        if (distinctIds.isEmpty() || distinctKeys.isEmpty()) return emptyList()
        return distinctKeys.chunked(450).flatMap { keyChunk ->
            val maxIds = (900 - keyChunk.size).coerceAtLeast(1)
            distinctIds.chunked(maxIds).flatMap { idChunk ->
                foodDao.getNutrientsForFoodIdsByKeys(idChunk, keyChunk)
            }
        }
    }

    override suspend fun getAllReportableNutrients(): List<NutrientEntity> {
        return foodDao.getAllReportableNutrients()
    }

    override suspend fun getPortionsForFoodIds(foodIds: List<String>): List<FoodPortionEntity> {
        val distinct = foodIds.distinct()
        if (distinct.isEmpty()) return emptyList()
        return distinct.chunked(900).flatMap { foodDao.getPortionsForFoodIds(it) }
    }

    override suspend fun getTopUsdaSuggestionRows(nutrientKey: String, eligibleCategories: Set<String>, limit: Int) =
        if (eligibleCategories.isEmpty() || limit <= 0) emptyList() else foodDao.getTopUsdaSuggestionRows(nutrientKey, eligibleCategories.toList(), limit)

    override suspend fun initializeDatabase() {
        withContext(Dispatchers.IO) {
            try {
                // Find asset paths
                val assetManager = context.assets
                val manifestPath = findAssetPath("manifest.json")
                val nutrientsPath = findAssetPath("nutrients.json")
                val foodsPath = findAssetPath("foods.jsonl")

                if (manifestPath == null || nutrientsPath == null || foodsPath == null) {
                    Log.w("FoodsRepository", "Foods data assets not found. Falling back to sample seeding if empty.")
                    seedFallbackIfEmpty()
                    _importState.value = ImportState.Success
                    return@withContext
                }

                // Read manifest.json
                val manifestString = assetManager.open(manifestPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val manifestJson = JSONObject(manifestString)
                val targetVersion = manifestJson.getInt("dataVersion")
                val expectedFoodCount = manifestJson.optInt("foodCount", -1)

                val currentVersionStr = foodDao.getDataMeta("data_version")
                val currentCount = foodDao.getFoodCount()

                if (currentVersionStr == targetVersion.toString() && currentCount > 0) {
                    try {
                        val nutrientsString = assetManager.open(nutrientsPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                        syncNutrientsCatalog(foodDao = foodDao, nutrientsString = nutrientsString)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.e("FoodsRepository", "Failed to read/sync nutrients.json when skipping import: ${e.message}", e)
                    }
                    Log.i("FoodsRepository", "Food database already at version $targetVersion with $currentCount items. Skipping import.")
                    _importState.value = ImportState.Success
                    return@withContext
                }

                Log.i("FoodsRepository", "Starting USDA food import to version $targetVersion (current version: $currentVersionStr, current count: $currentCount)")
                _importState.value = ImportState.Importing(0f)

                // Read and validate nutrients.json
                val nutrientsString = assetManager.open(nutrientsPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsedCatalog = parseAndValidateNutrients(nutrientsString)
                if (parsedCatalog == null) {
                    val errorMsg = "Failed to parse nutrients.json during food database import."
                    Log.e("FoodsRepository", errorMsg)
                    _importState.value = ImportState.Error(errorMsg)
                    seedFallbackIfEmpty()
                    return@withContext
                }

                val valueCount = parsedCatalog.valueCount
                if (!parsedCatalog.validOrder) {
                    val errorMsg = "Invalid nutrient order: hasData=true nutrients must be the first $valueCount entries."
                    Log.e("FoodsRepository", errorMsg)
                    _importState.value = ImportState.Error(errorMsg)
                    seedFallbackIfEmpty()
                    return@withContext
                }
                val nutrientEntities = parsedCatalog.entities
                val nutrientKeys = parsedCatalog.keys

                // Open foods.jsonl for streaming line-by-line
                val foodsInputStream = assetManager.open(foodsPath)
                val reader = BufferedReader(InputStreamReader(foodsInputStream, Charsets.UTF_8))

                try {
                    // Single atomic transaction
                    foodDatabase.withTransaction {
                        // 1. Delete all existing reference tables
                        foodDao.deleteAllFoodPortions()
                        foodDao.deleteAllFoodNutrients()
                        foodDao.deleteAllFoodsFts()
                        foodDao.deleteAllNutrients()
                        foodDao.deleteAllFoods()
                        foodDao.deleteAllDataMeta()

                        // 2. Insert nutrients reference table
                        foodDao.insertNutrients(nutrientEntities)

                        // 3. Stream foods.jsonl line-by-line
                        val foodsBatch = ArrayList<FoodEntity>(500)
                        val ftsBatch = ArrayList<FoodFtsEntity>(500)
                        val portionsBatch = ArrayList<FoodPortionEntity>(1000)
                        val nutrientsBatch = ArrayList<FoodNutrientEntity>(20000)

                        var insertedFoodCount = 0
                        var skippedLinesCount = 0

                        var line: String? = reader.readLine()
                        while (line != null) {
                            val parsed = parseFoodJsonLine(line, nutrientKeys, valueCount)
                            if (parsed != null) {
                                foodsBatch.add(parsed.food)
                                ftsBatch.add(parsed.fts)
                                portionsBatch.addAll(parsed.portions)
                                nutrientsBatch.addAll(parsed.nutrients)
                                insertedFoodCount++

                                if (insertedFoodCount % 500 == 0) {
                                    val progress = if (expectedFoodCount > 0) {
                                        (insertedFoodCount.toFloat() / expectedFoodCount).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    _importState.value = ImportState.Importing(progress)
                                }

                                if (foodsBatch.size >= 500) {
                                    foodDao.insertFoods(foodsBatch)
                                    foodDao.insertFoodsFts(ftsBatch)
                                    foodsBatch.clear()
                                    ftsBatch.clear()
                                }

                                if (portionsBatch.size >= 1000) {
                                    foodDao.insertPortions(portionsBatch)
                                    portionsBatch.clear()
                                }

                                if (nutrientsBatch.size >= 20000) {
                                    foodDao.insertFoodNutrients(nutrientsBatch)
                                    nutrientsBatch.clear()
                                }
                            } else if (line.trim().isNotEmpty()) {
                                skippedLinesCount++
                            }
                            line = reader.readLine()
                        }

                        // Flush remaining items
                        if (foodsBatch.isNotEmpty()) {
                            foodDao.insertFoods(foodsBatch)
                            foodDao.insertFoodsFts(ftsBatch)
                            foodsBatch.clear()
                            ftsBatch.clear()
                        }
                        if (portionsBatch.isNotEmpty()) {
                            foodDao.insertPortions(portionsBatch)
                            portionsBatch.clear()
                        }
                        if (nutrientsBatch.isNotEmpty()) {
                            foodDao.insertFoodNutrients(nutrientsBatch)
                            nutrientsBatch.clear()
                        }

                        // Write data_meta version inside the same transaction
                        foodDao.insertDataMeta(DataMetaEntity(key = "data_version", value = targetVersion.toString()))

                        Log.i("FoodsRepository", "USDA import committed. Inserted $insertedFoodCount foods, skipped $skippedLinesCount lines. Expected from manifest: $expectedFoodCount")
                    }
                    _importState.value = ImportState.Success
                } finally {
                    reader.close()
                    foodsInputStream.close()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("FoodsRepository", "Error during food database import: ${e.message}", e)
                _importState.value = ImportState.Error(e.message ?: "Failed to import foods data")
                seedFallbackIfEmpty()
            }
        }
    }

    override suspend fun seedIfEmpty() {
        initializeDatabase()
    }

    private suspend fun seedFallbackIfEmpty() {
        if (foodDao.getFoodCount() == 0) {
            FoodDatabaseCallback.seedDatabaseIfEmpty(foodDao)
        }
    }

    private fun findAssetPath(fileName: String): String? {
        val assetManager = context.assets
        val subPath = "foodsdata/$fileName"
        return try {
            assetManager.open(subPath).close()
            subPath
        } catch (_: Exception) {
            try {
                assetManager.open(fileName).close()
                fileName
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * Applies a conservative plural-to-singular stem to a search token so plurals match singular
 * food descriptions under prefix/LIKE search (e.g. "potatoes" -> "potato", "berries" -> "berr").
 * - Leaves tokens of length <= 3 and tokens containing digits unchanged.
 * - Keeps the original token when stemming would leave fewer than 3 characters (e.g. "pies").
 */
internal fun stemSearchToken(token: String): String {
    if (token.length <= 3 || token.any { it.isDigit() }) return token
    val lower = token.lowercase(java.util.Locale.ROOT)
    val dropCount = when {
        lower.endsWith("oes") -> 2
        lower.endsWith("ies") -> 3
        lower.endsWith("ses") ||
            lower.endsWith("xes") ||
            lower.endsWith("ches") ||
            lower.endsWith("shes") -> 2
        lower.endsWith("s") &&
            !lower.endsWith("ss") &&
            !lower.endsWith("us") &&
            !lower.endsWith("is") -> 1
        else -> 0
    }
    if (dropCount == 0 || token.length - dropCount < 3) return token
    return token.dropLast(dropCount)
}

/**
 * Builds a sanitized FTS4 MATCH query string.
 * - Strips double quotes from user tokens first so they cannot break the query syntax.
 * - Replaces hyphens, colons, parentheses, and any non-alphanumeric/non-whitespace symbols with spaces.
 * - Filters out empty tokens and FTS boolean operators (AND, OR, NOT).
 * - Applies conservative singular stemming (length >= 4, min stem length 3, skips numerics).
 * - Each sanitized token becomes "token*" (quotes around token + asterisk inside).
 * - Empty or symbol-only queries return an empty string. Never throws on invalid inputs.
 */
fun buildFtsMatchQuery(query: String): String {
    if (query.isBlank()) return ""

    val withoutQuotes = query.replace("\"", "")

    val cleaned = buildString {
        for (ch in withoutQuotes) {
            if (ch.isLetterOrDigit() || ch.isWhitespace()) {
                append(ch)
            } else {
                append(' ')
            }
        }
    }

    val tokens = cleaned
        .split("\\s+".toRegex())
        .filter { it.isNotBlank() && it.uppercase() !in listOf("OR", "AND", "NOT") }

    if (tokens.isEmpty()) return ""

    return tokens.joinToString(" ") { "\"${stemSearchToken(it)}*\"" }
}
