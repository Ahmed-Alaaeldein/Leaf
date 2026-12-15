package com.example.foods.ui

import androidx.lifecycle.SavedStateHandle
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.customfoods.domain.SaveCustomFoodResult
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.domain.aggregateDayNutrients
import com.example.diary.domain.formatBreakdownPortion
import com.example.diary.domain.formatServingQuantity
import com.example.diary.domain.pluralQuantityForServing
import com.example.foods.data.DataMetaEntity
import com.example.foods.data.FoodDao
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodFtsEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodNutrientEntity
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.data.UsdaNutrientSuggestionRow
import com.example.foods.data.parseAndValidateNutrients
import com.example.foods.data.syncNutrientsCatalog
import com.example.foods.domain.FoodSourceCount
import com.example.ui.navigation.FoodDiaryNavArgs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SupplementLoggingVmTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun resolveRepoFile(relativePath: String): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(userDir, relativePath),
            File(userDir, "app/$relativePath"),
            File(userDir.parentFile ?: userDir, relativePath)
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate $relativePath from user.dir=${userDir.absolutePath}")
    }

    private class FakeFoodsRepo(
        private val foods: MutableStateFlow<Map<String, FoodEntity>>,
        private val portions: MutableStateFlow<List<FoodPortionEntity>>,
        private val nutrients: List<FoodNutrientDetail> = emptyList()
    ) : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> =
            MutableStateFlow(foods.value[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = portions
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(nutrients)
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            foods.value.filterKeys { it in foodIds }
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() = Unit
        override suspend fun seedIfEmpty() = Unit
    }

    private class FakeCustomRepo(items: List<CustomFoodEntity>) : CustomFoodsRepository {
        private val customMap = items.associateBy { it.id }
        override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> = flowOf(itemsOrEmpty(customMap))
        override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
        override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> = flowOf(customMap[id])
        override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? = customMap[id]
        override suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity> =
            customMap.filterKeys { it in ids }
        override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> = flowOf(emptyList())
        override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> = emptyList()
        override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> = flowOf(emptyList())
        override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> =
            customMap.values.filter { it.id in ids && it.isSupplement }.map { it.id }.toSet()
        override suspend fun saveCustomFoodWithResult(draft: CustomFoodDraft, existingId: String?): SaveCustomFoodResult =
            SaveCustomFoodResult.Success("CUSTOM:new")
        override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String = "CUSTOM:new"
        override suspend fun deleteCustomFood(id: String) = Unit

        private fun itemsOrEmpty(map: Map<String, CustomFoodEntity>): List<CustomFoodEntity> = map.values.toList()
    }

    private class FakeDiaryRepo : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(emptyList())
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 1L
        override suspend fun updateEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntryById(id: Long) = Unit
        override suspend fun countEntriesForFood(foodId: String): Int = 0
    }

    private class InMemoryFoodDao : FoodDao {
        val nutrientsMap = LinkedHashMap<String, NutrientEntity>()
        val foodNutrientsList = mutableListOf<FoodNutrientEntity>()

        override suspend fun getFoodCount(): Int = 1
        override fun getAllFoods(): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoodsFts(ftsQuery: String, prefixQuery: String): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun searchFoodsFtsBySource(ftsQuery: String, prefixQuery: String, source: String): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(foodId: String): Flow<FoodEntity?> = flowOf(null)
        override suspend fun getFoodsByIds(foodIds: List<String>): List<FoodEntity> = emptyList()
        override fun getPortionsForFood(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrientsForFood(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): List<FoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getNutrientsForFoodIdsByKeys(
            foodIds: List<String>,
            nutrientKeys: List<String>
        ): List<FoodNutrientAmount> = emptyList()
        override suspend fun getPortionsForFoodIds(foodIds: List<String>): List<FoodPortionEntity> = emptyList()
        override suspend fun getTopUsdaSuggestionRows(
            nutrientKey: String,
            eligibleCategories: List<String>,
            limit: Int
        ): List<UsdaNutrientSuggestionRow> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> =
            nutrientsMap.values.filter { it.hasData }.sortedBy { it.displayOrder }
        override suspend fun getAllCatalogNutrients(): List<NutrientEntity> =
            nutrientsMap.values.sortedBy { it.displayOrder }
        override suspend fun deleteAllFoods() = Unit
        override suspend fun deleteAllFoodsFts() = Unit
        override suspend fun deleteAllNutrients() = nutrientsMap.clear()
        override suspend fun deleteAllFoodNutrients() = foodNutrientsList.clear()
        override suspend fun deleteAllFoodPortions() = Unit
        override suspend fun deleteAllDataMeta() = Unit
        override suspend fun getDataMeta(key: String): String? = null
        override suspend fun insertDataMeta(meta: DataMetaEntity) = Unit
        override suspend fun insertFoods(foods: List<FoodEntity>) = Unit
        override suspend fun insertFoodsFts(fts: List<FoodFtsEntity>) = Unit
        override suspend fun insertNutrients(nutrients: List<NutrientEntity>) {
            for (item in nutrients) {
                nutrientsMap[item.key] = item
            }
        }
        override suspend fun insertFoodNutrients(foodNutrients: List<FoodNutrientEntity>) {
            foodNutrientsList.addAll(foodNutrients)
        }
        override suspend fun insertPortions(portions: List<FoodPortionEntity>) = Unit
    }

    @Test
    fun suppNewLogDefaultsToOneServing() = runTest(testDispatcher) {
        val foodId = "CUSTOM:vitamin-b"
        val foodsRepo = FakeFoodsRepo(
            foods = MutableStateFlow(mapOf(foodId to FoodEntity(foodId, "Nutriville Vitamin B", "Supplements", "CUSTOM"))),
            portions = MutableStateFlow(listOf(FoodPortionEntity(1L, foodId, "1 serving", 1.0, 0)))
        )
        val customRepo = FakeCustomRepo(
            listOf(CustomFoodEntity(foodId, "Nutriville Vitamin B", "Supplements", null, isSupplement = true, createdAt = 1L, updatedAt = 1L))
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to foodId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val job = backgroundScope.launch { vm.uiState.collect {} }

        assertTrue(vm.uiState.value.isSupplement)
        assertEquals("1 serving", vm.uiState.value.selectedUnit)
        assertEquals("1", vm.uiState.value.amountInput)
        assertEquals(1.0, vm.uiState.value.calculatedGrams, 0.0001)
        job.cancel()
    }

    @Test
    fun nonSuppNewLogKeeps100GramsDefault() = runTest(testDispatcher) {
        val foodId = "CUSTOM:oatmeal"
        val foodsRepo = FakeFoodsRepo(
            foods = MutableStateFlow(mapOf(foodId to FoodEntity(foodId, "Oatmeal", "Custom", "CUSTOM"))),
            portions = MutableStateFlow(listOf(FoodPortionEntity(1L, foodId, "1 serving", 40.0, 0)))
        )
        val customRepo = FakeCustomRepo(
            listOf(CustomFoodEntity(foodId, "Oatmeal", "Custom", null, isSupplement = false, createdAt = 1L, updatedAt = 1L))
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to foodId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val job = backgroundScope.launch { vm.uiState.collect {} }

        assertFalse(vm.uiState.value.isSupplement)
        assertEquals("g", vm.uiState.value.selectedUnit)
        assertEquals("100", vm.uiState.value.amountInput)
        job.cancel()
    }

    @Test
    fun suppWithoutOneServingKeeps100g() = runTest(testDispatcher) {
        val foodId = "CUSTOM:mag-powder"
        val foodsRepo = FakeFoodsRepo(
            foods = MutableStateFlow(mapOf(foodId to FoodEntity(foodId, "Magnesium Powder", "Supplements", "CUSTOM"))),
            portions = MutableStateFlow(listOf(FoodPortionEntity(1L, foodId, "1 scoop", 5.0, 0)))
        )
        val customRepo = FakeCustomRepo(
            listOf(CustomFoodEntity(foodId, "Magnesium Powder", "Supplements", null, isSupplement = true, createdAt = 1L, updatedAt = 1L))
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to foodId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val job = backgroundScope.launch { vm.uiState.collect {} }

        assertTrue(vm.uiState.value.isSupplement)
        assertEquals("g", vm.uiState.value.selectedUnit)
        assertEquals("100", vm.uiState.value.amountInput)
        job.cancel()
    }

    @Test
    fun suppPrefillAndEditNotOverwritten() = runTest(testDispatcher) {
        val foodId = "CUSTOM:omega-3"
        val portionsFlow = MutableStateFlow(
            listOf(
                FoodPortionEntity(1L, foodId, "1 serving", 1.0, 0),
                FoodPortionEntity(2L, foodId, "1 capsule", 1.0, 1)
            )
        )
        val foodsRepo = FakeFoodsRepo(
            foods = MutableStateFlow(mapOf(foodId to FoodEntity(foodId, "Omega 3", "Supplements", "CUSTOM"))),
            portions = portionsFlow
        )
        val customRepo = FakeCustomRepo(
            listOf(CustomFoodEntity(foodId, "Omega 3", "Supplements", null, isSupplement = true, createdAt = 1L, updatedAt = 1L))
        )

        val prefillVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    "foodId" to foodId,
                    FoodDiaryNavArgs.ARG_AMOUNT to "3",
                    FoodDiaryNavArgs.ARG_UNIT to "1 capsule"
                )
            ),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val job1 = backgroundScope.launch { prefillVm.uiState.collect {} }
        assertEquals("1 capsule", prefillVm.uiState.value.selectedUnit)
        assertEquals("3", prefillVm.uiState.value.amountInput)
        job1.cancel()

        val editVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to foodId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val job2 = backgroundScope.launch { editVm.uiState.collect {} }
        editVm.onUnitSelected("1 capsule")
        editVm.onAmountChanged("2")
        portionsFlow.value = portionsFlow.value + FoodPortionEntity(3L, foodId, "2 capsules", 2.0, 2)
        assertEquals("1 capsule", editVm.uiState.value.selectedUnit)
        assertEquals("2", editVm.uiState.value.amountInput)
        job2.cancel()
    }

    @Test
    fun formatPortionMatchesAllSixCases() {
        val stringsXml = resolveRepoFile("app/src/main/res/values/strings.xml").readText(Charsets.UTF_8)
        fun extractString(name: String): String {
            val match = Regex("""<string name="$name">(.*?)</string>""").find(stringsXml)
                ?: error("Missing string resource $name")
            return match.groupValues[1].replace("&#215;", "\u00d7")
        }
        val pluralBlock = Regex("""<plurals name="format_serving_count">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
            .find(stringsXml)?.groupValues?.get(1) ?: error("Missing format_serving_count")
        val pluralOne = Regex("""<item quantity="one">(.*?)</item>""").find(pluralBlock)?.groupValues?.get(1)
            ?: error("Missing one plural")
        val pluralOther = Regex("""<item quantity="other">(.*?)</item>""").find(pluralBlock)?.groupValues?.get(1)
            ?: error("Missing other plural")

        val multiplierFmt = extractString("day_report_breakdown_portion_multiplier")
        val standardFmt = extractString("day_report_breakdown_portion_standard")
        val multNoGrams = extractString("format_serving_multiplier_no_grams")
        val stdNoGrams = extractString("format_serving_standard_no_grams")

        fun formatCase(qty: Double, label: String, grams: Double, isSupp: Boolean): String {
            val pluralFmt = if (pluralQuantityForServing(qty) == 1) pluralOne else pluralOther
            val oneServingStr = String.format(java.util.Locale.US, pluralFmt, formatServingQuantity(qty))
            return formatBreakdownPortion(
                quantity = qty,
                label = label,
                grams = grams,
                multiplierFormat = multiplierFmt,
                standardFormat = standardFmt,
                isSupplement = isSupp,
                multiplierNoGramsFormat = multNoGrams,
                standardNoGramsFormat = stdNoGrams,
                supplementOneServingFormatted = oneServingStr
            )
        }

        assertEquals("1 serving", formatCase(1.0, "1 serving", 1.0, true))
        assertEquals("2 servings", formatCase(2.0, "1 serving", 2.0, true))
        assertEquals("1.5 servings", formatCase(1.5, "1 serving", 1.5, true))
        assertEquals("3 \u00d7 1 capsule", formatCase(3.0, "1 capsule", 1.5, true))
        assertEquals("1 \u00d7 1 serving (240 g)", formatCase(1.0, "1 serving", 240.0, false))
        assertEquals("100 g (100 g)", formatCase(100.0, "g", 100.0, false))

        // Verify aggregateDayNutrients preserves supplement flag and shares formatter
        val agg = aggregateDayNutrients(
            entries = listOf(
                DiaryEntryEntity(1L, 100L, "BREAKFAST", "CUSTOM:s", "Vit B", 1.5, "1 capsule", 3.0, 1L),
                DiaryEntryEntity(2L, 100L, "LUNCH", "USDA:1", "Milk", 240.0, "1 serving", 1.0, 2L)
            ),
            existingFoods = mapOf(
                "CUSTOM:s" to FoodEntity("CUSTOM:s", "Vit B", "Supplements", "CUSTOM"),
                "USDA:1" to FoodEntity("USDA:1", "Milk", "Dairy", "USDA_SR_LEGACY")
            ),
            amountsByFood = listOf(
                FoodNutrientAmount("CUSTOM:s", "folate_ug", 100.0),
                FoodNutrientAmount("USDA:1", "folate_ug", 5.0)
            ),
            nutrients = listOf(NutrientEntity("folate_ug", "Vitamin B9 (Folate / Folic acid)", "µg", "Vitamins", 1, true)),
            supplementFoodIds = setOf("CUSTOM:s")
        )
        val contribs = agg.categories.first().nutrients.first().contributions
        assertTrue(contribs.first { it.foodId == "CUSTOM:s" }.isSupplement)
        assertFalse(contribs.first { it.foodId == "USDA:1" }.isSupplement)
    }

    @Test
    fun catalogHas82DataPlus16NoDataOrdered() {
        val text = resolveRepoFile("app/src/main/assets/foodsdata/nutrients.json").readText(Charsets.UTF_8)
        val parsed = parseAndValidateNutrients(text)
        assertNotNull(parsed)
        parsed!!
        assertTrue(parsed.validOrder)
        assertEquals(98, parsed.entities.size)
        assertEquals(82, parsed.valueCount)
        assertEquals(16, parsed.entities.count { !it.hasData })

        val byKey = parsed.entities.associateBy { it.key }
        assertEquals("Vitamin B1 (Thiamine)", byKey.getValue("vitamin_b1_mg").name)
        assertEquals("Vitamin B2 (Riboflavin)", byKey.getValue("vitamin_b2_mg").name)
        assertEquals("Vitamin B3 (Niacin)", byKey.getValue("vitamin_b3_mg").name)
        assertEquals("Vitamin B5 (Pantothenic Acid)", byKey.getValue("vitamin_b5_mg").name)
        assertEquals("Vitamin B6 (Pyridoxine)", byKey.getValue("vitamin_b6_mg").name)
        assertEquals("Vitamin B7 (Biotin)", byKey.getValue("biotin_ug").name)
        assertEquals("Vitamin B9 (Folate / Folic acid)", byKey.getValue("folate_ug").name)
        assertEquals("Vitamin B12 (Cobalamin)", byKey.getValue("vitamin_b12_ug").name)

        val secondLast = parsed.entities[96]
        val last = parsed.entities[97]
        assertEquals("inositol_mg", secondLast.key)
        assertEquals("Inositol", secondLast.name)
        assertEquals("mg", secondLast.unit)
        assertEquals("Vitamins", secondLast.group)
        assertFalse(secondLast.hasData)
        assertEquals("paba_mg", last.key)
        assertEquals("PABA (Para-Aminobenzoic Acid)", last.name)
        assertEquals("mg", last.unit)
        assertEquals("Vitamins", last.group)
        assertFalse(last.hasData)
    }

    @Test
    fun syncCatalogUpdatesNamesKeepsRows() = runTest(testDispatcher) {
        val dao = InMemoryFoodDao()
        dao.insertNutrients(
            listOf(
                NutrientEntity("biotin_ug", "Biotin", "µg", "Vitamins", 1, true),
                NutrientEntity("folate_ug", "Folate", "µg", "Vitamins", 2, true),
                NutrientEntity("vitamin_b12_ug", "Vitamin B12", "µg", "Vitamins", 3, true)
            )
        )
        dao.insertFoodNutrients(
            listOf(
                FoodNutrientEntity("USDA:100", "biotin_ug", 12.5),
                FoodNutrientEntity("CUSTOM:supp", "folate_ug", 400.0)
            )
        )

        val json = resolveRepoFile("app/src/main/assets/foodsdata/nutrients.json").readText(Charsets.UTF_8)
        var loggedError = false
        val synced = syncNutrientsCatalog(dao, json) { _, _ -> loggedError = true }

        assertTrue(synced)
        assertFalse(loggedError)
        assertEquals(98, dao.nutrientsMap.size)
        assertEquals("Vitamin B7 (Biotin)", dao.nutrientsMap.getValue("biotin_ug").name)
        assertEquals("Vitamin B9 (Folate / Folic acid)", dao.nutrientsMap.getValue("folate_ug").name)
        assertEquals("Vitamin B12 (Cobalamin)", dao.nutrientsMap.getValue("vitamin_b12_ug").name)
        assertEquals("Inositol", dao.nutrientsMap.getValue("inositol_mg").name)
        assertEquals("PABA (Para-Aminobenzoic Acid)", dao.nutrientsMap.getValue("paba_mg").name)
        assertEquals(2, dao.foodNutrientsList.size)
    }

    @Test
    fun syncCatalogSkipsCorruptJsonSafely() = runTest(testDispatcher) {
        val dao = InMemoryFoodDao()
        dao.insertNutrients(listOf(NutrientEntity("biotin_ug", "Old Biotin", "µg", "Vitamins", 1, true)))

        var errorMessages = mutableListOf<String>()
        val corruptResult = syncNutrientsCatalog(dao, "{ not valid json") { msg, _ ->
            errorMessages.add(msg)
        }
        assertFalse(corruptResult)
        assertEquals("Old Biotin", dao.nutrientsMap.getValue("biotin_ug").name)

        val invalidOrderJson = """
            {"order":[
              {"key":"a","name":"A","unit":"mg","group":"Vitamins","hasData":false},
              {"key":"b","name":"B","unit":"mg","group":"Vitamins","hasData":true}
            ]}
        """.trimIndent()
        val badOrderResult = syncNutrientsCatalog(dao, invalidOrderJson) { msg, _ ->
            errorMessages.add(msg)
        }
        assertFalse(badOrderResult)
        assertEquals(2, errorMessages.size)
        assertEquals("Old Biotin", dao.nutrientsMap.getValue("biotin_ug").name)
    }

    @Test
    fun customFoodNoteExposedOnlyWhenNonBlank() = runTest(testDispatcher) {
        val suppId = "CUSTOM:vit-b-note"
        val blankId = "CUSTOM:blank-note"
        val usdaId = "USDA:12345"
        val foodsRepo = FakeFoodsRepo(
            foods = MutableStateFlow(
                mapOf(
                    suppId to FoodEntity(suppId, "Vit B Complex", "Supplements", "CUSTOM"),
                    blankId to FoodEntity(blankId, "Plain Omega", "Supplements", "CUSTOM"),
                    usdaId to FoodEntity(usdaId, "Rolled Oats", "Grains", "USDA_SR_LEGACY")
                )
            ),
            portions = MutableStateFlow(emptyList())
        )
        val customRepo = FakeCustomRepo(
            listOf(
                CustomFoodEntity(suppId, "Vit B Complex", "Supplements", "  B12: cyanocobalamin; choline: bitartrate  ", isSupplement = true, createdAt = 1L, updatedAt = 1L),
                CustomFoodEntity(blankId, "Plain Omega", "Supplements", "   \n  ", isSupplement = true, createdAt = 1L, updatedAt = 1L),
                CustomFoodEntity(usdaId, "Rolled Oats", "Grains", "Should not show", isSupplement = false, createdAt = 1L, updatedAt = 1L)
            )
        )

        val suppVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to suppId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val j1 = backgroundScope.launch { suppVm.uiState.collect {} }
        assertEquals("B12: cyanocobalamin; choline: bitartrate", suppVm.uiState.value.note)
        j1.cancel()

        val blankVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to blankId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val j2 = backgroundScope.launch { blankVm.uiState.collect {} }
        assertNull(blankVm.uiState.value.note)
        j2.cancel()

        val usdaVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to usdaId)),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = customRepo
        )
        val j3 = backgroundScope.launch { usdaVm.uiState.collect {} }
        assertNull(usdaVm.uiState.value.note)
        j3.cancel()
    }
}
