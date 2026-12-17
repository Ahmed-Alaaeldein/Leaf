package com.example.healthconnect.hydration.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.healthconnect.hydration.domain.HydrationSyncState

@Entity(
    tableName = "hc_hydration_sync_state",
    indices = [
        Index(value = ["client_record_id"], unique = true),
        Index(value = ["entry_epoch_day"]),
        Index(value = ["pending"])
    ]
)
data class HydrationSyncEntity(
    @PrimaryKey
    @ColumnInfo(name = "entry_id")
    val entryId: Long,

    @ColumnInfo(name = "client_record_id")
    val clientRecordId: String,

    @ColumnInfo(name = "entry_epoch_day")
    val entryEpochDay: Long,

    @ColumnInfo(name = "content_hash")
    val contentHash: String,

    @ColumnInfo(name = "last_written_version_ms")
    val lastWrittenVersionMs: Long,

    @ColumnInfo(name = "last_synced_at")
    val lastSyncedAt: Long,

    @ColumnInfo(name = "pending")
    val pending: Boolean
)

fun HydrationSyncEntity.toDomain(): HydrationSyncState = HydrationSyncState(
    entryId = entryId,
    clientRecordId = clientRecordId,
    entryEpochDay = entryEpochDay,
    contentHash = contentHash,
    lastWrittenVersionMs = lastWrittenVersionMs,
    lastSyncedAt = lastSyncedAt,
    pending = pending
)

fun HydrationSyncState.toEntity(): HydrationSyncEntity = HydrationSyncEntity(
    entryId = entryId,
    clientRecordId = clientRecordId,
    entryEpochDay = entryEpochDay,
    contentHash = contentHash,
    lastWrittenVersionMs = lastWrittenVersionMs,
    lastSyncedAt = lastSyncedAt,
    pending = pending
)
