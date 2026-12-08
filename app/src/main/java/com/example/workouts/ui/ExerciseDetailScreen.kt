package com.example.workouts.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.ImageView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.muscle3d.domain.ANATOMY_GROUP_INITIAL_CAP
import com.example.muscle3d.domain.MuscleRegionAnatomyGroup
import com.example.muscle3d.ui.FilamentMuscleViewportFactory
import com.example.muscle3d.ui.Muscle3dViewportFactory
import com.example.settings.data.MuscleMapDisplayMode
import com.example.settings.domain.WeightUnit
import com.example.ui.COMPACT_HEIGHT_BREAKPOINT
import com.example.ui.PHOTO_PLACEHOLDER_ASPECT_RATIO
import com.example.ui.TWO_PANE_MIN_WIDTH
import com.example.ui.computeExerciseDetailMediaSizeOrNull
import com.example.ui.theme.*
import com.example.workoutlog.domain.formatWeightDisplay
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.domain.EXERCISE_MEDIA_LOG_TAG
import com.example.workouts.domain.ExercisePersonalRecords
import com.example.workouts.domain.MuscleRegion
import com.example.workouts.domain.PersonalRecordEntry
import com.example.workouts.domain.buildMediaAssetPath
import com.example.workouts.domain.classifyMediaThrowableReason
import com.example.workouts.domain.formatMediaFailureLog
import com.example.workouts.domain.resolveGifDisplayMode
import com.example.workouts.domain.toDisplayExerciseName
import com.example.workouts.domain.toDisplayLabel
import com.example.workouts.ui.bodymap.computeMuscle3dViewportHeight
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Controller implementation wrapping native AnimatedImageDrawable.
 */
class AnimatedDrawablePlaybackController(
    private var drawable: AnimatedImageDrawable?
) : GifPlaybackController {
    override fun start() {
        drawable?.start()
    }

    override fun stop() {
        drawable?.stop()
    }

    override fun clear() {
        drawable?.stop()
        drawable = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    viewModel: ExerciseDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToWorkout: (key: String, name: String) -> Unit = { _, _ -> },
    viewportFactory: Muscle3dViewportFactory = FilamentMuscleViewportFactory,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    videoPlayerFactory: () -> VideoPlayerHandle = { RealVideoPlayerHandle() }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactWindow = maxHeight < COMPACT_HEIGHT_BREAKPOINT
        val allowTwoPaneWindow = isCompactWindow && maxWidth >= TWO_PANE_MIN_WIDTH

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = (uiState as? ExerciseDetailUiState.Success)?.exercise?.name?.let { toDisplayExerciseName(it) } ?: "",
                            style = leafPick(LocalTextStyle.current) { MaterialTheme.typography.headlineSmall },
                            maxLines = 1
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("exercise_detail_back")
                        ) {
                            LeafNavIconBox {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            }
                        }
                    },
                    colors = leafPick(
                        TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    ) { leafTopBarColors() },
                    modifier = Modifier.leafTopBarBorder()
                )
            },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            when (val state = uiState) {
                is ExerciseDetailUiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is ExerciseDetailUiState.NotFound -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(Spacing16)
                    ) {
                        Text(
                            text = stringResource(R.string.exercise_not_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is ExerciseDetailUiState.Success -> {
                    DetailContent(
                        state = state,
                        isCompactWindow = isCompactWindow,
                        allowTwoPaneWindow = allowTwoPaneWindow,
                        viewportFactory = viewportFactory,
                        ioDispatcher = ioDispatcher,
                        onDisplayModeSelected = viewModel::setMuscleMapDisplayMode,
                        on3dMeshPicked = viewModel::on3dMeshPicked,
                        on3dRendererError = viewModel::on3dRendererError,
                        onToggleLayerPeel = viewModel::setLayerPeelActive,
                        on3dToggleIsolate = viewModel::on3dToggleIsolateTappedRegion,
                        on3dToggleHide = viewModel::on3dToggleHideTappedRegion,
                        on3dShowAll = viewModel::on3dShowAllRegions,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        onAddToWorkout = onAddToWorkout,
                        videoPlayerFactory = videoPlayerFactory
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailContent(
    state: ExerciseDetailUiState.Success,
    isCompactWindow: Boolean,
    allowTwoPaneWindow: Boolean,
    viewportFactory: Muscle3dViewportFactory,
    ioDispatcher: CoroutineDispatcher,
    onDisplayModeSelected: (MuscleMapDisplayMode) -> Unit,
    on3dMeshPicked: (Int) -> Unit,
    on3dRendererError: () -> Unit,
    onToggleLayerPeel: (Boolean) -> Unit,
    on3dToggleIsolate: () -> Unit,
    on3dToggleHide: () -> Unit,
    on3dShowAll: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToWorkout: (key: String, name: String) -> Unit = { _, _ -> },
    videoPlayerFactory: () -> VideoPlayerHandle = { RealVideoPlayerHandle() }
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var isMuscleInfoExpanded by rememberSaveable { mutableStateOf(false) }

    val isPhotoSet = state.exercise.mediaType != "GIF" &&
        state.exercise.mediaType != "VIDEO" &&
        state.exercise.mediaType != "NONE" &&
        state.mediaList.isNotEmpty()
    val packFolder = state.packMeta?.packFolder ?: state.exercise.source
    val mediaFolder = state.packMeta?.mediaFolder ?: "media"
    val firstPhotoAssetPath = if (isPhotoSet) {
        buildMediaAssetPath(packFolder, mediaFolder, state.mediaList.first().file)
    } else {
        null
    }

    var resolvedPhotoAspect by remember(firstPhotoAssetPath) {
        mutableStateOf(
            firstPhotoAssetPath?.let { ExerciseMediaAspectCache.get(it) }
                ?: PHOTO_PLACEHOLDER_ASPECT_RATIO
        )
    }
    LaunchedEffect(firstPhotoAssetPath, ioDispatcher) {
        val path = firstPhotoAssetPath ?: return@LaunchedEffect
        val cached = ExerciseMediaAspectCache.get(path)
        if (cached != null) {
            resolvedPhotoAspect = cached
            return@LaunchedEffect
        }
        val measured = withContext(ioDispatcher) {
            readAssetImageAspectRatioOrNull(context, path)
        }
        if (measured != null) {
            ExerciseMediaAspectCache.put(path, measured)
            resolvedPhotoAspect = measured
        }
    }

    val mediaAspectRatio = if (isPhotoSet) resolvedPhotoAspect else 1f

    BoxWithConstraints(modifier = modifier) {
        val viewportHeight3d = computeMuscle3dViewportHeight(maxHeight)
        val twoPaneSize = if (allowTwoPaneWindow) {
            computeExerciseDetailMediaSizeOrNull(
                contentMaxWidth = maxWidth,
                contentMaxHeight = maxHeight,
                mediaAspectRatio = mediaAspectRatio,
                horizontalPadding = Spacing16 * 2,
                paneGap = Spacing16,
                verticalPadding = Spacing8 * 2
            )
        } else {
            null
        }

        if (twoPaneSize != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing16),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing16)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(twoPaneSize.mediaWidth)
                        .fillMaxHeight()
                        .padding(vertical = Spacing8)
                        .testTag("exercise_detail_left_pane")
                ) {
                    ExerciseMediaBox(
                        state = state,
                        ioDispatcher = ioDispatcher,
                        videoPlayerFactory = videoPlayerFactory,
                        modifier = Modifier.size(twoPaneSize.mediaWidth, twoPaneSize.mediaHeight)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(scrollState)
                        .padding(vertical = Spacing16)
                        .testTag("exercise_detail_right_pane")
                ) {
                    ExerciseAddToWorkoutButton(
                        state = state,
                        onAddToWorkout = onAddToWorkout
                    )

                    if (state.primaryRegions.isNotEmpty() ||
                        state.secondaryRegions.isNotEmpty() ||
                        state.stabiliserRegions.isNotEmpty() ||
                        state.detailedStabiliserMeshes.isNotEmpty()
                    ) {
                        Spacer(modifier = Modifier.height(Spacing16))
                        ExerciseDetailTrainedMusclesFigure(
                            state = state,
                            viewportHeight3d = viewportHeight3d,
                            viewportFactory = viewportFactory,
                            onDisplayModeSelected = onDisplayModeSelected,
                            on3dMeshPicked = on3dMeshPicked,
                            on3dRendererError = on3dRendererError,
                            onToggleLayerPeel = onToggleLayerPeel,
                            on3dToggleIsolate = on3dToggleIsolate,
                            on3dToggleHide = on3dToggleHide,
                            on3dShowAll = on3dShowAll,
                            isMuscleInfoExpanded = isMuscleInfoExpanded,
                            onToggleMuscleInfoExpanded = { isMuscleInfoExpanded = !isMuscleInfoExpanded }
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing16))

                    ExerciseMetadataCard(state = state)

                    if (!state.personalRecords.isEmpty) {
                        Spacer(modifier = Modifier.height(Spacing16))
                        ExerciseRecordsCard(
                            records = state.personalRecords,
                            weightUnit = state.weightUnit
                        )
                    }

                    val chartData = state.progressChart
                    val chartScale = state.progressChartScale
                    if (chartData != null && chartScale != null && chartData.points.size >= 2) {
                        Spacer(modifier = Modifier.height(Spacing16))
                        ExerciseProgressChartCard(
                            chartData = chartData,
                            chartScale = chartScale,
                            weightUnit = state.weightUnit
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing24))

                    ExerciseInstructionsSection(state = state)

                    Spacer(modifier = Modifier.height(Spacing24))

                    ExerciseFooterNotice(modifier = Modifier.padding(bottom = Spacing16))
                }
            }
        } else {
            val singleColumnMediaMax = if (isCompactWindow && maxWidth > maxHeight) {
                (maxHeight * 0.60f).coerceIn(140.dp, 420.dp)
            } else {
                420.dp
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(Spacing16)
            ) {
                ExerciseMediaBox(
                    state = state,
                    ioDispatcher = ioDispatcher,
                    videoPlayerFactory = videoPlayerFactory,
                    modifier = Modifier
                        .widthIn(max = singleColumnMediaMax)
                        .fillMaxWidth()
                        .aspectRatio(mediaAspectRatio)
                )

                Spacer(modifier = Modifier.height(Spacing16))

                ExerciseAddToWorkoutButton(
                    state = state,
                    onAddToWorkout = onAddToWorkout
                )

                Spacer(modifier = Modifier.height(Spacing16))

                ExerciseMetadataCard(state = state)

                if (state.primaryRegions.isNotEmpty() ||
                    state.secondaryRegions.isNotEmpty() ||
                    state.stabiliserRegions.isNotEmpty() ||
                    state.detailedStabiliserMeshes.isNotEmpty()
                ) {
                    Spacer(modifier = Modifier.height(Spacing16))
                    ExerciseDetailTrainedMusclesFigure(
                        state = state,
                        viewportHeight3d = viewportHeight3d,
                        viewportFactory = viewportFactory,
                        onDisplayModeSelected = onDisplayModeSelected,
                        on3dMeshPicked = on3dMeshPicked,
                        on3dRendererError = on3dRendererError,
                        onToggleLayerPeel = onToggleLayerPeel,
                        on3dToggleIsolate = on3dToggleIsolate,
                        on3dToggleHide = on3dToggleHide,
                        on3dShowAll = on3dShowAll,
                        isMuscleInfoExpanded = isMuscleInfoExpanded,
                        onToggleMuscleInfoExpanded = { isMuscleInfoExpanded = !isMuscleInfoExpanded }
                    )
                }

                if (!state.personalRecords.isEmpty) {
                    Spacer(modifier = Modifier.height(Spacing16))
                    ExerciseRecordsCard(
                        records = state.personalRecords,
                        weightUnit = state.weightUnit
                    )
                }

                val chartData = state.progressChart
                val chartScale = state.progressChartScale
                if (chartData != null && chartScale != null && chartData.points.size >= 2) {
                    Spacer(modifier = Modifier.height(Spacing16))
                    ExerciseProgressChartCard(
                        chartData = chartData,
                        chartScale = chartScale,
                        weightUnit = state.weightUnit
                    )
                }

                Spacer(modifier = Modifier.height(Spacing24))

                ExerciseInstructionsSection(state = state)

                Spacer(modifier = Modifier.height(Spacing24))

                ExerciseFooterNotice(modifier = Modifier.padding(bottom = Spacing16))
            }
        }
    }
}

@Composable
private fun ExerciseMediaBox(
    state: ExerciseDetailUiState.Success,
    ioDispatcher: CoroutineDispatcher,
    videoPlayerFactory: () -> VideoPlayerHandle,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .testTag("exercise_detail_media")
    ) {
        ExerciseMediaDisplay(
            exerciseKey = state.exercise.key,
            packFolder = state.packMeta?.packFolder ?: state.exercise.source,
            mediaType = state.exercise.mediaType,
            mediaFolder = state.packMeta?.mediaFolder ?: "media",
            mediaList = state.mediaList,
            ioDispatcher = ioDispatcher,
            videoPlayerFactory = videoPlayerFactory
        )
    }
}

@Composable
private fun ExerciseAddToWorkoutButton(
    state: ExerciseDetailUiState.Success,
    onAddToWorkout: (key: String, name: String) -> Unit
) {
    Button(
        onClick = { onAddToWorkout(state.exercise.key, state.exercise.name) },
        shape = leafPick(ButtonDefaults.shape) { leafButtonShape() },
        colors = leafPick(ButtonDefaults.buttonColors()) { leafPrimaryButtonColors() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exercise_detail_add_to_workout")
    ) {
        Text(text = stringResource(R.string.action_add_to_workout))
    }
}

@Composable
private fun ExerciseMetadataCard(
    state: ExerciseDetailUiState.Success
) {
    Surface(
        shape = leafPick(RoundedCornerShape(16.dp)) { leafCardShape() },
        color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) { LocalLeafTokens.current.cardContainerColor },
        border = leafPick<BorderStroke?>(null) { leafCardBorder() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exercise_detail_metadata_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing8),
            modifier = Modifier.padding(Spacing16)
        ) {
            if (state.primaryMuscles.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.exercise_detail_primary_muscles,
                        state.primaryMuscles.joinToString(", ") { toDisplayLabel(it) }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (state.secondaryMuscles.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.exercise_detail_secondary_muscles,
                        state.secondaryMuscles.joinToString(", ") { toDisplayLabel(it) }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.usesDetailedExerciseHighlight) {
                if (state.detailedPrimaryGroups.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.exercise_detail_submuscle_primary,
                            state.detailedPrimaryGroups.joinToString(", ") { it.label }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("exercise_detail_submuscle_primary")
                    )
                }
                if (state.detailedSecondaryGroups.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.exercise_detail_submuscle_secondary,
                            state.detailedSecondaryGroups.joinToString(", ") { it.label }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("exercise_detail_submuscle_secondary")
                    )
                }
            }

            if (state.anatomyGroups.isNotEmpty()) {
                ExerciseDetailAnatomyGroupSection(
                    groups = state.anatomyGroups,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = stringResource(R.string.exercise_detail_equipment, toDisplayLabel(state.exercise.equipment)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            val rawEq = state.exercise.equipmentRaw
            if (!rawEq.isNullOrBlank() && !rawEq.equals(state.exercise.equipment, ignoreCase = true)) {
                Text(
                    text = stringResource(R.string.exercise_detail_equipment_raw, rawEq),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!state.exercise.category.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.exercise_detail_category, toDisplayLabel(state.exercise.category)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!state.exercise.level.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.exercise_detail_level, toDisplayLabel(state.exercise.level)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ExerciseRecordsCard(
    records: ExercisePersonalRecords,
    weightUnit: WeightUnit
) {
    val unitLabel = stringResource(if (weightUnit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb)
    val dash = stringResource(R.string.exercise_records_empty_value)
    val locale = Locale.getDefault()
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
    }
    val formatRecordDate: (PersonalRecordEntry?) -> String? = { entry ->
        entry?.let { dateFormatter.format(LocalDate.ofEpochDay(it.date)) }
    }

    val heaviestText = records.heaviestWeight?.let { entry ->
        val wStr = formatWeightDisplay(entry.value, weightUnit)
        val reps = entry.set.reps ?: 0
        stringResource(R.string.exercise_records_weight_reps_value, wStr, unitLabel, reps)
    } ?: dash

    val e1rmText = records.estimated1Rm?.let { entry ->
        val wStr = formatWeightDisplay(entry.value, weightUnit)
        stringResource(R.string.exercise_records_weight_value, wStr, unitLabel)
    } ?: dash

    val volumeText = records.bestVolume?.let { entry ->
        val vStr = formatWeightDisplay(entry.value, weightUnit)
        stringResource(R.string.exercise_records_weight_value, vStr, unitLabel)
    } ?: dash

    val bwRepsText = records.mostRepsBodyweight?.let { entry ->
        val count = entry.value.roundToInt()
        if (count == 1) {
            stringResource(R.string.exercise_records_rep_singular, count)
        } else {
            stringResource(R.string.exercise_records_reps_value, count)
        }
    } ?: dash

    Surface(
        shape = leafPick(RoundedCornerShape(16.dp)) { leafCardShape() },
        color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) { LocalLeafTokens.current.cardContainerColor },
        border = leafPick<BorderStroke?>(null) { leafCardBorder() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exercise_records_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing12),
            modifier = Modifier.padding(Spacing16)
        ) {
            Text(
                text = stringResource(R.string.exercise_records_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("exercise_records_title")
            )

            RecordMetricRow(
                label = stringResource(R.string.exercise_records_heaviest),
                valueText = heaviestText,
                dateText = formatRecordDate(records.heaviestWeight),
                testTag = "exercise_record_heaviest"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RecordMetricRow(
                label = stringResource(R.string.exercise_records_estimated_1rm),
                valueText = e1rmText,
                dateText = formatRecordDate(records.estimated1Rm),
                testTag = "exercise_record_e1rm"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RecordMetricRow(
                label = stringResource(R.string.exercise_records_best_volume),
                valueText = volumeText,
                dateText = formatRecordDate(records.bestVolume),
                testTag = "exercise_record_volume"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RecordMetricRow(
                label = stringResource(R.string.exercise_records_most_reps_bw),
                valueText = bwRepsText,
                dateText = formatRecordDate(records.mostRepsBodyweight),
                testTag = "exercise_record_bodyweight_reps"
            )
        }
    }
}

@Composable
private fun RecordMetricRow(
    label: String,
    valueText: String,
    dateText: String?,
    testTag: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = valueText,
            style = leafPick(MaterialTheme.typography.bodyLarge) { LocalLeafTokens.current.monoMd },
            color = MaterialTheme.colorScheme.onSurface
        )
        if (dateText != null) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExerciseDetailTrainedMusclesFigure(
    state: ExerciseDetailUiState.Success,
    viewportHeight3d: Dp,
    viewportFactory: Muscle3dViewportFactory,
    onDisplayModeSelected: (MuscleMapDisplayMode) -> Unit,
    on3dMeshPicked: (Int) -> Unit,
    on3dRendererError: () -> Unit,
    onToggleLayerPeel: (Boolean) -> Unit,
    on3dToggleIsolate: () -> Unit,
    on3dToggleHide: () -> Unit,
    on3dShowAll: () -> Unit,
    isMuscleInfoExpanded: Boolean,
    onToggleMuscleInfoExpanded: () -> Unit
) {
    com.example.workouts.ui.bodymap.ExerciseMusclesFigure(
        primaryRegions = state.primaryRegions,
        secondaryRegions = state.secondaryRegions,
        gender = state.figureGender,
        modifier = Modifier.fillMaxWidth(),
        displayMode = state.muscleMapDisplayMode,
        bundle3dState = state.muscle3dBundleState,
        initialYawRad = state.initialYawRad,
        tappedMeshCaption = state.tappedMeshCaption,
        autoPeeledRegions = state.autoPeeledRegions,
        isLayerPeelActive = state.isLayerPeelActive,
        regionVisibility = state.regionVisibility,
        viewportHeight3d = viewportHeight3d,
        viewportFactory = viewportFactory,
        onDisplayModeSelected = onDisplayModeSelected,
        on3dMeshPicked = on3dMeshPicked,
        on3dRendererError = on3dRendererError,
        onToggleLayerPeel = onToggleLayerPeel,
        on3dToggleIsolate = on3dToggleIsolate,
        on3dToggleHide = on3dToggleHide,
        on3dShowAll = on3dShowAll,
        muscleMappingMode = state.muscleMappingMode,
        usesDetailedExerciseHighlight = state.usesDetailedExerciseHighlight,
        detailedPrimaryMeshes = state.detailedPrimaryMeshes,
        detailedSecondaryMeshes = state.detailedSecondaryMeshes,
        tappedSubmuscleMeshes = state.tappedSubmuscleMeshes,
        submuscleMap = state.submuscleMap,
        tappedMuscleInfo = state.tappedMuscleInfo,
        isMuscleInfoExpanded = isMuscleInfoExpanded,
        onToggleMuscleInfoExpanded = onToggleMuscleInfoExpanded,
        isStretchExercise = state.isStretchExercise,
        muscleMapConfidence = state.muscleMapConfidence,
        stabiliserRegions = state.stabiliserRegions,
        detailedStabiliserMeshes = state.detailedStabiliserMeshes
    )
}

@Composable
private fun ExerciseInstructionsSection(
    state: ExerciseDetailUiState.Success
) {
    if (state.instructionsList.isNotEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.exercise_detail_instructions_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("exercise_detail_instructions_header")
            )
            Spacer(modifier = Modifier.height(Spacing8))
            state.instructionsList.forEachIndexed { index, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing4)
                ) {
                    Text(
                        text = stringResource(R.string.exercise_detail_step_number, index + 1),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseFooterNotice(
    modifier: Modifier = Modifier
) {
    Text(
        text = stringResource(R.string.exercise_detail_footer_notice),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = modifier.testTag("exercise_detail_footer_notice")
    )
}

@Composable
private fun ExerciseDetailAnatomyGroupSection(
    groups: List<MuscleRegionAnatomyGroup>,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var expandedRegions by remember { mutableStateOf(setOf<MuscleRegion>()) }

    Column(
        modifier = modifier.testTag("exercise_detail_anatomy_section")
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = MinTouchTarget)
                .clickable { isExpanded = !isExpanded }
                .padding(vertical = Spacing4)
                .testTag("exercise_detail_anatomy_toggle")
        ) {
            Text(
                text = stringResource(R.string.exercise_detail_muscles_in_group_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Spacing8)
            )
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (isExpanded) {
                        R.string.content_desc_collapse_anatomy_group
                    } else {
                        R.string.content_desc_expand_anatomy_group
                    }
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isExpanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing8)
                    .testTag("exercise_detail_anatomy_content")
            ) {
                Text(
                    text = stringResource(R.string.exercise_detail_muscles_in_group_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exercise_detail_anatomy_note")
                )

                for (group in groups) {
                    val roleLabel = stringResource(
                        if (group.isPrimary) {
                            R.string.legend_primary_muscles
                        } else {
                            R.string.legend_secondary_muscles
                        }
                    )
                    val isRegionExpanded = group.region in expandedRegions
                    val visibleNames = if (isRegionExpanded || group.names.size <= ANATOMY_GROUP_INITIAL_CAP) {
                        group.names
                    } else {
                        group.names.take(ANATOMY_GROUP_INITIAL_CAP)
                    }
                    val remainingCount = (group.names.size - ANATOMY_GROUP_INITIAL_CAP).coerceAtLeast(0)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exercise_detail_anatomy_group_${group.region.name}")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.exercise_detail_anatomy_group_heading,
                                stringResource(group.region.titleRes),
                                roleLabel
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )

                        for (muscleName in visibleNames) {
                            Text(
                                text = muscleName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = Spacing8)
                            )
                        }

                        if (remainingCount > 0) {
                            val toggleTag = if (isRegionExpanded) {
                                "exercise_detail_anatomy_show_less_${group.region.name}"
                            } else {
                                "exercise_detail_anatomy_show_more_${group.region.name}"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = MinTouchTarget)
                                    .clickable {
                                        expandedRegions = if (isRegionExpanded) {
                                            expandedRegions - group.region
                                        } else {
                                            expandedRegions + group.region
                                        }
                                    }
                                    .padding(start = Spacing8, top = Spacing4, bottom = Spacing4)
                                    .testTag(toggleTag)
                            ) {
                                Text(
                                    text = if (isRegionExpanded) {
                                        stringResource(R.string.exercise_detail_show_less_muscles)
                                    } else {
                                        stringResource(R.string.exercise_detail_show_more_muscles, remainingCount)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

internal object ExerciseMediaAspectCache {
    private const val MAX_ENTRIES = 512
    private val map = LinkedHashMap<String, Float>(64, 0.75f, true)

    @Synchronized
    fun get(assetPath: String): Float? = map[assetPath]

    @Synchronized
    fun put(assetPath: String, aspectRatio: Float) {
        if (!aspectRatio.isFinite() || aspectRatio <= 0f) return
        if (map.size >= MAX_ENTRIES && !map.containsKey(assetPath)) {
            val oldest = map.entries.iterator().next().key
            map.remove(oldest)
        }
        map[assetPath] = aspectRatio
    }

    @Synchronized
    fun clear() {
        map.clear()
    }
}

internal fun computeAssetAspectRatioFromBounds(width: Int, height: Int): Float? {
    if (width <= 0 || height <= 0) return null
    val ratio = width.toFloat() / height.toFloat()
    return ratio.takeIf { it.isFinite() && it > 0f }
}

internal fun readAssetImageAspectRatioOrNull(context: Context, assetPath: String): Float? {
    return try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
        computeAssetAspectRatioFromBounds(options.outWidth, options.outHeight)
    } catch (_: Exception) {
        null
    }
}

internal fun decodeAssetImageBitmapWithReason(
    context: Context,
    assetPath: String
): Pair<Bitmap?, String?> {
    return try {
        val bmp = context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        if (bmp != null) {
            bmp to null
        } else {
            null to "NullDecodeResult"
        }
    } catch (e: Exception) {
        null to classifyMediaThrowableReason(e)
    }
}

@Composable
private fun ExerciseMediaDisplay(
    exerciseKey: String,
    packFolder: String,
    mediaType: String,
    mediaFolder: String,
    mediaList: List<ExerciseMediaEntity>,
    ioDispatcher: CoroutineDispatcher,
    videoPlayerFactory: () -> VideoPlayerHandle = { RealVideoPlayerHandle() }
) {
    val context = LocalContext.current
    val loggedFailureFiles = remember(exerciseKey) { mutableSetOf<String>() }
    val logFailureOnce: (String, String) -> Unit = remember(exerciseKey) {
        { fileName, reason ->
            if (loggedFailureFiles.add(fileName)) {
                Log.e(
                    EXERCISE_MEDIA_LOG_TAG,
                    formatMediaFailureLog(
                        exerciseKey = exerciseKey,
                        fileName = fileName,
                        reason = reason
                    )
                )
            }
        }
    }

    if (mediaList.isEmpty() || mediaType == "NONE") {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            NoMediaPlaceholder()
        }
        return
    }

    if (mediaType == "VIDEO") {
        val fileName = mediaList.first().file
        val assetPath = buildMediaAssetPath(packFolder, mediaFolder, fileName)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            VideoMediaDisplay(
                assetPath = assetPath,
                modifier = Modifier.fillMaxSize(),
                exerciseKey = exerciseKey,
                fileName = fileName,
                onFailureLogged = logFailureOnce,
                playerFactory = videoPlayerFactory
            )
        }
        return
    }

    if (mediaType == "GIF") {
        val fileName = mediaList.first().file
        val assetPath = buildMediaAssetPath(packFolder, mediaFolder, fileName)
        val displayMode = resolveGifDisplayMode(Build.VERSION.SDK_INT)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            if (displayMode == com.example.workouts.domain.GifDisplayMode.ANIMATED && Build.VERSION.SDK_INT >= 28) {
                var animatedDrawable by remember(assetPath) { mutableStateOf<AnimatedImageDrawable?>(null) }
                var fallbackBitmap by remember(assetPath) { mutableStateOf<Bitmap?>(null) }
                var decodeAttempted by remember(assetPath) { mutableStateOf(false) }
                val lifecycleOwner = LocalLifecycleOwner.current
                val playbackHolder = remember { GifPlaybackStateHolder() }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        playbackHolder.onLifecycleEvent(event)
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        playbackHolder.onLifecycleEvent(Lifecycle.Event.ON_RESUME)
                    }
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        playbackHolder.dispose()
                    }
                }

                LaunchedEffect(assetPath, ioDispatcher) {
                    animatedDrawable = null
                    fallbackBitmap = null
                    decodeAttempted = false
                    var failureReason: String? = null

                    val bytes = try {
                        withContext(ioDispatcher) {
                            context.assets.open(assetPath).use { it.readBytes() }
                        }
                    } catch (e: Exception) {
                        failureReason = classifyMediaThrowableReason(e)
                        null
                    }

                    var decodedAnim: AnimatedImageDrawable? = null
                    var decodedFallback: Bitmap? = null

                    if (bytes != null) {
                        val decodedDrawable = try {
                            val byteBuffer = ByteBuffer.wrap(bytes)
                            val source = ImageDecoder.createSource(byteBuffer)
                            val decoded = ImageDecoder.decodeDrawable(source)
                            if (decoded is AnimatedImageDrawable) {
                                decoded.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            }
                            decoded
                        } catch (e: Exception) {
                            failureReason = classifyMediaThrowableReason(e)
                            null
                        }

                        decodedAnim = decodedDrawable as? AnimatedImageDrawable
                        if (decodedAnim == null) {
                            decodedFallback = try {
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            } catch (e: Exception) {
                                if (failureReason == null) {
                                    failureReason = classifyMediaThrowableReason(e)
                                }
                                null
                            }
                            if (decodedFallback == null && failureReason == null) {
                                failureReason = "NullDecodeResult"
                            }
                        }
                    }

                    animatedDrawable = decodedAnim
                    fallbackBitmap = decodedFallback
                    playbackHolder.attachController(decodedAnim?.let { AnimatedDrawablePlaybackController(it) })
                    if (decodedAnim == null && decodedFallback == null) {
                        logFailureOnce(fileName, failureReason ?: "NullDecodeResult")
                    }
                    decodeAttempted = true
                }

                val currentDrawable = animatedDrawable
                val currentFallback = fallbackBitmap
                when {
                    currentDrawable != null -> {
                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                    setImageDrawable(currentDrawable)
                                    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                                        override fun onViewAttachedToWindow(v: View) {
                                            if (playbackHolder.isPlaying) {
                                                currentDrawable.start()
                                            }
                                        }
                                        override fun onViewDetachedFromWindow(v: View) {}
                                    })
                                }
                            },
                            update = { view ->
                                if (view.drawable != currentDrawable) {
                                    view.setImageDrawable(currentDrawable)
                                }
                                if (playbackHolder.isPlaying && !currentDrawable.isRunning) {
                                    currentDrawable.start()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    currentFallback != null -> {
                        Image(
                            bitmap = currentFallback.asImageBitmap(),
                            contentDescription = stringResource(R.string.content_desc_exercise_media),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    decodeAttempted -> {
                        MediaLoadErrorPlaceholder()
                    }
                }
            } else {
                var bitmap by remember(assetPath) { mutableStateOf<Bitmap?>(null) }
                var decodeAttempted by remember(assetPath) { mutableStateOf(false) }

                LaunchedEffect(assetPath, ioDispatcher) {
                    bitmap = null
                    decodeAttempted = false
                    val (decoded, reason) = withContext(ioDispatcher) {
                        decodeAssetImageBitmapWithReason(context, assetPath)
                    }
                    if (decoded != null) {
                        bitmap = decoded
                    } else {
                        logFailureOnce(fileName, reason ?: "NullDecodeResult")
                    }
                    decodeAttempted = true
                }

                val currentBitmap = bitmap
                when {
                    currentBitmap != null -> {
                        Image(
                            bitmap = currentBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.content_desc_exercise_media),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    decodeAttempted -> {
                        MediaLoadErrorPlaceholder()
                    }
                }
            }
        }
    } else {
        // PHOTOS: cross-fade loop between images every 1.5s without blocking the main thread
        val mediaKey = remember(packFolder, mediaFolder, mediaList) {
            mediaList.joinToString("|") { it.file }
        }
        var currentIndex by remember(mediaKey) { mutableIntStateOf(0) }
        var displayedBitmap by remember(mediaKey) { mutableStateOf<Bitmap?>(null) }
        var hasFinishedInitialLoad by remember(mediaKey) { mutableStateOf(false) }

        LaunchedEffect(mediaKey) {
            if (mediaList.size > 1) {
                while (true) {
                    delay(1500)
                    currentIndex = (currentIndex + 1) % mediaList.size
                }
            }
        }

        val currentFile = mediaList.getOrNull(currentIndex)?.file
        LaunchedEffect(packFolder, mediaFolder, currentFile, ioDispatcher) {
            if (currentFile != null) {
                val assetPath = buildMediaAssetPath(packFolder, mediaFolder, currentFile)
                val (decoded, reason) = withContext(ioDispatcher) {
                    decodeAssetImageBitmapWithReason(context, assetPath)
                }
                if (decoded != null) {
                    displayedBitmap = decoded
                } else {
                    if (!hasFinishedInitialLoad) {
                        displayedBitmap = null
                    }
                    logFailureOnce(currentFile, reason ?: "NullDecodeResult")
                }
                hasFinishedInitialLoad = true
            } else {
                displayedBitmap = null
                hasFinishedInitialLoad = true
            }
        }

        when {
            displayedBitmap != null -> {
                Crossfade(
                    targetState = displayedBitmap,
                    animationSpec = tween(400),
                    label = "ExercisePhotoCrossfade"
                ) { bmp ->
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.content_desc_exercise_media),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            hasFinishedInitialLoad -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    MediaLoadErrorPlaceholder()
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {}
            }
        }
    }
}

@Composable
internal fun NoMediaPlaceholder() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing8),
        modifier = Modifier.testTag("exercise_no_media_placeholder")
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_workouts),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp)
        )
        Text(
            text = stringResource(R.string.exercise_no_animation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
    }
}

@Composable
internal fun MediaLoadErrorPlaceholder() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing4),
        modifier = Modifier
            .padding(horizontal = Spacing16)
            .testTag("exercise_media_error_placeholder")
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_workouts),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = stringResource(R.string.exercise_media_error_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.exercise_media_error_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            textAlign = TextAlign.Center
        )
    }
}
