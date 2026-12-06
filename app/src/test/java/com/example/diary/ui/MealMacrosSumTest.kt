package com.example.diary.ui

import androidx.lifecycle.viewModelScope
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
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
import com.example.settings.data.WorkoutsTabMode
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
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class MealMacrosSumTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedInstant = Instant.parse("2026-06-15T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val epochDay = LocalDate.now(fixedClock).toEpochDay()
    private val createdViewModels = mutableListOf<DiaryViewModel>()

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

    private class FakeSettings : AppSettings {
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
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

    private class InMemoryDiaryRepo(initial: List<DiaryEntryEntity>) : DiaryRepository {
        private val entriesFlow = MutableStateFlow(initial)
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> =
            entriesFlow.map { list -> list.filter { it.date == epochDay } }
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = entry.id
        override suspend fun updateEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntryById(id: Long) {}
        override suspend fun countEntriesForFood(foodId: String): Int = 0
    }

    private class MapFoodsRepo(
        private val foods: Map<String, FoodEntity>,
        private val macros: Map<String, FoodMacros>
    ) : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foods[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> =
            macros.filterKeys { it in foodIds }
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            foods.filterKeys { it in foodIds }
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

    @Test
    fun fourMealsMacrosSumToDayTotals() = testScope.runTest {
        val foods = mapOf(
            "f_oats" to FoodEntity("f_oats", "Rolled Oats", "Grains", "USDA"),
            "f_chicken" to FoodEntity("f_chicken", "Chicken Breast", "Poultry", "USDA"),
            "f_salmon" to FoodEntity("f_salmon", "Salmon Fillet", "Fish", "USDA"),
            "f_almonds" to FoodEntity("f_almonds", "Almonds", "Nuts", "USDA")
        )
        val macros = mapOf(
            "f_oats" to FoodMacros(energyKcal = 389.0, proteinG = 16.9, carbsG = 66.3, fatG = 6.9),
            "f_chicken" to FoodMacros(energyKcal = 165.0, proteinG = 31.0, carbsG = 0.0, fatG = 3.6),
            "f_salmon" to FoodMacros(energyKcal = 208.0, proteinG = 20.4, carbsG = 0.0, fatG = 13.4),
            "f_almonds" to FoodMacros(energyKcal = 579.0, proteinG = 21.2, carbsG = 21.6, fatG = 49.9)
        )
        val entries = listOf(
            DiaryEntryEntity(id = 1L, date = epochDay, meal = MealType.BREAKFAST.name, foodId = "f_oats", foodName = "Rolled Oats", grams = 50.0, servingLabel = "g", servingAmount = 50.0, loggedAt = 1L),
            DiaryEntryEntity(id = 2L, date = epochDay, meal = MealType.LUNCH.name, foodId = "f_chicken", foodName = "Chicken Breast", grams = 150.0, servingLabel = "g", servingAmount = 150.0, loggedAt = 2L),
            DiaryEntryEntity(id = 3L, date = epochDay, meal = MealType.DINNER.name, foodId = "f_salmon", foodName = "Salmon Fillet", grams = 180.0, servingLabel = "g", servingAmount = 180.0, loggedAt = 3L),
            DiaryEntryEntity(id = 4L, date = epochDay, meal = MealType.SNACKS.name, foodId = "f_almonds", foodName = "Almonds", grams = 28.0, servingLabel = "g", servingAmount = 28.0, loggedAt = 4L),
            DiaryEntryEntity(id = 5L, date = epochDay, meal = MealType.SNACKS.name, foodId = "missing_food", foodName = "Deleted Food", grams = 100.0, servingLabel = "g", servingAmount = 100.0, loggedAt = 5L)
        )

        val vm = DiaryViewModel(
            diaryRepository = InMemoryDiaryRepo(entries),
            foodsRepository = MapFoodsRepo(foods, macros),
            appSettings = FakeSettings(),
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = fixedClock
        )
        createdViewModels.add(vm)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(4, state.meals.size)
        assertEquals(state.totalProtein, state.meals.sumOf { it.totalProteinG }, 0.001)
        assertEquals(state.totalCarbs, state.meals.sumOf { it.totalCarbsG }, 0.001)
        assertEquals(state.totalFat, state.meals.sumOf { it.totalFatG }, 0.001)

        val breakfast = state.meals.first { it.mealType == MealType.BREAKFAST }
        assertEquals(8.45, breakfast.totalProteinG, 0.001)
        assertEquals(33.15, breakfast.totalCarbsG, 0.001)
        assertEquals(3.45, breakfast.totalFatG, 0.001)
        job.cancel()
    }

    @Test
    fun emptyMealsReportZeroMacros() = testScope.runTest {
        val vm = DiaryViewModel(
            diaryRepository = InMemoryDiaryRepo(emptyList()),
            foodsRepository = MapFoodsRepo(emptyMap(), emptyMap()),
            appSettings = FakeSettings(),
            referenceValuesRepository = FakeRefRepo(),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = fixedClock
        )
        createdViewModels.add(vm)

        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(4, state.meals.size)
        for (meal in state.meals) {
            assertEquals(0.0, meal.totalProteinG, 0.001)
            assertEquals(0.0, meal.totalCarbsG, 0.001)
            assertEquals(0.0, meal.totalFatG, 0.001)
        }
        job.cancel()
    }
}
