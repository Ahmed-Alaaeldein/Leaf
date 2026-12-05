package com.example.widget.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.widget.data.TodayWidgetAlarmScheduler
import com.example.widget.data.TodayWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class TodayFoodDiaryMidnightReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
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
                Log.e(TAG, "Failed refreshing Today widget at midnight", e)
            } finally {
                TodayWidgetAlarmScheduler.scheduleNextMidnightIfWidgetsExist(context.applicationContext)
                pendingResult?.finish()
            }
        }
    }

    companion object {
        private const val TAG = "TodayWidgetMidnight"
        const val ACTION_MIDNIGHT_REFRESH = "com.example.widget.ACTION_MIDNIGHT_REFRESH"
    }
}
