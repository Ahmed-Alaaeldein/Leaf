package com.example.reminders.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.WorkoutFitnessApplication
import com.example.widget.data.TodayWidgetAlarmScheduler
import com.example.widget.data.TodayWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (action !in validActions) return

        try {
            val app = context.applicationContext as? WorkoutFitnessApplication
            app?.container?.reminderScheduler?.rescheduleAll()
        } catch (e: Exception) {
            Log.e("ReminderReschedule", "Failed to reschedule reminders on action $action", e)
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                withTimeoutOrNull(4_000L) {
                    TodayWidgetUpdater.updateAllSuspend(context.applicationContext)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ReminderReschedule", "Failed to refresh Today widget on action $action", e)
            } finally {
                TodayWidgetAlarmScheduler.scheduleNextMidnightIfWidgetsExist(context.applicationContext)
                pendingResult?.finish()
            }
        }
    }
}
