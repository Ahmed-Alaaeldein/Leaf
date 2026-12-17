package com.example.export.ui

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.export.domain.ExportAvailability
import com.example.export.domain.ExportDataGatherer
import com.example.export.domain.ExportDatasetType
import com.example.export.domain.ExportDatePreset
import com.example.export.domain.ExportDateRange
import com.example.export.domain.ExportOutcome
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
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.ThemeMode
import com.example.targets.data.DefaultNutrientTargetsRepository
import com.example.targets.data.DefaultReferenceValuesRepository
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workouts.data.ExerciseListItem
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.data.ExerciseMuscleEntity
import com.example.workouts.data.ExercisePackMetaEntity
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.data.FilterOption
import com.example.workouts.data.ImportReport
import com.example.workouts.data.SourceFilterOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class WeightLogExportUiAndVmTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var application: Application
    private val fixedToday = LocalDate.of(2026, 3, 15)
    private val fixedClock = Clock.fixed(
        fixedToday.atTime(10, 0).toInstant(ZoneOffset.UTC),
        ZoneOffset.UTC
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        application = ApplicationProvider.getApplicationContext()
        application.getSharedPreferences("app_settings", Application.MODE_PRIVATE).edit().clear().commit()
        application.getSharedPreferences("nutrient_targets", Application.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `ExportViewModel enables WEIGHT_LOG when weight entries exist, resolves ALL_TIME, and exports BOM CSV`() =
        runTest(dispatcher) {
            val d1 = LocalDate.of(2026, 1, 5)
            val d2 = LocalDate.of(2026, 3, 1)
            val entries = listOf(
                WeightEntryEntity(
                    id = 1L,
                    date = d1.toEpochDay(),
                    weightKg = 82.0,
                    note = "start",
                    createdAt = d1.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
                ),
                WeightEntryEntity(
                    id = 2L,
                    date = d2.toEpochDay(),
                    weightKg = 80.5,
                    note = null,
                    createdAt = d2.atTime(7, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
                )
            )
            val buffer = ByteArrayOutputStream()
            val sink = object : ExportSinkOpener {
                override fun resolveDisplayName(uri: Uri, fallbackFileName: String): String = fallbackFileName
                override fun openOutputStream(uri: Uri): OutputStream = buffer
                override fun deletePartialFile(uri: Uri): Boolean = true
            }
            val vm = createViewModel(entries = entries, sinkOpener = sink)
            runCurrent()

            assertTrue(vm.uiState.value.canExport(ExportDatasetType.WEIGHT_LOG))
            assertEquals(1, vm.uiState.value.availability.weightEntryCount)

            vm.selectPreset(ExportDatePreset.ALL_TIME)
            advanceUntilIdle()

            assertEquals(d1, vm.uiState.value.effectiveRange.startDate)
            assertEquals(fixedToday, vm.uiState.value.effectiveRange.endDate)
            assertEquals(2, vm.uiState.value.availability.weightEntryCount)

            val request = vm.prepareExport(ExportDatasetType.WEIGHT_LOG)
            assertNotNull(request)
            assertEquals("weight_log_2026-01-05_2026-03-15.csv", request!!.suggestedFileName)

            vm.onDocumentCreated(Uri.parse("content://test/weight.csv"))
            advanceUntilIdle()

            val outcome = vm.uiState.value.lastOutcome as ExportOutcome.Success
            assertEquals(ExportDatasetType.WEIGHT_LOG, outcome.datasetType)
            assertEquals(2, outcome.exportedRows)

            val text = String(buffer.toByteArray().copyOfRange(3, buffer.size()), StandardCharsets.UTF_8)
            assertTrue(text.startsWith("date,time,weight_kg,weight_lb,source,note\r\n"))
            assertTrue(text.contains("2026-03-01,07:30,80.50,177.47,,\r\n"))
        }

    @Test
    fun `ExportViewModel disables WEIGHT_LOG when weight entries are empty in range`() = runTest(dispatcher) {
        val vm = createViewModel(entries = emptyList())
        runCurrent()

        assertFalse(vm.uiState.value.canExport(ExportDatasetType.WEIGHT_LOG))
        assertEquals(0, vm.uiState.value.availability.weightEntryCount)
        assertNull(vm.prepareExport(ExportDatasetType.WEIGHT_LOG))
    }

    @Test
    fun `ExportScreenContent renders weight log card cleanly at 320dp fontScale 2_0 and triggers export click`() {
        var clickedDataset: ExportDatasetType? = null
        val state = ExportUiState(
            selectedPreset = ExportDatePreset.LAST_30_DAYS,
            customStartDate = fixedToday.minusDays(29),
            customEndDate = fixedToday,
            effectiveRange = ExportDateRange(fixedToday.minusDays(29), fixedToday),
            availability = ExportAvailability(weightEntryCount = 4, isLoading = false)
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f)
            ) {
                WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                    Box(modifier = Modifier.size(width = 320.dp, height = 800.dp)) {
                        ExportScreenContent(
                            uiState = state,
                            onNavigateBack = {},
                            onSelectPreset = {},
                            onCustomStartSelected = {},
                            onCustomEndSelected = {},
                            onIncludeEmptyDaysChanged = {},
                            onExportClick = { clickedDataset = it },
                            onCancelExport = {},
                            onDismissOutcome = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("export_empty_range_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("export_weight_log_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_weight_log_count_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_weight_log_note").performScrollTo().assertIsDisplayed()

        val buttonBounds = composeRule.onNodeWithTag("export_weight_log_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .getUnclippedBoundsInRoot()
        assertTrue(buttonBounds.right <= 321.dp)
        assertTrue(buttonBounds.left >= (-1).dp)
        assertTrue((buttonBounds.bottom - buttonBounds.top) >= 47.dp)

        composeRule.onNodeWithTag("export_weight_log_button").performClick()
        assertEquals(ExportDatasetType.WEIGHT_LOG, clickedDataset)
    }

    @Test
    fun `ExportScreenContent disables weight log button and shows empty notice when all datasets are empty`() {
        val emptyState = ExportUiState(
            selectedPreset = ExportDatePreset.LAST_30_DAYS,
            customStartDate = fixedToday.minusDays(29),
            customEndDate = fixedToday,
            effectiveRange = ExportDateRange(fixedToday.minusDays(29), fixedToday),
            availability = ExportAvailability(isLoading = false)
        )

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.size(width = 360.dp, height = 800.dp)) {
                    ExportScreenContent(
                        uiState = emptyState,
                        onNavigateBack = {},
                        onSelectPreset = {},
                        onCustomStartSelected = {},
                        onCustomEndSelected = {},
                        onIncludeEmptyDaysChanged = {},
                        onExportClick = {},
                        onCancelExport = {},
                        onDismissOutcome = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("export_empty_range_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_weight_log_button").performScrollTo().assertIsNotEnabled()
    }

    private fun createViewModel(
        entries: List<WeightEntryEntity>,
        sinkOpener: ExportSinkOpener = object : ExportSinkOpener {
            override fun resolveDisplayName(uri: Uri, fallbackFileName: String) = fallbackFileName
            override fun openOutputStream(uri: Uri): OutputStream? = null
            override fun deletePartialFile(uri: Uri) = true
        }
    ): ExportViewModel {
        val settings: AppSettings = DefaultAppSettings(application)
        val gatherer = ExportDataGatherer(
            diaryRepository = StubDiaryRepo(),
            foodsRepository = StubFoodsRepo(),
            workoutLogRepository = StubWorkoutLogRepo(),
            exerciseRepository = StubExerciseRepo(),
            appSettings = settings,
            referenceValuesRepository = DefaultReferenceValuesRepository(application),
            nutrientTargetsRepository = DefaultNutrientTargetsRepository(application),
            clock = fixedClock,
            ioDispatcher = dispatcher,
            weightEntryRepository = InMemoryWeightRepo(entries)
        )
        return ExportViewModel(
            application = application,
            gatherer = gatherer,
            clock = fixedClock,
            sinkOpener = sinkOpener,
            ioDispatcher = dispatcher
        )
    }

    private class InMemoryWeightRepo(
        private val entries: List<WeightEntryEntity>
    ) : WeightEntryRepository {
        override fun observeLatest(): Flow<WeightEntryEntity?> = flowOf(entries.maxByOrNull { it.date })
        override fun observeAllAsc(): Flow<List<WeightEntryEntity>> = flowOf(entries.sortedBy { it.date })
        override fun observeAllDesc(): Flow<List<WeightEntryEntity>> = flowOf(entries.sortedByDescending { it.date })
        override suspend fun getAllAscSync(): List<WeightEntryEntity> = entries.sortedBy { it.date }
        override suspend fun getById(id: Long): WeightEntryEntity? = entries.firstOrNull { it.id == id }
        override suspend fun getByDate(epochDay: Long): WeightEntryEntity? = entries.firstOrNull { it.date == epochDay }
        override suspend fun getLatestSync(): WeightEntryEntity? = entries.maxByOrNull { it.date }
        override suspend fun upsertByDate(date: Long, weightKg: Double, note: String?, createdAt: Long): Long = 0L
        override suspend fun updateWeightAndNote(id: Long, weightKg: Double, note: String?): Boolean = false
        override suspend fun restoreIfDateVacant(entry: WeightEntryEntity): Boolean = false
        override suspend fun deleteById(id: Long) = Unit
    }

    private class StubDiaryRepo : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = emptyFlow()
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = emptyFlow()
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = emptyFlow()
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 0L
        override suspend fun updateEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntry(entry: DiaryEntryEntity) = Unit
        override suspend fun deleteEntryById(id: Long) = Unit
        override suspend fun countEntriesForFood(foodId: String): Int = 0
    }

    private class StubFoodsRepo : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = emptyMap()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = emptyList()
        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() = Unit
        override suspend fun seedIfEmpty() = Unit
    }

    private class StubWorkoutLogRepo : WorkoutLogRepository {
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = flowOf(null)
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = null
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
        ) = Unit
        override suspend fun deleteExercise(exerciseId: Long) = Unit
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) = Unit
        override suspend fun deleteSet(setId: Long) = Unit
        override suspend fun setSessionNote(sessionId: Long, note: String?) = Unit
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) = Unit
        override suspend fun deleteWorkout(date: Long) = Unit
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
    }

    private class StubExerciseRepo : ExerciseRepository {
        override fun getExercisesFiltered(
            query: String,
            source: String,
            muscle: String,
            equipment: String,
            regionMuscles: List<String>,
            includeSecondary: Boolean
        ): Flow<List<ExerciseListItem>> = flowOf(emptyList())
        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = flowOf(emptyList())
        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 0
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }
}
