package com.example.bodymeasurements.ui

import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.weight.data.WeightEntryEntity
import com.example.weight.domain.ProfileWeightPrompt

internal data class InteractionState(
    val hcBannerState: BodyMeasurementsHcBannerState = BodyMeasurementsHcBannerState.Disabled,
    val isSyncing: Boolean = false,
    val lastSyncSkippedCount: Int = 0,
    val expandedMetrics: Set<BodyMeasurementMetricType> = emptySet(),
    val manualEntryDialog: ManualEntryDialogState? = null,
    val unusualAdoptDialog: BodyMeasurementRecord? = null,
    val weightConflictDialog: BodyMeasurementWeightConflictState? = null,
    val profileWeightPrompt: ProfileWeightPrompt? = null,
    val deleteConfirmRecord: BodyMeasurementRecord? = null
)

internal data class RepoDataSnapshot(
    val adoptedByMetric: Map<BodyMeasurementMetricType, List<BodyMeasurementRecord>>,
    val pendingRecords: List<BodyMeasurementRecord>,
    val latestWeightEntry: WeightEntryEntity?
)

internal data class SettingsDataSnapshot(
    val unitConfig: com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig,
    val hcEnabled: Boolean,
    val lastSyncMs: Long?
)

internal object BodyMeasurementsPermissionEvaluator {
    fun evaluateBanner(
        gateway: HealthConnectGateway,
        grantedPermissions: Set<String>,
        hasPermissionDenial: Boolean
    ): BodyMeasurementsHcBannerState {
        val permMap = gateway.bodyMeasurementPermissionsMap()
        val hcMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS
        val missing = hcMetrics.filter { metric ->
            val perm = permMap[metric] ?: return@filter true
            perm !in grantedPermissions
        }
        if (missing.isEmpty()) {
            return BodyMeasurementsHcBannerState.AllGranted
        }
        val anyGranted = missing.size < hcMetrics.size
        return when {
            anyGranted -> BodyMeasurementsHcBannerState.PartialGrant(missingMetrics = missing)
            hasPermissionDenial -> BodyMeasurementsHcBannerState.DeniedOpenSettings(missingMetrics = missing)
            else -> BodyMeasurementsHcBannerState.NeedsGrant
        }
    }
}
