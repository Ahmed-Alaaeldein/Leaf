package com.example.bodymeasurements.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyMeasurementDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: BodyMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: BodyMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<BodyMeasurementEntity>): List<Long>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE import_status = 'ADOPTED' " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    fun observeAllAdopted(): Flow<List<BodyMeasurementEntity>>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE metric_type = :metricType AND import_status = 'ADOPTED' " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    fun observeAdoptedForMetric(metricType: String): Flow<List<BodyMeasurementEntity>>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE import_status = 'PENDING' " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    fun observePending(): Flow<List<BodyMeasurementEntity>>

    @Query(
        "SELECT COUNT(*) FROM body_measurements " +
            "WHERE import_status = 'PENDING'"
    )
    fun observePendingCount(): Flow<Int>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE metric_type = :metricType AND import_status = 'ADOPTED' " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    suspend fun getAdoptedByMetricSync(metricType: String): List<BodyMeasurementEntity>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE import_status = 'PENDING' " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    suspend fun getPendingSync(): List<BodyMeasurementEntity>

    @Query("SELECT * FROM body_measurements WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: Long): BodyMeasurementEntity?

    @Query(
        "SELECT hc_record_id FROM body_measurements " +
            "WHERE metric_type = :metricType AND hc_record_id IS NOT NULL"
    )
    suspend fun getExistingHcRecordIds(metricType: String): List<String>

    @Query(
        "SELECT * FROM body_measurements " +
            "WHERE metric_type = :metricType " +
            "AND import_status IN ('PENDING', 'ADOPTED') " +
            "AND measured_at_ms BETWEEN :minTimeMs AND :maxTimeMs " +
            "ORDER BY measured_at_ms DESC, id DESC"
    )
    suspend fun getNearbyNonDismissedSync(
        metricType: String,
        minTimeMs: Long,
        maxTimeMs: Long
    ): List<BodyMeasurementEntity>

    @Query("UPDATE body_measurements SET import_status = :status WHERE id = :id")
    suspend fun updateImportStatus(id: Long, status: String)

    @Query("UPDATE body_measurements SET import_status = :status WHERE id IN (:ids)")
    suspend fun updateImportStatusBatch(ids: List<Long>, status: String)

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM body_measurements")
    suspend fun countAllSync(): Int
}
