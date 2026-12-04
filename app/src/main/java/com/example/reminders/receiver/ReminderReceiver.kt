package com.example.reminders.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.WorkoutFitnessApplication
import com.example.diary.data.MealType
import com.example.reminders.data.ReminderNotificationChannels
import com.example.reminders.data.ReminderNotificationPoster
import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val rawId = intent.getStringExtra(ReminderConstants.EXTRA_REMINDER_ID) ?: return
        val reminderId = runCatching { ReminderId.valueOf(rawId) }.getOrNull() ?: return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                withTimeoutOrNull(4000L) {
                    processReminder(context, reminderId)
                }
            } catch (e: Exception) {
                Log.e("ReminderReceiver", "Error while processing reminder $reminderId", e)
            } finally {
                try {
                    val app = context.applicationContext as? WorkoutFitnessApplication
                    app?.container?.reminderScheduler?.rescheduleAll()
                } catch (e: Exception) {
                    Log.e("ReminderReceiver", "Error rescheduling next reminder", e)
                }
                pendingResult.finish()
            }
        }
    }

    private suspend fun processReminder(context: Context, reminderId: ReminderId) {
        val app = context.applicationContext as? WorkoutFitnessApplication ?: return
        val config = app.container.appSettings.remindersConfig.value
        if (!config.masterEnabled) return

        val reminder = config.get(reminderId)
        if (!reminder.enabled) return

        val isSkipped = shouldSkipReminder(app, reminderId)
        if (isSkipped) {
            Log.d("ReminderReceiver", "Skipping reminder $reminderId because already logged today")
            return
        }

        ReminderNotificationChannels.ensureChannelsCreated(context)
        ReminderNotificationPoster.postNotification(context, reminderId)
    }

    private suspend fun shouldSkipReminder(
        app: WorkoutFitnessApplication,
        reminderId: ReminderId
    ): Boolean {
        val todayEpochDay = LocalDate.now().toEpochDay()
        return when (reminderId) {
            ReminderId.MEAL_BREAKFAST -> isMealLogged(app, todayEpochDay, MealType.BREAKFAST)
            ReminderId.MEAL_LUNCH -> isMealLogged(app, todayEpochDay, MealType.LUNCH)
            ReminderId.MEAL_DINNER -> isMealLogged(app, todayEpochDay, MealType.DINNER)
            ReminderId.MEAL_SNACK -> isMealLogged(app, todayEpochDay, MealType.SNACKS)
            ReminderId.WORKOUT -> isWorkoutLogged(app, todayEpochDay)
            ReminderId.WEIGH_IN -> false
        }
    }

    private suspend fun isMealLogged(
        app: WorkoutFitnessApplication,
        epochDay: Long,
        mealType: MealType
    ): Boolean {
        return try {
            app.container.diaryRepository.getEntriesForDateAndMealSync(epochDay, mealType.name).isNotEmpty()
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Failed checking diary entries for meal $mealType", e)
            false
        }
    }

    private suspend fun isWorkoutLogged(
        app: WorkoutFitnessApplication,
        epochDay: Long
    ): Boolean {
        return try {
            app.container.workoutLogRepository.countSessionsInRange(epochDay, epochDay) > 0
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Failed checking workout sessions for date $epochDay", e)
            false
        }
    }
}
