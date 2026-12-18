package com.example.settings.ui

import android.content.SharedPreferences
import com.example.settings.data.DefaultAppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsLiquidGlassVmTest {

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

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsExposeFalseBarEnabledAndTrueReduceOnPowerSave() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        val vm = SettingsViewModel(settings)

        assertFalse(vm.liquidGlassBarEnabled.value)
        assertTrue(vm.liquidGlassReduceOnPowerSave.value)
    }

    @Test
    fun settersUpdateStateFlowsAndPersistThroughAppSettings() {
        val prefs = InMemoryPrefs()
        val settings = DefaultAppSettings(prefs)
        val vm = SettingsViewModel(settings)

        vm.setLiquidGlassBarEnabled(true)
        vm.setLiquidGlassReduceOnPowerSave(false)

        assertTrue(vm.liquidGlassBarEnabled.value)
        assertFalse(vm.liquidGlassReduceOnPowerSave.value)
        assertTrue(settings.liquidGlassBarEnabled.value)
        assertFalse(settings.liquidGlassReduceOnPowerSave.value)

        val reloadedSettings = DefaultAppSettings(prefs)
        val reloadedVm = SettingsViewModel(reloadedSettings)
        assertTrue(reloadedVm.liquidGlassBarEnabled.value)
        assertFalse(reloadedVm.liquidGlassReduceOnPowerSave.value)

        reloadedVm.setLiquidGlassBarEnabled(false)
        reloadedVm.setLiquidGlassReduceOnPowerSave(true)
        val finalSettings = DefaultAppSettings(prefs)
        assertFalse(finalSettings.liquidGlassBarEnabled.value)
        assertTrue(finalSettings.liquidGlassReduceOnPowerSave.value)
    }
}
