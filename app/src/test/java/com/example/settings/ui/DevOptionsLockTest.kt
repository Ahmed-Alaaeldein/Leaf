package com.example.settings.ui

import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DevOptionsLockTest {

    private class FakeAppSettings(initialUnlocked: Boolean) : AppSettings {
        private val _unlocked = MutableStateFlow(initialUnlocked)
        override val developerOptionsUnlocked: StateFlow<Boolean> = _unlocked.asStateFlow()
        override fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
            _unlocked.value = unlocked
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

    @Before
    fun setUp() {
        TabSwitchDiagnosticsTracker.resetForTesting()
    }

    @After
    fun tearDown() {
        TabSwitchDiagnosticsTracker.resetForTesting()
    }

    private class FakeStackSamplerControl : StackSamplerControl {
        var startCount = 0
        var stopCount = 0
        var running = false

        override fun start() {
            startCount++
            running = true
        }

        override fun stop() {
            stopCount++
            running = false
        }
    }

    @Test
    fun lockingDisablesDiagnosticsTracking() {
        val settings = FakeAppSettings(initialUnlocked = true)
        val viewModel = SettingsViewModel(appSettings = settings)

        TabSwitchDiagnosticsTracker.setEnabled(true)
        assertTrue(TabSwitchDiagnosticsTracker.isEnabled)
        assertTrue(TabSwitchDiagnosticsTracker.enabledFlow.value)

        viewModel.setDeveloperOptionsUnlocked(false)

        assertFalse(viewModel.developerOptionsUnlocked.value)
        assertFalse(TabSwitchDiagnosticsTracker.isEnabled)
        assertFalse(TabSwitchDiagnosticsTracker.enabledFlow.value)
    }

    @Test
    fun lockingResetsStackSamplerOff() {
        val fakeSampler = FakeStackSamplerControl()
        TabSwitchDiagnosticsTracker.setStackSamplerForTesting(fakeSampler)
        val settings = FakeAppSettings(initialUnlocked = true)
        val viewModel = SettingsViewModel(appSettings = settings)

        TabSwitchDiagnosticsTracker.setEnabled(true)
        TabSwitchDiagnosticsTracker.setStackSamplerEnabled(true)
        assertTrue(TabSwitchDiagnosticsTracker.isStackSamplerEnabled)
        assertTrue(TabSwitchDiagnosticsTracker.stackSamplerEnabledFlow.value)
        assertTrue(TabSwitchDiagnosticsTracker.canRunStackSampler())
        assertTrue(fakeSampler.running)
        assertEquals(1, fakeSampler.startCount)

        viewModel.setDeveloperOptionsUnlocked(false)

        assertFalse(viewModel.developerOptionsUnlocked.value)
        assertFalse(TabSwitchDiagnosticsTracker.isDeveloperOptionsUnlocked)
        assertFalse(TabSwitchDiagnosticsTracker.isEnabled)
        assertFalse(TabSwitchDiagnosticsTracker.isStackSamplerEnabled)
        assertFalse(TabSwitchDiagnosticsTracker.stackSamplerEnabledFlow.value)
        assertFalse(TabSwitchDiagnosticsTracker.canRunStackSampler())
        assertFalse(fakeSampler.running)
        assertTrue(fakeSampler.stopCount >= 1)
    }

    @Test
    fun samplerRequiresAllThreeConditions() {
        val fakeSampler = FakeStackSamplerControl()
        TabSwitchDiagnosticsTracker.setStackSamplerForTesting(fakeSampler)

        // Only 1 or 2 conditions true -> never starts
        TabSwitchDiagnosticsTracker.setEnabled(true)
        TabSwitchDiagnosticsTracker.setStackSamplerEnabled(true)
        assertEquals(0, fakeSampler.startCount)
        assertFalse(fakeSampler.running)

        TabSwitchDiagnosticsTracker.setStackSamplerEnabled(false)
        TabSwitchDiagnosticsTracker.setDeveloperOptionsUnlocked(true)
        assertEquals(0, fakeSampler.startCount)
        assertFalse(fakeSampler.running)

        TabSwitchDiagnosticsTracker.setEnabled(false)
        TabSwitchDiagnosticsTracker.setStackSamplerEnabled(true)
        assertEquals(0, fakeSampler.startCount)
        assertFalse(fakeSampler.running)

        // All 3 conditions true -> starts once
        TabSwitchDiagnosticsTracker.setEnabled(true)
        assertEquals(1, fakeSampler.startCount)
        assertTrue(fakeSampler.running)
        assertTrue(TabSwitchDiagnosticsTracker.canRunStackSampler())
    }
}
