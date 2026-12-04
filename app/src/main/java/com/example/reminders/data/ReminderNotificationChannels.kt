package com.example.reminders.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R
import com.example.reminders.domain.ReminderConstants

/**
 * Idempotently manages notification channels for reminders.
 * Runs before any notification is posted (scheduler init and receiver path).
 */
object ReminderNotificationChannels {

    fun ensureChannelsCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val mealsChannel = NotificationChannel(
            ReminderConstants.CHANNEL_ID_MEALS,
            context.getString(R.string.reminder_channel_meals_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.reminder_channel_meals_desc)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setShowBadge(true)
        }

        val weighInChannel = NotificationChannel(
            ReminderConstants.CHANNEL_ID_WEIGH_IN,
            context.getString(R.string.reminder_channel_weigh_in_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.reminder_channel_weigh_in_desc)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setShowBadge(true)
        }

        val workoutsChannel = NotificationChannel(
            ReminderConstants.CHANNEL_ID_WORKOUTS,
            context.getString(R.string.reminder_channel_workouts_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.reminder_channel_workouts_desc)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setShowBadge(true)
        }

        notificationManager.createNotificationChannels(
            listOf(mealsChannel, weighInChannel, workoutsChannel)
        )
    }
}
