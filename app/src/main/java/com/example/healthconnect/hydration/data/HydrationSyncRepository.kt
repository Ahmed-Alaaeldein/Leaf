package com.example.healthconnect.hydration.data

import com.example.healthconnect.hydration.domain.HydrationSyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

interface HydrationSyncRepository {
    fun observeAll(): Flow<List<HydrationSyncState>>
    fun observePendingCount(): Flow<Int>
    fun observeSyncedCount(): Flow<Int>
    suspend fun getAllSync(): List<HydrationSyncState>
    suspend fun getByEntryIdSync(entryId: Long): HydrationSyncState?
    suspend fun getPendingSync(): List<HydrationSyncState>
    suspend fun upsert(state: HydrationSyncState)
    suspend fun upsertAll(states: List<HydrationSyncState>)
    suspend fun deleteByEntryId(entryId: Long)
    suspend fun deleteByEntryIds(entryIds: List<Long>)
    suspend fun clearAll()
    suspend fun countAllSync(): Int
}

class DefaultHydrationSyncRepository(
    private val dao: HydrationSyncDao
) : HydrationSyncRepository {

    override fun observeAll(): Flow<List<HydrationSyncState>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observePendingCount(): Flow<Int> = dao.observePendingCount()

    override fun observeSyncedCount(): Flow<Int> = dao.observeSyncedCount()

    override suspend fun getAllSync(): List<HydrationSyncState> =
        dao.getAllSync().map { it.toDomain() }

    override suspend fun getByEntryIdSync(entryId: Long): HydrationSyncState? =
        dao.getByEntryIdSync(entryId)?.toDomain()

    override suspend fun getPendingSync(): List<HydrationSyncState> =
        dao.getPendingSync().map { it.toDomain() }

    override suspend fun upsert(state: HydrationSyncState) {
        dao.upsert(state.toEntity())
    }

    override suspend fun upsertAll(states: List<HydrationSyncState>) {
        if (states.isEmpty()) return
        states.chunked(SQL_BIND_CHUNK_SIZE).forEach { chunk ->
            dao.upsertAll(chunk.map { it.toEntity() })
        }
    }

    override suspend fun deleteByEntryId(entryId: Long) {
        dao.deleteByEntryId(entryId)
    }

    override suspend fun deleteByEntryIds(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        entryIds.chunked(SQL_BIND_CHUNK_SIZE).forEach { chunk ->
            dao.deleteByEntryIds(chunk)
        }
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }

    override suspend fun countAllSync(): Int = dao.countAllSync()

    companion object {
        private const val SQL_BIND_CHUNK_SIZE = 500
    }
}

object NoOpHydrationSyncRepository : HydrationSyncRepository {
    override fun observeAll(): Flow<List<HydrationSyncState>> = flowOf(emptyList())
    override fun observePendingCount(): Flow<Int> = flowOf(0)
    override fun observeSyncedCount(): Flow<Int> = flowOf(0)
    override suspend fun getAllSync(): List<HydrationSyncState> = emptyList()
    override suspend fun getByEntryIdSync(entryId: Long): HydrationSyncState? = null
    override suspend fun getPendingSync(): List<HydrationSyncState> = emptyList()
    override suspend fun upsert(state: HydrationSyncState) {}
    override suspend fun upsertAll(states: List<HydrationSyncState>) {}
    override suspend fun deleteByEntryId(entryId: Long) {}
    override suspend fun deleteByEntryIds(entryIds: List<Long>) {}
    override suspend fun clearAll() {}
    override suspend fun countAllSync(): Int = 0
}
