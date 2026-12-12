package com.example.bodymeasurements.domain

import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Power
import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToLong

object BodyMeasurementSyncConstants {
    const val SYNC_WINDOW_DAYS = 30L
    const val MAX_RECORDS_PER_TYPE = 200
    const val DUPLICATE_TIME_WINDOW_MS = 60_000L
}

data class RawBodyMeasurementRecord(
    val metricType: BodyMeasurementMetricType,
    val valueCanonical: Double,
    val time: Instant,
    val hcRecordId: String,
    val sourcePackage: String
)

data class RawBodyMeasurementSnapshot(
    val grantedMetrics: Set<BodyMeasurementMetricType> = emptySet(),
    val records: List<RawBodyMeasurementRecord> = emptyList(),
    val failedMetrics: Set<BodyMeasurementMetricType> = emptySet(),
    val revokedMetrics: Set<BodyMeasurementMetricType> = emptySet(),
    val truncatedMetrics: Set<BodyMeasurementMetricType> = emptySet()
)

enum class BodyMeasurementMetricPermissionState {
    GRANTED,
    DENIED,
    REVOKED_OR_FAILED
}

enum class BodyMeasurementSyncError {
    NONE,
    DISABLED,
    HEALTH_CONNECT_UNAVAILABLE,
    HEALTH_CONNECT_UPDATE_REQUIRED,
    NO_PERMISSIONS_GRANTED,
    PARTIAL_READ_FAILURE,
    READ_FAILED
}

data class BodyMeasurementSyncResult(
    val importedCount: Int = 0,
    val skippedImpossibleCount: Int = 0,
    val suppressedDuplicateCount: Int = 0,
    val perTypePermissionState: Map<BodyMeasurementMetricType, BodyMeasurementMetricPermissionState> = emptyMap(),
    val errorType: BodyMeasurementSyncError,
    val syncedAtMs: Long? = null
)

object BodyMeasurementHealthConnectConversions {
    fun weightToCanonicalKg(weight: Mass): Double = weight.inKilograms

    fun heightToCanonicalCm(height: Length): Double =
        BodyMeasurementUnitConverter.metersToCm(height.inMeters)

    fun bodyFatToCanonicalPercent(percentage: Percentage): Double = percentage.value

    fun leanBodyMassToCanonicalKg(mass: Mass): Double = mass.inKilograms

    fun boneMassToCanonicalKg(mass: Mass): Double = mass.inKilograms

    fun bodyWaterMassToCanonicalKg(mass: Mass): Double = mass.inKilograms

    fun bmrToCanonicalKcalPerDay(power: Power): Double =
        BodyMeasurementUnitConverter.hcPowerToKcalPerDay(power)
}

object BodyMeasurementDuplicateMatcher {
    private const val TOLERANCE_KG = 0.05
    private const val TOLERANCE_CM = 0.1
    private const val TOLERANCE_PERCENT = 0.1
    private const val TOLERANCE_KCAL_PER_DAY = 5.0
    private const val TOLERANCE_LEVEL = 0.1

    fun isWithinTimeWindow(firstMs: Long, secondMs: Long): Boolean =
        abs(firstMs - secondMs) <= BodyMeasurementSyncConstants.DUPLICATE_TIME_WINDOW_MS

    fun hasSameCanonicalValue(
        metricType: BodyMeasurementMetricType,
        first: Double,
        second: Double
    ): Boolean {
        if (!first.isFinite() || !second.isFinite()) return false
        val tolerance = when (metricType.canonicalUnit) {
            BodyMeasurementCanonicalUnit.KG -> TOLERANCE_KG
            BodyMeasurementCanonicalUnit.CM -> TOLERANCE_CM
            BodyMeasurementCanonicalUnit.PERCENT -> TOLERANCE_PERCENT
            BodyMeasurementCanonicalUnit.KCAL_PER_DAY -> TOLERANCE_KCAL_PER_DAY
            BodyMeasurementCanonicalUnit.LEVEL -> TOLERANCE_LEVEL
        }
        return abs(first - second) <= tolerance
    }

    fun isSameWeightOneDecimal(firstKg: Double, secondKg: Double): Boolean {
        if (!firstKg.isFinite() || !secondKg.isFinite()) return false
        return (firstKg * 10.0).roundToLong() == (secondKg * 10.0).roundToLong()
    }
}
