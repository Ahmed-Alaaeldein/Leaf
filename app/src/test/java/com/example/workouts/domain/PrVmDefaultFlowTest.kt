package com.example.workouts.domain

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutExerciseWithSets
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workoutlog.data.WorkoutSetEntity
import com.example.workoutlog.ui.WorkoutViewModel
import com.example.workouts.data.ExerciseListItem
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.data.ExerciseMuscleEntity
import com.example.workouts.data.ExercisePackMetaEntity
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.data.FilterOption
import com.example.workouts.data.ImportReport
import com.example.workouts.data.SourceFilterOption
import com.example.workouts.ui.ExerciseDetailUiState
import com.example.workouts.ui.ExerciseDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrVmDefaultFlowTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSettings : AppSettings {
        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
        override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = MutableStateFlow(TrackerEnergyMode.EXTRA_ROOM)
        override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}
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

    /**
     * Intentionally does NOT override observeSetHistoryForExercise so it exercises the
     * interface default flowOf(emptyList()) on WorkoutLogRepository.
     */
    private class DefaultHistoryRepo(
        private val session: WorkoutSessionWithExercises?
    ) : WorkoutLogRepository {
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = flowOf(session)
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = session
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
    }

    private class FakeExerciseRepo : ExerciseRepository {
        private val entity = ExerciseRecordEntity(
            key = "gifset:bench",
            source = "gifset",
            sourceId = "bench",
            name = "Bench Press",
            nameSearch = "bench press",
            equipment = "barbell",
            equipmentRaw = "barbell",
            category = "strength",
            level = "intermediate",
            bodyPart = "chest",
            force = "push",
            mechanic = "compound",
            instructions = "",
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
            if (key == entity.key) entity else null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 1
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    @Test
    fun workoutVmEmitsWithDefaultHistoryRepo() = runTest(testDispatcher) {
        val epochDay = 20600L
        val session = WorkoutSessionWithExercises(
            session = WorkoutSessionEntity(id = 1L, date = epochDay, createdAt = 100L),
            exercises = listOf(
                WorkoutExerciseWithSets(
                    exercise = WorkoutExerciseEntity(
                        id = 10L,
                        sessionId = 1L,
                        exerciseKey = "gifset:bench",
                        exerciseName = "Bench Press",
                        position = 0
                    ),
                    sets = listOf(
                        WorkoutSetEntity(
                            id = 100L,
                            workoutExerciseId = 10L,
                            position = 0,
                            weightKg = 100.0,
                            reps = 5,
                            durationSeconds = null,
                            createdAt = 100L
                        )
                    )
                )
            )
        )
        val viewModel = WorkoutViewModel(
            savedStateHandle = SavedStateHandle(mapOf("epochDay" to epochDay)),
            workoutLogRepository = DefaultHistoryRepo(session),
            appSettings = FakeSettings(),
            ioDispatcher = testDispatcher
        )

        val state = viewModel.uiState.first { it.isInitialized }
        assertEquals(1, state.exercises.size)
        assertEquals(1, state.exercises[0].sets.size)
        assertTrue(state.exercises[0].prBadges.isEmpty())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun exerciseDetailVmEmitsWithDefaultHistoryRepo() = runTest(testDispatcher) {
        val viewModel = ExerciseDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("key" to "gifset:bench")),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            ioDispatcher = testDispatcher,
            workoutLogRepository = DefaultHistoryRepo(session = null)
        )

        val state = viewModel.uiState.first { it !is ExerciseDetailUiState.Loading }
        assertTrue("Expected Success state, got $state", state is ExerciseDetailUiState.Success)
        val success = state as ExerciseDetailUiState.Success
        assertTrue(success.personalRecords.isEmpty)
        assertNull(success.progressChart)
        assertNull(success.progressChartScale)
        viewModel.viewModelScope.cancel()
    }
}
