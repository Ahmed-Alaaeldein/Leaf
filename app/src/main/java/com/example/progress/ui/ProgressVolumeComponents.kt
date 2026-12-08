package com.example.progress.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.muscle3d.domain.Muscle3dBundleState
import com.example.muscle3d.domain.Muscle3dStyleResolver
import com.example.muscle3d.ui.Muscle3dRenderMode
import com.example.muscle3d.ui.Muscle3dViewportCallbacks
import com.example.muscle3d.ui.Muscle3dViewportFactory
import com.example.muscle3d.ui.Muscle3dViewportState
import com.example.muscle3d.ui.ResumedOnly3dViewportHost
import com.example.progress.domain.RegionVolumeSummary
import com.example.progress.domain.VolumeBand
import com.example.progress.domain.WeeklyMuscleVolumeSummary
import com.example.ui.theme.*
import com.example.workouts.domain.FigureGender
import com.example.workouts.domain.FigureSide
import com.example.workouts.domain.MuscleRegion
import com.example.workouts.ui.bodymap.BodyMapFigure
import com.example.workouts.ui.bodymap.Muscle3dFallbackErrorLine
import com.example.workouts.ui.bodymap.computeMuscle3dStylePalette
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolves the swatch color for an active [VolumeBand], or `null` for [VolumeBand.NONE].
 */
fun volumeBandColor(
    band: VolumeBand,
    isEditorial: Boolean = false,
    isDark: Boolean = false
): Color? {
    if (isEditorial) {
        val bandIndex = when (band) {
            VolumeBand.NONE -> return null
            VolumeBand.BAND_1 -> 1
            VolumeBand.BAND_2 -> 2
            VolumeBand.BAND_3 -> 3
            VolumeBand.BAND_4 -> 4
        }
        return Editorial3dPaletteConstants.volumeBandArgb(bandIndex, isDark)?.let(::Color)
    }
    return when (band) {
        VolumeBand.NONE -> null
        VolumeBand.BAND_1 -> Muscle3dVolumeBand1Color
        VolumeBand.BAND_2 -> Muscle3dVolumeBand2Color
        VolumeBand.BAND_3 -> Muscle3dVolumeBand3Color
        VolumeBand.BAND_4 -> Muscle3dVolumeBand4Color
    }
}

private fun volumeNeutralSwatchColor(isEditorial: Boolean, isDark: Boolean): Color =
    if (isEditorial) Color(Editorial3dPaletteConstants.neutralClayArgb(isDark)) else ModelBodyBaseColor

/**
 * Formats weighted sets cleanly as an integer when whole (e.g., `12`) or one decimal (e.g., `12.5`).
 */
fun formatWeightedSets(value: Double): String {
    val rounded = value.roundToInt()
    return if (abs(value - rounded.toDouble()) < 0.001) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgressVolumeModelCard(
    summary: WeeklyMuscleVolumeSummary,
    selectedRegion: MuscleRegion?,
    figureGender: FigureGender,
    bundleState: Muscle3dBundleState,
    fallback2dSide: FigureSide,
    viewportHeight: Dp,
    viewportFactory: Muscle3dViewportFactory,
    onMeshPicked: (Int) -> Unit,
    onRegionSelected: (MuscleRegion) -> Unit,
    on2dSideSelected: (FigureSide) -> Unit,
    onRendererError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
        color = leafPick(MaterialTheme.colorScheme.surface) { LocalLeafTokens.current.cardContainerColor },
        border = leafPick(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_volume_model_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing8)
        ) {
            when (bundleState) {
                is Muscle3dBundleState.Idle,
                is Muscle3dBundleState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .testTag("progress_3d_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing8)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = stringResource(R.string.muscle_3d_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is Muscle3dBundleState.Ready -> {
                    val colorScheme = MaterialTheme.colorScheme
                    val isEditorial = LocalMuscleMapLook.current.isStudio
                    val palette = remember(colorScheme, isEditorial) {
                        computeMuscle3dStylePalette(colorScheme, isEditorial = isEditorial)
                    }
                    val regionStyles = remember(summary) { summary.regionMeshStyles() }
                    // Phase 14B: keep each region's volume-band colour with a boosted emissive glow when
                    // tapped (or SELECTED when the region has 0 sets / NEUTRAL).
                    val nodeStyles = remember(
                        bundleState.metadata.meshNodes,
                        bundleState.meshMap,
                        regionStyles,
                        selectedRegion
                    ) {
                        Muscle3dStyleResolver.resolveForRegionStyles(
                            meshes = bundleState.metadata.meshNodes,
                            meshMap = bundleState.meshMap,
                            regionStyles = regionStyles,
                            selectedRegions = if (selectedRegion != null) setOf(selectedRegion) else emptySet()
                        )
                    }
                    val allVisibleNodeIndices = remember(bundleState.metadata.meshNodes) {
                        bundleState.metadata.meshNodes.map { it.nodeIndex }.toSet()
                    }
                    var resetTrigger by remember { mutableIntStateOf(0) }

                    val viewportState = remember(
                        bundleState.metadata.meshNodes,
                        bundleState.glbAssetPath,
                        allVisibleNodeIndices,
                        palette,
                        nodeStyles,
                        resetTrigger
                    ) {
                        Muscle3dViewportState(
                            glbPayload = null,
                            meshes = bundleState.metadata.meshNodes,
                            selectedNodeIndex = null,
                            visibleNodeIndices = allVisibleNodeIndices,
                            backgroundColorArgb = palette.backgroundArgb,
                            highlightColorArgb = palette.selectedArgb,
                            resetCameraTrigger = resetTrigger,
                            glbAssetPath = bundleState.glbAssetPath,
                            renderMode = Muscle3dRenderMode.RegionStyled(
                                nodeStyles = nodeStyles,
                                palette = palette
                            ),
                            screenName = "Progress"
                        )
                    }

                    val callbacks = remember(onMeshPicked, onRendererError) {
                        object : Muscle3dViewportCallbacks {
                            override fun onMeshPicked(nodeIndex: Int) = onMeshPicked(nodeIndex)
                            override fun onFrameTimeAverageUpdated(avgFrameTimeMs: Double) = Unit
                            override fun onRendererReady(gpuLoadTimeMs: Long, postLoadMemoryBytes: Long) = Unit
                            override fun onRendererError() = onRendererError()
                        }
                    }

                    val contentDesc = stringResource(R.string.content_desc_muscle_3d_view)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .semantics { contentDescription = contentDesc }
                            .testTag("progress_3d_viewport_container")
                    ) {
                        ResumedOnly3dViewportHost(
                            viewportFactory = viewportFactory,
                            state = viewportState,
                            callbacks = callbacks,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing8),
                        verticalArrangement = Arrangement.spacedBy(Spacing8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.progress_volume_orbit_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        OutlinedButton(
                            onClick = { resetTrigger += 1 },
                            shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                            colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                            border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .testTag("progress_3d_reset_camera")
                        ) {
                            Text(text = stringResource(R.string.muscle_3d_action_reset_camera))
                        }
                    }
                }

                is Muscle3dBundleState.Error -> {
                    Muscle3dFallbackErrorLine(error = bundleState.error)

                    val segmentedColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                        activeBorderColor = MaterialTheme.colorScheme.outline,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_2d_side_toggle")
                    ) {
                        SegmentedButton(
                            selected = fallback2dSide == FigureSide.FRONT,
                            onClick = { on2dSideSelected(FigureSide.FRONT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = segmentedColors,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MinTouchTarget)
                                .testTag("progress_2d_side_front"),
                            label = { Text(text = stringResource(R.string.action_toggle_front)) }
                        )
                        SegmentedButton(
                            selected = fallback2dSide == FigureSide.BACK,
                            onClick = { on2dSideSelected(FigureSide.BACK) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = segmentedColors,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MinTouchTarget)
                                .testTag("progress_2d_side_back"),
                            label = { Text(text = stringResource(R.string.action_toggle_back)) }
                        )
                    }

                    val isEditorial = LocalMuscleMapLook.current.isStudio
                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    val regionFillOverrides = remember(summary, isEditorial, isDark) {
                        summary.regionVolumes.mapNotNull { rv ->
                            volumeBandColor(rv.band, isEditorial = isEditorial, isDark = isDark)
                                ?.let { color -> rv.region to color }
                        }.toMap()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .testTag("progress_2d_fallback_container"),
                        contentAlignment = Alignment.Center
                    ) {
                        BodyMapFigure(
                            gender = figureGender,
                            side = fallback2dSide,
                            selectedRegion = selectedRegion,
                            onRegionSelected = onRegionSelected,
                            regionFillOverrides = regionFillOverrides,
                            preserveOverrideFillWhenSelected = true,
                            emphasizeSelection = true,
                            isEditorial = isEditorial,
                            modifier = Modifier.height(viewportHeight)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressVolumeLegend(
    modifier: Modifier = Modifier
) {
    val isEditorial = LocalMuscleMapLook.current.isStudio
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val entries = listOf(
        Pair(volumeNeutralSwatchColor(isEditorial, isDark), R.string.progress_band_none_label),
        Pair(
            volumeBandColor(VolumeBand.BAND_1, isEditorial, isDark) ?: Muscle3dVolumeBand1Color,
            R.string.progress_band_1_label
        ),
        Pair(
            volumeBandColor(VolumeBand.BAND_2, isEditorial, isDark) ?: Muscle3dVolumeBand2Color,
            R.string.progress_band_2_label
        ),
        Pair(
            volumeBandColor(VolumeBand.BAND_3, isEditorial, isDark) ?: Muscle3dVolumeBand3Color,
            R.string.progress_band_3_label
        ),
        Pair(
            volumeBandColor(VolumeBand.BAND_4, isEditorial, isDark) ?: Muscle3dVolumeBand4Color,
            R.string.progress_band_4_label
        )
    )

    Surface(
        shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
        color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) { LocalLeafTokens.current.cardContainerColor },
        border = leafPick<BorderStroke?>(null) { leafCardBorder() },
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_volume_legend")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing8)
        ) {
            Text(
                text = stringResource(R.string.progress_volume_legend_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing12),
                verticalArrangement = Arrangement.spacedBy(Spacing8),
                modifier = Modifier.fillMaxWidth()
            ) {
                entries.forEachIndexed { index, (swatchColor, labelRes) ->
                    val label = stringResource(labelRes)
                    val swatchDesc = stringResource(R.string.progress_content_desc_legend_swatch, label)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing4),
                        modifier = Modifier.testTag("progress_legend_band_$index")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(swatchColor)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(3.dp)
                                )
                                .semantics { contentDescription = swatchDesc }
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressUnattributedSetsBanner(
    unattributedSets: Int,
    modifier: Modifier = Modifier
) {
    if (unattributedSets <= 0) return

    Surface(
        shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = leafPick(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { leafCardBorder() },
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_unattributed_sets_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing12),
            verticalArrangement = Arrangement.spacedBy(Spacing4)
        ) {
            Text(
                text = stringResource(R.string.progress_unattributed_sets_notice, unattributedSets),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("progress_unattributed_sets_text")
            )
            Text(
                text = stringResource(R.string.progress_unattributed_sets_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressSelectedRegionCard(
    summary: WeeklyMuscleVolumeSummary,
    selectedRegion: MuscleRegion?,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedRegion == null) {
        Surface(
            shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
            color = leafPick(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)) { LocalLeafTokens.current.cardContainerColor },
            border = leafPick<BorderStroke?>(null) { leafCardBorder() },
            modifier = modifier
                .fillMaxWidth()
                .testTag("progress_tap_hint_card")
        ) {
            Text(
                text = stringResource(R.string.progress_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing12)
            )
        }
        return
    }

    val regionSummary = summary.regionSummary(selectedRegion)
        ?: RegionVolumeSummary(
            region = selectedRegion,
            weightedSets = 0.0,
            band = VolumeBand.NONE,
            topExercises = emptyList()
        )
    val regionName = stringResource(selectedRegion.titleRes)
    val isEditorial = LocalMuscleMapLook.current.isStudio
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val swatchColor = volumeBandColor(regionSummary.band, isEditorial, isDark)
        ?: volumeNeutralSwatchColor(isEditorial, isDark)
    val swatchDesc = stringResource(R.string.progress_content_desc_volume_swatch, regionName)

    Card(
        shape = leafPick(RoundedCornerShape(12.dp)) { leafCardShape() },
        colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_selected_region_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing16),
            verticalArrangement = Arrangement.spacedBy(Spacing8)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Spacing4),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing8)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(swatchColor)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .semantics { contentDescription = swatchDesc }
                    )
                    Text(
                        text = regionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("progress_selected_region_title")
                    )
                }

                TextButton(
                    onClick = onClearSelection,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("progress_clear_selection_button")
                ) {
                    Text(text = stringResource(R.string.progress_action_clear_selection))
                }
            }

            Text(
                text = stringResource(
                    R.string.progress_region_weighted_sets,
                    formatWeightedSets(regionSummary.weightedSets)
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("progress_selected_region_sets")
            )

            if (regionSummary.topExercises.isEmpty()) {
                Text(
                    text = stringResource(R.string.progress_region_no_sets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("progress_selected_region_empty")
                )
            } else {
                Text(
                    text = stringResource(R.string.progress_top_exercises_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    regionSummary.topExercises.forEachIndexed { index, contrib ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("progress_top_exercise_$index")
                        ) {
                            Text(
                                text = contrib.exerciseName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(Spacing8))
                            Text(
                                text = stringResource(
                                    R.string.progress_region_sets_value,
                                    formatWeightedSets(contrib.weightedSets)
                                ),
                                style = leafPick(MaterialTheme.typography.bodyMedium) { LocalLeafTokens.current.monoSm },
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressRegionVolumeList(
    summary: WeeklyMuscleVolumeSummary,
    selectedRegion: MuscleRegion?,
    onRegionSelected: (MuscleRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_region_volume_list"),
        verticalArrangement = Arrangement.spacedBy(Spacing8)
    ) {
        Text(
            text = stringResource(R.string.progress_volume_list_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        val isEditorial = LocalMuscleMapLook.current.isStudio
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        summary.regionVolumes.forEach { item ->
            val isSelected = item.region == selectedRegion
            val regionName = stringResource(item.region.titleRes)
            val swatchColor = volumeBandColor(item.band, isEditorial, isDark)
                ?: volumeNeutralSwatchColor(isEditorial, isDark)
            val swatchDesc = stringResource(R.string.progress_content_desc_volume_swatch, regionName)

            val rowShape = leafPick(RoundedCornerShape(10.dp)) { leafCardShape() }
            Surface(
                shape = rowShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                } else {
                    leafPick(MaterialTheme.colorScheme.surface) { LocalLeafTokens.current.cardContainerColor }
                },
                border = BorderStroke(
                    width = if (isSelected) 2.dp else leafPick(1.dp) { LocalLeafTokens.current.cardBorderWidth },
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MinTouchTarget)
                    .clip(rowShape)
                    .clickable { onRegionSelected(item.region) }
                    .testTag("progress_region_row_${item.region.name.lowercase(Locale.US)}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing12, vertical = Spacing12)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(swatchColor)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .semantics { contentDescription = swatchDesc }
                    )
                    Spacer(modifier = Modifier.width(Spacing12))
                    Text(
                        text = regionName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(Spacing8))
                    Text(
                        text = stringResource(
                            R.string.progress_region_sets_value,
                            formatWeightedSets(item.weightedSets)
                        ),
                        style = leafPick(MaterialTheme.typography.bodyMedium) { LocalLeafTokens.current.monoSm },
                        fontWeight = if (item.weightedSets > 0.0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (item.weightedSets > 0.0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag(
                            "progress_region_sets_${item.region.name.lowercase(Locale.US)}"
                        )
                    )
                }
            }
        }
    }
}
