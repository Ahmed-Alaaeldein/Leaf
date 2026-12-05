package com.example

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderNavTarget
import com.example.reminders.domain.ReminderNavTargetHolder
import com.example.reminders.domain.ReminderNavTargetType
import com.example.settings.data.ThemeMode
import com.example.ui.MainScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.WorkoutFitnessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WorkoutFitnessApplication

        if (savedInstanceState == null) {
            handleReminderIntent(intent, app.container.reminderNavTargetHolder)
        } else {
            // Do NOT replay intent on recreation/rotation
            intent?.removeExtra(ReminderConstants.EXTRA_NAV_TARGET)
            intent?.removeExtra(ReminderConstants.EXTRA_REMINDER_ID)
            intent?.removeExtra(ReminderConstants.EXTRA_MEAL_NAME)
        }

        // Synchronously set initial window background using theme tokens before setContent
        val initialTheme = app.container.appSettings.themeMode.value
        val initialBgColor = if (initialTheme == ThemeMode.DARK) {
            DarkBackground.toArgb()
        } else {
            LightBackground.toArgb()
        }
        window.setBackgroundDrawable(ColorDrawable(initialBgColor))

        val isFirstRunDone = app.container.appSettings.isFirstRunDoneSync()

        setContent {
            val themeMode by app.container.appSettings.themeMode.collectAsStateWithLifecycle()

            LaunchedEffect(themeMode) {
                val dynamicBgColor = if (themeMode == ThemeMode.DARK) {
                    DarkBackground.toArgb()
                } else {
                    LightBackground.toArgb()
                }
                window.setBackgroundDrawable(ColorDrawable(dynamicBgColor))
            }

            WorkoutFitnessTheme(themeMode = themeMode) {
                MainScreen(isFirstRunDone = isFirstRunDone)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        com.example.widget.data.TodayWidgetUpdater.updateAllAsync(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val app = application as? WorkoutFitnessApplication
        if (app != null) {
            handleReminderIntent(intent, app.container.reminderNavTargetHolder)
        }
    }

    private fun handleReminderIntent(intent: Intent?, holder: ReminderNavTargetHolder) {
        if (intent == null) return
        val rawTarget = intent.getStringExtra(ReminderConstants.EXTRA_NAV_TARGET) ?: return
        val targetType = runCatching { ReminderNavTargetType.valueOf(rawTarget) }.getOrNull() ?: return
        val mealName = intent.getStringExtra(ReminderConstants.EXTRA_MEAL_NAME)

        holder.setTarget(ReminderNavTarget(type = targetType, mealName = mealName))

        // Clear extras immediately so future orientation changes or recreations never re-navigate
        intent.removeExtra(ReminderConstants.EXTRA_NAV_TARGET)
        intent.removeExtra(ReminderConstants.EXTRA_REMINDER_ID)
        intent.removeExtra(ReminderConstants.EXTRA_MEAL_NAME)
    }
}
