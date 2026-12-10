package com.example.settings.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.ThemeMode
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
class LanguageSettingsRtlUiTest {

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

    private fun mountSettingsRtl(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float
    ): SettingsViewModel {
        val vm = SettingsViewModel(appSettings)
        mounted = true
        composeRule.setContent {
            if (showContent.value) {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale),
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    WorkoutFitnessTheme(
                        themeMode = ThemeMode.LIGHT,
                        visualTheme = AppVisualTheme.EDITORIAL
                    ) {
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

    @Test
    fun languageSelectorFitsAndMirrorsAt320dpScale2InRtl() {
        mountSettingsRtl(widthDp = 320.dp, heightDp = 640.dp, fontScale = 2.0f)
        composeRule.waitForIdle()

        val maxRight = 321.dp
        val rowTag = "app_language_switch"
        val optionTags = listOf("app_language_system", "app_language_english", "app_language_arabic")

        composeRule.onNodeWithTag(rowTag).performScrollTo().assertIsDisplayed()
        val rowBounds = composeRule.onNodeWithTag(rowTag).getUnclippedBoundsInRoot()
        assertTrue("Language row right clipped: $rowBounds", rowBounds.right <= maxRight)
        assertTrue("Language row left clipped: $rowBounds", rowBounds.left >= (-1).dp)

        val optionBounds = optionTags.map { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.performScrollTo().assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("$tag right clipped: $bounds", bounds.right <= maxRight)
            assertTrue("$tag left clipped: $bounds", bounds.left >= (-1).dp)
            assertTrue("$tag touch height < 48dp: $bounds", bounds.bottom - bounds.top >= 47.5.dp)
            bounds
        }

        // Under RTL, System (index 0) is placed to the right of English (index 1),
        // which is placed to the right of Arabic (index 2).
        assertTrue(
            "Expected System (${optionBounds[0]}) to the right of English (${optionBounds[1]}) in RTL",
            optionBounds[0].left >= optionBounds[1].right - 1.dp
        )
        assertTrue(
            "Expected English (${optionBounds[1]}) to the right of Arabic (${optionBounds[2]}) in RTL",
            optionBounds[1].left >= optionBounds[2].right - 1.dp
        )
    }
}
