package com.example.settings.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
class SettingsVitalsVmTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSettings : AppSettings {
        private val _vitalsEnabled = MutableStateFlow(false)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsEnabled
        override fun setVitalsDataEnabled(enabled: Boolean) {
            _vitalsEnabled.value = enabled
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

    private class FakeGateway : HealthConnectGateway {
        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
        var granted: Set<String> = emptySet()

        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.CALORIES"
        override fun distancePermission(): String = "perm.DISTANCE"
        override fun exercisePermission(): String = "perm.EXERCISE"
        override fun totalCaloriesPermission(): String = "perm.TOTAL_CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
            error("unused")
        override fun createHealthConnectSettingsIntent(): Intent = error("unused")
        override suspend fun getAvailability(): HealthConnectAvailability = availability
        override suspend fun getGrantedPermissions(): Set<String> = granted
        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            error("unused")
    }

    @Test
    fun vitalsEnabledDefaultsFalseAndPersists() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        assertFalse(vm.vitalsDataEnabled.value)
        var launched = false
        vm.onVitalsSwitchToggled(true) { launched = true }
        advanceUntilIdle()

        assertTrue(vm.vitalsDataEnabled.value)
        assertTrue(launched)

        vm.onVitalsSwitchToggled(false) {}
        assertFalse(vm.vitalsDataEnabled.value)
        assertEquals(VitalsPermissionBannerState.NONE, vm.vitalsPermissionBannerState.value)
    }

    @Test
    fun permissionDenialShowsInstructionState() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        var launchCount = 0
        vm.onVitalsSwitchToggled(true) { launchCount++ }
        advanceUntilIdle()
        assertEquals(1, launchCount)

        // System dialog dismissed with zero new grants -> DENIED_OPEN_SETTINGS
        vm.onVitalsPermissionsResult(emptySet())
        assertEquals(VitalsPermissionBannerState.DENIED_OPEN_SETTINGS, vm.vitalsPermissionBannerState.value)

        // Resuming without granting still preserves instruction banner
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(VitalsPermissionBannerState.DENIED_OPEN_SETTINGS, vm.vitalsPermissionBannerState.value)

        // Toggling off resets the denial banner
        vm.onVitalsSwitchToggled(false) {}
        assertEquals(VitalsPermissionBannerState.NONE, vm.vitalsPermissionBannerState.value)
    }

    @Test
    fun partialNewGrantKeepsNeedsGrantState() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)
        val sleepPerm = HealthConnectGateway.DEFAULT_VITALS_PERMISSIONS.values.first()

        vm.onGrantVitalsPermissionsClick {}
        advanceUntilIdle()

        vm.onVitalsPermissionsResult(setOf(sleepPerm))
        assertEquals(VitalsPermissionBannerState.NEEDS_GRANT, vm.vitalsPermissionBannerState.value)

        // Subsequent dismissal without any NEW grant triggers DENIED_OPEN_SETTINGS
        vm.onVitalsPermissionsResult(setOf(sleepPerm))
        assertEquals(VitalsPermissionBannerState.DENIED_OPEN_SETTINGS, vm.vitalsPermissionBannerState.value)
    }

    @Test
    fun allGrantedClearsPermissionBanner() = runTest {
        val settings = FakeSettings().apply { setVitalsDataEnabled(true) }
        val allPerms = HealthConnectGateway.DEFAULT_VITALS_PERMISSIONS.values.toSet()
        val gateway = FakeGateway().apply { granted = allPerms }
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        vm.onVitalsPermissionsResult(emptySet())
        assertEquals(VitalsPermissionBannerState.DENIED_OPEN_SETTINGS, vm.vitalsPermissionBannerState.value)

        // User grants all permissions in Health Connect settings and resumes
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(VitalsPermissionBannerState.NONE, vm.vitalsPermissionBannerState.value)
    }

    @Test
    fun unavailableAndUpdateMapBannerState() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway().apply { availability = HealthConnectAvailability.UNAVAILABLE }
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        var launched = false
        vm.onVitalsSwitchToggled(true) { launched = true }
        advanceUntilIdle()
        assertFalse(launched)
        assertEquals(VitalsPermissionBannerState.UNAVAILABLE, vm.vitalsPermissionBannerState.value)

        gateway.availability = HealthConnectAvailability.UPDATE_REQUIRED
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(VitalsPermissionBannerState.UPDATE_REQUIRED, vm.vitalsPermissionBannerState.value)
    }
}
