package com.example.progress.ui

import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.ActivityExtrasRepository
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.ActivityExtrasDaySummary
import com.example.activityextras.domain.DistanceSummary
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressResumeThrottleTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class MutableClock(
        private var currentInstant: Instant
    ) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = currentInstant
        fun advanceSeconds(seconds: Long) {
            currentInstant = currentInstant.plusSeconds(seconds)
        }
    }

    private class FakeSettings : AppSettings {
        private val _vitalsEnabled = MutableStateFlow(true)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsEnabled
        override fun setVitalsDataEnabled(enabled: Boolean) { _vitalsEnabled.value = enabled }

        override val activityDistanceEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override val activityExerciseEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override val activityTotalCaloriesEnabled: StateFlow<Boolean> = MutableStateFlow(false)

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
        var collectionCount: Int = 0
        override fun observeExerciseSetCountsInRange(
            startEpochDay: Long,
            endEpochDay: Long
        ): Flow<List<LoggedExerciseSetCount>> = kotlinx.coroutines.flow.flow {
            collectionCount += 1
            emit(listOf(LoggedExerciseSetCount("barbell_bench_press", "Bench Press", 4)))
            kotlinx.coroutines.awaitCancellation()
        }

        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = emptyFlow()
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
    }

    private class FakeExerciseRepo : ExerciseRepository {
        override suspend fun getAllExerciseMuscles(): List<ExerciseMuscleEntity> =
            listOf(ExerciseMuscleEntity("barbell_bench_press", "CHEST", "PRIMARY"))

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
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = null
        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> = emptyList()
        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> = emptyList()
        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? = null
        override suspend fun getExerciseCount(): Int = 1
        override suspend fun importAllPacks(): List<ImportReport> = emptyList()
    }

    private class FakeVitalsRepo(
        private val provider: () -> VitalsDayResult
    ) : VitalsRepository {
        val calls = mutableListOf<Pair<Long, Boolean>>()
        override suspend fun vitalsForDay(epochDay: Long, forceRefresh: Boolean): VitalsDayResult {
            calls += epochDay to forceRefresh
            return provider()
        }
    }

    private class FakeActivityRepo(
        private val provider: () -> ActivityExtrasDayResult
    ) : ActivityExtrasRepository {
        val calls = mutableListOf<Pair<Long, Boolean>>()
        override suspend fun activityForDay(epochDay: Long, forceRefresh: Boolean): ActivityExtrasDayResult {
            calls += epochDay to forceRefresh
            return provider()
        }
    }

    private class FakeGateway(
        var granted: Set<String>
    ) : HealthConnectGateway {
        override fun stepsPermission(): String = "steps"
        override fun activeCaloriesPermission(): String = "active_cal"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> {
            throw UnsupportedOperationException("Not needed in unit test")
        }
        override fun createHealthConnectSettingsIntent(): Intent {
            throw UnsupportedOperationException("Not needed in unit test")
        }
        override suspend fun getAvailability(): HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
        override suspend fun getGrantedPermissions(): Set<String> = granted
        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            HealthConnectTodayTotals(0L, 0.0, emptyList(), startTime)
    }

    private fun loadedVitals(
        granted: Set<VitalsMetricType> = setOf(VitalsMetricType.HEART_RATE)
    ): VitalsDayResult.Loaded {
        val t = Instant.parse("2026-06-15T08:00:00Z")
        return VitalsDayResult.Loaded(
            summary = VitalsDaySummary(
                heartRate = HeartRateSummary(62L, t, 50L, 120L, 64L, 10L, "com.mi.health", false, false)
            ),
            grantedMetrics = granted,
            missingMetrics = emptySet(),
            readAt = t
        )
    }

    private fun loadedActivity(
        granted: Set<ActivityExtraMetric> = setOf(ActivityExtraMetric.DISTANCE)
    ): ActivityExtrasDayResult.Loaded = ActivityExtrasDayResult.Loaded(
        summary = ActivityExtrasDaySummary(
            distance = if (ActivityExtraMetric.DISTANCE in granted) {
                DistanceSummary(4200.0, listOf("com.garmin.android.apps.connectmobile"))
            } else {
                null
            }
        ),
        grantedMetrics = granted,
        missingMetrics = setOf(ActivityExtraMetric.DISTANCE) - granted,
        readAt = Instant.parse("2026-06-15T08:00:00Z")
    )

    @Test
    fun stateRetainedWithin5sOfLeaving() = runTest(testDispatcher) {
        val workoutRepo = FakeWorkoutLogRepo()
        val vm = ProgressViewModel(
            workoutLogRepository = workoutRepo,
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher
        )

        val job1 = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(1, workoutRepo.collectionCount)

        // User switches away from Progress; collector cancels, WhileSubscribed(5_000L) keeps upstream alive
        job1.cancel()
        advanceTimeBy(3_000L)
        runCurrent()

        val job2 = launch { vm.uiState.collect {} }
        advanceTimeBy(10L)
        runCurrent()
        assertFalse("State must remain loaded without flashing isLoading", vm.uiState.value.isLoading)
        assertEquals("Upstream DB flow must not restart within 5s window", 1, workoutRepo.collectionCount)

        // After leaving for >= 5s, upstream stops and a later visit re-subscribes cleanly
        job2.cancel()
        advanceTimeBy(5_500L)
        runCurrent()
        val job3 = launch { vm.uiState.collect {} }
        advanceTimeBy(10L)
        runCurrent()
        assertEquals(2, workoutRepo.collectionCount)
        job3.cancel()
    }

    @Test
    fun skipsRefreshWithin60sSameDayAndPerms() = runTest(testDispatcher) {
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeGateway(granted = setOf("android.permission.health.READ_HEART_RATE", "android.permission.health.READ_DISTANCE"))
        val vitalsRepo = FakeVitalsRepo { loadedVitals() }
        val activityRepo = FakeActivityRepo { loadedActivity() }

        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo,
            healthConnectGateway = gateway,
            clock = clock
        )

        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()
        assertEquals(1, vitalsRepo.calls.size)
        assertEquals(1, activityRepo.calls.size)

        clock.advanceSeconds(30L)
        vm.onScreenResumed()
        advanceUntilIdle()

        assertEquals("Vitals refresh must be skipped within 60s", 1, vitalsRepo.calls.size)
        assertEquals("Activity refresh must be skipped within 60s", 1, activityRepo.calls.size)
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Content)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun refreshesAfter60sElapsed() = runTest(testDispatcher) {
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeGateway(granted = setOf("perm_a"))
        val vitalsRepo = FakeVitalsRepo { loadedVitals() }
        val activityRepo = FakeActivityRepo { loadedActivity() }

        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo,
            healthConnectGateway = gateway,
            clock = clock
        )

        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()
        assertEquals(1, vitalsRepo.calls.size)
        assertEquals(1, activityRepo.calls.size)

        clock.advanceSeconds(60L)
        vm.onScreenResumed()
        advanceUntilIdle()

        assertEquals(2, vitalsRepo.calls.size)
        assertEquals(2, activityRepo.calls.size)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun refreshesOnDayChangeWithin60s() = runTest(testDispatcher) {
        val clock = MutableClock(Instant.parse("2026-06-15T23:59:50Z"))
        var epochDay = 20_650L
        val gateway = FakeGateway(granted = setOf("perm_a"))
        val vitalsRepo = FakeVitalsRepo { loadedVitals() }
        val activityRepo = FakeActivityRepo { loadedActivity() }

        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { epochDay },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo,
            healthConnectGateway = gateway,
            clock = clock
        )

        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()
        assertEquals(1, vitalsRepo.calls.size)
        assertEquals(1, activityRepo.calls.size)

        clock.advanceSeconds(15L)
        epochDay = 20_651L
        vm.onScreenResumed()
        advanceUntilIdle()

        assertEquals(2, vitalsRepo.calls.size)
        assertEquals(20_651L, vitalsRepo.calls[1].first)
        assertEquals(2, activityRepo.calls.size)
        assertEquals(20_651L, activityRepo.calls[1].first)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun refreshesOnPermissionChangeWithin60s() = runTest(testDispatcher) {
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeGateway(granted = emptySet())
        var vitalsResult: VitalsDayResult = VitalsDayResult.NoPermission
        var activityResult: ActivityExtrasDayResult = loadedActivity(granted = emptySet())
        val vitalsRepo = FakeVitalsRepo { vitalsResult }
        val activityRepo = FakeActivityRepo { activityResult }

        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo,
            healthConnectGateway = gateway,
            clock = clock
        )

        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.NeedsPermission)
        assertEquals(1, vitalsRepo.calls.size)
        assertEquals(1, activityRepo.calls.size)

        // User grants partial Health Connect permissions and resumes after 10s
        clock.advanceSeconds(10L)
        gateway.granted = setOf("android.permission.health.READ_HEART_RATE")
        vitalsResult = loadedVitals(granted = setOf(VitalsMetricType.HEART_RATE))
        activityResult = loadedActivity(granted = setOf(ActivityExtraMetric.DISTANCE))
        vm.onScreenResumed()
        advanceUntilIdle()
        assertEquals(2, vitalsRepo.calls.size)
        assertEquals(2, activityRepo.calls.size)
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Content)

        // User goes to HC settings again and grants SLEEP within 60s: still refreshes immediately
        clock.advanceSeconds(15L)
        gateway.granted = setOf(
            "android.permission.health.READ_HEART_RATE",
            "android.permission.health.READ_SLEEP"
        )
        vitalsResult = loadedVitals(granted = setOf(VitalsMetricType.HEART_RATE, VitalsMetricType.SLEEP))
        vm.onScreenResumed()
        advanceUntilIdle()
        assertEquals(3, vitalsRepo.calls.size)
        assertEquals(3, activityRepo.calls.size)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun retryBypasses60sResumeThrottle() = runTest(testDispatcher) {
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeGateway(granted = setOf("perm_a"))
        val vitalsRepo = FakeVitalsRepo { loadedVitals() }
        val activityRepo = FakeActivityRepo { loadedActivity() }

        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = FakeExerciseRepo(),
            appSettings = FakeSettings(),
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo,
            activityExtrasRepository = activityRepo,
            healthConnectGateway = gateway,
            clock = clock
        )

        val j1 = launch { vm.vitalsState.collect {} }
        val j2 = launch { vm.activityExtrasState.collect {} }
        advanceUntilIdle()

        clock.advanceSeconds(5L)
        vm.onVitalsRetry()
        vm.onActivityRetry()
        advanceUntilIdle()

        assertEquals(2, vitalsRepo.calls.size)
        assertTrue(vitalsRepo.calls[1].second)
        assertEquals(2, activityRepo.calls.size)
        assertTrue(activityRepo.calls[1].second)

        j1.cancel()
        j2.cancel()
    }
}
