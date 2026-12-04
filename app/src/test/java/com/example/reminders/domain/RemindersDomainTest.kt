package com.example.reminders.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class RemindersDomainTest {

    private val utcZone = ZoneOffset.UTC
    private val newYorkZone = ZoneId.of("America/New_York")

    @Test
    fun nextTriggerTodayWhenLater() {
        val now = ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, utcZone).toInstant() // Monday 10:00
        val trigger = nextTrigger(now, utcZone, LocalTime.of(12, 30), setOf(DayOfWeek.MONDAY))
        assertNotNull(trigger)
        val triggerZdt = trigger!!.atZone(utcZone)
        assertEquals(LocalDate.of(2026, 6, 1), triggerZdt.toLocalDate())
        assertEquals(LocalTime.of(12, 30), triggerZdt.toLocalTime())
    }

    @Test
    fun nextTriggerTomorrowWhenPassed() {
        val now = ZonedDateTime.of(2026, 6, 1, 14, 0, 0, 0, utcZone).toInstant() // Monday 14:00
        val allDays = DayOfWeek.values().toSet()
        val trigger = nextTrigger(now, utcZone, LocalTime.of(8, 30), allDays)
        assertNotNull(trigger)
        val triggerZdt = trigger!!.atZone(utcZone)
        assertEquals(LocalDate.of(2026, 6, 2), triggerZdt.toLocalDate())
        assertEquals(LocalTime.of(8, 30), triggerZdt.toLocalTime())
    }

    @Test
    fun nextTriggerNextMatchingWeekday() {
        val now = ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, utcZone).toInstant() // Monday 10:00
        val wednesdayOnly = setOf(DayOfWeek.WEDNESDAY)
        val trigger = nextTrigger(now, utcZone, LocalTime.of(18, 0), wednesdayOnly)
        assertNotNull(trigger)
        val triggerZdt = trigger!!.atZone(utcZone)
        assertEquals(LocalDate.of(2026, 6, 3), triggerZdt.toLocalDate())
        assertEquals(DayOfWeek.WEDNESDAY, triggerZdt.dayOfWeek)
    }

    @Test
    fun nextTriggerEmptyDaysReturnsNull() {
        val now = Instant.now()
        val trigger = nextTrigger(now, utcZone, LocalTime.of(18, 0), emptySet())
        assertNull(trigger)
    }

    @Test
    fun nextTriggerExactNowAdvancesToNext() {
        // When now is exactly equal to today's reminder time, must advance to next occurrence
        val now = ZonedDateTime.of(2026, 6, 1, 8, 30, 0, 0, utcZone).toInstant()
        val allDays = DayOfWeek.values().toSet()
        val trigger = nextTrigger(now, utcZone, LocalTime.of(8, 30), allDays)
        assertNotNull(trigger)
        assertTrue(trigger!!.isAfter(now))
        assertEquals(LocalDate.of(2026, 6, 2), trigger.atZone(utcZone).toLocalDate())
    }

    @Test
    fun nextTriggerSpringForwardSkipsGap() {
        // America/New_York on 2026-03-08 jumped from 02:00 EST to 03:00 EDT
        // A reminder at 02:30 local time falls in the gap
        val beforeDst = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, newYorkZone).toInstant()
        val trigger = nextTrigger(beforeDst, newYorkZone, LocalTime.of(2, 30), setOf(DayOfWeek.SUNDAY))
        assertNotNull(trigger)
        assertTrue(trigger!!.isAfter(beforeDst))
        // Transition instant is 03:00 EDT
        val transition = newYorkZone.rules.getTransition(LocalDateTime.of(2026, 3, 8, 2, 30))
        assertNotNull(transition)
        assertEquals(transition!!.instant, trigger)
    }

    @Test
    fun nextTriggerFallBackFiresOnce() {
        // America/New_York on 2026-11-01 fall back has overlap at 01:00..02:00
        val beforeOverlap = ZonedDateTime.of(2026, 11, 1, 0, 30, 0, 0, newYorkZone).toInstant()
        val firstTrigger = nextTrigger(beforeOverlap, newYorkZone, LocalTime.of(1, 30), setOf(DayOfWeek.SUNDAY))
        assertNotNull(firstTrigger)

        // Rescheduling immediately after firstTrigger must advance past both overlaps to next week
        val nextOccurrence = nextTrigger(firstTrigger!!, newYorkZone, LocalTime.of(1, 30), setOf(DayOfWeek.SUNDAY))
        assertNotNull(nextOccurrence)
        assertTrue(nextOccurrence!!.isAfter(firstTrigger))
        assertEquals(LocalDate.of(2026, 11, 8), nextOccurrence.atZone(newYorkZone).toLocalDate())
    }

    @Test
    fun planSchedulesOnlyEnabledItems() {
        val now = ZonedDateTime.of(2026, 6, 1, 8, 0, 0, 0, utcZone).toInstant()
        val config = RemindersConfig(
            masterEnabled = true,
            breakfast = SingleReminderConfig(ReminderId.MEAL_BREAKFAST, true, LocalTime.of(8, 30), DayOfWeek.values().toSet()),
            lunch = SingleReminderConfig(ReminderId.MEAL_LUNCH, false, LocalTime.of(13, 30), DayOfWeek.values().toSet()),
            workout = SingleReminderConfig(ReminderId.WORKOUT, true, LocalTime.of(18, 0), setOf(DayOfWeek.MONDAY))
        )
        val plan = planReminders(config, now, utcZone)
        assertEquals(2, plan.size)
        val ids = plan.map { it.id }.toSet()
        assertTrue(ids.contains(ReminderId.MEAL_BREAKFAST))
        assertTrue(ids.contains(ReminderId.WORKOUT))
    }

    @Test
    fun planReturnsEmptyWhenMasterOff() {
        val now = Instant.now()
        val config = RemindersConfig(
            masterEnabled = false,
            breakfast = SingleReminderConfig(ReminderId.MEAL_BREAKFAST, true, LocalTime.of(8, 30), DayOfWeek.values().toSet())
        )
        val plan = planReminders(config, now, utcZone)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun navTargetConsumedOnce() {
        val holder = ReminderNavTargetHolder()
        assertNull(holder.consume())

        val target = ReminderNavTarget(type = ReminderNavTargetType.MEAL, mealName = "LUNCH")
        holder.setTarget(target)

        val first = holder.consume()
        assertNotNull(first)
        assertEquals(ReminderNavTargetType.MEAL, first?.type)
        assertEquals("LUNCH", first?.mealName)

        val second = holder.consume()
        assertNull("Subsequent consume must return null", second)
    }

    @Test
    fun navTargetNotReplayedAfterRecreate() {
        val holder = ReminderNavTargetHolder()
        holder.setTarget(ReminderNavTarget(type = ReminderNavTargetType.WORKOUT))

        // Activity reads & consumes target on initial create
        val consumed = holder.consume()
        assertEquals(ReminderNavTargetType.WORKOUT, consumed?.type)

        // Activity recreated (savedInstanceState != null) -> does not set target again
        assertNull("Target must be null on recreated screen", holder.target.value)
    }
}
