package com.example.settings.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.DistanceUnit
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
class ActivitySettingsVmTest {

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
        private val _vitalsOn = MutableStateFlow(false)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsOn
        override fun setVitalsDataEnabled(enabled: Boolean) {
            _vitalsOn.value = enabled
        }

        private val _distanceOn = MutableStateFlow(true)
        override val activityDistanceEnabled: StateFlow<Boolean> = _distanceOn
        override fun setActivityDistanceEnabled(enabled: Boolean) {
            _distanceOn.value = enabled
        }

        private val _exerciseOn = MutableStateFlow(true)
        override val activityExerciseEnabled: StateFlow<Boolean> = _exerciseOn
        override fun setActivityExerciseEnabled(enabled: Boolean) {
            _exerciseOn.value = enabled
        }

        private val _totalCalOn = MutableStateFlow(true)
        override val activityTotalCaloriesEnabled: StateFlow<Boolean> = _totalCalOn
        override fun setActivityTotalCaloriesEnabled(enabled: Boolean) {
            _totalCalOn.value = enabled
        }

        private val _distanceUnit = MutableStateFlow(DistanceUnit.KILOMETERS)
        override val distanceUnit: StateFlow<DistanceUnit> = _distanceUnit
        override fun setDistanceUnit(unit: DistanceUnit) {
            _distanceUnit.value = unit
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
    fun threeTogglesAndUnitPersistIndependently() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        assertTrue(vm.activityDistanceEnabled.value)
        assertTrue(vm.activityExerciseEnabled.value)
        assertTrue(vm.activityTotalCaloriesEnabled.value)
        assertEquals(DistanceUnit.KILOMETERS, vm.distanceUnit.value)

        vm.onActivityDistanceToggled(false)
        vm.onActivityTotalCaloriesToggled(false)
        vm.setDistanceUnit(DistanceUnit.MILES)
        advanceUntilIdle()

        assertFalse(vm.activityDistanceEnabled.value)
        assertTrue(vm.activityExerciseEnabled.value)
        assertFalse(vm.activityTotalCaloriesEnabled.value)
        assertEquals(DistanceUnit.MILES, vm.distanceUnit.value)
    }

    @Test
    fun activityPermissionDenialIsolatesFromVitals() = runTest {
        val settings = FakeSettings().apply { setVitalsDataEnabled(true) }
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        var requestedPerms: Set<String> = emptySet()
        vm.onGrantActivityExtrasPermissionsClick { requestedPerms = it }
        advanceUntilIdle()

        assertEquals(setOf("perm.DISTANCE", "perm.EXERCISE", "perm.TOTAL_CALORIES"), requestedPerms)
        vm.onHealthConnectPermissionsResult(emptySet())

        assertEquals(
            VitalsPermissionBannerState.DENIED_OPEN_SETTINGS,
            vm.activityExtrasPermissionBannerState.value
        )
        assertEquals(VitalsPermissionBannerState.NONE, vm.vitalsPermissionBannerState.value)
    }

    @Test
    fun resumingAfterGrantClearsActivityBanner() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        vm.onGrantActivityExtrasPermissionsClick {}
        advanceUntilIdle()
        vm.onHealthConnectPermissionsResult(emptySet())
        assertEquals(
            VitalsPermissionBannerState.DENIED_OPEN_SETTINGS,
            vm.activityExtrasPermissionBannerState.value
        )

        gateway.granted = setOf("perm.DISTANCE", "perm.EXERCISE", "perm.TOTAL_CALORIES")
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(VitalsPermissionBannerState.NONE, vm.activityExtrasPermissionBannerState.value)
    }

    @Test
    fun unavailableAndUpdateMapActivityBanner() = runTest {
        val settings = FakeSettings()
        val gateway = FakeGateway().apply { availability = HealthConnectAvailability.UNAVAILABLE }
        val vm = SettingsViewModel(appSettings = settings, healthConnectGateway = gateway)

        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(
            VitalsPermissionBannerState.UNAVAILABLE,
            vm.activityExtrasPermissionBannerState.value
        )

        gateway.availability = HealthConnectAvailability.UPDATE_REQUIRED
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(
            VitalsPermissionBannerState.UPDATE_REQUIRED,
            vm.activityExtrasPermissionBannerState.value
        )
    }
}
