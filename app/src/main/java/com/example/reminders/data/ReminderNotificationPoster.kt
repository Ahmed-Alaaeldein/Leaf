package com.example.reminders.data

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.diary.data.MealType
import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.ReminderNavTargetType
import com.example.util.LocaleHelper

object ReminderNotificationPoster {

    fun postNotification(context: Context, reminderId: ReminderId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) return
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val (channelId, notifId, navTargetType, mealName) = when (reminderId) {
            ReminderId.MEAL_BREAKFAST -> Quad(
                ReminderConstants.CHANNEL_ID_MEALS,
                ReminderConstants.NOTIF_ID_MEALS,
                ReminderNavTargetType.MEAL,
                MealType.BREAKFAST.name
            )
            ReminderId.MEAL_LUNCH -> Quad(
                ReminderConstants.CHANNEL_ID_MEALS,
                ReminderConstants.NOTIF_ID_MEALS,
                ReminderNavTargetType.MEAL,
                MealType.LUNCH.name
            )
            ReminderId.MEAL_DINNER -> Quad(
                ReminderConstants.CHANNEL_ID_MEALS,
                ReminderConstants.NOTIF_ID_MEALS,
                ReminderNavTargetType.MEAL,
                MealType.DINNER.name
            )
            ReminderId.MEAL_SNACK -> Quad(
                ReminderConstants.CHANNEL_ID_MEALS,
                ReminderConstants.NOTIF_ID_MEALS,
                ReminderNavTargetType.MEAL,
                MealType.SNACKS.name
            )
            ReminderId.WEIGH_IN -> Quad(
                ReminderConstants.CHANNEL_ID_WEIGH_IN,
                ReminderConstants.NOTIF_ID_WEIGH_IN,
                ReminderNavTargetType.WEIGH_IN,
                null
            )
            ReminderId.WORKOUT -> Quad(
                ReminderConstants.CHANNEL_ID_WORKOUTS,
                ReminderConstants.NOTIF_ID_WORKOUTS,
                ReminderNavTargetType.WORKOUT,
                null
            )
        }

        val localizedContext = LocaleHelper.localized(context)
        val title = localizedContext.getString(getTitleRes(reminderId))
        val text = localizedContext.getString(getTextRes(reminderId))

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderConstants.EXTRA_REMINDER_ID, reminderId.name)
            putExtra(ReminderConstants.EXTRA_NAV_TARGET, navTargetType.name)
            if (mealName != null) {
                putExtra(ReminderConstants.EXTRA_MEAL_NAME, mealName)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_a_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notifId, notification)
    }

    fun getTitleRes(reminderId: ReminderId): Int = when (reminderId) {
        ReminderId.MEAL_BREAKFAST -> R.string.reminder_title_breakfast
        ReminderId.MEAL_LUNCH -> R.string.reminder_title_lunch
        ReminderId.MEAL_DINNER -> R.string.reminder_title_dinner
        ReminderId.MEAL_SNACK -> R.string.reminder_title_snack
        ReminderId.WEIGH_IN -> R.string.reminder_title_weigh_in
        ReminderId.WORKOUT -> R.string.reminder_title_workout
    }

    fun getTextRes(reminderId: ReminderId): Int = when (reminderId) {
        ReminderId.MEAL_BREAKFAST -> R.string.reminder_text_breakfast
        ReminderId.MEAL_LUNCH -> R.string.reminder_text_lunch
        ReminderId.MEAL_DINNER -> R.string.reminder_text_dinner
        ReminderId.MEAL_SNACK -> R.string.reminder_text_snack
        ReminderId.WEIGH_IN -> R.string.reminder_text_weigh_in
        ReminderId.WORKOUT -> R.string.reminder_text_workout
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
