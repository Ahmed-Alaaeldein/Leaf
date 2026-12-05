package com.example.progress.ui

import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.ActivityExtrasRepository
import com.example.activityextras.data.NoOpActivityExtrasRepository
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.ActivityExtrasDaySummary
import com.example.activityextras.domain.ActivityMetricSlotState
import com.example.activityextras.domain.DistanceSummary
import com.example.activityextras.domain.ExerciseDaySummary
import com.example.activityextras.domain.ExerciseSessionSummary
import com.example.activityextras.domain.ExerciseTypeCategory
import com.example.activityextras.domain.ProgressActivityExtrasUiState
import com.example.activityextras.domain.TotalCaloriesSummary
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.settings.data.AppSettings
import com.example.settings.data.DistanceUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.vitals.data.VitalsDayResult
import com.example.vitals.data.VitalsRepository
import com.example.vitals.domain.HeartRateSummary
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.VitalsDaySummary
import com.example.vitals.domain.VitalsMetricType
import com.example.workoutlog.data.LoggedExerciseSetCount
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityExtrasVmTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        TimeZone.setDefault(originalTimeZone)
    }

    private class FakeSettings(
        vitalsOn: Boolean = false,
        distanceOn: Boolean = true,
        exerciseOn: Boolean = true,
        totalCaloriesOn: Boolean = true
    ) : AppSettings {
        private val _vitalsOn = MutableStateFlow(vitalsOn)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsOn
        override fun setVitalsDataEnabled(enabled: Boolean) {
            _vitalsOn.value = enabled
        }

        private val _distanceOn = MutableStateFlow(distanceOn)
        override val activityDistanceEnabled: StateFlow<Boolean> = _distanceOn
        override fun setActivityDistanceEnabled(enabled: Boolean) {
            _distanceOn.value = enabled
        }

        private val _exerciseOn = MutableStateFlow(exerciseOn)
        override val activityExerciseEnabled: StateFlow<Boolean> = _exerciseOn
        override fun setActivityExerciseEnabled(enabled: Boolean) {
            _exerciseOn.value = enabled
        }

        private val _totalCalOn = MutableStateFlow(totalCaloriesOn)
        override val activityTotalCaloriesEnabled: StateFlow<Boolean> = _totalCalOn
        override fun setActivityTotalCaloriesEnabled(enabled: Boolean) {
            _totalCalOn.value = enabled
        }

        private val _distanceUnit = MutableStateFlow(DistanceUnit.KILOMETERS)
        override val distanceUnit: StateFlow<DistanceUnit> = _distanceUnit
        override fun setDistanceUnit(unit: DistanceUnit) {
            _distanceUnit.value = unit
        }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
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
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class FakeWorkoutLogRepo : WorkoutLogRepository {
        override fun observeExerciseSetCountsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<LoggedExerciseSetCount>> =
            flowOf(emptyList())
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = emptyFlow()
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = null
        override suspend fun addExerciseToDay(date: Long, exerciseKey: String, exerciseName: String, planSets: Int?, planReps: Int?, planWeightKg: Double?, planDurationSeconds: Int?): Long? = null
        override suspend fun updateExercisePlan(exerciseId: Long, planSets: Int?, planReps: Int?, planWeightKg: Double?, planDurationSeconds: Int?) {}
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
        override suspend fun getAllExerciseMuscles(): List<ExerciseMuscleEntity> = emptyList()
        override fun getExercisesFiltered(query: String, source: String, muscle: String, equipment: String, regionMuscles: List<String>, includeSecondary: Boolean): Flow<List<ExerciseListItem>> = emptyFlow()
        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = emptyFlow()
        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = emptyFlow()
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 0
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    private class FakeActivityRepo(
        private val handler: suspend (Long, Boolean) -> ActivityExtrasDayResult
    ) : ActivityExtrasRepository {
        val calls = mutableListOf<Pair<Long, Boolean>>()
        override suspend fun activityForDay(epochDay: Long, forceRefresh: Boolean): ActivityExtrasDayResult {
            calls += epochDay to forceRefresh
            return handler(epochDay, forceRefresh)
        }
    }

    private class FakeVitalsRepo(
        private val handler: suspend (Long, Boolean) -> VitalsDayResult
    ) : VitalsRepository {
        override suspend fun vitalsForDay(epochDay: Long, forceRefresh: Boolean): VitalsDayResult =
            handler(epochDay, forceRefresh)
    }

    private fun loadedActivity(
        distanceMeters: Double? = 5000.0,
        totalCalories: Double? = 2100.0,
        granted: Set<ActivityExtraMetric> = ActivityExtraMetric.entries.toSet()
    ): ActivityExtrasDayResult.Loaded {
        val sStart = Instant.parse("2026-06-15T17:45:00Z")
        val sEnd = Instant.parse("2026-06-15T18:30:00Z")
        return ActivityExtrasDayResult.Loaded(
            summary = ActivityExtrasDaySummary(
                distance = distanceMeters?.let { DistanceSummary(it, listOf("com.garmin.android.apps.connectmobile")) },
                exercise = ExerciseDaySummary(
                    sessions = listOf(
                        ExerciseSessionSummary(sStart, sEnd, 45L, ExerciseTypeCategory.RUNNING, "Evening Run", "com.garmin.android.apps.connectmobile")
                    ),
                    sourcePackage = "com.garmin.android.apps.connectmobile",
                    otherSourcesHidden = false,
                    truncated = false
                ),
                totalCalories = totalCalories?.let { TotalCaloriesSummary(it, listOf("com.garmin.android.apps.connectmobile")) }
            ),
            grantedMetrics = granted,
            missingMetrics = ActivityExtraMetric.entries.toSet() - granted,
            readAt = Instant.parse("2026-06-15T19:00:00Z")
        )
    }

    @Test
    fun allThreeSwitchesOffEmitsHiddenZeroRepoCalls() = runTest {
        val settings = FakeSettings(distanceOn = false, exerciseOn = false, totalCaloriesOn = false)
        val repo = FakeActivityRepo { _, _ -> loadedActivity() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        assertEquals(ProgressActivityExtrasUiState.Hidden, vm.activityExtrasState.value)
        assertTrue(repo.calls.isEmpty())
        job.cancel()
    }

    @Test
    fun sharedDateNavMovesVitalsAndActivityTogether() = runTest {
        val settings = FakeSettings(vitalsOn = true)
        val t = Instant.parse("2026-06-15T08:00:00Z")
        val vitalsRepo = FakeVitalsRepo { _, _ ->
            VitalsDayResult.Loaded(
                summary = VitalsDaySummary(heartRate = HeartRateSummary(64L, t, 50L, 120L, 66L, 10L, "com.mi.health", false, false)),
                grantedMetrics = setOf(VitalsMetricType.HEART_RATE),
                missingMetrics = emptySet(),
                readAt = t
            )
        }
        val activityRepo = FakeActivityRepo { _, _ -> loadedActivity() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo
        )
        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        assertEquals(20_650L, (vm.vitalsState.value as ProgressVitalsUiState.Content).selectedEpochDay)
        assertEquals(20_650L, (vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content).selectedEpochDay)

        vm.onVitalsPreviousDay()
        advanceUntilIdle()
        assertEquals(20_649L, (vm.vitalsState.value as ProgressVitalsUiState.Content).selectedEpochDay)
        assertEquals(20_649L, (vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content).selectedEpochDay)

        vm.onActivityNextDay()
        advanceUntilIdle()
        assertEquals(20_650L, (vm.vitalsState.value as ProgressVitalsUiState.Content).selectedEpochDay)
        assertEquals(20_650L, (vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content).selectedEpochDay)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun disablingDistanceAndCaloriesKeepsSessions() = runTest {
        val settings = FakeSettings(distanceOn = false, exerciseOn = true, totalCaloriesOn = false)
        val repo = FakeActivityRepo { _, _ -> loadedActivity() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        val content = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        assertNull(content.distance)
        assertNull(content.totalCalories)
        assertTrue(content.exercise is ActivityMetricSlotState.Available)
        job.cancel()
    }

    @Test
    fun timeFormatToggle12hAnd24hUpdatesSessions() = runTest {
        var is24h = false
        val settings = FakeSettings()
        val repo = FakeActivityRepo { _, _ -> loadedActivity() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo,
            is24HourProvider = { is24h }
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        val c12 = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        val time12 = (c12.exercise as ActivityMetricSlotState.Available).data.sessions.first().startTimeFormatted
        assertEquals("5:45 PM", time12)

        is24h = true
        vm.onScreenResumed()
        advanceUntilIdle()
        val c24 = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        val time24 = (c24.exercise as ActivityMetricSlotState.Available).data.sessions.first().startTimeFormatted
        assertEquals("17:45", time24)
        job.cancel()
    }

    @Test
    fun partialGrantShowsPerMetricPermissionNeeded() = runTest {
        val settings = FakeSettings()
        val repo = FakeActivityRepo { _, _ ->
            loadedActivity(
                distanceMeters = null,
                granted = setOf(ActivityExtraMetric.EXERCISE, ActivityExtraMetric.TOTAL_CALORIES)
            )
        }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        val content = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        assertEquals(ActivityMetricSlotState.PermissionNeeded, content.distance)
        assertTrue(content.exercise is ActivityMetricSlotState.Available)
        assertTrue(content.totalCalories is ActivityMetricSlotState.Available)
        job.cancel()
    }

    @Test
    fun zeroDistanceMapsToNoDataWhileSessionsShow() = runTest {
        val settings = FakeSettings()
        val repo = FakeActivityRepo { _, _ ->
            loadedActivity(distanceMeters = null, totalCalories = null)
        }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        val content = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        assertEquals(ActivityMetricSlotState.NoData, content.distance)
        assertEquals(ActivityMetricSlotState.NoData, content.totalCalories)
        assertTrue(content.exercise is ActivityMetricSlotState.Available)
        job.cancel()
    }

    @Test
    fun midnightRolloverFollowsTodayOrKeepsPinnedDay() = runTest {
        var clockDay = 20_650L
        val settings = FakeSettings()
        val repo = FakeActivityRepo { _, _ -> loadedActivity() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { clockDay },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        clockDay = 20_651L
        vm.onScreenResumed()
        advanceUntilIdle()
        assertEquals(20_651L, (vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content).selectedEpochDay)

        vm.onActivityPreviousDay()
        advanceUntilIdle()
        assertEquals(20_650L, (vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content).selectedEpochDay)

        clockDay = 20_652L
        vm.onScreenResumed()
        advanceUntilIdle()
        val pinned = vm.activityExtrasState.value as ProgressActivityExtrasUiState.Content
        assertEquals(20_650L, pinned.selectedEpochDay)
        assertEquals(20_652L, pinned.todayEpochDay)
        job.cancel()
    }

    @Test
    fun retryForcesRefreshAndCancellationNotSwallowed() = runTest {
        val settings = FakeSettings()
        var mode = "error"
        val repo = FakeActivityRepo { _, _ ->
            when (mode) {
                "error" -> ActivityExtrasDayResult.Error
                "cancel" -> throw CancellationException("cancel")
                else -> loadedActivity()
            }
        }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            activityExtrasRepository = repo
        )
        val job = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.activityExtrasState.value is ProgressActivityExtrasUiState.Error)
        mode = "ok"
        vm.onActivityRetry()
        advanceUntilIdle()
        assertTrue(vm.activityExtrasState.value is ProgressActivityExtrasUiState.Content)
        assertEquals(true, repo.calls[1].second)

        mode = "cancel"
        vm.onActivityRetry()
        advanceUntilIdle()
        assertFalse(vm.activityExtrasState.value is ProgressActivityExtrasUiState.Error)
        assertTrue(vm.activityExtrasState.value is ProgressActivityExtrasUiState.Loading)
        job.cancel()
    }
}
