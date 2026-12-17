package com.example.hydration.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

interface WaterLogRepository {
    fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>>
    fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>>
    fun observeTotalMlByDate(epochDay: Long): Flow<Int>
    suspend fun getTotalMlByDateSync(epochDay: Long): Int
    fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?>
    suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity?
    suspend fun getByIdSync(id: Long): WaterLogEntity?
    suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity>
    suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity>
    suspend fun insert(epochDay: Long, amountMl: Int, loggedAtMs: Long, label: String? = null): Long
    suspend fun update(entry: WaterLogEntity)
    suspend fun deleteById(id: Long): Int
    suspend fun countAllSync(): Int
}

object WaterLogValidation {
    const val MIN_AMOUNT_ML = 1
    const val MAX_AMOUNT_ML = 10_000
    const val MAX_LABEL_LENGTH = 60

    fun validateAmountMl(amountMl: Int) {
        require(amountMl in MIN_AMOUNT_ML..MAX_AMOUNT_ML) {
            "Water amountMl must be in $MIN_AMOUNT_ML..$MAX_AMOUNT_ML, got $amountMl"
        }
    }

    fun sanitizeLabel(raw: String?): String? {
        return raw?.trim()
            ?.take(MAX_LABEL_LENGTH)
            ?.trimEnd()
            ?.ifEmpty { null }
    }
}

class DefaultWaterLogRepository(
    private val dao: WaterLogDao
) : WaterLogRepository {

    override fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>> =
        dao.observeByDate(epochDay)

    override fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>> =
        dao.observeFromDate(minEpochDay)

    override fun observeTotalMlByDate(epochDay: Long): Flow<Int> =
        dao.observeTotalMlByDate(epochDay)

    override suspend fun getTotalMlByDateSync(epochDay: Long): Int =
        dao.getTotalMlByDateSync(epochDay)

    override fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?> =
        dao.observeLatestByDate(epochDay)

    override suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity? =
        dao.getLatestByDateSync(epochDay)

    override suspend fun getByIdSync(id: Long): WaterLogEntity? =
        dao.getByIdSync(id)

    override suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity> =
        dao.getByDateSync(epochDay)

    override suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity> =
        dao.getInRangeSync(startEpochDay, endEpochDay)

    override suspend fun insert(
        epochDay: Long,
        amountMl: Int,
        loggedAtMs: Long,
        label: String?
    ): Long {
        WaterLogValidation.validateAmountMl(amountMl)
        val sanitizedLabel = WaterLogValidation.sanitizeLabel(label)
        return dao.insert(
            WaterLogEntity(
                date = epochDay,
                amountMl = amountMl,
                loggedAt = loggedAtMs,
                label = sanitizedLabel
            )
        )
    }

    override suspend fun update(entry: WaterLogEntity) {
        WaterLogValidation.validateAmountMl(entry.amountMl)
        val sanitizedLabel = WaterLogValidation.sanitizeLabel(entry.label)
        dao.update(entry.copy(label = sanitizedLabel))
    }

    override suspend fun deleteById(id: Long): Int =
        dao.deleteById(id)

    override suspend fun countAllSync(): Int =
        dao.countAllSync()
}

object NoOpWaterLogRepository : WaterLogRepository {
    private val emptyEntries = MutableStateFlow<List<WaterLogEntity>>(emptyList())
    private val zeroTotal = MutableStateFlow(0)
    private val nullLatest = MutableStateFlow<WaterLogEntity?>(null)

    override fun observeByDate(epochDay: Long): Flow<List<WaterLogEntity>> = emptyEntries
    override fun observeFromDate(minEpochDay: Long): Flow<List<WaterLogEntity>> = emptyEntries
    override fun observeTotalMlByDate(epochDay: Long): Flow<Int> = zeroTotal
    override suspend fun getTotalMlByDateSync(epochDay: Long): Int = 0
    override fun observeLatestByDate(epochDay: Long): Flow<WaterLogEntity?> = nullLatest
    override suspend fun getLatestByDateSync(epochDay: Long): WaterLogEntity? = null
    override suspend fun getByIdSync(id: Long): WaterLogEntity? = null
    override suspend fun getByDateSync(epochDay: Long): List<WaterLogEntity> = emptyList()
    override suspend fun getInRangeSync(startEpochDay: Long, endEpochDay: Long): List<WaterLogEntity> = emptyList()
    override suspend fun insert(epochDay: Long, amountMl: Int, loggedAtMs: Long, label: String?): Long = 0L
    override suspend fun update(entry: WaterLogEntity) = Unit
    override suspend fun deleteById(id: Long): Int = 0
    override suspend fun countAllSync(): Int = 0
}
