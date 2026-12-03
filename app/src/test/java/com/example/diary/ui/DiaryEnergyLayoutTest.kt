package com.example.diary.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.Sex
import com.example.settings.domain.calculateDailyTarget
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.ui.theme.WorkoutFitnessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiaryEnergyLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private var mountedVm: DiaryViewModel? = null
    private val fixedDate = LocalDate.of(2026, 6, 15)
    private val fixedInstant = Instant.parse("2026-06-15T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        showContent.value = true
        mounted = false
        mountedVm = null
    }

    @After
    fun tearDown() {
        if (mounted) {
            composeRule.runOnIdle { showContent.value = false }
            composeRule.waitForIdle()
        }
        mountedVm?.viewModelScope?.cancel()
        mountedVm = null
        Dispatchers.resetMain()
    }

    private class FakeSettings(
        enabled: Boolean,
        mode: TrackerEnergyMode,
        activityLevel: ActivityLevel = ActivityLevel.NO_ACTIVITY,
        derivedFromProfile: Boolean = false
    ) : AppSettings {
        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(enabled)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = MutableStateFlow(mode)
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        private val initialProfile = ProfileSettings(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 175.0,
            weightKg = 75.0,
            activityLevel = activityLevel
        )
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(initialProfile)
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(
            if (derivedFromProfile) {
                calculateDailyTarget(initialProfile.toProfileData())!!.dailyTargetKcal
            } else {
                2000.0
            }
        )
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

    private class FakeDiaryRepo(initial: List<DiaryEntryEntity>) : DiaryRepository {
        private val store = MutableStateFlow(initial)
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> =
            store.map { list -> list.filter { it.date == epochDay } }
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
    }

    private class FakeFoodsRepo(kcalPer100g: Double = 215.0) : FoodsRepository {
        private val meal = FoodEntity("meal", "Rice Bowl", "Grains", "USDA_FOUNDATION")
        private val macros = FoodMacros(energyKcal = kcalPer100g, proteinG = 10.0, carbsG = 35.0, fatG = 3.0)
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(if (id == "meal") meal else null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> =
            if ("meal" in foodIds) mapOf("meal" to macros) else emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            if ("meal" in foodIds) mapOf("meal" to meal) else emptyMap()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeRefRepo : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ReferenceValuesData()
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = emptyList()
        override fun isReferenceDataAvailable(): Boolean = true
    }

    private class FakeTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
        override fun updateMacroSettings(settings: MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    private class FixedTrackerRepo(private val result: TrackerEnergyResult) : TrackerEnergyRepository {
        override suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean): TrackerEnergyResult = result
    }

    private fun mountDiary(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float,
        enabled: Boolean,
        mode: TrackerEnergyMode,
        trackerResult: TrackerEnergyResult,
        activityLevel: ActivityLevel = ActivityLevel.NO_ACTIVITY,
        consumedKcal: Double = 1000.0,
        derivedFromProfile: Boolean = false
    ) {
        val entries = if (consumedKcal > 0.0) {
            listOf(
                DiaryEntryEntity(
                    id = 1L,
                    date = fixedDate.toEpochDay(),
                    meal = MealType.LUNCH.name,
                    foodId = "meal",
                    foodName = "Rice Bowl",
                    grams = 1000.0,
                    servingLabel = "g",
                    servingAmount = 1000.0,
                    loggedAt = 100L
                )
            )
        } else {
            emptyList()
        }
        val vm = DiaryViewModel(
            diaryRepository = FakeDiaryRepo(entries),
            foodsRepository = FakeFoodsRepo(kcalPer100g = consumedKcal / 10.0),
            appSettings = FakeSettings(enabled, mode, activityLevel, derivedFromProfile),
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = fixedClock,
            trackerEnergyRepository = FixedTrackerRepo(trackerResult)
        )
        mountedVm = vm
        mounted = true
        composeRule.setContent {
            if (showContent.value) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    WorkoutFitnessTheme {
                        Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                            DiaryScreen(viewModel = vm)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertEnergyLineFits(widthDp: Dp, heightDp: Dp = 640.dp) {
        try {
            composeRule.onNodeWithTag("diary_energy_line", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        } catch (e: AssertionError) {
            val bounds = try { composeRule.onNodeWithTag("diary_energy_line", useUnmergedTree = true).getUnclippedBoundsInRoot() } catch (_: Exception) { null }
            throw AssertionError(
                "diary_energy_line not displayed at width=$widthDp height=$heightDp. Bounds: $bounds. Original: ${e.message}",
                e
            )
        }
        val bounds = composeRule.onNodeWithTag("diary_energy_line", useUnmergedTree = true).performScrollTo().getUnclippedBoundsInRoot()
        assertTrue("diary_energy_line right clipped at $widthDp: $bounds", bounds.right <= widthDp + 1.dp)
        assertTrue("diary_energy_line left clipped at $widthDp: $bounds", bounds.left >= (-1).dp)
        assertTrue("diary_energy_line collapsed at $widthDp: $bounds", bounds.bottom > bounds.top)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun offHidesEnergyLineAt320dpScale1() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            enabled = false,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Disabled
        )
        composeRule.onNodeWithTag("diary_energy_line", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun extraRoomFitsPortrait320dpScale1() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, fixedInstant)
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("diary_energy_primary_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Tracker: +300 kcal extra room")
        assertFalse(
            composeRule.onNodeWithTag("diary_energy_primary_text", useUnmergedTree = true).fetchSemanticsNode()
                .config.toString().contains("Left:")
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun extraRoomMidShowsLeftNotOverAt320dp() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, fixedInstant),
            consumedKcal = 2150.0
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("calorie_ring_remaining_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("150 kcal left")
        composeRule.onNodeWithTag("calorie_ring_over_budget_text", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun extraRoomWrapsPortrait320dpScale2() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 2.0f,
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(600.0, fixedInstant),
            activityLevel = ActivityLevel.SEDENTARY,
            derivedFromProfile = true
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("diary_energy_subline", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        val subBounds = composeRule.onNodeWithTag("diary_energy_subline", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("subline right clipped: $subBounds", subBounds.right <= 321.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun dynamicBudgetFitsPortrait320dpScale2() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 2.0f,
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(400.0, fixedInstant)
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("diary_energy_primary_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Budget: 2400 kcal = base 2000 + tracker 400")
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp")
    fun dynamicBudgetFitsLandscape640dpScale2() {
        mountDiary(
            widthDp = 640.dp,
            heightDp = 320.dp,
            fontScale = 2.0f,
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(350.0, fixedInstant)
        )
        assertEnergyLineFits(640.dp, 320.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun noPermissionWrapsPortrait320dpScale2() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 2.0f,
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.NoPermission
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("diary_energy_primary_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Settings > Health Connect", substring = true)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun errorWrapsPortrait320dpScale1() {
        mountDiary(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Error
        )
        assertEnergyLineFits(320.dp, 640.dp)
        composeRule.onNodeWithTag("diary_energy_primary_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Could not read tracker data")
    }
}
