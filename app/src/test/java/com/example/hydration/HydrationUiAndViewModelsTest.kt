package com.example.hydration

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.data.UserDatabase
import com.example.diary.ui.DayReportScreen
import com.example.diary.ui.DayReportViewModel
import com.example.diary.ui.DiaryScreen
import com.example.diary.ui.DiaryViewModel
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.hydration.data.DefaultWaterLogRepository
import com.example.hydration.data.WaterLogRepository
import com.example.hydration.domain.HydrationState
import com.example.hydration.domain.HydrationUseCase
import com.example.hydration.ui.HydrationDetailSheet
import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.Sex
import com.example.settings.ui.SettingsScreen
import com.example.settings.ui.SettingsViewModel
import com.example.targets.data.DefaultReferenceValuesRepository
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.domain.TargetStorageData
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutExerciseWithSets
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workoutlog.data.WorkoutSetEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
@Config(sdk = [36], application = Application::class)
class HydrationUiAndViewModelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedInstant = Instant.parse("2026-06-15T14:30:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val todayEpochDay = LocalDate.now(fixedClock).toEpochDay()

    private lateinit var context: Context
    private lateinit var userDb: UserDatabase
    private lateinit var waterLogRepo: WaterLogRepository
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private val createdViewModels = mutableListOf<ViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        userDb = Room.inMemoryDatabaseBuilder(context, UserDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        waterLogRepo = DefaultWaterLogRepository(userDb.waterLogDao())
        showContent.value = true
        mounted = false
    }

    @After
    fun tearDown() {
        if (mounted) {
            composeRule.runOnIdle { showContent.value = false }
            composeRule.waitForIdle()
        }
        for (vm in createdViewModels) {
            vm.viewModelScope.cancel()
        }
        createdViewModels.clear()
        userDb.close()
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> track(vm: T): T {
        createdViewModels.add(vm)
        return vm
    }

    private fun waitForTag(tag: String, useUnmergedTree: Boolean = false) {
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag(tag, useUnmergedTree = useUnmergedTree)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun waitForTagGone(tag: String, useUnmergedTree: Boolean = false) {
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag(tag, useUnmergedTree = useUnmergedTree)
                .fetchSemanticsNodes()
                .isEmpty()
        }
    }

    private fun waitForTagText(tag: String, expected: String, useUnmergedTree: Boolean = true) {
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag(tag, useUnmergedTree = useUnmergedTree)
                    .assertTextContains(expected)
            }.isSuccess
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private class FakeSettings(
        enabled: Boolean = false,
        mode: HydrationTargetMode = HydrationTargetMode.AUTO,
        customTargetMl: Int = 2500,
        trainingExtraMl: Int = 500,
        unit: HydrationVolumeUnit = HydrationVolumeUnit.ML,
        profileSaved: Boolean = true,
        profileSettings: ProfileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30)
    ) : AppSettings {
        private val _hydrationEnabled = MutableStateFlow(enabled)
        override val hydrationEnabled: StateFlow<Boolean> = _hydrationEnabled
        override fun setHydrationEnabled(enabled: Boolean) {
            _hydrationEnabled.value = enabled
        }

        private val _hydrationTargetMode = MutableStateFlow(mode)
        override val hydrationTargetMode: StateFlow<HydrationTargetMode> = _hydrationTargetMode
        override fun setHydrationTargetMode(mode: HydrationTargetMode) {
            _hydrationTargetMode.value = mode
        }

        private val _hydrationCustomTargetMl = MutableStateFlow(customTargetMl)
        override val hydrationCustomTargetMl: StateFlow<Int> = _hydrationCustomTargetMl
        override fun setHydrationCustomTargetMl(targetMl: Int) {
            _hydrationCustomTargetMl.value = AppSettings.normalizeHydrationCustomTargetMl(targetMl)
        }

        private val _hydrationTrainingExtraMl = MutableStateFlow(trainingExtraMl)
        override val hydrationTrainingExtraMl: StateFlow<Int> = _hydrationTrainingExtraMl
        override fun setHydrationTrainingExtraMl(extraMl: Int) {
            _hydrationTrainingExtraMl.value = AppSettings.normalizeHydrationTrainingExtraMl(extraMl)
        }

        private val _hydrationVolumeUnit = MutableStateFlow(unit)
        override val hydrationVolumeUnit: StateFlow<HydrationVolumeUnit> = _hydrationVolumeUnit
        override fun setHydrationVolumeUnit(unit: HydrationVolumeUnit) {
            _hydrationVolumeUnit.value = unit
        }

        private val _profileSettings = MutableStateFlow(profileSettings)
        override val profileSettings: StateFlow<ProfileSettings> = _profileSettings
        override fun updateProfileSettings(settings: ProfileSettings) {
            _profileSettings.value = settings
        }

        private val _profileSaved = MutableStateFlow(profileSaved)
        override val profileSaved: StateFlow<Boolean> = _profileSaved
        override fun setProfileSaved(saved: Boolean) {
            _profileSaved.value = saved
        }

        override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val firstRunDone = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync() = true
        override val calorieTargetKcal = MutableStateFlow<Double?>(2000.0)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class FakeDiaryRepo(initial: List<DiaryEntryEntity> = emptyList()) : DiaryRepository {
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

    private class FakeFoodsRepo(
        private val waterRows: List<FoodNutrientAmount> = emptyList()
    ) : FoodsRepository {
        private val soup = FoodEntity("soup", "Soup", "Meals", "CUSTOM")
        private val macros = FoodMacros(energyKcal = 120.0, proteinG = 5.0, carbsG = 15.0, fatG = 3.0)
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(if (id == "soup") soup else null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> =
            if ("soup" in foodIds) mapOf("soup" to macros) else emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> =
            if ("soup" in foodIds) mapOf("soup" to soup) else emptyMap()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = waterRows
        override suspend fun getNutrientsForFoodIdsByKeys(
            foodIds: List<String>,
            nutrientKeys: Set<String>
        ): List<FoodNutrientAmount> =
            waterRows.filter { it.foodId in foodIds && it.nutrientKey in nutrientKeys }
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class FakeWorkoutRepo(initialSession: WorkoutSessionWithExercises? = null) : WorkoutLogRepository {
        private val sessionFlow = MutableStateFlow(initialSession)
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = sessionFlow
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = sessionFlow.value
        override suspend fun addExerciseToDay(
            date: Long,
            exerciseKey: String,
            exerciseName: String,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ): Long? = null
        override suspend fun updateExercisePlan(
            exerciseId: Long,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ) {}
        override suspend fun deleteExercise(exerciseId: Long) {}
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 1L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun setSessionNote(sessionId: Long, note: String?) {}
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) {}
        override suspend fun deleteWorkout(date: Long) {}
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long) = null
    }

    private class FakeTargetsRepo : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(
            key: String,
            update: (com.example.targets.domain.NutrientTargetSetting) -> com.example.targets.domain.NutrientTargetSetting
        ) {}
        override fun updateMacroSettings(settings: com.example.targets.domain.MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    private fun buildUseCase(
        settings: FakeSettings,
        diaryRepo: DiaryRepository = FakeDiaryRepo(),
        foodsRepo: FoodsRepository = FakeFoodsRepo(),
        workoutRepo: WorkoutLogRepository = FakeWorkoutRepo()
    ): HydrationUseCase = HydrationUseCase(
        appSettings = settings,
        waterLogRepository = waterLogRepo,
        diaryRepository = diaryRepo,
        foodsRepository = foodsRepo,
        referenceValuesRepository = DefaultReferenceValuesRepository(context),
        workoutLogRepository = workoutRepo
    )

    private fun buildDiaryViewModel(
        settings: FakeSettings,
        diaryRepo: DiaryRepository = FakeDiaryRepo(),
        foodsRepo: FoodsRepository = FakeFoodsRepo(),
        workoutRepo: WorkoutLogRepository = FakeWorkoutRepo()
    ): DiaryViewModel = track(
        DiaryViewModel(
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = DefaultReferenceValuesRepository(context),
            nutrientTargetsRepository = FakeTargetsRepo(),
            clock = fixedClock,
            waterLogRepository = waterLogRepo,
            hydrationUseCase = buildUseCase(settings, diaryRepo, foodsRepo, workoutRepo)
        )
    )

    private fun buildDayReportViewModel(
        settings: FakeSettings,
        diaryRepo: DiaryRepository = FakeDiaryRepo(),
        foodsRepo: FoodsRepository = FakeFoodsRepo(),
        workoutRepo: WorkoutLogRepository = FakeWorkoutRepo()
    ): DayReportViewModel = track(
        DayReportViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to todayEpochDay.toString())),
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            appSettings = settings,
            referenceValuesRepository = DefaultReferenceValuesRepository(context),
            nutrientTargetsRepository = FakeTargetsRepo(),
            hydrationUseCase = buildUseCase(settings, diaryRepo, foodsRepo, workoutRepo)
        )
    )

    @Test
    fun diaryCardHiddenWhenDisabled_andShownWhenEnabledInSettings() {
        val settings = FakeSettings(enabled = false)
        val diaryVm = buildDiaryViewModel(settings)

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DiaryScreen(viewModel = diaryVm)
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diary_hydration_card").assertDoesNotExist()

        // Toggling via settings updates Diary card reactively
        val settingsVm = track(SettingsViewModel(appSettings = settings))
        settingsVm.setHydrationEnabled(true)
        waitForTag("diary_hydration_card")

        composeRule.onNodeWithTag("diary_hydration_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("0 ml of 3700 ml")
    }

    @Test
    fun quickAddLogsEntry_showsSnackbar_andUndoDeletesEntry() {
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500
        )
        val diaryVm = buildDiaryViewModel(settings)
        val snackbarHostState = SnackbarHostState()

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        modifier = Modifier.width(412.dp).height(800.dp)
                    ) { innerPadding ->
                        DiaryScreen(
                            viewModel = diaryVm,
                            snackbarHostState = snackbarHostState,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
        waitForTag("hydration_quick_add_250")

        // Quick-add 250 ml
        composeRule.onNodeWithTag("hydration_quick_add_250").performScrollTo().performClick()
        waitForTagText("hydration_progress_text", "250 ml of 2500 ml")
        waitForText("Added 250 ml")

        runBlocking {
            assertEquals(250, waterLogRepo.getTotalMlByDateSync(todayEpochDay))
            assertEquals(1, waterLogRepo.getByDateSync(todayEpochDay).size)
        }
        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("250 ml of 2500 ml")
        composeRule.onNodeWithTag("hydration_remaining_text", useUnmergedTree = true)
            .assertTextContains("2250 ml left")
        composeRule.onNodeWithText("Added 250 ml").assertIsDisplayed()

        // Click Undo action on Snackbar -> deletes entry
        composeRule.onNodeWithText("Undo").performClick()
        waitForTagText("hydration_progress_text", "0 ml of 2500 ml")

        runBlocking {
            assertEquals(0, waterLogRepo.getTotalMlByDateSync(todayEpochDay))
            assertTrue(waterLogRepo.getByDateSync(todayEpochDay).isEmpty())
        }
        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("0 ml of 2500 ml")
    }

    @Test
    fun customDialogRejectsOutOfRange_andPastDateLogsToSelectedEpochDay() {
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500
        )
        val diaryVm = buildDiaryViewModel(settings)

        // Step to yesterday
        diaryVm.previousDay()
        val yesterdayEpochDay = todayEpochDay - 1

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DiaryScreen(viewModel = diaryVm)
                    }
                }
            }
        }
        waitForTag("hydration_add_custom_button")

        composeRule.onNodeWithTag("hydration_add_custom_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Invalid: 0 ml
        composeRule.onNodeWithTag("hydration_custom_amount_input").performTextInput("0")
        composeRule.onNodeWithTag("hydration_custom_amount_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hydration_custom_amount_error", useUnmergedTree = true)
            .assertTextContains("Enter an amount between 1 ml and 10000 ml")

        // Valid: 400 ml -> logs onto yesterday's epochDay with fixedClock.millis()
        composeRule.onNodeWithTag("hydration_custom_amount_input").performTextReplacement("400")
        composeRule.onNodeWithTag("hydration_custom_amount_confirm").performClick()
        waitForTagText("hydration_progress_text", "400 ml of 2500 ml")

        runBlocking {
            val yesterdayEntries = waterLogRepo.getByDateSync(yesterdayEpochDay)
            assertEquals(1, yesterdayEntries.size)
            assertEquals(400, yesterdayEntries.first().amountMl)
            assertEquals(fixedClock.millis(), yesterdayEntries.first().loggedAt)
            assertTrue(waterLogRepo.getByDateSync(todayEpochDay).isEmpty())
        }
    }

    @Test
    fun breakdownSheetShowsFloorAndEstimateNotesOnlyWhenApplicable() {
        // Case A: AUTO + estimate (profileSaved = false) + floor triggered (food water 3000g > half of 3700)
        val diaryEntries = listOf(
            DiaryEntryEntity(
                id = 1L,
                date = todayEpochDay,
                meal = MealType.LUNCH.name,
                foodId = "soup",
                foodName = "Soup",
                grams = 3000.0,
                servingLabel = "100 g",
                servingAmount = 30.0
            )
        )
        val foodsRepo = FakeFoodsRepo(
            waterRows = listOf(FoodNutrientAmount("soup", "water_g", 100.0))
        )
        val settingsEstimateFloor = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            profileSaved = false
        )
        val vmA = buildDiaryViewModel(
            settings = settingsEstimateFloor,
            diaryRepo = FakeDiaryRepo(diaryEntries),
            foodsRepo = foodsRepo
        )

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DiaryScreen(viewModel = vmA)
                    }
                }
            }
        }
        composeRule.waitForIdle()

        waitForTag("diary_hydration_card")
        composeRule.onNodeWithTag("diary_hydration_card").performScrollTo().performClick()
        waitForTag("hydration_log_empty")

        composeRule.onNodeWithTag("hydration_log_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_reference").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_food").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_floor_note").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_estimate_note").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_training").assertDoesNotExist()
        composeRule.onNodeWithTag("hydration_breakdown_custom_note").assertDoesNotExist()
    }

    @Test
    fun breakdownSheetShowsTrainingDayAndDeleteEntry_andCustomNoteInCustomMode() {
        val insertedId = runBlocking {
            waterLogRepo.insert(todayEpochDay, 500, fixedClock.millis())
        }
        val trainingSession = WorkoutSessionWithExercises(
            session = WorkoutSessionEntity(id = 1L, date = todayEpochDay),
            exercises = listOf(
                WorkoutExerciseWithSets(
                    exercise = WorkoutExerciseEntity(
                        id = 10L,
                        sessionId = 1L,
                        exerciseKey = "squat",
                        exerciseName = "Squat",
                        position = 0
                    ),
                    sets = listOf(
                        WorkoutSetEntity(
                            id = 101L,
                            workoutExerciseId = 10L,
                            position = 0,
                            reps = 5,
                            durationSeconds = null
                        )
                    )
                )
            )
        )
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            profileSaved = true,
            trainingExtraMl = 600
        )
        val diaryVm = buildDiaryViewModel(
            settings = settings,
            workoutRepo = FakeWorkoutRepo(trainingSession)
        )

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DiaryScreen(viewModel = diaryVm)
                    }
                }
            }
        }
        waitForTag("diary_hydration_card")

        // Open detail sheet
        composeRule.onNodeWithTag("diary_hydration_card").performScrollTo().performClick()
        waitForTag("hydration_log_entry_$insertedId")

        // Entry & AUTO training-day rows shown; floor and estimate notes hidden
        composeRule.onNodeWithTag("hydration_log_entry_$insertedId").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_reference").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_food").assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_breakdown_training")
            .assertIsDisplayed()
            .assertTextContains("Training day: +600 ml")
        composeRule.onNodeWithTag("hydration_breakdown_floor_note").assertDoesNotExist()
        composeRule.onNodeWithTag("hydration_breakdown_estimate_note").assertDoesNotExist()
        composeRule.onNodeWithTag("hydration_breakdown_custom_note").assertDoesNotExist()

        // Delete button >= 48dp and deletes entry
        val deleteBtnBounds = composeRule.onNodeWithTag("hydration_delete_entry_$insertedId")
            .getUnclippedBoundsInRoot()
        assertTrue((deleteBtnBounds.bottom - deleteBtnBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("hydration_delete_entry_$insertedId").performClick()
        waitForTag("hydration_log_empty")

        runBlocking {
            assertTrue(waterLogRepo.getByDateSync(todayEpochDay).isEmpty())
        }
        composeRule.onNodeWithTag("hydration_log_empty").assertIsDisplayed()

        // Switching to CUSTOM shows custom note instead of AUTO breakdown rows
        settings.setHydrationTargetMode(HydrationTargetMode.CUSTOM)
        waitForTag("hydration_breakdown_custom_note")

        composeRule.onNodeWithTag("hydration_breakdown_custom_note")
            .assertIsDisplayed()
            .assertTextContains("Custom target. Food and training are not added.")
        composeRule.onNodeWithTag("hydration_breakdown_reference").assertDoesNotExist()
        composeRule.onNodeWithTag("hydration_breakdown_food").assertDoesNotExist()
        composeRule.onNodeWithTag("hydration_breakdown_training").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ar")
    fun diaryHydrationCardFitsAt412dpScale1_3Rtl() {
        runBlocking {
            waterLogRepo.insert(todayEpochDay, 2500, fixedClock.millis())
        }
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500
        )
        val diaryVm = buildDiaryViewModel(settings)

        mounted = true
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 1.3f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme {
                    if (showContent.value) {
                        Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                            DiaryScreen(viewModel = diaryVm)
                        }
                    }
                }
            }
        }
        waitForTag("diary_hydration_card")
        waitForTagText("hydration_remaining_text", "تم بلوغ هدف الماء اليومي")

        val cardBounds = composeRule.onNodeWithTag("diary_hydration_card")
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(cardBounds.left >= (-0.5).dp)
        assertTrue(cardBounds.right <= 413.dp)

        fun assertTextNotTruncated(nodeText: String, tag: String? = null) {
            val node = if (tag != null) {
                composeRule.onNodeWithTag(tag, useUnmergedTree = true)
            } else {
                composeRule.onNode(hasText(nodeText), useUnmergedTree = true)
            }
            node.assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("${tag ?: nodeText} left outside card: $bounds vs $cardBounds", bounds.left >= cardBounds.left - 0.5.dp)
            assertTrue("${tag ?: nodeText} right outside card: $bounds vs $cardBounds", bounds.right <= cardBounds.right + 0.5.dp)
            val layouts = mutableListOf<TextLayoutResult>()
            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.firstOrNull()
            assertNotNull("Missing TextLayoutResult for ${tag ?: nodeText}", layout)
            assertFalse("Height overflow for ${tag ?: nodeText}", layout!!.didOverflowHeight)
            assertTrue("Expected <= 2 lines for ${tag ?: nodeText}, got ${layout.lineCount}", layout.lineCount in 1..2)
            for (i in 0 until layout.lineCount) {
                assertFalse("Line $i ellipsized for ${tag ?: nodeText}", layout.isLineEllipsized(i))
                assertTrue(
                    "Line $i width overflow for ${tag ?: nodeText}: ${layout.getLineRight(i) - layout.getLineLeft(i)} > ${layout.size.width}",
                    (layout.getLineRight(i) - layout.getLineLeft(i)) <= layout.size.width + 1f
                )
            }
        }

        // Arabic title, progress text, and goal-reached text render cleanly without truncation
        assertTextNotTruncated("الماء")
        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("2500 مل من 2500 مل")
        assertTextNotTruncated("2500 مل من 2500 مل", tag = "hydration_progress_text")
        composeRule.onNodeWithTag("hydration_remaining_text", useUnmergedTree = true)
            .assertTextContains("تم بلوغ هدف الماء اليومي")
        assertTextNotTruncated("تم بلوغ هدف الماء اليومي", tag = "hydration_remaining_text")

        // All quick-add buttons + custom add button fit within card width with >= 48dp touch height
        for (buttonTag in listOf(
            "hydration_quick_add_250",
            "hydration_quick_add_500",
            "hydration_quick_add_750",
            "hydration_add_custom_button"
        )) {
            val bounds = composeRule.onNodeWithTag(buttonTag)
                .performScrollTo()
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("$buttonTag height < 48dp: $bounds", (bounds.bottom - bounds.top) >= 48.dp)
            assertTrue("$buttonTag left outside card: $bounds vs $cardBounds", bounds.left >= cardBounds.left - 0.5.dp)
            assertTrue("$buttonTag right outside card: $bounds vs $cardBounds", bounds.right <= cardBounds.right + 0.5.dp)
        }
    }

    @Test
    fun dayReportShowsHydrationLineOnFoodDayWhenEnabled() {
        runBlocking {
            waterLogRepo.insert(todayEpochDay, 1200, fixedClock.millis())
        }
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500
        )
        val foodEntries = listOf(
            DiaryEntryEntity(
                id = 2L,
                date = todayEpochDay,
                meal = MealType.BREAKFAST.name,
                foodId = "soup",
                foodName = "Soup",
                grams = 100.0,
                servingLabel = "100 g",
                servingAmount = 1.0
            )
        )
        val vm = buildDayReportViewModel(
            settings = settings,
            diaryRepo = FakeDiaryRepo(foodEntries),
            foodsRepo = FakeFoodsRepo()
        )

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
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

        composeRule.onNodeWithTag("day_report_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("day_report_hydration_line")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Water: 1200 ml of 2500 ml")

        settings.setHydrationEnabled(false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_report_hydration_line").assertDoesNotExist()
    }

    @Test
    fun unitSwitchChangesDisplayedValuesWithoutAlteringStoredMl() {
        runBlocking {
            waterLogRepo.insert(todayEpochDay, 500, fixedClock.millis())
        }
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500,
            unit = HydrationVolumeUnit.ML
        )
        val diaryVm = buildDiaryViewModel(settings)

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DiaryScreen(viewModel = diaryVm)
                    }
                }
            }
        }
        waitForTag("hydration_progress_text", useUnmergedTree = true)

        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("500 ml of 2500 ml")
        composeRule.onNodeWithTag("hydration_quick_add_250").performScrollTo().assertIsDisplayed()

        // Switch unit to FL_OZ
        settings.setHydrationVolumeUnit(HydrationVolumeUnit.FL_OZ)
        waitForTagText("hydration_progress_text", "16.9 fl oz of 84.5 fl oz")

        // Stored ml remains 500
        runBlocking {
            assertEquals(500, waterLogRepo.getTotalMlByDateSync(todayEpochDay))
            assertEquals(500, waterLogRepo.getByDateSync(todayEpochDay).single().amountMl)
        }
        // Displayed values switch to fl oz (500 ml = 16.9 fl oz, 2500 ml = 84.5 fl oz, preset 8 fl oz = 237 ml)
        composeRule.onNodeWithTag("hydration_progress_text", useUnmergedTree = true)
            .assertTextContains("16.9 fl oz of 84.5 fl oz")
        composeRule.onNodeWithTag("hydration_quick_add_237").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsValidationRejectsOutOfRangeCustomTarget_andClampsTrainingExtra_at412dpScale1_3Rtl() {
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            customTargetMl = 2500,
            trainingExtraMl = 500,
            unit = HydrationVolumeUnit.ML
        )
        val settingsVm = track(SettingsViewModel(appSettings = settings))

        mounted = true
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 1.3f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme {
                    if (showContent.value) {
                        Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                            SettingsScreen(
                                viewModel = settingsVm,
                                onNavigateBack = {},
                                onNavigateToProfile = {},
                                onNavigateToTargets = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_hydration_card").performScrollTo().assertIsDisplayed()

        // Touch target & width bounds check at 412dp fontScale 1.3 RTL
        val autoModeBounds = composeRule.onNodeWithTag("settings_hydration_mode_auto")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue((autoModeBounds.bottom - autoModeBounds.top) >= 48.dp)
        assertTrue(autoModeBounds.right <= 413.dp)

        // Training extra clamps 5000 -> 3000 via normalizeHydrationTrainingExtraMl
        composeRule.onNodeWithTag("settings_hydration_extra_input")
            .performScrollTo()
            .performTextReplacement("5000")
        composeRule.waitForIdle()
        assertEquals(3000, settings.hydrationTrainingExtraMl.value)

        // Switch to Custom mode
        composeRule.onNodeWithTag("settings_hydration_mode_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hydration_extra_input").assertDoesNotExist()

        // Enter out-of-range 300 ml -> rejected & error shown
        composeRule.onNodeWithTag("settings_hydration_custom_input")
            .performScrollTo()
            .performTextReplacement("300")
        waitForTag("settings_hydration_custom_error", useUnmergedTree = true)
        composeRule.onNodeWithTag("settings_hydration_custom_error", useUnmergedTree = true)
            .assertTextContains("Enter an amount between 500 ml and 10000 ml")
        assertEquals(2500, settings.hydrationCustomTargetMl.value)

        // Enter valid 3000 ml -> saved and error cleared
        composeRule.onNodeWithTag("settings_hydration_custom_input")
            .performScrollTo()
            .performTextReplacement("3000")
        waitForTagGone("settings_hydration_custom_error", useUnmergedTree = true)
        composeRule.onNodeWithTag("settings_hydration_custom_error", useUnmergedTree = true)
            .assertDoesNotExist()
        assertEquals(3000, settings.hydrationCustomTargetMl.value)
    }

    @Test
    fun dayReportShowsHydrationLineOnEmptyAndFoodDaysWhenEnabled_andHidesWhenDisabled() {
        runBlocking {
            waterLogRepo.insert(todayEpochDay, 750, fixedClock.millis())
        }
        val settings = FakeSettings(
            enabled = true,
            mode = HydrationTargetMode.CUSTOM,
            customTargetMl = 2500
        )
        val diaryRepo = FakeDiaryRepo(emptyList())
        val vmEmpty = buildDayReportViewModel(settings = settings, diaryRepo = diaryRepo)

        mounted = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                if (showContent.value) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        DayReportScreen(
                            viewModel = vmEmpty,
                            onNavigateBack = {},
                            onNavigateToTargets = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Empty day + enabled -> line visible
        composeRule.onNodeWithTag("day_report_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("day_report_hydration_line")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Water: 750 ml of 2500 ml")

        // Disable -> hidden
        settings.setHydrationEnabled(false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_report_hydration_line").assertDoesNotExist()
    }
}
