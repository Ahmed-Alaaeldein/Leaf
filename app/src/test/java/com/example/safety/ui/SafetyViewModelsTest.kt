package com.example.safety.ui

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.customfoods.domain.PORTION_LABEL_ONE_SERVING
import com.example.customfoods.domain.SaveCustomFoodResult
import com.example.customfoods.domain.ServingBasis
import com.example.customfoods.ui.CustomFoodFormViewModel
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.ui.DayReportViewModel
import com.example.diary.ui.DiaryViewModel
import com.example.energy.data.NoOpTrackerEnergyRepository
import com.example.foods.data.FoodDao
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.foods.ui.FoodDetailViewModel
import com.example.safety.data.SafetyNotesRepository
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyAdviceItem
import com.example.safety.domain.SafetyEvidence
import com.example.safety.domain.SafetyIngredientEntry
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesEngine
import com.example.safety.domain.SafetyNutrientEntry
import com.example.safety.domain.SafetyOrgan
import com.example.safety.domain.SafetySource
import com.example.safety.domain.SafetyTier
import com.example.settings.data.AppSettings
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.DistanceUnit
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.data.MuscleMapLook
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.Sex
import com.example.settings.ui.SettingsViewModel
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroReference
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SafetyViewModelsTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedInstant = Instant.parse("2026-06-15T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    private lateinit var application: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        application = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleSafetyDocument(): SafetyNotesDocument {
        return SafetyNotesDocument(
            schemaVersion = 1,
            status = "TEST",
            disclaimer = "General disclaimer",
            watchSigns = "Watch signs for liver injury",
            watchSignsSources = listOf(SafetySource("LiverTox Ashwagandha", "https://livertox.nih.gov/ashwagandha")),
            adviceCodes = mapOf(
                SafetyAdviceCode.LOWER_DOSE to "Reduce the amount",
                SafetyAdviceCode.WITH_FOOD to "Take with a meal",
                SafetyAdviceCode.STOP_IF_SYMPTOMS to "Stop if symptoms occur",
                SafetyAdviceCode.ASK_CLINICIAN to "Check with a clinician"
            ),
            nutrients = listOf(
                SafetyNutrientEntry(
                    id = "vitamin_c",
                    catalogKey = "vitamin_c_mg",
                    name = "Vitamin C",
                    organs = listOf(SafetyOrgan.KIDNEY, SafetyOrgan.DIGESTIVE),
                    evidence = SafetyEvidence.ESTABLISHED_LIMIT,
                    ul = null,
                    summary = "Vitamin C high dose note",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.LOWER_DOSE, "Keep under 2000 mg")),
                    conditionNote = "Kidney stones note",
                    sources = listOf(SafetySource("NIH Vitamin C", "https://ods.od.nih.gov/c")),
                    note = null
                ),
                SafetyNutrientEntry(
                    id = "vitamin_a_retinol",
                    catalogKey = "retinol_ug",
                    name = "Vitamin A (preformed retinol)",
                    organs = listOf(SafetyOrgan.LIVER),
                    evidence = SafetyEvidence.ESTABLISHED_LIMIT,
                    ul = null,
                    summary = "Retinol liver limit",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.LOWER_DOSE, "Keep under 3000 mcg")),
                    conditionNote = "Liver condition note",
                    sources = emptyList(),
                    note = null
                ),
                SafetyNutrientEntry(
                    id = "potassium",
                    catalogKey = "potassium_mg",
                    name = "Potassium",
                    organs = listOf(SafetyOrgan.KIDNEY, SafetyOrgan.HEART),
                    evidence = SafetyEvidence.ODS_STATEMENT,
                    ul = null,
                    summary = "Potassium balance note",
                    advice = emptyList(),
                    conditionNote = "Kidney disease: consult clinician",
                    sources = emptyList(),
                    note = null
                )
            ),
            ingredients = listOf(
                SafetyIngredientEntry(
                    id = "ashwagandha",
                    name = "Ashwagandha",
                    aliases = listOf("withania somnifera", "ksm-66", "sensoril"),
                    organs = listOf(SafetyOrgan.LIVER),
                    evidence = SafetyEvidence.LIVERTOX_B,
                    ul = null,
                    summary = "Ashwagandha liver injury cases",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.STOP_IF_SYMPTOMS, "Stop if jaundice")),
                    conditionNote = "Liver disease: avoid",
                    sources = listOf(SafetySource("LiverTox Ashwagandha", "https://livertox.nih.gov/ashwagandha")),
                    note = null
                ),
                SafetyIngredientEntry(
                    id = "green_tea_extract",
                    name = "Green tea extract",
                    aliases = listOf("egcg", "camellia sinensis extract"),
                    organs = listOf(SafetyOrgan.LIVER),
                    evidence = SafetyEvidence.LIVERTOX_A,
                    ul = null,
                    summary = "Green tea catechins liver note",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.STOP_IF_SYMPTOMS, "Stop if fatigue")),
                    conditionNote = "Liver disease: avoid",
                    sources = listOf(SafetySource("LiverTox Green Tea", "https://livertox.nih.gov/greentea")),
                    note = null
                ),
                SafetyIngredientEntry(
                    id = "creatine",
                    name = "Creatine",
                    aliases = listOf("creatine monohydrate"),
                    organs = listOf(SafetyOrgan.KIDNEY, SafetyOrgan.LIVER),
                    evidence = SafetyEvidence.REASSURANCE,
                    ul = null,
                    summary = "Creatine is safe in healthy adults",
                    advice = emptyList(),
                    conditionNote = "Kidney disease: ask clinician",
                    sources = emptyList(),
                    note = null
                )
            )
        )
    }

    private fun sampleReferenceData(): ReferenceValuesData {
        val nutrients = linkedMapOf(
            "vitamin_c_mg" to ReferenceNutrient(
                key = "vitamin_c_mg",
                type = "RDA",
                maleValues = emptyMap(),
                femaleValues = emptyMap(),
                maleUl = mapOf("19-30" to 2000.0),
                femaleUl = mapOf("19-30" to 2000.0),
                ulName = "UL",
                ulScope = null,
                note = ""
            ),
            "retinol_ug" to ReferenceNutrient(
                key = "retinol_ug",
                type = "RDA",
                maleValues = emptyMap(),
                femaleValues = emptyMap(),
                maleUl = mapOf("19-30" to 3000.0),
                femaleUl = mapOf("19-30" to 3000.0),
                ulName = "UL",
                ulScope = "preformed_vitamin_A",
                note = ""
            ),
            "vitamin_a_ug" to ReferenceNutrient(
                key = "vitamin_a_ug",
                type = "RDA",
                maleValues = emptyMap(),
                femaleValues = emptyMap(),
                maleUl = null,
                femaleUl = null,
                ulName = null,
                ulScope = null,
                note = ""
            ),
            "potassium_mg" to ReferenceNutrient(
                key = "potassium_mg",
                type = "AI",
                maleValues = emptyMap(),
                femaleValues = emptyMap(),
                maleUl = null,
                femaleUl = null,
                ulName = null,
                ulScope = null,
                note = ""
            )
        )
        return ReferenceValuesData(
            version = 1,
            source = "test",
            bands = listOf("19-30"),
            nutrients = nutrients,
            macro = MacroReference(emptyMap(), emptyMap(), emptyMap(), ""),
            aminoAcidRdaMgPerKg = emptyMap(),
            aminoAcidPairsMgPerKg = emptyMap(),
            noReferenceValue = emptySet()
        )
    }

    private class FakeSafetyNotesRepo(private val doc: SafetyNotesDocument) : SafetyNotesRepository {
        override fun getSafetyNotes(languageTag: String): SafetyNotesDocument = doc
        override fun getSafetyNotesForCurrentLocale(): SafetyNotesDocument = doc
        override fun isSafetyNotesAvailable(): Boolean = true
    }

    private class FakeReferenceValuesRepo(private val data: ReferenceValuesData) : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = data
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = emptyList()
        override fun isReferenceDataAvailable(): Boolean = true
    }

    private class FakeNutrientTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
        override fun updateMacroSettings(settings: MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    private class FakeAppSettings(
        initialConditionMode: Boolean = false,
        profile: ProfileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30)
    ) : AppSettings {
        val conditionModeFlow = MutableStateFlow(initialConditionMode)
        override val safetyConditionMode: StateFlow<Boolean> = conditionModeFlow
        override fun setSafetyConditionMode(enabled: Boolean) { conditionModeFlow.value = enabled }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(profile)
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(2000.0)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class FakeCustomFoodsRepo : CustomFoodsRepository {
        val savedTags = mutableMapOf<String, Set<String>>()
        val foods = mutableMapOf<String, CustomFoodEntity>()
        var lastSavedId: String? = null

        override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> = flowOf(foods.values.toList())
        override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
        override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> = flowOf(foods[id])
        override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? = foods[id]
        override suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity> =
            foods.filterKeys { it in ids }
        override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> = flowOf(emptyList())
        override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> = emptyList()
        override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> = flowOf(emptyList())
        override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> =
            ids.filter { foods[it]?.isSupplement == true }.toSet()

        override suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String> =
            savedTags[foodId]?.toList() ?: emptyList()

        override suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> =
            savedTags.filterKeys { it in foodIds }

        override suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: Collection<String>) {
            savedTags[foodId] = tagIds.toSet()
        }

        override suspend fun deleteSafetyTagsForFood(foodId: String) {
            savedTags.remove(foodId)
        }

        override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String {
            val id = existingId ?: "CUSTOM:test_id"
            lastSavedId = id
            foods[id] = CustomFoodEntity(
                id = id,
                name = draft.name,
                category = draft.category,
                isSupplement = draft.isSupplement,
                supplementForm = draft.supplementForm,
                createdAt = 1000L,
                updatedAt = 1000L
            )
            return id
        }

        override suspend fun deleteCustomFood(id: String) {
            foods.remove(id)
            savedTags.remove(id)
        }
    }

    private class SpyingFoodsRepo(
        private val foods: Map<String, FoodEntity>,
        private val nutrients: Map<String, List<FoodNutrientDetail>> = emptyMap(),
        private val portions: Map<String, List<FoodPortionEntity>> = emptyMap(),
        private val customRepo: FakeCustomFoodsRepo? = null
    ) : FoodsRepository {
        var getNutrientsForFoodIdsCalled = false
        var getNutrientsForFoodIdsByKeysCalled = false
        var getSafetyTagsForFoodIdsCalled = false

        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foods[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(portions[foodId] ?: emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(nutrients[foodId] ?: emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = foods.filterKeys { it in foodIds }

        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> {
            getNutrientsForFoodIdsCalled = true
            return emptyList()
        }

        override suspend fun getNutrientsForFoodIdsByKeys(
            foodIds: List<String>,
            nutrientKeys: Set<String>
        ): List<FoodNutrientAmount> {
            getNutrientsForFoodIdsByKeysCalled = true
            val list = mutableListOf<FoodNutrientAmount>()
            foodIds.forEach { fid ->
                nutrients[fid]?.filter { it.nutrientKey in nutrientKeys }?.forEach { det ->
                    det.amountPer100g?.let { amt ->
                        list.add(FoodNutrientAmount(fid, det.nutrientKey, amt))
                    }
                }
            }
            return list
        }

        override fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>> =
            flowOf(customRepo?.savedTags?.get(foodId)?.toList() ?: emptyList())

        override suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> {
            getSafetyTagsForFoodIdsCalled = true
            return customRepo?.savedTags?.filterKeys { it in foodIds } ?: emptyMap()
        }

        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> =
            customRepo?.getSupplementFoodIds(ids) ?: emptySet()

        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeFoodDao : FoodDao {
        override suspend fun getFoodCount(): Int = 0
        override fun getAllFoods(): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoodsFts(ftsQuery: String, prefixQuery: String): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun searchFoodsFtsBySource(ftsQuery: String, prefixQuery: String, source: String): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(foodId: String): Flow<FoodEntity?> = flowOf(null)
        override suspend fun getFoodsByIds(foodIds: List<String>): List<FoodEntity> = emptyList()
        override fun getPortionsForFood(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrientsForFood(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): List<com.example.foods.data.FoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getNutrientsForFoodIdsByKeys(foodIds: List<String>, nutrientKeys: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getPortionsForFoodIds(foodIds: List<String>): List<FoodPortionEntity> = emptyList()
        override suspend fun getTopUsdaSuggestionRows(nutrientKey: String, eligibleCategories: List<String>, limit: Int) = emptyList<com.example.foods.data.UsdaNutrientSuggestionRow>()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun getAllCatalogNutrients(): List<NutrientEntity> = listOf(
            NutrientEntity("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 1, true),
            NutrientEntity("retinol_ug", "Retinol", "mcg", "Vitamins", 2, true),
            NutrientEntity("vitamin_a_ug", "Vitamin A", "mcg RAE", "Vitamins", 3, true),
            NutrientEntity("potassium_mg", "Potassium", "mg", "Minerals", 4, true)
        )
        override suspend fun deleteAllFoods() {}
        override suspend fun deleteAllFoodsFts() {}
        override suspend fun deleteAllNutrients() {}
        override suspend fun deleteAllFoodNutrients() {}
        override suspend fun deleteAllFoodPortions() {}
        override suspend fun deleteAllDataMeta() {}
        override suspend fun getDataMeta(key: String): String? = null
        override suspend fun insertDataMeta(meta: com.example.foods.data.DataMetaEntity) {}
        override suspend fun insertFoods(foods: List<FoodEntity>) {}
        override suspend fun insertFoodsFts(fts: List<com.example.foods.data.FoodFtsEntity>) {}
        override suspend fun insertNutrients(nutrients: List<NutrientEntity>) {}
        override suspend fun insertFoodNutrients(foodNutrients: List<com.example.foods.data.FoodNutrientEntity>) {}
        override suspend fun insertPortions(portions: List<FoodPortionEntity>) {}
    }

    private class FakeDiaryRepo(private val entriesList: List<DiaryEntryEntity>) : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(entriesList)
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(entriesList.firstOrNull { it.id == id })
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = entry.id
        override suspend fun updateEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntryById(id: Long) {}
        override suspend fun countEntriesForFood(foodId: String): Int = 0
        override suspend fun getEntriesForDateSync(epochDay: Long): List<DiaryEntryEntity> = entriesList
        override suspend fun getEntriesForDateAndMealSync(epochDay: Long, meal: String): List<DiaryEntryEntity> = entriesList
        override suspend fun copyEntries(entries: List<DiaryEntryEntity>): List<Long> = emptyList()
        override suspend fun deleteEntriesByIds(ids: List<Long>) {}
    }

    // --- 1. CustomFoodFormViewModel tests ---

    @Test
    fun `CustomFoodFormViewModel loads available ingredients, filters by alias, never auto-selects, and persists on save`() = runTest {
        val doc = sampleSafetyDocument()
        val customRepo = FakeCustomFoodsRepo()
        val foodsRepo = SpyingFoodsRepo(emptyMap())
        val safetyRepo = FakeSafetyNotesRepo(doc)
        val vm = CustomFoodFormViewModel(
            savedStateHandle = SavedStateHandle(),
            customFoodsRepository = customRepo,
            foodsRepository = foodsRepo,
            foodDao = FakeFoodDao(),
            application = application,
            safetyNotesRepository = safetyRepo
        )

        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.availableSafetyIngredients.size)
        assertTrue(vm.uiState.value.selectedSafetyTagIds.isEmpty())

        // Search by alias "ksm-66" finds Ashwagandha
        vm.onSafetyIngredientSearchQueryChange("ksm-66")
        assertEquals(1, vm.uiState.value.filteredSafetyIngredients.size)
        assertEquals("ashwagandha", vm.uiState.value.filteredSafetyIngredients[0].id)

        // NEVER auto-select: even if user types name "Ashwagandha Extract KSM-66", selectedSafetyTagIds stays empty
        vm.onNameChange("Ashwagandha Extract KSM-66")
        assertTrue(vm.uiState.value.selectedSafetyTagIds.isEmpty())

        // Explicit toggle selects it
        vm.onToggleSafetyIngredient("ashwagandha")
        assertEquals(setOf("ashwagandha"), vm.uiState.value.selectedSafetyTagIds)

        // Toggling again unselects
        vm.onToggleSafetyIngredient("ashwagandha")
        assertTrue(vm.uiState.value.selectedSafetyTagIds.isEmpty())

        // Select ashwagandha and save as supplement
        vm.onToggleSafetyIngredient("ashwagandha")
        vm.onIsSupplementChanged(true)
        vm.onServingBasisChange(ServingBasis.PER_SERVING)
        vm.onServingGramsChange("1")
        vm.onEnergyChange("0")
        vm.onSave()
        advanceUntilIdle()

        val savedId = customRepo.lastSavedId
        assertNotNull(savedId)
        assertEquals(setOf("ashwagandha"), customRepo.savedTags[savedId])

        // If supplement is switched OFF, saving clears persisted tags
        vm.onIsSupplementChanged(false)
        vm.onSave()
        advanceUntilIdle()
        assertTrue(customRepo.savedTags[savedId]?.isEmpty() == true)
    }

    @Test
    fun `CustomFoodFormViewModel in edit mode loads existing safety tags`() = runTest {
        val doc = sampleSafetyDocument()
        val customRepo = FakeCustomFoodsRepo()
        val foodId = "CUSTOM:existing_supp"
        customRepo.foods[foodId] = CustomFoodEntity(
            id = foodId,
            name = "Test Supp",
            category = "Supplements",
            isSupplement = true,
            createdAt = 1000L,
            updatedAt = 1000L
        )
        customRepo.savedTags[foodId] = setOf("green_tea_extract")

        val vm = CustomFoodFormViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to foodId)),
            customFoodsRepository = customRepo,
            foodsRepository = SpyingFoodsRepo(emptyMap()),
            foodDao = FakeFoodDao(),
            application = application,
            safetyNotesRepository = FakeSafetyNotesRepo(doc)
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isSupplement)
        assertEquals(setOf("green_tea_extract"), vm.uiState.value.selectedSafetyTagIds)
    }

    // --- 2. SettingsViewModel tests ---

    @Test
    fun `SettingsViewModel observes and updates safetyConditionMode`() = runTest {
        val settings = FakeAppSettings(initialConditionMode = false)
        val vm = SettingsViewModel(appSettings = settings)

        assertFalse(vm.safetyConditionMode.value)

        vm.setSafetyConditionMode(true)
        assertTrue(settings.conditionModeFlow.value)
        assertTrue(vm.safetyConditionMode.value)

        vm.setSafetyConditionMode(false)
        assertFalse(settings.conditionModeFlow.value)
        assertFalse(vm.safetyConditionMode.value)
    }

    // --- 3. FoodDetailViewModel tests ---

    @Test
    fun `FoodDetailViewModel scales tiers dynamically and respects conditionMode and liver signs`() = testScope.runTest {
        val doc = sampleSafetyDocument()
        val refData = sampleReferenceData()
        val settings = FakeAppSettings(initialConditionMode = false)

        val food = FoodEntity(id = "supp_c", description = "High C Powder", category = "Supplements", source = "CUSTOM")
        val nutrients = listOf(
            FoodNutrientDetail("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 1, 1000.0) // 1000 mg per 100g. 100g = 1000 mg (50% UL=2000)
        )
        val portions = listOf(FoodPortionEntity(1, "supp_c", "scoop", 100.0, 1))

        val customRepo = FakeCustomFoodsRepo()
        customRepo.foods["supp_c"] = CustomFoodEntity("supp_c", "High C Powder", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.savedTags["supp_c"] = setOf("ashwagandha")

        val foodsRepo = SpyingFoodsRepo(
            foods = mapOf("supp_c" to food),
            nutrients = mapOf("supp_c" to nutrients),
            portions = mapOf("supp_c" to portions),
            customRepo = customRepo
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to "supp_c")),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(emptyList()),
            customFoodsRepository = customRepo,
            appSettings = settings,
            referenceValuesRepository = FakeReferenceValuesRepo(refData),
            safetyNotesRepository = FakeSafetyNotesRepo(doc)
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // At 100g = 1000 mg (50% of 2000 UL) -> CAUTION for Vitamin C, plus Ashwagandha tagged -> showWatchSigns = true
        var state = vm.uiState.value
        val eval1 = state.safetyEvaluation
        assertNotNull(eval1)
        assertEquals(1, eval1!!.triggeredNutrients.size)
        assertEquals(SafetyTier.CAUTION, eval1.triggeredNutrients[0].effectiveTier)
        assertEquals("vitamin_c", eval1.triggeredNutrients[0].entry.id)
        assertEquals(1, eval1.triggeredIngredients.size)
        assertEquals("ashwagandha", eval1.triggeredIngredients[0].entry.id)
        assertTrue(eval1.showWatchSigns)

        // Scale serving amount to 200g = 2000 mg (100% of UL) -> HIGH
        vm.onAmountChanged("200")
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(SafetyTier.HIGH, state.safetyEvaluation?.triggeredNutrients?.firstOrNull()?.effectiveTier)

        // Scale serving amount down to 20g = 200 mg (10% of UL) -> No nutrient trigger (< 50%)
        vm.onAmountChanged("20")
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.safetyEvaluation?.triggeredNutrients?.isEmpty() == true)
        // Tagged ingredient is still evaluated
        assertEquals(1, state.safetyEvaluation?.triggeredIngredients?.size)

        // Turn ON conditionMode: set amount back to 100g (50%). In conditionMode, CAUTION is elevated to HIGH and conditionNote is populated
        settings.setSafetyConditionMode(true)
        vm.onAmountChanged("100")
        advanceUntilIdle()
        state = vm.uiState.value
        val cNote = state.safetyEvaluation?.triggeredNutrients?.firstOrNull()
        assertEquals(SafetyTier.HIGH, cNote?.effectiveTier)
        assertEquals("Kidney stones note", cNote?.activeConditionNote)

        job.cancel()
    }

    @Test
    fun `FoodDetailViewModel distinguishes retinol from total vitamin A`() = testScope.runTest {
        val doc = sampleSafetyDocument()
        val refData = sampleReferenceData()
        val settings = FakeAppSettings(initialConditionMode = false)

        val food = FoodEntity(id = "carrot", description = "Carrots", category = "Vegetables", source = "CUSTOM")
        val nutrients = listOf(
            FoodNutrientDetail("vitamin_a_ug", "Vitamin A", "mcg RAE", "Vitamins", 1, 3000.0) // carotenoids, not retinol
        )
        val foodsRepo = SpyingFoodsRepo(
            foods = mapOf("carrot" to food),
            nutrients = mapOf("carrot" to nutrients)
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to "carrot")),
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(emptyList()),
            appSettings = settings,
            referenceValuesRepository = FakeReferenceValuesRepo(refData),
            safetyNotesRepository = FakeSafetyNotesRepo(doc)
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Retinol limit (3000 mcg) does NOT trigger for vitamin_a_ug carotenoids
        val state = vm.uiState.value
        assertTrue(state.safetyEvaluation?.triggeredNutrients?.isEmpty() == true)
        job.cancel()
    }

    // --- 4. DiaryViewModel tests ---

    @Test
    fun `DiaryViewModel only calls getNutrientsForFoodIdsByKeys and evaluates chips accurately`() = testScope.runTest {
        val doc = sampleSafetyDocument()
        val refData = sampleReferenceData()
        val settings = FakeAppSettings(initialConditionMode = false)

        val foodHighC = FoodEntity("f_c", "High C", "Supplements", "CUSTOM")
        val foodGreenTea = FoodEntity("f_gt", "Green Tea Pill", "Supplements", "CUSTOM")
        val foodCreatine = FoodEntity("f_cr", "Creatine Powder", "Supplements", "CUSTOM")

        val nutrientsC = listOf(FoodNutrientDetail("vitamin_c_mg", "C", "mg", "Vitamins", 1, 2000.0)) // 2000 mg per 100g
        val customRepo = FakeCustomFoodsRepo()
        customRepo.foods["f_c"] = CustomFoodEntity("f_c", "High C", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.foods["f_gt"] = CustomFoodEntity("f_gt", "Green Tea Pill", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.foods["f_cr"] = CustomFoodEntity("f_cr", "Creatine Powder", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.savedTags["f_gt"] = setOf("green_tea_extract")
        customRepo.savedTags["f_cr"] = setOf("creatine")

        val foodsRepo = SpyingFoodsRepo(
            foods = mapOf("f_c" to foodHighC, "f_gt" to foodGreenTea, "f_cr" to foodCreatine),
            nutrients = mapOf("f_c" to nutrientsC),
            customRepo = customRepo
        )

        val epochDay = LocalDate.of(2026, 6, 15).toEpochDay()
        val entries = listOf(
            DiaryEntryEntity(id = 101L, date = epochDay, meal = "BREAKFAST", foodId = "f_c", foodName = "High C", grams = 100.0, servingLabel = "scoop", servingAmount = 1.0),
            DiaryEntryEntity(id = 102L, date = epochDay, meal = "LUNCH", foodId = "f_gt", foodName = "Green Tea", grams = 1.0, servingLabel = "cap", servingAmount = 1.0),
            DiaryEntryEntity(id = 103L, date = epochDay, meal = "DINNER", foodId = "f_cr", foodName = "Creatine", grams = 5.0, servingLabel = "g", servingAmount = 5.0)
        )
        val diaryRepo = FakeDiaryRepo(entries)

        val vm = DiaryViewModel(
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = FakeReferenceValuesRepo(refData),
            nutrientTargetsRepository = FakeNutrientTargetsRepo(),
            clock = fixedClock,
            trackerEnergyRepository = NoOpTrackerEnergyRepository,
            safetyNotesRepository = FakeSafetyNotesRepo(doc)
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Assert NEVER called getNutrientsForFoodIds, but DID call getNutrientsForFoodIdsByKeys and getSafetyTagsForFoodIds
        assertFalse("DiaryViewModel must NEVER call getNutrientsForFoodIds", foodsRepo.getNutrientsForFoodIdsCalled)
        assertTrue("DiaryViewModel must call getNutrientsForFoodIdsByKeys", foodsRepo.getNutrientsForFoodIdsByKeysCalled)
        assertTrue("DiaryViewModel must call getSafetyTagsForFoodIds", foodsRepo.getSafetyTagsForFoodIdsCalled)

        val chips = vm.uiState.value.entrySafetyChips
        // Entry 101 (2000 mg C = 100% UL) -> HIGH chip
        assertEquals(SafetyTier.HIGH, chips[101L]?.tier)

        // Entry 102 (Green tea extract = LIVERTOX_A) -> CAUTION chip (risk ingredient without condition mode)
        assertEquals(SafetyTier.CAUTION, chips[102L]?.tier)

        // Entry 103 (Creatine = REASSURANCE) -> NO chip when conditionMode is OFF
        assertNull(chips[103L])

        // When conditionMode is turned ON, Creatine has a conditionNote so it gets an INFO chip
        settings.setSafetyConditionMode(true)
        advanceUntilIdle()
        val chipsConditionOn = vm.uiState.value.entrySafetyChips
        assertEquals(SafetyTier.INFO, chipsConditionOn[103L]?.tier)

        job.cancel()
    }

    // --- 5. DayReportViewModel tests ---

    @Test
    fun `DayReportViewModel evaluates day safety and exposes evaluation and food names`() = testScope.runTest {
        val doc = sampleSafetyDocument()
        val refData = sampleReferenceData()
        val settings = FakeAppSettings(initialConditionMode = false)

        val epochDay = LocalDate.of(2026, 6, 15).toEpochDay()
        val food = FoodEntity("f_ash", "Ashwagandha KSM", "Supplements", "CUSTOM")
        val customRepo = FakeCustomFoodsRepo()
        customRepo.foods["f_ash"] = CustomFoodEntity("f_ash", "Ashwagandha KSM", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.savedTags["f_ash"] = setOf("ashwagandha")

        val foodsRepo = SpyingFoodsRepo(
            foods = mapOf("f_ash" to food),
            customRepo = customRepo
        )

        val entries = listOf(
            DiaryEntryEntity(id = 201L, date = epochDay, meal = "BREAKFAST", foodId = "f_ash", foodName = "Ashwagandha KSM", grams = 1.0, servingLabel = "cap", servingAmount = 1.0)
        )
        val diaryRepo = FakeDiaryRepo(entries)

        val vm = DayReportViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay.toString())),
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = FakeReferenceValuesRepo(refData),
            nutrientTargetsRepository = FakeNutrientTargetsRepo(),
            trackerEnergyRepository = NoOpTrackerEnergyRepository,
            safetyNotesRepository = FakeSafetyNotesRepo(doc)
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val ui = vm.uiState.value
        val eval = ui.safetyEvaluation
        assertNotNull(eval)
        assertEquals(1, eval!!.triggeredIngredients.size)
        assertEquals("ashwagandha", eval.triggeredIngredients[0].entry.id)
        assertTrue(eval.showWatchSigns)
        assertEquals("Ashwagandha KSM", ui.safetyFoodNamesById["f_ash"])
        assertEquals("Reduce the amount", ui.safetyAdviceCodes[SafetyAdviceCode.LOWER_DOSE])

        job.cancel()
    }
}
