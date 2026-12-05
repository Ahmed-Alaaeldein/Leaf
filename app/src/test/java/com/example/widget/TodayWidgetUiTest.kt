package com.example.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.reminders.receiver.ReminderRescheduleReceiver
import com.example.widget.data.TodayWidgetUpdater
import com.example.widget.domain.SharedPrefsLastKnownTrackerEnergyStore
import com.example.widget.domain.TodayWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TodayWidgetUiTest {

    @Test
    fun bindsReadyStateAndOverLabelAndColor() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val overState = TodayWidgetState.Ready(
            consumedKcal = 2500,
            targetKcal = 2000,
            remainingOrOverKcal = 500,
            isOverBudget = true,
            proteinG = 140,
            carbsG = 260,
            fatG = 80,
            formattedConsumed = "2,500",
            formattedTarget = "2,000",
            formattedRemainingOrOver = "500",
            formattedProteinG = "140",
            formattedCarbsG = "260",
            formattedFatG = "80"
        )
        val remoteViews = TodayWidgetUpdater.buildRemoteViews(context, overState)
        val container = FrameLayout(context)
        val inflated = remoteViews.apply(context, container)

        val remainingLabel = inflated.findViewById<TextView>(R.id.widget_today_remaining_label)
        val remainingValue = inflated.findViewById<TextView>(R.id.widget_today_remaining_value)
        assertEquals(context.getString(R.string.widget_today_label_over), remainingLabel.text.toString())
        assertEquals("500 kcal", remainingValue.text.toString())
        assertEquals(context.getColor(R.color.widget_today_error), remainingValue.currentTextColor)
    }

    @Test
    fun bindsSetupRequiredPromptAndVisibility() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val remoteViews = TodayWidgetUpdater.buildRemoteViews(context, TodayWidgetState.SetupRequired)
        val container = FrameLayout(context)
        val inflated = remoteViews.apply(context, container)

        assertEquals(View.GONE, inflated.findViewById<View>(R.id.widget_today_content_group).visibility)
        assertEquals(View.VISIBLE, inflated.findViewById<View>(R.id.widget_today_setup_group).visibility)
        assertEquals(View.GONE, inflated.findViewById<View>(R.id.widget_today_add_food_btn).visibility)
    }

    @Test
    fun sharedPrefsStorePersistsAndClears() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = SharedPrefsLastKnownTrackerEnergyStore(context)
        store.save(20500L, 333.5)
        assertEquals(333.5, store.readForDay(20500L) ?: -1.0, 0.001)
        assertNull(store.readForDay(20501L))
        store.clear()
        assertNull(store.readForDay(20500L))
    }

    @Test
    fun rescheduleReceiverRunsWithRemindersOff() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val receiver = ReminderRescheduleReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
    }
}
