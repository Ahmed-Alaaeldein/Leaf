package com.example.healthconnect.nutrition

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.healthconnect.nutrition.data.NutritionSyncRepository
import com.example.healthconnect.nutrition.domain.DefaultNutritionSyncCoordinator
import com.example.healthconnect.nutrition.domain.MappedNutritionRecord
import com.example.healthconnect.nutrition.domain.NUTRITION_WRITE_BATCH_SIZE
import com.example.healthconnect.nutrition.domain.NutritionBatchOutcome
import com.example.healthconnect.nutrition.domain.NutritionDeleteResult
import com.example.healthconnect.nutrition.domain.NutritionSyncState
import com.example.healthconnect.nutrition.domain.NutritionSyncStateStatus
import com.example.healthconnect.nutrition.domain.NutritionSyncTrigger
import com.example.healthconnect.nutrition.domain.NutritionWriteResult
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class NutritionSyncCoordinatorTest {

    private val today = LocalDate.of(2026, 12, 13)
    private val todayEpochDay = today.toEpochDay()
    private val zoneUtc = ZoneOffset.UTC

    @Test
    fun `first sync writes all in-scope entries and leaves entries older than 30 days untouched`() = runTest {
        val env = TestEnv(
            initialClock = Instant.parse("2026-12-13T12:00:00Z"),
            hcEnabled = true,
            hcPermissionGranted = true
        )
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 200.0, "protein_g" to 20.0))
        env.diaryRepo.seed(
            entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"),
            entry(id = 2L, epochDay = todayEpochDay - 30L, foodId = "f1"),
            entry(id = 3L, epochDay = todayEpochDay - 31L, foodId = "f1")
        )
        // Old out-of-scope sync state (> 30 days ago) should remain untouched
        env.syncRepo.upsert(
            NutritionSyncState(
                entryId = 999L,
                clientRecordId = "fit_diary_999",
                entryEpochDay = todayEpochDay - 31L,
                contentHash = "old_hash",
                lastWrittenVersionMs = 1_000L,
                lastSyncedAt = 1_000L,
                pending = false
            )
        )

        val coordinator = env.createCoordinator(backgroundScope)
        val status = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.IDLE, status.state)
        assertEquals(2, status.upsertedCount)
        assertEquals(0, status.deletedCount)
        assertEquals(0, status.pendingCount)
        assertEquals(env.clock.millis(), status.lastWriteTimeMs)
        assertEquals(setOf("fit_diary_1", "fit_diary_2"), env.gateway.storedRecords.keys)
        assertTrue(env.gateway.deletedClientIdBatches.isEmpty())
        assertEquals(3, env.syncRepo.getAllSync().size) // id 1, 2 + preserved 999
    }

    @Test
    fun `edit upserts with higher version and delete deletes from Health Connect`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0, "carbs_g" to 25.0))
        env.diaryRepo.seed(
            entry(id = 10L, epochDay = todayEpochDay, foodId = "f1", grams = 100.0),
            entry(id = 11L, epochDay = todayEpochDay, foodId = "f1", grams = 50.0)
        )
        val coordinator = env.createCoordinator(backgroundScope)

        coordinator.run(NutritionSyncTrigger.MANUAL)
        val v1 = env.gateway.storedRecords.getValue("fit_diary_10").second

        // Advance time and edit entry 10, delete entry 11
        env.clock.now = env.clock.now.plusSeconds(60)
        env.diaryRepo.updateEntry(entry(id = 10L, epochDay = todayEpochDay, foodId = "f1", grams = 200.0))
        env.diaryRepo.deleteEntryById(11L)

        val status2 = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.IDLE, status2.state)
        assertEquals(1, status2.upsertedCount)
        assertEquals(1, status2.deletedCount)
        assertEquals(0, status2.pendingCount)

        val (updatedRecord, v2) = env.gateway.storedRecords.getValue("fit_diary_10")
        assertTrue("Expected version to increase: v1=$v1, v2=$v2", v2 > v1)
        assertEquals(200.0, updatedRecord.nutrients.values.first(), 0.001)
        assertFalse(env.gateway.storedRecords.containsKey("fit_diary_11"))
        assertNull(env.syncRepo.getByEntryIdSync(11L))
    }

    @Test
    fun `unchanged entries perform zero Health Connect writes or deletes`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 150.0))
        env.diaryRepo.seed(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"))
        val coordinator = env.createCoordinator(backgroundScope)

        val firstStatus = coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(1, env.gateway.writeCalls)
        assertEquals(0, env.gateway.deleteByIdsCalls)

        env.clock.now = env.clock.now.plusSeconds(300)
        val secondStatus = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.IDLE, secondStatus.state)
        assertEquals(0, secondStatus.upsertedCount)
        assertEquals(0, secondStatus.deletedCount)
        assertEquals(1, env.gateway.writeCalls)
        assertEquals(0, env.gateway.deleteByIdsCalls)
        assertEquals(firstStatus.lastWriteTimeMs, secondStatus.lastWriteTimeMs)
    }

    @Test
    fun `entry with zero mapped nutrients is skipped and previously synced record for it is deleted`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        // Only unmapped catalog nutrients (alcohol_g, choline_mg)
        env.foodsRepo.setNutrients("unmapped_only", mapOf("alcohol_g" to 12.0, "choline_mg" to 40.0))
        env.foodsRepo.setNutrients("mapped_food", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(
            entry(id = 21L, epochDay = todayEpochDay, foodId = "unmapped_only"),
            entry(id = 22L, epochDay = todayEpochDay, foodId = "mapped_food")
        )
        // Pretend id 21 previously had a synced record in Health Connect
        env.gateway.seedExistingRecord("fit_diary_21")
        env.syncRepo.upsert(
            NutritionSyncState(
                entryId = 21L,
                clientRecordId = "fit_diary_21",
                entryEpochDay = todayEpochDay,
                contentHash = "prev_hash",
                lastWrittenVersionMs = 1_700_000_000_000L,
                lastSyncedAt = 1_700_000_000_000L,
                pending = false
            )
        )

        val coordinator = env.createCoordinator(backgroundScope)
        val status = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.IDLE, status.state)
        assertEquals(1, status.upsertedCount)
        assertEquals(1, status.deletedCount)
        assertEquals(setOf("fit_diary_22"), env.gateway.storedRecords.keys)
        assertEquals(listOf(listOf("fit_diary_21")), env.gateway.deletedClientIdBatches)
        assertNull(env.syncRepo.getByEntryIdSync(21L))
    }

    @Test
    fun `batching splits 250 writes into 100, 100, 50 and 250 deletes into 100, 100, 50`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 120.0))
        val initialEntries = (1L..250L).map { id ->
            entry(id = id, epochDay = todayEpochDay, foodId = "f1")
        }
        env.diaryRepo.seed(*initialEntries.toTypedArray())
        val coordinator = env.createCoordinator(backgroundScope)

        val writeStatus = coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(NutritionSyncStateStatus.IDLE, writeStatus.state)
        assertEquals(250, writeStatus.upsertedCount)
        assertEquals(listOf(100, 100, 50), env.gateway.upsertedBatchSizes())

        // Delete all 250 entries and verify delete batching
        env.diaryRepo.deleteEntriesByIds((1L..250L).toList())
        val deleteStatus = coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(NutritionSyncStateStatus.IDLE, deleteStatus.state)
        assertEquals(250, deleteStatus.deletedCount)
        assertEquals(listOf(100, 100, 50), env.gateway.deletedClientIdBatches.map { it.size })
        assertEquals(0, env.syncRepo.countAllSync())
    }

    @Test
    fun `partial batch failure marks only failed batch pending and retry writes only pending batch`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 120.0))
        env.diaryRepo.seed(*(1L..250L).map { entry(id = it, epochDay = todayEpochDay, foodId = "f1") }.toTypedArray())
        env.gateway.failWriteBatchIndices = setOf(1) // second batch (ids 101..200) fails

        val coordinator = env.createCoordinator(backgroundScope)
        val firstRun = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.ERROR, firstRun.state)
        assertEquals(150, firstRun.upsertedCount)
        assertEquals(100, firstRun.pendingCount)

        val pendingIds = env.syncRepo.getPendingSync().map { it.entryId }
        assertEquals((101L..200L).toList(), pendingIds)
        assertFalse(env.syncRepo.getByEntryIdSync(1L)!!.pending)
        assertFalse(env.syncRepo.getByEntryIdSync(250L)!!.pending)

        // Retry with error cleared -> only the 100 pending rows are written
        env.gateway.failWriteBatchIndices = emptySet()
        env.gateway.upsertedBatches.clear()
        val retryRun = coordinator.run(NutritionSyncTrigger.MANUAL)

        assertEquals(NutritionSyncStateStatus.IDLE, retryRun.state)
        assertEquals(100, retryRun.upsertedCount)
        assertEquals(0, retryRun.pendingCount)
        assertEquals(listOf(100), env.gateway.upsertedBatchSizes())
        assertEquals(0, env.syncRepo.getPendingSync().size)
    }

    @Test
    fun `permission missing or revoked sets NO_PERMISSION without looping`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = false)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"))
        val coordinator = env.createCoordinator(backgroundScope)

        val statusMissing = coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(NutritionSyncStateStatus.NO_PERMISSION, statusMissing.state)
        assertEquals(1, env.gateway.hasPermissionCalls)
        assertEquals(0, env.gateway.writeCalls)

        // Even if hasNutritionWritePermission transiently says true and insertRecords throws SecurityException
        env.gateway.permissionGranted = true
        env.gateway.revokeOnWrite = true
        val statusRevoked = coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(NutritionSyncStateStatus.NO_PERMISSION, statusRevoked.state)
        assertEquals(2, env.gateway.hasPermissionCalls)
        assertEquals(1, env.gateway.writeCalls)
        assertEquals(0, env.syncRepo.countAllSync())
    }

    @Test
    fun `disabled does nothing and OFF preserves records and sync table`() = runTest {
        val env = TestEnv(hcEnabled = false, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"))
        val coordinator = env.createCoordinator(backgroundScope)

        val disabledStatus = coordinator.run(NutritionSyncTrigger.APP_START)
        assertEquals(NutritionSyncStateStatus.DISABLED, disabledStatus.state)
        assertEquals(0, env.gateway.hasPermissionCalls)
        assertEquals(0, env.gateway.writeCalls)

        coordinator.start()
        runCurrent()

        // Turning ON triggers a sync
        env.appSettings.setHcNutritionWriteEnabled(true)
        runCurrent()
        assertEquals(1, env.gateway.storedRecords.size)
        assertEquals(NutritionSyncStateStatus.IDLE, coordinator.status.value.state)

        // Turning OFF only stops (no deletes)
        env.appSettings.setHcNutritionWriteEnabled(false)
        runCurrent()
        assertEquals(NutritionSyncStateStatus.DISABLED, coordinator.status.value.state)
        assertEquals(1, env.gateway.storedRecords.size)
        assertEquals(0, env.gateway.deleteByIdsCalls)
        assertEquals(0, env.gateway.deleteAllCalls)
    }

    @Test
    fun `overlapping runs are serialized by Mutex and coalesced`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"))

        val firstWriteStarted = CompletableDeferred<Unit>()
        val allowFirstWriteToFinish = CompletableDeferred<Unit>()
        val writePassCount = AtomicInteger(0)

        env.gateway.onWriteSuspend = {
            if (writePassCount.incrementAndGet() == 1) {
                firstWriteStarted.complete(Unit)
                allowFirstWriteToFinish.await()
            }
        }

        val coordinator = env.createCoordinator(backgroundScope)
        coroutineScope {
            val job1 = async { coordinator.run(NutritionSyncTrigger.APP_START) }
            firstWriteStarted.await()

            // Mutate diary while pass 1 is mid-write and fire 2 overlapping runs
            env.diaryRepo.insertEntry(entry(id = 2L, epochDay = todayEpochDay, foodId = "f1"))
            val job2 = async { coordinator.run(NutritionSyncTrigger.APP_RESUME) }
            val job3 = async { coordinator.run(NutritionSyncTrigger.MANUAL) }
            runCurrent()

            allowFirstWriteToFinish.complete(Unit)
            val s1 = job1.await()
            val s2 = job2.await()
            val s3 = job3.await()

            assertEquals(1, env.gateway.maxConcurrentWrites)
            // Job2 & Job3 coalesced into pass 2 -> total 2 write passes, not 3
            assertEquals(2, env.gateway.writeCalls)
            assertEquals(NutritionSyncStateStatus.IDLE, s1.state)
            assertEquals(NutritionSyncStateStatus.IDLE, s2.state)
            assertEquals(NutritionSyncStateStatus.IDLE, s3.state)
            assertEquals(setOf("fit_diary_1", "fit_diary_2"), env.gateway.storedRecords.keys)
        }
    }

    @Test
    fun `turning ON after OFF reconciles edits and deletes made while OFF`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(
            entry(id = 1L, epochDay = todayEpochDay, foodId = "f1", grams = 100.0),
            entry(id = 2L, epochDay = todayEpochDay, foodId = "f1", grams = 100.0)
        )
        val coordinator = env.createCoordinator(backgroundScope)
        coordinator.start()
        runCurrent()
        assertEquals(setOf("fit_diary_1", "fit_diary_2"), env.gateway.storedRecords.keys)
        val v1Before = env.gateway.storedRecords.getValue("fit_diary_1").second

        // Turn OFF, edit entry 1, delete entry 2 -> zero HC calls while OFF
        env.appSettings.setHcNutritionWriteEnabled(false)
        runCurrent()
        val writesBeforeOffEdits = env.gateway.writeCalls
        val deletesBeforeOffEdits = env.gateway.deleteByIdsCalls

        env.clock.now = env.clock.now.plusSeconds(120)
        env.diaryRepo.updateEntry(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1", grams = 250.0))
        env.diaryRepo.deleteEntryById(2L)
        runCurrent()

        assertEquals(writesBeforeOffEdits, env.gateway.writeCalls)
        assertEquals(deletesBeforeOffEdits, env.gateway.deleteByIdsCalls)

        // Turn ON -> reconciles edited 1 and deleted 2
        env.appSettings.setHcNutritionWriteEnabled(true)
        runCurrent()

        assertEquals(setOf("fit_diary_1"), env.gateway.storedRecords.keys)
        val (rec1, v1After) = env.gateway.storedRecords.getValue("fit_diary_1")
        assertTrue(v1After > v1Before)
        assertEquals(250.0, rec1.nutrients.values.first(), 0.001)
        assertNull(env.syncRepo.getByEntryIdSync(2L))
    }

    @Test
    fun `removeAllExportedRecords works with empty sync table and with populated sync table`() = runTest {
        val env = TestEnv(hcEnabled = false, hcPermissionGranted = true)
        env.appSettings.setHcNutritionLastWriteMs(1_765_000_000_000L)
        val coordinator = env.createCoordinator(backgroundScope)

        // Empty sync table (e.g., after reinstall)
        val emptyRemoveStatus = coordinator.removeAllExportedRecords()
        assertEquals(NutritionSyncStateStatus.DISABLED, emptyRemoveStatus.state)
        assertEquals(1, env.gateway.deleteAllCalls)
        assertEquals(0, env.gateway.deleteByIdsCalls)
        assertNull(env.appSettings.hcNutritionLastWriteMs.value)

        // Now populate and remove all
        env.appSettings.setHcNutritionWriteEnabled(true)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        env.diaryRepo.seed(
            entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"),
            entry(id = 2L, epochDay = todayEpochDay, foodId = "f1")
        )
        coordinator.run(NutritionSyncTrigger.MANUAL)
        assertEquals(2, env.gateway.storedRecords.size)
        assertEquals(2, env.syncRepo.countAllSync())

        val populatedRemoveStatus = coordinator.removeAllExportedRecords()
        assertEquals(NutritionSyncStateStatus.IDLE, populatedRemoveStatus.state)
        assertEquals(2, env.gateway.deleteAllCalls)
        assertEquals(1, env.gateway.deleteByIdsCalls)
        assertEquals(0, env.gateway.storedRecords.size)
        assertEquals(0, env.syncRepo.countAllSync())
        assertNull(env.appSettings.hcNutritionLastWriteMs.value)
        assertNull(populatedRemoveStatus.lastWriteTimeMs)
    }

    @Test
    fun `diary observation debounces multiple rapid diary writes into single sync`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true, debounceMs = 500L)
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        val coordinator = env.createCoordinator(backgroundScope)
        coordinator.start()
        runCurrent()
        val initialWrites = env.gateway.writeCalls

        // 3 rapid diary inserts inside the 500ms debounce window
        env.diaryRepo.insertEntry(entry(id = 1L, epochDay = todayEpochDay, foodId = "f1"))
        advanceTimeBy(150)
        runCurrent()
        env.diaryRepo.insertEntry(entry(id = 2L, epochDay = todayEpochDay, foodId = "f1"))
        advanceTimeBy(150)
        runCurrent()
        env.diaryRepo.insertEntry(entry(id = 3L, epochDay = todayEpochDay, foodId = "f1"))
        runCurrent()
        assertEquals(initialWrites, env.gateway.writeCalls)

        advanceTimeBy(500)
        runCurrent()
        assertEquals(initialWrites + 1, env.gateway.writeCalls)
        assertEquals(setOf("fit_diary_1", "fit_diary_2", "fit_diary_3"), env.gateway.storedRecords.keys)
    }

    @Test
    fun `updating or deleting non-newest entry triggers debounced sync`() = runTest {
        val env = TestEnv(
            initialClock = Instant.parse("2026-12-13T12:00:00Z"),
            hcEnabled = true,
            hcPermissionGranted = true,
            debounceMs = 500L
        )
        env.foodsRepo.setNutrients("f1", mapOf("energy_kcal" to 100.0))
        val olderEntry = entry(
            id = 10L,
            epochDay = todayEpochDay - 5L,
            foodId = "f1",
            grams = 100.0,
            loggedAt = 1_000L
        )
        val newestEntry = entry(
            id = 20L,
            epochDay = todayEpochDay,
            foodId = "f1",
            grams = 100.0,
            loggedAt = 2_000L
        )
        env.diaryRepo.seed(olderEntry, newestEntry)

        val coordinator = env.createCoordinator(backgroundScope)
        coordinator.start()
        runCurrent()

        val initialWrites = env.gateway.writeCalls
        val initialDeletes = env.gateway.deleteByIdsCalls
        val versionBefore = env.gateway.storedRecords.getValue("fit_diary_10").second

        // Update the older (non-newest) entry
        env.clock.now = env.clock.now.plusSeconds(60)
        env.diaryRepo.updateEntry(olderEntry.copy(grams = 250.0))
        runCurrent()
        assertEquals(initialWrites, env.gateway.writeCalls)

        advanceTimeBy(500)
        runCurrent()
        assertEquals(initialWrites + 1, env.gateway.writeCalls)
        val (updatedRecord, versionAfter) = env.gateway.storedRecords.getValue("fit_diary_10")
        assertTrue("Expected higher version after non-newest edit: $versionBefore -> $versionAfter", versionAfter > versionBefore)
        assertEquals(250.0, updatedRecord.nutrients.values.first(), 0.001)
        assertTrue(env.gateway.storedRecords.containsKey("fit_diary_20"))

        // Delete the older (non-newest) entry
        env.clock.now = env.clock.now.plusSeconds(60)
        env.diaryRepo.deleteEntryById(10L)
        runCurrent()
        assertEquals(initialDeletes, env.gateway.deleteByIdsCalls)

        advanceTimeBy(500)
        runCurrent()
        assertEquals(initialDeletes + 1, env.gateway.deleteByIdsCalls)
        assertFalse(env.gateway.storedRecords.containsKey("fit_diary_10"))
        assertNull(env.syncRepo.getByEntryIdSync(10L))
        assertTrue(env.gateway.storedRecords.containsKey("fit_diary_20"))
    }

    @Test
    fun `phase 26 settings keys are registered in BackupPreferenceRegistry`() {
        val writeEnabled = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "hc_nutrition_write_enabled")
        assertTrue(writeEnabled is BackupPrefClassification.Included)
        assertEquals(PrefValueType.BOOLEAN, (writeEnabled as BackupPrefClassification.Included).valueType)

        val lastWrite = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "hc_nutrition_last_write_ms")
        assertTrue(lastWrite is BackupPrefClassification.Excluded)
        assertFalse((lastWrite as BackupPrefClassification.Excluded).reason.isBlank())
    }

    private fun entry(
        id: Long,
        epochDay: Long,
        foodId: String,
        grams: Double = 100.0,
        loggedAt: Long = 0L
    ): DiaryEntryEntity = DiaryEntryEntity(
        id = id,
        date = epochDay,
        meal = "LUNCH",
        foodId = foodId,
        foodName = "Food $foodId",
        grams = grams,
        servingLabel = "100 g",
        servingAmount = 1.0,
        loggedAt = loggedAt
    )

    private inner class TestEnv(
        initialClock: Instant = Instant.parse("2026-12-13T12:00:00Z"),
        hcEnabled: Boolean = false,
        hcPermissionGranted: Boolean = false,
        private val debounceMs: Long = 0L
    ) {
        val clock = MutableClock(initialClock, zoneUtc)
        val appSettings = FakeNutritionAppSettings(initialEnabled = hcEnabled)
        val gateway = FakeNutritionGateway(permissionGranted = hcPermissionGranted)
        val diaryRepo = FakeNutritionDiaryRepository()
        val foodsRepo = FakeNutritionFoodsRepository()
        val syncRepo = FakeNutritionSyncRepository()

        fun createCoordinator(scope: kotlinx.coroutines.CoroutineScope): DefaultNutritionSyncCoordinator =
            DefaultNutritionSyncCoordinator(
                gateway = gateway,
                diaryRepository = diaryRepo,
                foodsRepository = foodsRepo,
                nutritionSyncRepository = syncRepo,
                appSettings = appSettings,
                scope = scope,
                clock = clock,
                zoneIdProvider = { zoneUtc },
                diaryChangeDebounceMs = debounceMs
            )
    }
}

private class MutableClock(
    var now: Instant,
    private val zoneId: ZoneId
) : Clock() {
    override fun getZone(): ZoneId = zoneId
    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
    override fun instant(): Instant = now
}

private class FakeNutritionGateway(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var permissionGranted: Boolean = false,
    var revokeOnWrite: Boolean = false,
    var failWriteBatchIndices: Set<Int> = emptySet(),
    var failDeleteBatchIndices: Set<Int> = emptySet(),
    var onWriteSuspend: (suspend () -> Unit)? = null
) : HealthConnectGateway {

    val storedRecords = LinkedHashMap<String, Pair<MappedNutritionRecord, Long>>()
    val upsertedBatches = mutableListOf<List<MappedNutritionRecord>>()
    val deletedClientIdBatches = mutableListOf<List<String>>()
    var hasPermissionCalls = 0
    var writeCalls = 0
    var deleteByIdsCalls = 0
    var deleteAllCalls = 0

    private val activeWrites = AtomicInteger(0)
    var maxConcurrentWrites = 0

    fun upsertedBatchSizes(): List<Int> = upsertedBatches.map { it.size }

    fun seedExistingRecord(clientRecordId: String) {
        storedRecords[clientRecordId] = MappedNutritionRecord(
            entryId = 0L,
            epochDay = 0L,
            clientRecordId = clientRecordId,
            foodName = "Seed",
            mealSlot = com.example.healthconnect.nutrition.domain.NutritionMealSlot.LUNCH,
            startTime = Instant.EPOCH,
            endTime = Instant.EPOCH.plusSeconds(1),
            startZoneOffset = ZoneOffset.UTC,
            endZoneOffset = ZoneOffset.UTC,
            nutrients = emptyMap(),
            contentHash = "seed"
        ) to 1L
    }

    override fun stepsPermission(): String = "android.permission.health.READ_STEPS"
    override fun activeCaloriesPermission(): String = "android.permission.health.READ_ACTIVE_CALORIES_BURNED"

    override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> {
        error("Unused in coordinator unit tests")
    }

    override fun createHealthConnectSettingsIntent(): Intent = Intent()

    override suspend fun getAvailability(): HealthConnectAvailability = availability

    override suspend fun getGrantedPermissions(): Set<String> =
        if (permissionGranted) setOf(nutritionWritePermission()) else emptySet()

    override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
        HealthConnectTodayTotals(null, null, emptyList(), Instant.EPOCH)

    override suspend fun hasNutritionWritePermission(): Boolean {
        hasPermissionCalls += 1
        return permissionGranted
    }

    override suspend fun writeNutritionRecords(
        records: List<MappedNutritionRecord>,
        versions: Map<Long, Long>
    ): NutritionWriteResult {
        writeCalls += 1
        val concurrent = activeWrites.incrementAndGet()
        if (concurrent > maxConcurrentWrites) maxConcurrentWrites = concurrent
        try {
            onWriteSuspend?.invoke()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                return NutritionWriteResult.Unavailable
            }
            if (!permissionGranted || revokeOnWrite) {
                return NutritionWriteResult.PermissionRevoked()
            }
            val outcomes = ArrayList<NutritionBatchOutcome<MappedNutritionRecord>>()
            records.chunked(NUTRITION_WRITE_BATCH_SIZE).forEachIndexed { idx, batch ->
                upsertedBatches.add(batch)
                if (idx in failWriteBatchIndices) {
                    outcomes.add(NutritionBatchOutcome(batch, IOException("Simulated batch write error")))
                } else {
                    for (rec in batch) {
                        val ver = versions.getValue(rec.entryId)
                        storedRecords[rec.clientRecordId] = rec to ver
                    }
                    outcomes.add(NutritionBatchOutcome(batch, null))
                }
            }
            return NutritionWriteResult.Completed(outcomes)
        } finally {
            activeWrites.decrementAndGet()
        }
    }

    override suspend fun deleteNutritionByClientIds(clientRecordIds: List<String>): NutritionDeleteResult {
        deleteByIdsCalls += 1
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return NutritionDeleteResult.Unavailable
        }
        if (!permissionGranted) {
            return NutritionDeleteResult.PermissionRevoked()
        }
        val outcomes = ArrayList<NutritionBatchOutcome<String>>()
        clientRecordIds.chunked(NUTRITION_WRITE_BATCH_SIZE).forEachIndexed { idx, batch ->
            deletedClientIdBatches.add(batch)
            if (idx in failDeleteBatchIndices) {
                outcomes.add(NutritionBatchOutcome(batch, IOException("Simulated batch delete error")))
            } else {
                for (id in batch) {
                    storedRecords.remove(id)
                }
                outcomes.add(NutritionBatchOutcome(batch, null))
            }
        }
        return NutritionDeleteResult.Completed(outcomes)
    }

    override suspend fun deleteAllOwnNutritionRecords(): NutritionDeleteResult {
        deleteAllCalls += 1
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return NutritionDeleteResult.Unavailable
        }
        if (!permissionGranted) {
            return NutritionDeleteResult.PermissionRevoked()
        }
        storedRecords.clear()
        return NutritionDeleteResult.Completed(emptyList())
    }
}

private class FakeNutritionDiaryRepository : DiaryRepository {
    private val entriesFlow = MutableStateFlow<List<DiaryEntryEntity>>(emptyList())

    fun seed(vararg entries: DiaryEntryEntity) {
        entriesFlow.value = entries.toList()
    }

    override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> =
        entriesFlow.map { list -> list.filter { it.date == epochDay } }

    override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> =
        entriesFlow.map { list -> list.firstOrNull { it.id == id } }

    override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> =
        entriesFlow.map { list -> list.filter { it.date >= minEpochDay }.map { it.foodId }.distinct() }

    override suspend fun insertEntry(entry: DiaryEntryEntity): Long {
        val nextId = if (entry.id > 0L) entry.id else (entriesFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L
        val inserted = entry.copy(id = nextId)
        entriesFlow.value = entriesFlow.value.filterNot { it.id == nextId } + inserted
        return nextId
    }

    override suspend fun updateEntry(entry: DiaryEntryEntity) {
        entriesFlow.value = entriesFlow.value.map { if (it.id == entry.id) entry else it }
    }

    override suspend fun deleteEntry(entry: DiaryEntryEntity) {
        entriesFlow.value = entriesFlow.value.filterNot { it.id == entry.id }
    }

    override suspend fun deleteEntryById(id: Long) {
        entriesFlow.value = entriesFlow.value.filterNot { it.id == id }
    }

    override suspend fun countEntriesForFood(foodId: String): Int =
        entriesFlow.value.count { it.foodId == foodId }

    override suspend fun getEntriesInRange(startEpochDay: Long, endEpochDay: Long): List<DiaryEntryEntity> =
        entriesFlow.value.filter { it.date in startEpochDay..endEpochDay }
            .sortedWith(compareBy<DiaryEntryEntity> { it.date }.thenBy { it.loggedAt }.thenBy { it.id })

    override fun observeRecentEntries(maxEpochDay: Long, limit: Int): Flow<List<DiaryEntryEntity>> =
        entriesFlow.map { list ->
            list.filter { it.date <= maxEpochDay }
                .sortedWith(compareByDescending<DiaryEntryEntity> { it.loggedAt }.thenByDescending { it.id })
                .take(limit)
        }

    override suspend fun deleteEntriesByIds(ids: List<Long>) {
        val idSet = ids.toSet()
        entriesFlow.value = entriesFlow.value.filterNot { it.id in idSet }
    }
}

private class FakeNutritionFoodsRepository : FoodsRepository {
    override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
    private val nutrientsByFood = LinkedHashMap<String, Map<String, Double>>()

    fun setNutrients(foodId: String, map: Map<String, Double>) {
        nutrientsByFood[foodId] = map
    }

    override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
    override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
    override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
    override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
    override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
    override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
    override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = emptyMap()
    override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> {
        val result = ArrayList<FoodNutrientAmount>()
        for (foodId in foodIds) {
            nutrientsByFood[foodId]?.forEach { (key, amt) ->
                result.add(FoodNutrientAmount(foodId = foodId, nutrientKey = key, amountPer100g = amt))
            }
        }
        return result
    }

    override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
    override suspend fun initializeDatabase() {}
    override suspend fun seedIfEmpty() {}
}

private class FakeNutritionSyncRepository : NutritionSyncRepository {
    private val stateMap = LinkedHashMap<Long, NutritionSyncState>()
    private val flow = MutableStateFlow<List<NutritionSyncState>>(emptyList())

    override fun observeAll(): Flow<List<NutritionSyncState>> = flow.asStateFlow()
    override fun observePendingCount(): Flow<Int> = flow.map { list -> list.count { it.pending } }
    override fun observeSyncedCount(): Flow<Int> =
        flow.map { list -> list.count { !it.pending && it.lastWrittenVersionMs > 0L } }

    override suspend fun getAllSync(): List<NutritionSyncState> =
        stateMap.values.sortedBy { it.entryId }

    override suspend fun getByEntryIdSync(entryId: Long): NutritionSyncState? = stateMap[entryId]

    override suspend fun getPendingSync(): List<NutritionSyncState> =
        stateMap.values.filter { it.pending }.sortedBy { it.entryId }

    override suspend fun upsert(state: NutritionSyncState) {
        stateMap[state.entryId] = state
        flow.value = getAllSync()
    }

    override suspend fun upsertAll(states: List<NutritionSyncState>) {
        states.forEach { stateMap[it.entryId] = it }
        flow.value = getAllSync()
    }

    override suspend fun deleteByEntryId(entryId: Long) {
        stateMap.remove(entryId)
        flow.value = getAllSync()
    }

    override suspend fun deleteByEntryIds(entryIds: List<Long>) {
        entryIds.forEach { stateMap.remove(it) }
        flow.value = getAllSync()
    }

    override suspend fun clearAll() {
        stateMap.clear()
        flow.value = emptyList()
    }

    override suspend fun countAllSync(): Int = stateMap.size
}

private class FakeNutritionAppSettings(
    initialEnabled: Boolean = false,
    initialLastWriteMs: Long? = null
) : AppSettings {
    private val _themeMode = MutableStateFlow(ThemeMode.LIGHT)
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    override fun setThemeMode(mode: ThemeMode) { _themeMode.value = mode }

    private val _profileSettings = MutableStateFlow(ProfileSettings())
    override val profileSettings: StateFlow<ProfileSettings> = _profileSettings.asStateFlow()
    override fun updateProfileSettings(settings: ProfileSettings) { _profileSettings.value = settings }

    private val _profileSaved = MutableStateFlow(true)
    override val profileSaved: StateFlow<Boolean> = _profileSaved.asStateFlow()
    override fun setProfileSaved(saved: Boolean) { _profileSaved.value = saved }

    private val _firstRunDone = MutableStateFlow(true)
    override val firstRunDone: StateFlow<Boolean> = _firstRunDone.asStateFlow()
    override fun setFirstRunDone(done: Boolean) { _firstRunDone.value = done }
    override fun isFirstRunDoneSync(): Boolean = true

    private val _calorieTargetKcal = MutableStateFlow<Double?>(2000.0)
    override val calorieTargetKcal: StateFlow<Double?> = _calorieTargetKcal.asStateFlow()
    override fun setCalorieTargetKcal(target: Double?) { _calorieTargetKcal.value = target }

    private val _energyMigrationPromptDone = MutableStateFlow(true)
    override val energyMigrationPromptDone: StateFlow<Boolean> = _energyMigrationPromptDone.asStateFlow()
    override fun setEnergyMigrationPromptDone(done: Boolean) { _energyMigrationPromptDone.value = done }

    private val _foodSourceFilter = MutableStateFlow("ALL")
    override val foodSourceFilter: StateFlow<String> = _foodSourceFilter.asStateFlow()
    override fun setFoodSourceFilter(source: String) { _foodSourceFilter.value = source }

    private val _exerciseSourceFilter = MutableStateFlow("ALL")
    override val exerciseSourceFilter: StateFlow<String> = _exerciseSourceFilter.asStateFlow()
    override fun setExerciseSourceFilter(source: String) { _exerciseSourceFilter.value = source }

    private val _workoutsTabMode = MutableStateFlow(WorkoutsTabMode.LIBRARY)
    override val workoutsTabMode: StateFlow<WorkoutsTabMode> = _workoutsTabMode.asStateFlow()
    override fun setWorkoutsTabMode(mode: WorkoutsTabMode) { _workoutsTabMode.value = mode }

    private val _muscleMapCollapsed = MutableStateFlow(false)
    override val muscleMapCollapsed: StateFlow<Boolean> = _muscleMapCollapsed.asStateFlow()
    override fun setMuscleMapCollapsed(collapsed: Boolean) { _muscleMapCollapsed.value = collapsed }

    private val _onlineBarcodeLookupEnabled = MutableStateFlow(false)
    override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = _onlineBarcodeLookupEnabled.asStateFlow()
    override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) { _onlineBarcodeLookupEnabled.value = enabled }

    private val _hcNutritionWriteEnabled = MutableStateFlow(initialEnabled)
    override val hcNutritionWriteEnabled: StateFlow<Boolean> = _hcNutritionWriteEnabled.asStateFlow()
    override fun setHcNutritionWriteEnabled(enabled: Boolean) { _hcNutritionWriteEnabled.value = enabled }

    private val _hcNutritionLastWriteMs = MutableStateFlow(initialLastWriteMs)
    override val hcNutritionLastWriteMs: StateFlow<Long?> = _hcNutritionLastWriteMs.asStateFlow()
    override fun setHcNutritionLastWriteMs(timestampMs: Long?) {
        _hcNutritionLastWriteMs.value = timestampMs?.takeIf { it > 0L }
    }
}
