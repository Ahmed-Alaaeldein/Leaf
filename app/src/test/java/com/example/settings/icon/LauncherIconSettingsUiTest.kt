package com.example.settings.icon

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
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
import com.example.settings.ui.SettingsScreen
import com.example.settings.ui.SettingsViewModel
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
class LauncherIconSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeIconManager : LauncherIconManager {
        override val options: List<LauncherIconOption> = LAUNCHER_ICON_OPTIONS
        var currentOption: LauncherIconOption = options.first { it.isDefault }
        var throwOnSelect: Throwable? = null

        override fun current(): LauncherIconOption = currentOption

        override fun select(option: LauncherIconOption) {
            throwOnSelect?.let { throw it }
            currentOption = option
        }
    }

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
        iconManager: LauncherIconManager = FakeIconManager()
    ): SettingsViewModel {
        val vm = SettingsViewModel(appSettings, launcherIconManager = iconManager)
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
                                onNavigateToTargets = {}
                            )
                        }
                    }
                }
            }
        }
        return vm
    }

    private fun assertIconSectionFits(widthDp: Dp) {
        composeRule.onNodeWithTag("settings_app_icon_card").performScrollTo().assertIsDisplayed()
        val maxRight = widthDp + 1.dp
        val tags = listOf(
            "settings_app_icon_option_flat_flex",
            "settings_app_icon_option_sculpted_flex",
            "settings_app_icon_hint"
        )
        for (tag in tags) {
            val bounds = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("$tag right clipped at $widthDp: $bounds", bounds.right <= maxRight)
            assertTrue("$tag left clipped at $widthDp: $bounds", bounds.left >= (-1).dp)
            assertTrue("$tag collapsed at $widthDp: $bounds", bounds.bottom > bounds.top)
        }
        for (option in LAUNCHER_ICON_OPTIONS) {
            val tileBounds = composeRule
                .onNodeWithTag("settings_app_icon_option_${option.id}")
                .performScrollTo()
                .getUnclippedBoundsInRoot()
            assertTrue(
                "Tile ${option.id} height < 48dp: ${tileBounds.bottom - tileBounds.top}",
                (tileBounds.bottom - tileBounds.top) >= 48.dp
            )
        }
    }

    @Test
    fun iconSectionLayout320x640Scale1() {
        mountSettings(widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.0f)
        composeRule.waitForIdle()
        assertIconSectionFits(320.dp)
    }

    @Test
    fun iconSectionLayout320x640Scale2() {
        mountSettings(widthDp = 320.dp, heightDp = 640.dp, fontScale = 2.0f)
        composeRule.waitForIdle()
        assertIconSectionFits(320.dp)
    }

    @Test
    fun iconSectionLayout640x320Scale1() {
        mountSettings(widthDp = 640.dp, heightDp = 320.dp, fontScale = 1.0f)
        composeRule.waitForIdle()
        assertIconSectionFits(640.dp)
    }

    @Test
    fun iconSectionLayout640x320Scale2() {
        mountSettings(widthDp = 640.dp, heightDp = 320.dp, fontScale = 2.0f)
        composeRule.waitForIdle()
        assertIconSectionFits(640.dp)
    }

    @Test
    fun selectingTileUpdatesSelectionAndShowsError() {
        val manager = FakeIconManager()
        mountSettings(widthDp = 360.dp, heightDp = 700.dp, fontScale = 1.0f, iconManager = manager)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_app_icon_option_flat_flex")
            .performScrollTo()
            .assertIsSelected()
        composeRule.onNodeWithTag("settings_app_icon_option_sculpted_flex")
            .performScrollTo()
            .assertIsNotSelected()
        composeRule.onNodeWithTag("settings_app_icon_badge_flat_flex", useUnmergedTree = true)
            .assertExists()

        composeRule.onNodeWithTag("settings_app_icon_option_sculpted_flex")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_app_icon_option_sculpted_flex").assertIsSelected()
        composeRule.onNodeWithTag("settings_app_icon_option_flat_flex").assertIsNotSelected()
        composeRule.onNodeWithTag("settings_app_icon_badge_sculpted_flex", useUnmergedTree = true)
            .assertExists()

        manager.throwOnSelect = SecurityException("denied")
        composeRule.onNodeWithTag("settings_app_icon_option_flat_flex")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_app_icon_option_sculpted_flex").assertIsSelected()
        composeRule.onNodeWithTag("settings_app_icon_error").performScrollTo().assertIsDisplayed()
    }
}
