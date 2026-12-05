package com.example.widget.receiver

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.util.Log
import com.example.widget.data.TodayWidgetAlarmScheduler
import com.example.widget.data.TodayWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class TodayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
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
                Log.e(TAG, "Failed updating Today widget", e)
            } finally {
                TodayWidgetAlarmScheduler.scheduleNextMidnightIfWidgetsExist(context.applicationContext)
                pendingResult?.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        TodayWidgetAlarmScheduler.scheduleNextMidnightIfWidgetsExist(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        TodayWidgetAlarmScheduler.cancelMidnight(context.applicationContext)
    }

    companion object {
        private const val TAG = "TodayWidgetProvider"
    }
}
