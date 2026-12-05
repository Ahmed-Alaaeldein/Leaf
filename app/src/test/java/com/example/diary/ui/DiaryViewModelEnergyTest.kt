package com.example.diary.ui

import androidx.lifecycle.viewModelScope
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.energy.domain.DiaryEnergyStatus
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.energy.data.DefaultTrackerEnergyRepository
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.energy.domain.profileForTrackerBaseline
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
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModelEnergyTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedInstant = Instant.parse("2026-06-15T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val createdViewModels = mutableListOf<DiaryViewModel>()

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

    private class FakeAppSettings(
        enabled: Boolean = false,
        mode: TrackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
        profile: ProfileSettings = ProfileSettings(),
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
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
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

    private class EmptyDiaryRepo : DiaryRepository {
        private val store = MutableStateFlow(emptyList<DiaryEntryEntity>())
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

    private class EmptyFoodsRepo : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = emptyMap()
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

    private class RecordingTrackerRepo(
        private val settings: FakeAppSettings,
        var kcal: Double = 450.0
    ) : TrackerEnergyRepository {
        var calls = 0
        override suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean): TrackerEnergyResult {
            calls++
            if (!settings.trackerEnergyEnabled.value) return TrackerEnergyResult.Disabled
            return TrackerEnergyResult.Value(kcal, Instant.parse("2026-06-15T12:00:00Z"))
        }
    }

    private fun createVm(
        settings: FakeAppSettings,
        trackerRepo: TrackerEnergyRepository,
        clock: Clock = fixedClock,
        trackerStore: com.example.widget.domain.LastKnownTrackerEnergyStore =
            com.example.widget.domain.NoOpLastKnownTrackerEnergyStore
    ): DiaryViewModel {
        val vm = DiaryViewModel(
            diaryRepository = EmptyDiaryRepo(),
            foodsRepository = EmptyFoodsRepo(),
            appSettings = settings,
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = clock,
            trackerEnergyRepository = trackerRepo,
            lastKnownTrackerEnergyStore = trackerStore
        )
        createdViewModels.add(vm)
        return vm
    }

    @Test
    fun offModeLeavesTargetsAndRingExtraUnchanged() = testScope.runTest {
        val settings = FakeAppSettings(
            enabled = false,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            profile = sedentaryProfile,
            targetKcal = 2000.0
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 450.0)
        val vm = createVm(settings, trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.energy)
        assertEquals(2000.0, state.calorieTarget, 0.001)
        assertEquals(state.calorieTarget, state.ringCalorieTarget, 0.001)
        assertEquals(0.0, state.ringExtraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun extraRoomKeepsTargetAndSetsRingExtraRoom() = testScope.runTest {
        val derivedTarget = calculateDailyTarget(sedentaryProfile.toProfileData())!!.dailyTargetKcal
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = derivedTarget
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 550.0)
        val vm = createVm(settings, trackerRepo)
        val baseline = createVm(
            FakeAppSettings(enabled = false, profile = sedentaryProfile, targetKcal = derivedTarget),
            trackerRepo
        )

        val j1 = launch { vm.uiState.collect {} }
        val j2 = launch { baseline.uiState.collect {} }
        advanceUntilIdle()

        val expectedActivity = calculateEnergy(sedentaryProfile.toProfileData())!!.activityKcal
        val state = vm.uiState.value
        val offState = baseline.uiState.value
        assertEquals(DiaryEnergyStatus.ACTIVE, state.energy?.status)
        assertEquals(derivedTarget, state.calorieTarget, 0.001)
        assertEquals(derivedTarget, state.ringCalorieTarget, 0.001)
        assertEquals(550.0 - expectedActivity, state.ringExtraRoomKcal, 0.001)
        assertEquals(offState.proteinTarget, state.proteinTarget, 0.001)
        assertEquals(offState.carbsTarget, state.carbsTarget, 0.001)
        assertEquals(offState.fatTarget, state.fatTarget, 0.001)
        j1.cancel()
        j2.cancel()
    }

    @Test
    fun dynamicBudgetUpdatesRingTargetOnly() = testScope.runTest {
        val derivedTarget = calculateDailyTarget(sedentaryProfile.toProfileData())!!.dailyTargetKcal
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            profile = sedentaryProfile,
            targetKcal = derivedTarget
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 550.0)
        val vm = createVm(settings, trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val expectedActivity = calculateEnergy(sedentaryProfile.toProfileData())!!.activityKcal
        val expectedBaseline = calculateDailyTarget(
            profileForTrackerBaseline(sedentaryProfile.toProfileData())
        )!!.dailyTargetKcal
        val expectedRingTarget = expectedBaseline + 550.0
        val state = vm.uiState.value
        assertEquals(derivedTarget, state.calorieTarget, 0.001)
        assertEquals(derivedTarget - expectedActivity + 550.0, expectedRingTarget, 0.001)
        assertEquals(expectedRingTarget, state.ringCalorieTarget, 0.001)
        assertEquals(0.0, state.ringExtraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun onScreenResumedRefetchesAfterTtlExpiry() = testScope.runTest {
        var nowInstant = Instant.parse("2026-06-15T12:00:00Z")
        val mutableClock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = nowInstant
        }
        var gatewayKcal = 210.0
        val gateway = object : HealthConnectGateway {
            override fun stepsPermission() = "perm.STEPS"
            override fun activeCaloriesPermission() = "perm.ACTIVE"
            override fun distancePermission() = "perm.DISTANCE"
            override fun exercisePermission() = "perm.EXERCISE"
            override fun totalCaloriesPermission() = "perm.TOTAL_CAL"
            override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> = error("unused")
            override fun createHealthConnectSettingsIntent(): Intent = error("unused")
            override suspend fun getAvailability() = HealthConnectAvailability.AVAILABLE
            override suspend fun getGrantedPermissions() = setOf("perm.ACTIVE")
            override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals = error("unused")
            override suspend fun readActiveCaloriesKcal(startTime: Instant, endTime: Instant): Double? = gatewayKcal
        }
        val settings = FakeAppSettings(enabled = true, profile = sedentaryProfile, targetKcal = 2000.0)
        val realRepo = DefaultTrackerEnergyRepository(settings, gateway, mutableClock) { ZoneOffset.UTC }
        val vm = createVm(settings, realRepo, clock = mutableClock)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(210.0, vm.uiState.value.energy?.trackerActiveKcal ?: -1.0, 0.001)

        // Advance past 60s TTL and resume screen
        nowInstant = nowInstant.plusSeconds(65)
        gatewayKcal = 420.0
        vm.onScreenResumed()
        advanceUntilIdle()

        assertEquals(420.0, vm.uiState.value.energy?.trackerActiveKcal ?: -1.0, 0.001)
        job.cancel()
    }

    @Test
    fun modeChangeUpdatesEnergyWithoutRefetch() = testScope.runTest {
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2000.0
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 500.0)
        val vm = createVm(settings, trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(1, trackerRepo.calls)
        assertEquals(TrackerEnergyMode.EXTRA_ROOM, vm.uiState.value.energy?.mode)

        settings.setTrackerEnergyMode(TrackerEnergyMode.DYNAMIC_BUDGET)
        advanceUntilIdle()

        assertEquals(TrackerEnergyMode.DYNAMIC_BUDGET, vm.uiState.value.energy?.mode)
        assertEquals(1, trackerRepo.calls)
        job.cancel()
    }

    @Test
    fun customTargetNoSubtraction() = testScope.runTest {
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2200.0
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 300.0)
        val vm = createVm(settings, trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(DiaryEnergyStatus.ACTIVE, state.energy?.status)
        assertEquals(0.0, state.energy?.alreadyInTargetKcal ?: -1.0, 0.001)
        assertEquals(2200.0, state.ringCalorieTarget, 0.001)
        assertEquals(300.0, state.ringExtraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun modeSwitchUpdatesBudget() = testScope.runTest {
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2200.0
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 300.0)
        val vm = createVm(settings, trackerRepo)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(2200.0, vm.uiState.value.ringCalorieTarget, 0.001)
        assertEquals(300.0, vm.uiState.value.ringExtraRoomKcal, 0.001)

        settings.setTrackerEnergyMode(TrackerEnergyMode.DYNAMIC_BUDGET)
        advanceUntilIdle()
        assertEquals(2500.0, vm.uiState.value.ringCalorieTarget, 0.001)
        assertEquals(0.0, vm.uiState.value.ringExtraRoomKcal, 0.001)
        job.cancel()
    }

    @Test
    fun foregroundRefreshStoresAndClearsWidgetCache() = testScope.runTest {
        val settings = FakeAppSettings(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            profile = sedentaryProfile,
            targetKcal = 2000.0
        )
        val trackerRepo = RecordingTrackerRepo(settings, kcal = 475.0)
        val store = com.example.widget.domain.InMemoryLastKnownTrackerEnergyStore()
        val vm = createVm(settings, trackerRepo, trackerStore = store)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val todayEpoch = LocalDate.now(fixedClock).toEpochDay()
        assertEquals(475.0, store.readForDay(todayEpoch) ?: -1.0, 0.001)

        settings.setTrackerEnergyEnabled(false)
        advanceUntilIdle()
        assertNull(store.readForDay(todayEpoch))
        job.cancel()
    }
}
