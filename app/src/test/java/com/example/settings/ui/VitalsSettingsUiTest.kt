package com.example.settings.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.settings.data.DefaultAppSettings
import com.example.ui.theme.WorkoutFitnessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VitalsSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var appSettings: DefaultAppSettings

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        appSettings = DefaultAppSettings(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun vitalsCardLayout320dpScale2() {
        val vm = SettingsViewModel(appSettings)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2.0f)) {
                WorkoutFitnessTheme {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        SettingsScreen(
                            viewModel = vm,
                            onNavigateBack = {},
                            onNavigateToProfile = {},
                            onNavigateToTargets = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_vitals_card").performScrollTo().assertIsDisplayed()
        val rowBounds = composeRule.onNodeWithTag("settings_vitals_row")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue(rowBounds.right <= 321.dp)
        assertTrue((rowBounds.bottom - rowBounds.top) >= 48.dp)
    }

    @Test
    fun vitalsDeniedShowsOpenHcNotPrompt() {
        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    VitalsSettingsCard(
                        enabled = true,
                        bannerState = VitalsPermissionBannerState.DENIED_OPEN_SETTINGS,
                        onToggle = {},
                        onGrantPermissions = {},
                        onOpenHealthConnect = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_vitals_denied_instruction").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_vitals_open_hc_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_vitals_grant_button").assertDoesNotExist()
    }

    @Test
    fun vitalsToggleUpdatesSetting() {
        val vm = SettingsViewModel(appSettings)
        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(modifier = Modifier.width(360.dp).height(700.dp)) {
                    SettingsScreen(
                        viewModel = vm,
                        onNavigateBack = {},
                        onNavigateToProfile = {},
                        onNavigateToTargets = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_vitals_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(appSettings.vitalsDataEnabled.value)
    }

    @Test
    fun vitalsUnitSelectors48dpAndUpdateSettings() {
        val vm = SettingsViewModel(appSettings)
        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(modifier = Modifier.width(320.dp).height(700.dp)) {
                    SettingsScreen(
                        viewModel = vm,
                        onNavigateBack = {},
                        onNavigateToProfile = {},
                        onNavigateToTargets = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val tempBounds = composeRule.onNodeWithTag("settings_vitals_temp_f")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue((tempBounds.bottom - tempBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("settings_vitals_temp_f").performClick()
        composeRule.onNodeWithTag("settings_vitals_glucose_mmol_l").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(appSettings.vitalsTempUnit.value == com.example.settings.data.VitalsTempUnit.FAHRENHEIT)
        assertTrue(appSettings.vitalsGlucoseUnit.value == com.example.settings.data.VitalsGlucoseUnit.MMOL_L)
    }
}
