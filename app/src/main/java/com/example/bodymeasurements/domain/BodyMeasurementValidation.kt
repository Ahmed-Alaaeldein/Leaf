package com.example.bodymeasurements.domain

import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.util.NumberInputNormalizer

data class PlausibilityBounds(
    val impossibleMin: Double,
    val typicalMin: Double,
    val typicalMax: Double,
    val impossibleMax: Double
) {
    fun classify(canonicalValue: Double): PlausibilityTier {
        if (!canonicalValue.isFinite() ||
            canonicalValue < impossibleMin ||
            canonicalValue > impossibleMax
        ) {
            return PlausibilityTier.IMPOSSIBLE
        }
        return if (canonicalValue in typicalMin..typicalMax) {
            PlausibilityTier.TYPICAL
        } else {
            PlausibilityTier.UNUSUAL
        }
    }
}

object BodyMeasurementPlausibilityTable {
    private val boundsByMetric: Map<BodyMeasurementMetricType, PlausibilityBounds> = mapOf(
        BodyMeasurementMetricType.WEIGHT to PlausibilityBounds(
            impossibleMin = 30.0,
            typicalMin = 38.0,
            typicalMax = 200.0,
            impossibleMax = 300.0
        ),
        BodyMeasurementMetricType.HEIGHT to PlausibilityBounds(
            impossibleMin = 120.0,
            typicalMin = 135.0,
            typicalMax = 215.0,
            impossibleMax = 230.0
        ),
        BodyMeasurementMetricType.BODY_FAT to PlausibilityBounds(
            impossibleMin = 3.0,
            typicalMin = 5.0,
            typicalMax = 50.0,
            impossibleMax = 60.0
        ),
        BodyMeasurementMetricType.LEAN_BODY_MASS to PlausibilityBounds(
            impossibleMin = 15.0,
            typicalMin = 25.0,
            typicalMax = 120.0,
            impossibleMax = 160.0
        ),
        BodyMeasurementMetricType.BONE_MASS to PlausibilityBounds(
            impossibleMin = 0.5,
            typicalMin = 1.5,
            typicalMax = 5.5,
            impossibleMax = 8.0
        ),
        BodyMeasurementMetricType.BODY_WATER_MASS to PlausibilityBounds(
            impossibleMin = 10.0,
            typicalMin = 20.0,
            typicalMax = 90.0,
            impossibleMax = 130.0
        ),
        BodyMeasurementMetricType.BASAL_METABOLIC_RATE to PlausibilityBounds(
            impossibleMin = 600.0,
            typicalMin = 900.0,
            typicalMax = 3500.0,
            impossibleMax = 5000.0
        ),
        BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS to PlausibilityBounds(
            impossibleMin = 10.0,
            typicalMin = 15.0,
            typicalMax = 75.0,
            impossibleMax = 100.0
        ),
        BodyMeasurementMetricType.VISCERAL_FAT_LEVEL to PlausibilityBounds(
            impossibleMin = 0.0,
            typicalMin = 0.0,
            typicalMax = 30.0,
            impossibleMax = 60.0
        ),
        BodyMeasurementMetricType.WAIST_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 40.0,
            typicalMin = 50.0,
            typicalMax = 170.0,
            impossibleMax = 220.0
        ),
        BodyMeasurementMetricType.HIP_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 50.0,
            typicalMin = 65.0,
            typicalMax = 180.0,
            impossibleMax = 230.0
        ),
        BodyMeasurementMetricType.NECK_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 20.0,
            typicalMin = 25.0,
            typicalMax = 58.0,
            impossibleMax = 70.0
        ),
        BodyMeasurementMetricType.CHEST_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 50.0,
            typicalMin = 65.0,
            typicalMax = 165.0,
            impossibleMax = 200.0
        ),
        BodyMeasurementMetricType.UPPER_ARM_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 14.0,
            typicalMin = 18.0,
            typicalMax = 60.0,
            impossibleMax = 75.0
        ),
        BodyMeasurementMetricType.THIGH_CIRCUMFERENCE to PlausibilityBounds(
            impossibleMin = 25.0,
            typicalMin = 32.0,
            typicalMax = 95.0,
            impossibleMax = 120.0
        )
    )

    fun boundsFor(metricType: BodyMeasurementMetricType): PlausibilityBounds =
        boundsByMetric.getValue(metricType)

    fun classify(metricType: BodyMeasurementMetricType, canonicalValue: Double): PlausibilityTier =
        boundsFor(metricType).classify(canonicalValue)
}

enum class BodyMeasurementInputError {
    EMPTY,
    INVALID_NUMBER,
    IMPOSSIBLE_RANGE,
    FUTURE_DATE
}

enum class UnitMixupHint {
    HEIGHT_METERS_ENTERED_AS_CM,
    BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT,
    WEIGHT_LB_LIKELY_ENTERED_IN_KG_MODE,
    WEIGHT_KG_LIKELY_ENTERED_IN_LB_MODE,
    CIRCUMFERENCE_IN_LIKELY_ENTERED_IN_CM_MODE,
    CIRCUMFERENCE_CM_LIKELY_ENTERED_IN_IN_MODE,
    BMR_WATTS_INSTEAD_OF_KCAL
}

sealed class BodyMeasurementValidationResult {
    data class Valid(
        val canonicalValue: Double,
        val tier: PlausibilityTier
    ) : BodyMeasurementValidationResult() {
        val isUnusual: Boolean
            get() = tier == PlausibilityTier.UNUSUAL
    }

    data class Invalid(
        val error: BodyMeasurementInputError,
        val unitMixupHint: UnitMixupHint? = null
    ) : BodyMeasurementValidationResult()
}

data class MeasurementDisplayUnitConfig(
    val weightUnit: WeightUnit = WeightUnit.KG,
    val heightUnit: HeightUnit = HeightUnit.CM,
    val circumferenceUnit: CircumferenceUnit = CircumferenceUnit.CM
)

object BodyMeasurementValidator {
    const val MAX_NOTE_LENGTH = 120
    private val MAX_TWO_DECIMALS_REGEX = Regex("""^\d+(?:\.\d{1,2})?$""")
    private val NON_NEGATIVE_INT_REGEX = Regex("""^\d+$""")

    fun classifyCanonical(
        metricType: BodyMeasurementMetricType,
        canonicalValue: Double
    ): PlausibilityTier = BodyMeasurementPlausibilityTable.classify(metricType, canonicalValue)

    fun validateManualInput(
        metricType: BodyMeasurementMetricType,
        rawInput: String,
        unitConfig: MeasurementDisplayUnitConfig = MeasurementDisplayUnitConfig()
    ): BodyMeasurementValidationResult {
        val clean = NumberInputNormalizer.normalize(rawInput).replace(',', '.')
        if (clean.isEmpty()) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.EMPTY)
        }
        if (!MAX_TWO_DECIMALS_REGEX.matches(clean)) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        }
        val parsed = NumberInputNormalizer.parseDoubleOrNull(clean)
        if (parsed == null || !parsed.isFinite()) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        }

        val canonical = toCanonical(metricType, parsed, unitConfig)
        val tier = BodyMeasurementPlausibilityTable.classify(metricType, canonical)
        if (tier == PlausibilityTier.IMPOSSIBLE) {
            return BodyMeasurementValidationResult.Invalid(
                error = BodyMeasurementInputError.IMPOSSIBLE_RANGE,
                unitMixupHint = detectUnitMixupHint(metricType, parsed, canonical, unitConfig)
            )
        }
        return BodyMeasurementValidationResult.Valid(canonicalValue = canonical, tier = tier)
    }

    fun validateHeightFtInInput(
        rawFeet: String,
        rawInches: String
    ): BodyMeasurementValidationResult {
        val cleanFeet = NumberInputNormalizer.normalize(rawFeet)
        val cleanInches = NumberInputNormalizer.normalize(rawInches).replace(',', '.')
        if (cleanFeet.isEmpty() && cleanInches.isEmpty()) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.EMPTY)
        }
        if (cleanFeet.isEmpty() || !NON_NEGATIVE_INT_REGEX.matches(cleanFeet)) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        }
        val feet = NumberInputNormalizer.parseIntOrNull(cleanFeet)
            ?: return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        val inches = if (cleanInches.isEmpty()) {
            0.0
        } else {
            if (!MAX_TWO_DECIMALS_REGEX.matches(cleanInches)) {
                return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
            }
            NumberInputNormalizer.parseDoubleOrNull(cleanInches)
                ?: return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        }
        if (feet < 0 || !inches.isFinite() || inches < 0.0 || inches >= 12.0) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.INVALID_NUMBER)
        }
        val canonicalCm = BodyMeasurementUnitConverter.ftInToCm(feet, inches)
        val tier = BodyMeasurementPlausibilityTable.classify(BodyMeasurementMetricType.HEIGHT, canonicalCm)
        if (tier == PlausibilityTier.IMPOSSIBLE) {
            return BodyMeasurementValidationResult.Invalid(BodyMeasurementInputError.IMPOSSIBLE_RANGE)
        }
        return BodyMeasurementValidationResult.Valid(canonicalValue = canonicalCm, tier = tier)
    }

    fun sanitizeNote(rawNote: String): String? {
        val trimmed = rawNote.trim().take(MAX_NOTE_LENGTH)
        return trimmed.ifEmpty { null }
    }

    fun isFutureDate(epochDay: Long, todayEpochDay: Long): Boolean =
        epochDay > todayEpochDay

    private fun toCanonical(
        metricType: BodyMeasurementMetricType,
        displayValue: Double,
        unitConfig: MeasurementDisplayUnitConfig
    ): Double = when {
        metricType.isMassMetric && unitConfig.weightUnit == WeightUnit.LB ->
            BodyMeasurementUnitConverter.lbToKg(displayValue)
        metricType.isCircumferenceMetric && unitConfig.circumferenceUnit == CircumferenceUnit.IN ->
            BodyMeasurementUnitConverter.inchesToCm(displayValue)
        else -> displayValue
    }

    private fun detectUnitMixupHint(
        metricType: BodyMeasurementMetricType,
        enteredValue: Double,
        canonicalValue: Double,
        unitConfig: MeasurementDisplayUnitConfig
    ): UnitMixupHint? = when (metricType) {
        BodyMeasurementMetricType.HEIGHT -> when {
            unitConfig.heightUnit == HeightUnit.CM && enteredValue in 1.2..2.3 ->
                UnitMixupHint.HEIGHT_METERS_ENTERED_AS_CM
            else -> null
        }

        BodyMeasurementMetricType.BODY_FAT -> when {
            enteredValue in 0.03..0.60 ->
                UnitMixupHint.BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT
            else -> null
        }

        BodyMeasurementMetricType.BASAL_METABOLIC_RATE -> when {
            enteredValue in 30.0..240.0 ->
                UnitMixupHint.BMR_WATTS_INSTEAD_OF_KCAL
            else -> null
        }

        BodyMeasurementMetricType.WEIGHT -> when {
            unitConfig.weightUnit == WeightUnit.KG &&
                enteredValue > 300.0 &&
                BodyMeasurementPlausibilityTable.classify(
                    metricType,
                    BodyMeasurementUnitConverter.lbToKg(enteredValue)
                ) != PlausibilityTier.IMPOSSIBLE ->
                UnitMixupHint.WEIGHT_LB_LIKELY_ENTERED_IN_KG_MODE
            unitConfig.weightUnit == WeightUnit.LB &&
                canonicalValue < 30.0 &&
                BodyMeasurementPlausibilityTable.classify(metricType, enteredValue) != PlausibilityTier.IMPOSSIBLE ->
                UnitMixupHint.WEIGHT_KG_LIKELY_ENTERED_IN_LB_MODE
            else -> null
        }

        else -> {
            if (metricType.isCircumferenceMetric) {
                when {
                    unitConfig.circumferenceUnit == CircumferenceUnit.CM &&
                        canonicalValue < BodyMeasurementPlausibilityTable.boundsFor(metricType).impossibleMin &&
                        BodyMeasurementPlausibilityTable.classify(
                            metricType,
                            BodyMeasurementUnitConverter.inchesToCm(enteredValue)
                        ) != PlausibilityTier.IMPOSSIBLE ->
                        UnitMixupHint.CIRCUMFERENCE_IN_LIKELY_ENTERED_IN_CM_MODE
                    unitConfig.circumferenceUnit == CircumferenceUnit.IN &&
                        canonicalValue > BodyMeasurementPlausibilityTable.boundsFor(metricType).impossibleMax &&
                        BodyMeasurementPlausibilityTable.classify(metricType, enteredValue) != PlausibilityTier.IMPOSSIBLE ->
                        UnitMixupHint.CIRCUMFERENCE_CM_LIKELY_ENTERED_IN_IN_MODE
                    else -> null
                }
            } else {
                null
            }
        }
    }
}
