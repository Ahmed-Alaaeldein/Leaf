package com.example.bodymeasurements

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.BodyMeasurementValidator
import com.example.bodymeasurements.domain.PlausibilityTier
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.CircumferenceUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class FakeBodyMeasurementRepository(
    initialRecords: List<BodyMeasurementRecord> = emptyList()
) : BodyMeasurementRepository {
    private val recordsFlow = MutableStateFlow(initialRecords)
    private var nextId = (initialRecords.maxOfOrNull { it.id } ?: 0L) + 1L

    fun allRecords(): List<BodyMeasurementRecord> = recordsFlow.value

    override fun observeAllAdopted(): Flow<List<BodyMeasurementRecord>> =
        recordsFlow.map { list ->
            list.filter { it.importStatus == BodyMeasurementImportStatus.ADOPTED }
                .sortedWith(compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }.thenByDescending { it.id })
        }

    override fun observeAdoptedForMetric(metricType: BodyMeasurementMetricType): Flow<List<BodyMeasurementRecord>> =
        observeAllAdopted().map { list -> list.filter { it.metricType == metricType } }

    override fun observePending(): Flow<List<BodyMeasurementRecord>> =
        recordsFlow.map { list ->
            list.filter { it.importStatus == BodyMeasurementImportStatus.PENDING }
                .sortedWith(compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }.thenByDescending { it.id })
        }

    override fun observePendingCount(): Flow<Int> = observePending().map { it.size }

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
        require(tier != PlausibilityTier.IMPOSSIBLE) { "Impossible value $canonicalValue" }
        val id = nextId++
        val sanitizedSource = sourceLabel?.trim()?.take(60)?.ifEmpty { null }
        val record = BodyMeasurementRecord(
            id = id,
            metricType = metricType,
            valueCanonical = canonicalValue,
            unitCode = metricType.canonicalUnit,
            measuredAtMs = measuredAtMs,
            epochDay = epochDay,
            sourceType = BodyMeasurementSourceType.MANUAL,
            sourceLabel = sanitizedSource,
            importStatus = BodyMeasurementImportStatus.ADOPTED,
            isUnusual = tier == PlausibilityTier.UNUSUAL,
            note = note?.let { BodyMeasurementValidator.sanitizeNote(it) },
            createdAt = createdAt
        )
        recordsFlow.value = recordsFlow.value + record
        return id
    }

    override suspend fun insertPendingImportsIgnore(records: List<BodyMeasurementRecord>): List<Long> {
        val updated = recordsFlow.value.toMutableList()
        val insertedIds = mutableListOf<Long>()
        for (rec in records) {
            val dup = rec.hcRecordId != null && updated.any {
                it.metricType == rec.metricType && it.hcRecordId == rec.hcRecordId
            }
            if (dup) {
                insertedIds.add(-1L)
            } else {
                val id = nextId++
                updated.add(rec.copy(id = id))
                insertedIds.add(id)
            }
        }
        recordsFlow.value = updated
        return insertedIds
    }

    override suspend fun getAdoptedByMetricSync(metricType: BodyMeasurementMetricType): List<BodyMeasurementRecord> =
        recordsFlow.value
            .filter { it.metricType == metricType && it.importStatus == BodyMeasurementImportStatus.ADOPTED }
            .sortedWith(compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }.thenByDescending { it.id })

    override suspend fun getPendingSync(): List<BodyMeasurementRecord> =
        recordsFlow.value
            .filter { it.importStatus == BodyMeasurementImportStatus.PENDING }
            .sortedWith(compareByDescending<BodyMeasurementRecord> { it.measuredAtMs }.thenByDescending { it.id })

    override suspend fun getByIdSync(id: Long): BodyMeasurementRecord? =
        recordsFlow.value.firstOrNull { it.id == id }

    override suspend fun getExistingHcRecordIds(metricType: BodyMeasurementMetricType): Set<String> =
        recordsFlow.value
            .filter { it.metricType == metricType && it.hcRecordId != null }
            .mapNotNull { it.hcRecordId }
            .toSet()

    override suspend fun getNearbyNonDismissedSync(
        metricType: BodyMeasurementMetricType,
        minTimeMs: Long,
        maxTimeMs: Long
    ): List<BodyMeasurementRecord> =
        recordsFlow.value
            .filter {
                it.metricType == metricType &&
                    (it.importStatus == BodyMeasurementImportStatus.PENDING ||
                        it.importStatus == BodyMeasurementImportStatus.ADOPTED) &&
                    it.measuredAtMs in minTimeMs..maxTimeMs
            }

    override suspend fun updateImportStatus(id: Long, status: BodyMeasurementImportStatus) {
        recordsFlow.value = recordsFlow.value.map {
            if (it.id == id) it.copy(importStatus = status) else it
        }
    }

    override suspend fun updateImportStatusBatch(ids: List<Long>, status: BodyMeasurementImportStatus) {
        val idSet = ids.toSet()
        recordsFlow.value = recordsFlow.value.map {
            if (it.id in idSet) it.copy(importStatus = status) else it
        }
    }

    override suspend fun deleteById(id: Long): Int {
        val before = recordsFlow.value.size
        recordsFlow.value = recordsFlow.value.filterNot { it.id == id }
        return if (recordsFlow.value.size < before) 1 else 0
    }

    override suspend fun countAllSync(): Int = recordsFlow.value.size
}

internal class FakeWeightEntryRepository(
    initialEntries: List<WeightEntryEntity> = emptyList()
) : WeightEntryRepository {
    private val entriesFlow = MutableStateFlow(initialEntries.sortedBy { it.date })
    private var nextId = (initialEntries.maxOfOrNull { it.id } ?: 0L) + 1L
    var upsertCalls = 0
        private set

    override fun observeLatest(): Flow<WeightEntryEntity?> =
        entriesFlow.map { list -> list.maxByOrNull { it.date } }

    override fun observeAllAsc(): Flow<List<WeightEntryEntity>> =
        entriesFlow.map { list -> list.sortedBy { it.date } }

    override fun observeAllDesc(): Flow<List<WeightEntryEntity>> =
        entriesFlow.map { list -> list.sortedByDescending { it.date } }

    override suspend fun getAllAscSync(): List<WeightEntryEntity> =
        entriesFlow.value.sortedBy { it.date }

    override suspend fun getById(id: Long): WeightEntryEntity? =
        entriesFlow.value.firstOrNull { it.id == id }

    override suspend fun getByDate(epochDay: Long): WeightEntryEntity? =
        entriesFlow.value.firstOrNull { it.date == epochDay }

    override suspend fun getLatestSync(): WeightEntryEntity? =
        entriesFlow.value.maxByOrNull { it.date }

    override suspend fun upsertByDate(
        date: Long,
        weightKg: Double,
        note: String?,
        createdAt: Long
    ): Long {
        upsertCalls++
        val existing = entriesFlow.value.firstOrNull { it.date == date }
        return if (existing != null) {
            val updated = existing.copy(weightKg = weightKg, note = note, createdAt = createdAt)
            entriesFlow.value = entriesFlow.value.map { if (it.id == existing.id) updated else it }
            existing.id
        } else {
            val id = nextId++
            entriesFlow.value = (entriesFlow.value + WeightEntryEntity(id, date, weightKg, note, createdAt))
                .sortedBy { it.date }
            id
        }
    }

    override suspend fun updateWeightAndNote(id: Long, weightKg: Double, note: String?): Boolean {
        val existing = getById(id) ?: return false
        entriesFlow.value = entriesFlow.value.map {
            if (it.id == id) existing.copy(weightKg = weightKg, note = note) else it
        }
        return true
    }

    override suspend fun restoreIfDateVacant(entry: WeightEntryEntity): Boolean {
        if (getByDate(entry.date) != null) return false
        val id = nextId++
        entriesFlow.value = (entriesFlow.value + entry.copy(id = id)).sortedBy { it.date }
        return true
    }

    override suspend fun deleteById(id: Long) {
        entriesFlow.value = entriesFlow.value.filterNot { it.id == id }
    }
}

internal class FakeBodyMeasurementGateway(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var grantedPermissions: Set<String> = emptySet(),
    var snapshotProvider: (Instant, Instant, Set<String>) -> RawBodyMeasurementSnapshot = { _, _, _ ->
        RawBodyMeasurementSnapshot()
    }
) : HealthConnectGateway {
    var readCalls = 0
        private set
    var lastStartTime: Instant? = null
        private set
    var lastEndTime: Instant? = null
        private set

    override fun stepsPermission(): String = "android.permission.health.READ_STEPS"
    override fun activeCaloriesPermission(): String = "android.permission.health.READ_ACTIVE_CALORIES_BURNED"
    override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
        throw UnsupportedOperationException()
    override fun createHealthConnectSettingsIntent(): Intent =
        throw UnsupportedOperationException()
    override suspend fun getAvailability(): HealthConnectAvailability = availability
    override suspend fun getGrantedPermissions(): Set<String> = grantedPermissions
    override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
        throw UnsupportedOperationException()

    override suspend fun readBodyMeasurements(
        startTime: Instant,
        endTime: Instant,
        grantedPermissions: Set<String>
    ): RawBodyMeasurementSnapshot {
        readCalls++
        lastStartTime = startTime
        lastEndTime = endTime
        return snapshotProvider(startTime, endTime, grantedPermissions)
    }
}

internal class FakeBodyMeasurementAppSettings(
    initialProfile: ProfileSettings = ProfileSettings(),
    initialProfileSaved: Boolean = false,
    initialCalorieTarget: Double? = null,
    initialHcEnabled: Boolean = true
) : AppSettings {
    override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
    override fun setThemeMode(mode: ThemeMode) { themeMode.value = mode }
    override val profileSettings = MutableStateFlow(initialProfile)
    override fun updateProfileSettings(settings: ProfileSettings) { profileSettings.value = settings }
    override val profileSaved = MutableStateFlow(initialProfileSaved)
    override fun setProfileSaved(saved: Boolean) { profileSaved.value = saved }
    override val firstRunDone = MutableStateFlow(true)
    override fun setFirstRunDone(done: Boolean) { firstRunDone.value = done }
    override fun isFirstRunDoneSync(): Boolean = firstRunDone.value
    override val calorieTargetKcal = MutableStateFlow(initialCalorieTarget)
    override fun setCalorieTargetKcal(target: Double?) { calorieTargetKcal.value = target }
    override val energyMigrationPromptDone = MutableStateFlow(true)
    override fun setEnergyMigrationPromptDone(done: Boolean) { energyMigrationPromptDone.value = done }
    override val foodSourceFilter = MutableStateFlow("ALL")
    override fun setFoodSourceFilter(source: String) { foodSourceFilter.value = source }
    override val exerciseSourceFilter = MutableStateFlow("ALL")
    override fun setExerciseSourceFilter(source: String) { exerciseSourceFilter.value = source }
    override val workoutsTabMode = MutableStateFlow(WorkoutsTabMode.LIBRARY)
    override fun setWorkoutsTabMode(mode: WorkoutsTabMode) { workoutsTabMode.value = mode }
    override val muscleMapCollapsed = MutableStateFlow(false)
    override fun setMuscleMapCollapsed(collapsed: Boolean) { muscleMapCollapsed.value = collapsed }
    override val onlineBarcodeLookupEnabled = MutableStateFlow(false)
    override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) { onlineBarcodeLookupEnabled.value = enabled }
    override val bodyMeasurementsHcEnabled = MutableStateFlow(initialHcEnabled)
    override fun setBodyMeasurementsHcEnabled(enabled: Boolean) { bodyMeasurementsHcEnabled.value = enabled }
    override val circumferenceUnit = MutableStateFlow(CircumferenceUnit.CM)
    override fun setCircumferenceUnit(unit: CircumferenceUnit) { circumferenceUnit.value = unit }
    override val bodyMeasurementsLastSyncMs = MutableStateFlow<Long?>(null)
    override fun setBodyMeasurementsLastSyncMs(timestampMs: Long?) { bodyMeasurementsLastSyncMs.value = timestampMs }
}
