package com.example.healthconnect.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class HealthDayWindowTest {

    @Test
    fun midnightWindowUsesZonedDayBounds() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 4, 10)
        val now = date.atTime(14, 30).atZone(zone).toInstant()

        val window = HealthDayCacheSupport.computeDayWindow(date.toEpochDay(), now, zone)
        assertEquals(date.atStartOfDay(zone).toInstant(), window.dayStart)
        assertEquals(date.plusDays(1).atStartOfDay(zone).toInstant(), window.nextDayStart)
        assertEquals(now, window.windowEnd)
        assertFalse(window.isCompleteDay)
        assertEquals(date.toEpochDay(), window.todayEpochDay)
    }

    @Test
    fun dstSpringForwardWindowIs23Hours() {
        val zone = ZoneId.of("America/New_York")
        val springDay = LocalDate.of(2026, 3, 8)
        val now = springDay.plusDays(2).atStartOfDay(zone).toInstant()

        val window = HealthDayCacheSupport.computeDayWindow(springDay.toEpochDay(), now, zone)
        assertEquals(23L, Duration.between(window.dayStart, window.nextDayStart).toHours())
        assertTrue(window.isCompleteDay)
    }

    @Test
    fun dstFallBackWindowIs25Hours() {
        val zone = ZoneId.of("America/New_York")
        val fallDay = LocalDate.of(2026, 11, 1)
        val now = fallDay.plusDays(2).atStartOfDay(zone).toInstant()

        val window = HealthDayCacheSupport.computeDayWindow(fallDay.toEpochDay(), now, zone)
        assertEquals(25L, Duration.between(window.dayStart, window.nextDayStart).toHours())
        assertTrue(window.isCompleteDay)
    }

    @Test
    fun completePastDayUsesTenMinuteTtl() {
        val yesterday = LocalDate.of(2026, 4, 9).toEpochDay()
        val today = LocalDate.of(2026, 4, 10).toEpochDay()
        val cachedAt = Instant.parse("2026-04-10T10:00:00Z")

        assertTrue(
            HealthDayCacheSupport.isCacheEntryFresh(
                cachedAt = cachedAt,
                complete = true,
                epochDay = yesterday,
                now = cachedAt.plusSeconds(599),
                todayEpochDay = today
            )
        )
        assertFalse(
            HealthDayCacheSupport.isCacheEntryFresh(
                cachedAt = cachedAt,
                complete = true,
                epochDay = yesterday,
                now = cachedAt.plusSeconds(600),
                todayEpochDay = today
            )
        )
    }

    @Test
    fun incompleteYesterdayUses60sTtl() {
        val yesterday = LocalDate.of(2026, 4, 9).toEpochDay()
        val today = LocalDate.of(2026, 4, 10).toEpochDay()
        val cachedAt = Instant.parse("2026-04-09T23:55:00Z")

        assertFalse(
            HealthDayCacheSupport.isCacheEntryFresh(
                cachedAt = cachedAt,
                complete = false,
                epochDay = yesterday,
                now = Instant.parse("2026-04-10T00:01:00Z"),
                todayEpochDay = today
            )
        )
    }

    @Test
    fun todayWindowUses60sTtl() {
        val today = LocalDate.of(2026, 4, 10).toEpochDay()
        val cachedAt = Instant.parse("2026-04-10T12:00:00Z")

        assertTrue(
            HealthDayCacheSupport.isCacheEntryFresh(
                cachedAt = cachedAt,
                complete = false,
                epochDay = today,
                now = cachedAt.plusSeconds(59),
                todayEpochDay = today
            )
        )
        assertFalse(
            HealthDayCacheSupport.isCacheEntryFresh(
                cachedAt = cachedAt,
                complete = false,
                epochDay = today,
                now = cachedAt.plusSeconds(60),
                todayEpochDay = today
            )
        )
    }
}
