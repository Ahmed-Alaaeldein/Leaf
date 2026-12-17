package com.example.healthconnect.hydration

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.healthconnect.hydration.data.HydrationSyncRepository
import com.example.healthconnect.hydration.domain.DefaultHydrationSyncCoordinator
import com.example.healthconnect.hydration.domain.HYDRATION_WRITE_BATCH_SIZE
import com.example.healthconnect.hydration.domain.HydrationBatchOutcome
import com.example.healthconnect.hydration.domain.HydrationDeleteResult
import com.example.healthconnect.hydration.domain.HydrationSyncState
import com.example.healthconnect.hydration.domain.HydrationSyncStateStatus
import com.example.healthconnect.hydration.domain.HydrationSyncTrigger
import com.example.healthconnect.hydration.domain.HydrationWriteResult
import com.example.healthconnect.hydration.domain.MappedHydrationRecord
import com.example.hydration.data.WaterLogEntity
import com.example.hydration.data.WaterLogRepository
import com.example.hydration.data.WaterLogValidation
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
class HydrationSyncCoordinatorTest {

    private val today = LocalDate.of(2026, 12, 13)
    private val todayEpochDay = today.toEpochDay()
    private val zoneUtc = ZoneOffset.UTC

    @Test
    fun `disabled setting returns DISABLED without gateway calls`() = runTest {
        val env = TestEnv(hcEnabled = false, hcPermissionGranted = true)
        env.waterRepo.seed(entry(id = 1L, epochDay = todayEpochDay, amountMl = 250))

        val coordinator = env.createCoordinator(backgroundScope)
        val status = coordinator.run(HydrationSyncTrigger.MANUAL)

        assertEquals(HydrationSyncStateStatus.DISABLED, status.state)
        assertEquals(0, env.gateway.hasPermissionCalls)
        assertEquals(0, env.gateway.writeCalls)
        assertTrue(env.gateway.storedRecords.isEmpty())
    }

    @Test
    fun `missing permission or unavailable Health Connect reports status without writes`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = false)
        env.waterRepo.seed(entry(id = 1L, epochDay = todayEpochDay, amountMl = 250))
        val coordinator = env.createCoordinator(backgroundScope)

        val noPerm = coordinator.run(HydrationSyncTrigger.MANUAL)
        assertEquals(HydrationSyncStateStatus.NO_PERMISSION, noPerm.state)
        assertEquals(0, env.gateway.writeCalls)

        env.gateway.availability = HealthConnectAvailability.UNAVAILABLE
        val unavailable = coordinator.run(HydrationSyncTrigger.MANUAL)
        assertEquals(HydrationSyncStateStatus.UNAVAILABLE, unavailable.state)
        assertEquals(0, env.gateway.writeCalls)
    }

    @Test
    fun `first sync writes in-scope entries and leaves entries older than 30 days untouched`() = runTest {
        val env = TestEnv(
            initialClock = Instant.parse("2026-12-13T12:00:00Z"),
            hcEnabled = true,
            hcPermissionGranted = true
        )
        env.waterRepo.seed(
            entry(id = 1L, epochDay = todayEpochDay, amountMl = 250),
            entry(id = 2L, epochDay = todayEpochDay - 30L, amountMl = 500),
            entry(id = 3L, epochDay = todayEpochDay - 31L, amountMl = 300)
        )
        env.syncRepo.upsert(
            HydrationSyncState(
                entryId = 999L,
                clientRecordId = "fit_water_999",
                entryEpochDay = todayEpochDay - 31L,
                contentHash = "old_hash",
                lastWrittenVersionMs = 1_000L,
                lastSyncedAt = 1_000L,
                pending = false
            )
        )

        val coordinator = env.createCoordinator(backgroundScope)
        val status = coordinator.run(HydrationSyncTrigger.MANUAL)

        assertEquals(HydrationSyncStateStatus.IDLE, status.state)
        assertEquals(2, status.upsertedCount)
        assertEquals(0, status.deletedCount)
        assertEquals(0, status.pendingCount)
        assertEquals(env.clock.millis(), status.lastWriteTimeMs)
        assertEquals(setOf("fit_water_1", "fit_water_2"), env.gateway.storedRecords.keys)
        assertTrue(env.gateway.deletedClientIdBatches.isEmpty())
        assertEquals(3, env.syncRepo.getAllSync().size)
    }

    @Test
    fun `edit upserts with higher version and delete removes from Health Connect`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.waterRepo.seed(
            entry(id = 10L, epochDay = todayEpochDay, amountMl = 250),
            entry(id = 11L, epochDay = todayEpochDay, amountMl = 500)
        )
        val coordinator = env.createCoordinator(backgroundScope)

        coordinator.run(HydrationSyncTrigger.MANUAL)
        val v1 = env.gateway.storedRecords.getValue("fit_water_10").second

        env.clock.now = env.clock.now.plusSeconds(60)
        env.waterRepo.update(entry(id = 10L, epochDay = todayEpochDay, amountMl = 350))
        env.waterRepo.deleteById(11L)

        val secondStatus = coordinator.run(HydrationSyncTrigger.MANUAL)
        assertEquals(HydrationSyncStateStatus.IDLE, secondStatus.state)
        assertEquals(1, secondStatus.upsertedCount)
        assertEquals(1, secondStatus.deletedCount)
        val (updatedRecord, v2) = env.gateway.storedRecords.getValue("fit_water_10")
        assertEquals(350, updatedRecord.amountMl)
        assertTrue(v2 > v1)
        assertFalse(env.gateway.storedRecords.containsKey("fit_water_11"))
        assertNull(env.syncRepo.getByEntryIdSync(11L))
    }

    @Test
    fun `batch failure marks pending, reports ERROR, and retries on next run`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.waterRepo.seed(
            *(1L..150L).map { id ->
                entry(id = id, epochDay = todayEpochDay, amountMl = 200)
            }.toTypedArray()
        )
        env.gateway.failWriteBatchIndices = setOf(1)

        val coordinator = env.createCoordinator(backgroundScope)
        val partialStatus = coordinator.run(HydrationSyncTrigger.MANUAL)

        assertEquals(listOf(100, 50), env.gateway.upsertedBatchSizes())
        assertEquals(HydrationSyncStateStatus.ERROR, partialStatus.state)
        assertEquals(100, partialStatus.upsertedCount)
        assertEquals(50, partialStatus.pendingCount)
        assertEquals(50, env.syncRepo.getPendingSync().size)

        env.gateway.failWriteBatchIndices = emptySet()
        env.clock.now = env.clock.now.plusSeconds(30)
        val recovered = coordinator.run(HydrationSyncTrigger.MANUAL)

        assertEquals(HydrationSyncStateStatus.IDLE, recovered.state)
        assertEquals(50, recovered.upsertedCount)
        assertEquals(0, recovered.pendingCount)
        assertEquals(150, env.gateway.storedRecords.size)
    }

    @Test
    fun `removeAllExportedRecords deletes all HC hydration records, clears table, and clears timestamp`() = runTest {
        val env = TestEnv(hcEnabled = true, hcPermissionGranted = true)
        env.waterRepo.seed(entry(id = 1L, epochDay = todayEpochDay, amountMl = 400))
        val coordinator = env.createCoordinator(backgroundScope)

        coordinator.run(HydrationSyncTrigger.MANUAL)
        assertEquals(1, env.syncRepo.countAllSync())
        assertFalse(env.gateway.storedRecords.isEmpty())

        val removed = coordinator.removeAllExportedRecords()
        assertEquals(HydrationSyncStateStatus.IDLE, removed.state)
        assertEquals(1, removed.deletedCount)
        assertEquals(0, removed.pendingCount)
        assertNull(removed.lastWriteTimeMs)
        assertNull(env.appSettings.hcHydrationLastWriteMs.value)
        assertEquals(0, env.syncRepo.countAllSync())
        assertTrue(env.gateway.storedRecords.isEmpty())
        assertEquals(1, env.gateway.deleteAllCalls)
        assertEquals(1, env.gateway.deleteByIdsCalls)
    }

    @Test
    fun `start observes 30-day water log changes with 500ms debounce and serializes concurrent runs`() = runTest {
        val env = TestEnv(
            hcEnabled = true,
            hcPermissionGranted = true,
            debounceMs = 500L
        )
        val gate = CompletableDeferred<Unit>()
        env.gateway.onWriteSuspend = { gate.await() }

        val coordinator = env.createCoordinator(backgroundScope)
        coordinator.start()
        runCurrent()
        assertTrue(env.gateway.storedRecords.isEmpty())

        // Insert out-of-window (> 30 days) entry: must not trigger sync after 500ms
        env.waterRepo.insert(epochDay = todayEpochDay - 31L, amountMl = 250, loggedAtMs = 1_000L)
        advanceTimeBy(600L)
        runCurrent()
        assertEquals(0, env.gateway.writeCalls)

        // Rapid in-window changes coalesce into a single debounced sync after 500ms
        val idA = env.waterRepo.insert(epochDay = todayEpochDay, amountMl = 250, loggedAtMs = 1_000L)
        val idB = env.waterRepo.insert(epochDay = todayEpochDay, amountMl = 300, loggedAtMs = 2_000L)
        advanceTimeBy(400L)
        runCurrent()
        assertEquals(0, env.gateway.writeCalls)

        advanceTimeBy(150L)
        runCurrent()
        assertEquals(1, env.gateway.writeCalls)
        assertEquals(1, env.gateway.maxConcurrentWrites)

        // While write is blocked, enqueue concurrent run
        coroutineScope {
            val secondRun = async { coordinator.run(HydrationSyncTrigger.MANUAL) }
            runCurrent()
            assertEquals(1, env.gateway.maxConcurrentWrites)
            gate.complete(Unit)
            secondRun.await()
        }

        assertEquals(setOf("fit_water_$idA", "fit_water_$idB"), env.gateway.storedRecords.keys)
    }

    @Test
    fun `phase 48B settings keys are registered in BackupPreferenceRegistry`() {
        val writeEnabled = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "hc_hydration_write_enabled")
        assertTrue(writeEnabled is BackupPrefClassification.Included)
        assertEquals(PrefValueType.BOOLEAN, (writeEnabled as BackupPrefClassification.Included).valueType)

        val lastWrite = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "hc_hydration_last_write_ms")
        assertTrue(lastWrite is BackupPrefClassification.Excluded)
        assertFalse((lastWrite as BackupPrefClassification.Excluded).reason.isBlank())
    }

    private fun entry(
        id: Long,
        epochDay: Long,
        amountMl: Int = 250,
        loggedAt: Long = 0L
    ): WaterLogEntity = WaterLogEntity(
        id = id,
        date = epochDay,
        amountMl = amountMl,
        loggedAt = loggedAt,
        label = null
    )

    private inner class TestEnv(
        initialClock: Instant = Instant.parse("2026-12-13T12:00:00Z"),
        hcEnabled: Boolean = false,
        hcPermissionGranted: Boolean = false,
        private val debounceMs: Long = 0L
    ) {
        val clock = MutableHydrationClock(initialClock, zoneUtc)
        val appSettings = FakeHydrationAppSettings(initialEnabled = hcEnabled)
        val gateway = FakeHydrationGateway(permissionGranted = hcPermissionGranted)
        val waterRepo = FakeHydrationWaterLogRepository()
        val syncRepo = FakeHydrationSyncRepository()

        fun createCoordinator(scope: kotlinx.coroutines.CoroutineScope): DefaultHydrationSyncCoordinator =
            DefaultHydrationSyncCoordinator(
                gateway = gateway,
                waterLogRepository = waterRepo,
                hydrationSyncRepository = syncRepo,
                appSettings = appSettings,
                scope = scope,
                clock = clock,
                zoneIdProvider = { zoneUtc },
                waterLogChangeDebounceMs = debounceMs
            )
    }
}

private class MutableHydrationClock(
    var now: Instant,
    private val zoneId: ZoneId
) : Clock() {
    override fun getZone(): ZoneId = zoneId
    override fun withZone(zone: ZoneId): Clock = MutableHydrationClock(now, zone)
    override fun instant(): Instant = now
}

private class FakeHydrationGateway(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var permissionGranted: Boolean = false,
    var revokeOnWrite: Boolean = false,
    var failWriteBatchIndices: Set<Int> = emptySet(),
    var failDeleteBatchIndices: Set<Int> = emptySet(),
    var onWriteSuspend: (suspend () -> Unit)? = null
) : HealthConnectGateway {

    val storedRecords = LinkedHashMap<String, Pair<MappedHydrationRecord, Long>>()
    val upsertedBatches = mutableListOf<List<MappedHydrationRecord>>()
    val deletedClientIdBatches = mutableListOf<List<String>>()
    var hasPermissionCalls = 0
    var writeCalls = 0
    var deleteByIdsCalls = 0
    var deleteAllCalls = 0

    private val activeWrites = AtomicInteger(0)
    var maxConcurrentWrites = 0

    fun upsertedBatchSizes(): List<Int> = upsertedBatches.map { it.size }

    override fun stepsPermission(): String = "android.permission.health.READ_STEPS"
    override fun activeCaloriesPermission(): String = "android.permission.health.READ_ACTIVE_CALORIES_BURNED"

    override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> {
        error("Unused in coordinator unit tests")
    }

    override fun createHealthConnectSettingsIntent(): Intent = Intent()

    override suspend fun getAvailability(): HealthConnectAvailability = availability

    override suspend fun getGrantedPermissions(): Set<String> =
        if (permissionGranted) setOf(hydrationWritePermission()) else emptySet()

    override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
        HealthConnectTodayTotals(null, null, emptyList(), Instant.EPOCH)

    override suspend fun hasHydrationWritePermission(): Boolean {
        hasPermissionCalls += 1
        return permissionGranted
    }

    override suspend fun writeHydrationRecords(
        records: List<MappedHydrationRecord>,
        versions: Map<Long, Long>
    ): HydrationWriteResult {
        writeCalls += 1
        val concurrent = activeWrites.incrementAndGet()
        if (concurrent > maxConcurrentWrites) maxConcurrentWrites = concurrent
        try {
            onWriteSuspend?.invoke()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                return HydrationWriteResult.Unavailable
            }
            if (!permissionGranted || revokeOnWrite) {
                return HydrationWriteResult.PermissionRevoked()
            }
            val outcomes = ArrayList<HydrationBatchOutcome<MappedHydrationRecord>>()
            records.chunked(HYDRATION_WRITE_BATCH_SIZE).forEachIndexed { idx, batch ->
                upsertedBatches.add(batch)
                if (idx in failWriteBatchIndices) {
                    outcomes.add(HydrationBatchOutcome(batch, IOException("Simulated batch write error")))
                } else {
                    for (rec in batch) {
                        val ver = versions.getValue(rec.entryId)
                        storedRecords[rec.clientRecordId] = rec to ver
                    }
                    outcomes.add(HydrationBatchOutcome(batch, null))
                }
            }
            return HydrationWriteResult.Completed(outcomes)
        } finally {
            activeWrites.decrementAndGet()
        }
    }

    override suspend fun deleteHydrationByClientIds(clientRecordIds: List<String>): HydrationDeleteResult {
        deleteByIdsCalls += 1
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HydrationDeleteResult.Unavailable
        }
        if (!permissionGranted) {
            return HydrationDeleteResult.PermissionRevoked()
        }
        val outcomes = ArrayList<HydrationBatchOutcome<String>>()
        clientRecordIds.chunked(HYDRATION_WRITE_BATCH_SIZE).forEachIndexed { idx, batch ->
            deletedClientIdBatches.add(batch)
            if (idx in failDeleteBatchIndices) {
                outcomes.add(HydrationBatchOutcome(batch, IOException("Simulated batch delete error")))
            } else {
                for (id in batch) {
                    storedRecords.remove(id)
                }
                outcomes.add(HydrationBatchOutcome(batch, null))
            }
        }
        return HydrationDeleteResult.Completed(outcomes)
    }

    override suspend fun deleteAllOwnHydrationRecords(): HydrationDeleteResult {
        deleteAllCalls += 1
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HydrationDeleteResult.Unavailable
        }
        if (!permissionGranted) {
            return HydrationDeleteResult.PermissionRevoked()
        }
        storedRecords.clear()
        return HydrationDeleteResult.Completed(emptyList())
    }
}

private class FakeHydrationWaterLogRepository : WaterLogRepository {
    private val entriesFlow = MutableStateFlow<List<WaterLogEntity>>(emptyList())

    fun seed(vararg entries: WaterLogEntity) {
        entriesFlow.value = entries.toList()
    }

    override fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>> =
        entriesFlow.map { list -> list.filter { it.date == epochDay }.sortedWith(compareBy({ it.loggedAt }, { it.id })) }

    override fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>> =
        entriesFlow.map { list -> list.filter { it.date >= minEpochDay }.sortedWith(compareBy({ it.date }, { it.loggedAt }, { it.id })) }

    override fun observeTotalMlByDate(epochDay: Long): Flow<Int> =
        entriesFlow.map { list -> list.filter { it.date == epochDay }.sumOf { it.amountMl } }

    override suspend fun getTotalMlByDateSync(epochDay: Long): Int =
        entriesFlow.value.filter { it.date == epochDay }.sumOf { it.amountMl }

    override fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?> =
        entriesFlow.map { list ->
            list.filter { it.date == epochDay }
                .sortedWith(compareByDescending<WaterLogEntity> { it.loggedAt }.thenByDescending { it.id })
                .firstOrNull()
        }

    override suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity? =
        entriesFlow.value.filter { it.date == epochDay }
            .sortedWith(compareByDescending<WaterLogEntity> { it.loggedAt }.thenByDescending { it.id })
            .firstOrNull()

    override suspend fun getByIdSync(id: Long): WaterLogEntity? =
        entriesFlow.value.firstOrNull { it.id == id }

    override suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity> =
        entriesFlow.value.filter { it.date == epochDay }.sortedWith(compareBy({ it.loggedAt }, { it.id }))

    override suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity> =
        entriesFlow.value.filter { it.date in startEpochDay..endEpochDay }
            .sortedWith(compareBy({ it.date }, { it.loggedAt }, { it.id }))

    override suspend fun insert(epochDay: Long, amountMl: Int, loggedAtMs: Long, label: String?): Long {
        WaterLogValidation.validateAmountMl(amountMl)
        val nextId = (entriesFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L
        val inserted = WaterLogEntity(
            id = nextId,
            date = epochDay,
            amountMl = amountMl,
            loggedAt = loggedAtMs,
            label = WaterLogValidation.sanitizeLabel(label)
        )
        entriesFlow.value = entriesFlow.value + inserted
        return nextId
    }

    override suspend fun update(entry: WaterLogEntity) {
        WaterLogValidation.validateAmountMl(entry.amountMl)
        entriesFlow.value = entriesFlow.value.map { if (it.id == entry.id) entry else it }
    }

    override suspend fun deleteById(id: Long): Int {
        val before = entriesFlow.value.size
        entriesFlow.value = entriesFlow.value.filterNot { it.id == id }
        return before - entriesFlow.value.size
    }

    override suspend fun countAllSync(): Int = entriesFlow.value.size
}

private class FakeHydrationSyncRepository : HydrationSyncRepository {
    private val stateMap = LinkedHashMap<Long, HydrationSyncState>()
    private val flow = MutableStateFlow<List<HydrationSyncState>>(emptyList())

    override fun observeAll(): Flow<List<HydrationSyncState>> = flow.asStateFlow()
    override fun observePendingCount(): Flow<Int> = flow.map { list -> list.count { it.pending } }
    override fun observeSyncedCount(): Flow<Int> =
        flow.map { list -> list.count { !it.pending && it.lastWrittenVersionMs > 0L } }

    override suspend fun getAllSync(): List<HydrationSyncState> =
        stateMap.values.sortedBy { it.entryId }

    override suspend fun getByEntryIdSync(entryId: Long): HydrationSyncState? = stateMap[entryId]

    override suspend fun getPendingSync(): List<HydrationSyncState> =
        stateMap.values.filter { it.pending }.sortedBy { it.entryId }

    override suspend fun upsert(state: HydrationSyncState) {
        stateMap[state.entryId] = state
        flow.value = getAllSync()
    }

    override suspend fun upsertAll(states: List<HydrationSyncState>) {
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

private class FakeHydrationAppSettings(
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

    private val _hcHydrationWriteEnabled = MutableStateFlow(initialEnabled)
    override val hcHydrationWriteEnabled: StateFlow<Boolean> = _hcHydrationWriteEnabled.asStateFlow()
    override fun setHcHydrationWriteEnabled(enabled: Boolean) { _hcHydrationWriteEnabled.value = enabled }

    private val _hcHydrationLastWriteMs = MutableStateFlow(initialLastWriteMs)
    override val hcHydrationLastWriteMs: StateFlow<Long?> = _hcHydrationLastWriteMs.asStateFlow()
    override fun setHcHydrationLastWriteMs(timestampMs: Long?) {
        _hcHydrationLastWriteMs.value = timestampMs?.takeIf { it > 0L }
    }
}
