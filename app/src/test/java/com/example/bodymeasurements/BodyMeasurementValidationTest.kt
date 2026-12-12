package com.example.bodymeasurements

import androidx.health.connect.client.units.Power
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementPlausibilityTable
import com.example.bodymeasurements.domain.BodyMeasurementUnitConverter
import com.example.bodymeasurements.domain.BodyMeasurementValidationResult
import com.example.bodymeasurements.domain.BodyMeasurementValidator
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.bodymeasurements.domain.PlausibilityTier
import com.example.bodymeasurements.domain.UnitMixupHint
import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyMeasurementValidationTest {

    @Test
    fun `all 15 metrics obey exact impossible, unusual, and typical plausibility boundaries`() {
        data class BoundaryCase(
            val metric: BodyMeasurementMetricType,
            val belowImpossible: Double,
            val minPossibleUnusualOrTypical: Double,
            val expectedAtMinPossible: PlausibilityTier,
            val typicalLow: Double,
            val typicalHigh: Double,
            val upperUnusual: Double,
            val maxPossible: Double,
            val aboveImpossible: Double
        )

        val cases = listOf(
            BoundaryCase(BodyMeasurementMetricType.WEIGHT, 29.99, 30.0, PlausibilityTier.UNUSUAL, 38.0, 200.0, 200.01, 300.0, 300.01),
            BoundaryCase(BodyMeasurementMetricType.HEIGHT, 119.99, 120.0, PlausibilityTier.UNUSUAL, 135.0, 215.0, 215.01, 230.0, 230.01),
            BoundaryCase(BodyMeasurementMetricType.BODY_FAT, 2.99, 3.0, PlausibilityTier.UNUSUAL, 5.0, 50.0, 50.01, 60.0, 60.01),
            BoundaryCase(BodyMeasurementMetricType.LEAN_BODY_MASS, 14.99, 15.0, PlausibilityTier.UNUSUAL, 25.0, 120.0, 120.01, 160.0, 160.01),
            BoundaryCase(BodyMeasurementMetricType.BONE_MASS, 0.49, 0.5, PlausibilityTier.UNUSUAL, 1.5, 5.5, 5.51, 8.0, 8.01),
            BoundaryCase(BodyMeasurementMetricType.BODY_WATER_MASS, 9.99, 10.0, PlausibilityTier.UNUSUAL, 20.0, 90.0, 90.01, 130.0, 130.01),
            BoundaryCase(BodyMeasurementMetricType.BASAL_METABOLIC_RATE, 599.99, 600.0, PlausibilityTier.UNUSUAL, 900.0, 3500.0, 3500.01, 5000.0, 5000.01),
            BoundaryCase(BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS, 9.99, 10.0, PlausibilityTier.UNUSUAL, 15.0, 75.0, 75.01, 100.0, 100.01),
            BoundaryCase(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, -0.01, 0.0, PlausibilityTier.TYPICAL, 0.0, 30.0, 30.01, 60.0, 60.01),
            BoundaryCase(BodyMeasurementMetricType.WAIST_CIRCUMFERENCE, 39.99, 40.0, PlausibilityTier.UNUSUAL, 50.0, 170.0, 170.01, 220.0, 220.01),
            BoundaryCase(BodyMeasurementMetricType.HIP_CIRCUMFERENCE, 49.99, 50.0, PlausibilityTier.UNUSUAL, 65.0, 180.0, 180.01, 230.0, 230.01),
            BoundaryCase(BodyMeasurementMetricType.NECK_CIRCUMFERENCE, 19.99, 20.0, PlausibilityTier.UNUSUAL, 25.0, 58.0, 58.01, 70.0, 70.01),
            BoundaryCase(BodyMeasurementMetricType.CHEST_CIRCUMFERENCE, 49.99, 50.0, PlausibilityTier.UNUSUAL, 65.0, 165.0, 165.01, 200.0, 200.01),
            BoundaryCase(BodyMeasurementMetricType.UPPER_ARM_CIRCUMFERENCE, 13.99, 14.0, PlausibilityTier.UNUSUAL, 18.0, 60.0, 60.01, 75.0, 75.01),
            BoundaryCase(BodyMeasurementMetricType.THIGH_CIRCUMFERENCE, 24.99, 25.0, PlausibilityTier.UNUSUAL, 32.0, 95.0, 95.01, 120.0, 120.01)
        )

        assertEquals(BodyMeasurementMetricType.entries.size, cases.size)

        for (c in cases) {
            assertEquals("${c.metric} below min", PlausibilityTier.IMPOSSIBLE, BodyMeasurementPlausibilityTable.classify(c.metric, c.belowImpossible))
            assertEquals("${c.metric} at min possible", c.expectedAtMinPossible, BodyMeasurementPlausibilityTable.classify(c.metric, c.minPossibleUnusualOrTypical))
            assertEquals("${c.metric} typical low", PlausibilityTier.TYPICAL, BodyMeasurementPlausibilityTable.classify(c.metric, c.typicalLow))
            assertEquals("${c.metric} typical high", PlausibilityTier.TYPICAL, BodyMeasurementPlausibilityTable.classify(c.metric, c.typicalHigh))
            assertEquals("${c.metric} upper unusual", PlausibilityTier.UNUSUAL, BodyMeasurementPlausibilityTable.classify(c.metric, c.upperUnusual))
            assertEquals("${c.metric} max unusual", PlausibilityTier.UNUSUAL, BodyMeasurementPlausibilityTable.classify(c.metric, c.maxPossible))
            assertEquals("${c.metric} above max", PlausibilityTier.IMPOSSIBLE, BodyMeasurementPlausibilityTable.classify(c.metric, c.aboveImpossible))
        }
    }

    @Test
    fun `visceral fat zero to thirty is typical and above thirty to sixty is unusual`() {
        assertEquals(PlausibilityTier.IMPOSSIBLE, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, -0.5))
        assertEquals(PlausibilityTier.TYPICAL, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 0.0))
        assertEquals(PlausibilityTier.TYPICAL, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 12.0))
        assertEquals(PlausibilityTier.TYPICAL, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 30.0))
        assertEquals(PlausibilityTier.UNUSUAL, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 30.1))
        assertEquals(PlausibilityTier.UNUSUAL, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 60.0))
        assertEquals(PlausibilityTier.IMPOSSIBLE, BodyMeasurementValidator.classifyCanonical(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, 60.1))
    }

    @Test
    fun `bmr Power units convert accurately to kcal per day and pass plausibility checks`() {
        val powerDirect = Power.kilocaloriesPerDay(1680.0)
        assertEquals(1680.0, BodyMeasurementUnitConverter.hcPowerToKcalPerDay(powerDirect), 0.001)

        val powerWatts = Power.watts(80.0)
        val expectedKcalFromWatts = 80.0 * 86_400.0 / 4_184.0 // ~1652.0076 kcal/day
        assertEquals(expectedKcalFromWatts, BodyMeasurementUnitConverter.hcPowerToKcalPerDay(powerWatts), 0.05)
        assertEquals(expectedKcalFromWatts, BodyMeasurementUnitConverter.powerWattsToKcalPerDay(80.0), 0.001)
        assertEquals(
            PlausibilityTier.TYPICAL,
            BodyMeasurementValidator.classifyCanonical(
                BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                BodyMeasurementUnitConverter.hcPowerToKcalPerDay(powerWatts)
            )
        )

        // Manual BMR validation boundaries
        val lowUnusual = BodyMeasurementValidator.validateManualInput(BodyMeasurementMetricType.BASAL_METABOLIC_RATE, "650")
        assertTrue(lowUnusual is BodyMeasurementValidationResult.Valid && lowUnusual.isUnusual)

        val tooLow = BodyMeasurementValidator.validateManualInput(BodyMeasurementMetricType.BASAL_METABOLIC_RATE, "550")
        assertTrue(tooLow is BodyMeasurementValidationResult.Invalid && tooLow.error == BodyMeasurementInputError.IMPOSSIBLE_RANGE)

        val wattsMixup = BodyMeasurementValidator.validateManualInput(BodyMeasurementMetricType.BASAL_METABOLIC_RATE, "80")
        assertTrue(wattsMixup is BodyMeasurementValidationResult.Invalid && wattsMixup.unitMixupHint == UnitMixupHint.BMR_WATTS_INSTEAD_OF_KCAL)
    }

    @Test
    fun `manual input validation supports arabic-indic numerals, unit conversions, and rejects more than 2 decimals`() {
        val arabicWeight = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.WEIGHT,
            rawInput = "٧٤٫٢٥",
            unitConfig = MeasurementDisplayUnitConfig(weightUnit = WeightUnit.KG)
        )
        assertTrue(arabicWeight is BodyMeasurementValidationResult.Valid)
        arabicWeight as BodyMeasurementValidationResult.Valid
        assertEquals(74.25, arabicWeight.canonicalValue, 0.0001)
        assertFalse(arabicWeight.isUnusual)

        val threeDecimals = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.BONE_MASS,
            rawInput = "2.512"
        )
        assertTrue(threeDecimals is BodyMeasurementValidationResult.Invalid && threeDecimals.error == BodyMeasurementInputError.INVALID_NUMBER)

        val waistInches = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.WAIST_CIRCUMFERENCE,
            rawInput = "32",
            unitConfig = MeasurementDisplayUnitConfig(circumferenceUnit = CircumferenceUnit.IN)
        )
        assertTrue(waistInches is BodyMeasurementValidationResult.Valid)
        assertEquals(81.28, (waistInches as BodyMeasurementValidationResult.Valid).canonicalValue, 0.01)

        val leanMassLb = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.LEAN_BODY_MASS,
            rawInput = "132.28",
            unitConfig = MeasurementDisplayUnitConfig(weightUnit = WeightUnit.LB)
        )
        assertTrue(leanMassLb is BodyMeasurementValidationResult.Valid)
        assertEquals(60.0, (leanMassLb as BodyMeasurementValidationResult.Valid).canonicalValue, 0.05)
    }

    @Test
    fun `unit mixup hints and height ft-in validation behave as expected`() {
        val metersAsCm = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.HEIGHT,
            rawInput = "1.78",
            unitConfig = MeasurementDisplayUnitConfig(heightUnit = HeightUnit.CM)
        )
        assertEquals(
            UnitMixupHint.HEIGHT_METERS_ENTERED_AS_CM,
            (metersAsCm as BodyMeasurementValidationResult.Invalid).unitMixupHint
        )

        val decimalBodyFat = BodyMeasurementValidator.validateManualInput(
            metricType = BodyMeasurementMetricType.BODY_FAT,
            rawInput = "0.18"
        )
        assertEquals(
            UnitMixupHint.BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT,
            (decimalBodyFat as BodyMeasurementValidationResult.Invalid).unitMixupHint
        )

        val ftInValid = BodyMeasurementValidator.validateHeightFtInInput("5", "10.5")
        assertTrue(ftInValid is BodyMeasurementValidationResult.Valid)
        assertEquals(179.07, (ftInValid as BodyMeasurementValidationResult.Valid).canonicalValue, 0.05)

        val ftInInvalidInches = BodyMeasurementValidator.validateHeightFtInInput("5", "12")
        assertEquals(
            BodyMeasurementInputError.INVALID_NUMBER,
            (ftInInvalidInches as BodyMeasurementValidationResult.Invalid).error
        )
    }

    @Test
    fun `waist to hip ratio, meters conversion, future date, and note sanitization work`() {
        assertEquals(175.0, BodyMeasurementUnitConverter.metersToCm(1.75), 0.0001)
        val whr = BodyMeasurementUnitConverter.computeWaistToHipRatio(85.0, 100.0)
        assertNotNull(whr)
        assertEquals(0.85, whr!!, 0.0001)
        assertNull(BodyMeasurementUnitConverter.computeWaistToHipRatio(85.0, 0.0))

        assertTrue(BodyMeasurementValidator.isFutureDate(20101L, 20100L))
        assertFalse(BodyMeasurementValidator.isFutureDate(20100L, 20100L))
        assertNull(BodyMeasurementValidator.sanitizeNote("   "))
        assertEquals(120, BodyMeasurementValidator.sanitizeNote("a".repeat(150))?.length)
    }
}
