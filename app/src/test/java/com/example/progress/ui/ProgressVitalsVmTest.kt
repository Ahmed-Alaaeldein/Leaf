package com.example.progress.ui

import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.data.WorkoutsTabMode
import com.example.vitals.data.NoOpVitalsRepository
import com.example.vitals.data.VitalsDayResult
import com.example.vitals.data.VitalsRepository
import com.example.vitals.domain.HeartRateSummary
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.RawReadingsSummary
import com.example.vitals.domain.TemperatureReading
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
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressVitalsVmTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSettings(enabled: Boolean = false) : AppSettings {
        private val _vitalsEnabled = MutableStateFlow(enabled)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsEnabled
        override fun setVitalsDataEnabled(enabled: Boolean) {
            _vitalsEnabled.value = enabled
        }

        private val _tempUnit = MutableStateFlow(VitalsTempUnit.CELSIUS)
        override val vitalsTempUnit: StateFlow<VitalsTempUnit> = _tempUnit
        override fun setVitalsTempUnit(unit: VitalsTempUnit) {
            _tempUnit.value = unit
        }

        private val _glucoseUnit = MutableStateFlow(VitalsGlucoseUnit.MG_DL)
        override val vitalsGlucoseUnit: StateFlow<VitalsGlucoseUnit> = _glucoseUnit
        override fun setVitalsGlucoseUnit(unit: VitalsGlucoseUnit) {
            _glucoseUnit.value = unit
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
        override fun observeExerciseSetCountsInRange(
            startEpochDay: Long,
            endEpochDay: Long
        ): Flow<List<LoggedExerciseSetCount>> = flowOf(
            listOf(LoggedExerciseSetCount("barbell_bench_press", "Bench Press", 4))
        )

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

    private class CountingExerciseRepo : ExerciseRepository {
        var muscleLoadCalls: Int = 0
        override suspend fun getAllExerciseMuscles(): List<ExerciseMuscleEntity> {
            muscleLoadCalls += 1
            return listOf(ExerciseMuscleEntity("barbell_bench_press", "CHEST", "PRIMARY"))
        }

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
        private val handler: suspend (epochDay: Long, forceRefresh: Boolean) -> VitalsDayResult
    ) : VitalsRepository {
        val calls = mutableListOf<Pair<Long, Boolean>>()
        override suspend fun vitalsForDay(epochDay: Long, forceRefresh: Boolean): VitalsDayResult {
            calls += epochDay to forceRefresh
            return handler(epochDay, forceRefresh)
        }
    }

    private fun sampleLoaded(tempC: Double = 36.8): VitalsDayResult.Loaded {
        val t = Instant.parse("2026-06-15T08:00:00Z")
        return VitalsDayResult.Loaded(
            summary = VitalsDaySummary(
                heartRate = HeartRateSummary(62L, t, 50L, 120L, 64L, 10L, "com.mi.health", false, false),
                bodyTemperature = RawReadingsSummary(
                    readings = listOf(TemperatureReading(t, tempC, "com.withings.wiscale2")),
                    sourcePackage = "com.withings.wiscale2",
                    multipleSources = false,
                    totalCount = 1
                )
            ),
            grantedMetrics = setOf(VitalsMetricType.HEART_RATE, VitalsMetricType.BODY_TEMPERATURE),
            missingMetrics = emptySet(),
            readAt = t
        )
    }

    @Test
    fun switchOffEmitsHiddenAndZeroRepoCalls() = runTest {
        val settings = FakeSettings(enabled = false)
        val vitalsRepo = FakeVitalsRepo { _, _ -> sampleLoaded() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_619L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertEquals(ProgressVitalsUiState.Hidden, vm.vitalsState.value)
        assertTrue(vitalsRepo.calls.isEmpty())
        collectJob.cancel()
    }

    @Test
    fun enabledSlowRepoDoesNotBlockUiState() = runTest {
        val gate = CompletableDeferred<VitalsDayResult>()
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> gate.await() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_619L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val uiJob = launch { vm.uiState.collect {} }
        val vitalsJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Loading)

        gate.complete(sampleLoaded())
        advanceUntilIdle()
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Content)

        uiJob.cancel()
        vitalsJob.cancel()
    }

    @Test
    fun existingUiStateMatchesNoOpNoVolumeRecompute() = runTest {
        val settingsNoOp = FakeSettings(enabled = false)
        val vmNoOp = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settingsNoOp,
            todayEpochDayProvider = { 20_619L },
            ioDispatcher = testDispatcher,
            vitalsRepository = NoOpVitalsRepository
        )

        val settingsActive = FakeSettings(enabled = true)
        val exerciseRepo = CountingExerciseRepo()
        val vitalsRepo = FakeVitalsRepo { _, _ -> sampleLoaded() }
        val vmActive = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = exerciseRepo,
            appSettings = settingsActive,
            todayEpochDayProvider = { 20_619L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )

        val j1 = launch { vmNoOp.uiState.collect {} }
        val j2 = launch { vmActive.uiState.collect {} }
        val j3 = launch { vmActive.vitalsState.collect {} }
        advanceUntilIdle()

        assertEquals(vmNoOp.uiState.value, vmActive.uiState.value)
        assertEquals(1, exerciseRepo.muscleLoadCalls)

        vmActive.onVitalsPreviousDay()
        advanceUntilIdle()
        vmActive.onVitalsRetry()
        advanceUntilIdle()
        vmActive.onScreenResumed()
        advanceUntilIdle()

        assertEquals(vmNoOp.uiState.value, vmActive.uiState.value)
        assertEquals(1, exerciseRepo.muscleLoadCalls)

        j1.cancel()
        j2.cancel()
        j3.cancel()
    }

    @Test
    fun dayNavPrevAndNextClampThirtyDaysAndToday() = runTest {
        val today = 20_650L
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> sampleLoaded() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { today },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        val initial = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(today, initial.selectedEpochDay)
        assertFalse(initial.canGoNext)
        assertTrue(initial.canGoPrevious)

        vm.onVitalsNextDay()
        advanceUntilIdle()
        assertEquals(today, (vm.vitalsState.value as ProgressVitalsUiState.Content).selectedEpochDay)

        repeat(35) { vm.onVitalsPreviousDay() }
        advanceUntilIdle()
        val oldest = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(today - 30L, oldest.selectedEpochDay)
        assertFalse(oldest.canGoPrevious)
        assertTrue(oldest.canGoNext)

        collectJob.cancel()
    }

    @Test
    fun midnightRolloverFollowsTodayOrKeepsPinnedDay() = runTest {
        var clockDay = 20_650L
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> sampleLoaded() }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { clockDay },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        clockDay = 20_651L
        vm.onScreenResumed()
        advanceUntilIdle()
        val followed = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(20_651L, followed.selectedEpochDay)
        assertEquals(20_651L, followed.todayEpochDay)

        vm.onVitalsPreviousDay()
        advanceUntilIdle()
        assertEquals(20_650L, (vm.vitalsState.value as ProgressVitalsUiState.Content).selectedEpochDay)

        clockDay = 20_652L
        vm.onScreenResumed()
        advanceUntilIdle()
        val pinned = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(20_650L, pinned.selectedEpochDay)
        assertEquals(20_652L, pinned.todayEpochDay)

        collectJob.cancel()
    }

    @Test
    fun dayChangeCancelsPreviousInFlightRead() = runTest {
        val firstDayStarted = CompletableDeferred<Unit>()
        val firstDayCancelled = CompletableDeferred<Boolean>()
        val firstDayGate = CompletableDeferred<VitalsDayResult>()
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { day, _ ->
            if (day == 20_650L) {
                firstDayStarted.complete(Unit)
                try {
                    firstDayGate.await()
                } catch (e: CancellationException) {
                    firstDayCancelled.complete(true)
                    throw e
                }
            } else {
                sampleLoaded()
            }
        }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        firstDayStarted.await()

        vm.onVitalsPreviousDay()
        advanceUntilIdle()

        assertTrue(firstDayCancelled.await())
        val state = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(20_649L, state.selectedEpochDay)
        collectJob.cancel()
    }

    @Test
    fun cancellationExceptionNotSwallowed() = runTest {
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> throw CancellationException("external cancel") }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.vitalsState.value is ProgressVitalsUiState.Error)
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Loading)
        collectJob.cancel()
    }

    @Test
    fun unitChangeRemapsWithoutRepoCall() = runTest {
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> sampleLoaded(tempC = 37.0) }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertEquals(1, vitalsRepo.calls.size)
        val before = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(VitalsTempUnit.CELSIUS, before.bodyTemperature?.readings?.first()?.unit)

        settings.setVitalsTempUnit(VitalsTempUnit.FAHRENHEIT)
        advanceUntilIdle()

        val after = vm.vitalsState.value as ProgressVitalsUiState.Content
        assertEquals(VitalsTempUnit.FAHRENHEIT, after.bodyTemperature?.readings?.first()?.unit)
        assertEquals(1, vitalsRepo.calls.size)
        collectJob.cancel()
    }

    @Test
    fun noPermissionMapsToSettingsCtaState() = runTest {
        val settings = FakeSettings(enabled = true)
        val vitalsRepo = FakeVitalsRepo { _, _ -> VitalsDayResult.NoPermission }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.NeedsPermission)
        collectJob.cancel()
    }

    @Test
    fun retryForcesRefreshAndClearsError() = runTest {
        val settings = FakeSettings(enabled = true)
        var failNext = true
        val vitalsRepo = FakeVitalsRepo { _, force ->
            if (failNext) {
                failNext = false
                VitalsDayResult.Error
            } else {
                assertTrue(force)
                sampleLoaded()
            }
        }
        val vm = ProgressViewModel(
            workoutLogRepository = FakeWorkoutLogRepo(),
            exerciseRepository = CountingExerciseRepo(),
            appSettings = settings,
            todayEpochDayProvider = { 20_650L },
            ioDispatcher = testDispatcher,
            vitalsRepository = vitalsRepo
        )
        val collectJob = launch { vm.vitalsState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Error)
        vm.onVitalsRetry()
        advanceUntilIdle()
        assertTrue(vm.vitalsState.value is ProgressVitalsUiState.Content)
        assertEquals(false, vitalsRepo.calls[0].second)
        assertEquals(true, vitalsRepo.calls[1].second)
        collectJob.cancel()
    }
}
