package com.example.workouts.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.workoutlog.data.LoggedExerciseSetHistory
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseRecordsLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private var mountedVm: ExerciseDetailViewModel? = null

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

    private class FakeSettings(weightUnit: WeightUnit = WeightUnit.KG) : AppSettings {
        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = MutableStateFlow(TrackerEnergyMode.EXTRA_ROOM)
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}
        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(
            ProfileSettings(
                sex = Sex.MALE,
                ageYears = 30,
                heightCm = 175.0,
                weightKg = 75.0,
                activityLevel = ActivityLevel.NO_ACTIVITY,
                weightUnit = weightUnit
            )
        )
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

    private class FakeExerciseRepo : ExerciseRepository {
        private val exercise = ExerciseRecordEntity(
            key = "gifset:bench",
            source = "gifset",
            sourceId = "bench",
            name = "Barbell Bench Press",
            nameSearch = "barbell bench press",
            equipment = "barbell",
            equipmentRaw = "barbell",
            category = "strength",
            level = "intermediate",
            bodyPart = "chest",
            force = "push",
            mechanic = "compound",
            instructions = "[\"Press the barbell upward.\"]",
            mediaType = "NONE"
        )

        override fun getExercisesFiltered(
            query: String,
            source: String,
            muscle: String,
            equipment: String,
            regionMuscles: List<String>,
            includeSecondary: Boolean
        ): Flow<List<ExerciseListItem>> = emptyFlow()

        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = emptyFlow()
        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? =
            if (key == exercise.key) exercise else null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 1
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    private class FakeWorkoutLogRepo(
        private val history: List<LoggedExerciseSetHistory>
    ) : WorkoutLogRepository {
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
        ) {}
        override suspend fun deleteExercise(exerciseId: Long) {}
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun setSessionNote(sessionId: Long, note: String?) {}
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) {}
        override suspend fun deleteWorkout(date: Long) {}
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
        override fun observeSetHistoryForExercise(exerciseKey: String): Flow<List<LoggedExerciseSetHistory>> =
            flowOf(history.filter { it.exerciseKey == exerciseKey })
    }

    private fun mountDetail(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float,
        history: List<LoggedExerciseSetHistory>
    ) {
        val vm = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "gifset:bench")),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(WeightUnit.KG),
            ioDispatcher = Dispatchers.Unconfined,
            workoutLogRepository = FakeWorkoutLogRepo(history)
        )
        mountedVm = vm
        mounted = true
        composeRule.setContent {
            if (showContent.value) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    WorkoutFitnessTheme {
                        Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                            ExerciseDetailScreen(
                                viewModel = vm,
                                onNavigateBack = {},
                                ioDispatcher = Dispatchers.Unconfined
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitUntil(3_000L) { vm.uiState.value is ExerciseDetailUiState.Success }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun recordsCardHiddenWithoutHistory() {
        mountDetail(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            history = emptyList()
        )
        composeRule.onNodeWithTag("exercise_detail_metadata_card", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_records_card", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun recordsCardShownWithHistory() {
        mountDetail(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 1.0f,
            history = listOf(
                LoggedExerciseSetHistory(
                    setId = 1L,
                    exerciseKey = "gifset:bench",
                    date = 20600L,
                    weightKg = 100.0,
                    reps = 5,
                    setPosition = 0,
                    setCreatedAt = 100L
                )
            )
        )
        composeRule.onNodeWithTag("exercise_records_card", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_record_heaviest", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_record_e1rm", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_record_volume", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_record_bodyweight_reps", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun portrait320dpScale2WrapsWithoutClipping() {
        mountDetail(
            widthDp = 320.dp,
            heightDp = 640.dp,
            fontScale = 2.0f,
            history = listOf(
                LoggedExerciseSetHistory(
                    setId = 1L,
                    exerciseKey = "gifset:bench",
                    date = 20600L,
                    weightKg = 105.0,
                    reps = 8,
                    setPosition = 0,
                    setCreatedAt = 100L
                ),
                LoggedExerciseSetHistory(
                    setId = 2L,
                    exerciseKey = "gifset:bench",
                    date = 20601L,
                    weightKg = 0.0,
                    reps = 15,
                    setPosition = 1,
                    setCreatedAt = 200L
                )
            )
        )
        composeRule.onNodeWithTag("exercise_records_card", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        val cardBounds = composeRule.onNodeWithTag("exercise_records_card", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue("exercise_records_card right clipped at 320dp: $cardBounds", cardBounds.right <= 321.dp)
        assertTrue("exercise_records_card left clipped at 320dp: $cardBounds", cardBounds.left >= (-1).dp)
        assertTrue("exercise_records_card collapsed at 320dp: $cardBounds", cardBounds.bottom > cardBounds.top)

        composeRule.onNodeWithTag("exercise_record_bodyweight_reps", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
