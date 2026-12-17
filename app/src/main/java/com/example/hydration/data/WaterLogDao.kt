package com.example.hydration.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WaterLogDao {

    @Query("SELECT * FROM water_log WHERE date = :epochDay ORDER BY logged_at ASC, id ASC")
    fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_log WHERE date >= :minEpochDay ORDER BY date ASC, logged_at ASC, id ASC")
    fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>>

    @Query("SELECT COALESCE(SUM(amount_ml), 0) FROM water_log WHERE date = :epochDay")
    fun observeTotalMlByDate(epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount_ml), 0) FROM water_log WHERE date = :epochDay")
    suspend fun getTotalMlByDateSync(epochDay: Long): Int

    @Query("SELECT * FROM water_log WHERE date = :epochDay ORDER BY logged_at DESC, id DESC LIMIT 1")
    fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?>

    @Query("SELECT * FROM water_log WHERE date = :epochDay ORDER BY logged_at DESC, id DESC LIMIT 1")
    suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity?

    @Query("SELECT * FROM water_log WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: Long): WaterLogEntity?

    @Query("SELECT * FROM water_log WHERE date = :epochDay ORDER BY logged_at ASC, id ASC")
    suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity>

    @Query("SELECT * FROM water_log WHERE date BETWEEN :startEpochDay AND :endEpochDay ORDER BY date ASC, logged_at ASC, id ASC")
    suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: WaterLogEntity): Long

    @Update
    suspend fun update(entry: WaterLogEntity)

    @Query("DELETE FROM water_log WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM water_log")
    suspend fun countAllSync(): Int
}
