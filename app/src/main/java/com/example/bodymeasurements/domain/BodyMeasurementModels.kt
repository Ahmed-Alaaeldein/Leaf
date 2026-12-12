package com.example.bodymeasurements.domain

import androidx.health.connect.client.units.Power
import com.example.settings.domain.UnitConverters

enum class BodyMeasurementCanonicalUnit(val code: String) {
    KG("kg"),
    CM("cm"),
    PERCENT("%"),
    KCAL_PER_DAY("kcal/day"),
    LEVEL("level");

    companion object {
        fun fromCode(code: String?): BodyMeasurementCanonicalUnit? =
            entries.firstOrNull { it.code == code }
    }
}

enum class BodyMeasurementMetricType(
    val dbKey: String,
    val canonicalUnit: BodyMeasurementCanonicalUnit,
    val isHealthConnectSupported: Boolean
) {
    WEIGHT("WEIGHT", BodyMeasurementCanonicalUnit.KG, isHealthConnectSupported = true),
    HEIGHT("HEIGHT", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = true),
    BODY_FAT("BODY_FAT", BodyMeasurementCanonicalUnit.PERCENT, isHealthConnectSupported = true),
    LEAN_BODY_MASS("LEAN_BODY_MASS", BodyMeasurementCanonicalUnit.KG, isHealthConnectSupported = true),
    BONE_MASS("BONE_MASS", BodyMeasurementCanonicalUnit.KG, isHealthConnectSupported = true),
    BODY_WATER_MASS("BODY_WATER_MASS", BodyMeasurementCanonicalUnit.KG, isHealthConnectSupported = true),
    BASAL_METABOLIC_RATE("BASAL_METABOLIC_RATE", BodyMeasurementCanonicalUnit.KCAL_PER_DAY, isHealthConnectSupported = true),
    SKELETAL_MUSCLE_MASS("SKELETAL_MUSCLE_MASS", BodyMeasurementCanonicalUnit.KG, isHealthConnectSupported = false),
    VISCERAL_FAT_LEVEL("VISCERAL_FAT_LEVEL", BodyMeasurementCanonicalUnit.LEVEL, isHealthConnectSupported = false),
    WAIST_CIRCUMFERENCE("WAIST_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false),
    HIP_CIRCUMFERENCE("HIP_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false),
    NECK_CIRCUMFERENCE("NECK_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false),
    CHEST_CIRCUMFERENCE("CHEST_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false),
    UPPER_ARM_CIRCUMFERENCE("UPPER_ARM_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false),
    THIGH_CIRCUMFERENCE("THIGH_CIRCUMFERENCE", BodyMeasurementCanonicalUnit.CM, isHealthConnectSupported = false);

    val isMassMetric: Boolean
        get() = canonicalUnit == BodyMeasurementCanonicalUnit.KG

    val isCircumferenceMetric: Boolean
        get() = canonicalUnit == BodyMeasurementCanonicalUnit.CM && this != HEIGHT

    companion object {
        val HEALTH_CONNECT_METRICS: List<BodyMeasurementMetricType> =
            entries.filter { it.isHealthConnectSupported }

        val MANUAL_ONLY_METRICS: List<BodyMeasurementMetricType> =
            entries.filter { !it.isHealthConnectSupported }

        fun fromDbKey(dbKey: String?): BodyMeasurementMetricType? =
            entries.firstOrNull { it.dbKey == dbKey }
    }
}

enum class BodyMeasurementSourceType(val dbValue: String) {
    MANUAL("MANUAL"),
    HEALTH_CONNECT("HEALTH_CONNECT");

    companion object {
        fun fromDbValue(value: String?): BodyMeasurementSourceType? =
            entries.firstOrNull { it.dbValue == value }
    }
}

enum class BodyMeasurementImportStatus(val dbValue: String) {
    PENDING("PENDING"),
    ADOPTED("ADOPTED"),
    DISMISSED("DISMISSED");

    companion object {
        fun fromDbValue(value: String?): BodyMeasurementImportStatus? =
            entries.firstOrNull { it.dbValue == value }
    }
}

enum class PlausibilityTier {
    IMPOSSIBLE,
    UNUSUAL,
    TYPICAL
}

data class BodyMeasurementRecord(
    val id: Long = 0L,
    val metricType: BodyMeasurementMetricType,
    val valueCanonical: Double,
    val unitCode: BodyMeasurementCanonicalUnit = metricType.canonicalUnit,
    val measuredAtMs: Long,
    val epochDay: Long,
    val sourceType: BodyMeasurementSourceType,
    val sourcePackage: String? = null,
    val sourceLabel: String? = null,
    val hcRecordId: String? = null,
    val importStatus: BodyMeasurementImportStatus,
    val isUnusual: Boolean = false,
    val note: String? = null,
    val createdAt: Long
)

object BodyMeasurementUnitConverter {
    private const val SECONDS_PER_DAY = 86_400.0
    private const val JOULES_PER_KCAL = 4_184.0
    private const val CM_PER_METER = 100.0

    fun kgToLb(kg: Double): Double = UnitConverters.kgToLb(kg)

    fun lbToKg(lb: Double): Double = UnitConverters.lbToKg(lb)

    fun cmToInches(cm: Double): Double = UnitConverters.cmToInches(cm)

    fun inchesToCm(inches: Double): Double = UnitConverters.inchesToCm(inches)

    fun cmToFtIn(cm: Double): Pair<Int, Double> = UnitConverters.cmToFtIn(cm)

    fun ftInToCm(feet: Int, inches: Double): Double = UnitConverters.ftInToCm(feet, inches)

    fun metersToCm(meters: Double): Double = meters * CM_PER_METER

    fun powerWattsToKcalPerDay(watts: Double): Double =
        watts * SECONDS_PER_DAY / JOULES_PER_KCAL

    fun kcalPerDayToWatts(kcalPerDay: Double): Double =
        kcalPerDay * JOULES_PER_KCAL / SECONDS_PER_DAY

    fun hcPowerToKcalPerDay(power: Power): Double = power.inKilocaloriesPerDay

    fun computeWaistToHipRatio(waistCm: Double, hipCm: Double): Double? {
        if (!waistCm.isFinite() || !hipCm.isFinite() || waistCm <= 0.0 || hipCm <= 0.0) {
            return null
        }
        val ratio = waistCm / hipCm
        return ratio.takeIf { it.isFinite() }
    }
}
