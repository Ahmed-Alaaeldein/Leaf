package com.example.settings.data

import android.content.Context
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.contentcapture.ContentCaptureManager
import androidx.test.core.app.ApplicationProvider
import com.example.WorkoutFitnessApplication
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContentCaptureSettingTest {

    private var initialContentCaptureEnabled: Boolean = true

    @Before
    fun captureInitialState() {
        initialContentCaptureEnabled = ContentCaptureManager.isEnabled
    }

    @After
    fun restoreInitialState() {
        ContentCaptureManager.isEnabled = initialContentCaptureEnabled
    }

    @Test
    fun defaultContentCaptureDisabledIsTrue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()

        val settings = DefaultAppSettings(context)
        assertTrue(settings.composeContentCaptureDisabled.value)
    }

    @Test
    fun contentCapturePrefPersistsReload() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()

        val first = DefaultAppSettings(context)
        assertTrue(first.composeContentCaptureDisabled.value)
        first.setComposeContentCaptureDisabled(false)
        assertFalse(first.composeContentCaptureDisabled.value)

        val reloaded = DefaultAppSettings(context)
        assertFalse(reloaded.composeContentCaptureDisabled.value)
    }

    @Test
    fun contentCaptureExcludedFromBackup() {
        val entry = BackupPreferenceRegistry.classify(
            PrefStore.APP_SETTINGS,
            "compose_content_capture_disabled"
        )
        assertTrue(entry is BackupPrefClassification.Excluded)
    }

    @Test
    fun startupAppliesContentCapturePolicy() {
        val app = ApplicationProvider.getApplicationContext<WorkoutFitnessApplication>()
        assertFalse(ContentCaptureManager.isEnabled)

        app.container.appSettings.setComposeContentCaptureDisabled(false)
        app.applyContentCapturePolicy()
        assertTrue(ContentCaptureManager.isEnabled)

        app.container.appSettings.setComposeContentCaptureDisabled(true)
        app.applyContentCapturePolicy()
        assertFalse(ContentCaptureManager.isEnabled)
    }
}
