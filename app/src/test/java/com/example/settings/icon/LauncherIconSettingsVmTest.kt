package com.example.settings.icon

import com.example.R
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.ui.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherIconSettingsVmTest {

    private class StubAppSettings : AppSettings {
        private val _themeMode = MutableStateFlow(ThemeMode.DARK)
        override val themeMode: StateFlow<ThemeMode> = _themeMode
        override fun setThemeMode(mode: ThemeMode) {
            _themeMode.value = mode
        }

        private val _profile = MutableStateFlow(ProfileSettings())
        override val profileSettings: StateFlow<ProfileSettings> = _profile
        override fun updateProfileSettings(settings: ProfileSettings) {
            _profile.value = settings
        }

        private val _profileSaved = MutableStateFlow(false)
        override val profileSaved: StateFlow<Boolean> = _profileSaved
        override fun setProfileSaved(saved: Boolean) {
            _profileSaved.value = saved
        }

        private val _firstRunDone = MutableStateFlow(true)
        override val firstRunDone: StateFlow<Boolean> = _firstRunDone
        override fun setFirstRunDone(done: Boolean) {
            _firstRunDone.value = done
        }

        override fun isFirstRunDoneSync(): Boolean = true

        private val _calorieTarget = MutableStateFlow<Double?>(null)
        override val calorieTargetKcal: StateFlow<Double?> = _calorieTarget
        override fun setCalorieTargetKcal(target: Double?) {
            _calorieTarget.value = target
        }

        private val _energyMigrationDone = MutableStateFlow(true)
        override val energyMigrationPromptDone: StateFlow<Boolean> = _energyMigrationDone
        override fun setEnergyMigrationPromptDone(done: Boolean) {
            _energyMigrationDone.value = done
        }

        private val _foodFilter = MutableStateFlow("ALL")
        override val foodSourceFilter: StateFlow<String> = _foodFilter
        override fun setFoodSourceFilter(source: String) {
            _foodFilter.value = source
        }

        private val _exerciseFilter = MutableStateFlow("ALL")
        override val exerciseSourceFilter: StateFlow<String> = _exerciseFilter
        override fun setExerciseSourceFilter(source: String) {
            _exerciseFilter.value = source
        }

        private val _tabMode = MutableStateFlow(WorkoutsTabMode.WORKOUT)
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = _tabMode
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {
            _tabMode.value = mode
        }

        private val _collapsed = MutableStateFlow(false)
        override val muscleMapCollapsed: StateFlow<Boolean> = _collapsed
        override fun setMuscleMapCollapsed(collapsed: Boolean) {
            _collapsed.value = collapsed
        }

        private val _onlineBarcode = MutableStateFlow(false)
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = _onlineBarcode
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {
            _onlineBarcode.value = enabled
        }
    }

    private class FakeLauncherIconManager : LauncherIconManager {
        override val options: List<LauncherIconOption> = LAUNCHER_ICON_OPTIONS
        var currentOption: LauncherIconOption = options.first { it.isDefault }
        var throwOnSelect: Throwable? = null

        override fun current(): LauncherIconOption = currentOption

        override fun select(option: LauncherIconOption) {
            throwOnSelect?.let { throw it }
            currentOption = option
        }
    }

    private val optionA = LAUNCHER_ICON_OPTIONS.first { it.isDefault }
    private val optionB = LAUNCHER_ICON_OPTIONS.first { !it.isDefault }

    @Test
    fun selectSuccessUpdatesIconAndClearsError() {
        val manager = FakeLauncherIconManager()
        manager.throwOnSelect = SecurityException("denied")
        val vm = SettingsViewModel(StubAppSettings(), launcherIconManager = manager)

        vm.selectLauncherIcon(optionB)
        assertEquals(R.string.app_icon_error_switch, vm.iconSwitchErrorRes.value)
        assertEquals(optionA.id, vm.selectedIconId.value)

        manager.throwOnSelect = null
        vm.selectLauncherIcon(optionB)
        assertNull(vm.iconSwitchErrorRes.value)
        assertEquals(optionB.id, vm.selectedIconId.value)
    }

    @Test
    fun selectSecurityExceptionKeepsSelectionSetsError() {
        val manager = FakeLauncherIconManager()
        val vm = SettingsViewModel(StubAppSettings(), launcherIconManager = manager)
        manager.throwOnSelect = SecurityException("blocked by launcher")

        vm.selectLauncherIcon(optionB)

        assertEquals(optionA.id, vm.selectedIconId.value)
        assertEquals(R.string.app_icon_error_switch, vm.iconSwitchErrorRes.value)
    }

    @Test
    fun selectGenericExceptionKeepsSelectionSetsError() {
        val manager = FakeLauncherIconManager()
        val vm = SettingsViewModel(StubAppSettings(), launcherIconManager = manager)
        manager.throwOnSelect = IllegalStateException("pm failure")

        vm.selectLauncherIcon(optionB)

        assertEquals(optionA.id, vm.selectedIconId.value)
        assertEquals(R.string.app_icon_error_switch, vm.iconSwitchErrorRes.value)
    }

    @Test(expected = CancellationException::class)
    fun selectCancellationExceptionRethrowsNoError() {
        val manager = FakeLauncherIconManager()
        val vm = SettingsViewModel(StubAppSettings(), launcherIconManager = manager)
        manager.throwOnSelect = CancellationException("cancelled")

        vm.selectLauncherIcon(optionB)
    }
}
