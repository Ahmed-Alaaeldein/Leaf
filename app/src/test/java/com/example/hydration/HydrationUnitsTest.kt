package com.example.hydration

import com.example.hydration.domain.HydrationProgress
import com.example.hydration.domain.HydrationUnits
import com.example.settings.data.HydrationVolumeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class HydrationUnitsTest {

    @Test
    fun `250 ml converts to 8_45 US fl oz`() {
        val flOz = HydrationUnits.mlToFlOz(250)
        val rounded2Decimals = (flOz * 100.0).roundToInt() / 100.0
        assertEquals(8.45, rounded2Decimals, 0.0001)
        assertEquals(8.4535, flOz, 0.001)
    }

    @Test
    fun `8 US fl oz converts to 236_6 ml and rounds to 237 ml for storage`() {
        val ml = HydrationUnits.flOzToMl(8.0)
        val rounded1Decimal = (ml * 10.0).roundToInt() / 10.0
        assertEquals(236.6, rounded1Decimal, 0.0001)
        assertEquals(236.588, ml, 0.001)
        assertEquals(237, HydrationUnits.flOzToRoundedMl(8.0))
    }

    @Test
    fun `presets for ML unit are 250, 500, and 750 ml`() {
        val presets = HydrationUnits.presetsForUnit(HydrationVolumeUnit.ML)
        assertEquals(3, presets.size)
        assertEquals(listOf(250, 500, 750), presets.map { it.displayAmount })
        assertEquals(listOf(250, 500, 750), presets.map { it.amountMl })
        assertEquals(listOf(250, 500, 750), HydrationUnits.presetAmountsMl(HydrationVolumeUnit.ML))
        assertTrue(presets.all { it.unit == HydrationVolumeUnit.ML })
    }

    @Test
    fun `presets for FL_OZ unit are 8, 16, and 24 fl oz stored as rounded ml`() {
        val presets = HydrationUnits.presetsForUnit(HydrationVolumeUnit.FL_OZ)
        assertEquals(3, presets.size)
        assertEquals(listOf(8, 16, 24), presets.map { it.displayAmount })
        assertEquals(listOf(237, 473, 710), presets.map { it.amountMl })
        assertEquals(listOf(237, 473, 710), HydrationUnits.presetAmountsMl(HydrationVolumeUnit.FL_OZ))
        assertTrue(presets.all { it.unit == HydrationVolumeUnit.FL_OZ })
    }

    @Test
    fun `HydrationProgress clamps percent to 0_100 and tracks remaining and exceeded`() {
        val empty = HydrationProgress.compute(targetMl = 2500, loggedMl = 0)
        assertEquals(2500, empty.remainingMl)
        assertEquals(0, empty.percent)
        assertFalse(empty.exceeded)

        val partial = HydrationProgress.compute(targetMl = 2500, loggedMl = 1250)
        assertEquals(1250, partial.remainingMl)
        assertEquals(50, partial.percent)
        assertFalse(partial.exceeded)

        val metExact = HydrationProgress.compute(targetMl = 2500, loggedMl = 2500)
        assertEquals(0, metExact.remainingMl)
        assertEquals(100, metExact.percent)
        assertFalse(metExact.exceeded)

        val exceeded = HydrationProgress.compute(targetMl = 2500, loggedMl = 3200)
        assertEquals(0, exceeded.remainingMl)
        assertEquals(100, exceeded.percent)
        assertTrue(exceeded.exceeded)
    }
}
