package com.example.healthconnect.hydration.domain

import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.hydration.data.HydrationSyncRepository
import com.example.hydration.data.WaterLogRepository
import com.example.settings.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

interface HydrationSyncCoordinator {
    val status: StateFlow<HydrationSyncStatus>

    fun start()
    fun requestSync(trigger: HydrationSyncTrigger)
    suspend fun run(trigger: HydrationSyncTrigger = HydrationSyncTrigger.MANUAL): HydrationSyncStatus
    suspend fun syncNow(): HydrationSyncStatus = run(HydrationSyncTrigger.MANUAL)
    suspend fun removeAllExportedRecords(): HydrationSyncStatus
}

object NoOpHydrationSyncCoordinator : HydrationSyncCoordinator {
    private val _status = MutableStateFlow(HydrationSyncStatus())
    override val status: StateFlow<HydrationSyncStatus> = _status.asStateFlow()

    override fun start() {}
    override fun requestSync(trigger: HydrationSyncTrigger) {}
    override suspend fun run(trigger: HydrationSyncTrigger): HydrationSyncStatus = _status.value
    override suspend fun removeAllExportedRecords(): HydrationSyncStatus = _status.value
}

class DefaultHydrationSyncCoordinator(
    private val gateway: HealthConnectGateway,
    private val waterLogRepository: WaterLogRepository,
    private val hydrationSyncRepository: HydrationSyncRepository,
    private val appSettings: AppSettings,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val waterLogChangeDebounceMs: Long = DEFAULT_WATER_LOG_CHANGE_DEBOUNCE_MS
) : HydrationSyncCoordinator {

    private val _status = MutableStateFlow(
        HydrationSyncStatus(
            state = if (appSettings.hcHydrationWriteEnabled.value) {
                HydrationSyncStateStatus.IDLE
            } else {
                HydrationSyncStateStatus.DISABLED
            },
            lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value
        )
    )
    override val status: StateFlow<HydrationSyncStatus> = _status.asStateFlow()

    private val started = AtomicBoolean(false)
    private val executionMutex = Mutex()
    private val queueLock = Mutex()
    private val debounceLock = Mutex()

    private var activeDeferred: CompletableDeferred<HydrationSyncStatus>? = null
    private var queuedDeferred: CompletableDeferred<HydrationSyncStatus>? = null
    private var debounceJob: Job? = null

    @OptIn(FlowPreview::class)
    override fun start() {
        if (!started.compareAndSet(false, true)) return

        scope.launch {
            appSettings.hcHydrationWriteEnabled
                .drop(1)
                .collect { enabled ->
                    if (enabled) {
                        cancelPendingDebounce()
                        requestSync(HydrationSyncTrigger.SETTING_ENABLED)
                    } else {
                        cancelPendingDebounce()
                        val pending = safePendingCount()
                        _status.value = HydrationSyncStatus(
                            state = HydrationSyncStateStatus.DISABLED,
                            lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                            upsertedCount = 0,
                            deletedCount = 0,
                            pendingCount = pending
                        )
                    }
                }
        }

        scope.launch {
            val initialTodayEpochDay = clock.instant().atZone(zoneIdProvider()).toLocalDate().toEpochDay()
            val initialCutoffEpochDay = HydrationSyncConstants.scopeCutoffEpochDay(initialTodayEpochDay)
            val changesFlow = waterLogRepository
                .observeFromDate(minEpochDay = initialCutoffEpochDay)
                .drop(1)
            val debouncedFlow = if (waterLogChangeDebounceMs > 0L) {
                changesFlow.debounce(waterLogChangeDebounceMs)
            } else {
                changesFlow
            }
            debouncedFlow.collect {
                if (appSettings.hcHydrationWriteEnabled.value) {
                    scope.launch {
                        run(HydrationSyncTrigger.WATER_LOG_CHANGE)
                    }
                }
            }
        }

        requestSync(HydrationSyncTrigger.APP_START)
    }

    override fun requestSync(trigger: HydrationSyncTrigger) {
        if (trigger == HydrationSyncTrigger.WATER_LOG_CHANGE && waterLogChangeDebounceMs > 0L) {
            scope.launch {
                debounceLock.withLock {
                    debounceJob?.cancel()
                    debounceJob = scope.launch {
                        delay(waterLogChangeDebounceMs)
                        run(trigger)
                    }
                }
            }
            return
        }

        scope.launch {
            run(trigger)
        }
    }

    override suspend fun run(trigger: HydrationSyncTrigger): HydrationSyncStatus {
        val (deferred, isRunner) = enqueueOrJoinRun()
        if (!isRunner) {
            return deferred.await()
        }

        executionMutex.withLock {
            var currentDeferred: CompletableDeferred<HydrationSyncStatus>? = deferred
            var lastStatus = _status.value
            try {
                while (currentDeferred != null) {
                    val result = try {
                        executeRunOnce()
                    } catch (e: CancellationException) {
                        currentDeferred.cancel(e)
                        throw e
                    } catch (_: Throwable) {
                        HydrationSyncStatus(
                            state = HydrationSyncStateStatus.ERROR,
                            lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                            pendingCount = safePendingCount()
                        ).also { _status.value = it }
                    }
                    lastStatus = result
                    currentDeferred.complete(result)

                    currentDeferred = queueLock.withLock {
                        val next = queuedDeferred
                        if (next != null) {
                            activeDeferred = next
                            queuedDeferred = null
                            next
                        } else {
                            activeDeferred = null
                            null
                        }
                    }
                }
                return lastStatus
            } finally {
                withContext(NonCancellable) {
                    queueLock.withLock {
                        val active = activeDeferred
                        if (active != null && !active.isCompleted) {
                            active.cancel()
                        }
                        val queued = queuedDeferred
                        if (queued != null && !queued.isCompleted) {
                            queued.cancel()
                        }
                        activeDeferred = null
                        queuedDeferred = null
                    }
                }
            }
        }
    }

    override suspend fun removeAllExportedRecords(): HydrationSyncStatus {
        cancelPendingDebounce()
        return executionMutex.withLock {
            _status.value = _status.value.copy(state = HydrationSyncStateStatus.SYNCING)
            val existingStates = hydrationSyncRepository.getAllSync()
            val knownClientIds = existingStates.map { it.clientRecordId }

            val rangeResult = try {
                gateway.deleteAllOwnHydrationRecords()
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                HydrationDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                HydrationDeleteResult.Completed(
                    listOf(HydrationBatchOutcome(emptyList(), error = e))
                )
            }

            when (rangeResult) {
                HydrationDeleteResult.Unavailable -> {
                    val unavailableStatus = HydrationSyncStatus(
                        state = HydrationSyncStateStatus.UNAVAILABLE,
                        lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                        pendingCount = safePendingCount()
                    )
                    _status.value = unavailableStatus
                    return@withLock unavailableStatus
                }
                is HydrationDeleteResult.PermissionRevoked -> {
                    val noPermStatus = HydrationSyncStatus(
                        state = HydrationSyncStateStatus.NO_PERMISSION,
                        lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                        pendingCount = safePendingCount()
                    )
                    _status.value = noPermStatus
                    return@withLock noPermStatus
                }
                is HydrationDeleteResult.Completed -> Unit
            }

            val rangeHadError = rangeResult.batches.any { !it.isSuccess }
            var byIdsUnavailable = false
            var byIdsRevoked = false
            var byIdsHadError = false

            if (!rangeHadError && knownClientIds.isNotEmpty()) {
                val byIdsResult = try {
                    gateway.deleteHydrationByClientIds(knownClientIds)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SecurityException) {
                    HydrationDeleteResult.PermissionRevoked()
                } catch (e: Exception) {
                    HydrationDeleteResult.Completed(
                        listOf(HydrationBatchOutcome(knownClientIds, error = e))
                    )
                }
                when (byIdsResult) {
                    HydrationDeleteResult.Unavailable -> byIdsUnavailable = true
                    is HydrationDeleteResult.PermissionRevoked -> byIdsRevoked = true
                    is HydrationDeleteResult.Completed -> {
                        byIdsHadError = byIdsResult.batches.any { !it.isSuccess }
                    }
                }
            }

            val resultStatus = when {
                byIdsUnavailable -> HydrationSyncStatus(
                    state = HydrationSyncStateStatus.UNAVAILABLE,
                    lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                byIdsRevoked -> HydrationSyncStatus(
                    state = HydrationSyncStateStatus.NO_PERMISSION,
                    lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                rangeHadError || byIdsHadError -> HydrationSyncStatus(
                    state = HydrationSyncStateStatus.ERROR,
                    lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                else -> {
                    hydrationSyncRepository.clearAll()
                    appSettings.setHcHydrationLastWriteMs(null)
                    val idleOrDisabled = if (appSettings.hcHydrationWriteEnabled.value) {
                        HydrationSyncStateStatus.IDLE
                    } else {
                        HydrationSyncStateStatus.DISABLED
                    }
                    HydrationSyncStatus(
                        state = idleOrDisabled,
                        lastWriteTimeMs = null,
                        upsertedCount = 0,
                        deletedCount = knownClientIds.size,
                        pendingCount = 0
                    )
                }
            }
            _status.value = resultStatus
            resultStatus
        }
    }

    private suspend fun executeRunOnce(): HydrationSyncStatus {
        if (!appSettings.hcHydrationWriteEnabled.value) {
            val disabledStatus = HydrationSyncStatus(
                state = HydrationSyncStateStatus.DISABLED,
                lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = disabledStatus
            return disabledStatus
        }

        _status.value = _status.value.copy(state = HydrationSyncStateStatus.SYNCING)

        val availability = try {
            gateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            HealthConnectAvailability.UNAVAILABLE
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            val unavailableStatus = HydrationSyncStatus(
                state = HydrationSyncStateStatus.UNAVAILABLE,
                lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = unavailableStatus
            return unavailableStatus
        }

        val hasPermission = try {
            gateway.hasHydrationWritePermission()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        if (!hasPermission) {
            val noPermStatus = HydrationSyncStatus(
                state = HydrationSyncStateStatus.NO_PERMISSION,
                lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = noPermStatus
            return noPermStatus
        }

        val zoneId = zoneIdProvider()
        val nowInstant = clock.instant()
        val nowMs = nowInstant.toEpochMilli()
        val todayEpochDay = nowInstant.atZone(zoneId).toLocalDate().toEpochDay()
        val cutoffEpochDay = HydrationSyncConstants.scopeCutoffEpochDay(todayEpochDay)

        val inScopeRawEntries = waterLogRepository.getInRangeSync(
            startEpochDay = cutoffEpochDay,
            endEpochDay = Long.MAX_VALUE
        )
        val mappedEntries = inScopeRawEntries.mapNotNull { entry ->
            if (entry.amountMl <= 0) {
                null
            } else {
                HydrationRecordMapper.map(entry = entry, zoneId = zoneId)
            }
        }

        val syncStates = hydrationSyncRepository.getAllSync()
        val syncByEntryId = syncStates.associateBy { it.entryId }
        val plan = HydrationSyncReconciler.reconcile(
            inScopeEntries = mappedEntries,
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = nowMs
        )

        if (!appSettings.hcHydrationWriteEnabled.value) {
            val disabledStatus = HydrationSyncStatus(
                state = HydrationSyncStateStatus.DISABLED,
                lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = disabledStatus
            return disabledStatus
        }

        var totalUpserted = 0
        var totalDeleted = 0
        var hadBatchFailure = false
        var unavailable = false
        var permissionRevoked = false

        if (plan.toUpsert.isNotEmpty()) {
            val upsertRecords = plan.toUpsert.map { it.record }
            val upsertVersions = plan.toUpsert.associate { it.record.entryId to it.clientRecordVersionMs }

            val writeResult = try {
                gateway.writeHydrationRecords(upsertRecords, upsertVersions)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                HydrationWriteResult.PermissionRevoked()
            } catch (e: Exception) {
                HydrationWriteResult.Completed(
                    upsertRecords.chunked(HYDRATION_WRITE_BATCH_SIZE).map {
                        HydrationBatchOutcome(items = it, error = e)
                    }
                )
            }

            when (writeResult) {
                HydrationWriteResult.Unavailable -> {
                    unavailable = true
                }
                is HydrationWriteResult.PermissionRevoked -> {
                    totalUpserted += applyUpsertBatches(
                        batches = writeResult.completedBatches,
                        versionsByEntryId = upsertVersions,
                        syncByEntryId = syncByEntryId,
                        syncedAtMs = nowMs
                    ).first
                    permissionRevoked = true
                }
                is HydrationWriteResult.Completed -> {
                    val (upserted, failed) = applyUpsertBatches(
                        batches = writeResult.batches,
                        versionsByEntryId = upsertVersions,
                        syncByEntryId = syncByEntryId,
                        syncedAtMs = nowMs
                    )
                    totalUpserted += upserted
                    if (failed) hadBatchFailure = true
                }
            }
        }

        if (!unavailable && !permissionRevoked && plan.toDelete.isNotEmpty()) {
            val stateByClientId = plan.toDelete.associateBy { it.clientRecordId }
            val clientIdsToDelete = plan.toDelete.map { it.clientRecordId }

            val deleteResult = try {
                gateway.deleteHydrationByClientIds(clientIdsToDelete)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                HydrationDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                HydrationDeleteResult.Completed(
                    clientIdsToDelete.chunked(HYDRATION_WRITE_BATCH_SIZE).map {
                        HydrationBatchOutcome(items = it, error = e)
                    }
                )
            }

            when (deleteResult) {
                HydrationDeleteResult.Unavailable -> {
                    unavailable = true
                }
                is HydrationDeleteResult.PermissionRevoked -> {
                    totalDeleted += applyDeleteBatches(
                        batches = deleteResult.completedBatches,
                        stateByClientId = stateByClientId
                    ).first
                    permissionRevoked = true
                }
                is HydrationDeleteResult.Completed -> {
                    val (deleted, failed) = applyDeleteBatches(
                        batches = deleteResult.batches,
                        stateByClientId = stateByClientId
                    )
                    totalDeleted += deleted
                    if (failed) hadBatchFailure = true
                }
            }
        }

        if (totalUpserted > 0 || totalDeleted > 0) {
            appSettings.setHcHydrationLastWriteMs(nowMs)
        }

        val pendingAfter = safePendingCount()
        val finalState = when {
            !appSettings.hcHydrationWriteEnabled.value -> HydrationSyncStateStatus.DISABLED
            permissionRevoked -> HydrationSyncStateStatus.NO_PERMISSION
            unavailable -> HydrationSyncStateStatus.UNAVAILABLE
            hadBatchFailure || pendingAfter > 0 -> HydrationSyncStateStatus.ERROR
            else -> HydrationSyncStateStatus.IDLE
        }

        val finalStatus = HydrationSyncStatus(
            state = finalState,
            lastWriteTimeMs = appSettings.hcHydrationLastWriteMs.value,
            upsertedCount = totalUpserted,
            deletedCount = totalDeleted,
            pendingCount = pendingAfter
        )
        _status.value = finalStatus
        return finalStatus
    }

    private suspend fun applyUpsertBatches(
        batches: List<HydrationBatchOutcome<MappedHydrationRecord>>,
        versionsByEntryId: Map<Long, Long>,
        syncByEntryId: Map<Long, HydrationSyncState>,
        syncedAtMs: Long
    ): Pair<Int, Boolean> {
        var successCount = 0
        var anyFailed = false
        for (batch in batches) {
            if (batch.items.isEmpty()) continue
            if (batch.isSuccess) {
                val successStates = batch.items.map { record ->
                    HydrationSyncReconciler.stateAfterUpsertSuccess(
                        record = record,
                        writtenVersionMs = versionsByEntryId.getValue(record.entryId),
                        syncedAtMs = syncedAtMs
                    )
                }
                hydrationSyncRepository.upsertAll(successStates)
                successCount += successStates.size
            } else {
                anyFailed = true
                val failureStates = batch.items.map { record ->
                    HydrationSyncReconciler.stateAfterUpsertFailure(
                        record = record,
                        previousState = syncByEntryId[record.entryId]
                    )
                }
                hydrationSyncRepository.upsertAll(failureStates)
            }
        }
        return successCount to anyFailed
    }

    private suspend fun applyDeleteBatches(
        batches: List<HydrationBatchOutcome<String>>,
        stateByClientId: Map<String, HydrationSyncState>
    ): Pair<Int, Boolean> {
        var deletedCount = 0
        var anyFailed = false
        for (batch in batches) {
            if (batch.items.isEmpty()) continue
            val matchedStates = batch.items.mapNotNull { stateByClientId[it] }
            if (matchedStates.isEmpty()) continue
            if (batch.isSuccess) {
                hydrationSyncRepository.deleteByEntryIds(matchedStates.map { it.entryId })
                deletedCount += matchedStates.size
            } else {
                anyFailed = true
                hydrationSyncRepository.upsertAll(
                    matchedStates.map { HydrationSyncReconciler.stateAfterDeleteFailure(it) }
                )
            }
        }
        return deletedCount to anyFailed
    }

    private suspend fun enqueueOrJoinRun(): Pair<CompletableDeferred<HydrationSyncStatus>, Boolean> =
        queueLock.withLock {
            if (activeDeferred == null) {
                val fresh = CompletableDeferred<HydrationSyncStatus>()
                activeDeferred = fresh
                fresh to true
            } else {
                val next = queuedDeferred ?: CompletableDeferred<HydrationSyncStatus>().also {
                    queuedDeferred = it
                }
                next to false
            }
        }

    private suspend fun cancelPendingDebounce() {
        debounceLock.withLock {
            debounceJob?.cancel()
            debounceJob = null
        }
    }

    private suspend fun safePendingCount(): Int = try {
        hydrationSyncRepository.getPendingSync().size
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        0
    }

    companion object {
        const val DEFAULT_WATER_LOG_CHANGE_DEBOUNCE_MS = 500L
    }
}
