package com.example.progress.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.muscle3d.ui.FilamentMuscleViewportFactory
import com.example.muscle3d.ui.Muscle3dViewportFactory
import com.example.ui.theme.*
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.workouts.ui.bodymap.MUSCLE_3D_VIEWPORT_MAX_HEIGHT_DP
import com.example.workouts.ui.bodymap.computeMuscle3dViewportHeight
import com.example.weight.ui.ProgressBodyWeightCard
import com.example.bodymeasurements.ui.ProgressBodyMeasurementsCard
import com.example.nutritiontrend.ui.ProgressNutritionTrendsRow

@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenWeightLog: () -> Unit = {},
    onOpenBodyMeasurements: () -> Unit = {},
    onOpenNutritionTrends: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewportFactory: Muscle3dViewportFactory = FilamentMuscleViewportFactory
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vitalsState by viewModel.vitalsState.collectAsStateWithLifecycle()
    val activityExtrasState by viewModel.activityExtrasState.collectAsStateWithLifecycle()
    val is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val showActivityDayNav = vitalsState !is ProgressVitalsUiState.Loading &&
        vitalsState !is ProgressVitalsUiState.Error &&
        vitalsState !is ProgressVitalsUiState.Content
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("progress_screen_root")
    ) {
        val isLandscapeTwoPane = maxWidth >= 600.dp

        if (isLandscapeTwoPane) {
            val landscapeViewportHeight: Dp = (maxHeight * 0.58f).coerceIn(
                minimumValue = 160.dp,
                maximumValue = MUSCLE_3D_VIEWPORT_MAX_HEIGHT_DP
            )
            val leftScrollState = rememberScrollState()
            val rightScrollState = rememberScrollState()

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Spacing16),
                horizontalArrangement = Arrangement.spacedBy(Spacing16)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(leftScrollState),
                    verticalArrangement = Arrangement.spacedBy(Spacing12)
                ) {
                    ProgressVolumeModelCard(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        figureGender = uiState.figureGender,
                        bundleState = uiState.muscle3dBundleState,
                        fallback2dSide = uiState.fallback2dSide,
                        viewportHeight = landscapeViewportHeight,
                        viewportFactory = viewportFactory,
                        onMeshPicked = viewModel::on3dMeshPicked,
                        onRegionSelected = viewModel::onRegionSelected,
                        on2dSideSelected = viewModel::on2dSideSelected,
                        onRendererError = viewModel::on3dRendererError
                    )
                    ProgressVolumeLegend()
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rightScrollState),
                    verticalArrangement = Arrangement.spacedBy(Spacing12)
                ) {
                    ProgressHeader()
                    ProgressVitalsCard(
                        vitalsState = vitalsState,
                        onPreviousDay = viewModel::onVitalsPreviousDay,
                        onNextDay = viewModel::onVitalsNextDay,
                        onRetry = viewModel::onVitalsRetry,
                        onOpenSettings = onNavigateToSettings
                    )
                    ProgressActivityCard(
                        activityState = activityExtrasState,
                        showDayNavigation = showActivityDayNav,
                        onPreviousDay = viewModel::onActivityPreviousDay,
                        onNextDay = viewModel::onActivityNextDay,
                        onRetry = viewModel::onActivityRetry,
                        onOpenSettings = onNavigateToSettings,
                        is24HourOverride = is24Hour
                    )
                    ProgressBodyWeightCard(onOpenWeightLog = onOpenWeightLog)
                    ProgressBodyMeasurementsCard(onOpenBodyMeasurements = onOpenBodyMeasurements)
                    ProgressNutritionTrendsRow(onOpenNutritionTrends = onOpenNutritionTrends)
                    ProgressStatusBanners(uiState = uiState)
                    ProgressSelectedRegionCard(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        onClearSelection = viewModel::onClearSelectedRegion
                    )
                    ProgressRegionVolumeList(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        onRegionSelected = viewModel::onRegionSelected
                    )
                }
            }
        } else {
            val portraitViewportHeight = computeMuscle3dViewportHeight(maxHeight)
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(Spacing16),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = ScreenMaxWidth),
                    verticalArrangement = Arrangement.spacedBy(Spacing12)
                ) {
                    ProgressHeader()

                    ProgressVitalsCard(
                        vitalsState = vitalsState,
                        onPreviousDay = viewModel::onVitalsPreviousDay,
                        onNextDay = viewModel::onVitalsNextDay,
                        onRetry = viewModel::onVitalsRetry,
                        onOpenSettings = onNavigateToSettings
                    )

                    ProgressActivityCard(
                        activityState = activityExtrasState,
                        showDayNavigation = showActivityDayNav,
                        onPreviousDay = viewModel::onActivityPreviousDay,
                        onNextDay = viewModel::onActivityNextDay,
                        onRetry = viewModel::onActivityRetry,
                        onOpenSettings = onNavigateToSettings,
                        is24HourOverride = is24Hour
                    )

                    ProgressBodyWeightCard(onOpenWeightLog = onOpenWeightLog)

                    ProgressBodyMeasurementsCard(onOpenBodyMeasurements = onOpenBodyMeasurements)

                    ProgressNutritionTrendsRow(onOpenNutritionTrends = onOpenNutritionTrends)

                    ProgressVolumeModelCard(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        figureGender = uiState.figureGender,
                        bundleState = uiState.muscle3dBundleState,
                        fallback2dSide = uiState.fallback2dSide,
                        viewportHeight = portraitViewportHeight,
                        viewportFactory = viewportFactory,
                        onMeshPicked = viewModel::on3dMeshPicked,
                        onRegionSelected = viewModel::onRegionSelected,
                        on2dSideSelected = viewModel::on2dSideSelected,
                        onRendererError = viewModel::on3dRendererError
                    )

                    ProgressVolumeLegend()

                    ProgressStatusBanners(uiState = uiState)

                    ProgressSelectedRegionCard(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        onClearSelection = viewModel::onClearSelectedRegion
                    )

                    ProgressRegionVolumeList(
                        summary = uiState.summary,
                        selectedRegion = uiState.selectedRegion,
                        onRegionSelected = viewModel::onRegionSelected
                    )

                    Spacer(modifier = Modifier.height(Spacing16))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing4)
    ) {
        Text(
            text = stringResource(R.string.title_progress),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("progress_screen_title")
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing8),
            verticalArrangement = Arrangement.spacedBy(Spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.progress_weekly_volume_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            Surface(
                shape = leafPick(RoundedCornerShape(8.dp)) { leafChipShape() },
                color = leafPick(MaterialTheme.colorScheme.secondaryContainer) { leafSurfaceChipColor() },
                border = leafPick<BorderStroke?>(null) { leafCardBorder() },
                modifier = Modifier.testTag("progress_window_label")
            ) {
                Text(
                    text = stringResource(R.string.progress_window_last_7_days),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing8, vertical = Spacing4)
                )
            }
        }
    }
}

@Composable
private fun ProgressStatusBanners(
    uiState: ProgressUiState
) {
    when {
        uiState.isExerciseDataLoading -> {
            Surface(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) { LocalLeafTokens.current.cardContainerColor },
                border = leafPick(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_exercise_data_loading_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing12),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16)
                ) {
                    CircularProgressIndicator()
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Spacing4)
                    ) {
                        Text(
                            text = stringResource(R.string.progress_exercise_data_loading),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.progress_exercise_data_loading_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        !uiState.isLoading && uiState.summary.isEmpty -> {
            Surface(
                shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
                color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) { LocalLeafTokens.current.cardContainerColor },
                border = leafPick(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_empty_week_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing16),
                    verticalArrangement = Arrangement.spacedBy(Spacing4)
                ) {
                    Text(
                        text = stringResource(R.string.progress_empty_week_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.progress_empty_week_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (!uiState.isExerciseDataLoading && uiState.summary.unattributedSets > 0) {
        ProgressUnattributedSetsBanner(unattributedSets = uiState.summary.unattributedSets)
    }
}
