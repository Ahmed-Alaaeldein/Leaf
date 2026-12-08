package com.example.workouts.ui.bodymap

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.muscle3d.domain.blendArgb
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.Editorial3dPaletteConstants
import com.example.ui.theme.EditorialDarkColorScheme
import com.example.ui.theme.EditorialLightColorScheme
import com.example.ui.theme.LightColorScheme
import com.example.ui.theme.buildEditorialMuscle3dStylePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialBodyMapPaletteTest {

    private fun hex(color: Color): String = String.format("#%06X", color.toArgb() and 0xFFFFFF)

    @Test
    fun classicLightAndDarkParityUnchanged() {
        for (scheme in listOf(LightColorScheme, DarkColorScheme)) {
            for (conf in SubmuscleConfidence.entries) {
                val defaultPalette = computeBodyMapPalette(scheme, conf)
                val explicitClassic = computeBodyMapPalette(scheme, conf, isEditorial = false)
                assertEquals(defaultPalette, explicitClassic)
            }
        }
    }

    @Test
    fun editorialFillsMatchCentral3dTokens() {
        val cases = listOf(
            false to EditorialLightColorScheme,
            true to EditorialDarkColorScheme
        )
        for ((isDark, scheme) in cases) {
            val palette = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH, isEditorial = true)
            val style3d = buildEditorialMuscle3dStylePalette(isDark = isDark, confidence = SubmuscleConfidence.HIGH)
            val clay = Color(Editorial3dPaletteConstants.neutralClayArgb(isDark))
            val expectedNonMuscle = lerp(clay, scheme.surfaceContainerLowest, 0.45f)
            val expectedOutline = lerp(scheme.surfaceContainerLowest, scheme.onSurfaceVariant, 0.85f)
            val expectedStretchSec = Color(Editorial3dPaletteConstants.stretchSecondaryArgb(isDark))

            assertEquals(style3d.primaryArgb, palette.selectedFill.toArgb())
            assertEquals(style3d.secondaryArgb, palette.secondaryFill.toArgb())
            assertEquals(style3d.stretchedArgb, palette.stretchedFill.toArgb())
            assertEquals(style3d.stabiliserArgb, palette.stabiliserFill.toArgb())
            assertEquals(clay, palette.neutralFill)
            assertEquals(expectedStretchSec, palette.stretchSecondaryFill)
            assertEquals(expectedNonMuscle, palette.nonMuscleFill)
            assertEquals(expectedOutline, palette.outlineStroke)
            assertEquals(scheme.onSurface, palette.selectedOutline)
        }
    }

    @Test
    fun editorialNeutralAndOutlineContrast() {
        val cases = listOf(
            "LIGHT" to EditorialLightColorScheme,
            "DARK" to EditorialDarkColorScheme
        )
        for ((label, scheme) in cases) {
            val palette = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH, isEditorial = true)
            val card = scheme.surfaceContainerLowest
            val neutralVsCard = contrastRatio(palette.neutralFill, card)
            val nonMuscleVsCard = contrastRatio(palette.nonMuscleFill, card)
            val outlineVsCard = contrastRatio(palette.outlineStroke, card)
            val outlineVsNeutral = contrastRatio(palette.outlineStroke, palette.neutralFill)

            println(
                (
                    "[EDITORIAL_2D_$label] card=${hex(card)} clay=${hex(palette.neutralFill)} " +
                        "(neutralVsCard=%.2f) nonMuscle=${hex(palette.nonMuscleFill)} (nonMuscleVsCard=%.2f) " +
                        "outline=${hex(palette.outlineStroke)} (outlineVsCard=%.2f, outlineVsNeutral=%.2f)"
                    ).format(
                        neutralVsCard,
                        nonMuscleVsCard,
                        outlineVsCard,
                        outlineVsNeutral
                    )
            )

            assertTrue(
                "$label neutralFill vs card %.2f must be >= 2.00".format(neutralVsCard),
                neutralVsCard >= 2.00
            )
            assertTrue(
                "$label outlineStroke vs neutralFill %.2f must be >= 1.50".format(outlineVsNeutral),
                outlineVsNeutral >= 1.50
            )
        }
    }

    @Test
    fun editorialStretchHueAndConfidenceBlend() {
        val cases = listOf(
            Triple("LIGHT", false, EditorialLightColorScheme),
            Triple("DARK", true, EditorialDarkColorScheme)
        )
        for ((label, isDark, scheme) in cases) {
            val high = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH, isEditorial = true)
            val medium = computeBodyMapPalette(scheme, SubmuscleConfidence.MEDIUM, isEditorial = true)
            val low = computeBodyMapPalette(scheme, SubmuscleConfidence.LOW, isEditorial = true)
            val clayArgb = Editorial3dPaletteConstants.neutralClayArgb(isDark)

            val hueDiff = hueDistanceDegrees(high.stretchSecondaryFill, high.stretchedFill)
            val lumContrast = contrastRatio(high.stretchSecondaryFill, high.stretchedFill)
            println(
                "[EDITORIAL_STRETCH_$label] stretched=${hex(high.stretchedFill)} " +
                    "stretchSec=${hex(high.stretchSecondaryFill)} hueDiff=%.1f lumContrast=%.2f".format(
                        hueDiff,
                        lumContrast
                    )
            )
            assertTrue(
                "$label stretchSecondaryFill hueDiff %.1f must be >= 45 deg".format(hueDiff),
                hueDiff >= 45f
            )

            val pairs = listOf(
                SubmuscleConfidence.MEDIUM to Pair(medium, Editorial3dPaletteConstants.EDITORIAL_ESTIMATE_BLEND_MEDIUM),
                SubmuscleConfidence.LOW to Pair(low, Editorial3dPaletteConstants.EDITORIAL_ESTIMATE_BLEND_LOW)
            )
            for ((_, pair) in pairs) {
                val (p, frac) = pair
                assertEquals(blendArgb(high.selectedFill.toArgb(), clayArgb, frac), p.selectedFill.toArgb())
                assertEquals(blendArgb(high.secondaryFill.toArgb(), clayArgb, frac), p.secondaryFill.toArgb())
                assertEquals(blendArgb(high.stretchedFill.toArgb(), clayArgb, frac), p.stretchedFill.toArgb())
                assertEquals(blendArgb(high.stabiliserFill.toArgb(), clayArgb, frac), p.stabiliserFill.toArgb())
                assertEquals(blendArgb(high.stretchSecondaryFill.toArgb(), clayArgb, frac), p.stretchSecondaryFill.toArgb())
            }
        }
    }

    @Test
    fun editorialSelectionHaloContrastReport() {
        val cases = listOf(
            Triple("LIGHT", false, EditorialLightColorScheme),
            Triple("DARK", true, EditorialDarkColorScheme)
        )
        for ((label, isDark, scheme) in cases) {
            val palette = computeBodyMapPalette(scheme, SubmuscleConfidence.HIGH, isEditorial = true)
            val halo = bodyMapSelectedOutlineEdgeColor(isDark)
            val card = scheme.surfaceContainerLowest
            val vsClay = contrastRatio(halo, palette.neutralFill)
            val vsCard = contrastRatio(halo, card)
            println(
                "[EDITORIAL_HALO_$label] halo=${hex(halo)} clay=${hex(palette.neutralFill)} " +
                    "(haloVsClay=%.2f) card=${hex(card)} (haloVsCard=%.2f)".format(vsClay, vsCard)
            )
            assertTrue(vsClay >= 1.50)
        }
    }
}
