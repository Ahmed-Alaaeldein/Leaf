package com.example.widget.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.widget.domain.TodayWidgetBuilder
import com.example.widget.receiver.TodayFoodDiaryMidnightReceiver
import com.example.widget.receiver.TodayWidgetProvider
import java.time.Instant
import java.time.ZoneId

object TodayWidgetAlarmScheduler {

    private const val TAG = "TodayWidgetAlarm"
    const val REQUEST_CODE_MIDNIGHT = 3104

    fun scheduleNextMidnightIfWidgetsExist(
        context: Context,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        val appContext = context.applicationContext
        val ids = runCatching {
            AppWidgetManager.getInstance(appContext)
                .getAppWidgetIds(ComponentName(appContext, TodayWidgetProvider::class.java))
        }.getOrElse { IntArray(0) }

        if (ids.isEmpty()) {
            cancelMidnight(appContext)
            return
        }
        scheduleNextMidnight(appContext, now, zone)
    }

    fun scheduleNextMidnight(
        context: Context,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = TodayWidgetBuilder.nextMidnightTriggerMillis(now = now, zone = zone)
        val pendingIntent = buildMidnightPendingIntent(appContext, createFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            ?: return

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                triggerAtMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule midnight widget alarm", e)
        }
    }

    fun cancelMidnight(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val existing = buildMidnightPendingIntent(appContext, createFlags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?: return
        try {
            alarmManager.cancel(existing)
            existing.cancel()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel midnight widget alarm", e)
        }
    }

    private fun buildMidnightPendingIntent(
        appContext: Context,
        createFlags: Int
    ): PendingIntent? {
        val intent = Intent(appContext, TodayFoodDiaryMidnightReceiver::class.java).apply {
            action = TodayFoodDiaryMidnightReceiver.ACTION_MIDNIGHT_REFRESH
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_MIDNIGHT,
            intent,
            createFlags
        )
    }
}
