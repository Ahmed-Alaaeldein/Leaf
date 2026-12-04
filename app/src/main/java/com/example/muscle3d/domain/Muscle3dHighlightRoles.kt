package com.example.muscle3d.domain

import kotlin.math.roundToInt

/**
 * Single source of truth for estimate shading blend fractions toward the neutral muscle colour.
 * HIGH confidence stays solid (0f).
 */
const val ESTIMATE_BLEND_MEDIUM: Float = 0.20f
const val ESTIMATE_BLEND_LOW: Float = 0.40f

/**
 * Returns the blend fraction toward the neutral mesh/body colour for [confidence].
 */
fun estimateBlendFraction(confidence: SubmuscleConfidence): Float = when (confidence) {
    SubmuscleConfidence.HIGH -> 0f
    SubmuscleConfidence.MEDIUM -> ESTIMATE_BLEND_MEDIUM
    SubmuscleConfidence.LOW -> ESTIMATE_BLEND_LOW
}

/**
 * Pure ARGB channel blend from [colorArgb] toward [neutralArgb] by [fraction] (clamped to 0f..1f).
 * At fraction <= 0f returns [colorArgb] unchanged; at fraction >= 1f returns [neutralArgb]'s RGB;
 * in all cases preserves [colorArgb]'s alpha channel.
 */
fun blendArgb(colorArgb: Int, neutralArgb: Int, fraction: Float): Int {
    val t = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    if (t <= 0f) return colorArgb
    val alpha = (colorArgb ushr 24) and 0xFF
    if (t >= 1f) {
        return (alpha shl 24) or (neutralArgb and 0x00FFFFFF)
    }

    val r0 = (colorArgb ushr 16) and 0xFF
    val g0 = (colorArgb ushr 8) and 0xFF
    val b0 = colorArgb and 0xFF

    val r1 = (neutralArgb ushr 16) and 0xFF
    val g1 = (neutralArgb ushr 8) and 0xFF
    val b1 = neutralArgb and 0xFF

    val r = (r0 + (r1 - r0) * t).roundToInt().coerceIn(0, 255)
    val g = (g0 + (g1 - g0) * t).roundToInt().coerceIn(0, 255)
    val b = (b0 + (b1 - b0) * t).roundToInt().coerceIn(0, 255)
    return (alpha shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Pure UI-independent legend visibility and wording decision for an exercise muscle view.
 */
data class ExerciseMuscleLegendState(
    val showPrimary: Boolean,
    val primaryIsStretched: Boolean,
    val showSecondary: Boolean,
    val showEstimateNote: Boolean,
    val showStabiliser: Boolean = false
)

/**
 * Computes which legend entries should be visible for an exercise muscle diagram.
 * - Replaces "Primary" label with "Stretched" when [isStretch] is true.
 * - Hides stabilisers when [isStretch] is true.
 * - Displays the estimate note whenever at least one highlighted group exists and
 *   [confidence] is not [SubmuscleConfidence.HIGH].
 */
fun resolveExerciseMuscleLegend(
    hasPrimary: Boolean,
    hasSecondary: Boolean,
    isStretch: Boolean,
    confidence: SubmuscleConfidence,
    hasStabiliser: Boolean = false
): ExerciseMuscleLegendState {
    val showStabiliser = hasStabiliser && !isStretch
    val hasAnyHighlightedGroup = hasPrimary || hasSecondary || showStabiliser
    return ExerciseMuscleLegendState(
        showPrimary = hasPrimary,
        primaryIsStretched = hasPrimary && isStretch,
        showSecondary = hasSecondary,
        showEstimateNote = hasAnyHighlightedGroup && confidence != SubmuscleConfidence.HIGH,
        showStabiliser = showStabiliser
    )
}
