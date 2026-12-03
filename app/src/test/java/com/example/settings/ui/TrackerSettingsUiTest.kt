package com.example.settings.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.TrackerEnergyMode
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
class TrackerSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private lateinit var appSettings: DefaultAppSettings

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        appSettings = DefaultAppSettings(context)
        showContent.value = true
        mounted = false
    }

    @After
    fun tearDown() {
        if (mounted) {
            composeRule.runOnIdle { showContent.value = false }
            composeRule.waitForIdle()
        }
        Dispatchers.resetMain()
    }

    private fun mountSettings(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float,
        onNavigateToHealthConnect: () -> Unit = {}
    ): SettingsViewModel {
        val vm = SettingsViewModel(appSettings)
        mounted = true
        composeRule.setContent {
            if (showContent.value) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    WorkoutFitnessTheme {
                        Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                            SettingsScreen(
                                viewModel = vm,
                                onNavigateBack = {},
                                onNavigateToProfile = {},
                                onNavigateToTargets = {},
                                onNavigateToHealthConnect = onNavigateToHealthConnect
                            )
                        }
                    }
                }
            }
        }
        return vm
    }

    private fun assertTrackerCardFits(widthDp: Dp) {
        composeRule.onNodeWithTag("settings_tracker_activity_card").performScrollTo().assertIsDisplayed()
        val maxRight = widthDp + 1.dp
        val tags = listOf(
            "settings_tracker_activity_row",
            "settings_tracker_activity_switch",
            "settings_tracker_activity_desc",
            "settings_tracker_energy_mode_group",
            "settings_tracker_mode_extra_room",
            "settings_tracker_mode_dynamic_budget",
            "settings_tracker_accuracy_note",
            "settings_tracker_activity_open_hc_button"
        )
        for (tag in tags) {
            val bounds = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("$tag right clipped at $widthDp: $bounds", bounds.right <= maxRight)
            assertTrue("$tag left clipped at $widthDp: $bounds", bounds.left >= (-1).dp)
            assertTrue("$tag collapsed at $widthDp: $bounds", bounds.bottom > bounds.top)
        }
        val min48Tags = listOf(
            "settings_tracker_activity_row",
            "settings_tracker_mode_extra_room",
            "settings_tracker_mode_dynamic_budget",
            "settings_tracker_activity_open_hc_button"
        )
        for (tag in min48Tags) {
            val bounds = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue(
                "$tag height < 48dp: ${bounds.bottom - bounds.top}",
                (bounds.bottom - bounds.top) >= 48.dp
            )
        }
    }

    @Test
    fun trackerCardLayoutPortrait320dpScale2() {
        mountSettings(widthDp = 320.dp, heightDp = 640.dp, fontScale = 2.0f)
        composeRule.waitForIdle()
        assertTrackerCardFits(320.dp)
    }

    @Test
    fun trackerCardLayoutLandscape640dpScale2() {
        mountSettings(widthDp = 640.dp, heightDp = 320.dp, fontScale = 2.0f)
        composeRule.waitForIdle()
        assertTrackerCardFits(640.dp)
    }

    @Test
    fun trackerCardToggleCallsViewModel() {
        mountSettings(widthDp = 360.dp, heightDp = 700.dp, fontScale = 1.0f)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_tracker_activity_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(appSettings.trackerEnergyEnabled.value)
    }

    @Test
    fun openHealthConnectCallsNavigationCallback() {
        var navigated = false
        mountSettings(
            widthDp = 360.dp,
            heightDp = 700.dp,
            fontScale = 1.0f,
            onNavigateToHealthConnect = { navigated = true }
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_tracker_activity_open_hc_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(navigated)
    }

    @Test
    fun modeRadiosVisibleButDisabledWhenOff() {
        mountSettings(widthDp = 360.dp, heightDp = 700.dp, fontScale = 1.0f)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_tracker_mode_extra_room")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assertIsSelected()
        composeRule.onNodeWithTag("settings_tracker_mode_dynamic_budget")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun selectingDynamicBudgetCallsViewModel() {
        appSettings.setTrackerEnergyEnabled(true)
        mountSettings(widthDp = 360.dp, heightDp = 700.dp, fontScale = 1.0f)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_tracker_mode_dynamic_budget")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(appSettings.trackerEnergyMode.value == TrackerEnergyMode.DYNAMIC_BUDGET)
    }
}
