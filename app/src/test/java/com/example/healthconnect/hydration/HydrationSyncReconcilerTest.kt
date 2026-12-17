package com.example.healthconnect.hydration

import com.example.healthconnect.hydration.domain.HydrationRecordMapper
import com.example.healthconnect.hydration.domain.HydrationSyncConstants
import com.example.healthconnect.hydration.domain.HydrationSyncReconciler
import com.example.healthconnect.hydration.domain.HydrationSyncState
import com.example.healthconnect.hydration.domain.MappedHydrationRecord
import com.example.hydration.data.WaterLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

class HydrationSyncReconcilerTest {

    private val today = LocalDate.of(2026, 12, 13)
    private val todayEpochDay = today.toEpochDay()

    private fun makeMapped(
        entryId: Long,
        epochDay: Long = todayEpochDay,
        amountMl: Int = 250
    ): MappedHydrationRecord {
        val loggedAt = ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(12, 0), ZoneOffset.UTC)
            .toInstant().toEpochMilli()
        val entry = WaterLogEntity(
            id = entryId,
            date = epochDay,
            amountMl = amountMl,
            loggedAt = loggedAt
        )
        return HydrationRecordMapper.map(entry, ZoneOffset.UTC)
    }

    @Test
    fun `reconciles new, edited, pending, deleted, and unchanged entries`() {
        val rNew = makeMapped(entryId = 1L)
        val rEdited = makeMapped(entryId = 2L, amountMl = 500)
        val rUnchanged = makeMapped(entryId = 3L)
        val rPendingRetry = makeMapped(entryId = 5L)

        val syncStates = listOf(
            HydrationSyncState(
                entryId = 2L,
                clientRecordId = "fit_water_2",
                entryEpochDay = todayEpochDay,
                contentHash = makeMapped(entryId = 2L, amountMl = 250).contentHash,
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            ),
            HydrationSyncState(
                entryId = 3L,
                clientRecordId = "fit_water_3",
                entryEpochDay = todayEpochDay,
                contentHash = rUnchanged.contentHash,
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            ),
            HydrationSyncState(
                entryId = 4L,
                clientRecordId = "fit_water_4",
                entryEpochDay = todayEpochDay - 1L,
                contentHash = "old_hash",
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            ),
            HydrationSyncState(
                entryId = 5L,
                clientRecordId = "fit_water_5",
                entryEpochDay = todayEpochDay,
                contentHash = rPendingRetry.contentHash,
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = true
            )
        )

        val nowMs = 1_765_500_000_000L
        val plan = HydrationSyncReconciler.reconcile(
            inScopeEntries = listOf(rNew, rEdited, rUnchanged, rPendingRetry),
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = nowMs
        )

        assertEquals(listOf(1L, 2L, 5L), plan.toUpsert.map { it.record.entryId })
        assertTrue(plan.toUpsert.all { it.clientRecordVersionMs == nowMs })
        assertEquals(listOf(4L), plan.toDelete.map { it.entryId })
        assertEquals(listOf(3L), plan.unchanged.map { it.entryId })
    }

    @Test
    fun `respects 30-day rolling scope and leaves entries older than 30 days untouched`() {
        val boundaryInScope = makeMapped(entryId = 10L, epochDay = todayEpochDay - HydrationSyncConstants.SYNC_WINDOW_DAYS)
        val outOfScope = makeMapped(entryId = 11L, epochDay = todayEpochDay - 31L)

        val syncStates = listOf(
            HydrationSyncState(
                entryId = 12L,
                clientRecordId = "fit_water_12",
                entryEpochDay = todayEpochDay - 31L,
                contentHash = "hash_12",
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            )
        )

        val plan = HydrationSyncReconciler.reconcile(
            inScopeEntries = listOf(boundaryInScope, outOfScope),
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = 1_765_500_000_000L
        )

        assertEquals(listOf(10L), plan.toUpsert.map { it.record.entryId })
        assertTrue(plan.toDelete.isEmpty())
        assertTrue(plan.unchanged.isEmpty())
    }

    @Test
    fun `nextVersionMs clamps strictly above previousVersionMs on clock skew`() {
        assertEquals(1_000L, HydrationSyncReconciler.nextVersionMs(previousVersionMs = 0L, nowEpochMs = 1_000L))
        assertEquals(1_001L, HydrationSyncReconciler.nextVersionMs(previousVersionMs = 1_000L, nowEpochMs = 1_000L))
        assertEquals(1_001L, HydrationSyncReconciler.nextVersionMs(previousVersionMs = 1_000L, nowEpochMs = 500L))
        assertEquals(2_000L, HydrationSyncReconciler.nextVersionMs(previousVersionMs = 1_000L, nowEpochMs = 2_000L))
    }

    @Test
    fun `state transitions mark pending appropriately on failure and clear pending on success`() {
        val record = makeMapped(entryId = 99L)
        val failNew = HydrationSyncReconciler.stateAfterUpsertFailure(record, previousState = null)
        assertTrue(failNew.pending)
        assertEquals(0L, failNew.lastWrittenVersionMs)
        assertEquals("", failNew.contentHash)

        val success = HydrationSyncReconciler.stateAfterUpsertSuccess(
            record = record,
            writtenVersionMs = 1_765_500_000_000L,
            syncedAtMs = 1_765_500_000_000L
        )
        assertFalse(success.pending)
        assertEquals(record.contentHash, success.contentHash)
        assertEquals(1_765_500_000_000L, success.lastWrittenVersionMs)

        val failExisting = HydrationSyncReconciler.stateAfterUpsertFailure(record, previousState = success)
        assertTrue(failExisting.pending)
        assertEquals(success.contentHash, failExisting.contentHash)
        assertEquals(success.lastWrittenVersionMs, failExisting.lastWrittenVersionMs)

        val failDelete = HydrationSyncReconciler.stateAfterDeleteFailure(success)
        assertTrue(failDelete.pending)
    }
}
