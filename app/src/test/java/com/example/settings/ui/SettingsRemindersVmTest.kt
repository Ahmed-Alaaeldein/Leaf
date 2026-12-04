package com.example.settings.ui

import com.example.reminders.data.ReminderScheduler
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersConfig
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRemindersVmTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAppSettings(initialConfig: RemindersConfig = RemindersConfig()) : AppSettings {
        private val _remindersConfig = MutableStateFlow(initialConfig)
        override val remindersConfig: StateFlow<RemindersConfig> = _remindersConfig

        override fun setRemindersConfig(config: RemindersConfig) {
            _remindersConfig.value = config
        }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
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

    private class FakeScheduler : ReminderScheduler {
        var lastRescheduledConfig: RemindersConfig? = null
        var cancelAllCount = 0

        override fun rescheduleAll(config: RemindersConfig?) {
            lastRescheduledConfig = config
        }

        override fun cancelAll() {
            cancelAllCount++
        }
    }

    @Test
    fun toggleOnWithoutPermRequestsPerm() {
        val fakeSettings = FakeAppSettings()
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        var requestedPermission = false
        vm.setMasterRemindersEnabled(
            enabled = true,
            hasPermission = false,
            onRequestPermission = { requestedPermission = true }
        )

        assertTrue("Master switch must be enabled", fakeSettings.remindersConfig.value.masterEnabled)
        assertTrue("Must request notification permission", requestedPermission)
        assertEquals(ReminderPermissionBannerState.NEEDS_GRANT, vm.reminderPermissionBannerState.value)
    }

    @Test
    fun permDeniedShowsPromptState() {
        val fakeSettings = FakeAppSettings(RemindersConfig(masterEnabled = true))
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        // Denied with shouldShowRationale = true (first denial)
        vm.onNotificationPermissionResult(granted = false, shouldShowRationale = true)

        assertEquals(ReminderPermissionBannerState.NEEDS_GRANT, vm.reminderPermissionBannerState.value)
    }

    @Test
    fun permPermanentDeniedShowsSettingsCta() {
        val fakeSettings = FakeAppSettings(RemindersConfig(masterEnabled = true))
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        // Denied with shouldShowRationale = false (permanent denial / Don't ask again)
        vm.onNotificationPermissionResult(granted = false, shouldShowRationale = false)

        assertEquals(ReminderPermissionBannerState.DENIED_OPEN_SETTINGS, vm.reminderPermissionBannerState.value)
    }

    @Test
    fun masterToggleOffCancelsAllAlarms() {
        val fakeSettings = FakeAppSettings(RemindersConfig(masterEnabled = true))
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        vm.setMasterRemindersEnabled(enabled = false)

        assertFalse("Master switch must be disabled", fakeSettings.remindersConfig.value.masterEnabled)
        assertEquals("Banner must be cleared when master is off", ReminderPermissionBannerState.NONE, vm.reminderPermissionBannerState.value)
        assertEquals(fakeSettings.remindersConfig.value, fakeScheduler.lastRescheduledConfig)
    }

    @Test
    fun resumedWithGrantedPermClearsBanner() {
        val fakeSettings = FakeAppSettings(RemindersConfig(masterEnabled = true))
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        // Previously in prompt state
        vm.onNotificationPermissionResult(granted = false, shouldShowRationale = true)
        assertEquals(ReminderPermissionBannerState.NEEDS_GRANT, vm.reminderPermissionBannerState.value)

        // User returned from settings or granted -> resume with hasNotificationPermission = true
        vm.onSettingsResumed(hasNotificationPermission = true)
        assertEquals(ReminderPermissionBannerState.NONE, vm.reminderPermissionBannerState.value)
    }

    @Test
    fun updateReminderTimeUpdatesConfigAndScheduler() {
        val fakeSettings = FakeAppSettings()
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        val newTime = LocalTime.of(7, 30)
        vm.updateReminderTime(ReminderId.MEAL_BREAKFAST, newTime)

        assertEquals(newTime, fakeSettings.remindersConfig.value.breakfast.time)
        assertEquals(fakeSettings.remindersConfig.value, fakeScheduler.lastRescheduledConfig)
    }

    @Test
    fun updateReminderDaysUpdatesConfigAndScheduler() {
        val fakeSettings = FakeAppSettings()
        val fakeScheduler = FakeScheduler()
        val vm = SettingsViewModel(appSettings = fakeSettings, reminderScheduler = fakeScheduler)

        val newDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY)
        vm.updateReminderDays(ReminderId.WORKOUT, newDays)

        assertEquals(newDays, fakeSettings.remindersConfig.value.workout.days)
        assertEquals(fakeSettings.remindersConfig.value, fakeScheduler.lastRescheduledConfig)
    }
}
