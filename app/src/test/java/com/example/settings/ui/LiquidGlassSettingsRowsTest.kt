package com.example.settings.ui

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.ThemeMode
import com.example.ui.theme.WorkoutFitnessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiquidGlassSettingsRowsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val showContent = mutableStateOf(true)
    private var mounted = false
    private lateinit var appSettings: DefaultAppSettings

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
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

    private fun mountSettings(layoutDirection: LayoutDirection): SettingsViewModel {
        val vm = SettingsViewModel(appSettings)
        mounted = true
        composeRule.setContent {
            if (showContent.value) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, 1.3f),
                    LocalLayoutDirection provides layoutDirection
                ) {
                    WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                        Box(modifier = Modifier.width(412.dp).height(800.dp)) {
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
        }
        composeRule.waitForIdle()
        return vm
    }

    private fun assertAllFourTagsInsideCardWith48dpTargets() {
        val cardBounds = composeRule.onNodeWithTag("settings_theme_card")
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        val rowTags = listOf(
            "settings_row_liquid_glass_bar",
            "settings_row_liquid_glass_reduce_power_save"
        )
        val switchTags = listOf(
            "settings_liquid_glass_bar_switch",
            "settings_liquid_glass_reduce_power_save_switch"
        )

        for (tag in rowTags + switchTags) {
            val node = composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue(
                "$tag left (${bounds.left}) clipped outside card (${cardBounds.left})",
                bounds.left >= cardBounds.left - 1.dp
            )
            assertTrue(
                "$tag right (${bounds.right}) clipped outside card (${cardBounds.right})",
                bounds.right <= cardBounds.right + 1.dp
            )
        }

        for (rowTag in rowTags) {
            val bounds = composeRule.onNodeWithTag(rowTag).getUnclippedBoundsInRoot()
            assertTrue(
                "$rowTag touch height < 48dp: $bounds",
                (bounds.bottom - bounds.top) >= 47.5.dp
            )
        }

        for (switchTag in switchTags) {
            val semanticsNode = composeRule.onNodeWithTag(switchTag).fetchSemanticsNode()
            val touch = semanticsNode.touchBoundsInRoot
            val minTouchPx = with(composeRule.density) { 47.5.dp.toPx() }
            assertTrue(
                "$switchTag touch target < 48dp: ${touch.width}x${touch.height}px (min $minTouchPx)",
                touch.width >= minTouchPx && touch.height >= minTouchPx
            )
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h800dp")
    fun rendersEnglishLtrAt412dpScale13EnforcesEnableDisableAndToggles() {
        val vm = mountSettings(LayoutDirection.Ltr)

        assertAllFourTagsInsideCardWith48dpTargets()

        composeRule.onNodeWithText(context.getString(R.string.liquid_glass_bar_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.liquid_glass_bar_help)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.liquid_glass_reduce_power_save_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.liquid_glass_reduce_power_save_help)).assertIsDisplayed()

        // Primary starts OFF, secondary is ON by default but disabled & row not clickable
        composeRule.onNodeWithTag("settings_liquid_glass_bar_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch")
            .assertIsNotEnabled()
            .assertIsOn()
        composeRule.onNodeWithTag("settings_row_liquid_glass_reduce_power_save").assertHasNoClickAction()

        composeRule.onNodeWithTag("settings_row_liquid_glass_reduce_power_save").performClick()
        composeRule.waitForIdle()
        assertTrue(vm.liquidGlassReduceOnPowerSave.value)

        // Turning primary ON enables secondary row & switch
        composeRule.onNodeWithTag("settings_row_liquid_glass_bar").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(vm.liquidGlassBarEnabled.value)
        assertTrue(appSettings.liquidGlassBarEnabled.value)

        composeRule.onNodeWithTag("settings_liquid_glass_bar_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_row_liquid_glass_reduce_power_save").assertHasClickAction()
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").assertIsEnabled()

        // Clicking secondary switch updates state
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.liquidGlassReduceOnPowerSave.value)
        assertFalse(appSettings.liquidGlassReduceOnPowerSave.value)
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").assertIsOff()

        // Turning primary OFF disables secondary again while keeping saved preference
        composeRule.onNodeWithTag("settings_liquid_glass_bar_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.liquidGlassBarEnabled.value)
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_row_liquid_glass_reduce_power_save").assertHasNoClickAction()
    }

    @Test
    @Config(qualifiers = "ar-rEG-w412dp-h800dp")
    fun rendersArabicRtlAt412dpScale13With48dpTargetsAndToggles() {
        val vm = mountSettings(LayoutDirection.Rtl)

        assertAllFourTagsInsideCardWith48dpTargets()

        composeRule.onNodeWithTag("settings_liquid_glass_bar_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").assertIsNotEnabled()

        composeRule.onNodeWithTag("settings_liquid_glass_bar_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(vm.liquidGlassBarEnabled.value)
        composeRule.onNodeWithTag("settings_liquid_glass_reduce_power_save_switch").assertIsEnabled()

        composeRule.onNodeWithTag("settings_row_liquid_glass_reduce_power_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(vm.liquidGlassReduceOnPowerSave.value)
    }
}
