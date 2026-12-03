package com.example.progress.ui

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
import com.example.settings.data.ThemeMode
import com.example.settings.data.VitalsTempUnit
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.vitals.domain.DurationParts
import com.example.vitals.domain.HeartRatePresentation
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.RawReadingsPresentation
import com.example.vitals.domain.SleepBarSegment
import com.example.vitals.domain.SleepBarStage
import com.example.vitals.domain.SleepPresentation
import com.example.vitals.domain.TemperatureReadingItem
import com.example.vitals.domain.VitalsMetricType
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressVitalsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun switchOffComposesNoVitalsNodes() {
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    ProgressVitalsCard(
                        vitalsState = ProgressVitalsUiState.Hidden,
                        onPreviousDay = {},
                        onNextDay = {},
                        onRetry = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("progress_vitals_card").assertDoesNotExist()
    }

    @Test
    fun noPermissionCardNavigatesToSettings() {
        var openedSettings = false
        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .height(640.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ProgressVitalsCard(
                        vitalsState = ProgressVitalsUiState.NeedsPermission(
                            selectedEpochDay = 20_650L,
                            todayEpochDay = 20_650L
                        ),
                        onPreviousDay = {},
                        onNextDay = {},
                        onRetry = {},
                        onOpenSettings = { openedSettings = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("progress_vitals_no_permission_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_vitals_open_settings_button", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        assertTrue(openedSettings)
    }

    @Test
    fun loadedContentFits320dpScale2With48dpNav() {
        val state = ProgressVitalsUiState.Content(
            selectedEpochDay = 20_650L,
            todayEpochDay = 20_650L,
            canGoPrevious = true,
            canGoNext = false,
            sleep = SleepPresentation(
                totalDuration = DurationParts(7L, 30L),
                bedtimeFormatted = "23:10",
                wakeTimeFormatted = "06:40",
                lightDuration = DurationParts(4L, 0L),
                deepDuration = DurationParts(1L, 30L),
                remDuration = DurationParts(1L, 45L),
                awakeDuration = DurationParts(0L, 15L),
                hasStageBreakdown = true,
                barSegments = listOf(
                    SleepBarSegment(SleepBarStage.DEEP, 90L, 0.2f),
                    SleepBarSegment(SleepBarStage.LIGHT, 240L, 0.533f),
                    SleepBarSegment(SleepBarStage.REM, 105L, 0.233f),
                    SleepBarSegment(SleepBarStage.AWAKE, 15L, 0.034f)
                ),
                sourceLabel = "Mi Fitness",
                multipleSources = true
            ),
            heartRate = HeartRatePresentation(64L, "08:00", 50L, 130L, 66L, 20L, "Mi Fitness", false),
            bodyTemperature = RawReadingsPresentation(
                readings = listOf(TemperatureReadingItem("36.8", "08:05", VitalsTempUnit.CELSIUS)),
                extraNotShownCount = 0,
                sourceLabel = "Withings",
                multipleSources = false
            )
        )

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
                        ProgressVitalsCard(
                            vitalsState = state,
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
        val prevBounds = composeRule.onNodeWithTag("progress_vitals_prev_day_button", useUnmergedTree = true)
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue((prevBounds.bottom - prevBounds.top) >= 48.dp)
        assertTrue((prevBounds.right - prevBounds.left) >= 48.dp)
        composeRule.onNodeWithTag("progress_vitals_sleep_bar", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_vitals_footnote", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun missingAndFailedLinesShowWithLoadedData() {
        val state = ProgressVitalsUiState.Content(
            selectedEpochDay = 20_650L,
            todayEpochDay = 20_650L,
            canGoPrevious = true,
            canGoNext = false,
            heartRate = HeartRatePresentation(62L, "08:00", 48L, 120L, 63L, 15L, "Garmin Connect", false),
            missingMetrics = listOf(VitalsMetricType.SLEEP, VitalsMetricType.HRV),
            hasFailedMetrics = true
        )

        composeRule.setContent {
            WorkoutFitnessTheme(themeMode = ThemeMode.DARK) {
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .height(700.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ProgressVitalsCard(
                        vitalsState = state,
                        onPreviousDay = {},
                        onNextDay = {},
                        onRetry = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val context = RuntimeEnvironment.getApplication()
        val expectedNotShared = context.getString(
            R.string.vitals_progress_not_shared,
            listOf(
                context.getString(R.string.vitals_metric_sleep),
                context.getString(R.string.vitals_metric_hrv)
            ).joinToString(", ")
        )
        composeRule.onNodeWithTag("progress_vitals_hr_section", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_vitals_not_shared_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(expectedNotShared, useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_vitals_some_failed_text", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("progress_vitals_retry_button", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
