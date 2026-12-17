package com.example.healthconnect.hydration.domain

data class HydrationSyncState(
    val entryId: Long,
    val clientRecordId: String,
    val entryEpochDay: Long,
    val contentHash: String,
    val lastWrittenVersionMs: Long,
    val lastSyncedAt: Long,
    val pending: Boolean
)

data class HydrationUpsertCandidate(
    val record: MappedHydrationRecord,
    val clientRecordVersionMs: Long
)

data class HydrationReconcilePlan(
    val toUpsert: List<HydrationUpsertCandidate>,
    val toDelete: List<HydrationSyncState>,
    val unchanged: List<HydrationSyncState>
)

/**
 * Pure reconciler comparing current in-scope water log entries against the local hydration sync table.
 *
 * Rules:
 * - Only entries with `epochDay >= todayEpochDay - 30` are in scope; older sync rows are left
 *   untouched (neither updated nor deleted).
 * - `toUpsert`: new entries, entries whose content hash changed, or entries still `pending` retry.
 * - `toDelete`: in-scope sync rows whose `entryId` is no longer present in `water_log`.
 * - `unchanged`: non-pending sync rows whose hash matches the current water log entry.
 * - `clientRecordVersionMs` uses write-time epoch millis (`nowEpochMs`), clamped above
 *   `previousVersionMs + 1` so Health Connect never ignores an update on clock skew or same-ms writes.
 */
object HydrationSyncReconciler {

    fun reconcile(
        inScopeEntries: List<MappedHydrationRecord>,
        syncStates: List<HydrationSyncState>,
        todayEpochDay: Long,
        nowEpochMs: Long
    ): HydrationReconcilePlan {
        val cutoffEpochDay = HydrationSyncConstants.scopeCutoffEpochDay(todayEpochDay)
        val scopedEntries = inScopeEntries
            .filter { it.epochDay >= cutoffEpochDay }
            .sortedBy { it.entryId }

        val syncByEntryId = syncStates.associateBy { it.entryId }
        val seenEntryIds = HashSet<Long>(scopedEntries.size)

        val toUpsert = ArrayList<HydrationUpsertCandidate>()
        val unchanged = ArrayList<HydrationSyncState>()

        for (entry in scopedEntries) {
            seenEntryIds.add(entry.entryId)
            val existing = syncByEntryId[entry.entryId]
            if (existing == null) {
                toUpsert.add(
                    HydrationUpsertCandidate(
                        record = entry,
                        clientRecordVersionMs = nextVersionMs(previousVersionMs = 0L, nowEpochMs = nowEpochMs)
                    )
                )
            } else if (
                existing.pending ||
                existing.contentHash != entry.contentHash ||
                existing.lastWrittenVersionMs <= 0L
            ) {
                toUpsert.add(
                    HydrationUpsertCandidate(
                        record = entry,
                        clientRecordVersionMs = nextVersionMs(
                            previousVersionMs = existing.lastWrittenVersionMs,
                            nowEpochMs = nowEpochMs
                        )
                    )
                )
            } else {
                unchanged.add(existing)
            }
        }

        val toDelete = syncStates
            .asSequence()
            .filter { it.entryId !in seenEntryIds && it.entryEpochDay >= cutoffEpochDay }
            .sortedBy { it.entryId }
            .toList()

        return HydrationReconcilePlan(
            toUpsert = toUpsert,
            toDelete = toDelete,
            unchanged = unchanged
        )
    }

    fun nextVersionMs(previousVersionMs: Long, nowEpochMs: Long): Long {
        val safeNow = nowEpochMs.coerceAtLeast(1L)
        val minNext = previousVersionMs.coerceAtLeast(0L) + 1L
        return maxOf(safeNow, minNext)
    }

    fun stateAfterUpsertSuccess(
        record: MappedHydrationRecord,
        writtenVersionMs: Long,
        syncedAtMs: Long
    ): HydrationSyncState = HydrationSyncState(
        entryId = record.entryId,
        clientRecordId = record.clientRecordId,
        entryEpochDay = record.epochDay,
        contentHash = record.contentHash,
        lastWrittenVersionMs = writtenVersionMs,
        lastSyncedAt = syncedAtMs,
        pending = false
    )

    fun stateAfterUpsertFailure(
        record: MappedHydrationRecord,
        previousState: HydrationSyncState?
    ): HydrationSyncState = if (previousState != null) {
        previousState.copy(
            entryEpochDay = record.epochDay,
            pending = true
        )
    } else {
        HydrationSyncState(
            entryId = record.entryId,
            clientRecordId = record.clientRecordId,
            entryEpochDay = record.epochDay,
            contentHash = "",
            lastWrittenVersionMs = 0L,
            lastSyncedAt = 0L,
            pending = true
        )
    }

    fun stateAfterDeleteFailure(previousState: HydrationSyncState): HydrationSyncState =
        previousState.copy(pending = true)
}
