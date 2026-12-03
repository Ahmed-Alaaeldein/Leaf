package com.example.settings.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class VitalsUnitSettingsTest {

    private class InMemoryPrefs : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var cleared = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { cleared = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (cleared) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    @Test
    fun defaultsAreCelsiusAndMgDl() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        assertEquals(VitalsTempUnit.CELSIUS, settings.vitalsTempUnit.value)
        assertEquals(VitalsGlucoseUnit.MG_DL, settings.vitalsGlucoseUnit.value)
    }

    @Test
    fun unitPreferencesPersistAndReload() {
        val prefs = InMemoryPrefs()
        val settings1 = DefaultAppSettings(prefs)
        settings1.setVitalsTempUnit(VitalsTempUnit.FAHRENHEIT)
        settings1.setVitalsGlucoseUnit(VitalsGlucoseUnit.MMOL_L)

        val settings2 = DefaultAppSettings(prefs)
        assertEquals(VitalsTempUnit.FAHRENHEIT, settings2.vitalsTempUnit.value)
        assertEquals(VitalsGlucoseUnit.MMOL_L, settings2.vitalsGlucoseUnit.value)
    }

    @Test
    fun unknownStoredUnitFallsBackToDefault() {
        val prefs = InMemoryPrefs()
        prefs.edit()
            .putString("vitals_temperature_unit", "KELVIN")
            .putString("vitals_glucose_unit", "UNKNOWN_UNIT")
            .commit()

        val settings = DefaultAppSettings(prefs)
        assertEquals(VitalsTempUnit.CELSIUS, settings.vitalsTempUnit.value)
        assertEquals(VitalsGlucoseUnit.MG_DL, settings.vitalsGlucoseUnit.value)
    }
}
