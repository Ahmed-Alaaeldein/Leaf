package com.example.bodymeasurements.domain

import com.example.R
import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.util.PinnedLocaleFormatters
import kotlin.math.roundToInt

data class FormattedDisplayRange(
    val minText: String,
    val maxText: String,
    val unitResId: Int?
)

object BodyMeasurementFormatting {

    fun metricNameResId(metricType: BodyMeasurementMetricType): Int = when (metricType) {
        BodyMeasurementMetricType.WEIGHT -> R.string.body_meas_metric_weight
        BodyMeasurementMetricType.HEIGHT -> R.string.body_meas_metric_height
        BodyMeasurementMetricType.BODY_FAT -> R.string.body_meas_metric_body_fat
        BodyMeasurementMetricType.LEAN_BODY_MASS -> R.string.body_meas_metric_lean_body_mass
        BodyMeasurementMetricType.BONE_MASS -> R.string.body_meas_metric_bone_mass
        BodyMeasurementMetricType.BODY_WATER_MASS -> R.string.body_meas_metric_body_water_mass
        BodyMeasurementMetricType.BASAL_METABOLIC_RATE -> R.string.body_meas_metric_bmr
        BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS -> R.string.body_meas_metric_skeletal_muscle_mass
        BodyMeasurementMetricType.VISCERAL_FAT_LEVEL -> R.string.body_meas_metric_visceral_fat_level
        BodyMeasurementMetricType.WAIST_CIRCUMFERENCE -> R.string.body_meas_metric_waist
        BodyMeasurementMetricType.HIP_CIRCUMFERENCE -> R.string.body_meas_metric_hip
        BodyMeasurementMetricType.NECK_CIRCUMFERENCE -> R.string.body_meas_metric_neck
        BodyMeasurementMetricType.CHEST_CIRCUMFERENCE -> R.string.body_meas_metric_chest
        BodyMeasurementMetricType.UPPER_ARM_CIRCUMFERENCE -> R.string.body_meas_metric_upper_arm
        BodyMeasurementMetricType.THIGH_CIRCUMFERENCE -> R.string.body_meas_metric_thigh
    }

    fun unitResId(
        metricType: BodyMeasurementMetricType,
        unitConfig: MeasurementDisplayUnitConfig
    ): Int = when {
        metricType.isMassMetric ->
            if (unitConfig.weightUnit == WeightUnit.LB) R.string.body_meas_unit_lb else R.string.body_meas_unit_kg
        metricType == BodyMeasurementMetricType.HEIGHT ->
            if (unitConfig.heightUnit == HeightUnit.FT_IN) R.string.body_meas_unit_in else R.string.body_meas_unit_cm
        metricType.isCircumferenceMetric ->
            if (unitConfig.circumferenceUnit == CircumferenceUnit.IN) R.string.body_meas_unit_in else R.string.body_meas_unit_cm
        metricType == BodyMeasurementMetricType.BODY_FAT -> R.string.body_meas_unit_percent
        metricType == BodyMeasurementMetricType.BASAL_METABOLIC_RATE -> R.string.body_meas_unit_kcal_day
        metricType == BodyMeasurementMetricType.VISCERAL_FAT_LEVEL -> R.string.body_meas_unit_level
        else -> R.string.body_meas_unit_cm
    }

    fun formatSingleNumber(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        unitConfig: MeasurementDisplayUnitConfig
    ): String {
        val display = toDisplayNumber(metricType, canonicalValue, unitConfig)
        return when (metricType) {
            BodyMeasurementMetricType.BASAL_METABOLIC_RATE ->
                PinnedLocaleFormatters.formatInteger(display.roundToInt())
            BodyMeasurementMetricType.VISCERAL_FAT_LEVEL ->
                PinnedLocaleFormatters.formatDecimal(display, decimals = 1, trimTrailingZero = true)
            BodyMeasurementMetricType.BONE_MASS ->
                PinnedLocaleFormatters.formatDecimal(display, decimals = 2, trimTrailingZero = true)
            else ->
                PinnedLocaleFormatters.formatDecimal(display, decimals = 1, trimTrailingZero = true)
        }
    }

    fun formatDisplayValue(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        unitConfig: MeasurementDisplayUnitConfig,
        unitLabel: String,
        ftLabel: String = "ft",
        inLabel: String = "in"
    ): String {
        if (metricType == BodyMeasurementMetricType.HEIGHT && unitConfig.heightUnit == HeightUnit.FT_IN) {
            val (feet, inches) = BodyMeasurementUnitConverter.cmToFtIn(canonicalValue)
            val inchesStr = PinnedLocaleFormatters.formatDecimal(inches, decimals = 1, trimTrailingZero = true)
            return "${PinnedLocaleFormatters.formatInteger(feet)} $ftLabel $inchesStr $inLabel"
        }
        val numStr = formatSingleNumber(metricType, canonicalValue, unitConfig)
        return when (metricType) {
            BodyMeasurementMetricType.BODY_FAT -> "$numStr%"
            BodyMeasurementMetricType.VISCERAL_FAT_LEVEL -> numStr
            else -> "$numStr $unitLabel"
        }
    }

    fun formatWaistToHipRatio(ratio: Double): String =
        PinnedLocaleFormatters.formatDecimal(ratio, decimals = 2, trimTrailingZero = false)

    fun toDisplayNumber(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double,
        unitConfig: MeasurementDisplayUnitConfig
    ): Double = when {
        metricType.isMassMetric && unitConfig.weightUnit == WeightUnit.LB ->
            BodyMeasurementUnitConverter.kgToLb(canonicalValue)
        metricType == BodyMeasurementMetricType.HEIGHT && unitConfig.heightUnit == HeightUnit.FT_IN ->
            BodyMeasurementUnitConverter.cmToInches(canonicalValue)
        metricType.isCircumferenceMetric && unitConfig.circumferenceUnit == CircumferenceUnit.IN ->
            BodyMeasurementUnitConverter.cmToInches(canonicalValue)
        else -> canonicalValue
    }

    fun formatBoundsRange(
        metricType: BodyMeasurementMetricType,
        unitConfig: MeasurementDisplayUnitConfig,
        impossibleBounds: Boolean,
        ftLabel: String = "ft",
        inLabel: String = "in"
    ): FormattedDisplayRange {
        val bounds = BodyMeasurementPlausibilityTable.boundsFor(metricType)
        val minCanonical = if (impossibleBounds) bounds.impossibleMin else bounds.typicalMin
        val maxCanonical = if (impossibleBounds) bounds.impossibleMax else bounds.typicalMax

        if (metricType == BodyMeasurementMetricType.HEIGHT && unitConfig.heightUnit == HeightUnit.FT_IN) {
            val (minFt, minIn) = BodyMeasurementUnitConverter.cmToFtIn(minCanonical)
            val (maxFt, maxIn) = BodyMeasurementUnitConverter.cmToFtIn(maxCanonical)
            val minInStr = PinnedLocaleFormatters.formatDecimal(minIn, decimals = 1, trimTrailingZero = true)
            val maxInStr = PinnedLocaleFormatters.formatDecimal(maxIn, decimals = 1, trimTrailingZero = true)
            return FormattedDisplayRange(
                minText = "${PinnedLocaleFormatters.formatInteger(minFt)} $ftLabel $minInStr $inLabel",
                maxText = "${PinnedLocaleFormatters.formatInteger(maxFt)} $ftLabel $maxInStr $inLabel",
                unitResId = null
            )
        }

        return FormattedDisplayRange(
            minText = formatSingleNumber(metricType, minCanonical, unitConfig),
            maxText = formatSingleNumber(metricType, maxCanonical, unitConfig),
            unitResId = unitResId(metricType, unitConfig)
        )
    }

    fun unitMixupHintResId(hint: UnitMixupHint): Int = when (hint) {
        UnitMixupHint.HEIGHT_METERS_ENTERED_AS_CM -> R.string.body_meas_hint_height_meters_in_cm
        UnitMixupHint.BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT -> R.string.body_meas_hint_body_fat_decimal
        UnitMixupHint.WEIGHT_LB_LIKELY_ENTERED_IN_KG_MODE -> R.string.body_meas_hint_weight_lb_in_kg
        UnitMixupHint.WEIGHT_KG_LIKELY_ENTERED_IN_LB_MODE -> R.string.body_meas_hint_weight_kg_in_lb
        UnitMixupHint.CIRCUMFERENCE_IN_LIKELY_ENTERED_IN_CM_MODE -> R.string.body_meas_hint_circ_in_in_cm
        UnitMixupHint.CIRCUMFERENCE_CM_LIKELY_ENTERED_IN_IN_MODE -> R.string.body_meas_hint_circ_cm_in_in
        UnitMixupHint.BMR_WATTS_INSTEAD_OF_KCAL -> R.string.body_meas_hint_bmr_watts
    }
}
