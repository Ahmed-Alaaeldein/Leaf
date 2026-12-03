package com.example.settings.ui

import androidx.lifecycle.ViewModel
import com.example.R
import com.example.settings.data.AppSettings
import com.example.settings.data.MuscleMappingMode
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.settings.icon.LauncherIconManager
import com.example.settings.icon.LauncherIconOption
import com.example.settings.icon.NoOpLauncherIconManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(
    private val appSettings: AppSettings,
    val lastBackupTimestampMs: StateFlow<Long> = MutableStateFlow(0L),
    private val launcherIconManager: LauncherIconManager = NoOpLauncherIconManager
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = appSettings.themeMode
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

    val launcherIconOptions: List<LauncherIconOption> = launcherIconManager.options

    private val _selectedIconId = MutableStateFlow(launcherIconManager.current().id)
    val selectedIconId: StateFlow<String> = _selectedIconId.asStateFlow()

    private val _iconSwitchErrorRes = MutableStateFlow<Int?>(null)
    val iconSwitchErrorRes: StateFlow<Int?> = _iconSwitchErrorRes.asStateFlow()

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

    fun setMuscleMappingMode(mode: MuscleMappingMode) {
        appSettings.setMuscleMappingMode(mode)
    }

    fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {
        appSettings.setOnlineBarcodeLookupEnabled(enabled)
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

    fun setWeightUnit(unit: WeightUnit) {
        val current = profileSettings.value
        appSettings.updateProfileSettings(current.copy(weightUnit = unit))
    }

    fun setHeightUnit(unit: HeightUnit) {
        val current = profileSettings.value
        appSettings.updateProfileSettings(current.copy(heightUnit = unit))
    }

    fun resetCalorieTarget() {
        appSettings.setCalorieTargetKcal(null)
    }
}
