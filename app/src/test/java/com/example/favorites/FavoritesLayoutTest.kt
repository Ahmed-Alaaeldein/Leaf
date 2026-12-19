package com.example.favorites

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import com.example.foods.ui.FoodDetailScreen
import com.example.foods.ui.FoodDetailViewModel
import com.example.foods.ui.FoodsScreen
import com.example.foods.ui.FoodsViewModel
import com.example.settings.data.AppSettings
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.ui.theme.WorkoutFitnessTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FavoritesLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fixedDate = LocalDate.of(2026, 12, 19)
    private val fixedClock = Clock.fixed(fixedDate.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
    private val srApple = FoodEntity("168483", "Sweet potato, cooked, baked in skin, flesh", "Vegetables", "USDA_SR_LEGACY")

    private class FakeFavRepo(initial: List<FavoriteFoodEntity> = emptyList()) : FavoritesRepository {
        private var seq = 10L
        val items = MutableStateFlow(initial)
        override fun observeFavoriteIds(): Flow<Set<String>> = items.map { list -> list.map { it.foodId }.toSet() }
        override fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>> =
            items.map { list -> list.sortedByDescending { it.createdAt } }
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

    private class FakeSettings : AppSettings {
        private val _filter = MutableStateFlow(FoodSourceFilterLogic.FILTER_ALL)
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

    private class FakeFoodsRepo(private val foods: List<FoodEntity>) : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> =
            flowOf(foods.filter { it.description.contains(query, ignoreCase = true) })
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foods.firstOrNull { it.id == id })
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            foods.filter { it.id in foodIds }.associateBy { it.id }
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

    private class FakeDiaryRepo(recent: List<DiaryEntryEntity> = emptyList()) : DiaryRepository {
        private val flow = MutableStateFlow(recent)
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
        override fun observeRecentEntries(maxEpochDay: Long, limit: Int): Flow<List<DiaryEntryEntity>> = flow
        override fun observeFrequentFoodCounts(minEpochDay: Long, maxEpochDay: Long, limit: Int): Flow<List<FoodCountTuple>> = flowOf(emptyList())
        override suspend fun getLatestEntryForFood(foodId: String, maxEpochDay: Long): DiaryEntryEntity? = null
    }

    private fun recentEntry(): DiaryEntryEntity = DiaryEntryEntity(
        id = 1L,
        date = fixedDate.toEpochDay(),
        meal = MealType.BREAKFAST.name,
        foodId = srApple.id,
        foodName = srApple.description,
        grams = 100.0,
        servingLabel = "g",
        servingAmount = 100.0,
        loggedAt = 1_000L
    )

    @Test
    fun `star button is 48dp in rtl 2x`() {
        val favRepo = FakeFavRepo(listOf(FavoriteFoodEntity(srApple.id, 1L)))
        val vm = FoodsViewModel(FakeFoodsRepo(listOf(srApple)), FakeDiaryRepo(listOf(recentEntry())), FakeCustomRepo(), FakeSettings(), fixedClock, favRepo)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                WorkoutFitnessTheme {
                    Box(Modifier.width(320.dp)) {
                        FoodsScreen(viewModel = vm, onFoodSelected = {}, addToMeal = MealType.LUNCH, addToEpochDay = fixedDate.toEpochDay())
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food_favorite_star_${srApple.id}", useUnmergedTree = true)
            .performScrollTo()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `star tap does not select row`() {
        var selectedFoodId: String? = null
        val favRepo = FakeFavRepo()
        val vm = FoodsViewModel(FakeFoodsRepo(listOf(srApple)), FakeDiaryRepo(listOf(recentEntry())), FakeCustomRepo(), FakeSettings(), fixedClock, favRepo)
        composeRule.setContent {
            WorkoutFitnessTheme {
                FoodsScreen(
                    viewModel = vm,
                    onFoodSelected = { selectedFoodId = it },
                    onFoodSelectedWithPrefill = { id, _, _ -> selectedFoodId = id },
                    addToMeal = MealType.DINNER,
                    addToEpochDay = fixedDate.toEpochDay()
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food_favorite_star_${srApple.id}", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertNull(selectedFoodId)
        assertTrue(favRepo.items.value.any { it.foodId == srApple.id })

        composeRule.onNodeWithTag("food_item_${srApple.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(srApple.id, selectedFoodId)
    }

    @Test
    fun `chip hidden when no favorites`() {
        val vm = FoodsViewModel(FakeFoodsRepo(listOf(srApple)), FakeDiaryRepo(), FakeCustomRepo(), FakeSettings(), fixedClock, FakeFavRepo())
        composeRule.setContent {
            WorkoutFitnessTheme {
                FoodsScreen(viewModel = vm, onFoodSelected = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("foods_favorites_chip").assertDoesNotExist()
    }

    @Test
    fun `empty card shown when filtered out`() {
        val settings = FakeSettings()
        val favRepo = FakeFavRepo(listOf(FavoriteFoodEntity(srApple.id, 1L)))
        val vm = FoodsViewModel(FakeFoodsRepo(listOf(srApple)), FakeDiaryRepo(), FakeCustomRepo(), settings, fixedClock, favRepo)
        composeRule.setContent {
            WorkoutFitnessTheme {
                FoodsScreen(viewModel = vm, onFoodSelected = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("foods_favorites_chip").performClick()
        vm.setSourceFilter(FoodSourceFilterLogic.FILTER_CUSTOM)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("foods_favorites_empty_card").assertExists()
    }

    @Test
    fun `detail star next to name is 48dp`() {
        val favRepo = FakeFavRepo()
        val vm = FoodDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("foodId" to srApple.id)),
            foodsRepository = FakeFoodsRepo(listOf(srApple)),
            diaryRepository = FakeDiaryRepo(),
            favoritesRepository = favRepo
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                WorkoutFitnessTheme {
                    Box(Modifier.width(320.dp)) {
                        FoodDetailScreen(viewModel = vm, onNavigateBack = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food_favorite_star_${srApple.id}", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(favRepo.items.value.any { it.foodId == srApple.id })
    }
}
