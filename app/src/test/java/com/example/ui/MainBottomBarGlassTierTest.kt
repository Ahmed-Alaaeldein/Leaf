package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.DefaultAppSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.ui.DiagnosticsScreen
import com.example.ui.glass.GlassForceTier
import com.example.ui.glass.GlassTier
import com.example.ui.glass.TAG_GLASS_BACKDROP_LAYER
import com.example.ui.glass.TAG_GLASS_SOURCE_WRAPPER
import com.example.ui.navigation.Screen
import com.example.ui.theme.WorkoutFitnessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainBottomBarGlassTierTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun offTierKeepsExactTagsAndItemOrderAcrossAllFourThemes() {
        var visualThemeState by mutableStateOf(AppVisualTheme.CLASSIC)
        var themeModeState by mutableStateOf(ThemeMode.LIGHT)

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = themeModeState, visualTheme = visualThemeState) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    Scaffold(
                        bottomBar = {
                            MainBottomBar(
                                navController = navController,
                                currentDestination = backStackEntry?.destination,
                                navBackStackEntry = backStackEntry,
                                workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                                onQuickAddClick = {},
                                glassTier = GlassTier.OFF
                            )
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Diary.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(Screen.Diary.route) {}
                            composable(Screen.Foods.route) {}
                            composable(Screen.Workouts.route) {}
                            composable(Screen.Progress.route) {}
                        }
                    }
                }
            }
        }

        val variants = listOf(
            AppVisualTheme.CLASSIC to ThemeMode.LIGHT,
            AppVisualTheme.CLASSIC to ThemeMode.DARK,
            AppVisualTheme.EDITORIAL to ThemeMode.LIGHT,
            AppVisualTheme.EDITORIAL to ThemeMode.DARK
        )
        for ((visualTheme, themeMode) in variants) {
            composeRule.runOnIdle {
                visualThemeState = visualTheme
                themeModeState = themeMode
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("bottom_navigation_container").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_bar_add_button").assertIsDisplayed()
            val diary = composeRule.onNodeWithTag("tab_diary").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val foods = composeRule.onNodeWithTag("tab_foods").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val add = composeRule.onNodeWithTag("bottom_bar_add_button").fetchSemanticsNode().boundsInRoot
            val workouts = composeRule.onNodeWithTag("tab_workouts").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val progress = composeRule.onNodeWithTag("tab_progress").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

            assertTrue("Expected left-to-right order in $visualTheme/$themeMode", diary.left < foods.left)
            assertTrue("Expected foods left of add in $visualTheme/$themeMode", foods.left < add.left)
            assertTrue("Expected add left of workouts in $visualTheme/$themeMode", add.left < workouts.left)
            assertTrue("Expected workouts left of progress in $visualTheme/$themeMode", workouts.left < progress.left)
        }
    }

    @Test
    fun staticTierKeepsAllTagsAndTouchTargetsAtLeast48dp() {
        var visualThemeState by mutableStateOf(AppVisualTheme.CLASSIC)
        var themeModeState by mutableStateOf(ThemeMode.LIGHT)

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = themeModeState, visualTheme = visualThemeState) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    Scaffold(
                        bottomBar = {
                            MainBottomBar(
                                navController = navController,
                                currentDestination = backStackEntry?.destination,
                                navBackStackEntry = backStackEntry,
                                workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                                onQuickAddClick = {},
                                glassTier = GlassTier.STATIC
                            )
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Diary.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(Screen.Diary.route) {}
                            composable(Screen.Foods.route) {}
                            composable(Screen.Workouts.route) {}
                            composable(Screen.Progress.route) {}
                        }
                    }
                }
            }
        }

        val variants = listOf(
            AppVisualTheme.CLASSIC to ThemeMode.LIGHT,
            AppVisualTheme.CLASSIC to ThemeMode.DARK,
            AppVisualTheme.EDITORIAL to ThemeMode.LIGHT,
            AppVisualTheme.EDITORIAL to ThemeMode.DARK
        )
        for ((visualTheme, themeMode) in variants) {
            composeRule.runOnIdle {
                visualThemeState = visualTheme
                themeModeState = themeMode
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("bottom_navigation_container").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_bar_add_button")
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            for (tag in listOf("tab_diary", "tab_foods", "tab_workouts", "tab_progress")) {
                composeRule.onNodeWithTag(tag)
                    .assertIsDisplayed()
                    .assertWidthIsAtLeast(48.dp)
                    .assertHeightIsAtLeast(48.dp)
            }
        }
    }

    @Test
    fun editorialStaticStillDrawsTwoDpPrimaryIndicatorOnSelectedTab() {
        var primaryArgb = 0
        var twoDpPx = 2f
        composeRule.setContent {
            twoDpPx = with(LocalDensity.current) { 2.dp.toPx() }
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT, visualTheme = AppVisualTheme.EDITORIAL) {
                primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    Scaffold(
                        bottomBar = {
                            MainBottomBar(
                                navController = navController,
                                currentDestination = backStackEntry?.destination,
                                navBackStackEntry = backStackEntry,
                                workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                                onQuickAddClick = {},
                                glassTier = GlassTier.STATIC
                            )
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Diary.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(Screen.Diary.route) {}
                            composable(Screen.Foods.route) {}
                            composable(Screen.Workouts.route) {}
                            composable(Screen.Progress.route) {}
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val selectedBounds = composeRule.onNodeWithTag("tab_diary").fetchSemanticsNode().boundsInRoot
        val unselectedBounds = composeRule.onNodeWithTag("tab_foods").fetchSemanticsNode().boundsInRoot
        val decorView = composeRule.activity.window.decorView
        val fullBitmap = Bitmap.createBitmap(
            decorView.width.coerceAtLeast(1),
            decorView.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        composeRule.runOnIdle {
            decorView.draw(Canvas(fullBitmap))
        }

        val bandHeightPx = (twoDpPx.toInt() + 1).coerceAtLeast(2)

        fun countPrimaryInTopBand(bounds: androidx.compose.ui.geometry.Rect): Int {
            val centerX = ((bounds.left + bounds.right) / 2f).toInt()
            val topY = bounds.top.toInt().coerceIn(0, fullBitmap.height - 1)
            val bottomY = (topY + bandHeightPx).coerceAtMost(fullBitmap.height - 1)
            var hits = 0
            for (y in topY..bottomY) {
                for (x in (centerX - 6).coerceAtLeast(0)..(centerX + 6).coerceAtMost(fullBitmap.width - 1)) {
                    if (fullBitmap.getPixel(x, y) == primaryArgb) {
                        hits++
                    }
                }
            }
            return hits
        }

        val selectedPrimaryHits = countPrimaryInTopBand(selectedBounds)
        val unselectedPrimaryHits = countPrimaryInTopBand(unselectedBounds)

        assertTrue(
            "Expected Editorial selected tab top 2dp indicator to contain primary color pixels ($selectedPrimaryHits)",
            selectedPrimaryHits > 0
        )
        assertEquals(0, unselectedPrimaryHits)
    }

    @Test
    fun diagnosticsForceTierSelectorPersistsChoiceAndHas48dpTargets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        val appSettings = DefaultAppSettings(context)

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    DiagnosticsScreen(onNavigateBack = {}, appSettings = appSettings)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diagnostics_list").performScrollToNode(hasTestTag("diagnostics_glass_tier_card"))
        composeRule.onNodeWithTag("diagnostics_glass_tier_card").assertIsDisplayed()
        for (suffix in listOf("none", "static", "blur", "refract")) {
            composeRule.onNodeWithTag("diagnostics_glass_tier_$suffix")
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithTag("diagnostics_glass_tier_refract").performClick()
        composeRule.waitForIdle()
        assertEquals(GlassForceTier.REFRACT, appSettings.liquidGlassForceTier.value)
    }

    @Test
    fun offAndStaticTiersCreateNoBackdropTagsAndKeepBarTagsUnchanged() {
        var tierState by mutableStateOf(GlassTier.OFF)
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT, visualTheme = AppVisualTheme.CLASSIC) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    MainShell(
                        navController = navController,
                        currentDestination = backStackEntry?.destination,
                        navBackStackEntry = backStackEntry,
                        workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                        hideNavChrome = false,
                        snackbarHostState = snackbarHostState,
                        onQuickAddClick = {},
                        glassTier = tierState
                    ) { navModifier ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Diary.route,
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

        for (tier in listOf(GlassTier.OFF, GlassTier.STATIC)) {
            composeRule.runOnIdle { tierState = tier }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
            composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()
            composeRule.onNodeWithTag("bottom_navigation_container").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_bar_add_button").assertIsDisplayed()
            for (tag in listOf("tab_diary", "tab_foods", "tab_workouts", "tab_progress")) {
                composeRule.onNodeWithTag(tag).assertIsDisplayed()
            }
        }
    }

    @Test
    fun blurAndRefractTiersExposeBothBarSizedBackdropTagsAndTabsStillNavigate() {
        var tierState by mutableStateOf(GlassTier.BLUR)
        var currentRoute: String? = null
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK, visualTheme = AppVisualTheme.EDITORIAL) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                currentRoute = backStackEntry?.destination?.route
                val snackbarHostState = remember { SnackbarHostState() }
                Box(modifier = Modifier.width(412.dp).height(800.dp)) {
                    MainShell(
                        navController = navController,
                        currentDestination = backStackEntry?.destination,
                        navBackStackEntry = backStackEntry,
                        workoutsTabModeProvider = { WorkoutsTabMode.LIBRARY },
                        hideNavChrome = false,
                        snackbarHostState = snackbarHostState,
                        onQuickAddClick = {},
                        glassTier = tierState
                    ) { navModifier ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Diary.route,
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

        for (tier in listOf(GlassTier.BLUR, GlassTier.REFRACT)) {
            composeRule.runOnIdle { tierState = tier }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
            val barBounds = composeRule.onNodeWithTag("bottom_navigation_bar")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val backdropBounds = composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER)
                .assertExists()
                .fetchSemanticsNode().boundsInRoot

            // Rule C2: backdrop effect layer is strictly bar-sized (tint rect), not full-screen.
            assertEquals("Backdrop top should match bar tint top in $tier", barBounds.top, backdropBounds.top, 1f)
            assertEquals("Backdrop height should match bar height in $tier", barBounds.height, backdropBounds.height, 1f)
            assertEquals("Backdrop width should match bar width in $tier", barBounds.width, backdropBounds.width, 1f)

            composeRule.onNodeWithTag("tab_foods").performClick()
            composeRule.waitForIdle()
            assertEquals(Screen.Foods.route, currentRoute)
            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
            composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()

            // Workouts and Progress are in SURFACE_VIEW_ROUTES -> backdrop must be absent.
            composeRule.onNodeWithTag("tab_workouts").performClick()
            composeRule.waitForIdle()
            assertEquals(Screen.Workouts.route, currentRoute)
            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
            composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()

            composeRule.onNodeWithTag("tab_progress").performClick()
            composeRule.waitForIdle()
            assertEquals(Screen.Progress.route, currentRoute)
            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
            composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()

            composeRule.onNodeWithTag("tab_diary").performClick()
            composeRule.waitForIdle()
            assertEquals(Screen.Diary.route, currentRoute)
            composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
            composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()
        }
    }

    @Test
    fun surfaceViewRouteWithBlurOmitsBackdropTagsWhileDiaryKeepsThemAndNavWorks() {
        var currentRoute: String? = null
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT, visualTheme = AppVisualTheme.CLASSIC) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                currentRoute = backStackEntry?.destination?.route
                val snackbarHostState = remember { SnackbarHostState() }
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
        composeRule.waitForIdle()

        // Starting on Workouts (SurfaceView route) with BLUR: no backdrop tags, bar tags intact.
        assertEquals(Screen.Workouts.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_navigation_container").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_bar_add_button").assertIsDisplayed()
        for (tag in listOf("tab_diary", "tab_foods", "tab_workouts", "tab_progress")) {
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        // Navigate to Diary: both tags appear.
        composeRule.onNodeWithTag("tab_diary").performClick()
        composeRule.waitForIdle()
        assertEquals(Screen.Diary.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()

        // Navigate to Progress (SurfaceView route): both tags disappear cleanly.
        composeRule.onNodeWithTag("tab_progress").performClick()
        composeRule.waitForIdle()
        assertEquals(Screen.Progress.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertDoesNotExist()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertDoesNotExist()

        // Navigate back to Diary: both tags return without crashing.
        composeRule.onNodeWithTag("tab_diary").performClick()
        composeRule.waitForIdle()
        assertEquals(Screen.Diary.route, currentRoute)
        composeRule.onNodeWithTag(TAG_GLASS_SOURCE_WRAPPER).assertExists()
        composeRule.onNodeWithTag(TAG_GLASS_BACKDROP_LAYER).assertExists()
    }
}
