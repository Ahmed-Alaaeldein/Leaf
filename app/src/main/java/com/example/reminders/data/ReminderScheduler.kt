package com.example.reminders.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersConfig
import com.example.reminders.domain.planReminders
import com.example.reminders.receiver.ReminderReceiver
import com.example.settings.data.AppSettings
import java.time.Instant
import java.time.ZoneId

interface ReminderScheduler {
    fun rescheduleAll(config: RemindersConfig? = null)
    fun cancelAll()
}

object NoOpReminderScheduler : ReminderScheduler {
    override fun rescheduleAll(config: RemindersConfig?) {}
    override fun cancelAll() {}
}

class AndroidReminderScheduler(
    private val context: Context,
    private val appSettings: AppSettings,
    private val timeSource: () -> Instant = { Instant.now() },
    private val zoneSource: () -> ZoneId = { ZoneId.systemDefault() }
) : ReminderScheduler {

    private val appContext = context.applicationContext

    override fun rescheduleAll(config: RemindersConfig?) {
        val currentConfig = config ?: appSettings.remindersConfig.value
        ReminderNotificationChannels.ensureChannelsCreated(appContext)

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e("ReminderScheduler", "AlarmManager not available on this device")
            return
        }

        // Cancel all existing pending alarms for all 6 reminder types first
        cancelAllAlarms(alarmManager)

        if (!currentConfig.masterEnabled) {
            return
        }

        val plan = planReminders(currentConfig, now = timeSource(), zone = zoneSource())
        for (item in plan) {
            try {
                val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                    putExtra(ReminderConstants.EXTRA_REMINDER_ID, item.id.name)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    item.id.requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    item.triggerInstant.toEpochMilli(),
                    pendingIntent
                )
            } catch (e: Exception) {
                Log.e("ReminderScheduler", "Failed to schedule reminder ${item.id}", e)
            }
        }
    }

    override fun cancelAll() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager != null) {
            cancelAllAlarms(alarmManager)
        }
    }

    private fun cancelAllAlarms(alarmManager: AlarmManager) {
        for (id in ReminderId.values()) {
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                putExtra(ReminderConstants.EXTRA_REMINDER_ID, id.name)
            }
            val existing = PendingIntent.getBroadcast(
                appContext,
                id.requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
        }
    }
}
