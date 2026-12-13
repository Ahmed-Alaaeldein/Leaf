package com.example.healthconnect.nutrition.data

import com.example.healthconnect.nutrition.domain.NutritionSyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

interface NutritionSyncRepository {
    fun observeAll(): Flow<List<NutritionSyncState>>
    fun observePendingCount(): Flow<Int>
    fun observeSyncedCount(): Flow<Int>
    suspend fun getAllSync(): List<NutritionSyncState>
    suspend fun getByEntryIdSync(entryId: Long): NutritionSyncState?
    suspend fun getPendingSync(): List<NutritionSyncState>
    suspend fun upsert(state: NutritionSyncState)
    suspend fun upsertAll(states: List<NutritionSyncState>)
    suspend fun deleteByEntryId(entryId: Long)
    suspend fun deleteByEntryIds(entryIds: List<Long>)
    suspend fun clearAll()
    suspend fun countAllSync(): Int
}

class DefaultNutritionSyncRepository(
    private val dao: NutritionSyncDao
) : NutritionSyncRepository {

    override fun observeAll(): Flow<List<NutritionSyncState>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observePendingCount(): Flow<Int> = dao.observePendingCount()

    override fun observeSyncedCount(): Flow<Int> = dao.observeSyncedCount()

    override suspend fun getAllSync(): List<NutritionSyncState> =
        dao.getAllSync().map { it.toDomain() }

    override suspend fun getByEntryIdSync(entryId: Long): NutritionSyncState? =
        dao.getByEntryIdSync(entryId)?.toDomain()

    override suspend fun getPendingSync(): List<NutritionSyncState> =
        dao.getPendingSync().map { it.toDomain() }

    override suspend fun upsert(state: NutritionSyncState) {
        dao.upsert(state.toEntity())
    }

    override suspend fun upsertAll(states: List<NutritionSyncState>) {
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

object NoOpNutritionSyncRepository : NutritionSyncRepository {
    override fun observeAll(): Flow<List<NutritionSyncState>> = flowOf(emptyList())
    override fun observePendingCount(): Flow<Int> = flowOf(0)
    override fun observeSyncedCount(): Flow<Int> = flowOf(0)
    override suspend fun getAllSync(): List<NutritionSyncState> = emptyList()
    override suspend fun getByEntryIdSync(entryId: Long): NutritionSyncState? = null
    override suspend fun getPendingSync(): List<NutritionSyncState> = emptyList()
    override suspend fun upsert(state: NutritionSyncState) {}
    override suspend fun upsertAll(states: List<NutritionSyncState>) {}
    override suspend fun deleteByEntryId(entryId: Long) {}
    override suspend fun deleteByEntryIds(entryIds: List<Long>) {}
    override suspend fun clearAll() {}
    override suspend fun countAllSync(): Int = 0
}
