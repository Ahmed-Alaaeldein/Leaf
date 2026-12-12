package com.example.bodymeasurements.data

import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.BodyMeasurementValidator
import com.example.bodymeasurements.domain.PlausibilityTier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

interface BodyMeasurementRepository {
    fun observeAllAdopted(): Flow<List<BodyMeasurementRecord>>
    fun observeAdoptedForMetric(metricType: BodyMeasurementMetricType): Flow<List<BodyMeasurementRecord>>
    fun observePending(): Flow<List<BodyMeasurementRecord>>
    fun observePendingCount(): Flow<Int>

    suspend fun insertManual(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        measuredAtMs: Long,
        epochDay: Long,
        note: String?,
        createdAt: Long,
        sourceLabel: String? = null
    ): Long

    suspend fun insertPendingImportsIgnore(records: List<BodyMeasurementRecord>): List<Long>
    suspend fun getAdoptedByMetricSync(metricType: BodyMeasurementMetricType): List<BodyMeasurementRecord>
    suspend fun getPendingSync(): List<BodyMeasurementRecord>
    suspend fun getByIdSync(id: Long): BodyMeasurementRecord?
    suspend fun getExistingHcRecordIds(metricType: BodyMeasurementMetricType): Set<String>
    suspend fun getNearbyNonDismissedSync(
        metricType: BodyMeasurementMetricType,
        minTimeMs: Long,
        maxTimeMs: Long
    ): List<BodyMeasurementRecord>

    suspend fun updateImportStatus(id: Long, status: BodyMeasurementImportStatus)
    suspend fun updateImportStatusBatch(ids: List<Long>, status: BodyMeasurementImportStatus)
    suspend fun deleteById(id: Long): Int
    suspend fun countAllSync(): Int
}

class DefaultBodyMeasurementRepository(
    private val dao: BodyMeasurementDao
) : BodyMeasurementRepository {

    override fun observeAllAdopted(): Flow<List<BodyMeasurementRecord>> =
        dao.observeAllAdopted().map { list -> list.mapNotNull { it.toDomainOrNull() } }

    override fun observeAdoptedForMetric(metricType: BodyMeasurementMetricType): Flow<List<BodyMeasurementRecord>> =
        dao.observeAdoptedForMetric(metricType.dbKey).map { list -> list.mapNotNull { it.toDomainOrNull() } }

    override fun observePending(): Flow<List<BodyMeasurementRecord>> =
        dao.observePending().map { list -> list.mapNotNull { it.toDomainOrNull() } }

    override fun observePendingCount(): Flow<Int> = dao.observePendingCount()

    override suspend fun insertManual(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        measuredAtMs: Long,
        epochDay: Long,
        note: String?,
        createdAt: Long,
        sourceLabel: String?
    ): Long {
        val tier = BodyMeasurementValidator.classifyCanonical(metricType, canonicalValue)
        require(tier != PlausibilityTier.IMPOSSIBLE) {
            "Cannot insert impossible value $canonicalValue for $metricType"
        }
        val sanitizedSourceLabel = sourceLabel?.trim()?.take(MAX_SOURCE_LABEL_LENGTH)?.ifEmpty { null }
        val entity = BodyMeasurementEntity(
            metricType = metricType.dbKey,
            valueCanonical = canonicalValue,
            unitCode = metricType.canonicalUnit.code,
            measuredAtMs = measuredAtMs,
            epochDay = epochDay,
            sourceType = BodyMeasurementSourceType.MANUAL.dbValue,
            sourcePackage = null,
            sourceLabel = sanitizedSourceLabel,
            hcRecordId = null,
            importStatus = BodyMeasurementImportStatus.ADOPTED.dbValue,
            isUnusual = tier == PlausibilityTier.UNUSUAL,
            note = note?.let { BodyMeasurementValidator.sanitizeNote(it) },
            createdAt = createdAt
        )
        return dao.insert(entity)
    }

    override suspend fun insertPendingImportsIgnore(records: List<BodyMeasurementRecord>): List<Long> {
        if (records.isEmpty()) return emptyList()
        return dao.insertAllIgnore(records.map { BodyMeasurementEntity.fromDomain(it) })
    }

    override suspend fun getAdoptedByMetricSync(metricType: BodyMeasurementMetricType): List<BodyMeasurementRecord> =
        dao.getAdoptedByMetricSync(metricType.dbKey).mapNotNull { it.toDomainOrNull() }

    override suspend fun getPendingSync(): List<BodyMeasurementRecord> =
        dao.getPendingSync().mapNotNull { it.toDomainOrNull() }

    override suspend fun getByIdSync(id: Long): BodyMeasurementRecord? =
        dao.getByIdSync(id)?.toDomainOrNull()

    override suspend fun getExistingHcRecordIds(metricType: BodyMeasurementMetricType): Set<String> =
        dao.getExistingHcRecordIds(metricType.dbKey).toHashSet()

    override suspend fun getNearbyNonDismissedSync(
        metricType: BodyMeasurementMetricType,
        minTimeMs: Long,
        maxTimeMs: Long
    ): List<BodyMeasurementRecord> =
        dao.getNearbyNonDismissedSync(metricType.dbKey, minTimeMs, maxTimeMs).mapNotNull { it.toDomainOrNull() }

    override suspend fun updateImportStatus(id: Long, status: BodyMeasurementImportStatus) {
        dao.updateImportStatus(id, status.dbValue)
    }

    override suspend fun updateImportStatusBatch(ids: List<Long>, status: BodyMeasurementImportStatus) {
        if (ids.isEmpty()) return
        ids.chunked(SQLITE_MAX_BIND_PARAMS).forEach { chunk ->
            dao.updateImportStatusBatch(chunk, status.dbValue)
        }
    }

    override suspend fun deleteById(id: Long): Int = dao.deleteById(id)

    override suspend fun countAllSync(): Int = dao.countAllSync()

    companion object {
        private const val SQLITE_MAX_BIND_PARAMS = 900
        const val MAX_SOURCE_LABEL_LENGTH = 60
    }
}

object NoOpBodyMeasurementRepository : BodyMeasurementRepository {
    private val emptyRecords = MutableStateFlow<List<BodyMeasurementRecord>>(emptyList())
    private val zeroCount = MutableStateFlow(0)

    override fun observeAllAdopted(): Flow<List<BodyMeasurementRecord>> = emptyRecords
    override fun observeAdoptedForMetric(metricType: BodyMeasurementMetricType): Flow<List<BodyMeasurementRecord>> = emptyRecords
    override fun observePending(): Flow<List<BodyMeasurementRecord>> = emptyRecords
    override fun observePendingCount(): Flow<Int> = zeroCount
    override suspend fun insertManual(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        measuredAtMs: Long,
        epochDay: Long,
        note: String?,
        createdAt: Long,
        sourceLabel: String?
    ): Long = 0L

    override suspend fun insertPendingImportsIgnore(records: List<BodyMeasurementRecord>): List<Long> = emptyList()
    override suspend fun getAdoptedByMetricSync(metricType: BodyMeasurementMetricType): List<BodyMeasurementRecord> = emptyList()
    override suspend fun getPendingSync(): List<BodyMeasurementRecord> = emptyList()
    override suspend fun getByIdSync(id: Long): BodyMeasurementRecord? = null
    override suspend fun getExistingHcRecordIds(metricType: BodyMeasurementMetricType): Set<String> = emptySet()
    override suspend fun getNearbyNonDismissedSync(
        metricType: BodyMeasurementMetricType,
        minTimeMs: Long,
        maxTimeMs: Long
    ): List<BodyMeasurementRecord> = emptyList()
    override suspend fun updateImportStatus(id: Long, status: BodyMeasurementImportStatus) = Unit
    override suspend fun updateImportStatusBatch(ids: List<Long>, status: BodyMeasurementImportStatus) = Unit
    override suspend fun deleteById(id: Long): Int = 0
    override suspend fun countAllSync(): Int = 0
}
