package com.example.workouts.ui.bodymap

import androidx.compose.ui.graphics.toArgb
import com.example.muscle3d.domain.Muscle3dMeshStyle
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.ui.theme.DarkMuscle3dBackground
import com.example.ui.theme.Editorial3dPaletteConstants
import com.example.ui.theme.LightMuscle3dBackground
import com.example.ui.theme.ModelBodyBaseColor
import com.example.ui.theme.Muscle3dPrimaryColor
import com.example.ui.theme.Muscle3dSecondaryColor
import com.example.ui.theme.Muscle3dSelectedColor
import com.example.ui.theme.buildEditorialMuscle3dStylePalette
import com.example.ui.theme.clampEditorialTemplateClayTone
import com.example.ui.theme.editorialEstimateBlendFraction
import com.example.ui.theme.highlightedRoleArgbsForContrastGuard
import com.example.ui.theme.minCvdWcagContrastRatio
import com.example.ui.theme.wcagContrastRatioArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Pure-JVM verification of Editorial 3D palette tokens, Vienot 1999 CVD contrasts,
 * D2 confidence blending, and distinct-template clay tone clamping (Phase 40D-1).
 */
class EditorialMuscle3dPaletteTest {

    @Test
    fun checkClassicPaletteUnchanged() {
        val classicLight = computeMuscle3dStylePalette(isDark = false, isEditorial = false)
        assertEquals(LightMuscle3dBackground.toArgb(), classicLight.backgroundArgb)
        assertEquals(Muscle3dPrimaryColor.toArgb(), classicLight.primaryArgb)
        assertEquals(Muscle3dSecondaryColor.toArgb(), classicLight.secondaryArgb)
        assertEquals(Muscle3dSelectedColor.toArgb(), classicLight.selectedArgb)
        assertFalse(classicLight.isEditorial)

        val classicDark = computeMuscle3dStylePalette(isDark = true, isEditorial = false)
        assertEquals(DarkMuscle3dBackground.toArgb(), classicDark.backgroundArgb)
        assertEquals(Muscle3dPrimaryColor.toArgb(), classicDark.primaryArgb)
        assertEquals(Muscle3dSecondaryColor.toArgb(), classicDark.secondaryArgb)
        assertEquals(Muscle3dSelectedColor.toArgb(), classicDark.selectedArgb)
        assertFalse(classicDark.isEditorial)
    }

    @Test
    fun checkEditorialLightLuminanceContrast() {
        val lightPal = buildEditorialMuscle3dStylePalette(isDark = false)
        assertTrue(lightPal.isEditorial)
        assertFalse(lightPal.isDark)
        assertEquals(Editorial3dPaletteConstants.LIGHT_BACKGROUND_ARGB, lightPal.backgroundArgb)
        assertEquals(Editorial3dPaletteConstants.LIGHT_NEUTRAL_CLAY_ARGB, lightPal.neutralArgb)

        val clay = lightPal.neutralArgb!!
        val roles = listOf(
            "PRIMARY" to lightPal.primaryArgb,
            "SECONDARY" to lightPal.secondaryArgb,
            "STRETCHED" to lightPal.stretchedArgb,
            "STABILISER" to lightPal.stabiliserArgb,
            "SELECTED" to lightPal.selectedArgb,
            "VOL_BAND_1" to lightPal.volumeBand1Argb,
            "VOL_BAND_2" to lightPal.volumeBand2Argb,
            "VOL_BAND_3" to lightPal.volumeBand3Argb,
            "VOL_BAND_4" to lightPal.volumeBand4Argb
        )

        for ((name, roleArgb) in roles) {
            val ratio = minCvdWcagContrastRatio(clay, roleArgb)
            // SELECTED is intentionally retained at ~1.60:1 vs clay per D1; all others exceed 1.50:1.
            val minExpected = if (name == "SELECTED") 1.55 else 1.50
            assertTrue(
                "Light Editorial $name vs clay ratio ($ratio) must be >= $minExpected",
                ratio >= minExpected
            )
        }
    }

    @Test
    fun checkEditorialDarkLuminanceContrast() {
        val darkPal = buildEditorialMuscle3dStylePalette(isDark = true)
        assertTrue(darkPal.isEditorial)
        assertTrue(darkPal.isDark)
        assertEquals(Editorial3dPaletteConstants.DARK_BACKGROUND_ARGB, darkPal.backgroundArgb)
        assertEquals(Editorial3dPaletteConstants.DARK_NEUTRAL_CLAY_ARGB, darkPal.neutralArgb)

        val clay = darkPal.neutralArgb!!
        val roles = listOf(
            "PRIMARY" to darkPal.primaryArgb,
            "SECONDARY" to darkPal.secondaryArgb,
            "STRETCHED" to darkPal.stretchedArgb,
            "STABILISER" to darkPal.stabiliserArgb,
            "SELECTED" to darkPal.selectedArgb,
            "VOL_BAND_1" to darkPal.volumeBand1Argb,
            "VOL_BAND_2" to darkPal.volumeBand2Argb,
            "VOL_BAND_3" to darkPal.volumeBand3Argb,
            "VOL_BAND_4" to darkPal.volumeBand4Argb
        )

        for ((name, roleArgb) in roles) {
            val ratio = minCvdWcagContrastRatio(clay, roleArgb)
            val minExpected = 1.48
            assertTrue(
                "Dark Editorial $name vs clay ratio ($ratio) must be >= $minExpected",
                ratio >= minExpected
            )
        }
    }

    @Test
    fun checkConfidenceBlendFractionsAndContrast() {
        assertEquals(0f, editorialEstimateBlendFraction(SubmuscleConfidence.HIGH), 0.0001f)
        assertEquals(0.12f, editorialEstimateBlendFraction(SubmuscleConfidence.MEDIUM), 0.0001f)
        assertEquals(0.25f, editorialEstimateBlendFraction(SubmuscleConfidence.LOW), 0.0001f)

        // D2 Verification: Verify role vs clay contrast at MEDIUM (0.12) and LOW (0.25) stays >= 1.35:1
        for (isDark in listOf(false, true)) {
            for (conf in listOf(SubmuscleConfidence.MEDIUM, SubmuscleConfidence.LOW)) {
                val pal = buildEditorialMuscle3dStylePalette(isDark = isDark, confidence = conf)
                val clay = pal.neutralArgb!!
                val roles = listOf(
                    "PRIMARY" to pal.primaryArgb,
                    "SECONDARY" to pal.secondaryArgb,
                    "STRETCHED" to pal.stretchedArgb,
                    "STABILISER" to pal.stabiliserArgb
                )
                for ((name, role) in roles) {
                    val ratio = minCvdWcagContrastRatio(clay, role)
                    assertTrue(
                        "Dark=$isDark $conf $name vs clay ratio ($ratio) must be >= 1.35",
                        ratio >= 1.35
                    )
                }
            }
        }
    }

    @Test
    fun checkAllConstantsInSingleObject() {
        // Assert all required PBR constants live in Editorial3dPaletteConstants per D1
        assertEquals(0.90f, Editorial3dPaletteConstants.NEUTRAL_ROUGHNESS, 0.001f)
        assertEquals(0.00f, Editorial3dPaletteConstants.NEUTRAL_METALLIC, 0.001f)
        assertEquals(0.00f, Editorial3dPaletteConstants.NEUTRAL_EMISSIVE_SCALE, 0.001f)

        assertEquals(0.78f, Editorial3dPaletteConstants.PRIMARY_ROUGHNESS, 0.001f)
        assertEquals(0.80f, Editorial3dPaletteConstants.SECONDARY_ROUGHNESS, 0.001f)
        assertEquals(0.80f, Editorial3dPaletteConstants.STRETCHED_ROUGHNESS, 0.001f)
        assertEquals(0.82f, Editorial3dPaletteConstants.STABILISER_ROUGHNESS, 0.001f)
        assertEquals(0.72f, Editorial3dPaletteConstants.SELECTED_ROUGHNESS, 0.001f)
        assertEquals(0.06f, Editorial3dPaletteConstants.SELECTED_EMISSIVE_SCALE, 0.001f)

        assertEquals(0.82f, Editorial3dPaletteConstants.VOLUME_BAND_1_ROUGHNESS, 0.001f)
        assertEquals(0.80f, Editorial3dPaletteConstants.VOLUME_BAND_2_ROUGHNESS, 0.001f)
        assertEquals(0.78f, Editorial3dPaletteConstants.VOLUME_BAND_3_ROUGHNESS, 0.001f)
        assertEquals(0.76f, Editorial3dPaletteConstants.VOLUME_BAND_4_ROUGHNESS, 0.001f)
        assertEquals(0.72f, Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_ROUGHNESS, 0.001f)
        assertEquals(0.08f, Editorial3dPaletteConstants.VOLUME_BAND_SELECTED_EMISSIVE_SCALE, 0.001f)

        assertEquals(16, Editorial3dPaletteConstants.MAX_DISTINCT_NEUTRAL_TEMPLATES)
        assertEquals(0.15f, Editorial3dPaletteConstants.NEUTRAL_TEMPLATE_NATIVE_LERP, 0.001f)
        assertEquals(1.50, Editorial3dPaletteConstants.MIN_TEMPLATE_ROLE_CONTRAST, 0.001)
    }

    @Test
    fun checkContrastGuardClampingCalculations() {
        val lightPal = buildEditorialMuscle3dStylePalette(isDark = false)
        val clay = lightPal.neutralArgb!!
        val roleArgbs = highlightedRoleArgbsForContrastGuard(lightPal)

        // Case 1: null native base color falls back to pure clay
        val nullResult = clampEditorialTemplateClayTone(clay, null, roleArgbs)
        assertEquals(clay, nullResult)

        // Case 2: similar native color (e.g. ModelBodyBaseColor) clamps safely
        val nativeBone = ModelBodyBaseColor.toArgb()
        val clamped = clampEditorialTemplateClayTone(clay, nativeBone, roleArgbs, minContrast = 1.50)
        assertNotNull(clamped)
        for (role in roleArgbs) {
            val ratio = minCvdWcagContrastRatio(clamped, role)
            // SELECTED pair allows 1.55+ min
            val expectedMin = if (role == lightPal.selectedArgb) 1.55 else 1.50
            assertTrue("Clamped tone vs role ($ratio) must satisfy min ratio", ratio >= expectedMin)
        }
    }
}
