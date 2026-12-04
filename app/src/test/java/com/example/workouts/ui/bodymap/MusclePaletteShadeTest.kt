package com.example.workouts.ui.bodymap

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.muscle3d.domain.ESTIMATE_BLEND_LOW
import com.example.muscle3d.domain.ESTIMATE_BLEND_MEDIUM
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.muscle3d.domain.blendArgb
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.DarkMuscle3dBackground
import com.example.ui.theme.DarkMuscle3dStabiliserColor
import com.example.ui.theme.LightColorScheme
import com.example.ui.theme.LightMuscle3dBackground
import com.example.ui.theme.LightMuscle3dStabiliserColor
import com.example.ui.theme.MUSCLE_3D_PRIMARY_EMISSIVE_SCALE
import com.example.ui.theme.MUSCLE_3D_STABILISER_EMISSIVE_SCALE
import com.example.ui.theme.MUSCLE_3D_STRETCHED_EMISSIVE_SCALE
import com.example.ui.theme.ModelBodyBaseColor
import com.example.ui.theme.Muscle3dPrimaryColor
import com.example.ui.theme.Muscle3dSecondaryColor
import com.example.ui.theme.Muscle3dSelectedColor
import com.example.ui.theme.Muscle3dStretchedColor
import com.example.ui.theme.Muscle3dVolumeBand1Color
import com.example.ui.theme.Muscle3dVolumeBand2Color
import com.example.ui.theme.Muscle3dVolumeBand3Color
import com.example.ui.theme.Muscle3dVolumeBand4Color
import com.example.ui.theme.muscle3dStabiliserColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MusclePaletteShadeTest {

    @Test
    fun palette3dHighKeepsSolidAndMatchesStretched() {
        for (isDark in listOf(false, true)) {
            val palette = computeMuscle3dStylePalette(isDark = isDark, confidence = SubmuscleConfidence.HIGH)
            assertEquals(Muscle3dPrimaryColor.toArgb(), palette.primaryArgb)
            assertEquals(Muscle3dSecondaryColor.toArgb(), palette.secondaryArgb)
            assertEquals(Muscle3dStretchedColor.toArgb(), palette.stretchedArgb)
            assertEquals(MUSCLE_3D_PRIMARY_EMISSIVE_SCALE, MUSCLE_3D_STRETCHED_EMISSIVE_SCALE, 0.0001f)
            assertEquals(MUSCLE_3D_STRETCHED_EMISSIVE_SCALE, palette.stretchedEmissiveScale, 0.0001f)
        }
    }

    @Test
    fun palette3dMediumAndLowBlendTowardNeutral() {
        val neutral = ModelBodyBaseColor.toArgb()
        val medium = computeMuscle3dStylePalette(isDark = true, confidence = SubmuscleConfidence.MEDIUM)
        assertEquals(blendArgb(Muscle3dPrimaryColor.toArgb(), neutral, ESTIMATE_BLEND_MEDIUM), medium.primaryArgb)
        assertEquals(blendArgb(Muscle3dSecondaryColor.toArgb(), neutral, ESTIMATE_BLEND_MEDIUM), medium.secondaryArgb)
        assertEquals(blendArgb(Muscle3dStretchedColor.toArgb(), neutral, ESTIMATE_BLEND_MEDIUM), medium.stretchedArgb)

        val low = computeMuscle3dStylePalette(isDark = false, confidence = SubmuscleConfidence.LOW)
        assertEquals(blendArgb(Muscle3dPrimaryColor.toArgb(), neutral, ESTIMATE_BLEND_LOW), low.primaryArgb)
        assertEquals(blendArgb(Muscle3dSecondaryColor.toArgb(), neutral, ESTIMATE_BLEND_LOW), low.secondaryArgb)
        assertEquals(blendArgb(Muscle3dStretchedColor.toArgb(), neutral, ESTIMATE_BLEND_LOW), low.stretchedArgb)
    }

    @Test
    fun palette3dNeverShadesSelectedOrVolumeBands() {
        for (confidence in SubmuscleConfidence.entries) {
            val palette = computeMuscle3dStylePalette(isDark = false, confidence = confidence)
            assertEquals(Muscle3dSelectedColor.toArgb(), palette.selectedArgb)
            assertEquals(Muscle3dVolumeBand1Color.toArgb(), palette.volumeBand1Argb)
            assertEquals(Muscle3dVolumeBand2Color.toArgb(), palette.volumeBand2Argb)
            assertEquals(Muscle3dVolumeBand3Color.toArgb(), palette.volumeBand3Argb)
            assertEquals(Muscle3dVolumeBand4Color.toArgb(), palette.volumeBand4Argb)
        }
    }

    @Test
    fun palette2dSharesStretchedAndBlendsTowardNeutral() {
        for (scheme in listOf(LightColorScheme, DarkColorScheme)) {
            val high = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH)
            assertEquals(Muscle3dStretchedColor.toArgb(), high.stretchedFill.toArgb())

            val neutralArgb = high.neutralFill.toArgb()
            val medium = computeBodyMapPalette(scheme, SubmuscleConfidence.MEDIUM)
            assertEquals(blendArgb(high.selectedFill.toArgb(), neutralArgb, ESTIMATE_BLEND_MEDIUM), medium.selectedFill.toArgb())
            assertEquals(blendArgb(high.secondaryFill.toArgb(), neutralArgb, ESTIMATE_BLEND_MEDIUM), medium.secondaryFill.toArgb())
            assertEquals(blendArgb(high.stretchedFill.toArgb(), neutralArgb, ESTIMATE_BLEND_MEDIUM), medium.stretchedFill.toArgb())
            assertEquals(high.neutralFill, medium.neutralFill)
            assertEquals(high.outlineStroke, medium.outlineStroke)

            val low = computeBodyMapPalette(scheme, SubmuscleConfidence.LOW)
            assertEquals(blendArgb(high.selectedFill.toArgb(), neutralArgb, ESTIMATE_BLEND_LOW), low.selectedFill.toArgb())
            assertEquals(blendArgb(high.secondaryFill.toArgb(), neutralArgb, ESTIMATE_BLEND_LOW), low.secondaryFill.toArgb())
            assertEquals(blendArgb(high.stretchedFill.toArgb(), neutralArgb, ESTIMATE_BLEND_LOW), low.stretchedFill.toArgb())
        }
    }

    @Test
    fun blendedSecondaryAndStretchedMeet3To1Vs3dBg() {
        val neutral = ModelBodyBaseColor
        val light3d = LightMuscle3dBackground
        val dark3d = DarkMuscle3dBackground

        for (confidence in listOf(SubmuscleConfidence.MEDIUM, SubmuscleConfidence.LOW)) {
            val lightPalette = computeMuscle3dStylePalette(isDark = false, confidence = confidence)
            val darkPalette = computeMuscle3dStylePalette(isDark = true, confidence = confidence)

            val lightSec = Color(lightPalette.secondaryArgb)
            val lightStr = Color(lightPalette.stretchedArgb)
            val darkSec = Color(darkPalette.secondaryArgb)
            val darkStr = Color(darkPalette.stretchedArgb)

            val lightSecVsBg = contrastRatio(lightSec, light3d)
            val darkSecVsBg = contrastRatio(darkSec, dark3d)
            val secVsNeutral = contrastRatio(lightSec, neutral)

            val lightStrVsBg = contrastRatio(lightStr, light3d)
            val darkStrVsBg = contrastRatio(darkStr, dark3d)
            val strVsNeutral = contrastRatio(lightStr, neutral)

            println(
                String.format(
                    Locale.US,
                    "PHASE_27A_CONTRAST %s: sec(#%06X) lightBg=%.2f darkBg=%.2f neutral=%.2f | str(#%06X) lightBg=%.2f darkBg=%.2f neutral=%.2f",
                    confidence.name,
                    lightPalette.secondaryArgb and 0xFFFFFF, lightSecVsBg, darkSecVsBg, secVsNeutral,
                    lightPalette.stretchedArgb and 0xFFFFFF, lightStrVsBg, darkStrVsBg, strVsNeutral
                )
            )

            assertTrue("Light 3D blended secondary contrast < 3.0 ($lightSecVsBg)", lightSecVsBg >= 3.0)
            assertTrue("Dark 3D blended secondary contrast < 3.0 ($darkSecVsBg)", darkSecVsBg >= 3.0)
            assertTrue("Light 3D blended stretched contrast < 3.0 ($lightStrVsBg)", lightStrVsBg >= 3.0)
            assertTrue("Dark 3D blended stretched contrast < 3.0 ($darkStrVsBg)", darkStrVsBg >= 3.0)
        }
    }

    @Test
    fun palette3dStabiliserSharesAndBlends() {
        val neutral = ModelBodyBaseColor.toArgb()
        for (isDark in listOf(false, true)) {
            val base = muscle3dStabiliserColor(isDark).toArgb()
            val high = computeMuscle3dStylePalette(isDark = isDark, confidence = SubmuscleConfidence.HIGH)
            val medium = computeMuscle3dStylePalette(isDark = isDark, confidence = SubmuscleConfidence.MEDIUM)
            val low = computeMuscle3dStylePalette(isDark = isDark, confidence = SubmuscleConfidence.LOW)

            assertEquals(base, high.stabiliserArgb)
            assertEquals(0.24f, high.stabiliserEmissiveScale, 0.0001f)
            assertEquals(MUSCLE_3D_STABILISER_EMISSIVE_SCALE, high.stabiliserEmissiveScale, 0.0001f)
            assertEquals(blendArgb(base, neutral, ESTIMATE_BLEND_MEDIUM), medium.stabiliserArgb)
            assertEquals(blendArgb(base, neutral, ESTIMATE_BLEND_LOW), low.stabiliserArgb)
        }
    }

    @Test
    fun palette2dStabiliserSharesAndBlends() {
        val schemes = listOf(LightColorScheme to LightMuscle3dStabiliserColor, DarkColorScheme to DarkMuscle3dStabiliserColor)
        for ((scheme, expectedBase) in schemes) {
            val high = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH)
            assertEquals(expectedBase.toArgb(), high.stabiliserFill.toArgb())

            val neutralArgb = high.neutralFill.toArgb()
            val medium = computeBodyMapPalette(scheme, SubmuscleConfidence.MEDIUM)
            val low = computeBodyMapPalette(scheme, SubmuscleConfidence.LOW)

            assertEquals(blendArgb(expectedBase.toArgb(), neutralArgb, ESTIMATE_BLEND_MEDIUM), medium.stabiliserFill.toArgb())
            assertEquals(blendArgb(expectedBase.toArgb(), neutralArgb, ESTIMATE_BLEND_LOW), low.stabiliserFill.toArgb())
        }
    }

    @Test
    fun blendedStabiliserMeets3To1Vs3dBg() {
        val light3d = LightMuscle3dBackground
        val dark3d = DarkMuscle3dBackground
        for (confidence in listOf(SubmuscleConfidence.HIGH, SubmuscleConfidence.MEDIUM, SubmuscleConfidence.LOW)) {
            val lightPalette = computeMuscle3dStylePalette(isDark = false, confidence = confidence)
            val darkPalette = computeMuscle3dStylePalette(isDark = true, confidence = confidence)
            val lightRatio = contrastRatio(Color(lightPalette.stabiliserArgb), light3d)
            val darkRatio = contrastRatio(Color(darkPalette.stabiliserArgb), dark3d)
            assertTrue("Light 3D stabiliser contrast < 3.0 ($lightRatio)", lightRatio >= 3.0)
            assertTrue("Dark 3D stabiliser contrast < 3.0 ($darkRatio)", darkRatio >= 3.0)
        }
    }

    @Test
    fun palette2dVioletVsFillsPassesC1() {
        val themes = listOf("LIGHT" to LightColorScheme, "DARK" to DarkColorScheme)
        for ((label, scheme) in themes) {
            for (conf in SubmuscleConfidence.entries) {
                val p = computeBodyMapPalette(scheme, conf)
                val vVsPriHue = hueDistanceDegrees(p.stabiliserFill, p.selectedFill)
                val vVsPriCtr = contrastRatio(p.stabiliserFill, p.selectedFill)
                val vVsSecHue = hueDistanceDegrees(p.stabiliserFill, p.secondaryFill)
                val vVsSecCtr = contrastRatio(p.stabiliserFill, p.secondaryFill)
                val sVsSecHue = hueDistanceDegrees(p.stretchedFill, p.secondaryFill)
                val sVsSecCtr = contrastRatio(p.stretchedFill, p.secondaryFill)
                println(
                    String.format(
                        Locale.US,
                        "C1_%s_%s: stab=#%06X pri=#%06X sec=#%06X str=#%06X | " +
                            "vPri=(%.1fdeg,%.2f:1) vSec=(%.1fdeg,%.2f:1) strSec=(%.1fdeg,%.2f:1)",
                        label, conf.name,
                        p.stabiliserFill.toArgb() and 0xFFFFFF,
                        p.selectedFill.toArgb() and 0xFFFFFF,
                        p.secondaryFill.toArgb() and 0xFFFFFF,
                        p.stretchedFill.toArgb() and 0xFFFFFF,
                        vVsPriHue, vVsPriCtr,
                        vVsSecHue, vVsSecCtr,
                        sVsSecHue, sVsSecCtr
                    )
                )
                assertTrue("$label $conf violet vs selected failed C1", vVsPriHue >= 45f || vVsPriCtr >= 1.5)
                assertTrue("$label $conf violet vs secondary failed C1", vVsSecHue >= 45f || vVsSecCtr >= 1.5)
            }
        }
    }
}
