package com.example.healthconnect.nutrition.domain

import com.example.diary.data.DiaryRepository
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.nutrition.data.NutritionSyncRepository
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

interface NutritionSyncCoordinator {
    val status: StateFlow<NutritionSyncStatus>

    fun start()
    fun requestSync(trigger: NutritionSyncTrigger)
    suspend fun run(trigger: NutritionSyncTrigger = NutritionSyncTrigger.MANUAL): NutritionSyncStatus
    suspend fun syncNow(): NutritionSyncStatus = run(NutritionSyncTrigger.MANUAL)
    suspend fun removeAllExportedRecords(): NutritionSyncStatus
}

object NoOpNutritionSyncCoordinator : NutritionSyncCoordinator {
    private val _status = MutableStateFlow(NutritionSyncStatus())
    override val status: StateFlow<NutritionSyncStatus> = _status.asStateFlow()

    override fun start() {}
    override fun requestSync(trigger: NutritionSyncTrigger) {}
    override suspend fun run(trigger: NutritionSyncTrigger): NutritionSyncStatus = _status.value
    override suspend fun removeAllExportedRecords(): NutritionSyncStatus = _status.value
}

class DefaultNutritionSyncCoordinator(
    private val gateway: HealthConnectGateway,
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val nutritionSyncRepository: NutritionSyncRepository,
    private val appSettings: AppSettings,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val diaryChangeDebounceMs: Long = DEFAULT_DIARY_CHANGE_DEBOUNCE_MS
) : NutritionSyncCoordinator {

    private val _status = MutableStateFlow(
        NutritionSyncStatus(
            state = if (appSettings.hcNutritionWriteEnabled.value) {
                NutritionSyncStateStatus.IDLE
            } else {
                NutritionSyncStateStatus.DISABLED
            },
            lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value
        )
    )
    override val status: StateFlow<NutritionSyncStatus> = _status.asStateFlow()

    private val started = AtomicBoolean(false)
    private val executionMutex = Mutex()
    private val queueLock = Mutex()
    private val debounceLock = Mutex()

    private var activeDeferred: CompletableDeferred<NutritionSyncStatus>? = null
    private var queuedDeferred: CompletableDeferred<NutritionSyncStatus>? = null
    private var debounceJob: Job? = null

    @OptIn(FlowPreview::class)
    override fun start() {
        if (!started.compareAndSet(false, true)) return

        scope.launch {
            appSettings.hcNutritionWriteEnabled
                .drop(1)
                .collect { enabled ->
                    if (enabled) {
                        cancelPendingDebounce()
                        requestSync(NutritionSyncTrigger.SETTING_ENABLED)
                    } else {
                        cancelPendingDebounce()
                        val pending = safePendingCount()
                        _status.value = NutritionSyncStatus(
                            state = NutritionSyncStateStatus.DISABLED,
                            lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                            upsertedCount = 0,
                            deletedCount = 0,
                            pendingCount = pending
                        )
                    }
                }
        }

        scope.launch {
            val changesFlow = diaryRepository
                .observeRecentEntries(maxEpochDay = Long.MAX_VALUE, limit = 1)
                .drop(1)
            val debouncedFlow = if (diaryChangeDebounceMs > 0L) {
                changesFlow.debounce(diaryChangeDebounceMs)
            } else {
                changesFlow
            }
            debouncedFlow.collect {
                if (appSettings.hcNutritionWriteEnabled.value) {
                    scope.launch {
                        run(NutritionSyncTrigger.DIARY_CHANGE)
                    }
                }
            }
        }

        requestSync(NutritionSyncTrigger.APP_START)
    }

    override fun requestSync(trigger: NutritionSyncTrigger) {
        if (trigger == NutritionSyncTrigger.DIARY_CHANGE && diaryChangeDebounceMs > 0L) {
            scope.launch {
                debounceLock.withLock {
                    debounceJob?.cancel()
                    debounceJob = scope.launch {
                        delay(diaryChangeDebounceMs)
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

    override suspend fun run(trigger: NutritionSyncTrigger): NutritionSyncStatus {
        val (deferred, isRunner) = enqueueOrJoinRun()
        if (!isRunner) {
            return deferred.await()
        }

        executionMutex.withLock {
            var currentDeferred: CompletableDeferred<NutritionSyncStatus>? = deferred
            var lastStatus = _status.value
            try {
                while (currentDeferred != null) {
                    val result = try {
                        executeRunOnce()
                    } catch (e: CancellationException) {
                        currentDeferred.cancel(e)
                        throw e
                    } catch (_: Throwable) {
                        NutritionSyncStatus(
                            state = NutritionSyncStateStatus.ERROR,
                            lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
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

    override suspend fun removeAllExportedRecords(): NutritionSyncStatus {
        cancelPendingDebounce()
        return executionMutex.withLock {
            _status.value = _status.value.copy(state = NutritionSyncStateStatus.SYNCING)
            val existingStates = nutritionSyncRepository.getAllSync()
            val knownClientIds = existingStates.map { it.clientRecordId }

            val rangeResult = try {
                gateway.deleteAllOwnNutritionRecords()
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NutritionDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                NutritionDeleteResult.Completed(
                    listOf(NutritionBatchOutcome(emptyList(), error = e))
                )
            }

            when (rangeResult) {
                NutritionDeleteResult.Unavailable -> {
                    val unavailableStatus = NutritionSyncStatus(
                        state = NutritionSyncStateStatus.UNAVAILABLE,
                        lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                        pendingCount = safePendingCount()
                    )
                    _status.value = unavailableStatus
                    return@withLock unavailableStatus
                }
                is NutritionDeleteResult.PermissionRevoked -> {
                    val noPermStatus = NutritionSyncStatus(
                        state = NutritionSyncStateStatus.NO_PERMISSION,
                        lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                        pendingCount = safePendingCount()
                    )
                    _status.value = noPermStatus
                    return@withLock noPermStatus
                }
                is NutritionDeleteResult.Completed -> Unit
            }

            val rangeHadError = rangeResult.batches.any { !it.isSuccess }
            var byIdsUnavailable = false
            var byIdsRevoked = false
            var byIdsHadError = false

            if (!rangeHadError && knownClientIds.isNotEmpty()) {
                val byIdsResult = try {
                    gateway.deleteNutritionByClientIds(knownClientIds)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SecurityException) {
                    NutritionDeleteResult.PermissionRevoked()
                } catch (e: Exception) {
                    NutritionDeleteResult.Completed(
                        listOf(NutritionBatchOutcome(knownClientIds, error = e))
                    )
                }
                when (byIdsResult) {
                    NutritionDeleteResult.Unavailable -> byIdsUnavailable = true
                    is NutritionDeleteResult.PermissionRevoked -> byIdsRevoked = true
                    is NutritionDeleteResult.Completed -> {
                        byIdsHadError = byIdsResult.batches.any { !it.isSuccess }
                    }
                }
            }

            val resultStatus = when {
                byIdsUnavailable -> NutritionSyncStatus(
                    state = NutritionSyncStateStatus.UNAVAILABLE,
                    lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                byIdsRevoked -> NutritionSyncStatus(
                    state = NutritionSyncStateStatus.NO_PERMISSION,
                    lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                rangeHadError || byIdsHadError -> NutritionSyncStatus(
                    state = NutritionSyncStateStatus.ERROR,
                    lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                    pendingCount = safePendingCount()
                )
                else -> {
                    nutritionSyncRepository.clearAll()
                    appSettings.setHcNutritionLastWriteMs(null)
                    val idleOrDisabled = if (appSettings.hcNutritionWriteEnabled.value) {
                        NutritionSyncStateStatus.IDLE
                    } else {
                        NutritionSyncStateStatus.DISABLED
                    }
                    NutritionSyncStatus(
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

    private suspend fun executeRunOnce(): NutritionSyncStatus {
        if (!appSettings.hcNutritionWriteEnabled.value) {
            val disabledStatus = NutritionSyncStatus(
                state = NutritionSyncStateStatus.DISABLED,
                lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = disabledStatus
            return disabledStatus
        }

        _status.value = _status.value.copy(state = NutritionSyncStateStatus.SYNCING)

        val availability = try {
            gateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            HealthConnectAvailability.UNAVAILABLE
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            val unavailableStatus = NutritionSyncStatus(
                state = NutritionSyncStateStatus.UNAVAILABLE,
                lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = unavailableStatus
            return unavailableStatus
        }

        val hasPermission = try {
            gateway.hasNutritionWritePermission()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        if (!hasPermission) {
            val noPermStatus = NutritionSyncStatus(
                state = NutritionSyncStateStatus.NO_PERMISSION,
                lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
                upsertedCount = 0,
                deletedCount = 0,
                pendingCount = safePendingCount()
            )
            _status.value = noPermStatus
            return noPermStatus
        }

        if (foodsRepository.importState.value is ImportState.Importing) {
            foodsRepository.importState.first { it !is ImportState.Importing }
        }

        val zoneId = zoneIdProvider()
        val nowInstant = clock.instant()
        val nowMs = nowInstant.toEpochMilli()
        val todayEpochDay = nowInstant.atZone(zoneId).toLocalDate().toEpochDay()
        val cutoffEpochDay = NutritionSyncConstants.scopeCutoffEpochDay(todayEpochDay)

        val inScopeRawEntries = diaryRepository.getEntriesInRange(
            startEpochDay = cutoffEpochDay,
            endEpochDay = Long.MAX_VALUE
        )

        val distinctFoodIds = inScopeRawEntries.map { it.foodId }.distinct()
        val nutrientAmounts = if (distinctFoodIds.isEmpty()) {
            emptyList()
        } else {
            distinctFoodIds.chunked(FOOD_QUERY_BATCH_SIZE).flatMap { chunk ->
                foodsRepository.getNutrientsForFoodIds(chunk)
            }
        }
        val nutrientsByFoodId = NutritionRecordMapper.groupNutrientsByFoodId(nutrientAmounts)

        // Entries with zero mapped nutrients are treated as absent so nothing is written
        // and any previously synced record for that entry is deleted.
        val mappedNonEmpty = inScopeRawEntries.mapNotNull { entry ->
            val mapped = NutritionRecordMapper.map(
                entry = entry,
                nutrientsPer100g = nutrientsByFoodId[entry.foodId].orEmpty(),
                zoneId = zoneId
            )
            mapped.takeIf { it.nutrients.isNotEmpty() }
        }

        val syncStates = nutritionSyncRepository.getAllSync()
        val syncByEntryId = syncStates.associateBy { it.entryId }
        val plan = NutritionSyncReconciler.reconcile(
            inScopeEntries = mappedNonEmpty,
            syncStates = syncStates,
            todayEpochDay = todayEpochDay,
            nowEpochMs = nowMs
        )

        if (!appSettings.hcNutritionWriteEnabled.value) {
            val disabledStatus = NutritionSyncStatus(
                state = NutritionSyncStateStatus.DISABLED,
                lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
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
                gateway.writeNutritionRecords(upsertRecords, upsertVersions)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NutritionWriteResult.PermissionRevoked()
            } catch (e: Exception) {
                NutritionWriteResult.Completed(
                    upsertRecords.chunked(NUTRITION_WRITE_BATCH_SIZE).map {
                        NutritionBatchOutcome(items = it, error = e)
                    }
                )
            }

            when (writeResult) {
                NutritionWriteResult.Unavailable -> {
                    unavailable = true
                }
                is NutritionWriteResult.PermissionRevoked -> {
                    totalUpserted += applyUpsertBatches(
                        batches = writeResult.completedBatches,
                        versionsByEntryId = upsertVersions,
                        syncByEntryId = syncByEntryId,
                        syncedAtMs = nowMs
                    ).first
                    permissionRevoked = true
                }
                is NutritionWriteResult.Completed -> {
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
                gateway.deleteNutritionByClientIds(clientIdsToDelete)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NutritionDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                NutritionDeleteResult.Completed(
                    clientIdsToDelete.chunked(NUTRITION_WRITE_BATCH_SIZE).map {
                        NutritionBatchOutcome(items = it, error = e)
                    }
                )
            }

            when (deleteResult) {
                NutritionDeleteResult.Unavailable -> {
                    unavailable = true
                }
                is NutritionDeleteResult.PermissionRevoked -> {
                    totalDeleted += applyDeleteBatches(
                        batches = deleteResult.completedBatches,
                        stateByClientId = stateByClientId
                    ).first
                    permissionRevoked = true
                }
                is NutritionDeleteResult.Completed -> {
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
            appSettings.setHcNutritionLastWriteMs(nowMs)
        }

        val pendingAfter = safePendingCount()
        val finalState = when {
            !appSettings.hcNutritionWriteEnabled.value -> NutritionSyncStateStatus.DISABLED
            permissionRevoked -> NutritionSyncStateStatus.NO_PERMISSION
            unavailable -> NutritionSyncStateStatus.UNAVAILABLE
            hadBatchFailure || pendingAfter > 0 -> NutritionSyncStateStatus.ERROR
            else -> NutritionSyncStateStatus.IDLE
        }

        val finalStatus = NutritionSyncStatus(
            state = finalState,
            lastWriteTimeMs = appSettings.hcNutritionLastWriteMs.value,
            upsertedCount = totalUpserted,
            deletedCount = totalDeleted,
            pendingCount = pendingAfter
        )
        _status.value = finalStatus
        return finalStatus
    }

    private suspend fun applyUpsertBatches(
        batches: List<NutritionBatchOutcome<MappedNutritionRecord>>,
        versionsByEntryId: Map<Long, Long>,
        syncByEntryId: Map<Long, NutritionSyncState>,
        syncedAtMs: Long
    ): Pair<Int, Boolean> {
        var successCount = 0
        var anyFailed = false
        for (batch in batches) {
            if (batch.items.isEmpty()) continue
            if (batch.isSuccess) {
                val successStates = batch.items.map { record ->
                    NutritionSyncReconciler.stateAfterUpsertSuccess(
                        record = record,
                        writtenVersionMs = versionsByEntryId.getValue(record.entryId),
                        syncedAtMs = syncedAtMs
                    )
                }
                nutritionSyncRepository.upsertAll(successStates)
                successCount += successStates.size
            } else {
                anyFailed = true
                val failureStates = batch.items.map { record ->
                    NutritionSyncReconciler.stateAfterUpsertFailure(
                        record = record,
                        previousState = syncByEntryId[record.entryId]
                    )
                }
                nutritionSyncRepository.upsertAll(failureStates)
            }
        }
        return successCount to anyFailed
    }

    private suspend fun applyDeleteBatches(
        batches: List<NutritionBatchOutcome<String>>,
        stateByClientId: Map<String, NutritionSyncState>
    ): Pair<Int, Boolean> {
        var deletedCount = 0
        var anyFailed = false
        for (batch in batches) {
            if (batch.items.isEmpty()) continue
            val matchedStates = batch.items.mapNotNull { stateByClientId[it] }
            if (matchedStates.isEmpty()) continue
            if (batch.isSuccess) {
                nutritionSyncRepository.deleteByEntryIds(matchedStates.map { it.entryId })
                deletedCount += matchedStates.size
            } else {
                anyFailed = true
                nutritionSyncRepository.upsertAll(
                    matchedStates.map { NutritionSyncReconciler.stateAfterDeleteFailure(it) }
                )
            }
        }
        return deletedCount to anyFailed
    }

    private suspend fun enqueueOrJoinRun(): Pair<CompletableDeferred<NutritionSyncStatus>, Boolean> =
        queueLock.withLock {
            if (activeDeferred == null) {
                val fresh = CompletableDeferred<NutritionSyncStatus>()
                activeDeferred = fresh
                fresh to true
            } else {
                val next = queuedDeferred ?: CompletableDeferred<NutritionSyncStatus>().also {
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
        nutritionSyncRepository.getPendingSync().size
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        0
    }

    companion object {
        const val DEFAULT_DIARY_CHANGE_DEBOUNCE_MS = 500L
        private const val FOOD_QUERY_BATCH_SIZE = 500
    }
}
