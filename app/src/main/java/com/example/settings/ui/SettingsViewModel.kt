package com.example.settings.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.hydration.data.HydrationSyncRepository
import com.example.healthconnect.hydration.data.NoOpHydrationSyncRepository
import com.example.healthconnect.hydration.domain.HydrationSyncCoordinator
import com.example.healthconnect.hydration.domain.HydrationSyncStateStatus
import com.example.healthconnect.hydration.domain.HydrationSyncStatus
import com.example.healthconnect.hydration.domain.HydrationSyncTrigger
import com.example.healthconnect.hydration.domain.NoOpHydrationSyncCoordinator
import com.example.healthconnect.nutrition.data.NoOpNutritionSyncRepository
import com.example.healthconnect.nutrition.data.NutritionSyncRepository
import com.example.healthconnect.nutrition.domain.NoOpNutritionSyncCoordinator
import com.example.healthconnect.nutrition.domain.NutritionSyncCoordinator
import com.example.healthconnect.nutrition.domain.NutritionSyncStateStatus
import com.example.healthconnect.nutrition.domain.NutritionSyncStatus
import com.example.healthconnect.nutrition.domain.NutritionSyncTrigger
import com.example.settings.data.AppLanguage
import com.example.settings.data.AppSettings
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.DistanceUnit
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.MuscleMapLook
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.settings.icon.LauncherIconManager
import com.example.settings.icon.LauncherIconOption
import com.example.settings.icon.NoOpLauncherIconManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.reminders.data.NoOpReminderScheduler
import com.example.reminders.data.ReminderScheduler
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersConfig
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VitalsPermissionBannerState {
    NONE,
    NEEDS_GRANT,
    DENIED_OPEN_SETTINGS,
    UNAVAILABLE,
    UPDATE_REQUIRED
}

enum class ReminderPermissionBannerState {
    NONE,
    NEEDS_GRANT,
    DENIED_OPEN_SETTINGS
}

enum class NutritionExportSnackbarResult {
    REMOVED_SUCCESS,
    REMOVE_NO_PERMISSION,
    UNAVAILABLE,
    REMOVE_ERROR
}

data class NutritionExportUiState(
    val writeEnabled: Boolean = false,
    val lastWriteTimeMs: Long? = null,
    val syncStatus: NutritionSyncStatus = NutritionSyncStatus(),
    val exportedCount: Int = 0,
    val pendingCount: Int = 0,
    val showDeniedMessage: Boolean = false,
    val isRemovingExported: Boolean = false
) {
    val showPermissionRemovedBanner: Boolean
        get() = writeEnabled && syncStatus.state == NutritionSyncStateStatus.NO_PERMISSION

    val canSyncNow: Boolean
        get() = writeEnabled &&
            syncStatus.state != NutritionSyncStateStatus.SYNCING &&
            !isRemovingExported

    val canRemoveExported: Boolean
        get() = syncStatus.state != NutritionSyncStateStatus.SYNCING &&
            !isRemovingExported
}

enum class HydrationExportSnackbarResult {
    REMOVED_SUCCESS,
    REMOVE_NO_PERMISSION,
    UNAVAILABLE,
    REMOVE_ERROR
}

data class HydrationExportUiState(
    val writeEnabled: Boolean = false,
    val lastWriteTimeMs: Long? = null,
    val syncStatus: HydrationSyncStatus = HydrationSyncStatus(),
    val exportedCount: Int = 0,
    val pendingCount: Int = 0,
    val showDeniedMessage: Boolean = false,
    val isRemovingExported: Boolean = false
) {
    val showPermissionRemovedBanner: Boolean
        get() = writeEnabled && syncStatus.state == HydrationSyncStateStatus.NO_PERMISSION

    val canSyncNow: Boolean
        get() = writeEnabled &&
            syncStatus.state != HydrationSyncStateStatus.SYNCING &&
            !isRemovingExported

    val canRemoveExported: Boolean
        get() = syncStatus.state != HydrationSyncStateStatus.SYNCING &&
            !isRemovingExported
}

class SettingsViewModel(
    private val appSettings: AppSettings,
    val lastBackupTimestampMs: StateFlow<Long> = MutableStateFlow(0L),
    private val launcherIconManager: LauncherIconManager = NoOpLauncherIconManager,
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
    private val onLanguageChanged: (AppLanguage) -> Unit = {},
    private val nutritionSyncCoordinator: NutritionSyncCoordinator = NoOpNutritionSyncCoordinator,
    private val nutritionSyncRepository: NutritionSyncRepository = NoOpNutritionSyncRepository,
    private val hydrationSyncCoordinator: HydrationSyncCoordinator = NoOpHydrationSyncCoordinator,
    private val hydrationSyncRepository: HydrationSyncRepository = NoOpHydrationSyncRepository
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = appSettings.themeMode
    val appVisualTheme: StateFlow<AppVisualTheme> = appSettings.appVisualTheme
    val muscleMapLook: StateFlow<MuscleMapLook> = appSettings.muscleMapLook
    val liquidGlassBarEnabled: StateFlow<Boolean> = appSettings.liquidGlassBarEnabled
    val liquidGlassReduceOnPowerSave: StateFlow<Boolean> = appSettings.liquidGlassReduceOnPowerSave
    val appLanguage: StateFlow<AppLanguage> = appSettings.appLanguage
    val profileSettings: StateFlow<ProfileSettings> = appSettings.profileSettings
    val profileSaved: StateFlow<Boolean> = appSettings.profileSaved
    val calorieTargetKcal: StateFlow<Double?> = appSettings.calorieTargetKcal
    val onlineBarcodeLookupEnabled: StateFlow<Boolean> = appSettings.onlineBarcodeLookupEnabled
    val muscleMappingMode: StateFlow<MuscleMappingMode> = appSettings.muscleMappingMode
    val restTimerAutoStart: StateFlow<Boolean> = appSettings.restTimerAutoStart
    val restTimerDefaultSeconds: StateFlow<Int> = appSettings.restTimerDefaultSeconds
    val restTimerVibrate: StateFlow<Boolean> = appSettings.restTimerVibrate
    val trackerEnergyEnabled: StateFlow<Boolean> = appSettings.trackerEnergyEnabled
    val trackerEnergyMode: StateFlow<TrackerEnergyMode> = appSettings.trackerEnergyMode
    val vitalsDataEnabled: StateFlow<Boolean> = appSettings.vitalsDataEnabled
    val vitalsTempUnit: StateFlow<VitalsTempUnit> = appSettings.vitalsTempUnit
    val vitalsGlucoseUnit: StateFlow<VitalsGlucoseUnit> = appSettings.vitalsGlucoseUnit
    val activityDistanceEnabled: StateFlow<Boolean> = appSettings.activityDistanceEnabled
    val activityExerciseEnabled: StateFlow<Boolean> = appSettings.activityExerciseEnabled
    val activityTotalCaloriesEnabled: StateFlow<Boolean> = appSettings.activityTotalCaloriesEnabled
    val distanceUnit: StateFlow<DistanceUnit> = appSettings.distanceUnit
    val remindersConfig: StateFlow<RemindersConfig> = appSettings.remindersConfig
    val developerOptionsUnlocked: StateFlow<Boolean> = appSettings.developerOptionsUnlocked
    val arabicPdfEnabled: StateFlow<Boolean> = appSettings.arabicPdfEnabled
    val safetyConditionMode: StateFlow<Boolean> = appSettings.safetyConditionMode
    val hydrationEnabled: StateFlow<Boolean> = appSettings.hydrationEnabled
    val hydrationTargetMode: StateFlow<HydrationTargetMode> = appSettings.hydrationTargetMode
    val hydrationCustomTargetMl: StateFlow<Int> = appSettings.hydrationCustomTargetMl
    val hydrationTrainingExtraMl: StateFlow<Int> = appSettings.hydrationTrainingExtraMl
    val hydrationVolumeUnit: StateFlow<HydrationVolumeUnit> = appSettings.hydrationVolumeUnit

    private val _reminderPermissionBannerState = MutableStateFlow(ReminderPermissionBannerState.NONE)
    val reminderPermissionBannerState: StateFlow<ReminderPermissionBannerState> =
        _reminderPermissionBannerState.asStateFlow()

    val launcherIconOptions: List<LauncherIconOption> = launcherIconManager.options

    private val _selectedIconId = MutableStateFlow(launcherIconManager.current().id)
    val selectedIconId: StateFlow<String> = _selectedIconId.asStateFlow()

    private val _iconSwitchErrorRes = MutableStateFlow<Int?>(null)
    val iconSwitchErrorRes: StateFlow<Int?> = _iconSwitchErrorRes.asStateFlow()

    private val _vitalsPermissionBannerState = MutableStateFlow(VitalsPermissionBannerState.NONE)
    val vitalsPermissionBannerState: StateFlow<VitalsPermissionBannerState> =
        _vitalsPermissionBannerState.asStateFlow()

    private val _activityExtrasPermissionBannerState =
        MutableStateFlow(VitalsPermissionBannerState.NONE)
    val activityExtrasPermissionBannerState: StateFlow<VitalsPermissionBannerState> =
        _activityExtrasPermissionBannerState.asStateFlow()

    private enum class PendingHcRequest {
        VITALS,
        ACTIVITY_EXTRAS,
        NUTRITION,
        HYDRATION
    }

    private var pendingHcRequest: PendingHcRequest? = null
    private var preRequestGrantedVitals: Set<String> = emptySet()
    private var deniedWithoutNewGrant = false
    private var vitalsCheckJob: Job? = null

    private var preRequestGrantedActivity: Set<String> = emptySet()
    private var activityDeniedWithoutNewGrant = false
    private var activityCheckJob: Job? = null

    private val _nutritionPermissionDeniedMessage = MutableStateFlow(false)
    private val _isRemovingExportedNutrition = MutableStateFlow(false)
    private var nutritionCheckJob: Job? = null

    private val _nutritionSnackbarResult = MutableStateFlow<NutritionExportSnackbarResult?>(null)
    val nutritionSnackbarResult: StateFlow<NutritionExportSnackbarResult?> =
        _nutritionSnackbarResult.asStateFlow()

    private val nutritionCountFlow = combine(
        nutritionSyncRepository.observeSyncedCount(),
        nutritionSyncRepository.observePendingCount()
    ) { synced, pending -> synced to pending }

    private val nutritionFlagFlow = combine(
        _nutritionPermissionDeniedMessage,
        _isRemovingExportedNutrition
    ) { denied, removing -> denied to removing }

    val nutritionExportUiState: StateFlow<NutritionExportUiState> = combine(
        appSettings.hcNutritionWriteEnabled,
        appSettings.hcNutritionLastWriteMs,
        nutritionSyncCoordinator.status,
        nutritionCountFlow,
        nutritionFlagFlow
    ) { enabled, lastWriteMs, status, (syncedCount, repoPendingCount), (showDenied, isRemoving) ->
        NutritionExportUiState(
            writeEnabled = enabled,
            lastWriteTimeMs = lastWriteMs ?: status.lastWriteTimeMs,
            syncStatus = status,
            exportedCount = syncedCount,
            pendingCount = maxOf(repoPendingCount, status.pendingCount),
            showDeniedMessage = showDenied && !enabled,
            isRemovingExported = isRemoving
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = NutritionExportUiState(
            writeEnabled = appSettings.hcNutritionWriteEnabled.value,
            lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
            syncStatus = nutritionSyncCoordinator.status.value
        )
    )

    private val _hydrationPermissionDeniedMessage = MutableStateFlow(false)
    private val _isRemovingExportedHydration = MutableStateFlow(false)
    private var hydrationCheckJob: Job? = null

    private val _hydrationSnackbarResult = MutableStateFlow<HydrationExportSnackbarResult?>(null)
    val hydrationSnackbarResult: StateFlow<HydrationExportSnackbarResult?> =
        _hydrationSnackbarResult.asStateFlow()

    private val hydrationCountFlow = combine(
        hydrationSyncRepository.observeSyncedCount(),
        hydrationSyncRepository.observePendingCount()
    ) { synced, pending -> synced to pending }

    private val hydrationFlagFlow = combine(
        _hydrationPermissionDeniedMessage,
        _isRemovingExportedHydration
    ) { denied, removing -> denied to removing }

    val hydrationExportUiState: StateFlow<HydrationExportUiState> = combine(
        appSettings.hcHydrationWriteEnabled,
        appSettings.hcHydrationLastWriteMs,
        hydrationSyncCoordinator.status,
        hydrationCountFlow,
        hydrationFlagFlow
    ) { enabled, lastWriteMs, status, (syncedCount, repoPendingCount), (showDenied, isRemoving) ->
        HydrationExportUiState(
            writeEnabled = enabled,
            lastWriteTimeMs = lastWriteMs ?: status.lastWriteTimeMs,
            syncStatus = status,
            exportedCount = syncedCount,
            pendingCount = maxOf(repoPendingCount, status.pendingCount),
            showDeniedMessage = showDenied && !enabled,
            isRemovingExported = isRemoving
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HydrationExportUiState(
            writeEnabled = appSettings.hcHydrationWriteEnabled.value,
            lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
            syncStatus = hydrationSyncCoordinator.status.value
        )
    )

    init {
        TabSwitchDiagnosticsTracker.setDeveloperOptionsUnlocked(appSettings.developerOptionsUnlocked.value)
    }

    fun vitalsPermissions(): Set<String> = healthConnectGateway?.vitalsPermissions() ?: emptySet()

    fun activityExtrasPermissions(): Set<String> =
        healthConnectGateway?.activityExtrasPermissions() ?: emptySet()

    fun createHealthConnectPermissionContract(): ActivityResultContract<Set<String>, Set<String>>? =
        healthConnectGateway?.createPermissionRequestContract()

    fun createHealthConnectSettingsIntent(): Intent? =
        healthConnectGateway?.createHealthConnectSettingsIntent()

    fun selectLauncherIcon(option: LauncherIconOption) {
        _iconSwitchErrorRes.value = null
        try {
            launcherIconManager.select(option)
            _selectedIconId.value = option.id
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            _iconSwitchErrorRes.value = R.string.app_icon_error_switch
        } catch (_: Exception) {
            _iconSwitchErrorRes.value = R.string.app_icon_error_switch
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        appSettings.setThemeMode(mode)
    }

    fun setAppVisualTheme(theme: AppVisualTheme) {
        appSettings.setAppVisualTheme(theme)
    }

    fun setMuscleMapLook(look: MuscleMapLook) {
        appSettings.setMuscleMapLook(look)
    }

    fun setLiquidGlassBarEnabled(enabled: Boolean) {
        appSettings.setLiquidGlassBarEnabled(enabled)
    }

    fun setLiquidGlassReduceOnPowerSave(enabled: Boolean) {
        appSettings.setLiquidGlassReduceOnPowerSave(enabled)
    }

    fun setAppLanguage(language: AppLanguage) {
        if (appSettings.appLanguage.value == language) return
        appSettings.setAppLanguage(language)
        onLanguageChanged(language)
    }

    fun setMuscleMappingMode(mode: MuscleMappingMode) {
        appSettings.setMuscleMappingMode(mode)
    }

    fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {
        appSettings.setOnlineBarcodeLookupEnabled(enabled)
    }

    fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
        appSettings.setDeveloperOptionsUnlocked(unlocked)
        TabSwitchDiagnosticsTracker.setDeveloperOptionsUnlocked(unlocked)
        if (!unlocked) {
            TabSwitchDiagnosticsTracker.setEnabled(false)
            TabSwitchDiagnosticsTracker.setStackSamplerEnabled(false)
        }
    }

    fun setArabicPdfEnabled(enabled: Boolean) {
        appSettings.setArabicPdfEnabled(enabled)
    }

    fun setSafetyConditionMode(enabled: Boolean) {
        appSettings.setSafetyConditionMode(enabled)
    }

    fun setHydrationEnabled(enabled: Boolean) {
        appSettings.setHydrationEnabled(enabled)
    }

    fun setHydrationTargetMode(mode: HydrationTargetMode) {
        appSettings.setHydrationTargetMode(mode)
    }

    fun setHydrationCustomTargetMl(targetMl: Int) {
        appSettings.setHydrationCustomTargetMl(targetMl)
    }

    fun setHydrationTrainingExtraMl(extraMl: Int) {
        appSettings.setHydrationTrainingExtraMl(extraMl)
    }

    fun setHydrationVolumeUnit(unit: HydrationVolumeUnit) {
        appSettings.setHydrationVolumeUnit(unit)
    }

    fun setRestTimerAutoStart(enabled: Boolean) {
        appSettings.setRestTimerAutoStart(enabled)
    }

    fun adjustRestTimerDefaultSeconds(deltaSeconds: Int) {
        val updated = AppSettings.normalizeRestTimerSeconds(
            appSettings.restTimerDefaultSeconds.value + deltaSeconds
        )
        appSettings.setRestTimerDefaultSeconds(updated)
    }

    fun setRestTimerVibrate(enabled: Boolean) {
        appSettings.setRestTimerVibrate(enabled)
    }

    fun setTrackerEnergyEnabled(enabled: Boolean) {
        appSettings.setTrackerEnergyEnabled(enabled)
    }

    fun setTrackerEnergyMode(mode: TrackerEnergyMode) {
        appSettings.setTrackerEnergyMode(mode)
    }

    fun setVitalsDataEnabled(enabled: Boolean) {
        appSettings.setVitalsDataEnabled(enabled)
        if (!enabled) {
            vitalsCheckJob?.cancel()
            deniedWithoutNewGrant = false
            _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NONE
        } else {
            onSettingsResumed()
        }
    }

    fun setVitalsTempUnit(unit: VitalsTempUnit) {
        appSettings.setVitalsTempUnit(unit)
    }

    fun setVitalsGlucoseUnit(unit: VitalsGlucoseUnit) {
        appSettings.setVitalsGlucoseUnit(unit)
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        appSettings.setDistanceUnit(unit)
    }

    fun onActivityDistanceToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit = {}
    ) {
        appSettings.setActivityDistanceEnabled(enabled)
        onActivitySwitchChanged(enabled, onLaunchPermissions)
    }

    fun onActivityExerciseToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit = {}
    ) {
        appSettings.setActivityExerciseEnabled(enabled)
        onActivitySwitchChanged(enabled, onLaunchPermissions)
    }

    fun onActivityTotalCaloriesToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit = {}
    ) {
        appSettings.setActivityTotalCaloriesEnabled(enabled)
        onActivitySwitchChanged(enabled, onLaunchPermissions)
    }

    private fun enabledActivityExtrasPermissions(gateway: HealthConnectGateway): Set<String> = buildSet {
        if (appSettings.activityDistanceEnabled.value) add(gateway.distancePermission())
        if (appSettings.activityExerciseEnabled.value) add(gateway.exercisePermission())
        if (appSettings.activityTotalCaloriesEnabled.value) add(gateway.totalCaloriesPermission())
    }

    private fun onActivitySwitchChanged(
        justEnabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit
    ) {
        val gateway = healthConnectGateway
        if (gateway == null) {
            if (!hasAnyActivityExtraEnabled()) {
                _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            }
            return
        }
        val enabledPerms = enabledActivityExtrasPermissions(gateway)
        if (enabledPerms.isEmpty()) {
            activityCheckJob?.cancel()
            activityDeniedWithoutNewGrant = false
            _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            return
        }
        activityCheckJob?.cancel()
        activityCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway) ?: return@launch
            when (availability) {
                HealthConnectAvailability.UNAVAILABLE -> {
                    _activityExtrasPermissionBannerState.value =
                        VitalsPermissionBannerState.UNAVAILABLE
                    return@launch
                }
                HealthConnectAvailability.UPDATE_REQUIRED -> {
                    _activityExtrasPermissionBannerState.value =
                        VitalsPermissionBannerState.UPDATE_REQUIRED
                    return@launch
                }
                HealthConnectAvailability.AVAILABLE -> Unit
            }
            val granted = readGrantedPermissionsSafe(gateway) ?: emptySet()
            val grantedActivity = granted.intersect(enabledPerms)
            preRequestGrantedActivity = grantedActivity
            if (grantedActivity.containsAll(enabledPerms)) {
                activityDeniedWithoutNewGrant = false
                _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            } else if (justEnabled && !activityDeniedWithoutNewGrant) {
                pendingHcRequest = PendingHcRequest.ACTIVITY_EXTRAS
                onLaunchPermissions(enabledPerms)
            } else if (activityDeniedWithoutNewGrant) {
                _activityExtrasPermissionBannerState.value =
                    VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            } else {
                _activityExtrasPermissionBannerState.value =
                    VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    fun onGrantActivityExtrasPermissionsClick(onLaunchPermissions: (Set<String>) -> Unit) {
        val gateway = healthConnectGateway ?: return
        val enabledPerms = enabledActivityExtrasPermissions(gateway)
        if (enabledPerms.isEmpty()) return
        activityCheckJob?.cancel()
        activityCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway) ?: return@launch
            when (availability) {
                HealthConnectAvailability.UNAVAILABLE -> {
                    _activityExtrasPermissionBannerState.value =
                        VitalsPermissionBannerState.UNAVAILABLE
                    return@launch
                }
                HealthConnectAvailability.UPDATE_REQUIRED -> {
                    _activityExtrasPermissionBannerState.value =
                        VitalsPermissionBannerState.UPDATE_REQUIRED
                    return@launch
                }
                HealthConnectAvailability.AVAILABLE -> Unit
            }
            val granted = readGrantedPermissionsSafe(gateway) ?: emptySet()
            val grantedActivity = granted.intersect(enabledPerms)
            preRequestGrantedActivity = grantedActivity
            if (grantedActivity.containsAll(enabledPerms)) {
                activityDeniedWithoutNewGrant = false
                _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            } else {
                pendingHcRequest = PendingHcRequest.ACTIVITY_EXTRAS
                onLaunchPermissions(enabledPerms)
            }
        }
    }

    fun onActivityExtrasPermissionsResult(returnedGranted: Set<String>) {
        val gateway = healthConnectGateway ?: return
        val enabledPerms = enabledActivityExtrasPermissions(gateway)
        if (enabledPerms.isEmpty()) {
            activityDeniedWithoutNewGrant = false
            _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            return
        }
        val newGranted = returnedGranted.intersect(enabledPerms)
        val addedNewGrant = (newGranted - preRequestGrantedActivity).isNotEmpty()
        preRequestGrantedActivity = newGranted
        _activityExtrasPermissionBannerState.value = when {
            newGranted.containsAll(enabledPerms) -> {
                activityDeniedWithoutNewGrant = false
                VitalsPermissionBannerState.NONE
            }
            !addedNewGrant -> {
                activityDeniedWithoutNewGrant = true
                VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            }
            else -> {
                activityDeniedWithoutNewGrant = false
                VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    private fun hasAnyActivityExtraEnabled(): Boolean =
        appSettings.activityDistanceEnabled.value ||
            appSettings.activityExerciseEnabled.value ||
            appSettings.activityTotalCaloriesEnabled.value

    fun onHealthConnectPermissionsResult(returnedGranted: Set<String>) {
        val target = pendingHcRequest
        pendingHcRequest = null
        when (target) {
            PendingHcRequest.ACTIVITY_EXTRAS -> {
                onActivityExtrasPermissionsResult(returnedGranted)
                if (appSettings.vitalsDataEnabled.value) {
                    val vitalsPerms = vitalsPermissions()
                    val grantedVitals = returnedGranted.intersect(vitalsPerms)
                    preRequestGrantedVitals = grantedVitals
                    if (vitalsPerms.isNotEmpty() && grantedVitals.containsAll(vitalsPerms)) {
                        deniedWithoutNewGrant = false
                        _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NONE
                    }
                }
            }
            PendingHcRequest.NUTRITION -> {
                onNutritionPermissionResult(returnedGranted)
            }
            PendingHcRequest.HYDRATION -> {
                onHydrationPermissionResult(returnedGranted)
            }
            PendingHcRequest.VITALS, null -> {
                onVitalsPermissionsResult(returnedGranted)
                if (hasAnyActivityExtraEnabled()) {
                    val gateway = healthConnectGateway
                    if (gateway != null) {
                        val enabledPerms = enabledActivityExtrasPermissions(gateway)
                        val grantedActivity = returnedGranted.intersect(enabledPerms)
                        preRequestGrantedActivity = grantedActivity
                        if (enabledPerms.isNotEmpty() && grantedActivity.containsAll(enabledPerms)) {
                            activityDeniedWithoutNewGrant = false
                            _activityExtrasPermissionBannerState.value =
                                VitalsPermissionBannerState.NONE
                        }
                    }
                }
            }
        }
    }

    fun consumeNutritionSnackbarResult() {
        _nutritionSnackbarResult.value = null
    }

    fun onNutritionWriteToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit
    ) {
        nutritionCheckJob?.cancel()
        if (!enabled) {
            _nutritionPermissionDeniedMessage.value = false
            appSettings.setHcNutritionWriteEnabled(false)
            return
        }
        val gateway = healthConnectGateway
        if (gateway == null) {
            appSettings.setHcNutritionWriteEnabled(false)
            _nutritionPermissionDeniedMessage.value = true
            return
        }
        _nutritionPermissionDeniedMessage.value = false
        nutritionCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway)
            if (availability != HealthConnectAvailability.AVAILABLE) {
                appSettings.setHcNutritionWriteEnabled(false)
                _nutritionSnackbarResult.value = NutritionExportSnackbarResult.UNAVAILABLE
                return@launch
            }
            val hasPermission = readHasNutritionWritePermissionSafe(gateway)
            if (hasPermission) {
                appSettings.setHcNutritionWriteEnabled(true)
            } else {
                appSettings.setHcNutritionWriteEnabled(false)
                pendingHcRequest = PendingHcRequest.NUTRITION
                onLaunchPermissions(setOf(gateway.nutritionWritePermission()))
            }
        }
    }

    fun onRequestNutritionPermissionClick(onLaunchPermissions: (Set<String>) -> Unit) {
        val gateway = healthConnectGateway ?: return
        nutritionCheckJob?.cancel()
        nutritionCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway)
            if (availability != HealthConnectAvailability.AVAILABLE) {
                _nutritionSnackbarResult.value = NutritionExportSnackbarResult.UNAVAILABLE
                return@launch
            }
            val hasPermission = readHasNutritionWritePermissionSafe(gateway)
            if (hasPermission) {
                _nutritionPermissionDeniedMessage.value = false
                if (!appSettings.hcNutritionWriteEnabled.value) {
                    appSettings.setHcNutritionWriteEnabled(true)
                } else {
                    nutritionSyncCoordinator.requestSync(NutritionSyncTrigger.MANUAL)
                }
            } else {
                pendingHcRequest = PendingHcRequest.NUTRITION
                onLaunchPermissions(setOf(gateway.nutritionWritePermission()))
            }
        }
    }

    fun onNutritionPermissionResult(returnedGranted: Set<String>) {
        val writePerm = healthConnectGateway?.nutritionWritePermission()
        val granted = writePerm != null && writePerm in returnedGranted
        if (granted) {
            _nutritionPermissionDeniedMessage.value = false
            if (!appSettings.hcNutritionWriteEnabled.value) {
                appSettings.setHcNutritionWriteEnabled(true)
            } else {
                nutritionSyncCoordinator.requestSync(NutritionSyncTrigger.MANUAL)
            }
        } else {
            if (!appSettings.hcNutritionWriteEnabled.value) {
                appSettings.setHcNutritionWriteEnabled(false)
                _nutritionPermissionDeniedMessage.value = true
            } else {
                _nutritionPermissionDeniedMessage.value = false
            }
        }
    }

    fun onSyncNutritionNowClick() {
        if (!nutritionExportUiState.value.canSyncNow) return
        viewModelScope.launch {
            nutritionSyncCoordinator.syncNow()
        }
    }

    fun onRemoveExportedNutritionClick() {
        if (_isRemovingExportedNutrition.value ||
            nutritionSyncCoordinator.status.value.state == NutritionSyncStateStatus.SYNCING
        ) {
            return
        }
        nutritionCheckJob?.cancel()
        _nutritionPermissionDeniedMessage.value = false
        viewModelScope.launch {
            _isRemovingExportedNutrition.value = true
            try {
                if (appSettings.hcNutritionWriteEnabled.value) {
                    appSettings.setHcNutritionWriteEnabled(false)
                }
                val result = nutritionSyncCoordinator.removeAllExportedRecords()
                _nutritionSnackbarResult.value = when (result.state) {
                    NutritionSyncStateStatus.NO_PERMISSION ->
                        NutritionExportSnackbarResult.REMOVE_NO_PERMISSION
                    NutritionSyncStateStatus.UNAVAILABLE ->
                        NutritionExportSnackbarResult.UNAVAILABLE
                    NutritionSyncStateStatus.ERROR ->
                        NutritionExportSnackbarResult.REMOVE_ERROR
                    NutritionSyncStateStatus.IDLE,
                    NutritionSyncStateStatus.DISABLED,
                    NutritionSyncStateStatus.SYNCING ->
                        NutritionExportSnackbarResult.REMOVED_SUCCESS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _nutritionSnackbarResult.value = NutritionExportSnackbarResult.REMOVE_ERROR
            } finally {
                _isRemovingExportedNutrition.value = false
            }
        }
    }

    fun consumeHydrationSnackbarResult() {
        _hydrationSnackbarResult.value = null
    }

    fun onHydrationWriteToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit
    ) {
        hydrationCheckJob?.cancel()
        if (!enabled) {
            _hydrationPermissionDeniedMessage.value = false
            appSettings.setHcHydrationWriteEnabled(false)
            return
        }
        val gateway = healthConnectGateway
        if (gateway == null) {
            appSettings.setHcHydrationWriteEnabled(false)
            _hydrationPermissionDeniedMessage.value = true
            return
        }
        _hydrationPermissionDeniedMessage.value = false
        hydrationCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway)
            if (availability != HealthConnectAvailability.AVAILABLE) {
                appSettings.setHcHydrationWriteEnabled(false)
                _hydrationSnackbarResult.value = HydrationExportSnackbarResult.UNAVAILABLE
                return@launch
            }
            val hasPermission = readHasHydrationWritePermissionSafe(gateway)
            if (hasPermission) {
                appSettings.setHcHydrationWriteEnabled(true)
            } else {
                appSettings.setHcHydrationWriteEnabled(false)
                pendingHcRequest = PendingHcRequest.HYDRATION
                onLaunchPermissions(setOf(gateway.hydrationWritePermission()))
            }
        }
    }

    fun onRequestHydrationPermissionClick(onLaunchPermissions: (Set<String>) -> Unit) {
        val gateway = healthConnectGateway ?: return
        hydrationCheckJob?.cancel()
        hydrationCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway)
            if (availability != HealthConnectAvailability.AVAILABLE) {
                _hydrationSnackbarResult.value = HydrationExportSnackbarResult.UNAVAILABLE
                return@launch
            }
            val hasPermission = readHasHydrationWritePermissionSafe(gateway)
            if (hasPermission) {
                _hydrationPermissionDeniedMessage.value = false
                if (!appSettings.hcHydrationWriteEnabled.value) {
                    appSettings.setHcHydrationWriteEnabled(true)
                } else {
                    hydrationSyncCoordinator.requestSync(HydrationSyncTrigger.MANUAL)
                }
            } else {
                pendingHcRequest = PendingHcRequest.HYDRATION
                onLaunchPermissions(setOf(gateway.hydrationWritePermission()))
            }
        }
    }

    fun onHydrationPermissionResult(returnedGranted: Set<String>) {
        val writePerm = healthConnectGateway?.hydrationWritePermission()
        val granted = writePerm != null && writePerm in returnedGranted
        if (granted) {
            _hydrationPermissionDeniedMessage.value = false
            if (!appSettings.hcHydrationWriteEnabled.value) {
                appSettings.setHcHydrationWriteEnabled(true)
            } else {
                hydrationSyncCoordinator.requestSync(HydrationSyncTrigger.MANUAL)
            }
        } else {
            if (!appSettings.hcHydrationWriteEnabled.value) {
                appSettings.setHcHydrationWriteEnabled(false)
                _hydrationPermissionDeniedMessage.value = true
            } else {
                _hydrationPermissionDeniedMessage.value = false
            }
        }
    }

    fun onSyncHydrationNowClick() {
        if (!hydrationExportUiState.value.canSyncNow) return
        viewModelScope.launch {
            hydrationSyncCoordinator.syncNow()
        }
    }

    fun onRemoveExportedHydrationClick() {
        if (_isRemovingExportedHydration.value ||
            hydrationSyncCoordinator.status.value.state == HydrationSyncStateStatus.SYNCING
        ) {
            return
        }
        hydrationCheckJob?.cancel()
        _hydrationPermissionDeniedMessage.value = false
        viewModelScope.launch {
            _isRemovingExportedHydration.value = true
            try {
                if (appSettings.hcHydrationWriteEnabled.value) {
                    appSettings.setHcHydrationWriteEnabled(false)
                }
                val result = hydrationSyncCoordinator.removeAllExportedRecords()
                _hydrationSnackbarResult.value = when (result.state) {
                    HydrationSyncStateStatus.NO_PERMISSION ->
                        HydrationExportSnackbarResult.REMOVE_NO_PERMISSION
                    HydrationSyncStateStatus.UNAVAILABLE ->
                        HydrationExportSnackbarResult.UNAVAILABLE
                    HydrationSyncStateStatus.ERROR ->
                        HydrationExportSnackbarResult.REMOVE_ERROR
                    HydrationSyncStateStatus.IDLE,
                    HydrationSyncStateStatus.DISABLED,
                    HydrationSyncStateStatus.SYNCING ->
                        HydrationExportSnackbarResult.REMOVED_SUCCESS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _hydrationSnackbarResult.value = HydrationExportSnackbarResult.REMOVE_ERROR
            } finally {
                _isRemovingExportedHydration.value = false
            }
        }
    }

    fun onVitalsSwitchToggled(
        enabled: Boolean,
        onLaunchPermissions: (Set<String>) -> Unit
    ) {
        appSettings.setVitalsDataEnabled(enabled)
        if (!enabled) {
            vitalsCheckJob?.cancel()
            deniedWithoutNewGrant = false
            _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NONE
            return
        }
        val gateway = healthConnectGateway ?: return
        vitalsCheckJob?.cancel()
        vitalsCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway) ?: return@launch
            when (availability) {
                HealthConnectAvailability.UNAVAILABLE -> {
                    _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UNAVAILABLE
                    return@launch
                }
                HealthConnectAvailability.UPDATE_REQUIRED -> {
                    _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UPDATE_REQUIRED
                    return@launch
                }
                HealthConnectAvailability.AVAILABLE -> Unit
            }
            val granted = readGrantedPermissionsSafe(gateway) ?: emptySet()
            val vitalsPerms = gateway.vitalsPermissions()
            val grantedVitals = granted.intersect(vitalsPerms)
            preRequestGrantedVitals = grantedVitals
            if (vitalsPerms.isNotEmpty() && grantedVitals.containsAll(vitalsPerms)) {
                deniedWithoutNewGrant = false
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NONE
            } else if (grantedVitals.isEmpty() && !deniedWithoutNewGrant) {
                pendingHcRequest = PendingHcRequest.VITALS
                onLaunchPermissions(vitalsPerms)
            } else if (deniedWithoutNewGrant) {
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            } else {
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    fun onGrantVitalsPermissionsClick(onLaunchPermissions: (Set<String>) -> Unit) {
        val gateway = healthConnectGateway ?: return
        vitalsCheckJob?.cancel()
        vitalsCheckJob = viewModelScope.launch {
            val availability = readAvailabilitySafe(gateway) ?: return@launch
            when (availability) {
                HealthConnectAvailability.UNAVAILABLE -> {
                    _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UNAVAILABLE
                    return@launch
                }
                HealthConnectAvailability.UPDATE_REQUIRED -> {
                    _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UPDATE_REQUIRED
                    return@launch
                }
                HealthConnectAvailability.AVAILABLE -> Unit
            }
            val granted = readGrantedPermissionsSafe(gateway) ?: emptySet()
            val vitalsPerms = gateway.vitalsPermissions()
            val grantedVitals = granted.intersect(vitalsPerms)
            preRequestGrantedVitals = grantedVitals
            if (vitalsPerms.isNotEmpty() && grantedVitals.containsAll(vitalsPerms)) {
                deniedWithoutNewGrant = false
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.NONE
            } else {
                pendingHcRequest = PendingHcRequest.VITALS
                onLaunchPermissions(vitalsPerms)
            }
        }
    }

    fun onVitalsPermissionsResult(returnedGranted: Set<String>) {
        val vitalsPerms = vitalsPermissions()
        val newGranted = returnedGranted.intersect(vitalsPerms)
        val addedNewGrant = (newGranted - preRequestGrantedVitals).isNotEmpty()
        preRequestGrantedVitals = newGranted
        _vitalsPermissionBannerState.value = when {
            vitalsPerms.isNotEmpty() && newGranted.containsAll(vitalsPerms) -> {
                deniedWithoutNewGrant = false
                VitalsPermissionBannerState.NONE
            }
            !addedNewGrant -> {
                deniedWithoutNewGrant = true
                VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            }
            else -> {
                deniedWithoutNewGrant = false
                VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    fun onSettingsResumed(hasNotificationPermission: Boolean? = null) {
        if (hasNotificationPermission != null) {
            refreshReminderPermissionStatus(hasNotificationPermission)
        }
        try {
            reminderScheduler.rescheduleAll()
        } catch (_: Exception) {}

        val gateway = healthConnectGateway ?: return
        if (appSettings.vitalsDataEnabled.value) {
            vitalsCheckJob?.cancel()
            vitalsCheckJob = viewModelScope.launch {
                refreshVitalsPermissionStatusInternal(gateway)
            }
        }
        if (hasAnyActivityExtraEnabled()) {
            activityCheckJob?.cancel()
            activityCheckJob = viewModelScope.launch {
                refreshActivityPermissionStatusInternal(gateway)
            }
        } else {
            _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
        }
        if (appSettings.hcNutritionWriteEnabled.value &&
            nutritionSyncCoordinator.status.value.state != NutritionSyncStateStatus.SYNCING
        ) {
            nutritionSyncCoordinator.requestSync(NutritionSyncTrigger.APP_RESUME)
        }
        if (appSettings.hcHydrationWriteEnabled.value &&
            hydrationSyncCoordinator.status.value.state != HydrationSyncStateStatus.SYNCING
        ) {
            hydrationSyncCoordinator.requestSync(HydrationSyncTrigger.APP_RESUME)
        }
    }

    private suspend fun refreshActivityPermissionStatusInternal(gateway: HealthConnectGateway) {
        val enabledPerms = enabledActivityExtrasPermissions(gateway)
        if (enabledPerms.isEmpty()) {
            _activityExtrasPermissionBannerState.value = VitalsPermissionBannerState.NONE
            return
        }
        val availability = readAvailabilitySafe(gateway) ?: return
        when (availability) {
            HealthConnectAvailability.UNAVAILABLE -> {
                _activityExtrasPermissionBannerState.value =
                    VitalsPermissionBannerState.UNAVAILABLE
                return
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                _activityExtrasPermissionBannerState.value =
                    VitalsPermissionBannerState.UPDATE_REQUIRED
                return
            }
            HealthConnectAvailability.AVAILABLE -> Unit
        }
        val granted = readGrantedPermissionsSafe(gateway) ?: return
        val grantedActivity = granted.intersect(enabledPerms)
        val gainedSinceLast = (grantedActivity - preRequestGrantedActivity).isNotEmpty()
        preRequestGrantedActivity = grantedActivity
        _activityExtrasPermissionBannerState.value = when {
            grantedActivity.containsAll(enabledPerms) -> {
                activityDeniedWithoutNewGrant = false
                VitalsPermissionBannerState.NONE
            }
            activityDeniedWithoutNewGrant && !gainedSinceLast ->
                VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            else -> {
                activityDeniedWithoutNewGrant = false
                VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    private suspend fun refreshVitalsPermissionStatusInternal(gateway: HealthConnectGateway) {
        val availability = readAvailabilitySafe(gateway) ?: return
        when (availability) {
            HealthConnectAvailability.UNAVAILABLE -> {
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UNAVAILABLE
                return
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                _vitalsPermissionBannerState.value = VitalsPermissionBannerState.UPDATE_REQUIRED
                return
            }
            HealthConnectAvailability.AVAILABLE -> Unit
        }
        val granted = readGrantedPermissionsSafe(gateway) ?: return
        val vitalsPerms = gateway.vitalsPermissions()
        val grantedVitals = granted.intersect(vitalsPerms)
        val gainedSinceLast = (grantedVitals - preRequestGrantedVitals).isNotEmpty()
        preRequestGrantedVitals = grantedVitals
        _vitalsPermissionBannerState.value = when {
            vitalsPerms.isNotEmpty() && grantedVitals.containsAll(vitalsPerms) -> {
                deniedWithoutNewGrant = false
                VitalsPermissionBannerState.NONE
            }
            deniedWithoutNewGrant && !gainedSinceLast ->
                VitalsPermissionBannerState.DENIED_OPEN_SETTINGS
            else -> {
                deniedWithoutNewGrant = false
                VitalsPermissionBannerState.NEEDS_GRANT
            }
        }
    }

    private suspend fun readAvailabilitySafe(gateway: HealthConnectGateway): HealthConnectAvailability? =
        try {
            gateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun readGrantedPermissionsSafe(gateway: HealthConnectGateway): Set<String>? =
        try {
            gateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun readHasNutritionWritePermissionSafe(gateway: HealthConnectGateway): Boolean =
        try {
            gateway.hasNutritionWritePermission() ||
                gateway.nutritionWritePermission() in gateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    private suspend fun readHasHydrationWritePermissionSafe(gateway: HealthConnectGateway): Boolean =
        try {
            gateway.hasHydrationWritePermission() ||
                gateway.hydrationWritePermission() in gateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    fun setWeightUnit(unit: WeightUnit) {
        val current = profileSettings.value
        appSettings.updateProfileSettings(current.copy(weightUnit = unit))
    }

    fun setHeightUnit(unit: HeightUnit) {
        val current = profileSettings.value
        appSettings.updateProfileSettings(current.copy(heightUnit = unit))
    }

    fun refreshReminderPermissionStatus(hasPermission: Boolean) {
        val config = remindersConfig.value
        val hasAnyReminderOn = config.masterEnabled && config.allReminders().any { it.enabled }
        if (!hasAnyReminderOn) {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NONE
        } else if (hasPermission) {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NONE
        } else if (_reminderPermissionBannerState.value == ReminderPermissionBannerState.NONE) {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NEEDS_GRANT
        }
    }

    fun setRemindersConfig(config: RemindersConfig) {
        appSettings.setRemindersConfig(config)
        reminderScheduler.rescheduleAll(config)
    }

    fun setMasterRemindersEnabled(
        enabled: Boolean,
        hasPermission: Boolean = true,
        onRequestPermission: () -> Unit = {}
    ) {
        val updated = remindersConfig.value.copy(masterEnabled = enabled)
        setRemindersConfig(updated)
        if (enabled) {
            if (!hasPermission) {
                _reminderPermissionBannerState.value = ReminderPermissionBannerState.NEEDS_GRANT
                onRequestPermission()
            } else {
                _reminderPermissionBannerState.value = ReminderPermissionBannerState.NONE
            }
        } else {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NONE
        }
    }

    fun toggleReminder(
        id: ReminderId,
        enabled: Boolean,
        hasPermission: Boolean = true,
        onRequestPermission: () -> Unit = {}
    ) {
        val current = remindersConfig.value
        val updated = current.update(id) { it.copy(enabled = enabled) }
        setRemindersConfig(updated)
        if (enabled && current.masterEnabled) {
            if (!hasPermission) {
                _reminderPermissionBannerState.value = ReminderPermissionBannerState.NEEDS_GRANT
                onRequestPermission()
            }
        }
    }

    fun updateReminderTime(id: ReminderId, time: LocalTime) {
        val updated = remindersConfig.value.update(id) { it.copy(time = time) }
        setRemindersConfig(updated)
    }

    fun updateReminderDays(id: ReminderId, days: Set<DayOfWeek>) {
        val updated = remindersConfig.value.update(id) { it.copy(days = days) }
        setRemindersConfig(updated)
    }

    fun onNotificationPermissionResult(granted: Boolean, shouldShowRationale: Boolean) {
        if (granted) {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NONE
        } else if (!shouldShowRationale) {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.DENIED_OPEN_SETTINGS
        } else {
            _reminderPermissionBannerState.value = ReminderPermissionBannerState.NEEDS_GRANT
        }
    }

    fun resetCalorieTarget() {
        appSettings.setCalorieTargetKcal(null)
    }
}
