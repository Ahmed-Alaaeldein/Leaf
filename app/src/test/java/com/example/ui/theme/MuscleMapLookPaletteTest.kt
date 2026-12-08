package com.example.ui.theme

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.muscle3d.domain.SubmuscleConfidence
import com.example.progress.domain.VolumeBand
import com.example.progress.ui.volumeBandColor
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.MuscleMapLook
import com.example.settings.data.ThemeMode
import com.example.workouts.ui.bodymap.computeBodyMapPalette
import com.example.workouts.ui.bodymap.computeMuscle3dStylePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleMapLookPaletteTest {

    @Test
    fun original3dMatchesClassicConstants() {
        val isStudio = MuscleMapLook.ORIGINAL.isStudio
        assertFalse(isStudio)

        val light = computeMuscle3dStylePalette(isDark = false, isEditorial = isStudio)
        assertFalse(light.isEditorial)
        assertNull(light.neutralArgb)
        assertEquals(LightMuscle3dBackground.toArgb(), light.backgroundArgb)
        assertEquals(Muscle3dPrimaryColor.toArgb(), light.primaryArgb)
        assertEquals(Muscle3dSecondaryColor.toArgb(), light.secondaryArgb)
        assertEquals(Muscle3dSelectedColor.toArgb(), light.selectedArgb)
        assertEquals(Muscle3dStretchedColor.toArgb(), light.stretchedArgb)
        assertEquals(Muscle3dVolumeBand1Color.toArgb(), light.volumeBand1Argb)
        assertEquals(Muscle3dVolumeBand4Color.toArgb(), light.volumeBand4Argb)

        val dark = computeMuscle3dStylePalette(isDark = true, isEditorial = isStudio)
        assertFalse(dark.isEditorial)
        assertNull(dark.neutralArgb)
        assertEquals(DarkMuscle3dBackground.toArgb(), dark.backgroundArgb)
        assertEquals(Muscle3dPrimaryColor.toArgb(), dark.primaryArgb)
    }

    @Test
    fun studio3dMatchesEditorialConstants() {
        val isStudio = MuscleMapLook.STUDIO.isStudio
        assertTrue(isStudio)

        for (isDark in listOf(false, true)) {
            val pal = computeMuscle3dStylePalette(isDark = isDark, isEditorial = isStudio)
            val expected = buildEditorialMuscle3dStylePalette(isDark = isDark)
            assertTrue(pal.isEditorial)
            assertEquals(expected, pal)
        }
    }

    @Test
    fun original2dMatchesClassicConstants() {
        val isStudio = MuscleMapLook.ORIGINAL.isStudio
        for (scheme in listOf(LightColorScheme, DarkColorScheme, EditorialLightColorScheme, EditorialDarkColorScheme)) {
            for (conf in SubmuscleConfidence.entries) {
                val actual = computeBodyMapPalette(scheme, confidence = conf, isEditorial = isStudio)
                val expected = computeBodyMapPalette(scheme, confidence = conf, isEditorial = false)
                assertEquals(expected, actual)
                if (conf == SubmuscleConfidence.HIGH) {
                    assertEquals(lerp(scheme.surface, scheme.onSurfaceVariant, 0.26f), actual.neutralFill)
                    assertEquals(Muscle3dStretchedColor, actual.stretchedFill)
                }
            }
        }
    }

    @Test
    fun originalBandsMatchClassicConstants() {
        val isStudio = MuscleMapLook.ORIGINAL.isStudio
        val expected = listOf(
            VolumeBand.BAND_1 to Muscle3dVolumeBand1Color,
            VolumeBand.BAND_2 to Muscle3dVolumeBand2Color,
            VolumeBand.BAND_3 to Muscle3dVolumeBand3Color,
            VolumeBand.BAND_4 to Muscle3dVolumeBand4Color
        )
        for (isDark in listOf(false, true)) {
            assertNull(volumeBandColor(VolumeBand.NONE, isEditorial = isStudio, isDark = isDark))
            for ((band, expectedColor) in expected) {
                assertEquals(expectedColor, volumeBandColor(band, isEditorial = isStudio, isDark = isDark))
            }
        }
    }

    @Test
    fun allFourThemeLookPairsWorkFor3d2dBands() {
        val pairs = listOf(
            AppVisualTheme.CLASSIC to MuscleMapLook.ORIGINAL,
            AppVisualTheme.CLASSIC to MuscleMapLook.STUDIO,
            AppVisualTheme.EDITORIAL to MuscleMapLook.ORIGINAL,
            AppVisualTheme.EDITORIAL to MuscleMapLook.STUDIO
        )
        for ((theme, look) in pairs) {
            val resolvedTheme = resolveThemePalette(ThemeMode.LIGHT, theme)
            val expectThemeEditorial = theme == AppVisualTheme.EDITORIAL
            val expectLookStudio = look == MuscleMapLook.STUDIO

            assertEquals(
                if (expectThemeEditorial) EditorialLightColorScheme else LightColorScheme,
                resolvedTheme.colorScheme
            )

            val pal3d = computeMuscle3dStylePalette(resolvedTheme.colorScheme, isEditorial = look.isStudio)
            assertEquals(expectLookStudio, pal3d.isEditorial)

            val pal2d = computeBodyMapPalette(resolvedTheme.colorScheme, isEditorial = look.isStudio)
            if (expectLookStudio) {
                assertEquals(Editorial3dPaletteConstants.LIGHT_NEUTRAL_CLAY_ARGB, pal2d.neutralFill.toArgb())
            } else {
                assertEquals(
                    lerp(resolvedTheme.colorScheme.surface, resolvedTheme.colorScheme.onSurfaceVariant, 0.26f),
                    pal2d.neutralFill
                )
                assertEquals(Muscle3dStretchedColor, pal2d.stretchedFill)
            }

            val band1 = volumeBandColor(VolumeBand.BAND_1, isEditorial = look.isStudio, isDark = false)
            if (expectLookStudio) {
                assertEquals(Editorial3dPaletteConstants.volumeBandArgb(1, isDark = false), band1?.toArgb())
            } else {
                assertEquals(Muscle3dVolumeBand1Color, band1)
            }
        }
    }
}
