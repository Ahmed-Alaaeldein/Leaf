package com.example.settings.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AppSettingsPersistenceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun foodSourceFilter_defaults_to_ALL() {
        val settings = DefaultAppSettings(context)
        assertEquals("ALL", settings.foodSourceFilter.value)
    }

    @Test
    fun foodSourceFilter_persists_across_instances() {
        val settings1 = DefaultAppSettings(context)
        settings1.setFoodSourceFilter("USDA_SR_LEGACY")
        assertEquals("USDA_SR_LEGACY", settings1.foodSourceFilter.value)

        val settings2 = DefaultAppSettings(context)
        assertEquals("USDA_SR_LEGACY", settings2.foodSourceFilter.value)

        settings2.setFoodSourceFilter("CUSTOM")
        assertEquals("CUSTOM", settings2.foodSourceFilter.value)

        val settings3 = DefaultAppSettings(context)
        assertEquals("CUSTOM", settings3.foodSourceFilter.value)
    }

    @Test
    fun onlineBarcodeLookupEnabled_defaults_to_true_and_persists_across_instances() {
        val settings1 = DefaultAppSettings(context)
        assertEquals(true, settings1.onlineBarcodeLookupEnabled.value)

        settings1.setOnlineBarcodeLookupEnabled(false)
        assertEquals(false, settings1.onlineBarcodeLookupEnabled.value)

        val settings2 = DefaultAppSettings(context)
        assertEquals(false, settings2.onlineBarcodeLookupEnabled.value)

        settings2.setOnlineBarcodeLookupEnabled(true)
        val settings3 = DefaultAppSettings(context)
        assertEquals(true, settings3.onlineBarcodeLookupEnabled.value)
    }

    @Test
    fun hydrationSettings_defaults_persist_and_clamp() {
        val initial = DefaultAppSettings(context)
        assertEquals(false, initial.hydrationEnabled.value)
        assertEquals(HydrationTargetMode.AUTO, initial.hydrationTargetMode.value)
        assertEquals(2500, initial.hydrationCustomTargetMl.value)
        assertEquals(500, initial.hydrationTrainingExtraMl.value)
        assertEquals(HydrationVolumeUnit.ML, initial.hydrationVolumeUnit.value)

        initial.setHydrationEnabled(true)
        initial.setHydrationTargetMode(HydrationTargetMode.CUSTOM)
        initial.setHydrationCustomTargetMl(3100)
        initial.setHydrationTrainingExtraMl(750)
        initial.setHydrationVolumeUnit(HydrationVolumeUnit.FL_OZ)

        val reloaded = DefaultAppSettings(context)
        assertEquals(true, reloaded.hydrationEnabled.value)
        assertEquals(HydrationTargetMode.CUSTOM, reloaded.hydrationTargetMode.value)
        assertEquals(3100, reloaded.hydrationCustomTargetMl.value)
        assertEquals(750, reloaded.hydrationTrainingExtraMl.value)
        assertEquals(HydrationVolumeUnit.FL_OZ, reloaded.hydrationVolumeUnit.value)

        // Setter clamping bounds: custom target 500..10000, training extra 0..3000
        reloaded.setHydrationCustomTargetMl(100)
        assertEquals(500, reloaded.hydrationCustomTargetMl.value)
        reloaded.setHydrationCustomTargetMl(25_000)
        assertEquals(10_000, reloaded.hydrationCustomTargetMl.value)

        reloaded.setHydrationTrainingExtraMl(-250)
        assertEquals(0, reloaded.hydrationTrainingExtraMl.value)
        reloaded.setHydrationTrainingExtraMl(5_000)
        assertEquals(3_000, reloaded.hydrationTrainingExtraMl.value)

        // Pre-seeded invalid enums and out-of-range ints load safely
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit()
            .putString("hydration_target_mode", "UNKNOWN_MODE")
            .putString("hydration_volume_unit", "GALLONS")
            .putInt("hydration_custom_target_ml", 99_999)
            .putInt("hydration_training_extra_ml", -100)
            .commit()

        val recovered = DefaultAppSettings(context)
        assertEquals(HydrationTargetMode.AUTO, recovered.hydrationTargetMode.value)
        assertEquals(HydrationVolumeUnit.ML, recovered.hydrationVolumeUnit.value)
        assertEquals(10_000, recovered.hydrationCustomTargetMl.value)
        assertEquals(0, recovered.hydrationTrainingExtraMl.value)
    }
}

