package com.example.reminders.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class RemindersCodecTest {

    @Test
    fun encodeDecodeRoundTripPreservesAll() {
        val original = RemindersConfig(
            masterEnabled = true,
            breakfast = SingleReminderConfig(ReminderId.MEAL_BREAKFAST, true, LocalTime.of(7, 45), DayOfWeek.values().toSet()),
            lunch = SingleReminderConfig(ReminderId.MEAL_LUNCH, false, LocalTime.of(12, 15), DayOfWeek.values().toSet()),
            dinner = SingleReminderConfig(ReminderId.MEAL_DINNER, true, LocalTime.of(20, 0), DayOfWeek.values().toSet()),
            snack = SingleReminderConfig(ReminderId.MEAL_SNACK, false, LocalTime.of(15, 30), DayOfWeek.values().toSet()),
            weighIn = SingleReminderConfig(ReminderId.WEIGH_IN, true, LocalTime.of(7, 0), setOf(DayOfWeek.SUNDAY)),
            workout = SingleReminderConfig(ReminderId.WORKOUT, true, LocalTime.of(17, 30), setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
        )

        val encoded = RemindersCodec.encode(original)
        val decoded = RemindersCodec.decode(encoded)

        assertEquals(original.masterEnabled, decoded.masterEnabled)
        assertEquals(original.breakfast, decoded.breakfast)
        assertEquals(original.lunch, decoded.lunch)
        assertEquals(original.dinner, decoded.dinner)
        assertEquals(original.snack, decoded.snack)
        assertEquals(original.weighIn, decoded.weighIn)
        assertEquals(original.workout, decoded.workout)
    }

    @Test
    fun decodeCorruptTimeFallsBackToDefault() {
        val default = RemindersConfig()
        // Invalid hour 25:99, missing colon, negative numbers
        val corrupted = "v1|master=1|B=1,25:99|L=1,invalid|D=1,-05:30"
        val decoded = RemindersCodec.decode(corrupted)

        assertTrue(decoded.masterEnabled)
        assertTrue(decoded.breakfast.enabled)
        assertEquals(default.breakfast.time, decoded.breakfast.time)
        assertEquals(default.lunch.time, decoded.lunch.time)
        assertEquals(default.dinner.time, decoded.dinner.time)
    }

    @Test
    fun decodeInvalidWeekdaysFallsBackToDefault() {
        val default = RemindersConfig()
        // Day 8, 0, -1, foo
        val corrupted = "v1|master=1|W=1,08:00,99|WO=1,18:00,0.8.-1.abc"
        val decoded = RemindersCodec.decode(corrupted)

        assertTrue(decoded.weighIn.enabled)
        assertEquals(setOf(DayOfWeek.MONDAY), decoded.weighIn.days)
        assertTrue(decoded.workout.enabled)
        // Invalid weekdays filtered out; fallback to default if empty
        assertEquals(default.workout.days, decoded.workout.days)
    }

    @Test
    fun decodeMissingFieldsFallsBackToDefaults() {
        val default = RemindersConfig()
        val partial = "v1|master=1|B=1,09:00"
        val decoded = RemindersCodec.decode(partial)

        assertTrue(decoded.masterEnabled)
        assertTrue(decoded.breakfast.enabled)
        assertEquals(LocalTime.of(9, 0), decoded.breakfast.time)
        // All other fields remain default
        assertEquals(default.lunch, decoded.lunch)
        assertEquals(default.dinner, decoded.dinner)
        assertEquals(default.snack, decoded.snack)
        assertEquals(default.weighIn, decoded.weighIn)
        assertEquals(default.workout, decoded.workout)
    }

    @Test
    fun decodeUnknownVersionFallsBackToDefaults() {
        val unknownVersion = "v99|master=1|B=1,07:00"
        val decoded = RemindersCodec.decode(unknownVersion)
        // Still decodes recognized key/value pairs safely
        assertTrue(decoded.masterEnabled)
        assertEquals(LocalTime.of(7, 0), decoded.breakfast.time)
    }

    @Test
    fun decodeEmptyStringFallsBackToDefaults() {
        val default = RemindersConfig()
        assertEquals(default, RemindersCodec.decode(null))
        assertEquals(default, RemindersCodec.decode(""))
        assertEquals(default, RemindersCodec.decode("   "))
    }

    @Test
    fun decodeExtraPipesSurvivesWithDefaults() {
        val corrupted = "|||v1||master=1|||B=1,08:30||||garbage_token=xyz|||"
        val decoded = RemindersCodec.decode(corrupted)
        assertTrue(decoded.masterEnabled)
        assertTrue(decoded.breakfast.enabled)
        assertEquals(LocalTime.of(8, 30), decoded.breakfast.time)
    }
}
