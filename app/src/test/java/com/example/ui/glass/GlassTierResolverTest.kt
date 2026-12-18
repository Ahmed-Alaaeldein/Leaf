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

    @Test
    fun applyForcedTierReturnsOffWhenSwitchDisabledEvenWithOverrideOrThermal() {
        for (sdk in listOf(30, 31, 32, 33)) {
            for (forced in listOf(null, GlassTier.STATIC, GlassTier.BLUR, GlassTier.REFRACT)) {
                for (thermalSevere in listOf(false, true)) {
                    assertEquals(
                        GlassTier.OFF,
                        applyForcedTier(
                            resolved = GlassTier.REFRACT,
                            forced = forced,
                            switchEnabled = false,
                            sdkInt = sdk,
                            thermalSevere = thermalSevere
                        )
                    )
                }
            }
        }
    }

    @Test
    fun applyForcedTierThermalSevereAlwaysWinsOverForcedOverride() {
        for (sdk in listOf(30, 31, 32, 33)) {
            for (forced in listOf(null, GlassTier.STATIC, GlassTier.BLUR, GlassTier.REFRACT)) {
                assertEquals(
                    GlassTier.STATIC,
                    applyForcedTier(
                        resolved = GlassTier.REFRACT,
                        forced = forced,
                        switchEnabled = true,
                        sdkInt = sdk,
                        thermalSevere = true
                    )
                )
            }
        }
    }

    @Test
    fun applyForcedTierPassesThroughResolvedWhenNullAndClampsToSdk() {
        assertEquals(null, GlassForceTier.NONE.toGlassTierOrNull())
        assertEquals(GlassTier.STATIC, GlassForceTier.STATIC.toGlassTierOrNull())
        assertEquals(GlassTier.BLUR, GlassForceTier.BLUR.toGlassTierOrNull())
        assertEquals(GlassTier.REFRACT, GlassForceTier.REFRACT.toGlassTierOrNull())

        for (resolved in listOf(GlassTier.STATIC, GlassTier.BLUR, GlassTier.REFRACT)) {
            assertEquals(resolved, applyForcedTier(resolved, null, switchEnabled = true, sdkInt = 33))
        }

        // SDK 30 clamps everything to STATIC
        assertEquals(GlassTier.STATIC, applyForcedTier(GlassTier.STATIC, GlassTier.STATIC, true, 30))
        assertEquals(GlassTier.STATIC, applyForcedTier(GlassTier.STATIC, GlassTier.BLUR, true, 30))
        assertEquals(GlassTier.STATIC, applyForcedTier(GlassTier.STATIC, GlassTier.REFRACT, true, 30))

        // SDK 31 and 32 cap REFRACT at BLUR
        for (sdk in listOf(31, 32)) {
            assertEquals(GlassTier.STATIC, applyForcedTier(GlassTier.BLUR, GlassTier.STATIC, true, sdk))
            assertEquals(GlassTier.BLUR, applyForcedTier(GlassTier.STATIC, GlassTier.BLUR, true, sdk))
            assertEquals(GlassTier.BLUR, applyForcedTier(GlassTier.BLUR, GlassTier.REFRACT, true, sdk))
        }

        // SDK 33 allows STATIC, BLUR, and REFRACT
        assertEquals(GlassTier.STATIC, applyForcedTier(GlassTier.REFRACT, GlassTier.STATIC, true, 33))
        assertEquals(GlassTier.BLUR, applyForcedTier(GlassTier.REFRACT, GlassTier.BLUR, true, 33))
        assertEquals(GlassTier.REFRACT, applyForcedTier(GlassTier.STATIC, GlassTier.REFRACT, true, 33))
    }
}
