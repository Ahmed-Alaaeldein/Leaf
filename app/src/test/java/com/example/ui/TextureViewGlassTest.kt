package com.example.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.muscle3d.ui.LocalMuscle3dUseTextureView
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.ui.glass.GlassTier
import com.example.ui.glass.TAG_GLASS_BACKDROP_LAYER
import com.example.ui.glass.TAG_GLASS_SOURCE_WRAPPER
import com.example.ui.navigation.Screen
import com.example.ui.theme.WorkoutFitnessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h800dp")
class TextureViewGlassTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun textureViewEnablesBlurOn3dRoutes() {
        var useTextureView by mutableStateOf(true)
        var currentRoute: String? = null
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT, visualTheme = AppVisualTheme.CLASSIC) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                currentRoute = backStackEntry?.destination?.route
                val snackbarHostState = remember { SnackbarHostState() }
                CompositionLocalProvider(LocalMuscle3dUseTextureView provides useTextureView) {
                    Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                        MainShell(
                            navController = navController,
                            currentDestination = backStackEntry?.destination,
                            navBackStackEntry = backStackEntry,
                            workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                            hideNavChrome = false,
                            snackbarHostState = snackbarHostState,
                            onQuickAddClick = {},
                            glassTier = GlassTier.BLUR
                        ) { navModifier ->
                            NavHost(
                                navController = navController,
                                startDestination = Screen.Workouts.route,
                                modifier = navModifier.fillMaxSize()
                            ) {
                                composable(Screen.Diary.route) { Text("Diary") }
                                composable(Screen.Foods.route) { Text("Foods") }
                                composable(Screen.Workouts.route) { Text("Workouts") }
                                composable(Screen.Progress.route) { Text("Progress") }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(Screen.Workouts.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()

        composeRule.onNodeWithTag("tab_progress").performClick()
        composeRule.waitForIdle()
        assertEquals(Screen.Progress.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()

        composeRule.runOnIdle { useTextureView = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()

        composeRule.onNodeWithTag("tab_workouts").performClick()
        composeRule.waitForIdle()
        assertEquals(Screen.Workouts.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()
    }

    @Test
    fun textureViewSettingDefaultsFalse() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        val settings = DefaultAppSettings(context)
        assertFalse(settings.muscle3dTextureViewEnabled.value)

        settings.setMuscle3dTextureViewEnabled(true)
        assertTrue(settings.muscle3dTextureViewEnabled.value)

        val reloaded = DefaultAppSettings(context)
        assertTrue(reloaded.muscle3dTextureViewEnabled.value)
    }
}
