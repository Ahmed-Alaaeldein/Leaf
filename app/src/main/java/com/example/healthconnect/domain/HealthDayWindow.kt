package com.example.healthconnect.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HealthDayWindow(
    val dayStart: Instant,
    val nextDayStart: Instant,
    val windowEnd: Instant,
    val isCompleteDay: Boolean,
    val todayEpochDay: Long
)

object HealthDayCacheSupport {
    const val TODAY_TTL_MILLIS = 60_000L
    const val PAST_DAY_TTL_MILLIS = 10 * 60_000L

    fun computeDayWindow(
        epochDay: Long,
        now: Instant,
        zone: ZoneId
    ): HealthDayWindow {
        val targetDate = LocalDate.ofEpochDay(epochDay)
        val dayStart = targetDate.atStartOfDay(zone).toInstant()
        val nextDayStart = targetDate.plusDays(1).atStartOfDay(zone).toInstant()
        val windowEnd = if (now.isBefore(nextDayStart)) now else nextDayStart
        val isCompleteDay = windowEnd == nextDayStart
        val todayEpochDay = LocalDate.ofInstant(now, zone).toEpochDay()
        return HealthDayWindow(
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            windowEnd = windowEnd,
            isCompleteDay = isCompleteDay,
            todayEpochDay = todayEpochDay
        )
    }

    fun isCacheEntryFresh(
        cachedAt: Instant,
        complete: Boolean,
        epochDay: Long,
        now: Instant,
        todayEpochDay: Long,
        todayTtlMillis: Long = TODAY_TTL_MILLIS,
        pastDayTtlMillis: Long = PAST_DAY_TTL_MILLIS
    ): Boolean {
        val effectiveTtlMillis = if (complete && epochDay < todayEpochDay) {
            pastDayTtlMillis
        } else {
            todayTtlMillis
        }
        return Duration.between(cachedAt, now).toMillis() < effectiveTtlMillis
    }
}
