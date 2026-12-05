package com.example.reminders.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unique identifiers for individual local reminders.
 */
enum class ReminderId(
    val requestCode: Int,
    val defaultHour: Int,
    val defaultMinute: Int,
    val defaultDays: Set<DayOfWeek>
) {
    MEAL_BREAKFAST(
        requestCode = 3001,
        defaultHour = 8,
        defaultMinute = 30,
        defaultDays = DayOfWeek.values().toSet()
    ),
    MEAL_LUNCH(
        requestCode = 3002,
        defaultHour = 13,
        defaultMinute = 30,
        defaultDays = DayOfWeek.values().toSet()
    ),
    MEAL_DINNER(
        requestCode = 3003,
        defaultHour = 19,
        defaultMinute = 30,
        defaultDays = DayOfWeek.values().toSet()
    ),
    MEAL_SNACK(
        requestCode = 3004,
        defaultHour = 16,
        defaultMinute = 30,
        defaultDays = DayOfWeek.values().toSet()
    ),
    WEIGH_IN(
        requestCode = 3005,
        defaultHour = 8,
        defaultMinute = 0,
        defaultDays = setOf(DayOfWeek.MONDAY)
    ),
    WORKOUT(
        requestCode = 3006,
        defaultHour = 18,
        defaultMinute = 0,
        defaultDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
    );

    companion object {
        fun fromRequestCode(code: Int): ReminderId? =
            values().firstOrNull { it.requestCode == code }
    }
}

object ReminderConstants {
    const val REQUEST_CODE_MEAL_BREAKFAST = 3001
    const val REQUEST_CODE_MEAL_LUNCH = 3002
    const val REQUEST_CODE_MEAL_DINNER = 3003
    const val REQUEST_CODE_MEAL_SNACK = 3004
    const val REQUEST_CODE_WEIGH_IN = 3005
    const val REQUEST_CODE_WORKOUT = 3006

    val ALL_REQUEST_CODES = listOf(
        REQUEST_CODE_MEAL_BREAKFAST,
        REQUEST_CODE_MEAL_LUNCH,
        REQUEST_CODE_MEAL_DINNER,
        REQUEST_CODE_MEAL_SNACK,
        REQUEST_CODE_WEIGH_IN,
        REQUEST_CODE_WORKOUT
    )

    const val CHANNEL_ID_MEALS = "channel_reminders_meals"
    const val CHANNEL_ID_WEIGH_IN = "channel_reminders_weigh_in"
    const val CHANNEL_ID_WORKOUTS = "channel_reminders_workouts"

    const val NOTIF_ID_MEALS = 3101
    const val NOTIF_ID_WEIGH_IN = 3102
    const val NOTIF_ID_WORKOUTS = 3103

    const val EXTRA_REMINDER_ID = "com.example.reminders.EXTRA_REMINDER_ID"
    const val EXTRA_NAV_TARGET = "com.example.reminders.EXTRA_NAV_TARGET"
    const val EXTRA_MEAL_NAME = "com.example.reminders.EXTRA_MEAL_NAME"
}

data class SingleReminderConfig(
    val id: ReminderId,
    val enabled: Boolean,
    val time: LocalTime,
    val days: Set<DayOfWeek>
)

data class RemindersConfig(
    val masterEnabled: Boolean = false,
    val breakfast: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.MEAL_BREAKFAST,
        enabled = false,
        time = LocalTime.of(ReminderId.MEAL_BREAKFAST.defaultHour, ReminderId.MEAL_BREAKFAST.defaultMinute),
        days = ReminderId.MEAL_BREAKFAST.defaultDays
    ),
    val lunch: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.MEAL_LUNCH,
        enabled = false,
        time = LocalTime.of(ReminderId.MEAL_LUNCH.defaultHour, ReminderId.MEAL_LUNCH.defaultMinute),
        days = ReminderId.MEAL_LUNCH.defaultDays
    ),
    val dinner: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.MEAL_DINNER,
        enabled = false,
        time = LocalTime.of(ReminderId.MEAL_DINNER.defaultHour, ReminderId.MEAL_DINNER.defaultMinute),
        days = ReminderId.MEAL_DINNER.defaultDays
    ),
    val snack: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.MEAL_SNACK,
        enabled = false,
        time = LocalTime.of(ReminderId.MEAL_SNACK.defaultHour, ReminderId.MEAL_SNACK.defaultMinute),
        days = ReminderId.MEAL_SNACK.defaultDays
    ),
    val weighIn: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.WEIGH_IN,
        enabled = false,
        time = LocalTime.of(ReminderId.WEIGH_IN.defaultHour, ReminderId.WEIGH_IN.defaultMinute),
        days = ReminderId.WEIGH_IN.defaultDays
    ),
    val workout: SingleReminderConfig = SingleReminderConfig(
        id = ReminderId.WORKOUT,
        enabled = false,
        time = LocalTime.of(ReminderId.WORKOUT.defaultHour, ReminderId.WORKOUT.defaultMinute),
        days = ReminderId.WORKOUT.defaultDays
    )
) {
    fun allReminders(): List<SingleReminderConfig> =
        listOf(breakfast, lunch, dinner, snack, weighIn, workout)

    fun get(id: ReminderId): SingleReminderConfig = when (id) {
        ReminderId.MEAL_BREAKFAST -> breakfast
        ReminderId.MEAL_LUNCH -> lunch
        ReminderId.MEAL_DINNER -> dinner
        ReminderId.MEAL_SNACK -> snack
        ReminderId.WEIGH_IN -> weighIn
        ReminderId.WORKOUT -> workout
    }

    fun update(id: ReminderId, block: (SingleReminderConfig) -> SingleReminderConfig): RemindersConfig {
        return when (id) {
            ReminderId.MEAL_BREAKFAST -> copy(breakfast = block(breakfast))
            ReminderId.MEAL_LUNCH -> copy(lunch = block(lunch))
            ReminderId.MEAL_DINNER -> copy(dinner = block(dinner))
            ReminderId.MEAL_SNACK -> copy(snack = block(snack))
            ReminderId.WEIGH_IN -> copy(weighIn = block(weighIn))
            ReminderId.WORKOUT -> copy(workout = block(workout))
        }
    }
}

/**
 * Pure-Kotlin serialization for RemindersConfig.
 * Survives corrupt input, invalid numbers, extra/missing delimiters, and unknown versions.
 */
object RemindersCodec {
    private const val PREFIX = "v1"

    fun encode(config: RemindersConfig): String {
        fun formatDays(days: Set<DayOfWeek>): String =
            days.sortedBy { it.value }.joinToString(".") { it.value.toString() }

        fun formatTime(time: LocalTime): String =
            String.format(Locale.US, "%02d:%02d", time.hour, time.minute)

        return buildString {
            append(PREFIX)
            append("|master=").append(if (config.masterEnabled) "1" else "0")
            append("|B=").append(if (config.breakfast.enabled) "1" else "0").append(",").append(formatTime(config.breakfast.time))
            append("|L=").append(if (config.lunch.enabled) "1" else "0").append(",").append(formatTime(config.lunch.time))
            append("|D=").append(if (config.dinner.enabled) "1" else "0").append(",").append(formatTime(config.dinner.time))
            append("|S=").append(if (config.snack.enabled) "1" else "0").append(",").append(formatTime(config.snack.time))
            append("|W=").append(if (config.weighIn.enabled) "1" else "0").append(",").append(formatTime(config.weighIn.time))
                .append(",").append(config.weighIn.days.firstOrNull()?.value ?: DayOfWeek.MONDAY.value)
            append("|WO=").append(if (config.workout.enabled) "1" else "0").append(",").append(formatTime(config.workout.time))
                .append(",").append(formatDays(config.workout.days))
        }
    }

    fun decode(raw: String?): RemindersConfig {
        val default = RemindersConfig()
        if (raw.isNullOrBlank()) return default

        val tokens = raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return default

        var master = default.masterEnabled
        var breakfast = default.breakfast
        var lunch = default.lunch
        var dinner = default.dinner
        var snack = default.snack
        var weighIn = default.weighIn
        var workout = default.workout

        for (token in tokens) {
            val eqIdx = token.indexOf('=')
            if (eqIdx <= 0 || eqIdx >= token.length - 1) continue
            val key = token.substring(0, eqIdx)
            val value = token.substring(eqIdx + 1)

            when (key) {
                "master" -> {
                    master = parseBooleanSafe(value, default.masterEnabled)
                }
                "B" -> {
                    breakfast = parseDailyReminder(value, ReminderId.MEAL_BREAKFAST, default.breakfast)
                }
                "L" -> {
                    lunch = parseDailyReminder(value, ReminderId.MEAL_LUNCH, default.lunch)
                }
                "D" -> {
                    dinner = parseDailyReminder(value, ReminderId.MEAL_DINNER, default.dinner)
                }
                "S" -> {
                    snack = parseDailyReminder(value, ReminderId.MEAL_SNACK, default.snack)
                }
                "W" -> {
                    weighIn = parseWeighInReminder(value, default.weighIn)
                }
                "WO" -> {
                    workout = parseWorkoutReminder(value, default.workout)
                }
            }
        }

        return RemindersConfig(
            masterEnabled = master,
            breakfast = breakfast,
            lunch = lunch,
            dinner = dinner,
            snack = snack,
            weighIn = weighIn,
            workout = workout
        )
    }

    private fun parseBooleanSafe(value: String, default: Boolean): Boolean {
        return when (value.trim()) {
            "1", "true" -> true
            "0", "false" -> false
            else -> default
        }
    }

    private fun parseTimeSafe(raw: String, default: LocalTime): LocalTime {
        return try {
            val parts = raw.split(":")
            if (parts.size != 2) return default
            val h = parts[0].trim().toIntOrNull() ?: return default
            val m = parts[1].trim().toIntOrNull() ?: return default
            if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else default
        } catch (_: Exception) {
            default
        }
    }

    private fun parseDailyReminder(
        raw: String,
        id: ReminderId,
        default: SingleReminderConfig
    ): SingleReminderConfig {
        return try {
            val parts = raw.split(",")
            val enabled = parseBooleanSafe(parts.getOrNull(0) ?: "", default.enabled)
            val time = parseTimeSafe(parts.getOrNull(1) ?: "", default.time)
            SingleReminderConfig(
                id = id,
                enabled = enabled,
                time = time,
                days = id.defaultDays
            )
        } catch (_: Exception) {
            default
        }
    }

    private fun parseWeighInReminder(
        raw: String,
        default: SingleReminderConfig
    ): SingleReminderConfig {
        return try {
            val parts = raw.split(",")
            val enabled = parseBooleanSafe(parts.getOrNull(0) ?: "", default.enabled)
            val time = parseTimeSafe(parts.getOrNull(1) ?: "", default.time)
            val dayInt = parts.getOrNull(2)?.trim()?.toIntOrNull()
            val day = if (dayInt != null && dayInt in 1..7) DayOfWeek.of(dayInt) else DayOfWeek.MONDAY
            SingleReminderConfig(
                id = ReminderId.WEIGH_IN,
                enabled = enabled,
                time = time,
                days = setOf(day)
            )
        } catch (_: Exception) {
            default
        }
    }

    private fun parseWorkoutReminder(
        raw: String,
        default: SingleReminderConfig
    ): SingleReminderConfig {
        return try {
            val parts = raw.split(",")
            val enabled = parseBooleanSafe(parts.getOrNull(0) ?: "", default.enabled)
            val time = parseTimeSafe(parts.getOrNull(1) ?: "", default.time)
            val daysRaw = parts.getOrNull(2)?.trim()
            val parsedDays = if (!daysRaw.isNullOrEmpty()) {
                val valid = daysRaw.split(".")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..7 }
                    .map { DayOfWeek.of(it) }
                    .toSet()
                if (valid.isNotEmpty()) valid else default.days
            } else {
                default.days
            }
            SingleReminderConfig(
                id = ReminderId.WORKOUT,
                enabled = enabled,
                time = time,
                days = parsedDays
            )
        } catch (_: Exception) {
            default
        }
    }
}

/**
 * Calculates next trigger instant strictly strictly after `now`.
 * Safely resolves DST spring-forward gaps (resolves to transition instant)
 * and fall-back overlaps (earlier offset).
 */
fun nextTrigger(
    now: Instant,
    zone: ZoneId,
    time: LocalTime,
    days: Set<DayOfWeek>
): Instant? {
    if (days.isEmpty()) return null

    val zonedDateTimeNow = now.atZone(zone)
    val startDate = zonedDateTimeNow.toLocalDate()
    val rules = zone.rules

    for (offset in 0L..14L) {
        val candidateDate = startDate.plusDays(offset)
        if (candidateDate.dayOfWeek in days) {
            val ldt = LocalDateTime.of(candidateDate, time)
            val transition = rules.getTransition(ldt)
            val candidateInstant = if (transition != null && transition.isGap) {
                // Gap (spring forward, e.g. 02:00 -> 03:00): the skipped time jumps directly to next valid instant
                transition.instant
            } else {
                // Normal or overlap (fall back): ZonedDateTime.of selects the earlier valid offset on overlap
                ZonedDateTime.of(ldt, zone).toInstant()
            }

            if (candidateInstant.isAfter(now)) {
                return candidateInstant
            }
        }
    }
    return null
}

data class ReminderScheduleItem(
    val id: ReminderId,
    val triggerInstant: Instant
)

fun planReminders(
    config: RemindersConfig,
    now: Instant,
    zone: ZoneId
): List<ReminderScheduleItem> {
    if (!config.masterEnabled) return emptyList()

    return config.allReminders()
        .filter { it.enabled }
        .mapNotNull { reminder ->
            val trigger = nextTrigger(now, zone, reminder.time, reminder.days)
            if (trigger != null) {
                ReminderScheduleItem(reminder.id, trigger)
            } else null
        }
}

enum class ReminderNavTargetType {
    MEAL,
    WEIGH_IN,
    WORKOUT,
    DIARY,
    FOODS,
    PROFILE
}

data class ReminderNavTarget(
    val type: ReminderNavTargetType,
    val mealName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Thread-safe navigation target holder consumed exactly once by the UI.
 */
class ReminderNavTargetHolder {
    private val _target = MutableStateFlow<ReminderNavTarget?>(null)
    val target: StateFlow<ReminderNavTarget?> = _target.asStateFlow()

    fun setTarget(target: ReminderNavTarget) {
        _target.value = target
    }

    fun consume(): ReminderNavTarget? {
        val current = _target.value
        _target.value = null
        return current
    }
}
