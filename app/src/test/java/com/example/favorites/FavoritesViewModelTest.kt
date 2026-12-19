package com.example.favorites

import androidx.lifecycle.SavedStateHandle
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodNutrientEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.domain.FoodCountTuple
import com.example.favorites.data.FavoriteFoodEntity
import com.example.favorites.data.FavoritesRepository
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.foods.domain.FoodSourceFilterLogic
import com.example.foods.ui.FoodDetailViewModel
import com.example.foods.ui.FoodsViewModel
import com.example.settings.data.AppSettings
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FavoritesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val fixedDate = LocalDate.of(2026, 12, 19)
    private val fixedClock = Clock.fixed(fixedDate.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeFavRepo : FavoritesRepository {
        private var seq = 1L
        val items = MutableStateFlow<List<FavoriteFoodEntity>>(emptyList())

        override fun observeFavoriteIds(): Flow<Set<String>> = items.map { list -> list.map { it.foodId }.toSet() }
        override fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>> =
            items.map { list -> list.sortedWith(compareByDescending<FavoriteFoodEntity> { it.createdAt }.thenBy { it.foodId }) }
        override fun isFavorite(foodId: String): Flow<Boolean> = items.map { list -> list.any { it.foodId == foodId } }

        override suspend fun toggleFavorite(foodId: String): Boolean {
            val cur = items.value
            return if (cur.any { it.foodId == foodId }) {
                items.value = cur.filterNot { it.foodId == foodId }
                false
            } else {
                items.value = cur + FavoriteFoodEntity(foodId, seq++)
                true
            }
        }

        override suspend fun removeFavorite(foodId: String) {
            items.value = items.value.filterNot { it.foodId == foodId }
        }
    }

    private class FakeSettings(initialFilter: String = FoodSourceFilterLogic.FILTER_ALL) : AppSettings {
        private val _filter = MutableStateFlow(initialFilter)
        override val foodSourceFilter: StateFlow<String> = _filter
        override fun setFoodSourceFilter(source: String) { _filter.value = source }
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
        override val muscleMapDisplayMode: StateFlow<MuscleMapDisplayMode> = MutableStateFlow(MuscleMapDisplayMode.MODE_2D)
        override fun setMuscleMapDisplayMode(mode: MuscleMapDisplayMode) {}
        override val muscleMappingMode: StateFlow<MuscleMappingMode> = MutableStateFlow(MuscleMappingMode.GROUPS)
        override fun setMuscleMappingMode(mode: MuscleMappingMode) {}
    }

    private class FakeFoodsRepo(initial: List<FoodEntity>) : FoodsRepository {
        val foodMap = initial.associateBy { it.id }.toMutableMap()
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> =
            flowOf(
                foodMap.values.filter { f ->
                    val matchesQuery = query.isBlank() || f.description.contains(query, ignoreCase = true)
                    val matchesSource = sourceFilter.isNullOrBlank() ||
                        sourceFilter == FoodSourceFilterLogic.FILTER_ALL ||
                        f.source == sourceFilter
                    matchesQuery && matchesSource
                }
            )
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foodMap[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            foodIds.mapNotNull { id -> foodMap[id]?.let { id to it } }.toMap()
        override suspend fun getSupplementFoodIds(foodIds: List<String>): Set<String> = emptySet()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeCustomRepo : CustomFoodsRepository {
        override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
        override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> = flowOf(emptyList())
        override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> = flowOf(null)
        override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? = null
        override suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity> = emptyMap()
        override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> = flowOf(emptyList())
        override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> = emptyList()
        override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> = flowOf(emptyList())
        override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> = emptyList()
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> = emptySet()
        override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String = "CUSTOM:1"
        override suspend fun deleteCustomFood(id: String) {}
    }

    private class FakeDiaryRepo : DiaryRepository {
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
        override fun observeRecentEntries(maxEpochDay: Long, limit: Int): Flow<List<DiaryEntryEntity>> = flowOf(emptyList())
        override fun observeFrequentFoodCounts(minEpochDay: Long, maxEpochDay: Long, limit: Int): Flow<List<FoodCountTuple>> = flowOf(emptyList())
        override suspend fun getLatestEntryForFood(foodId: String, maxEpochDay: Long): DiaryEntryEntity? = null
    }

    private val srApple = FoodEntity("1", "Apple, raw", "Fruits", "USDA_SR_LEGACY")
    private val foundOats = FoodEntity("2", "Oats, rolled", "Grains", "USDA_FOUNDATION")
    private val customSoup = FoodEntity("CUSTOM:soup", "My Soup", "Meals", "CUSTOM")

    private fun newVm(
        foods: List<FoodEntity> = listOf(srApple, foundOats, customSoup),
        favRepo: FakeFavRepo = FakeFavRepo(),
        settings: FakeSettings = FakeSettings()
    ): Triple<FoodsViewModel, FakeFavRepo, FakeFoodsRepo> {
        val foodsRepo = FakeFoodsRepo(foods)
        val vm = FoodsViewModel(
            foodsRepository = foodsRepo,
            diaryRepository = FakeDiaryRepo(),
            customFoodsRepository = FakeCustomRepo(),
            appSettings = settings,
            clock = fixedClock,
            favoritesRepository = favRepo
        )
        return Triple(vm, favRepo, foodsRepo)
    }

    @Test
    fun `toggle updates ids and ordering`() = testScope.runTest {
        val (vm, _, _) = newVm()
        val job1 = launch { vm.favoriteFoodIds.collect {} }
        val job2 = launch { vm.favoriteFoods.collect {} }
        advanceUntilIdle()

        vm.toggleFavorite("1")
        advanceUntilIdle()
        vm.toggleFavorite("CUSTOM:soup")
        advanceUntilIdle()

        assertEquals(setOf("1", "CUSTOM:soup"), vm.favoriteFoodIds.value)
        assertEquals(listOf("CUSTOM:soup", "1"), vm.favoriteFoods.value.map { it.id })

        vm.toggleFavorite("1")
        advanceUntilIdle()
        assertEquals(setOf("CUSTOM:soup"), vm.favoriteFoodIds.value)
        assertEquals(listOf("CUSTOM:soup"), vm.favoriteFoods.value.map { it.id })

        job1.cancel()
        job2.cancel()
    }

    @Test
    fun `favorites chip respects source filter`() = testScope.runTest {
        val settings = FakeSettings()
        val (vm, _, _) = newVm(settings = settings)
        val job1 = launch { vm.favoriteFoodIds.collect {} }
        val job2 = launch { vm.favoriteFoods.collect {} }
        advanceUntilIdle()

        vm.toggleFavorite("1")
        vm.toggleFavorite("2")
        vm.toggleFavorite("CUSTOM:soup")
        advanceUntilIdle()

        vm.setSourceFilter(FoodSourceFilterLogic.FILTER_CUSTOM)
        advanceUntilIdle()
        assertEquals(listOf("CUSTOM:soup"), vm.favoriteFoods.value.map { it.id })

        vm.setSourceFilter("USDA_SR_LEGACY")
        advanceUntilIdle()
        assertEquals(listOf("1"), vm.favoriteFoods.value.map { it.id })

        job1.cancel()
        job2.cancel()
    }

    @Test
    fun `favorites chip filters search query`() = testScope.runTest {
        val (vm, _, _) = newVm()
        val job1 = launch { vm.favoriteFoodIds.collect {} }
        val job2 = launch { vm.searchResults.collect {} }
        advanceUntilIdle()

        vm.toggleFavorite("1")
        vm.onSearchQueryChanged("o")
        advanceUntilIdle()
        vm.toggleFavoritesOnly()
        advanceUntilIdle()

        val filtered = vm.searchResults.value.filter { it.id in vm.favoriteFoodIds.value }
        assertTrue(vm.favoritesOnly.value)
        assertTrue(filtered.isEmpty())

        vm.onSearchQueryChanged("apple")
        advanceUntilIdle()
        val filteredApple = vm.searchResults.value.filter { it.id in vm.favoriteFoodIds.value }
        assertEquals(listOf("1"), filteredApple.map { it.id })

        job1.cancel()
        job2.cancel()
    }

    @Test
    fun `removing last fav turns chip off`() = testScope.runTest {
        val (vm, _, _) = newVm()
        val job1 = launch { vm.favoriteFoodIds.collect {} }
        advanceUntilIdle()

        vm.toggleFavorite("1")
        advanceUntilIdle()
        vm.toggleFavoritesOnly()
        assertTrue(vm.favoritesOnly.value)

        vm.toggleFavorite("1")
        advanceUntilIdle()
        assertTrue(vm.favoriteFoodIds.value.isEmpty())
        assertFalse(vm.favoritesOnly.value)

        job1.cancel()
    }

    @Test
    fun `deleted custom food disappears`() = testScope.runTest {
        val favRepo = FakeFavRepo()
        val (vm, _, foodsRepo) = newVm(favRepo = favRepo)
        val job = launch { vm.favoriteFoods.collect {} }
        advanceUntilIdle()

        vm.toggleFavorite("CUSTOM:soup")
        vm.toggleFavorite("1")
        advanceUntilIdle()
        assertEquals(listOf("1", "CUSTOM:soup"), vm.favoriteFoods.value.map { it.id })

        foodsRepo.foodMap.remove("CUSTOM:soup")
        favRepo.removeFavorite("CUSTOM:soup")
        advanceUntilIdle()
        assertEquals(listOf("1"), vm.favoriteFoods.value.map { it.id })

        job.cancel()
    }

    @Test
    fun `detail vm exposes isFav and toggle`() = testScope.runTest {
        val favRepo = FakeFavRepo()
        val detailVm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to "1")),
            foodsRepository = FakeFoodsRepo(listOf(srApple)),
            diaryRepository = FakeDiaryRepo(),
            favoritesRepository = favRepo
        )
        val job = launch { detailVm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(detailVm.uiState.value.isFavorite)

        detailVm.toggleFavorite()
        advanceUntilIdle()
        assertTrue(detailVm.uiState.value.isFavorite)

        detailVm.toggleFavorite()
        advanceUntilIdle()
        assertFalse(detailVm.uiState.value.isFavorite)

        job.cancel()
    }
}
