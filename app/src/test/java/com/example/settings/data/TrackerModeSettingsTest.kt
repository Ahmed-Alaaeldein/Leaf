package com.example.settings.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackerModeSettingsTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var cleared = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }

            override fun clear(): SharedPreferences.Editor = apply {
                cleared = true
            }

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

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    @Test
    fun trackerModeDefaultsToExtraRoom() {
        val settings = DefaultAppSettings(InMemorySharedPreferences())
        assertEquals(TrackerEnergyMode.EXTRA_ROOM, settings.trackerEnergyMode.value)
    }

    @Test
    fun trackerModePersistsDynamicBudget() {
        val prefs = InMemorySharedPreferences()
        val settings1 = DefaultAppSettings(prefs)
        settings1.setTrackerEnergyMode(TrackerEnergyMode.DYNAMIC_BUDGET)
        assertEquals(TrackerEnergyMode.DYNAMIC_BUDGET, settings1.trackerEnergyMode.value)

        val settings2 = DefaultAppSettings(prefs)
        assertEquals(TrackerEnergyMode.DYNAMIC_BUDGET, settings2.trackerEnergyMode.value)
    }

    @Test
    fun unknownSavedModeFallsBackToExtraRoom() {
        val prefs = InMemorySharedPreferences()
        prefs.edit().putString("tracker_energy_mode", "UNKNOWN_FUTURE_MODE").commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(TrackerEnergyMode.EXTRA_ROOM, settings.trackerEnergyMode.value)
    }
}
