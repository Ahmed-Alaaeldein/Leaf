package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.contentcapture.ContentCaptureManager
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.foods.data.ImportState
import com.example.muscle3d.ui.Muscle3dEngineHolder
import com.example.util.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WorkoutFitnessApplication : Application() {

    lateinit var container: AppContainer
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.localized(base))
    }

    override fun onCreate() {
        super.onCreate()
        com.example.backup.data.StartupRestoreApplier.applyPendingOrRecoverBeforeDbInit(this)
        container = DefaultAppContainer(this)
        applyContentCapturePolicy()
        container.nutritionSyncCoordinator.start()
        container.hydrationSyncCoordinator.start()
        com.example.settings.ui.TabSwitchDiagnosticsTracker.setDeveloperOptionsUnlocked(
            container.appSettings.developerOptionsUnlocked.value
        )
        if (!container.appSettings.developerOptionsUnlocked.value) {
            com.example.settings.ui.TabSwitchDiagnosticsTracker.setEnabled(false)
            com.example.settings.ui.TabSwitchDiagnosticsTracker.setStackSamplerEnabled(false)
        }
        try {
            container.reminderScheduler.rescheduleAll()
        } catch (e: Exception) {
            Log.e("WorkoutFitnessApp", "Failed to reschedule reminders on startup", e)
        }

        // Initialize food reference database (USDA import if needed, or fallback seeding)
        applicationScope.launch {
            container.foodsRepository.initializeDatabase()
            val finalState = container.foodsRepository.importState.first {
                it is ImportState.Success || it is ImportState.Error
            }
            if (finalState is ImportState.Success) {
                try {
                    container.bundledRecipeImporter.importAllPacks()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("WorkoutFitnessApp", "Bundled recipe import failed", e)
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!Muscle3dEngineHolder.hasRetainedBundle()) return
        val reason = when {
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> "trim_ui_hidden_$level"
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> "trim_running_critical_$level"
            else -> null
        }
        if (reason != null) {
            Muscle3dEngineHolder.release(reason)
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    internal fun applyContentCapturePolicy() {
        try {
            ContentCaptureManager.isEnabled = !container.appSettings.composeContentCaptureDisabled.value
        } catch (t: Throwable) {
            Log.w("WorkoutFitnessApp", "Failed to apply Compose ContentCapture policy", t)
        }
    }
}
