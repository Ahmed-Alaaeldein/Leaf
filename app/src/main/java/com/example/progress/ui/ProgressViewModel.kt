package com.example.progress.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.ActivityExtrasRepository
import com.example.activityextras.data.NoOpActivityExtrasRepository
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.ProgressActivityExtrasUiState
import com.example.activityextras.domain.buildActivityExtrasLoadingState
import com.example.activityextras.domain.buildProgressActivityExtrasUiState
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.muscle3d.domain.GlbAssetSource
import com.example.muscle3d.domain.Muscle3dBundleError
import com.example.muscle3d.domain.Muscle3dBundleLoader
import com.example.muscle3d.domain.Muscle3dBundleState
import com.example.muscle3d.domain.Muscle3dMeshMapProvider
import com.example.progress.domain.ExerciseMuscleLink
import com.example.progress.domain.LoggedExerciseSets
import com.example.progress.domain.WeeklyMuscleVolumeCalculator
import com.example.progress.domain.WeeklyMuscleVolumeSummary
import com.example.progress.domain.WeeklyVolumeWindow
import com.example.settings.data.AppSettings
import com.example.settings.data.DistanceUnit
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.domain.Sex
import com.example.vitals.data.NoOpVitalsRepository
import com.example.vitals.data.VitalsDayResult
import com.example.vitals.data.VitalsRepository
import com.example.vitals.domain.MAX_VITALS_LOOKBACK_DAYS
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.buildProgressVitalsUiState
import com.example.vitals.domain.buildVitalsLoadingState
import com.example.vitals.domain.clampVitalsEpochDay
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.domain.FigureGender
import com.example.workouts.domain.FigureSide
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

data class ProgressUiState(
    val summary: WeeklyMuscleVolumeSummary,
    val selectedRegion: MuscleRegion? = null,
    val isLoading: Boolean = true,
    val isExerciseDataLoading: Boolean = false,
    val figureGender: FigureGender = FigureGender.MALE,
    val muscle3dBundleState: Muscle3dBundleState = Muscle3dBundleState.Idle,
    val fallback2dSide: FigureSide = FigureSide.FRONT
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(
    private val workoutLogRepository: WorkoutLogRepository,
    private val exerciseRepository: ExerciseRepository,
    private val appSettings: AppSettings,
    private val glbAssetSource: GlbAssetSource? = null,
    private val meshMapProvider: Muscle3dMeshMapProvider? = null,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val vitalsRepository: VitalsRepository = NoOpVitalsRepository,
    private val activityExtrasRepository: ActivityExtrasRepository = NoOpActivityExtrasRepository,
    private val appLabelLookup: (String) -> String? = { null },
    private val is24HourProvider: () -> Boolean = { true },
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    private data class VolumeComputationResult(
        val summary: WeeklyMuscleVolumeSummary,
        val isLoading: Boolean,
        val isExerciseDataLoading: Boolean
    )

    private sealed interface VitalsFetchState {
        data object Loading : VitalsFetchState
        data class Ready(val epochDay: Long, val result: VitalsDayResult) : VitalsFetchState
    }

    private sealed interface ActivityFetchState {
        data object Loading : ActivityFetchState
        data class Ready(val epochDay: Long, val result: ActivityExtrasDayResult) : ActivityFetchState
    }

    private val initialWindow: WeeklyVolumeWindow =
        WeeklyVolumeWindow.last7Days(todayEpochDayProvider())

    private val _todayEpochDay = MutableStateFlow(initialWindow.endEpochDay)
    private val _muscleReloadTrigger = MutableStateFlow(0)
    private val _selectedRegion = MutableStateFlow<MuscleRegion?>(null)
    private val _fallback2dSide = MutableStateFlow(FigureSide.FRONT)
    private val _muscle3dBundleState = MutableStateFlow<Muscle3dBundleState>(Muscle3dBundleState.Idle)

    private data class VitalsRefreshTick(
        val seq: Long = 0L,
        val force: Boolean = false
    )

    private val _vitalsTodayEpochDay = MutableStateFlow(initialWindow.endEpochDay)
    private val _selectedVitalsEpochDay = MutableStateFlow(initialWindow.endEpochDay)
    private val _vitalsRefreshSignal = MutableStateFlow(VitalsRefreshTick())
    private val _vitalsFetchState = MutableStateFlow<VitalsFetchState>(
        VitalsFetchState.Ready(initialWindow.endEpochDay, VitalsDayResult.Disabled)
    )

    private data class RefreshSnapshot(
        val completedAt: Instant,
        val epochDay: Long,
        val grantedPermissions: Set<String>?,
        val wasSuccessful: Boolean
    )

    private val _activityRefreshSignal = MutableStateFlow(VitalsRefreshTick())
    private val _activityTimeFormatTick = MutableStateFlow(0L)
    private val _activityFetchState = MutableStateFlow<ActivityFetchState>(
        ActivityFetchState.Ready(initialWindow.endEpochDay, ActivityExtrasDayResult.Disabled)
    )

    private var lastIs24Hour: Boolean = is24HourProvider()
    @Volatile
    private var vitalsLastSnapshot: RefreshSnapshot? = null
    @Volatile
    private var activityLastSnapshot: RefreshSnapshot? = null
    private var resumePermissionCheckJob: Job? = null

    @Volatile
    private var cachedMusclesByKey: Map<String, List<ExerciseMuscleLink>>? = null

    private val bundleLoader: Muscle3dBundleLoader? =
        if (glbAssetSource != null && meshMapProvider != null) {
            Muscle3dBundleLoader(
                glbAssetSource = glbAssetSource,
                meshMapProvider = meshMapProvider,
                ioDispatcher = ioDispatcher
            )
        } else {
            null
        }

    private val volumeComputationFlow: Flow<VolumeComputationResult> =
        _todayEpochDay
            .flatMapLatest { todayEpochDay ->
                val window = WeeklyVolumeWindow.last7Days(todayEpochDay)
                combine(
                    workoutLogRepository.observeExerciseSetCountsInRange(
                        startEpochDay = window.startEpochDay,
                        endEpochDay = window.endEpochDay
                    ),
                    _muscleReloadTrigger
                ) { rows, _ ->
                    Pair(window, rows)
                }
            }
            .mapLatest { (window, rows) ->
                if (rows.isEmpty()) {
                    VolumeComputationResult(
                        summary = WeeklyMuscleVolumeSummary.empty(window),
                        isLoading = false,
                        isExerciseDataLoading = false
                    )
                } else {
                    val musclesByKey = loadExerciseMusclesIfNeeded()
                    if (musclesByKey.isEmpty()) {
                        // Condition 3 Option (b): do not call importAllPacks() from ProgressViewModel
                        // to avoid racing WorkoutsViewModel; do not cache the empty table so the next
                        // DB emission or ON_RESUME retries cleanly.
                        VolumeComputationResult(
                            summary = WeeklyMuscleVolumeSummary.empty(window),
                            isLoading = false,
                            isExerciseDataLoading = true
                        )
                    } else {
                        val logged = rows.map { row ->
                            LoggedExerciseSets(
                                exerciseKey = row.exerciseKey,
                                exerciseName = row.exerciseName,
                                setCount = row.setCount
                            )
                        }
                        val computed = withContext(ioDispatcher) {
                            WeeklyMuscleVolumeCalculator.compute(
                                window = window,
                                loggedExercises = logged,
                                musclesByExerciseKey = musclesByKey
                            )
                        }
                        VolumeComputationResult(
                            summary = computed,
                            isLoading = false,
                            isExerciseDataLoading = false
                        )
                    }
                }
            }

    val uiState: StateFlow<ProgressUiState> = combine(
        volumeComputationFlow,
        _selectedRegion,
        appSettings.profileSettings,
        _muscle3dBundleState,
        _fallback2dSide
    ) { volumeResult, selectedRegion, profile, bundleState, fallbackSide ->
        val gender = if (profile.sex == Sex.FEMALE) FigureGender.FEMALE else FigureGender.MALE
        ProgressUiState(
            summary = volumeResult.summary,
            selectedRegion = selectedRegion,
            isLoading = volumeResult.isLoading,
            isExerciseDataLoading = volumeResult.isExerciseDataLoading,
            figureGender = gender,
            muscle3dBundleState = bundleState,
            fallback2dSide = fallbackSide
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProgressUiState(
            summary = WeeklyMuscleVolumeSummary.empty(initialWindow),
            isLoading = true
        )
    )

    val vitalsState: StateFlow<ProgressVitalsUiState> = combine(
        appSettings.vitalsDataEnabled,
        _selectedVitalsEpochDay,
        _vitalsTodayEpochDay,
        appSettings.vitalsTempUnit,
        appSettings.vitalsGlucoseUnit,
        _vitalsFetchState
    ) { args: Array<Any?> ->
        val enabled = args[0] as Boolean
        val selectedDay = args[1] as Long
        val todayDay = args[2] as Long
        val tempUnit = args[3] as VitalsTempUnit
        val glucoseUnit = args[4] as VitalsGlucoseUnit
        val fetchState = args[5] as VitalsFetchState

        if (!enabled) {
            ProgressVitalsUiState.Hidden
        } else {
            when (fetchState) {
                is VitalsFetchState.Loading -> buildVitalsLoadingState(selectedDay, todayDay)
                is VitalsFetchState.Ready -> {
                    if (fetchState.epochDay != selectedDay) {
                        buildVitalsLoadingState(selectedDay, todayDay)
                    } else {
                        buildProgressVitalsUiState(
                            result = fetchState.result,
                            selectedEpochDay = selectedDay,
                            todayEpochDay = todayDay,
                            tempUnit = tempUnit,
                            glucoseUnit = glucoseUnit
                        )
                    }
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProgressVitalsUiState.Hidden
    )

    private val enabledActivityMetricsFlow: Flow<Set<ActivityExtraMetric>> = combine(
        appSettings.activityDistanceEnabled,
        appSettings.activityExerciseEnabled,
        appSettings.activityTotalCaloriesEnabled
    ) { distanceOn, exerciseOn, totalCaloriesOn ->
        buildSet {
            if (distanceOn) add(ActivityExtraMetric.DISTANCE)
            if (exerciseOn) add(ActivityExtraMetric.EXERCISE)
            if (totalCaloriesOn) add(ActivityExtraMetric.TOTAL_CALORIES)
        }
    }

    val activityExtrasState: StateFlow<ProgressActivityExtrasUiState> = combine(
        enabledActivityMetricsFlow,
        _selectedVitalsEpochDay,
        _vitalsTodayEpochDay,
        appSettings.distanceUnit,
        _activityFetchState,
        _activityTimeFormatTick
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val enabledMetrics = args[0] as Set<ActivityExtraMetric>
        val selectedDay = args[1] as Long
        val todayDay = args[2] as Long
        val distanceUnit = args[3] as DistanceUnit
        val fetchState = args[4] as ActivityFetchState

        if (enabledMetrics.isEmpty()) {
            ProgressActivityExtrasUiState.Hidden
        } else {
            when (fetchState) {
                is ActivityFetchState.Loading -> buildActivityExtrasLoadingState(selectedDay, todayDay)
                is ActivityFetchState.Ready -> {
                    if (fetchState.epochDay != selectedDay) {
                        buildActivityExtrasLoadingState(selectedDay, todayDay)
                    } else {
                        buildProgressActivityExtrasUiState(
                            result = fetchState.result,
                            enabledMetrics = enabledMetrics,
                            selectedEpochDay = selectedDay,
                            todayEpochDay = todayDay,
                            distanceUnit = distanceUnit,
                            is24Hour = is24HourProvider(),
                            appLabelLookup = appLabelLookup
                        )
                    }
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProgressActivityExtrasUiState.Hidden
    )

    init {
        ensure3dBundleLoaded()
        observeVitalsReads()
        observeActivityExtrasReads()
    }

    private fun observeVitalsReads() {
        var lastConsumedForceSeq = 0L
        viewModelScope.launch {
            combine(
                appSettings.vitalsDataEnabled,
                _selectedVitalsEpochDay,
                _vitalsRefreshSignal
            ) { enabled, day, tick -> Triple(enabled, day, tick) }
                .collectLatest { (enabled, day, tick) ->
                    if (!enabled) {
                        _vitalsFetchState.value = VitalsFetchState.Ready(day, VitalsDayResult.Disabled)
                    } else {
                        val force = tick.force && tick.seq != lastConsumedForceSeq
                        if (tick.force) {
                            lastConsumedForceSeq = tick.seq
                        }
                        _vitalsFetchState.value = VitalsFetchState.Loading
                        val grantedBefore = readGrantedPermissionsOrNull()
                        val result = try {
                            withContext(ioDispatcher) {
                                vitalsRepository.vitalsForDay(epochDay = day, forceRefresh = force)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            VitalsDayResult.Error
                        }
                        vitalsLastSnapshot = RefreshSnapshot(
                            completedAt = clock.instant(),
                            epochDay = day,
                            grantedPermissions = grantedBefore,
                            wasSuccessful = result is VitalsDayResult.Loaded ||
                                result is VitalsDayResult.NoData
                        )
                        _vitalsFetchState.value = VitalsFetchState.Ready(day, result)
                    }
                }
        }
    }

    private fun observeActivityExtrasReads() {
        var lastConsumedForceSeq = 0L
        viewModelScope.launch {
            combine(
                enabledActivityMetricsFlow,
                _selectedVitalsEpochDay,
                _activityRefreshSignal
            ) { enabledMetrics, day, tick -> Triple(enabledMetrics, day, tick) }
                .collectLatest { (enabledMetrics, day, tick) ->
                    if (enabledMetrics.isEmpty()) {
                        _activityFetchState.value =
                            ActivityFetchState.Ready(day, ActivityExtrasDayResult.Disabled)
                    } else {
                        val force = tick.force && tick.seq != lastConsumedForceSeq
                        if (tick.force) {
                            lastConsumedForceSeq = tick.seq
                        }
                        _activityFetchState.value = ActivityFetchState.Loading
                        val grantedBefore = readGrantedPermissionsOrNull()
                        val result = try {
                            withContext(ioDispatcher) {
                                activityExtrasRepository.activityForDay(
                                    epochDay = day,
                                    forceRefresh = force
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            ActivityExtrasDayResult.Error
                        }
                        activityLastSnapshot = RefreshSnapshot(
                            completedAt = clock.instant(),
                            epochDay = day,
                            grantedPermissions = grantedBefore,
                            wasSuccessful = result is ActivityExtrasDayResult.Loaded &&
                                (result.grantedMetrics.isNotEmpty() || result.missingMetrics.isEmpty())
                        )
                        _activityFetchState.value = ActivityFetchState.Ready(day, result)
                    }
                }
        }
    }

    private suspend fun readGrantedPermissionsOrNull(): Set<String>? {
        val gateway = healthConnectGateway ?: return null
        return try {
            withContext(ioDispatcher) {
                gateway.getGrantedPermissions()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Called on [androidx.lifecycle.Lifecycle.Event.ON_RESUME] so the 7-day rolling window rolls
     * forward across midnight, any pending exercise-muscle lookup retries once import finishes,
     * and vitals follow today across midnight (or stay pinned if the user selected a past day).
     *
     * Refreshes for vitals and activity extras are skipped on resume only when all three hold:
     * (1) last successful refresh is `< 60 s` old (`< 60_000L`),
     * (2) epoch day is unchanged, and
     * (3) Health Connect permission state is unchanged.
     */
    fun onScreenResumed() {
        val previousToday = _todayEpochDay.value
        val latestToday = todayEpochDayProvider()
        val dayChanged = previousToday != latestToday
        if (dayChanged) {
            _todayEpochDay.value = latestToday
            _vitalsTodayEpochDay.value = latestToday
            if (_selectedVitalsEpochDay.value == previousToday) {
                _selectedVitalsEpochDay.value = latestToday
            } else {
                _selectedVitalsEpochDay.value = clampVitalsEpochDay(
                    epochDay = _selectedVitalsEpochDay.value,
                    todayEpochDay = latestToday
                )
            }
        }
        if (cachedMusclesByKey == null) {
            _muscleReloadTrigger.value += 1
        }
        val currentIs24Hour = is24HourProvider()
        if (currentIs24Hour != lastIs24Hour) {
            lastIs24Hour = currentIs24Hour
            _activityTimeFormatTick.value += 1L
        }

        val now = clock.instant()
        val selectedDay = _selectedVitalsEpochDay.value
        val vitalsEnabled = appSettings.vitalsDataEnabled.value
        val activityEnabled = hasAnyActivityExtraEnabled()

        val vitalsFreshBeforePerm = vitalsEnabled && isSnapshotFreshWithinWindow(
            snapshot = vitalsLastSnapshot,
            dayChanged = dayChanged,
            selectedDay = selectedDay,
            isReadyForSelectedDay = (_vitalsFetchState.value as? VitalsFetchState.Ready)?.epochDay == selectedDay,
            now = now
        )
        val activityFreshBeforePerm = activityEnabled && isSnapshotFreshWithinWindow(
            snapshot = activityLastSnapshot,
            dayChanged = dayChanged,
            selectedDay = selectedDay,
            isReadyForSelectedDay = (_activityFetchState.value as? ActivityFetchState.Ready)?.epochDay == selectedDay,
            now = now
        )

        if (vitalsEnabled && !vitalsFreshBeforePerm) {
            triggerVitalsRefresh(force = false)
        }
        if (activityEnabled && !activityFreshBeforePerm) {
            triggerActivityRefresh(force = false)
        }

        resumePermissionCheckJob?.cancel()
        if ((vitalsFreshBeforePerm || activityFreshBeforePerm) && healthConnectGateway != null) {
            resumePermissionCheckJob = viewModelScope.launch {
                val currentGranted = readGrantedPermissionsOrNull()
                if (vitalsFreshBeforePerm) {
                    val lastGranted = vitalsLastSnapshot?.grantedPermissions
                    if (currentGranted == null || lastGranted == null || currentGranted != lastGranted) {
                        triggerVitalsRefresh(force = false)
                    }
                }
                if (activityFreshBeforePerm) {
                    val lastGranted = activityLastSnapshot?.grantedPermissions
                    if (currentGranted == null || lastGranted == null || currentGranted != lastGranted) {
                        triggerActivityRefresh(force = false)
                    }
                }
            }
        }
    }

    private fun isSnapshotFreshWithinWindow(
        snapshot: RefreshSnapshot?,
        dayChanged: Boolean,
        selectedDay: Long,
        isReadyForSelectedDay: Boolean,
        now: Instant
    ): Boolean {
        if (dayChanged || snapshot == null || !snapshot.wasSuccessful) return false
        if (!isReadyForSelectedDay || snapshot.epochDay != selectedDay) return false
        val ageMs = Duration.between(snapshot.completedAt, now).toMillis()
        return ageMs in 0L until RESUME_REFRESH_THROTTLE_MS
    }

    private fun triggerVitalsRefresh(force: Boolean) {
        _vitalsRefreshSignal.value = VitalsRefreshTick(
            seq = _vitalsRefreshSignal.value.seq + 1L,
            force = force
        )
    }

    private fun triggerActivityRefresh(force: Boolean) {
        _activityRefreshSignal.value = VitalsRefreshTick(
            seq = _activityRefreshSignal.value.seq + 1L,
            force = force
        )
    }

    fun onVitalsPreviousDay() {
        val minEpochDay = _vitalsTodayEpochDay.value - MAX_VITALS_LOOKBACK_DAYS
        if (_selectedVitalsEpochDay.value > minEpochDay) {
            resumePermissionCheckJob?.cancel()
            _selectedVitalsEpochDay.value -= 1L
        }
    }

    fun onVitalsNextDay() {
        val today = _vitalsTodayEpochDay.value
        if (_selectedVitalsEpochDay.value < today) {
            resumePermissionCheckJob?.cancel()
            _selectedVitalsEpochDay.value += 1L
        }
    }

    fun onVitalsRetry() {
        if (!appSettings.vitalsDataEnabled.value) return
        resumePermissionCheckJob?.cancel()
        triggerVitalsRefresh(force = true)
    }

    fun onActivityPreviousDay() = onVitalsPreviousDay()

    fun onActivityNextDay() = onVitalsNextDay()

    fun onActivityRetry() {
        if (!hasAnyActivityExtraEnabled()) return
        resumePermissionCheckJob?.cancel()
        triggerActivityRefresh(force = true)
    }

    private fun hasAnyActivityExtraEnabled(): Boolean =
        appSettings.activityDistanceEnabled.value ||
            appSettings.activityExerciseEnabled.value ||
            appSettings.activityTotalCaloriesEnabled.value

    fun on3dMeshPicked(nodeIndex: Int) {
        val ready = _muscle3dBundleState.value as? Muscle3dBundleState.Ready ?: return
        val mesh = ready.metadata.meshNodes.firstOrNull { it.nodeIndex == nodeIndex } ?: return
        val region = ready.meshMap.regionOf(mesh.rawName) ?: return
        _selectedRegion.value = region
    }

    fun onRegionSelected(region: MuscleRegion) {
        _selectedRegion.value = region
    }

    fun onClearSelectedRegion() {
        _selectedRegion.value = null
    }

    fun on2dSideSelected(side: FigureSide) {
        _fallback2dSide.value = side
    }

    fun on3dRendererError() {
        _muscle3dBundleState.value = Muscle3dBundleState.Error(Muscle3dBundleError.LoadFailed)
    }

    private fun ensure3dBundleLoaded() {
        val current = _muscle3dBundleState.value
        if (current is Muscle3dBundleState.Loading || current is Muscle3dBundleState.Ready) return
        val loader = bundleLoader
        if (loader == null) {
            _muscle3dBundleState.value = Muscle3dBundleState.Error(Muscle3dBundleError.LoadFailed)
            return
        }
        _muscle3dBundleState.value = Muscle3dBundleState.Loading
        viewModelScope.launch {
            _muscle3dBundleState.value = loader.load()
        }
    }

    private suspend fun loadExerciseMusclesIfNeeded(): Map<String, List<ExerciseMuscleLink>> {
        cachedMusclesByKey?.let { return it }
        val allRows = withContext(ioDispatcher) {
            exerciseRepository.getAllExerciseMuscles()
        }
        if (allRows.isEmpty()) return emptyMap()
        val grouped = allRows
            .groupBy { it.exerciseKey }
            .mapValues { (_, list) ->
                list.map { ExerciseMuscleLink(muscle = it.muscle, role = it.role) }
            }
        cachedMusclesByKey = grouped
        return grouped
    }

    companion object {
        internal const val RESUME_REFRESH_THROTTLE_MS = 60_000L
    }
}
