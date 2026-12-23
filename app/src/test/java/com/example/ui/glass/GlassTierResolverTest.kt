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
                assertEquals(GlassTier.BLUR, resolveGlassTier(true, 33, false, thermal, reduce))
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
        assertEquals(GlassTier.BLUR, resolveGlassTier(true, 33, true, 0, reduceOnPowerSave = false))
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

    @Test
    fun glassTierForRouteDowngradesBlurAndRefractOnSurfaceViewRoutes() {
        val listed = listOf(
            "workouts",
            "workouts_pick/{epochDay}",
            "workouts_pick/20500",
            "workouts_pick_routine/{routineId}",
            "workouts_pick_routine/7",
            "progress",
            "progress?window=7",
            "exercise/{key}",
            "exercise/barbell_squat"
        )
        for (route in listed) {
            assertEquals("BLUR -> STATIC on $route", GlassTier.STATIC, glassTierForRoute(GlassTier.BLUR, route))
            assertEquals("REFRACT -> STATIC on $route", GlassTier.STATIC, glassTierForRoute(GlassTier.REFRACT, route))
            assertEquals("STATIC unchanged on $route", GlassTier.STATIC, glassTierForRoute(GlassTier.STATIC, route))
            assertEquals("OFF unchanged on $route", GlassTier.OFF, glassTierForRoute(GlassTier.OFF, route))
        }
    }

    @Test
    fun glassTierForRouteLeavesNullAndNonListedRoutesUnchanged() {
        val nonListed = listOf(
            null,
            "diary",
            "foods",
            "foods?meal={meal}&epochDay={epochDay}",
            "workout/20500",
            "workout/{epochDay}",
            "routines",
            "settings",
            "profile",
            "day_report/20500"
        )
        for (route in nonListed) {
            for (tier in GlassTier.entries) {
                assertEquals("$tier unchanged on $route", tier, glassTierForRoute(tier, route))
            }
        }
    }

    @Test
    fun glassTierForRouteHandlesTemplateEntriesInCustomSet() {
        val custom = setOf("custom_view/{id}", "media_tab?mode={mode}")
        assertEquals(GlassTier.STATIC, glassTierForRoute(GlassTier.BLUR, "custom_view/42", custom))
        assertEquals(GlassTier.STATIC, glassTierForRoute(GlassTier.REFRACT, "media_tab?mode=video", custom))
        assertEquals(GlassTier.BLUR, glassTierForRoute(GlassTier.BLUR, "custom_view_other/42", custom))
    }

    @Test
    fun emptySetKeepsBlurOn3dRoutes() {
        for (route in listOf("workouts", "progress", "exercise/abc")) {
            assertEquals(GlassTier.BLUR, glassTierForRoute(GlassTier.BLUR, route, emptySet()))
            assertEquals(GlassTier.STATIC, glassTierForRoute(GlassTier.BLUR, route, SURFACE_VIEW_ROUTES))
        }
    }

    @Test
    fun autoNeverReturnsRefractOnAnyApi() {
        for (sdk in listOf(26, 29, 30, 31, 32, 33, 34, 35, 36)) {
            for (switchOn in listOf(false, true)) {
                for (powerSave in listOf(false, true)) {
                    for (reduce in listOf(false, true)) {
                        for (thermal in thermalRange) {
                            val tier = resolveGlassTier(switchOn, sdk, powerSave, thermal, reduce)
                            assertEquals(false, tier == GlassTier.REFRACT)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun emptySetKeepsRefractOn3dRoutes() {
        for (route in listOf("workouts", "progress", "exercise/abc")) {
            assertEquals(GlassTier.REFRACT, glassTierForRoute(GlassTier.REFRACT, route, emptySet()))
            assertEquals(GlassTier.STATIC, glassTierForRoute(GlassTier.REFRACT, route, SURFACE_VIEW_ROUTES))
        }
    }

    @Test
    fun exerciseAnimationTestDowngradesBlurAndRefractToStatic() {
        assertEquals(
            GlassTier.STATIC,
            glassTierForRoute(GlassTier.BLUR, "exercise_animation_test", SURFACE_VIEW_ROUTES)
        )
        assertEquals(
            GlassTier.STATIC,
            glassTierForRoute(GlassTier.REFRACT, "exercise_animation_test", SURFACE_VIEW_ROUTES)
        )
        assertEquals(
            GlassTier.BLUR,
            glassTierForRoute(GlassTier.BLUR, "exercise_animation_test", emptySet())
        )
        assertEquals(
            GlassTier.REFRACT,
            glassTierForRoute(GlassTier.REFRACT, "exercise_animation_test", emptySet())
        )
    }
}
