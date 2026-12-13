package com.example.healthconnect.nutrition

import com.example.backup.data.BackupRestoreEngine
import com.example.backup.domain.BackupArchiveSpec
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase
import com.example.healthconnect.nutrition.domain.MappedNutritionRecord
import com.example.healthconnect.nutrition.domain.NutritionRecordMapper
import com.example.healthconnect.nutrition.domain.NutritionSyncConstants
import com.example.healthconnect.nutrition.domain.NutritionSyncReconciler
import com.example.healthconnect.nutrition.domain.NutritionSyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

class NutritionSyncReconcilerTest {

    private val today = LocalDate.of(2026, 12, 13)
    private val todayEpochDay = today.toEpochDay()

    private fun makeMapped(
        entryId: Long,
        epochDay: Long = todayEpochDay,
        foodName: String = "Food $entryId",
        kcalPer100g: Double = 200.0,
        grams: Double = 100.0
    ): MappedNutritionRecord {
        val loggedAt = ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(12, 0), ZoneOffset.UTC)
            .toInstant().toEpochMilli()
        val entry = DiaryEntryEntity(
            id = entryId,
            date = epochDay,
            meal = MealType.LUNCH.name,
            foodId = "f_$entryId",
            foodName = foodName,
            grams = grams,
            servingLabel = "g",
            servingAmount = grams,
            loggedAt = loggedAt
        )
        return NutritionRecordMapper.map(entry, mapOf("energy_kcal" to kcalPer100g), MealType.LUNCH, ZoneOffset.UTC)
    }

    @Test
    fun `reconciles new, edited, deleted, and unchanged entries`() {
        val rNew = makeMapped(entryId = 1L)
        val rEdited = makeMapped(entryId = 2L, grams = 200.0)
        val rUnchanged = makeMapped(entryId = 3L)

        val syncStates = listOf(
            NutritionSyncState(
                entryId = 2L,
                clientRecordId = "fit_diary_2",
                entryEpochDay = todayEpochDay,
                contentHash = makeMapped(entryId = 2L, grams = 100.0).contentHash,
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            ),
            NutritionSyncState(
                entryId = 3L,
                clientRecordId = "fit_diary_3",
                entryEpochDay = todayEpochDay,
                contentHash = rUnchanged.contentHash,
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            ),
            NutritionSyncState(
                entryId = 4L,
                clientRecordId = "fit_diary_4",
                entryEpochDay = todayEpochDay - 1L,
                contentHash = "old_hash",
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            )
        )

        val nowMs = 1_765_500_000_000L
        val plan = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(rNew, rEdited, rUnchanged),
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = nowMs
        )

        assertEquals(listOf(1L, 2L), plan.toUpsert.map { it.record.entryId })
        assertEquals(nowMs, plan.toUpsert[0].clientRecordVersionMs)
        assertEquals(nowMs, plan.toUpsert[1].clientRecordVersionMs)
        assertEquals(listOf(4L), plan.toDelete.map { it.entryId })
        assertEquals(listOf(3L), plan.unchanged.map { it.entryId })
    }

    @Test
    fun `respects 30-day rolling scope and leaves entries older than 30 days untouched`() {
        val boundaryInScope = makeMapped(entryId = 10L, epochDay = todayEpochDay - 30L)
        val outOfScopeDiary = makeMapped(entryId = 11L, epochDay = todayEpochDay - 31L)

        val syncStates = listOf(
            // Aged-out synced entry (31 days ago) no longer passed in inScopeEntries
            NutritionSyncState(
                entryId = 12L,
                clientRecordId = "fit_diary_12",
                entryEpochDay = todayEpochDay - 31L,
                contentHash = "hash_12",
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            )
        )

        val plan = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(boundaryInScope, outOfScopeDiary),
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = 1_765_500_000_000L
        )

        assertEquals(listOf(10L), plan.toUpsert.map { it.record.entryId })
        assertTrue(plan.toDelete.isEmpty())
        assertTrue(plan.unchanged.isEmpty())
    }

    @Test
    fun `handles restored backup with different rows and id reuse with different content`() {
        val preRestore1 = makeMapped(entryId = 1L, foodName = "Banana")
        val preRestore2 = makeMapped(entryId = 2L, foodName = "Yogurt")
        val preRestore3 = makeMapped(entryId = 3L, foodName = "Oats")

        val existingSync = listOf(
            NutritionSyncReconciler.stateAfterUpsertSuccess(preRestore1, 1_765_000_000_000L, 1_765_000_000_000L),
            NutritionSyncReconciler.stateAfterUpsertSuccess(preRestore2, 1_765_000_000_000L, 1_765_000_000_000L),
            NutritionSyncReconciler.stateAfterUpsertSuccess(preRestore3, 1_765_000_000_000L, 1_765_000_000_000L)
        )

        // Restored backup: id 1 identical, id 2 reused for Steak, id 3 removed, id 50 added
        val restored1 = makeMapped(entryId = 1L, foodName = "Banana")
        val restored2Reused = makeMapped(entryId = 2L, foodName = "Ribeye Steak", kcalPer100g = 291.0)
        val restored50 = makeMapped(entryId = 50L, foodName = "Salmon")

        val nowMs = 1_765_600_000_000L
        val plan = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(restored1, restored2Reused, restored50),
            syncStates = existingSync,
            todayEpochDay = todayEpochDay,
            nowEpochMs = nowMs
        )

        assertEquals(listOf(2L, 50L), plan.toUpsert.map { it.record.entryId })
        assertTrue(plan.toUpsert[0].clientRecordVersionMs > 1_765_000_000_000L)
        assertEquals(listOf(3L), plan.toDelete.map { it.entryId })
        assertEquals(listOf(1L), plan.unchanged.map { it.entryId })
    }

    @Test
    fun `failed write stays pending and retries on next reconcile`() {
        val newEntry = makeMapped(entryId = 20L)
        val editedEntryOld = makeMapped(entryId = 21L, grams = 100.0)
        val editedEntryNew = makeMapped(entryId = 21L, grams = 150.0)
        val deletedEntryState = NutritionSyncState(
            entryId = 22L,
            clientRecordId = "fit_diary_22",
            entryEpochDay = todayEpochDay,
            contentHash = "old",
            lastWrittenVersionMs = 1_765_000_000_000L,
            lastSyncedAt = 1_765_000_000_000L,
            pending = false
        )

        val failedNewState = NutritionSyncReconciler.stateAfterUpsertFailure(newEntry, previousState = null)
        assertTrue(failedNewState.pending)
        assertEquals(0L, failedNewState.lastWrittenVersionMs)

        val prev21 = NutritionSyncReconciler.stateAfterUpsertSuccess(editedEntryOld, 1_765_000_000_000L, 1_765_000_000_000L)
        val failedEditState = NutritionSyncReconciler.stateAfterUpsertFailure(editedEntryNew, prev21)
        assertTrue(failedEditState.pending)
        assertEquals(prev21.contentHash, failedEditState.contentHash)

        val failedDeleteState = NutritionSyncReconciler.stateAfterDeleteFailure(deletedEntryState)
        assertTrue(failedDeleteState.pending)

        val retryPlan = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(newEntry, editedEntryNew),
            syncStates = listOf(failedNewState, failedEditState, failedDeleteState),
            todayEpochDay = todayEpochDay,
            nowEpochMs = 1_765_700_000_000L
        )

        assertEquals(listOf(20L, 21L), retryPlan.toUpsert.map { it.record.entryId })
        assertEquals(listOf(22L), retryPlan.toDelete.map { it.entryId })
        assertTrue(retryPlan.unchanged.isEmpty())
    }

    @Test
    fun `clientRecordVersion is always strictly increasing even on same-ms or clock rollback`() {
        val entryV1 = makeMapped(entryId = 30L, grams = 100.0)
        val entryV2 = makeMapped(entryId = 30L, grams = 120.0)
        val entryV3 = makeMapped(entryId = 30L, grams = 140.0)

        val t1 = 1_765_800_000_500L
        val state1 = NutritionSyncReconciler.stateAfterUpsertSuccess(entryV1, t1, t1)

        // Same millisecond write
        val planSameMs = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(entryV2),
            syncStates = listOf(state1),
            todayEpochDay = todayEpochDay,
            nowEpochMs = t1
        )
        val v2 = planSameMs.toUpsert.single().clientRecordVersionMs
        assertTrue("Expected v2 > t1 ($v2 vs $t1)", v2 > t1)

        val state2 = NutritionSyncReconciler.stateAfterUpsertSuccess(entryV2, v2, t1)

        // Backward clock skew (nowEpochMs earlier than v2)
        val skewedEarlierMs = t1 - 60_000L
        val planSkewed = NutritionSyncReconciler.reconcile(
            inScopeEntries = listOf(entryV3),
            syncStates = listOf(state2),
            todayEpochDay = todayEpochDay,
            nowEpochMs = skewedEarlierMs
        )
        val v3 = planSkewed.toUpsert.single().clientRecordVersionMs
        assertTrue("Expected v3 > v2 ($v3 vs $v2)", v3 > v2)
    }

    @Test
    fun `backup spec and UserDatabase schema never include health_connect_sync_db`() {
        assertFalse(HealthConnectSyncDatabase.DATABASE_NAME in BackupArchiveSpec.REQUIRED_PAYLOAD_ENTRIES)
        assertFalse("hc_nutrition_sync_state" in BackupArchiveSpec.REQUIRED_PAYLOAD_ENTRIES)

        val root = resolveProjectRoot()
        val userV6Schema = File(root, "app/schemas/com.example.diary.data.UserDatabase/6.json")
        assertTrue("Missing UserDatabase/6.json", userV6Schema.isFile)
        val schemaText = userV6Schema.readText(Charsets.UTF_8)
        assertFalse(schemaText.contains("hc_nutrition_sync_state"))
        assertEquals(
            "a39d77b0c35f95bcc028ecbe4d286a5b",
            BackupRestoreEngine.KNOWN_USER_DB_SCHEMA_HASHES[6]
        )
        assertTrue(schemaText.contains("a39d77b0c35f95bcc028ecbe4d286a5b"))
        assertEquals("fit_diary_99", NutritionSyncConstants.clientRecordIdFor(99L))
    }

    private fun resolveProjectRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".")
        while (cur != null) {
            if (File(cur, "app/schemas").isDirectory) return cur
            cur = cur.parentFile
        }
        return File(System.getProperty("user.dir") ?: ".")
    }
}
