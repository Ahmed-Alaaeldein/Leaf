package com.example.bodymeasurements.domain

import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.settings.data.AppSettings
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.weight.domain.ProfileWeightPrompt
import com.example.weight.domain.WeightProfileLinkHelper
import java.time.Clock

enum class WeightConflictChoice {
    REPLACE,
    KEEP_EXISTING
}

sealed interface AdoptSingleOutcome {
    data object NotFoundOrNotPending : AdoptSingleOutcome
    data class NeedsUnusualConfirmation(val record: BodyMeasurementRecord) : AdoptSingleOutcome
    data class ConflictExistingWeightDay(
        val existingEntry: WeightEntryEntity,
        val importedRecord: BodyMeasurementRecord
    ) : AdoptSingleOutcome
    data class Adopted(
        val record: BodyMeasurementRecord,
        val profileWeightPrompt: ProfileWeightPrompt? = null
    ) : AdoptSingleOutcome
    data class DismissedConflict(val record: BodyMeasurementRecord) : AdoptSingleOutcome
}

data class AdoptAllResult(
    val adoptedCount: Int,
    val leftPendingAsUnusualCount: Int,
    val dismissedCount: Int,
    val profileWeightPrompt: ProfileWeightPrompt? = null
)

class BodyMeasurementAdoptionManager(
    private val bodyMeasurementRepository: BodyMeasurementRepository,
    private val weightEntryRepository: WeightEntryRepository,
    private val appSettings: AppSettings,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend fun adoptSingle(
        recordId: Long,
        confirmedUnusual: Boolean = false
    ): AdoptSingleOutcome {
        val record = bodyMeasurementRepository.getByIdSync(recordId)
            ?: return AdoptSingleOutcome.NotFoundOrNotPending
        if (record.importStatus != BodyMeasurementImportStatus.PENDING) {
            return AdoptSingleOutcome.NotFoundOrNotPending
        }

        if (record.isUnusual && !confirmedUnusual) {
            return AdoptSingleOutcome.NeedsUnusualConfirmation(record)
        }

        if (record.metricType != BodyMeasurementMetricType.WEIGHT) {
            bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.ADOPTED)
            return AdoptSingleOutcome.Adopted(
                record = record.copy(importStatus = BodyMeasurementImportStatus.ADOPTED),
                profileWeightPrompt = null
            )
        }

        val existingForDay = weightEntryRepository.getByDate(record.epochDay)
        if (existingForDay != null) {
            return AdoptSingleOutcome.ConflictExistingWeightDay(
                existingEntry = existingForDay,
                importedRecord = record
            )
        }

        val prompt = saveWeightViaExistingLogPath(record)
        bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.ADOPTED)
        return AdoptSingleOutcome.Adopted(
            record = record.copy(importStatus = BodyMeasurementImportStatus.ADOPTED),
            profileWeightPrompt = prompt
        )
    }

    suspend fun resolveWeightConflict(
        recordId: Long,
        choice: WeightConflictChoice
    ): AdoptSingleOutcome {
        val record = bodyMeasurementRepository.getByIdSync(recordId)
            ?: return AdoptSingleOutcome.NotFoundOrNotPending
        if (record.importStatus != BodyMeasurementImportStatus.PENDING ||
            record.metricType != BodyMeasurementMetricType.WEIGHT
        ) {
            return AdoptSingleOutcome.NotFoundOrNotPending
        }

        return when (choice) {
            WeightConflictChoice.REPLACE -> {
                val prompt = saveWeightViaExistingLogPath(record)
                bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.ADOPTED)
                AdoptSingleOutcome.Adopted(
                    record = record.copy(importStatus = BodyMeasurementImportStatus.ADOPTED),
                    profileWeightPrompt = prompt
                )
            }
            WeightConflictChoice.KEEP_EXISTING -> {
                bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.DISMISSED)
                AdoptSingleOutcome.DismissedConflict(
                    record = record.copy(importStatus = BodyMeasurementImportStatus.DISMISSED)
                )
            }
        }
    }

    suspend fun adoptAllTypical(): AdoptAllResult {
        val pending = bodyMeasurementRepository.getPendingSync()
        if (pending.isEmpty()) {
            return AdoptAllResult(
                adoptedCount = 0,
                leftPendingAsUnusualCount = 0,
                dismissedCount = 0,
                profileWeightPrompt = null
            )
        }

        val typical = pending.filter { !it.isUnusual }
        val unusualCount = pending.size - typical.size

        val typicalNonWeightIds = typical
            .filter { it.metricType != BodyMeasurementMetricType.WEIGHT }
            .map { it.id }

        if (typicalNonWeightIds.isNotEmpty()) {
            bodyMeasurementRepository.updateImportStatusBatch(
                ids = typicalNonWeightIds,
                status = BodyMeasurementImportStatus.ADOPTED
            )
        }

        var adoptedCount = typicalNonWeightIds.size
        var dismissedCount = 0
        val idsToDismiss = mutableListOf<Long>()
        val adoptedWeights = mutableListOf<BodyMeasurementRecord>()

        val typicalWeightByDay = typical
            .filter { it.metricType == BodyMeasurementMetricType.WEIGHT }
            .groupBy { it.epochDay }

        for ((epochDay, dayRecords) in typicalWeightByDay) {
            val existing = weightEntryRepository.getByDate(epochDay)
            if (existing != null) {
                dayRecords.forEach { idsToDismiss.add(it.id) }
                dismissedCount += dayRecords.size
            } else {
                val winner = dayRecords.maxWith(
                    compareBy<BodyMeasurementRecord> { it.measuredAtMs }.thenBy { it.id }
                )
                dayRecords.filter { it.id != winner.id }.forEach {
                    idsToDismiss.add(it.id)
                    dismissedCount++
                }
                weightEntryRepository.upsertByDate(
                    date = winner.epochDay,
                    weightKg = winner.valueCanonical,
                    note = winner.note,
                    createdAt = clock.millis()
                )
                bodyMeasurementRepository.updateImportStatus(
                    id = winner.id,
                    status = BodyMeasurementImportStatus.ADOPTED
                )
                adoptedCount++
                adoptedWeights.add(winner)
            }
        }

        if (idsToDismiss.isNotEmpty()) {
            bodyMeasurementRepository.updateImportStatusBatch(
                ids = idsToDismiss,
                status = BodyMeasurementImportStatus.DISMISSED
            )
        }

        val newestAdoptedWeight = adoptedWeights.maxByOrNull { it.epochDay }
        val prompt = if (newestAdoptedWeight != null) {
            val latestEntry = weightEntryRepository.getLatestSync()
            WeightProfileLinkHelper.evaluatePrompt(
                savedWeightKg = newestAdoptedWeight.valueCanonical,
                savedEpochDay = newestAdoptedWeight.epochDay,
                latestEpochDay = latestEntry?.date,
                profileSettings = appSettings.profileSettings.value,
                storedCalorieTargetKcal = appSettings.calorieTargetKcal.value
            )
        } else {
            null
        }

        return AdoptAllResult(
            adoptedCount = adoptedCount,
            leftPendingAsUnusualCount = unusualCount,
            dismissedCount = dismissedCount,
            profileWeightPrompt = prompt
        )
    }

    suspend fun dismissPending(recordId: Long) {
        val record = bodyMeasurementRepository.getByIdSync(recordId) ?: return
        if (record.importStatus == BodyMeasurementImportStatus.PENDING) {
            bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.DISMISSED)
        }
    }

    suspend fun deleteRecord(recordId: Long) {
        val record = bodyMeasurementRepository.getByIdSync(recordId) ?: return
        if (record.sourceType == BodyMeasurementSourceType.HEALTH_CONNECT && !record.hcRecordId.isNullOrBlank()) {
            bodyMeasurementRepository.updateImportStatus(record.id, BodyMeasurementImportStatus.DISMISSED)
        } else {
            bodyMeasurementRepository.deleteById(record.id)
        }
    }

    fun confirmProfileWeightUpdate(prompt: ProfileWeightPrompt) {
        WeightProfileLinkHelper.applyConfirmedUpdate(prompt, appSettings)
    }

    /**
     * Mirrors the exact Weight Log save path in `WeightLogViewModel.saveEntry` (`WeightLogViewModel.kt:233-251`).
     */
    private suspend fun saveWeightViaExistingLogPath(record: BodyMeasurementRecord): ProfileWeightPrompt? {
        weightEntryRepository.upsertByDate(
            date = record.epochDay,
            weightKg = record.valueCanonical,
            note = record.note,
            createdAt = clock.millis()
        )
        val latestEntry = weightEntryRepository.getLatestSync()
        return WeightProfileLinkHelper.evaluatePrompt(
            savedWeightKg = record.valueCanonical,
            savedEpochDay = record.epochDay,
            latestEpochDay = latestEntry?.date,
            profileSettings = appSettings.profileSettings.value,
            storedCalorieTargetKcal = appSettings.calorieTargetKcal.value
        )
    }
}
