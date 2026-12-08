package com.example.ui.theme

import com.example.muscle3d.domain.Muscle3dMeshStyle
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.muscle3d.domain.blendArgb
import com.example.muscle3d.ui.Muscle3dStylePalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Single source of truth for Editorial ("Leaf Editorial Athletic") 3D colors, PBR material factors,
 * confidence blend constants, and distinct-template neutral clay clamping.
 *
 * Pure Kotlin (no Android/Compose framework types) so all palette and CVD invariants are
 * directly verifiable in plain JVM unit tests.
 */
object Editorial3dPaletteConstants {

    // --- Light Editorial ARGBs ---
    const val LIGHT_BACKGROUND_ARGB: Int = 0xFFF1F0EB.toInt()
    const val LIGHT_NEUTRAL_CLAY_ARGB: Int = 0xFFB39A84.toInt()
    const val LIGHT_PRIMARY_ARGB: Int = 0xFF5A0F1C.toInt()
    const val LIGHT_SECONDARY_ARGB: Int = 0xFF2F7D64.toInt()
    const val LIGHT_STRETCHED_ARGB: Int = 0xFF25507D.toInt()
    const val LIGHT_STABILISER_ARGB: Int = 0xFF5D3E84.toInt()
    // Weakest pair vs clay (~1.60:1 protanopia / 1.63:1 normal) intentionally retained per D1.
    const val LIGHT_SELECTED_ARGB: Int = 0xFFF0C46B.toInt()
    const val LIGHT_VOLUME_BAND_1_ARGB: Int = 0xFFEDC36A.toInt()
    const val LIGHT_VOLUME_BAND_2_ARGB: Int = 0xFFB86056.toInt()
    const val LIGHT_VOLUME_BAND_3_ARGB: Int = 0xFF912D3C.toInt()
    const val LIGHT_VOLUME_BAND_4_ARGB: Int = 0xFF5A0F1C.toInt()

    // --- Dark Editorial ARGBs ---
    const val DARK_BACKGROUND_ARGB: Int = 0xFF1B1C1A.toInt()
    const val DARK_NEUTRAL_CLAY_ARGB: Int = 0xFF7A6757.toInt()
    const val DARK_PRIMARY_ARGB: Int = 0xFF7C303E.toInt()
    const val DARK_SECONDARY_ARGB: Int = 0xFF5ECFAA.toInt()
    const val DARK_STRETCHED_ARGB: Int = 0xFF264263.toInt()
    const val DARK_STABILISER_ARGB: Int = 0xFF9F84BF.toInt()
    const val DARK_SELECTED_ARGB: Int = 0xFFFFF4CE.toInt()
    const val DARK_VOLUME_BAND_1_ARGB: Int = 0xFF7C303E.toInt()
    const val DARK_VOLUME_BAND_2_ARGB: Int = 0xFFC7807B.toInt()
    const val DARK_VOLUME_BAND_3_ARGB: Int = 0xFFE6AE8A.toInt()
    const val DARK_VOLUME_BAND_4_ARGB: Int = 0xFFFFF0BE.toInt()

    // --- PBR Material Factors (Step 0 Table 3.2) ---
    const val NEUTRAL_ROUGHNESS: Float = 0.90f
    const val NEUTRAL_METALLIC: Float = 0.0f
    const val NEUTRAL_EMISSIVE_SCALE: Float = 0.00f

    const val PRIMARY_ROUGHNESS: Float = 0.78f
    const val PRIMARY_METALLIC: Float = 0.0f
    const val PRIMARY_EMISSIVE_SCALE: Float = 0.00f

    const val SECONDARY_ROUGHNESS: Float = 0.80f
    const val SECONDARY_METALLIC: Float = 0.0f
    const val SECONDARY_EMISSIVE_SCALE: Float = 0.00f

    const val STRETCHED_ROUGHNESS: Float = 0.80f
    const val STRETCHED_METALLIC: Float = 0.0f
    const val STRETCHED_EMISSIVE_SCALE: Float = 0.00f

    const val STABILISER_ROUGHNESS: Float = 0.82f
    const val STABILISER_METALLIC: Float = 0.0f
    const val STABILISER_EMISSIVE_SCALE: Float = 0.00f

    const val SELECTED_ROUGHNESS: Float = 0.72f
    const val SELECTED_METALLIC: Float = 0.0f
    const val SELECTED_EMISSIVE_SCALE: Float = 0.06f

    const val VOLUME_BAND_1_ROUGHNESS: Float = 0.82f
    const val VOLUME_BAND_2_ROUGHNESS: Float = 0.80f
    const val VOLUME_BAND_3_ROUGHNESS: Float = 0.78f
    const val VOLUME_BAND_4_ROUGHNESS: Float = 0.76f
    const val VOLUME_BAND_METALLIC: Float = 0.0f
    const val VOLUME_BAND_EMISSIVE_SCALE: Float = 0.00f

    const val VOLUME_BAND_SELECTED_ROUGHNESS: Float = 0.72f
    const val VOLUME_BAND_SELECTED_METALLIC: Float = 0.0f
    const val VOLUME_BAND_SELECTED_EMISSIVE_SCALE: Float = 0.08f

    // --- Editorial confidence blend fractions (D2) ---
    const val EDITORIAL_ESTIMATE_BLEND_MEDIUM: Float = 0.12f
    const val EDITORIAL_ESTIMATE_BLEND_LOW: Float = 0.25f

    // --- Distinct NEUTRAL template clay toning (D5) ---
    const val MAX_DISTINCT_NEUTRAL_TEMPLATES: Int = 16
    const val NEUTRAL_TEMPLATE_NATIVE_LERP: Float = 0.15f
    const val MIN_TEMPLATE_ROLE_CONTRAST: Double = 1.50

    fun roughnessForStyle(style: Muscle3dMeshStyle): Float = when (style) {
        Muscle3dMeshStyle.NEUTRAL -> NEUTRAL_ROUGHNESS
        Muscle3dMeshStyle.PRIMARY -> PRIMARY_ROUGHNESS
        Muscle3dMeshStyle.SECONDARY -> SECONDARY_ROUGHNESS
        Muscle3dMeshStyle.STRETCHED -> STRETCHED_ROUGHNESS
        Muscle3dMeshStyle.STABILISER -> STABILISER_ROUGHNESS
        Muscle3dMeshStyle.SELECTED -> SELECTED_ROUGHNESS
        Muscle3dMeshStyle.VOLUME_BAND_1 -> VOLUME_BAND_1_ROUGHNESS
        Muscle3dMeshStyle.VOLUME_BAND_2 -> VOLUME_BAND_2_ROUGHNESS
        Muscle3dMeshStyle.VOLUME_BAND_3 -> VOLUME_BAND_3_ROUGHNESS
        Muscle3dMeshStyle.VOLUME_BAND_4 -> VOLUME_BAND_4_ROUGHNESS
        Muscle3dMeshStyle.VOLUME_BAND_1_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_2_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_3_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED -> VOLUME_BAND_SELECTED_ROUGHNESS
    }

    fun metallicForStyle(style: Muscle3dMeshStyle): Float = when (style) {
        Muscle3dMeshStyle.NEUTRAL -> NEUTRAL_METALLIC
        Muscle3dMeshStyle.PRIMARY -> PRIMARY_METALLIC
        Muscle3dMeshStyle.SECONDARY -> SECONDARY_METALLIC
        Muscle3dMeshStyle.STRETCHED -> STRETCHED_METALLIC
        Muscle3dMeshStyle.STABILISER -> STABILISER_METALLIC
        Muscle3dMeshStyle.SELECTED -> SELECTED_METALLIC
        Muscle3dMeshStyle.VOLUME_BAND_1,
        Muscle3dMeshStyle.VOLUME_BAND_2,
        Muscle3dMeshStyle.VOLUME_BAND_3,
        Muscle3dMeshStyle.VOLUME_BAND_4 -> VOLUME_BAND_METALLIC
        Muscle3dMeshStyle.VOLUME_BAND_1_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_2_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_3_SELECTED,
        Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED -> VOLUME_BAND_SELECTED_METALLIC
    }

    fun neutralClayArgb(isDark: Boolean): Int =
        if (isDark) DARK_NEUTRAL_CLAY_ARGB else LIGHT_NEUTRAL_CLAY_ARGB

    fun stretchSecondaryArgb(isDark: Boolean): Int =
        if (isDark) DARK_VOLUME_BAND_3_ARGB else LIGHT_SELECTED_ARGB

    fun volumeBandArgb(bandIndex: Int, isDark: Boolean): Int? = when (bandIndex) {
        1 -> if (isDark) DARK_VOLUME_BAND_1_ARGB else LIGHT_VOLUME_BAND_1_ARGB
        2 -> if (isDark) DARK_VOLUME_BAND_2_ARGB else LIGHT_VOLUME_BAND_2_ARGB
        3 -> if (isDark) DARK_VOLUME_BAND_3_ARGB else LIGHT_VOLUME_BAND_3_ARGB
        4 -> if (isDark) DARK_VOLUME_BAND_4_ARGB else LIGHT_VOLUME_BAND_4_ARGB
        else -> null
    }
}

fun editorialEstimateBlendFraction(confidence: SubmuscleConfidence): Float = when (confidence) {
    SubmuscleConfidence.HIGH -> 0f
    SubmuscleConfidence.MEDIUM -> Editorial3dPaletteConstants.EDITORIAL_ESTIMATE_BLEND_MEDIUM
    SubmuscleConfidence.LOW -> Editorial3dPaletteConstants.EDITORIAL_ESTIMATE_BLEND_LOW
}

fun buildEditorialMuscle3dStylePalette(
    isDark: Boolean,
    confidence: SubmuscleConfidence = SubmuscleConfidence.HIGH
): Muscle3dStylePalette {
    val backgroundArgb = if (isDark) {
        Editorial3dPaletteConstants.DARK_BACKGROUND_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_BACKGROUND_ARGB
    }
    val clayArgb = if (isDark) {
        Editorial3dPaletteConstants.DARK_NEUTRAL_CLAY_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_NEUTRAL_CLAY_ARGB
    }
    val basePrimary = if (isDark) {
        Editorial3dPaletteConstants.DARK_PRIMARY_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_PRIMARY_ARGB
    }
    val baseSecondary = if (isDark) {
        Editorial3dPaletteConstants.DARK_SECONDARY_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_SECONDARY_ARGB
    }
    val baseStretched = if (isDark) {
        Editorial3dPaletteConstants.DARK_STRETCHED_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_STRETCHED_ARGB
    }
    val baseStabiliser = if (isDark) {
        Editorial3dPaletteConstants.DARK_STABILISER_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_STABILISER_ARGB
    }
    val selectedArgb = if (isDark) {
        Editorial3dPaletteConstants.DARK_SELECTED_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_SELECTED_ARGB
    }
    val band1 = if (isDark) {
        Editorial3dPaletteConstants.DARK_VOLUME_BAND_1_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_VOLUME_BAND_1_ARGB
    }
    val band2 = if (isDark) {
        Editorial3dPaletteConstants.DARK_VOLUME_BAND_2_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_VOLUME_BAND_2_ARGB
    }
    val band3 = if (isDark) {
        Editorial3dPaletteConstants.DARK_VOLUME_BAND_3_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_VOLUME_BAND_3_ARGB
    }
    val band4 = if (isDark) {
        Editorial3dPaletteConstants.DARK_VOLUME_BAND_4_ARGB
    } else {
        Editorial3dPaletteConstants.LIGHT_VOLUME_BAND_4_ARGB
    }
    val fraction = editorialEstimateBlendFraction(confidence)
    return Muscle3dStylePalette(
        backgroundArgb = backgroundArgb,
        secondaryArgb = blendArgb(baseSecondary, clayArgb, fraction),
        primaryArgb = blendArgb(basePrimary, clayArgb, fraction),
        selectedArgb = selectedArgb,
        secondaryEmissiveScale = Editorial3dPaletteConstants.SECONDARY_EMISSIVE_SCALE,
        primaryEmissiveScale = Editorial3dPaletteConstants.PRIMARY_EMISSIVE_SCALE,
        selectedEmissiveScale = Editorial3dPaletteConstants.SELECTED_EMISSIVE_SCALE,
        stretchedArgb = blendArgb(baseStretched, clayArgb, fraction),
        stretchedEmissiveScale = Editorial3dPaletteConstants.STRETCHED_EMISSIVE_SCALE,
        stabiliserArgb = blendArgb(baseStabiliser, clayArgb, fraction),
        stabiliserEmissiveScale = Editorial3dPaletteConstants.STABILISER_EMISSIVE_SCALE,
        volumeBand1Argb = band1,
        volumeBand2Argb = band2,
        volumeBand3Argb = band3,
        volumeBand4Argb = band4,
        volumeBand1EmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_EMISSIVE_SCALE,
        volumeBand2EmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_EMISSIVE_SCALE,
        volumeBand3EmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_EMISSIVE_SCALE,
        volumeBand4EmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_EMISSIVE_SCALE,
        volumeBand1SelectedEmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_EMISSIVE_SCALE,
        volumeBand2SelectedEmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_EMISSIVE_SCALE,
        volumeBand3SelectedEmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_EMISSIVE_SCALE,
        volumeBand4SelectedEmissiveScale = Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_EMISSIVE_SCALE,
        isEditorial = true,
        isDark = isDark,
        neutralArgb = clayArgb,
        neutralRoughnessFactor = Editorial3dPaletteConstants.NEUTRAL_ROUGHNESS,
        neutralMetallicFactor = Editorial3dPaletteConstants.NEUTRAL_METALLIC,
        neutralEmissiveScale = Editorial3dPaletteConstants.NEUTRAL_EMISSIVE_SCALE,
        highlightRoughnessFactor = Editorial3dPaletteConstants.SELECTED_ROUGHNESS,
        highlightMetallicFactor = Editorial3dPaletteConstants.SELECTED_METALLIC
    )
}

/**
 * All highlighted role ARGBs in [palette] that coexist against NEUTRAL clay meshes and must retain
 * >= 1.5:1 luminance contrast against every per-template clay tone.
 */
fun highlightedRoleArgbsForContrastGuard(palette: Muscle3dStylePalette): List<Int> = listOf(
    palette.primaryArgb,
    palette.secondaryArgb,
    palette.stretchedArgb,
    palette.stabiliserArgb,
    palette.selectedArgb,
    palette.volumeBand1Argb,
    palette.volumeBand2Argb,
    palette.volumeBand3Argb,
    palette.volumeBand4Argb
)

/**
 * Computes the per-template Editorial clay ARGB for [nativeBaseColorArgb]:
 * `lerp(clayArgb, nativeBaseColorArgb, 0.15)` clamped down toward `clayArgb` so no template falls
 * below [minContrast] (`1.50:1`) against any highlighted role across normal, protanopia, and
 * deuteranopia (Vienot 1999).
 */
fun clampEditorialTemplateClayTone(
    clayArgb: Int,
    nativeBaseColorArgb: Int?,
    highlightedRoleArgbs: List<Int>,
    minContrast: Double = Editorial3dPaletteConstants.MIN_TEMPLATE_ROLE_CONTRAST
): Int {
    if (nativeBaseColorArgb == null) return clayArgb
    val maxFraction = Editorial3dPaletteConstants.NEUTRAL_TEMPLATE_NATIVE_LERP
    val fullCandidate = blendArgb(clayArgb, nativeBaseColorArgb, maxFraction)
    if (meetsMinContrastAgainstRoles(fullCandidate, highlightedRoleArgbs, minContrast)) {
        return fullCandidate
    }
    if (!meetsMinContrastAgainstRoles(clayArgb, highlightedRoleArgbs, minContrast)) {
        return clayArgb
    }
    var low = 0f
    var high = maxFraction
    repeat(12) {
        val mid = (low + high) * 0.5f
        val candidate = blendArgb(clayArgb, nativeBaseColorArgb, mid)
        if (meetsMinContrastAgainstRoles(candidate, highlightedRoleArgbs, minContrast)) {
            low = mid
        } else {
            high = mid
        }
    }
    return blendArgb(clayArgb, nativeBaseColorArgb, low)
}

private fun meetsMinContrastAgainstRoles(
    candidateArgb: Int,
    highlightedRoleArgbs: List<Int>,
    minContrast: Double
): Boolean {
    for (roleArgb in highlightedRoleArgbs) {
        if (minCvdWcagContrastRatio(candidateArgb, roleArgb) < minContrast) {
            return false
        }
    }
    return true
}

internal enum class EditorialVisionDeficiency {
    NORMAL,
    PROTANOPIA,
    DEUTERANOPIA
}

internal fun srgbByteToLinear(channel: Int): Double {
    val c = (channel and 0xFF) / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

internal fun linearToSrgbByte(linear: Double): Int {
    val clamped = linear.coerceIn(0.0, 1.0)
    val srgb = if (clamped <= 0.0031308) 12.92 * clamped else 1.055 * clamped.pow(1.0 / 2.4) - 0.055
    return (srgb * 255.0).roundToInt().coerceIn(0, 255)
}

/**
 * Simulates protanopia / deuteranopia using Vienot, Brettel & Mollon (1999) linearized sRGB
 * transformation matrices.
 */
internal fun simulateVienot1999Argb(argb: Int, vision: EditorialVisionDeficiency): Int {
    if (vision == EditorialVisionDeficiency.NORMAL) return argb
    val lr = srgbByteToLinear(argb ushr 16)
    val lg = srgbByteToLinear(argb ushr 8)
    val lb = srgbByteToLinear(argb)

    val lCone = 17.8824 * lr + 43.5161 * lg + 4.11935 * lb
    val mCone = 3.45565 * lr + 27.1554 * lg + 3.86714 * lb
    val sCone = 0.0299566 * lr + 0.184309 * lg + 1.46709 * lb

    val simL: Double
    val simM: Double
    when (vision) {
        EditorialVisionDeficiency.PROTANOPIA -> {
            simL = 2.02344 * mCone - 2.52581 * sCone
            simM = mCone
        }
        EditorialVisionDeficiency.DEUTERANOPIA -> {
            simL = lCone
            simM = 0.494207 * lCone + 1.24827 * sCone
        }
        EditorialVisionDeficiency.NORMAL -> {
            simL = lCone
            simM = mCone
        }
    }
    val simS = sCone

    val outR = linearToSrgbByte(0.0809444479 * simL - 0.130504409 * simM + 0.116721066 * simS)
    val outG = linearToSrgbByte(-0.0102485335 * simL + 0.0540193266 * simM - 0.113614708 * simS)
    val outB = linearToSrgbByte(-0.000365296938 * simL - 0.00412161469 * simM + 0.693511405 * simS)
    val alpha = (argb ushr 24) and 0xFF
    return (alpha shl 24) or (outR shl 16) or (outG shl 8) or outB
}

internal fun wcagRelativeLuminanceArgb(argb: Int): Double {
    val r = srgbByteToLinear(argb ushr 16)
    val g = srgbByteToLinear(argb ushr 8)
    val b = srgbByteToLinear(argb)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

internal fun wcagContrastRatioArgb(argbA: Int, argbB: Int): Double {
    val l1 = wcagRelativeLuminanceArgb(argbA)
    val l2 = wcagRelativeLuminanceArgb(argbB)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

internal fun minCvdWcagContrastRatio(argbA: Int, argbB: Int): Double {
    val normal = wcagContrastRatioArgb(argbA, argbB)
    val prot = wcagContrastRatioArgb(
        simulateVienot1999Argb(argbA, EditorialVisionDeficiency.PROTANOPIA),
        simulateVienot1999Argb(argbB, EditorialVisionDeficiency.PROTANOPIA)
    )
    val deut = wcagContrastRatioArgb(
        simulateVienot1999Argb(argbA, EditorialVisionDeficiency.DEUTERANOPIA),
        simulateVienot1999Argb(argbB, EditorialVisionDeficiency.DEUTERANOPIA)
    )
    return min(normal, min(prot, deut))
}
