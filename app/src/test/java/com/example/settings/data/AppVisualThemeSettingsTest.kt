package com.example.settings.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class AppVisualThemeSettingsTest {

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
    fun defaultVisualThemeIsClassic() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        assertEquals(AppVisualTheme.CLASSIC, settings.appVisualTheme.value)
    }

    @Test
    fun visualThemePersistsAndReloads() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setAppVisualTheme(AppVisualTheme.EDITORIAL)
        assertEquals(AppVisualTheme.EDITORIAL, first.appVisualTheme.value)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.EDITORIAL, reloaded.appVisualTheme.value)
    }

    @Test
    fun unknownVisualThemeFallsBackToClassic() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("app_visual_theme", "FUTURE_THEME").commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.CLASSIC, settings.appVisualTheme.value)
    }

    @Test
    fun olderBackupPrefsDefaultToClassic() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("theme_mode", ThemeMode.DARK.name).commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(ThemeMode.DARK, settings.themeMode.value)
        assertEquals(AppVisualTheme.CLASSIC, settings.appVisualTheme.value)
    }

    @Test
    fun defaultMuscleMapLookIsOriginal() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        assertEquals(MuscleMapLook.ORIGINAL, settings.muscleMapLook.value)
    }

    @Test
    fun muscleMapLookPersistsAndReloads() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setMuscleMapLook(MuscleMapLook.STUDIO)
        assertEquals(MuscleMapLook.STUDIO, first.muscleMapLook.value)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(MuscleMapLook.STUDIO, reloaded.muscleMapLook.value)
    }

    @Test
    fun unknownMuscleMapLookFallsBackToOriginal() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("muscle_map_look", "FUTURE_LOOK").commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(MuscleMapLook.ORIGINAL, settings.muscleMapLook.value)
    }

    @Test
    fun olderBackupPrefsDefaultToOriginalLook() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("app_visual_theme", AppVisualTheme.EDITORIAL.name).commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.EDITORIAL, settings.appVisualTheme.value)
        assertEquals(MuscleMapLook.ORIGINAL, settings.muscleMapLook.value)
    }

    @Test
    fun muscleMapLookAndThemeStayIndependent() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setAppVisualTheme(AppVisualTheme.CLASSIC)
        first.setMuscleMapLook(MuscleMapLook.STUDIO)
        val reloaded = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.CLASSIC, reloaded.appVisualTheme.value)
        assertEquals(MuscleMapLook.STUDIO, reloaded.muscleMapLook.value)

        reloaded.setAppVisualTheme(AppVisualTheme.EDITORIAL)
        reloaded.setMuscleMapLook(MuscleMapLook.ORIGINAL)
        val reloadedAgain = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.EDITORIAL, reloadedAgain.appVisualTheme.value)
        assertEquals(MuscleMapLook.ORIGINAL, reloadedAgain.muscleMapLook.value)
    }

    @Test
    fun defaultAppLanguageIsSystem() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        assertEquals(AppLanguage.SYSTEM, settings.appLanguage.value)
    }

    @Test
    fun appLanguagePersistsAndReloads() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setAppLanguage(AppLanguage.ARABIC)
        assertEquals(AppLanguage.ARABIC, first.appLanguage.value)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(AppLanguage.ARABIC, reloaded.appLanguage.value)
    }

    @Test
    fun unknownAppLanguageFallsToSystem() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("app_language", "FUTURE_LANG").commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(AppLanguage.SYSTEM, settings.appLanguage.value)
    }

    @Test
    fun olderBackupDefaultsToSystemLang() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("muscle_map_look", MuscleMapLook.STUDIO.name).commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(MuscleMapLook.STUDIO, settings.muscleMapLook.value)
        assertEquals(AppLanguage.SYSTEM, settings.appLanguage.value)
    }

    @Test
    fun languageIndependentFromThemeLook() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setAppVisualTheme(AppVisualTheme.EDITORIAL)
        first.setMuscleMapLook(MuscleMapLook.STUDIO)
        first.setAppLanguage(AppLanguage.ARABIC)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(AppVisualTheme.EDITORIAL, reloaded.appVisualTheme.value)
        assertEquals(MuscleMapLook.STUDIO, reloaded.muscleMapLook.value)
        assertEquals(AppLanguage.ARABIC, reloaded.appLanguage.value)
    }

    @Test
    fun defaultArabicPdfEnabledIsFalse() {
        val settings = DefaultAppSettings(InMemoryPrefs())
        assertEquals(false, settings.arabicPdfEnabled.value)
    }

    @Test
    fun arabicPdfEnabledPersistsAndReloads() {
        val prefs = InMemoryPrefs()
        val first = DefaultAppSettings(prefs)
        first.setArabicPdfEnabled(true)
        assertEquals(true, first.arabicPdfEnabled.value)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(true, reloaded.arabicPdfEnabled.value)

        reloaded.setArabicPdfEnabled(false)
        val reloadedAgain = DefaultAppSettings(prefs)
        assertEquals(false, reloadedAgain.arabicPdfEnabled.value)
    }

    @Test
    fun olderBackupDefaultsToArabicPdfDisabled() {
        val prefs = InMemoryPrefs()
        prefs.edit().putString("app_language", AppLanguage.ARABIC.name).commit()
        val settings = DefaultAppSettings(prefs)
        assertEquals(AppLanguage.ARABIC, settings.appLanguage.value)
        assertEquals(false, settings.arabicPdfEnabled.value)
    }

    @Test
    fun liquidGlassDefaultsPersistAndReload() {
        val prefs = InMemoryPrefs()
        val initial = DefaultAppSettings(prefs)
        assertEquals(false, initial.liquidGlassBarEnabled.value)
        assertEquals(true, initial.liquidGlassReduceOnPowerSave.value)

        initial.setLiquidGlassBarEnabled(true)
        initial.setLiquidGlassReduceOnPowerSave(false)
        assertEquals(true, initial.liquidGlassBarEnabled.value)
        assertEquals(false, initial.liquidGlassReduceOnPowerSave.value)

        val reloaded = DefaultAppSettings(prefs)
        assertEquals(true, reloaded.liquidGlassBarEnabled.value)
        assertEquals(false, reloaded.liquidGlassReduceOnPowerSave.value)
    }
}
