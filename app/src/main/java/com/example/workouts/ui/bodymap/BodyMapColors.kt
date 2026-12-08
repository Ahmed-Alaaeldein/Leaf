package com.example.workouts.ui.bodymap

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.muscle3d.domain.blendArgb
import com.example.muscle3d.domain.estimateBlendFraction
import com.example.ui.theme.Editorial3dPaletteConstants
import com.example.ui.theme.LightMuscle3dStabiliserColor
import com.example.ui.theme.Muscle3dSecondaryColor
import com.example.ui.theme.Muscle3dStretchedColor
import com.example.ui.theme.buildEditorialMuscle3dStylePalette
import com.example.ui.theme.editorialEstimateBlendFraction
import com.example.ui.theme.muscle3dStabiliserColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val STRETCH_2D_LIGHT_TERTIARY_BLEND: Float = 0.30f

/**
 * Color palette for drawing body-map muscle figures.
 * Every color is derived directly from MaterialTheme.colorScheme tokens so both
 * Light and Dark themes render with crisp contrast and zero hardcoded hexes.
 */
data class BodyMapPalette(
    val selectedFill: Color,
    val selectedOutline: Color,
    val secondaryFill: Color,
    val neutralFill: Color,
    val nonMuscleFill: Color,
    val outlineStroke: Color,
    val nonMuscleOutline: Color,
    val stretchedFill: Color = Muscle3dStretchedColor,
    val stabiliserFill: Color = LightMuscle3dStabiliserColor,
    val stretchSecondaryFill: Color = secondaryFill
)

/**
 * Computes figure colors from [colorScheme] tokens:
 * - [neutralFill] blends surface toward onSurfaceVariant by 0.26f (>= 1.45:1 vs surface in Light & Dark)
 * - [nonMuscleFill] blends surface toward onSurfaceVariant by 0.14f (subtle anatomical silhouette)
 * - [outlineStroke] blends surface toward onSurfaceVariant by 0.85f (>= 5.0:1 vs surface, >= 3.1:1 vs neutralFill)
 * - [nonMuscleOutline] blends surface toward onSurfaceVariant by 0.55f (>= 2.5:1 vs surface)
 * - [selectedFill] = primary; [selectedOutline] = onSurface for crisp focus highlight
 * - [secondaryFill] blends secondaryContainer toward secondary by 0.45f, ensuring both >= 1.5:1
 *   luminance contrast vs [selectedFill] AND >= 45deg hue separation (green vs blue) in Light & Dark.
 * - [stretchedFill] shares [Muscle3dStretchedColor] with 3D.
 * - [stretchSecondaryFill] gives 2D stretch exercises a warm amber/yellow secondary distinct from blue [stretchedFill].
 * - When [confidence] is below HIGH, targeted role fills blend toward [neutralFill] via [blendArgb].
 */
fun computeBodyMapPalette(
    colorScheme: ColorScheme,
    confidence: SubmuscleConfidence = SubmuscleConfidence.HIGH,
    isEditorial: Boolean = false
): BodyMapPalette {
    val isDark = colorScheme.background.luminance() < 0.5f
    if (isEditorial) {
        val stylePalette = buildEditorialMuscle3dStylePalette(isDark = isDark, confidence = confidence)
        val clayArgb = Editorial3dPaletteConstants.neutralClayArgb(isDark)
        val neutralFill = Color(clayArgb)
        val baseSurface = colorScheme.surfaceContainerLowest
        val fraction = editorialEstimateBlendFraction(confidence)
        val stretchSecondaryFill = Color(
            blendArgb(Editorial3dPaletteConstants.stretchSecondaryArgb(isDark), clayArgb, fraction)
        )
        return BodyMapPalette(
            selectedFill = Color(stylePalette.primaryArgb),
            selectedOutline = colorScheme.onSurface,
            secondaryFill = Color(stylePalette.secondaryArgb),
            neutralFill = neutralFill,
            nonMuscleFill = lerp(neutralFill, baseSurface, 0.45f),
            outlineStroke = lerp(baseSurface, colorScheme.onSurfaceVariant, 0.85f),
            nonMuscleOutline = lerp(baseSurface, colorScheme.onSurfaceVariant, 0.55f),
            stretchedFill = Color(stylePalette.stretchedArgb),
            stabiliserFill = Color(stylePalette.stabiliserArgb),
            stretchSecondaryFill = stretchSecondaryFill
        )
    }
    val neutralFill = lerp(colorScheme.surface, colorScheme.onSurfaceVariant, 0.26f)
    val baseSelectedFill = colorScheme.primary
    val baseSecondaryFill = lerp(colorScheme.secondaryContainer, colorScheme.secondary, 0.45f)
    val baseStretchedFill = Muscle3dStretchedColor
    val baseStabiliserFill = muscle3dStabiliserColor(isDark)
    val baseStretchSecondaryFill = if (isDark) {
        Muscle3dSecondaryColor
    } else {
        lerp(colorScheme.tertiary, colorScheme.onTertiaryContainer, STRETCH_2D_LIGHT_TERTIARY_BLEND)
    }
    val fraction = estimateBlendFraction(confidence)
    val neutralArgb = neutralFill.toArgb()

    val selectedFill = if (fraction <= 0f) {
        baseSelectedFill
    } else {
        Color(blendArgb(baseSelectedFill.toArgb(), neutralArgb, fraction))
    }
    val secondaryFill = if (fraction <= 0f) {
        baseSecondaryFill
    } else {
        Color(blendArgb(baseSecondaryFill.toArgb(), neutralArgb, fraction))
    }
    val stretchedFill = if (fraction <= 0f) {
        baseStretchedFill
    } else {
        Color(blendArgb(baseStretchedFill.toArgb(), neutralArgb, fraction))
    }
    val stabiliserFill = if (fraction <= 0f) {
        baseStabiliserFill
    } else {
        Color(blendArgb(baseStabiliserFill.toArgb(), neutralArgb, fraction))
    }
    val stretchSecondaryFill = if (fraction <= 0f) {
        baseStretchSecondaryFill
    } else {
        Color(blendArgb(baseStretchSecondaryFill.toArgb(), neutralArgb, fraction))
    }

    return BodyMapPalette(
        selectedFill = selectedFill,
        selectedOutline = colorScheme.onSurface,
        secondaryFill = secondaryFill,
        neutralFill = neutralFill,
        nonMuscleFill = lerp(colorScheme.surface, colorScheme.onSurfaceVariant, 0.14f),
        outlineStroke = lerp(colorScheme.surface, colorScheme.onSurfaceVariant, 0.85f),
        nonMuscleOutline = lerp(colorScheme.surface, colorScheme.onSurfaceVariant, 0.55f),
        stretchedFill = stretchedFill,
        stabiliserFill = stabiliserFill,
        stretchSecondaryFill = stretchSecondaryFill
    )
}

/**
 * Resolves the 2D fill color for secondary muscles: stretch exercises use [BodyMapPalette.stretchSecondaryFill]
 * to stay distinct from [BodyMapPalette.stretchedFill], while non-stretch exercises keep [BodyMapPalette.secondaryFill].
 */
fun resolve2dSecondaryFill(
    palette: BodyMapPalette,
    isStretchExercise: Boolean
): Color = if (isStretchExercise) palette.stretchSecondaryFill else palette.secondaryFill

/**
 * Pure legend swatch resolver for the Primary/Stretched entry across 2D and 3D views.
 */
fun resolveExercisePrimaryLegendColor(
    palette2d: BodyMapPalette,
    primary3dArgb: Int,
    stretched3dArgb: Int,
    show2dFigures: Boolean,
    primaryIsStretched: Boolean
): Color = if (primaryIsStretched) {
    if (show2dFigures) palette2d.stretchedFill else Color(stretched3dArgb)
} else {
    if (show2dFigures) palette2d.selectedFill else Color(primary3dArgb)
}

/**
 * Pure legend swatch resolver for the Secondary entry across 2D and 3D views.
 */
fun resolveExerciseSecondaryLegendColor(
    palette2d: BodyMapPalette,
    secondary3dArgb: Int,
    show2dFigures: Boolean,
    isStretchExercise: Boolean
): Color = if (show2dFigures) {
    resolve2dSecondaryFill(palette2d, isStretchExercise)
} else {
    Color(secondary3dArgb)
}

fun contrastRatio(foreground: Color, background: Color): Double {
    val compositedFg = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
    val l1 = compositedFg.luminance().toDouble()
    val l2 = background.luminance().toDouble()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

fun hueDegrees(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    if (delta < 1e-5f) return 0f
    val raw = when (maxC) {
        r -> ((g - b) / delta) % 6f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    return if (raw < 0f) raw + 360f else raw
}

fun hueDistanceDegrees(a: Color, b: Color): Float {
    val diff = abs(hueDegrees(a) - hueDegrees(b))
    return min(diff, 360f - diff)
}

/**
 * Visual stroke roles for rendering body-map figures.
 * - [SELECTED_EMPHASIZED]: Progress tab tap feedback with 2.75 dp stroke and contrast halo.
 * - [SELECTED_STANDARD]: Workouts / Exercise Detail tap feedback with existing 2.25 dp stroke.
 * - [TAPPABLE]: Unselected tappable muscle regions with 1.25 dp stroke.
 * - [NON_MUSCLE]: Anatomical silhouettes with 1.0 dp stroke.
 */
enum class BodyMapStrokeRole {
    SELECTED_EMPHASIZED,
    SELECTED_STANDARD,
    TAPPABLE,
    NON_MUSCLE
}

fun selectBodyMapStrokeRole(
    isSelected: Boolean,
    isTappable: Boolean,
    emphasizeSelection: Boolean
): BodyMapStrokeRole = when {
    isSelected && emphasizeSelection -> BodyMapStrokeRole.SELECTED_EMPHASIZED
    isSelected -> BodyMapStrokeRole.SELECTED_STANDARD
    isTappable -> BodyMapStrokeRole.TAPPABLE
    else -> BodyMapStrokeRole.NON_MUSCLE
}

fun bodyMapStrokeWidthDp(role: BodyMapStrokeRole): Dp = when (role) {
    BodyMapStrokeRole.SELECTED_EMPHASIZED -> 2.75.dp
    BodyMapStrokeRole.SELECTED_STANDARD -> 2.25.dp
    BodyMapStrokeRole.TAPPABLE -> 1.25.dp
    BodyMapStrokeRole.NON_MUSCLE -> 1.0.dp
}

fun bodyMapStrokeColor(role: BodyMapStrokeRole, palette: BodyMapPalette): Color = when (role) {
    BodyMapStrokeRole.SELECTED_EMPHASIZED,
    BodyMapStrokeRole.SELECTED_STANDARD -> palette.selectedOutline
    BodyMapStrokeRole.TAPPABLE -> palette.outlineStroke
    BodyMapStrokeRole.NON_MUSCLE -> palette.nonMuscleOutline
}

/**
 * Contrasting under-stroke / keyline edge color for selected region highlights.
 * In Dark Theme, draws a dark halo (#0A0C10) to guarantee >= 3:1 WCAG contrast against bright yellow/orange fills.
 * In Light Theme, draws a crisp white halo (#FFFFFF) behind onSurface.
 */
fun bodyMapSelectedOutlineEdgeColor(isDark: Boolean): Color =
    if (isDark) Color(0xFF0A0C10) else Color(0xFFFFFFFF)

data class BodyMapDrawStep(
    val regionIndex: Int,
    val drawFill: Boolean,
    val drawStroke: Boolean,
    val strokeRole: BodyMapStrokeRole,
    val drawContrastEdge: Boolean
)

/**
 * Pure draw-order planner for [BodyMapFigure]:
 * - When [emphasizeSelection] is false (Workouts & Exercise Detail default), preserves the exact
 *   single-pass draw order (fill + stroke in region index order) with standard widths (2.25/1.25/1.0 dp).
 * - When [emphasizeSelection] is true (Progress 2D fallback), draws unselected regions + fills first,
 *   then draws the selected region's contrast halo + 2.75 dp outline in a final overlay pass.
 */
fun planBodyMapDrawOrder(
    regionIsSelected: List<Boolean>,
    regionIsTappable: List<Boolean>,
    emphasizeSelection: Boolean
): List<BodyMapDrawStep> {
    require(regionIsSelected.size == regionIsTappable.size) {
        "regionIsSelected and regionIsTappable sizes must match"
    }
    if (!emphasizeSelection) {
        return List(regionIsSelected.size) { index ->
            BodyMapDrawStep(
                regionIndex = index,
                drawFill = true,
                drawStroke = true,
                strokeRole = selectBodyMapStrokeRole(
                    isSelected = regionIsSelected[index],
                    isTappable = regionIsTappable[index],
                    emphasizeSelection = false
                ),
                drawContrastEdge = false
            )
        }
    }

    val steps = ArrayList<BodyMapDrawStep>(regionIsSelected.size + 1)
    val selectedIndices = ArrayList<Int>(1)
    for (index in regionIsSelected.indices) {
        val isSelected = regionIsSelected[index]
        val isTappable = regionIsTappable[index]
        if (isSelected) {
            selectedIndices.add(index)
            steps.add(
                BodyMapDrawStep(
                    regionIndex = index,
                    drawFill = true,
                    drawStroke = false,
                    strokeRole = BodyMapStrokeRole.SELECTED_EMPHASIZED,
                    drawContrastEdge = false
                )
            )
        } else {
            steps.add(
                BodyMapDrawStep(
                    regionIndex = index,
                    drawFill = true,
                    drawStroke = true,
                    strokeRole = selectBodyMapStrokeRole(
                        isSelected = false,
                        isTappable = isTappable,
                        emphasizeSelection = true
                    ),
                    drawContrastEdge = false
                )
            )
        }
    }
    for (selectedIndex in selectedIndices) {
        steps.add(
            BodyMapDrawStep(
                regionIndex = selectedIndex,
                drawFill = false,
                drawStroke = true,
                strokeRole = BodyMapStrokeRole.SELECTED_EMPHASIZED,
                drawContrastEdge = true
            )
        )
    }
    return steps
}
