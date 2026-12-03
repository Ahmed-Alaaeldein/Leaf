package com.example.diary.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.energy.data.NoOpTrackerEnergyRepository
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.energy.domain.DiaryEnergyStatus
import com.example.energy.domain.buildDiaryEnergy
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
import com.example.settings.domain.calculateEnergy
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DayReportEnergyVmTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedInstant = Instant.parse("2026-06-15T12:00:00Z")
    private val reportEpochDay = LocalDate.of(2026, 6, 15).toEpochDay()
    private val createdViewModels = mutableListOf<DayReportViewModel>()

    private val sedentaryProfile = ProfileSettings(
        sex = Sex.MALE,
        ageYears = 30,
        heightCm = 175.0,
        weightKg = 75.0,
        activityLevel = ActivityLevel.SEDENTARY
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        for (vm in createdViewModels) {
            vm.viewModelScope.cancel()
        }
        createdViewModels.clear()
        Dispatchers.resetMain()
    }

    private class FakeSettings(
        enabled: Boolean = false,
        mode: TrackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
        profile: ProfileSettings = ProfileSettings(),
        profileSaved: Boolean = true,
        targetKcal: Double? = 2000.0
    ) : AppSettings {
        private val _enabled = MutableStateFlow(enabled)
        override val trackerEnergyEnabled: StateFlow<Boolean> = _enabled
        override fun setTrackerEnergyEnabled(enabled: Boolean) { _enabled.value = enabled }

        private val _mode = MutableStateFlow(mode)
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = _mode
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) { _mode.value = mode }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(profile)
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(profileSaved)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(targetKcal)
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

    private class CountingFoodsRepo : FoodsRepository {
        var getFoodsByIdsCalls = 0
        var getMacrosForFoodIdsCalls = 0
        var getNutrientsForFoodIdsCalls = 0

        private val meal = FoodEntity("oats", "Rolled Oats", "Grains", "USDA_FOUNDATION")
        private val macros = FoodMacros(energyKcal = 300.0, proteinG = 10.0, carbsG = 50.0, fatG = 5.0)
        private val nutrient = NutrientEntity("energy_kcal", "Calories", "kcal", "General", 1, true)

        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(if (id == "oats") meal else null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> {
            getFoodsByIdsCalls++
            return if ("oats" in foodIds) mapOf("oats" to meal) else emptyMap()
        }
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> {
            getMacrosForFoodIdsCalls++
            return if ("oats" in foodIds) mapOf("oats" to macros) else emptyMap()
        }
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> {
            getNutrientsForFoodIdsCalls++
            return if ("oats" in foodIds) listOf(FoodNutrientAmount("oats", "energy_kcal", 300.0)) else emptyList()
        }
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = listOf(nutrient)
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeRefRepo : ReferenceValuesRepository {
        override fun getReferenceValues(): ReferenceValuesData = ReferenceValuesData()
        override fun getNutrientCatalog(): List<NutrientCatalogItem> = listOf(
            NutrientCatalogItem("energy_kcal", "Calories", "kcal", "General", true, 1)
        )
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

    private class RecordingTrackerRepo(
        var nextResult: TrackerEnergyResult
    ) : TrackerEnergyRepository {
        val requestedEpochDays = mutableListOf<Long>()
        var shouldThrow: Exception? = null
        override suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean): TrackerEnergyResult {
            requestedEpochDays.add(epochDay)
            shouldThrow?.let { throw it }
            return nextResult
        }
    }

    private fun sampleEntries(epochDay: Long = reportEpochDay): List<DiaryEntryEntity> = listOf(
        DiaryEntryEntity(
            id = 1L,
            date = epochDay,
            meal = MealType.BREAKFAST.name,
            foodId = "oats",
            foodName = "Rolled Oats",
            grams = 200.0,
            servingLabel = "g",
            servingAmount = 200.0,
            loggedAt = 100L
        )
    )

    private fun createVm(
        epochDay: Long = reportEpochDay,
        entries: List<DiaryEntryEntity> = sampleEntries(epochDay),
        foodsRepo: FoodsRepository = CountingFoodsRepo(),
        settings: AppSettings = FakeSettings(),
        trackerRepo: TrackerEnergyRepository = NoOpTrackerEnergyRepository
    ): DayReportViewModel {
        val vm = DayReportViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay.toString())),
            diaryRepository = FakeDiaryRepo(entries),
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            trackerEnergyRepository = trackerRepo
        )
        createdViewModels.add(vm)
        return vm
    }

    @Test
    fun switchOffGivesNullEnergy() = testScope.runTest {
        val settings = FakeSettings(enabled = false, mode = TrackerEnergyMode.DYNAMIC_BUDGET)
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(500.0, fixedInstant))
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertNull(vm.uiState.value.energy)
        assertTrue(trackerRepo.requestedEpochDays.isEmpty())
        job.cancel()
    }

    @Test
    fun onValueExtraRoomBuildsEnergy() = testScope.runTest {
        val settings = FakeSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2000.0
        )
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(500.0, fixedInstant))
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(600.0, state.totalCalories, 0.001)
        assertEquals(DiaryEnergyStatus.ACTIVE, state.energy?.status)
        assertEquals(TrackerEnergyMode.EXTRA_ROOM, state.energy?.mode)
        assertEquals(0.0, state.energy?.alreadyInTargetKcal ?: -1.0, 0.001)
        assertEquals(500.0, state.energy?.extraRoomKcal ?: -1.0, 0.001)
        assertEquals(600.0, state.energy?.consumedKcal ?: -1.0, 0.001)
        job.cancel()
    }

    @Test
    fun onValueDynamicBudgetBuildsEnergy() = testScope.runTest {
        val settings = FakeSettings(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            profile = sedentaryProfile,
            targetKcal = 2000.0
        )
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(450.0, fixedInstant))
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(2000.0, state.calorieTarget, 0.001)
        assertEquals(DiaryEnergyStatus.ACTIVE, state.energy?.status)
        assertEquals(TrackerEnergyMode.DYNAMIC_BUDGET, state.energy?.mode)
        assertEquals(2450.0, state.energy?.dynamicBudgetKcal ?: -1.0, 0.001)
        job.cancel()
    }

    @Test
    fun customTargetHasNoActivitySubtraction() = testScope.runTest {
        val settings = FakeSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2200.0
        )
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(300.0, fixedInstant))
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val energy = vm.uiState.value.energy!!
        assertEquals(0.0, energy.alreadyInTargetKcal, 0.001)
        assertEquals(300.0, energy.extraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun pastDateQueriesTrackerForReportDate() = testScope.runTest {
        val pastDay = reportEpochDay - 14L
        val settings = FakeSettings(enabled = true)
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(250.0, fixedInstant))
        val vm = createVm(
            epochDay = pastDay,
            entries = sampleEntries(pastDay),
            settings = settings,
            trackerRepo = trackerRepo
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf(pastDay), trackerRepo.requestedEpochDays)
        assertEquals(250.0, vm.uiState.value.energy?.trackerActiveKcal ?: -1.0, 0.001)
        job.cancel()
    }

    @Test
    fun emptyDayHasNullEnergy() = testScope.runTest {
        val settings = FakeSettings(enabled = true)
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(400.0, fixedInstant))
        val vm = createVm(entries = emptyList(), settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isEmpty)
        assertNull(vm.uiState.value.energy)
        job.cancel()
    }

    @Test
    fun trackerErrorRendersReportWithoutCrash() = testScope.runTest {
        val settings = FakeSettings(enabled = true)
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Error).apply {
            shouldThrow = IllegalStateException("HC boom")
        }
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isEmpty)
        assertEquals(600.0, state.totalCalories, 0.001)
        assertEquals(DiaryEnergyStatus.ERROR, state.energy?.status)
        job.cancel()
    }

    @Test
    fun derivedTargetSubtractsActivity() = testScope.runTest {
        val derivedTarget = calculateDailyTarget(sedentaryProfile.toProfileData())!!.dailyTargetKcal
        val expectedActivity = calculateEnergy(sedentaryProfile.toProfileData())!!.activityKcal
        val settings = FakeSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = derivedTarget
        )
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(550.0, fixedInstant))
        val vm = createVm(settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val energy = vm.uiState.value.energy!!
        assertTrue(energy.alreadyInTargetKcal > 0.0)
        assertEquals(expectedActivity, energy.alreadyInTargetKcal, 0.001)
        assertEquals(550.0 - expectedActivity, energy.extraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun trackerUpdateDoesNotRecomputeReport() = testScope.runTest {
        val foodsRepo = CountingFoodsRepo()
        val settings = FakeSettings(enabled = true, mode = TrackerEnergyMode.EXTRA_ROOM, targetKcal = 2000.0)
        val trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(300.0, fixedInstant))
        val vm = createVm(foodsRepo = foodsRepo, settings = settings, trackerRepo = trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val initialState = vm.uiState.value
        assertEquals(1, foodsRepo.getFoodsByIdsCalls)
        assertEquals(1, foodsRepo.getMacrosForFoodIdsCalls)
        assertEquals(1, foodsRepo.getNutrientsForFoodIdsCalls)
        assertEquals(300.0, initialState.energy?.extraRoomKcal ?: -1.0, 0.001)

        trackerRepo.nextResult = TrackerEnergyResult.Value(650.0, fixedInstant)
        vm.onScreenResumed()
        advanceUntilIdle()

        val updatedState = vm.uiState.value
        assertEquals(650.0, updatedState.energy?.extraRoomKcal ?: -1.0, 0.001)
        assertEquals(1, foodsRepo.getFoodsByIdsCalls)
        assertEquals(1, foodsRepo.getMacrosForFoodIdsCalls)
        assertEquals(1, foodsRepo.getNutrientsForFoodIdsCalls)
        assertEquals(initialState.categories, updatedState.categories)
        assertEquals(initialState.totalCalories, updatedState.totalCalories, 0.001)
        job.cancel()
    }

    @Test
    fun switchOffMatchesPreviousState() = testScope.runTest {
        val settingsOff = FakeSettings(enabled = false, profile = sedentaryProfile, targetKcal = 2000.0)
        val vmWithNoOp = createVm(settings = settingsOff, trackerRepo = NoOpTrackerEnergyRepository)
        val vmWithValueRepo = createVm(
            settings = settingsOff,
            trackerRepo = RecordingTrackerRepo(TrackerEnergyResult.Value(500.0, fixedInstant))
        )

        val j1 = launch { vmWithNoOp.uiState.collect {} }
        val j2 = launch { vmWithValueRepo.uiState.collect {} }
        advanceUntilIdle()

        assertNull(vmWithValueRepo.uiState.value.energy)
        assertEquals(vmWithNoOp.uiState.value, vmWithValueRepo.uiState.value)
        j1.cancel()
        j2.cancel()
    }

    @Test
    fun energyMatchesDirectBuilderCall() = testScope.runTest {
        val derivedTarget = calculateDailyTarget(sedentaryProfile.toProfileData())!!.dailyTargetKcal
        val trackerResult = TrackerEnergyResult.Value(550.0, fixedInstant)
        val settings = FakeSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = derivedTarget
        )
        val vm = createVm(
            settings = settings,
            trackerRepo = RecordingTrackerRepo(trackerResult)
        )

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        val direct = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = trackerResult,
            consumedKcal = state.totalCalories,
            configuredTargetKcal = derivedTarget,
            profile = sedentaryProfile.toProfileData(),
            profileSaved = true
        )
        assertEquals(direct, state.energy)
        job.cancel()
    }
}
