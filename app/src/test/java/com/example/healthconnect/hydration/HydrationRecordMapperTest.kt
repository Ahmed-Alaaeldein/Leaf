package com.example.healthconnect.hydration

import com.example.healthconnect.hydration.domain.HydrationRecordHealthConnectAdapter
import com.example.healthconnect.hydration.domain.HydrationRecordMapper
import com.example.hydration.data.WaterLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class HydrationRecordMapperTest {

    private val nyZone = ZoneId.of("America/New_York")

    @Test
    fun `maps same-local-date entry using loggedAt and builds Health Connect HydrationRecord`() {
        val date = LocalDate.of(2026, 12, 10)
        val loggedZdt = ZonedDateTime.of(date, LocalTime.of(14, 22, 15), nyZone)
        val loggedAt = loggedZdt.toInstant().toEpochMilli()
        val entry = WaterLogEntity(
            id = 42L,
            date = date.toEpochDay(),
            amountMl = 350,
            loggedAt = loggedAt,
            label = "Bottle"
        )

        val mapped = HydrationRecordMapper.map(entry, nyZone)
        val writeMs = 1_765_400_000_000L
        val record = HydrationRecordHealthConnectAdapter.toHealthConnectRecord(mapped, writeMs)

        assertEquals("fit_water_42", mapped.clientRecordId)
        assertEquals("fit_water_42", record.metadata.clientRecordId)
        assertEquals(writeMs, record.metadata.clientRecordVersion)
        assertEquals(Instant.ofEpochMilli(loggedAt), record.startTime)
        assertEquals(Instant.ofEpochMilli(loggedAt).plusSeconds(1), record.endTime)
        assertEquals(ZoneOffset.ofHours(-5), record.startZoneOffset)
        assertEquals(ZoneOffset.ofHours(-5), record.endZoneOffset)
        assertEquals(350.0, record.volume.inMilliliters, 1e-6)
        assertEquals(0.35, record.volume.inLiters, 1e-6)
    }

    @Test
    fun `backdated or missing loggedAt uses noon local time on entry date with zone rules offset`() {
        val pastDate = LocalDate.of(2026, 7, 15) // EDT (-04:00)
        val loggedLater = ZonedDateTime.of(2026, 12, 10, 9, 0, 0, 0, nyZone).toInstant().toEpochMilli()

        val backdated = WaterLogEntity(
            id = 7L,
            date = pastDate.toEpochDay(),
            amountMl = 500,
            loggedAt = loggedLater
        )
        val noTimestamp = WaterLogEntity(
            id = 8L,
            date = pastDate.toEpochDay(),
            amountMl = 250,
            loggedAt = 0L
        )

        val mappedBackdated = HydrationRecordMapper.map(backdated, nyZone)
        val mappedNoTs = HydrationRecordMapper.map(noTimestamp, nyZone)

        val expectedNoon = ZonedDateTime.of(pastDate, LocalTime.NOON, nyZone).toInstant()
        assertEquals(expectedNoon, mappedBackdated.startTime)
        assertEquals(expectedNoon.plusSeconds(1), mappedBackdated.endTime)
        assertEquals(ZoneOffset.ofHours(-4), mappedBackdated.startZoneOffset)
        assertEquals(ZoneOffset.ofHours(-4), mappedBackdated.endZoneOffset)

        assertEquals(expectedNoon, mappedNoTs.startTime)
        assertEquals(expectedNoon.plusSeconds(1), mappedNoTs.endTime)
    }

    @Test
    fun `local date check respects zoneId rather than UTC when loggedAt crosses UTC midnight`() {
        // 2026-12-10T02:00:00Z is 2026-12-09 21:00:00 in America/New_York
        val instant = Instant.parse("2026-12-10T02:00:00Z")
        val nyLocalDate = LocalDate.of(2026, 12, 9)
        val utcDate = LocalDate.of(2026, 12, 10)

        val matchingNyEntry = WaterLogEntity(
            id = 11L,
            date = nyLocalDate.toEpochDay(),
            amountMl = 300,
            loggedAt = instant.toEpochMilli()
        )
        val mismatchedNyEntry = WaterLogEntity(
            id = 12L,
            date = utcDate.toEpochDay(),
            amountMl = 300,
            loggedAt = instant.toEpochMilli()
        )

        val mappedMatching = HydrationRecordMapper.map(matchingNyEntry, nyZone)
        val mappedMismatched = HydrationRecordMapper.map(mismatchedNyEntry, nyZone)

        assertEquals(instant, mappedMatching.startTime)
        assertEquals(ZonedDateTime.of(utcDate, LocalTime.NOON, nyZone).toInstant(), mappedMismatched.startTime)
    }

    @Test
    fun `contentHash changes on amount, time, or offset changes and ignores label`() {
        val date = LocalDate.of(2026, 12, 10)
        val loggedAt = ZonedDateTime.of(date, LocalTime.of(10, 0), nyZone).toInstant().toEpochMilli()
        val base = WaterLogEntity(id = 1L, date = date.toEpochDay(), amountMl = 250, loggedAt = loggedAt, label = "Glass")

        val baseMapped = HydrationRecordMapper.map(base, nyZone)
        val labelChanged = HydrationRecordMapper.map(base.copy(label = "Mug"), nyZone)
        val amountChanged = HydrationRecordMapper.map(base.copy(amountMl = 300), nyZone)
        val timeChanged = HydrationRecordMapper.map(base.copy(loggedAt = loggedAt + 60_000L), nyZone)
        val zoneChanged = HydrationRecordMapper.map(base, ZoneOffset.UTC)

        assertEquals(baseMapped.contentHash, labelChanged.contentHash)
        assertNotEquals(baseMapped.contentHash, amountChanged.contentHash)
        assertNotEquals(baseMapped.contentHash, timeChanged.contentHash)
        assertNotEquals(baseMapped.contentHash, zoneChanged.contentHash)
    }

    @Test
    fun `adapter rejects non-positive version or non-positive amountMl`() {
        val valid = HydrationRecordMapper.map(
            WaterLogEntity(id = 1L, date = LocalDate.of(2026, 12, 10).toEpochDay(), amountMl = 200, loggedAt = 0L),
            ZoneOffset.UTC
        )
        assertThrows(IllegalArgumentException::class.java) {
            HydrationRecordHealthConnectAdapter.toHealthConnectRecord(valid, clientRecordVersionMs = 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HydrationRecordHealthConnectAdapter.toHealthConnectRecord(valid.copy(amountMl = 0), clientRecordVersionMs = 1L)
        }
    }
}
