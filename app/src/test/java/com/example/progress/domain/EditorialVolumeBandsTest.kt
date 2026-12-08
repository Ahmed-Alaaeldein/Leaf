package com.example.progress.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.Editorial3dPaletteConstants
import com.example.ui.theme.EditorialVisionDeficiency
import com.example.ui.theme.Muscle3dVolumeBand1Color
import com.example.ui.theme.Muscle3dVolumeBand2Color
import com.example.ui.theme.Muscle3dVolumeBand3Color
import com.example.ui.theme.Muscle3dVolumeBand4Color
import com.example.ui.theme.buildEditorialMuscle3dStylePalette
import com.example.ui.theme.simulateVienot1999Argb
import com.example.ui.theme.wcagContrastRatioArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialVolumeBandsTest {

    private fun hex(argb: Int): String = String.format("#%06X", argb and 0xFFFFFF)

    @Test
    fun classicVolumeBandsUnchanged() {
        assertNull(com.example.progress.ui.volumeBandColor(VolumeBand.NONE))
        assertNull(com.example.progress.ui.volumeBandColor(VolumeBand.NONE, isEditorial = false, isDark = true))
        val expected = listOf(
            VolumeBand.BAND_1 to Muscle3dVolumeBand1Color,
            VolumeBand.BAND_2 to Muscle3dVolumeBand2Color,
            VolumeBand.BAND_3 to Muscle3dVolumeBand3Color,
            VolumeBand.BAND_4 to Muscle3dVolumeBand4Color
        )
        for ((band, color) in expected) {
            assertEquals(color, com.example.progress.ui.volumeBandColor(band))
            assertEquals(color, com.example.progress.ui.volumeBandColor(band, isEditorial = false, isDark = false))
            assertEquals(color, com.example.progress.ui.volumeBandColor(band, isEditorial = false, isDark = true))
        }
    }

    @Test
    fun editorialVolumeBandsMatchConstants() {
        for (isDark in listOf(false, true)) {
            assertNull(com.example.progress.ui.volumeBandColor(VolumeBand.NONE, isEditorial = true, isDark = isDark))
            val style3d = buildEditorialMuscle3dStylePalette(isDark = isDark)
            val bands = listOf(
                Triple(VolumeBand.BAND_1, 1, style3d.volumeBand1Argb),
                Triple(VolumeBand.BAND_2, 2, style3d.volumeBand2Argb),
                Triple(VolumeBand.BAND_3, 3, style3d.volumeBand3Argb),
                Triple(VolumeBand.BAND_4, 4, style3d.volumeBand4Argb)
            )
            for ((band, idx, expected3dArgb) in bands) {
                val resolved = com.example.progress.ui.volumeBandColor(band, isEditorial = true, isDark = isDark)
                val constantArgb = Editorial3dPaletteConstants.volumeBandArgb(idx, isDark)
                assertEquals(Color(constantArgb!!), resolved)
                assertEquals(expected3dArgb, resolved!!.toArgb())
            }
        }
    }

    @Test
    fun editorialAdjacentBandsMinContrast15() {
        val visions = listOf(
            EditorialVisionDeficiency.NORMAL,
            EditorialVisionDeficiency.PROTANOPIA,
            EditorialVisionDeficiency.DEUTERANOPIA
        )
        for (isDark in listOf(false, true)) {
            val label = if (isDark) "DARK" else "LIGHT"
            val bands = listOf(
                VolumeBand.BAND_1,
                VolumeBand.BAND_2,
                VolumeBand.BAND_3,
                VolumeBand.BAND_4
            ).map { it.name to com.example.progress.ui.volumeBandColor(it, isEditorial = true, isDark = isDark)!!.toArgb() }
            for (i in 0 until bands.size - 1) {
                val (nameA, argbA) = bands[i]
                val (nameB, argbB) = bands[i + 1]
                val ratios = visions.associate { v ->
                    v.name to wcagContrastRatioArgb(
                        simulateVienot1999Argb(argbA, v),
                        simulateVienot1999Argb(argbB, v)
                    )
                }
                println(
                    "[EDITORIAL_VOLUME_$label] $nameA(${hex(argbA)})_vs_$nameB(${hex(argbB)}): " +
                        "normal=%.2f prot=%.2f deut=%.2f".format(
                            ratios["NORMAL"],
                            ratios["PROTANOPIA"],
                            ratios["DEUTERANOPIA"]
                        )
                )
                for ((visionName, ratio) in ratios) {
                    assertTrue(
                        "$label $nameA vs $nameB ($visionName) ratio %.2f must be >= 1.50".format(ratio),
                        ratio >= 1.50
                    )
                }
            }
        }
    }
}
