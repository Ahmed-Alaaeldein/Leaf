package com.example.bodymeasurements.ui

import com.example.bodymeasurements.domain.AdoptAllResult
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.bodymeasurements.domain.UnitMixupHint
import com.example.weight.data.WeightEntryEntity
import com.example.weight.domain.ProfileWeightPrompt
import java.time.LocalDate

sealed interface BodyMeasurementsHcBannerState {
    data object Disabled : BodyMeasurementsHcBannerState
    data object Unavailable : BodyMeasurementsHcBannerState
    data object UpdateRequired : BodyMeasurementsHcBannerState
    data object NeedsGrant : BodyMeasurementsHcBannerState
    data class PartialGrant(val missingMetrics: List<BodyMeasurementMetricType>) : BodyMeasurementsHcBannerState
    data class DeniedOpenSettings(val missingMetrics: List<BodyMeasurementMetricType>) : BodyMeasurementsHcBannerState
    data object AllGranted : BodyMeasurementsHcBannerState
}

data class BodyMeasurementWeightConflictState(
    val existingEntry: WeightEntryEntity,
    val importedRecord: BodyMeasurementRecord
)

data class ManualEntryDialogState(
    val selectedMetric: BodyMeasurementMetricType,
    val valueInput: String = "",
    val feetInput: String = "",
    val inchesInput: String = "",
    val selectedEpochDay: Long,
    val noteInput: String = "",
    val inputError: BodyMeasurementInputError? = null,
    val unitMixupHint: UnitMixupHint? = null,
    val dateError: BodyMeasurementInputError? = null,
    val unusualConfirmCanonicalValue: Double? = null
)

data class BodyMeasurementsUiState(
    val unitConfig: MeasurementDisplayUnitConfig = MeasurementDisplayUnitConfig(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val hcEnabled: Boolean = false,
    val hcBannerState: BodyMeasurementsHcBannerState = BodyMeasurementsHcBannerState.Disabled,
    val isSyncing: Boolean = false,
    val lastSyncMs: Long? = null,
    val lastSyncSkippedCount: Int = 0,
    val pendingRecords: List<BodyMeasurementRecord> = emptyList(),
    val latestWeightEntry: WeightEntryEntity? = null,
    val adoptedByMetric: Map<BodyMeasurementMetricType, List<BodyMeasurementRecord>> = emptyMap(),
    val expandedMetrics: Set<BodyMeasurementMetricType> = emptySet(),
    val availableManualMetrics: List<BodyMeasurementMetricType> = PART3_LOGGABLE_METRICS,
    val manualEntryDialog: ManualEntryDialogState? = null,
    val unusualAdoptDialog: BodyMeasurementRecord? = null,
    val weightConflictDialog: BodyMeasurementWeightConflictState? = null,
    val profileWeightPrompt: ProfileWeightPrompt? = null,
    val deleteConfirmRecord: BodyMeasurementRecord? = null
) {
    companion object {
        val PART3_DISPLAY_METRICS: List<BodyMeasurementMetricType> =
            BodyMeasurementMetricType.HEALTH_CONNECT_METRICS.filter { it != BodyMeasurementMetricType.WEIGHT }

        val PART3_LOGGABLE_METRICS: List<BodyMeasurementMetricType> = PART3_DISPLAY_METRICS
    }
}

sealed interface BodyMeasurementsUiEvent {
    data class SyncImported(val count: Int) : BodyMeasurementsUiEvent
    data object SyncUpToDate : BodyMeasurementsUiEvent
    data object SyncPartialFailure : BodyMeasurementsUiEvent
    data object SyncFailed : BodyMeasurementsUiEvent
    data class AdoptAllCompleted(val result: AdoptAllResult) : BodyMeasurementsUiEvent
    data object ManualEntrySaved : BodyMeasurementsUiEvent
}
