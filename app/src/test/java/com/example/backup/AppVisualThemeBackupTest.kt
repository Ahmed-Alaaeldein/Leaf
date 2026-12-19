package com.example.backup

import com.example.backup.domain.BackupArchiveSpec
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class AppVisualThemeBackupTest {

    @Test
    fun appVisualThemeRegisteredInBackup() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "app_visual_theme")
        assertTrue(entry is BackupPrefClassification.Included)
        assertEquals(PrefValueType.STRING, (entry as BackupPrefClassification.Included).valueType)
        assertEquals(1, BackupArchiveSpec.FORMAT_VERSION)
    }

    @Test
    fun allAppSettingsKeysRegistered() {
        var root: File? = File(System.getProperty("user.dir") ?: ".")
        while (root != null && !File(root, "app/src/main/java").isDirectory) {
            root = root.parentFile
        }
        val appSettingsFile = File(root ?: File("."), "app/src/main/java/com/example/settings/data/AppSettings.kt")
        assertTrue(appSettingsFile.isFile)
        val keyPattern = Regex("""const\s+val\s+KEY_[A-Z0-9_]+\s*=\s*"([^"]+)"""")
        val appSettingsKeys = keyPattern.findAll(appSettingsFile.readText(Charsets.UTF_8))
            .map { it.groupValues[1] }
            .toSet()
        val missing = appSettingsKeys - BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS)
        if (missing.isNotEmpty()) {
            fail("Missing AppSettings keys from BackupPreferenceRegistry: $missing")
        }
    }

    @Test
    fun muscleMapLookRegisteredInBackup() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "muscle_map_look")
        assertTrue(entry is BackupPrefClassification.Included)
        assertEquals(PrefValueType.STRING, (entry as BackupPrefClassification.Included).valueType)
        assertEquals(
            PrefValueType.STRING,
            BackupPreferenceRegistry.expectedType(PrefStore.APP_SETTINGS, "muscle_map_look")
        )
        assertTrue("muscle_map_look" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
    }

    @Test
    fun appLanguageRegisteredInBackup() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "app_language")
        assertTrue(entry is BackupPrefClassification.Included)
        assertEquals(PrefValueType.STRING, (entry as BackupPrefClassification.Included).valueType)
        assertEquals(
            PrefValueType.STRING,
            BackupPreferenceRegistry.expectedType(PrefStore.APP_SETTINGS, "app_language")
        )
        assertTrue("app_language" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
    }

    @Test
    fun arabicPdfEnabledRegisteredInBackup() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "arabic_pdf_enabled")
        assertTrue(entry is BackupPrefClassification.Included)
        assertEquals(PrefValueType.BOOLEAN, (entry as BackupPrefClassification.Included).valueType)
        assertEquals(
            PrefValueType.BOOLEAN,
            BackupPreferenceRegistry.expectedType(PrefStore.APP_SETTINGS, "arabic_pdf_enabled")
        )
        assertTrue("arabic_pdf_enabled" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
    }

    @Test
    fun liquidGlassPrefsRegisteredInBackup() {
        for (key in listOf("liquid_glass_bar_enabled", "liquid_glass_reduce_on_power_save")) {
            val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, key)
            assertTrue(entry is BackupPrefClassification.Included)
            assertEquals(PrefValueType.BOOLEAN, (entry as BackupPrefClassification.Included).valueType)
            assertEquals(
                PrefValueType.BOOLEAN,
                BackupPreferenceRegistry.expectedType(PrefStore.APP_SETTINGS, key)
            )
            assertTrue(key in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
        }
        val forceTierEntry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "liquid_glass_force_tier")
        assertTrue(forceTierEntry is BackupPrefClassification.Excluded)
        assertTrue("liquid_glass_force_tier" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
    }

    @Test
    fun textureViewPrefExcludedInBackup() {
        val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "muscle_3d_texture_view")
        assertTrue(entry is BackupPrefClassification.Excluded)
        assertTrue("muscle_3d_texture_view" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS))
    }

    @Test
    fun contentCapturePrefExcluded() {
        val entry = BackupPreferenceRegistry.classify(
            PrefStore.APP_SETTINGS,
            "compose_content_capture_disabled"
        )
        assertTrue(entry is BackupPrefClassification.Excluded)
        assertTrue(
            "compose_content_capture_disabled" in BackupPreferenceRegistry.allKeysFor(PrefStore.APP_SETTINGS)
        )
    }
}
