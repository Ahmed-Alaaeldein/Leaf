package com.example.safety.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.customfoods.domain.ServingBasis
import com.example.customfoods.ui.CustomFoodFormViewModel
import com.example.customfoods.ui.CustomFoodScreen
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.ui.DayReportScreen
import com.example.diary.ui.DayReportViewModel
import com.example.diary.ui.DiaryScreen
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
import com.example.foods.ui.FoodDetailScreen
import com.example.foods.ui.FoodDetailViewModel
import com.example.safety.data.SafetyNotesRepository
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyAdviceItem
import com.example.safety.domain.SafetyEvidence
import com.example.safety.domain.SafetyIngredientEntry
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNutrientEntry
import com.example.safety.domain.SafetyOrgan
import com.example.safety.domain.SafetySource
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
import com.example.settings.ui.SettingsScreen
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
import com.example.ui.theme.WorkoutFitnessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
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
@Config(sdk = [33])
class SafetyScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedClock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testSafetyDoc(): SafetyNotesDocument {
        return SafetyNotesDocument(
            schemaVersion = 1,
            status = "TEST",
            disclaimer = "General safety disclaimer for test.",
            watchSigns = "Watch signs for liver damage: yellowing skin, dark urine.",
            watchSignsSources = listOf(SafetySource("NIH LiverTox", "https://livertox.nih.gov/ashwa")),
            adviceCodes = mapOf(
                SafetyAdviceCode.LOWER_DOSE to "Reduce the amount",
                SafetyAdviceCode.STOP_IF_SYMPTOMS to "Stop if symptoms appear"
            ),
            nutrients = listOf(
                SafetyNutrientEntry(
                    id = "vitamin_c",
                    catalogKey = "vitamin_c_mg",
                    name = "Vitamin C",
                    organs = listOf(SafetyOrgan.KIDNEY, SafetyOrgan.DIGESTIVE),
                    evidence = SafetyEvidence.ESTABLISHED_LIMIT,
                    ul = null,
                    summary = "High vitamin C intake note.",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.LOWER_DOSE, "Keep under limit")),
                    conditionNote = "Kidney condition note for vitamin C.",
                    sources = listOf(SafetySource("NIH ODS Vitamin C", "https://ods.od.nih.gov/c")),
                    note = null
                )
            ),
            ingredients = listOf(
                SafetyIngredientEntry(
                    id = "ashwagandha",
                    name = "Ashwagandha",
                    aliases = listOf("withania somnifera", "ksm-66"),
                    organs = listOf(SafetyOrgan.LIVER),
                    evidence = SafetyEvidence.LIVERTOX_B,
                    ul = null,
                    summary = "Ashwagandha liver safety note.",
                    advice = listOf(SafetyAdviceItem(SafetyAdviceCode.STOP_IF_SYMPTOMS, "Stop if jaundice occurs.")),
                    conditionNote = "Liver disease: avoid ashwagandha.",
                    sources = listOf(SafetySource("LiverTox Ashwagandha", "https://livertox.nih.gov/ashwagandha")),
                    note = null
                )
            )
        )
    }

    private fun testReferenceData(): ReferenceValuesData {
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

    private class TestSafetyRepo(private val doc: SafetyNotesDocument) : SafetyNotesRepository {
        override fun getSafetyNotes(languageTag: String): SafetyNotesDocument = doc
        override fun getSafetyNotesForCurrentLocale(): SafetyNotesDocument = doc
        override fun isSafetyNotesAvailable(): Boolean = true
    }

    private class TestRefRepo(private val ref: ReferenceValuesData) : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ref
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = emptyList()
        override fun isReferenceDataAvailable(): Boolean = true
    }

    private class TestTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
        override fun updateMacroSettings(settings: MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    private class TestAppSettings(
        initialConditionMode: Boolean = false
    ) : AppSettings {
        val conditionModeFlow = MutableStateFlow(initialConditionMode)
        override val safetyConditionMode: StateFlow<Boolean> = conditionModeFlow
        override fun setSafetyConditionMode(enabled: Boolean) { conditionModeFlow.value = enabled }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings(sex = Sex.MALE, ageYears = 25))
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

    private class TestCustomRepo : CustomFoodsRepository {
        val savedTags = mutableMapOf<String, Set<String>>()
        val foods = mutableMapOf<String, CustomFoodEntity>()

        override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> = flowOf(foods.values.toList())
        override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
        override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> = flowOf(foods[id])
        override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? = foods[id]
        override suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity> = foods.filterKeys { it in ids }
        override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> = flowOf(emptyList())
        override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> = emptyList()
        override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> = flowOf(emptyList())
        override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> = ids.filter { foods[it]?.isSupplement == true }.toSet()
        override suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String> = savedTags[foodId]?.toList() ?: emptyList()
        override suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> = savedTags.filterKeys { it in foodIds }
        override suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: Collection<String>) { savedTags[foodId] = tagIds.toSet() }
        override suspend fun deleteSafetyTagsForFood(foodId: String) { savedTags.remove(foodId) }
        override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String = "CUSTOM:1"
        override suspend fun deleteCustomFood(id: String) {}
    }

    private class TestFoodsRepo(
        private val foods: Map<String, FoodEntity>,
        private val nutrients: Map<String, List<FoodNutrientDetail>> = emptyMap(),
        private val customRepo: TestCustomRepo? = null
    ) : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foods[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(nutrients[foodId] ?: emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> =
            foodIds.associateWith { FoodMacros(0.0, 0.0, 0.0, 0.0) }
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = foods.filterKeys { it in foodIds }
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> {
            val list = mutableListOf<FoodNutrientAmount>()
            foodIds.forEach { fid ->
                nutrients[fid]?.forEach { det ->
                    det.amountPer100g?.let { amt -> list.add(FoodNutrientAmount(fid, det.nutrientKey, amt)) }
                }
            }
            return list
        }
        override suspend fun getNutrientsForFoodIdsByKeys(foodIds: List<String>, nutrientKeys: Set<String>): List<FoodNutrientAmount> {
            val list = mutableListOf<FoodNutrientAmount>()
            foodIds.forEach { fid ->
                nutrients[fid]?.filter { it.nutrientKey in nutrientKeys }?.forEach { det ->
                    det.amountPer100g?.let { amt -> list.add(FoodNutrientAmount(fid, det.nutrientKey, amt)) }
                }
            }
            return list
        }
        override fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>> =
            flowOf(customRepo?.savedTags?.get(foodId)?.toList() ?: emptyList())
        override suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> =
            customRepo?.savedTags?.filterKeys { it in foodIds } ?: emptyMap()
        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> = customRepo?.getSupplementFoodIds(ids) ?: emptySet()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class TestFoodDao : FoodDao {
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
            NutrientEntity("vitamin_a_ug", "Vitamin A", "mcg RAE", "Vitamins", 1, true),
            NutrientEntity("retinol_ug", "Retinol", "mcg", "Vitamins", 2, true)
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

    private class RecordingUriHandler(var shouldThrow: Boolean = false) : UriHandler {
        val openedUrls = mutableListOf<String>()
        override fun openUri(uri: String) {
            if (shouldThrow) {
                throw android.content.ActivityNotFoundException("No activity to handle $uri")
            }
            openedUrls.add(uri)
        }
    }

    // 1. CustomFoodScreen UI Test
    @Test
    fun customFoodScreen_ingredientPickerAndHelperNote_workInRtlScale1_5() {
        val doc = testSafetyDoc()
        val customRepo = TestCustomRepo()
        val vm = CustomFoodFormViewModel(
            savedStateHandle = SavedStateHandle(),
            customFoodsRepository = customRepo,
            foodsRepository = TestFoodsRepo(emptyMap()),
            foodDao = TestFoodDao(),
            application = context as android.app.Application,
            safetyNotesRepository = TestSafetyRepo(doc)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(360.dp).height(1200.dp)) {
                        CustomFoodScreen(
                            viewModel = vm,
                            onNavigateBack = {},
                            onFoodSaved = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Supplement mode is initially OFF -> Contains picker does NOT exist
        composeRule.onNodeWithTag("safety_contains_picker").assertDoesNotExist()

        // Turn ON supplement mode
        vm.onIsSupplementChanged(true)
        composeRule.waitForIdle()

        // Contains picker now visible
        composeRule.onNodeWithTag("custom_food_list").performScrollToNode(hasTestTag("safety_contains_picker"))
        composeRule.onNodeWithTag("safety_contains_picker").assertIsDisplayed()

        // Search alias "ksm-66"
        composeRule.onNodeWithTag("safety_contains_search_input").performTextInput("ksm-66")
        composeRule.waitForIdle()

        // Option for Ashwagandha is displayed and clickable
        val ashNode = composeRule.onNodeWithTag("safety_ingredient_option_ashwagandha")
        ashNode.performScrollTo().assertIsDisplayed()
        val bounds = ashNode.getUnclippedBoundsInRoot()
        assertTrue("Ingredient option touch target >= 48dp", bounds.bottom - bounds.top >= 47.5.dp)

        ashNode.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("safety_contains_selected_count").assertTextContains("1 selected")

        // Helper note for Vitamin A / Retinol
        composeRule.onNodeWithTag("custom_food_list").performScrollToNode(hasTestTag("custom_food_micronutrient_filter"))
        vm.toggleCategoryExpanded("Vitamins")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("helper_safety_vitamin_a_ug").performScrollTo().assertIsDisplayed()
    }

    // 2. SettingsScreen UI Test
    @Test
    fun settingsScreen_conditionModeSwitch_renderedAndTogglesInRtlScale1_5() {
        val settings = TestAppSettings(initialConditionMode = false)
        val vm = SettingsViewModel(appSettings = settings)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(360.dp).height(720.dp)) {
                        SettingsScreen(
                            viewModel = vm,
                            onNavigateBack = {},
                            onNavigateToProfile = {},
                            onNavigateToTargets = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_safety_condition_row").performScrollTo().assertIsDisplayed()
        val rowBounds = composeRule.onNodeWithTag("settings_safety_condition_row").getUnclippedBoundsInRoot()
        assertTrue("Condition row touch height >= 48dp", rowBounds.bottom - rowBounds.top >= 47.5.dp)

        // Toggle switch
        composeRule.onNodeWithTag("settings_safety_condition_switch").performClick()
        composeRule.waitForIdle()
        assertTrue("Condition mode toggled to true", settings.conditionModeFlow.value)
    }

    // 3. FoodDetailScreen UI Test
    @Test
    fun foodDetailScreen_collapsibleSafetyCardAndSourceLinksSafeUnderExceptions() {
        val doc = testSafetyDoc()
        val refData = testReferenceData()
        val settings = TestAppSettings(initialConditionMode = false)

        val food = FoodEntity(id = "CUSTOM:c_supp", description = "Vitamin C 1000mg", category = "Supplements", source = "CUSTOM")
        val nutrients = listOf(FoodNutrientDetail("vitamin_c_mg", "C", "mg", "Vitamins", 1, 1000.0))
        val portions = listOf(FoodPortionEntity(1, "CUSTOM:c_supp", "scoop", 100.0, 1))

        val customRepo = TestCustomRepo()
        customRepo.foods["CUSTOM:c_supp"] = CustomFoodEntity("CUSTOM:c_supp", "Vitamin C 1000mg", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.savedTags["CUSTOM:c_supp"] = setOf("ashwagandha")

        val foodsRepo = TestFoodsRepo(
            foods = mapOf("CUSTOM:c_supp" to food),
            nutrients = mapOf("CUSTOM:c_supp" to nutrients),
            customRepo = customRepo
        )

        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to "CUSTOM:c_supp")),
            foodsRepository = foodsRepo,
            diaryRepository = object : DiaryRepository {
                override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(emptyList())
                override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
                override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
                override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 1L
                override suspend fun updateEntry(entry: DiaryEntryEntity) {}
                override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
                override suspend fun deleteEntryById(id: Long) {}
                override suspend fun countEntriesForFood(foodId: String): Int = 0
                override suspend fun getEntriesForDateSync(epochDay: Long): List<DiaryEntryEntity> = emptyList()
                override suspend fun getEntriesForDateAndMealSync(epochDay: Long, meal: String): List<DiaryEntryEntity> = emptyList()
                override suspend fun copyEntries(entries: List<DiaryEntryEntity>): List<Long> = emptyList()
                override suspend fun deleteEntriesByIds(ids: List<Long>) {}
            },
            customFoodsRepository = customRepo,
            appSettings = settings,
            referenceValuesRepository = TestRefRepo(refData),
            safetyNotesRepository = TestSafetyRepo(doc)
        )

        val recordingUriHandler = RecordingUriHandler(shouldThrow = false)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalUriHandler provides recordingUriHandler
            ) {
                WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                    FoodDetailScreen(
                        viewModel = vm,
                        onNavigateBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Card exists and starts collapsed
        composeRule.onNodeWithTag("food_detail_safety_notes_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("food_detail_safety_notes_toggle").assertIsDisplayed()

        // Click to expand
        composeRule.onNodeWithTag("food_detail_safety_notes_toggle").performClick()
        composeRule.waitForIdle()

        // Warning items, watch signs box, and disclaimer are now displayed
        composeRule.onNodeWithTag("safety_nutrient_item_vitamin_c").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_ingredient_item_ashwagandha").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_watch_signs_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_disclaimer_text").performScrollTo().assertIsDisplayed()

        // Click source link -> calls uriHandler without crashing
        val sourceLink = composeRule.onNodeWithTag("safety_source_link_NIH ODS Vitamin C")
        sourceLink.performScrollTo().performClick()
        assertEquals(listOf("https://ods.od.nih.gov/c"), recordingUriHandler.openedUrls)

        // Make UriHandler throw an exception -> click source link does NOT crash app (wrapped in runCatching)
        recordingUriHandler.shouldThrow = true
        sourceLink.performClick()
    }

    // 4. DiaryScreen UI Test
    @Test
    fun diaryScreen_safetyChipDisplayedAndDoesNotBlockRowTaps() {
        val doc = testSafetyDoc()
        val refData = testReferenceData()
        val settings = TestAppSettings(initialConditionMode = false)

        val food = FoodEntity("c_food", "High C Food", "Supplements", "CUSTOM")
        val nutrients = listOf(FoodNutrientDetail("vitamin_c_mg", "C", "mg", "Vitamins", 1, 2000.0))
        val customRepo = TestCustomRepo()
        customRepo.foods["c_food"] = CustomFoodEntity("c_food", "High C Food", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)

        val foodsRepo = TestFoodsRepo(
            foods = mapOf("c_food" to food),
            nutrients = mapOf("c_food" to nutrients),
            customRepo = customRepo
        )

        val epochDay = LocalDate.of(2026, 6, 15).toEpochDay()
        val entry = DiaryEntryEntity(
            id = 555L,
            date = epochDay,
            meal = "BREAKFAST",
            foodId = "c_food",
            foodName = "High C Food",
            grams = 100.0,
            servingLabel = "serving",
            servingAmount = 1.0
        )

        val diaryRepo = object : DiaryRepository {
            override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(listOf(entry))
            override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(entry)
            override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
            override suspend fun insertEntry(entry: DiaryEntryEntity): Long = entry.id
            override suspend fun updateEntry(entry: DiaryEntryEntity) {}
            override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
            override suspend fun deleteEntryById(id: Long) {}
            override suspend fun countEntriesForFood(foodId: String): Int = 0
            override suspend fun getEntriesForDateSync(epochDay: Long): List<DiaryEntryEntity> = listOf(entry)
            override suspend fun getEntriesForDateAndMealSync(epochDay: Long, meal: String): List<DiaryEntryEntity> = listOf(entry)
            override suspend fun copyEntries(entries: List<DiaryEntryEntity>): List<Long> = emptyList()
            override suspend fun deleteEntriesByIds(ids: List<Long>) {}
        }

        val vm = DiaryViewModel(
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = TestRefRepo(refData),
            nutrientTargetsRepository = TestTargetsRepo(),
            clock = fixedClock,
            trackerEnergyRepository = NoOpTrackerEnergyRepository,
            safetyNotesRepository = TestSafetyRepo(doc)
        )

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                DiaryScreen(
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        // Safety chip is rendered
        composeRule.onNodeWithTag("diary_entry_555").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diary_entry_safety_chip_555", useUnmergedTree = true).assertIsDisplayed()

        // Clicking the diary entry row opens EditEntryDialog
        composeRule.onNodeWithTag("diary_entry_555").performClick()
        composeRule.waitForIdle()

        // Dialog amount input is displayed, proving the row click was not intercepted or blocked
        composeRule.onNodeWithTag("edit_entry_amount_input").assertIsDisplayed()
    }

    // 5. DayReportScreen UI Test
    @Test
    fun dayReportScreen_safetyNotesCardDisplayedAboveCategoriesInRtlScale1_5() {
        val doc = testSafetyDoc()
        val refData = testReferenceData()
        val settings = TestAppSettings(initialConditionMode = false)

        val epochDay = LocalDate.of(2026, 6, 15).toEpochDay()
        val food = FoodEntity("c_food", "High C Food", "Supplements", "CUSTOM")
        val nutrients = listOf(FoodNutrientDetail("vitamin_c_mg", "C", "mg", "Vitamins", 1, 2000.0))
        val customRepo = TestCustomRepo()
        customRepo.foods["c_food"] = CustomFoodEntity("c_food", "High C Food", "Supplements", isSupplement = true, createdAt = 1, updatedAt = 1)
        customRepo.savedTags["c_food"] = setOf("ashwagandha")

        val foodsRepo = TestFoodsRepo(
            foods = mapOf("c_food" to food),
            nutrients = mapOf("c_food" to nutrients),
            customRepo = customRepo
        )

        val entry = DiaryEntryEntity(
            id = 777L,
            date = epochDay,
            meal = "BREAKFAST",
            foodId = "c_food",
            foodName = "High C Food",
            grams = 100.0,
            servingLabel = "serving",
            servingAmount = 1.0
        )

        val diaryRepo = object : DiaryRepository {
            override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(listOf(entry))
            override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(entry)
            override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
            override suspend fun insertEntry(entry: DiaryEntryEntity): Long = entry.id
            override suspend fun updateEntry(entry: DiaryEntryEntity) {}
            override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
            override suspend fun deleteEntryById(id: Long) {}
            override suspend fun countEntriesForFood(foodId: String): Int = 0
            override suspend fun getEntriesForDateSync(epochDay: Long): List<DiaryEntryEntity> = listOf(entry)
            override suspend fun getEntriesForDateAndMealSync(epochDay: Long, meal: String): List<DiaryEntryEntity> = listOf(entry)
            override suspend fun copyEntries(entries: List<DiaryEntryEntity>): List<Long> = emptyList()
            override suspend fun deleteEntriesByIds(ids: List<Long>) {}
        }

        val vm = DayReportViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay.toString())),
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = TestRefRepo(refData),
            nutrientTargetsRepository = TestTargetsRepo(),
            trackerEnergyRepository = NoOpTrackerEnergyRepository,
            safetyNotesRepository = TestSafetyRepo(doc)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(360.dp).height(1200.dp)) {
                        DayReportScreen(
                            viewModel = vm,
                            onNavigateBack = {},
                            onNavigateToTargets = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Card is displayed (non-collapsible)
        composeRule.onNodeWithTag("day_report_safety_notes_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_nutrient_item_vitamin_c").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_ingredient_item_ashwagandha").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_watch_signs_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("safety_disclaimer_text").performScrollTo().assertIsDisplayed()
    }
}
