package com.example.widget.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.WorkoutFitnessApplication
import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderNavTargetType
import com.example.widget.domain.TodayWidgetBuilder
import com.example.widget.domain.TodayWidgetState
import com.example.widget.receiver.TodayWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.util.LocaleHelper
import com.example.util.PinnedLocaleFormatters
import java.time.Clock
import java.time.LocalDate

object TodayWidgetUpdater {

    private const val TAG = "TodayWidgetUpdater"
    const val REQUEST_CODE_DIARY = 3101
    const val REQUEST_CODE_FOODS = 3102
    const val REQUEST_CODE_PROFILE = 3103

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAllAsync(context: Context) {
        val appContext = context.applicationContext
        val ids = getWidgetIds(appContext)
        if (ids.isEmpty()) {
            TodayWidgetAlarmScheduler.cancelMidnight(appContext)
            return
        }
        backgroundScope.launch {
            try {
                updateAllSuspend(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Async widget update failed", e)
            }
        }
    }

    suspend fun updateAllSuspend(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        clock: Clock = Clock.systemDefaultZone()
    ) {
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val widgetIds = getWidgetIds(appContext, appWidgetManager)
        if (widgetIds.isEmpty()) {
            TodayWidgetAlarmScheduler.cancelMidnight(appContext)
            return
        }

        val app = appContext as? WorkoutFitnessApplication ?: return
        val state = withContext(ioDispatcher) {
            val container = app.container
            val todayEpochDay = LocalDate.now(clock).toEpochDay()
            val entries = container.diaryRepository.getEntriesForDateSync(todayEpochDay)
            val foodIds = entries.map { it.foodId }.distinct()
            val existingFoodsMap = container.foodsRepository.getFoodsByIds(foodIds)
            val macroMap = container.foodsRepository.getMacrosForFoodIds(foodIds)

            val settings = container.appSettings
            val storedTracker = container.lastKnownTrackerEnergyStore.readSnapshot()

            TodayWidgetBuilder.build(
                entries = entries,
                existingFoodsMap = existingFoodsMap,
                macroMap = macroMap,
                customCalorieTarget = settings.calorieTargetKcal.value,
                profileSaved = settings.profileSaved.value,
                profileSettings = settings.profileSettings.value,
                trackerEnergyEnabled = settings.trackerEnergyEnabled.value,
                trackerEnergyMode = settings.trackerEnergyMode.value,
                storedTrackerEnergy = storedTracker,
                todayEpochDay = todayEpochDay,
                locale = PinnedLocaleFormatters.NUMBER_LOCALE
            )
        }

        val views = buildRemoteViews(appContext, state)
        appWidgetManager.updateAppWidget(widgetIds, views)
        TodayWidgetAlarmScheduler.scheduleNextMidnight(
            context = appContext,
            now = clock.instant(),
            zone = clock.zone
        )
    }

    fun buildRemoteViews(context: Context, state: TodayWidgetState): RemoteViews {
        val localizedContext = LocaleHelper.localized(context)
        val views = RemoteViews(context.packageName, R.layout.widget_today_food_diary)

        val openDiaryIntent = createNavPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_DIARY,
            targetType = ReminderNavTargetType.DIARY
        )
        val addFoodIntent = createNavPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_FOODS,
            targetType = ReminderNavTargetType.FOODS
        )
        val setupProfileIntent = createNavPendingIntent(
            context = context,
            requestCode = REQUEST_CODE_PROFILE,
            targetType = ReminderNavTargetType.PROFILE
        )

        views.setOnClickPendingIntent(R.id.widget_today_root, openDiaryIntent)
        views.setOnClickPendingIntent(R.id.widget_today_add_food_btn, addFoodIntent)
        views.setOnClickPendingIntent(R.id.widget_today_setup_btn, setupProfileIntent)

        when (state) {
            is TodayWidgetState.SetupRequired -> {
                views.setViewVisibility(R.id.widget_today_content_group, View.GONE)
                views.setViewVisibility(R.id.widget_today_setup_group, View.VISIBLE)
                views.setViewVisibility(R.id.widget_today_add_food_btn, View.GONE)
            }
            is TodayWidgetState.Ready -> {
                views.setViewVisibility(R.id.widget_today_content_group, View.VISIBLE)
                views.setViewVisibility(R.id.widget_today_setup_group, View.GONE)
                views.setViewVisibility(R.id.widget_today_add_food_btn, View.VISIBLE)

                views.setTextViewText(
                    R.id.widget_today_eaten_value,
                    localizedContext.getString(R.string.format_kcal, state.formattedConsumed)
                )
                views.setTextViewText(
                    R.id.widget_today_target_value,
                    localizedContext.getString(R.string.format_kcal, state.formattedTarget)
                )

                val remainingLabelRes = if (state.isOverBudget) {
                    R.string.widget_today_label_over
                } else {
                    R.string.label_remaining
                }
                val remainingColorRes = if (state.isOverBudget) {
                    R.color.widget_today_error
                } else {
                    R.color.widget_today_primary
                }
                views.setTextViewText(
                    R.id.widget_today_remaining_label,
                    localizedContext.getString(remainingLabelRes)
                )
                views.setTextViewText(
                    R.id.widget_today_remaining_value,
                    localizedContext.getString(R.string.format_kcal, state.formattedRemainingOrOver)
                )
                views.setTextColor(
                    R.id.widget_today_remaining_value,
                    ContextCompat.getColor(context, remainingColorRes)
                )
                views.setTextColor(
                    R.id.widget_today_remaining_label,
                    ContextCompat.getColor(
                        context,
                        if (state.isOverBudget) {
                            R.color.widget_today_error
                        } else {
                            R.color.widget_today_on_surface_variant
                        }
                    )
                )

                views.setTextViewText(
                    R.id.widget_today_protein_value,
                    localizedContext.getString(R.string.widget_today_macro_p, state.formattedProteinG)
                )
                views.setTextViewText(
                    R.id.widget_today_carbs_value,
                    localizedContext.getString(R.string.widget_today_macro_c, state.formattedCarbsG)
                )
                views.setTextViewText(
                    R.id.widget_today_fat_value,
                    localizedContext.getString(R.string.widget_today_macro_f, state.formattedFatG)
                )
            }
        }
        return views
    }

    private fun createNavPendingIntent(
        context: Context,
        requestCode: Int,
        targetType: ReminderNavTargetType
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderConstants.EXTRA_NAV_TARGET, targetType.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getWidgetIds(
        appContext: Context,
        appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    ): IntArray {
        return runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(appContext, TodayWidgetProvider::class.java))
        }.getOrElse { IntArray(0) }
    }
}
