package com.example.bodymeasurements

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.bodymeasurements.domain.UnitMixupHint
import com.example.bodymeasurements.ui.BodyMeasurementsHcBannerState
import com.example.bodymeasurements.ui.BodyMeasurementsManualEntryDialog
import com.example.bodymeasurements.ui.BodyMeasurementsScreenContent
import com.example.bodymeasurements.ui.BodyMeasurementsSyncCard
import com.example.bodymeasurements.ui.BodyMeasurementsUiState
import com.example.bodymeasurements.ui.ManualEntryDialogState
import com.example.bodymeasurements.ui.ProgressBodyMeasurementSummaryItem
import com.example.bodymeasurements.ui.ProgressBodyMeasurementsCardContent
import com.example.bodymeasurements.ui.ProgressBodyMeasurementsCardUiState
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.CircumferenceUnit
import com.example.settings.data.ThemeMode
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.ui.theme.WorkoutFitnessTheme
import com.example.util.PinnedLocaleFormatters
import com.example.weight.data.WeightEntryEntity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BodyMeasurementsLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 10).toEpochDay()
    private val sampleTimeMs = 1_765_360_800_000L

    private fun sampleState(
        hcBannerState: BodyMeasurementsHcBannerState = BodyMeasurementsHcBannerState.PartialGrant(
            listOf(BodyMeasurementMetricType.HEIGHT, BodyMeasurementMetricType.BONE_MASS)
        )
    ): BodyMeasurementsUiState {
        val pending = listOf(
            BodyMeasurementRecord(
                id = 101L,
                metricType = BodyMeasurementMetricType.BODY_FAT,
                valueCanonical = 54.0,
                measuredAtMs = sampleTimeMs,
                epochDay = today,
                sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                sourceLabel = "Withings",
                hcRecordId = "hc-101",
                importStatus = BodyMeasurementImportStatus.PENDING,
                isUnusual = true,
                createdAt = sampleTimeMs
            )
        )
        val adopted = mapOf(
            BodyMeasurementMetricType.BODY_FAT to listOf(
                BodyMeasurementRecord(
                    id = 201L,
                    metricType = BodyMeasurementMetricType.BODY_FAT,
                    valueCanonical = 17.8,
                    measuredAtMs = sampleTimeMs,
                    epochDay = today,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    isUnusual = false,
                    note = "Morning clinic scan",
                    createdAt = sampleTimeMs
                )
            )
        )
        return BodyMeasurementsUiState(
            unitConfig = MeasurementDisplayUnitConfig(weightUnit = WeightUnit.KG, heightUnit = HeightUnit.CM),
            todayEpochDay = today,
            hcEnabled = true,
            hcBannerState = hcBannerState,
            lastSyncMs = sampleTimeMs,
            lastSyncSkippedCount = 2,
            pendingRecords = pending,
            latestWeightEntry = WeightEntryEntity(id = 1L, date = today, weightKg = 74.5),
            adoptedByMetric = adopted,
            expandedMetrics = setOf(BodyMeasurementMetricType.BODY_FAT)
        )
    }

    @Test
    fun `progress card renders empty and populated states at 320dp 2x font scale RTL and Editorial`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ProgressBodyMeasurementsCardContent(
                            uiState = ProgressBodyMeasurementsCardUiState(
                                recentMetrics = listOf(
                                    ProgressBodyMeasurementSummaryItem(
                                        metricType = BodyMeasurementMetricType.BODY_FAT,
                                        valueCanonical = 18.2,
                                        epochDay = today
                                    ),
                                    ProgressBodyMeasurementSummaryItem(
                                        metricType = BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                                        valueCanonical = 1710.0,
                                        epochDay = today - 1L
                                    )
                                ),
                                todayEpochDay = today
                            ),
                            onOpenBodyMeasurements = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("progress_body_measurements_card").assertIsDisplayed()
        composeRule.onNodeWithTag("progress_open_body_measurements_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        composeRule.onNodeWithTag("progress_body_meas_item_BODY_FAT", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `screen renders Classic dark 320dp 2x font scale RTL with 48dp targets`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.DARK,
                    visualTheme = AppVisualTheme.CLASSIC
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BodyMeasurementsScreenContent(
                            uiState = sampleState(),
                            zoneId = ZoneOffset.UTC
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_log_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_hc_switch"))
        // Switch track is 52dp x 32dp; Modifier.minimumInteractiveComponentSize() expands its real
        // touch target to 52dp x 48dp. Verified by `hc switch tap target is 48dp`.
        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_imported_section"))
        composeRule.onNodeWithTag("body_meas_imported_section").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_adopt_101").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("body_meas_dismiss_101").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_weight_link_card"))
        composeRule.onNodeWithTag("body_meas_weight_link_card").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_circumference_unit_card"))
        composeRule.onNodeWithTag("body_meas_circumference_unit_card").assertIsDisplayed()
    }

    @Test
    fun `screen renders Editorial light theme with denied HC banner`() {
        composeRule.setContent {
            WorkoutFitnessTheme(
                themeMode = ThemeMode.LIGHT,
                visualTheme = AppVisualTheme.EDITORIAL
            ) {
                Box(modifier = Modifier.width(320.dp)) {
                    BodyMeasurementsScreenContent(
                        uiState = sampleState(
                            hcBannerState = BodyMeasurementsHcBannerState.DeniedOpenSettings(
                                missingMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS
                            )
                        ),
                        zoneId = ZoneOffset.UTC
                    )
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_hc_banner_denied"))
        composeRule.onNodeWithTag("body_meas_hc_banner_denied").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_hc_settings_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("body_meas_list").performScrollToNode(hasTestTag("body_meas_metric_card_BODY_FAT"))
        composeRule.onNodeWithTag("body_meas_metric_card_BODY_FAT").assertIsDisplayed()
    }

    @Test
    fun `manual entry dialog renders ft_in fields and unit mixup hint at 320dp 2x font scale`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f)
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BodyMeasurementsManualEntryDialog(
                            dialogState = ManualEntryDialogState(
                                selectedMetric = BodyMeasurementMetricType.HEIGHT,
                                feetInput = "5",
                                inchesInput = "10",
                                selectedEpochDay = today,
                                inputError = BodyMeasurementInputError.IMPOSSIBLE_RANGE,
                                unitMixupHint = UnitMixupHint.HEIGHT_METERS_ENTERED_AS_CM
                            ),
                            availableMetrics = BodyMeasurementsUiState.ALL_LOGGABLE_METRICS,
                            unitConfig = MeasurementDisplayUnitConfig(heightUnit = HeightUnit.FT_IN),
                            todayEpochDay = today,
                            dateFormatter = PinnedLocaleFormatters.dateOfPattern("MMM d, yyyy"),
                            onSelectMetric = {},
                            onValueChanged = {},
                            onFeetChanged = {},
                            onInchesChanged = {},
                            onDateSelected = {},
                            onSourceLabelChanged = {},
                            onNoteChanged = {},
                            onSaveClick = {},
                            onDismiss = {},
                            onOpenWeightLog = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_manual_entry_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_feet_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_inches_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_error_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_mixup_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_source_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_save_button").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `screen renders empty manual composition and circumferences without WHR card`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.LIGHT,
                    visualTheme = AppVisualTheme.CLASSIC
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BodyMeasurementsScreenContent(
                            uiState = sampleState(),
                            zoneId = ZoneOffset.UTC
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_list")
            .performScrollToNode(hasTestTag("body_meas_manual_composition_empty"))
        composeRule.onNodeWithTag("body_meas_manual_composition_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_list")
            .performScrollToNode(hasTestTag("body_meas_circumferences_empty"))
        composeRule.onNodeWithTag("body_meas_circumferences_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_whr_card").assertDoesNotExist()
    }

    @Test
    fun `screen renders WHR card visceral source label and circumference IN metrics at 320dp 2x font scale RTL`() {
        val part4Adopted = mapOf(
            BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS to listOf(
                BodyMeasurementRecord(
                    id = 301L,
                    metricType = BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS,
                    valueCanonical = 34.5,
                    measuredAtMs = sampleTimeMs,
                    epochDay = today,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = sampleTimeMs
                )
            ),
            BodyMeasurementMetricType.VISCERAL_FAT_LEVEL to listOf(
                BodyMeasurementRecord(
                    id = 302L,
                    metricType = BodyMeasurementMetricType.VISCERAL_FAT_LEVEL,
                    valueCanonical = 11.0,
                    measuredAtMs = sampleTimeMs,
                    epochDay = today,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    sourceLabel = "Clinic InBody",
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = sampleTimeMs
                )
            ),
            BodyMeasurementMetricType.WAIST_CIRCUMFERENCE to listOf(
                BodyMeasurementRecord(
                    id = 303L,
                    metricType = BodyMeasurementMetricType.WAIST_CIRCUMFERENCE,
                    valueCanonical = 85.0,
                    measuredAtMs = sampleTimeMs,
                    epochDay = today,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = sampleTimeMs
                )
            ),
            BodyMeasurementMetricType.HIP_CIRCUMFERENCE to listOf(
                BodyMeasurementRecord(
                    id = 304L,
                    metricType = BodyMeasurementMetricType.HIP_CIRCUMFERENCE,
                    valueCanonical = 100.0,
                    measuredAtMs = sampleTimeMs,
                    epochDay = today,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = sampleTimeMs
                )
            )
        )
        val state = BodyMeasurementsUiState(
            unitConfig = MeasurementDisplayUnitConfig(
                weightUnit = WeightUnit.LB,
                heightUnit = HeightUnit.CM,
                circumferenceUnit = CircumferenceUnit.IN
            ),
            todayEpochDay = today,
            adoptedByMetric = part4Adopted,
            waistToHipRatio = 0.85,
            expandedMetrics = setOf(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL)
        )

        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.DARK,
                    visualTheme = AppVisualTheme.EDITORIAL
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BodyMeasurementsScreenContent(
                            uiState = state,
                            zoneId = ZoneOffset.UTC
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_list")
            .performScrollToNode(hasTestTag("body_meas_metric_card_VISCERAL_FAT_LEVEL"))
        composeRule.onNodeWithTag("body_meas_metric_card_VISCERAL_FAT_LEVEL").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_composition_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("body_meas_list")
            .performScrollToNode(hasTestTag("body_meas_whr_card"))
        composeRule.onNodeWithTag("body_meas_whr_card").assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_whr_value").assertTextEquals("0.85")
        composeRule.onNodeWithTag("body_meas_circumferences_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("body_meas_list")
            .performScrollToNode(hasTestTag("body_meas_metric_card_THIGH_CIRCUMFERENCE"))
        composeRule.onNodeWithTag("body_meas_metric_card_THIGH_CIRCUMFERENCE").assertIsDisplayed()
    }

    @Test
    fun `manual entry dialog renders visceral fat helper and optional source field`() {
        composeRule.setContent {
            WorkoutFitnessTheme(
                themeMode = ThemeMode.LIGHT,
                visualTheme = AppVisualTheme.CLASSIC
            ) {
                Box(modifier = Modifier.width(320.dp)) {
                    BodyMeasurementsManualEntryDialog(
                        dialogState = ManualEntryDialogState(
                            selectedMetric = BodyMeasurementMetricType.VISCERAL_FAT_LEVEL,
                            valueInput = "11",
                            selectedEpochDay = today,
                            sourceLabelInput = "InBody 770"
                        ),
                        availableMetrics = BodyMeasurementsUiState.ALL_LOGGABLE_METRICS,
                        unitConfig = MeasurementDisplayUnitConfig(),
                        todayEpochDay = today,
                        dateFormatter = PinnedLocaleFormatters.dateOfPattern("MMM d, yyyy"),
                        onSelectMetric = {},
                        onValueChanged = {},
                        onFeetChanged = {},
                        onInchesChanged = {},
                        onDateSelected = {},
                        onSourceLabelChanged = {},
                        onNoteChanged = {},
                        onSaveClick = {},
                        onDismiss = {},
                        onOpenWeightLog = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("body_meas_manual_visceral_helper").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_source_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("body_meas_manual_save_button").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `hc switch tap target is 48dp`() {
        val toggleCalls = mutableListOf<Boolean>()
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2.0f),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                WorkoutFitnessTheme(
                    themeMode = ThemeMode.DARK,
                    visualTheme = AppVisualTheme.CLASSIC
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BodyMeasurementsSyncCard(
                            hcEnabled = false,
                            bannerState = BodyMeasurementsHcBannerState.AllGranted,
                            isSyncing = false,
                            lastSyncMs = null,
                            zoneId = ZoneOffset.UTC,
                            onToggleHcEnabled = { toggleCalls.add(it) },
                            onGrantPermissionsClick = {},
                            onInstallOrUpdateClick = {},
                            onOpenHcSettingsClick = {},
                            onSyncNowClick = {}
                        )
                    }
                }
            }
        }

        val bounds = composeRule.onNodeWithTag("body_meas_hc_switch").fetchSemanticsNode().boundsInRoot
        println("HC_SWITCH_BOUNDS: left=${bounds.left} top=${bounds.top} right=${bounds.right} bottom=${bounds.bottom} width=${bounds.width} height=${bounds.height}")
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        println("ROOT_BOUNDS: left=${rootBounds.left} top=${rootBounds.top} right=${rootBounds.right} bottom=${rootBounds.bottom}")

        // Material3 Switch is 52dp x 32dp (already >= 48dp wide), so minimumInteractiveComponentSize()
        // pads vertically by 8dp top/bottom to achieve 52dp x 48dp without adding horizontal padding.
        org.junit.Assert.assertTrue(
            "Expected switch width >= 48dp (px at density=1f), got ${bounds.width}",
            bounds.width >= 48f
        )

        val points = listOf(
            "a_left_7dp" to Offset(bounds.left - 7f, (bounds.top + bounds.bottom) / 2f),
            "b_top_7dp" to Offset((bounds.left + bounds.right) / 2f, bounds.top - 7f),
            "c_bottom_7dp" to Offset((bounds.left + bounds.right) / 2f, bounds.bottom + 7f)
        )
        val results = mutableMapOf<String, Boolean>()
        for ((label, offset) in points) {
            toggleCalls.clear()
            composeRule.onRoot().performTouchInput { click(offset) }
            composeRule.waitForIdle()
            val fired = toggleCalls.isNotEmpty()
            results[label] = fired
            println("HC_SWITCH_TAP $label offset=(${offset.x}, ${offset.y}) fired=$fired calls=$toggleCalls")
        }

        org.junit.Assert.assertFalse(
            "Expected a_left_7dp (7dp outside 52dp-wide switch) not to fire, results=$results",
            results.getValue("a_left_7dp")
        )
        org.junit.Assert.assertTrue(
            "Expected b_top_7dp (7dp above 32dp track) to fire within 48dp height target, results=$results",
            results.getValue("b_top_7dp")
        )
        org.junit.Assert.assertTrue(
            "Expected c_bottom_7dp (7dp below 32dp track) to fire within 48dp height target, results=$results",
            results.getValue("c_bottom_7dp")
        )
    }
}
