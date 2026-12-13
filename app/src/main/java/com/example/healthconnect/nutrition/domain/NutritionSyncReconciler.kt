package com.example.healthconnect.nutrition.domain

data class NutritionSyncState(
    val entryId: Long,
    val clientRecordId: String,
    val entryEpochDay: Long,
    val contentHash: String,
    val lastWrittenVersionMs: Long,
    val lastSyncedAt: Long,
    val pending: Boolean
)

data class NutritionUpsertCandidate(
    val record: MappedNutritionRecord,
    val clientRecordVersionMs: Long
)

data class NutritionReconcilePlan(
    val toUpsert: List<NutritionUpsertCandidate>,
    val toDelete: List<NutritionSyncState>,
    val unchanged: List<NutritionSyncState>
)

/**
 * Pure reconciler comparing current in-scope diary entries against the local sync table.
 *
 * Rules:
 * - Only entries with `epochDay >= todayEpochDay - 30` are in scope; older sync rows are left
 *   untouched (neither updated nor deleted).
 * - `toUpsert`: new entries, entries whose content hash changed, or entries still `pending` retry.
 * - `toDelete`: in-scope sync rows whose `entryId` is no longer present in the diary.
 * - `unchanged`: non-pending sync rows whose hash matches the current diary entry.
 * - `clientRecordVersionMs` uses write-time epoch millis (`nowEpochMs`), clamped above
 *   `previousVersionMs + 1` so Health Connect never ignores an update on clock skew or same-ms writes.
 */
object NutritionSyncReconciler {

    fun reconcile(
        inScopeEntries: List<MappedNutritionRecord>,
        syncStates: List<NutritionSyncState>,
        todayEpochDay: Long,
        nowEpochMs: Long
    ): NutritionReconcilePlan {
        val cutoffEpochDay = NutritionSyncConstants.scopeCutoffEpochDay(todayEpochDay)
        val scopedEntries = inScopeEntries
            .filter { it.epochDay >= cutoffEpochDay }
            .sortedBy { it.entryId }

        val syncByEntryId = syncStates.associateBy { it.entryId }
        val seenEntryIds = HashSet<Long>(scopedEntries.size)

        val toUpsert = ArrayList<NutritionUpsertCandidate>()
        val unchanged = ArrayList<NutritionSyncState>()

        for (entry in scopedEntries) {
            seenEntryIds.add(entry.entryId)
            val existing = syncByEntryId[entry.entryId]
            if (existing == null) {
                toUpsert.add(
                    NutritionUpsertCandidate(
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
                    NutritionUpsertCandidate(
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

        return NutritionReconcilePlan(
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
        record: MappedNutritionRecord,
        writtenVersionMs: Long,
        syncedAtMs: Long
    ): NutritionSyncState = NutritionSyncState(
        entryId = record.entryId,
        clientRecordId = record.clientRecordId,
        entryEpochDay = record.epochDay,
        contentHash = record.contentHash,
        lastWrittenVersionMs = writtenVersionMs,
        lastSyncedAt = syncedAtMs,
        pending = false
    )

    fun stateAfterUpsertFailure(
        record: MappedNutritionRecord,
        previousState: NutritionSyncState?
    ): NutritionSyncState = if (previousState != null) {
        previousState.copy(
            entryEpochDay = record.epochDay,
            pending = true
        )
    } else {
        NutritionSyncState(
            entryId = record.entryId,
            clientRecordId = record.clientRecordId,
            entryEpochDay = record.epochDay,
            contentHash = "",
            lastWrittenVersionMs = 0L,
            lastSyncedAt = 0L,
            pending = true
        )
    }

    fun stateAfterDeleteFailure(previousState: NutritionSyncState): NutritionSyncState =
        previousState.copy(pending = true)
}
