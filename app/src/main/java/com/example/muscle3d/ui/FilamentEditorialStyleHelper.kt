package com.example.muscle3d.ui

import android.util.Log
import com.example.muscle3d.domain.Muscle3dMeshStyle
import com.example.ui.theme.Editorial3dPaletteConstants
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import kotlin.math.pow

/**
 * Filament lighting and Editorial PBR material parameter helpers (Phase 40D-1).
 * Keeps lighting constants, parameter guards, and in-place LightManager/IndirectLight updates
 * isolated from [FilamentMuscleRenderer.kt].
 */
internal object FilamentEditorialStyleHelper {

    // Tunable studio lighting constants (D3)
    const val CLASSIC_KEY_INTENSITY: Float = 95_000f
    const val CLASSIC_IBL_INTENSITY: Float = 32_000f
    const val CLASSIC_KEY_R: Float = 1.0f
    const val CLASSIC_KEY_G: Float = 0.98f
    const val CLASSIC_KEY_B: Float = 0.95f

    const val EDITORIAL_LIGHT_KEY_INTENSITY: Float = 65_000f
    const val EDITORIAL_LIGHT_IBL_INTENSITY: Float = 48_000f
    const val EDITORIAL_DARK_KEY_INTENSITY: Float = 60_000f
    const val EDITORIAL_DARK_IBL_INTENSITY: Float = 42_000f
    const val EDITORIAL_KEY_R: Float = 1.0f
    const val EDITORIAL_KEY_G: Float = 0.985f
    const val EDITORIAL_KEY_B: Float = 0.96f

    enum class LightingMode {
        CLASSIC,
        EDITORIAL_LIGHT,
        EDITORIAL_DARK
    }

    fun resolveLightingMode(isEditorial: Boolean, isDark: Boolean): LightingMode = when {
        !isEditorial -> LightingMode.CLASSIC
        isDark -> LightingMode.EDITORIAL_DARK
        else -> LightingMode.EDITORIAL_LIGHT
    }

    /**
     * Updates key light (via [LightManager]) and the single retained [IndirectLight]
     * (`setIntensity`) IN PLACE without creating a second [IndirectLight].
     */
    fun applyStudioLightingIfChanged(
        engine: Engine?,
        keyLightEntity: Int,
        indirectLight: IndirectLight?,
        previousMode: LightingMode?,
        isEditorial: Boolean,
        isDark: Boolean
    ): LightingMode? {
        val targetMode = resolveLightingMode(isEditorial = isEditorial, isDark = isDark)
        if (targetMode == previousMode) return previousMode
        val eng = engine ?: return previousMode
        val keyIntensity: Float
        val iblIntensity: Float
        val r: Float
        val g: Float
        val b: Float
        when (targetMode) {
            LightingMode.CLASSIC -> {
                keyIntensity = CLASSIC_KEY_INTENSITY
                iblIntensity = CLASSIC_IBL_INTENSITY
                r = CLASSIC_KEY_R
                g = CLASSIC_KEY_G
                b = CLASSIC_KEY_B
            }
            LightingMode.EDITORIAL_LIGHT -> {
                keyIntensity = EDITORIAL_LIGHT_KEY_INTENSITY
                iblIntensity = EDITORIAL_LIGHT_IBL_INTENSITY
                r = EDITORIAL_KEY_R
                g = EDITORIAL_KEY_G
                b = EDITORIAL_KEY_B
            }
            LightingMode.EDITORIAL_DARK -> {
                keyIntensity = EDITORIAL_DARK_KEY_INTENSITY
                iblIntensity = EDITORIAL_DARK_IBL_INTENSITY
                r = EDITORIAL_KEY_R
                g = EDITORIAL_KEY_G
                b = EDITORIAL_KEY_B
            }
        }
        val lm = eng.lightManager
        val li = lm.getInstance(keyLightEntity)
        if (li != 0) {
            lm.setIntensity(li, keyIntensity)
            lm.setColor(li, r, g, b)
        }
        indirectLight?.setIntensity(iblIntensity)
        return targetMode
    }

    /**
     * Applies color, emissive, and optional PBR roughness/metallic factors to [instance]
     * with strict `material.hasParameter(...)` guards on every parameter (D6).
     */
    fun applyMaterialParameters(
        instance: MaterialInstance?,
        argb: Int,
        emissiveScale: Float,
        roughnessFactor: Float?,
        metallicFactor: Float?,
        tag: String
    ) {
        if (instance == null) return
        val (linR, linG, linB) = argbToLinearRgb(argb)
        val material = instance.material
        if (material.hasParameter("baseColorFactor")) {
            instance.setParameter("baseColorFactor", linR, linG, linB, 1.0f)
        }
        if (roughnessFactor != null && material.hasParameter("roughnessFactor")) {
            instance.setParameter("roughnessFactor", roughnessFactor)
        }
        if (metallicFactor != null && material.hasParameter("metallicFactor")) {
            instance.setParameter("metallicFactor", metallicFactor)
        }
        if (material.hasParameter("emissiveFactor")) {
            instance.setParameter(
                "emissiveFactor",
                linR * emissiveScale,
                linG * emissiveScale,
                linB * emissiveScale
            )
        } else {
            Log.w(
                tag,
                "Material '${material.name}' does not expose emissiveFactor; glow scale $emissiveScale not applied"
            )
        }
    }

    fun applyStyleMaterial(
        instance: MaterialInstance?,
        style: Muscle3dMeshStyle,
        palette: Muscle3dStylePalette,
        tag: String
    ) {
        val roughness = if (palette.isEditorial) {
            Editorial3dPaletteConstants.roughnessForStyle(style)
        } else {
            null
        }
        val metallic = if (palette.isEditorial) {
            Editorial3dPaletteConstants.metallicForStyle(style)
        } else {
            null
        }
        when (style) {
            Muscle3dMeshStyle.NEUTRAL -> {
                val clayArgb = palette.neutralArgb ?: return
                applyMaterialParameters(
                    instance = instance,
                    argb = clayArgb,
                    emissiveScale = palette.neutralEmissiveScale,
                    roughnessFactor = palette.neutralRoughnessFactor ?: roughness,
                    metallicFactor = palette.neutralMetallicFactor ?: metallic,
                    tag = tag
                )
            }
            Muscle3dMeshStyle.STABILISER -> applyMaterialParameters(
                instance, palette.stabiliserArgb, palette.stabiliserEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.SECONDARY -> applyMaterialParameters(
                instance, palette.secondaryArgb, palette.secondaryEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.PRIMARY -> applyMaterialParameters(
                instance, palette.primaryArgb, palette.primaryEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.STRETCHED -> applyMaterialParameters(
                instance, palette.stretchedArgb, palette.stretchedEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.SELECTED -> applyMaterialParameters(
                instance, palette.selectedArgb, palette.selectedEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_1 -> applyMaterialParameters(
                instance, palette.volumeBand1Argb, palette.volumeBand1EmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_2 -> applyMaterialParameters(
                instance, palette.volumeBand2Argb, palette.volumeBand2EmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_3 -> applyMaterialParameters(
                instance, palette.volumeBand3Argb, palette.volumeBand3EmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_4 -> applyMaterialParameters(
                instance, palette.volumeBand4Argb, palette.volumeBand4EmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_1_SELECTED -> applyMaterialParameters(
                instance, palette.volumeBand1Argb, palette.volumeBand1SelectedEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_2_SELECTED -> applyMaterialParameters(
                instance, palette.volumeBand2Argb, palette.volumeBand2SelectedEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_3_SELECTED -> applyMaterialParameters(
                instance, palette.volumeBand3Argb, palette.volumeBand3SelectedEmissiveScale, roughness, metallic, tag
            )
            Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED -> applyMaterialParameters(
                instance, palette.volumeBand4Argb, palette.volumeBand4SelectedEmissiveScale, roughness, metallic, tag
            )
        }
    }

    /**
     * Emits the single-line D6 diagnostic once per session load.
     */
    fun emitEditorialMaterialLog(
        templateCount: Int,
        mode: String,
        neutralInstances: List<MaterialInstance>
    ) {
        val sampleMaterial = neutralInstances.firstOrNull()?.material
        val hasRoughness = sampleMaterial?.hasParameter("roughnessFactor") == true
        val hasMetallic = sampleMaterial?.hasParameter("metallicFactor") == true
        val hasEmissive = sampleMaterial?.hasParameter("emissiveFactor") == true
        Log.i(
            Muscle3dEngineHolder.PERF_TAG,
            "Muscle3dPerf event=editorial_material templates=$templateCount " +
                "hasRoughness=$hasRoughness hasMetallic=$hasMetallic hasEmissive=$hasEmissive mode=$mode"
        )
    }

    fun argbToLinearRgb(argb: Int): Triple<Float, Float, Float> {
        fun srgbToLinear(c: Float): Float {
            return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        }
        val r = srgbToLinear(((argb ushr 16) and 0xFF) / 255f)
        val g = srgbToLinear(((argb ushr 8) and 0xFF) / 255f)
        val b = srgbToLinear((argb and 0xFF) / 255f)
        return Triple(r, g, b)
    }
}
