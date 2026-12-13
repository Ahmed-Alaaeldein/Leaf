package com.example.healthconnect.nutrition.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NutritionSyncDao {

    @Query("SELECT * FROM hc_nutrition_sync_state ORDER BY entry_id ASC")
    suspend fun getAllSync(): List<NutritionSyncEntity>

    @Query("SELECT * FROM hc_nutrition_sync_state ORDER BY entry_id ASC")
    fun observeAll(): Flow<List<NutritionSyncEntity>>

    @Query("SELECT COUNT(*) FROM hc_nutrition_sync_state WHERE pending = 1")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hc_nutrition_sync_state WHERE pending = 0 AND last_written_version_ms > 0")
    fun observeSyncedCount(): Flow<Int>

    @Query("SELECT * FROM hc_nutrition_sync_state WHERE entry_id = :entryId LIMIT 1")
    suspend fun getByEntryIdSync(entryId: Long): NutritionSyncEntity?

    @Query("SELECT * FROM hc_nutrition_sync_state WHERE pending = 1 ORDER BY entry_id ASC")
    suspend fun getPendingSync(): List<NutritionSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NutritionSyncEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<NutritionSyncEntity>)

    @Query("DELETE FROM hc_nutrition_sync_state WHERE entry_id = :entryId")
    suspend fun deleteByEntryId(entryId: Long): Int

    @Query("DELETE FROM hc_nutrition_sync_state WHERE entry_id IN (:entryIds)")
    suspend fun deleteByEntryIds(entryIds: List<Long>): Int

    @Query("DELETE FROM hc_nutrition_sync_state")
    suspend fun clearAll(): Int

    @Query("SELECT COUNT(*) FROM hc_nutrition_sync_state")
    suspend fun countAllSync(): Int
}
