package com.example.ui.glass

import android.os.PowerManager
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTierResolverTest {

    private val sdkBoundaries = listOf(26, 30, 31, 32, 33, 36)
    private val thermalRange = 0..6

    @Test
    fun switchOffAlwaysReturnsOffAcrossAllInputs() {
        for (sdk in sdkBoundaries) {
            for (powerSave in listOf(false, true)) {
                for (reduce in listOf(false, true)) {
                    for (thermal in thermalRange) {
                        assertEquals(
                            GlassTier.OFF,
                            resolveGlassTier(
                                switchEnabled = false,
                                sdkInt = sdk,
                                isPowerSave = powerSave,
                                thermalStatus = thermal,
                                reduceOnPowerSave = reduce
                            )
                        )
                    }
                }
            }
        }
    }

    @Test
    fun switchOnNominalEnvironmentMapsSdkBoundaries30To33() {
        for (reduce in listOf(false, true)) {
            for (thermal in 0 until PowerManager.THERMAL_STATUS_SEVERE) {
                assertEquals(GlassTier.STATIC, resolveGlassTier(true, 30, false, thermal, reduce))
                assertEquals(GlassTier.BLUR, resolveGlassTier(true, 31, false, thermal, reduce))
                assertEquals(GlassTier.BLUR, resolveGlassTier(true, 32, false, thermal, reduce))
                assertEquals(GlassTier.REFRACT, resolveGlassTier(true, 33, false, thermal, reduce))
            }
        }
    }

    @Test
    fun powerSaveDropsToStaticOnlyWhenReduceOnPowerSaveIsTrue() {
        for (sdk in sdkBoundaries) {
            assertEquals(
                GlassTier.STATIC,
                resolveGlassTier(true, sdk, isPowerSave = true, thermalStatus = 0, reduceOnPowerSave = true)
            )
        }
        assertEquals(GlassTier.STATIC, resolveGlassTier(true, 30, true, 0, reduceOnPowerSave = false))
        assertEquals(GlassTier.BLUR, resolveGlassTier(true, 31, true, 0, reduceOnPowerSave = false))
        assertEquals(GlassTier.BLUR, resolveGlassTier(true, 32, true, 0, reduceOnPowerSave = false))
        assertEquals(GlassTier.REFRACT, resolveGlassTier(true, 33, true, 0, reduceOnPowerSave = false))
    }

    @Test
    fun severeOrHigherThermalAlwaysForcesStaticEvenWhenReduceOnPowerSaveIsFalse() {
        assertEquals(
            GlassTier.STATIC,
            resolveGlassTier(
                switchEnabled = true,
                sdkInt = 33,
                isPowerSave = false,
                thermalStatus = PowerManager.THERMAL_STATUS_SEVERE,
                reduceOnPowerSave = false
            )
        )
        for (sdk in sdkBoundaries) {
            for (thermal in PowerManager.THERMAL_STATUS_SEVERE..PowerManager.THERMAL_STATUS_SHUTDOWN) {
                for (powerSave in listOf(false, true)) {
                    for (reduce in listOf(false, true)) {
                        assertEquals(
                            GlassTier.STATIC,
                            resolveGlassTier(true, sdk, powerSave, thermal, reduce)
                        )
                    }
                }
            }
        }
    }
}
