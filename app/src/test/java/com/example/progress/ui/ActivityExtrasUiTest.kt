package com.example.progress.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.activityextras.domain.ActivityMetricSlotState
import com.example.activityextras.domain.DistancePresentation
import com.example.activityextras.domain.ExerciseListPresentation
import com.example.activityextras.domain.ExerciseSessionPresentation
import com.example.activityextras.domain.ExerciseTypeCategory
import com.example.activityextras.domain.ProgressActivityExtrasUiState
import com.example.activityextras.domain.TotalCaloriesPresentation
import com.example.settings.data.DistanceUnit
import com.example.settings.data.ThemeMode
import com.example.settings.ui.ActivityExtrasSettingsCard
import com.example.settings.ui.VitalsPermissionBannerState
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.vitals.domain.DurationParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityExtrasUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleContentState(
        distance: ActivityMetricSlotState<DistancePresentation>? = ActivityMetricSlotState.Available(
            DistancePresentation("5.42", DistanceUnit.KILOMETERS)
        ),
        exercise: ActivityMetricSlotState<ExerciseListPresentation>? = ActivityMetricSlotState.Available(
            ExerciseListPresentation(
                sessions = listOf(
                    ExerciseSessionPresentation(
                        startTime = Instant.parse("2026-06-15T07:15:00Z"),
                        startTimeFormatted = "07:15",
                        duration = DurationParts(0L, 42L),
                        category = ExerciseTypeCategory.RUNNING,
                        title = "Morning Run"
                    ),
                    ExerciseSessionPresentation(
                        startTime = Instant.parse("2026-06-15T18:00:00Z"),
                        startTimeFormatted = "18:00",
                        duration = DurationParts(1L, 10L),
                        category = ExerciseTypeCategory.OTHER,
                        title = null
                    )
                ),
                sourceLabel = "Garmin Connect",
                otherSourcesHidden = true,
                truncated = false
            )
        ),
        totalCalories: ActivityMetricSlotState<TotalCaloriesPresentation>? = ActivityMetricSlotState.Available(
            TotalCaloriesPresentation("2,340")
        )
    ) = ProgressActivityExtrasUiState.Content(
        selectedEpochDay = 20_650L,
        todayEpochDay = 20_650L,
        canGoPrevious = true,
        canGoNext = false,
        distance = distance,
        exercise = exercise,
        totalCalories = totalCalories
    )

    @Test
    fun allThreeMetricsRenderWithExactCaloriesSubtext() {
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .height(800.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ProgressActivityCard(
                        activityState = sampleContentState(),
                        showDayNavigation = false,
                        onPreviousDay = {},
                        onNextDay = {},
                        onRetry = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val context: Context = RuntimeEnvironment.getApplication()
        composeRule.onNodeWithTag("progress_activity_distance_value", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("5.42 km", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("2,340 kcal", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.activity_total_calories_subtext),
            useUnmergedTree = true
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.activity_exercise_type_running),
            useUnmergedTree = true
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.activity_exercise_type_workout),
            useUnmergedTree = true
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.activity_sessions_other_sources_hidden),
            useUnmergedTree = true
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun noDataAndPartialPermissionRenderPerMetric() {
        var openedSettings = false
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.LIGHT) {
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .height(800.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ProgressActivityCard(
                        activityState = sampleContentState(
                            distance = ActivityMetricSlotState.NoData,
                            totalCalories = ActivityMetricSlotState.PermissionNeeded
                        ),
                        showDayNavigation = false,
                        onPreviousDay = {},
                        onNextDay = {},
                        onRetry = {},
                        onOpenSettings = { openedSettings = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("progress_activity_distance_no_data", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_activity_total_cal_open_settings_button", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        assertTrue(openedSettings)
        composeRule.onNodeWithTag("progress_activity_session_item_0", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun loadedCardFits320dpScale2With48dpTargets() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2.0f)) {
                WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .height(900.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        ProgressActivityCard(
                            activityState = sampleContentState(),
                            showDayNavigation = true,
                            onPreviousDay = {},
                            onNextDay = {},
                            onRetry = {},
                            onOpenSettings = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val prevBounds = composeRule.onNodeWithTag("progress_activity_prev_day_button", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue((prevBounds.bottom - prevBounds.top) >= 48.dp)
        assertTrue((prevBounds.right - prevBounds.left) >= 48.dp)
        composeRule.onNodeWithTag("progress_activity_sessions_source", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun activitySettingsCardTogglesAndUnit48dp() {
        var unit = DistanceUnit.KILOMETERS
        var toggledDistance = true
        composeRule.setContent {
            WorkoutFitnessTheme {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .height(800.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ActivityExtrasSettingsCard(
                        distanceEnabled = toggledDistance,
                        exerciseEnabled = true,
                        totalCaloriesEnabled = true,
                        distanceUnit = unit,
                        bannerState = VitalsPermissionBannerState.DENIED_OPEN_SETTINGS,
                        onToggleDistance = { toggledDistance = it },
                        onToggleExercise = {},
                        onToggleTotalCalories = {},
                        onDistanceUnitSelected = { unit = it },
                        onGrantPermissions = {},
                        onOpenHealthConnect = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_activity_denied_instruction").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_activity_open_hc_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_activity_grant_button").assertDoesNotExist()
        val milesBounds = composeRule.onNodeWithTag("settings_activity_unit_mi")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue((milesBounds.bottom - milesBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("settings_activity_unit_mi").performClick()
        assertEquals(DistanceUnit.MILES, unit)
    }
}
