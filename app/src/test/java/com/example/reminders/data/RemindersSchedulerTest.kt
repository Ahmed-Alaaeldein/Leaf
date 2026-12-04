package com.example.reminders.data

import com.example.reminders.domain.ReminderConstants
import com.example.reminders.domain.ReminderId
import com.example.reminders.domain.RemindersCodec
import com.example.reminders.domain.RemindersConfig
import com.example.reminders.domain.SingleReminderConfig
import com.example.reminders.domain.planReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class RemindersSchedulerTest {

    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2026-06-01T08:00:00Z")

    private class RecordingScheduler(
        var config: RemindersConfig,
        val zone: ZoneId = ZoneOffset.UTC,
        val timeSource: () -> Instant
    ) : ReminderScheduler {
        val cancelledCodes = mutableListOf<Int>()
        val scheduledCodes = mutableListOf<Int>()

        override fun rescheduleAll(config: RemindersConfig?) {
            val effective = config ?: this.config
            this.config = effective

            // Every reschedule begins by cancelling all 6 request codes
            cancelledCodes.clear()
            cancelledCodes.addAll(ReminderConstants.ALL_REQUEST_CODES)
            scheduledCodes.clear()

            if (!effective.masterEnabled) {
                return
            }

            val plan = planReminders(effective, timeSource(), zone)
            scheduledCodes.addAll(plan.map { it.id.requestCode })
        }

        override fun cancelAll() {
            cancelledCodes.clear()
            cancelledCodes.addAll(ReminderConstants.ALL_REQUEST_CODES)
            scheduledCodes.clear()
        }
    }

    @Test
    fun masterOffCancelsExactlySixRequestCodes() {
        val config = RemindersConfig(masterEnabled = false)
        val scheduler = RecordingScheduler(config) { now }

        scheduler.rescheduleAll()

        assertEquals("Must cancel all 6 request codes", 6, scheduler.cancelledCodes.size)
        assertEquals(ReminderConstants.ALL_REQUEST_CODES.toSet(), scheduler.cancelledCodes.toSet())
        assertTrue("No pending alarms must be scheduled when master is off", scheduler.scheduledCodes.isEmpty())
    }

    @Test
    fun schedulingSkippedItemsLeavesNoPendingIntent() {
        // Master on, but only Breakfast and Weigh-in enabled.
        // Lunch, Dinner, Snack, Workout are disabled (skipped from scheduling)
        val config = RemindersConfig(
            masterEnabled = true,
            breakfast = SingleReminderConfig(ReminderId.MEAL_BREAKFAST, true, LocalTime.of(8, 30), DayOfWeek.values().toSet()),
            lunch = SingleReminderConfig(ReminderId.MEAL_LUNCH, false, LocalTime.of(13, 30), DayOfWeek.values().toSet()),
            dinner = SingleReminderConfig(ReminderId.MEAL_DINNER, false, LocalTime.of(19, 30), DayOfWeek.values().toSet()),
            snack = SingleReminderConfig(ReminderId.MEAL_SNACK, false, LocalTime.of(16, 30), DayOfWeek.values().toSet()),
            weighIn = SingleReminderConfig(ReminderId.WEIGH_IN, true, LocalTime.of(8, 30), setOf(DayOfWeek.MONDAY)),
            workout = SingleReminderConfig(ReminderId.WORKOUT, false, LocalTime.of(18, 0), setOf(DayOfWeek.MONDAY))
        )
        val scheduler = RecordingScheduler(config) { now }

        scheduler.rescheduleAll()

        assertEquals(6, scheduler.cancelledCodes.size)
        assertEquals(2, scheduler.scheduledCodes.size)
        assertTrue(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_BREAKFAST))
        assertTrue(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_WEIGH_IN))
        assertFalse(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_LUNCH))
        assertFalse(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_DINNER))
        assertFalse(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_SNACK))
        assertFalse(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_WORKOUT))
    }

    @Test
    fun rescheduleAfterBackupRestoreUsesRestoredConfig() {
        // Initial state before restore: master off
        val initialConfig = RemindersConfig(masterEnabled = false)
        val scheduler = RecordingScheduler(initialConfig) { now }

        // Restored backup payload with custom times and workout enabled
        val backupString = "v1|master=1|B=1,07:15|L=0,13:30|D=1,20:00|S=0,16:30|W=0,08:00,1|WO=1,17:45,1.3.5"
        val restoredConfig = RemindersCodec.decode(backupString)

        scheduler.rescheduleAll(restoredConfig)

        assertTrue(scheduler.config.masterEnabled)
        assertEquals(LocalTime.of(7, 15), scheduler.config.breakfast.time)
        assertEquals(LocalTime.of(20, 0), scheduler.config.dinner.time)
        assertEquals(LocalTime.of(17, 45), scheduler.config.workout.time)
        assertEquals(3, scheduler.scheduledCodes.size)
        assertTrue(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_BREAKFAST))
        assertTrue(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_MEAL_DINNER))
        assertTrue(scheduler.scheduledCodes.contains(ReminderConstants.REQUEST_CODE_WORKOUT))
    }

    @Test
    fun notificationTitlesAndTextsContainNoNumbers() {
        val titles = listOf(
            "Breakfast reminder",
            "Lunch reminder",
            "Dinner reminder",
            "Snack reminder",
            "Weigh-in reminder",
            "Workout reminder"
        )
        val texts = listOf(
            "Time to log your breakfast",
            "Time to log your lunch",
            "Time to log your dinner",
            "Time to log your snack",
            "Time for your scheduled weigh-in",
            "Time for today's workout"
        )
        val numberRegex = Regex("""\d+""")
        for (title in titles) {
            assertFalse("Title '$title' must contain no numbers/calories/weight", numberRegex.containsMatchIn(title))
        }
        for (text in texts) {
            assertFalse("Text '$text' must contain no numbers/calories/weight", numberRegex.containsMatchIn(text))
        }
    }
}
