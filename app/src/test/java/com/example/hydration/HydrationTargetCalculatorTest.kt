package com.example.hydration

import com.example.hydration.domain.HydrationTargetCalculator
import com.example.settings.data.HydrationTargetMode
import com.example.settings.domain.Sex
import com.example.targets.domain.MacroReference
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationTargetCalculatorTest {

    private fun testReferenceData(): ReferenceValuesData {
        val waterNutrient = ReferenceNutrient(
            key = "water_g",
            type = "AI",
            maleValues = mapOf(
                "14-18" to 3300.0,
                "19-30" to 3700.0,
                "31-50" to 3700.0,
                "51-70" to 3700.0,
                "70+" to 3700.0
            ),
            femaleValues = mapOf(
                "14-18" to 2300.0,
                "19-30" to 2700.0,
                "31-50" to 2700.0,
                "51-70" to 2700.0,
                "70+" to 2700.0
            ),
            maleUl = null,
            femaleUl = null,
            ulName = null,
            ulScope = null,
            note = "Total water incl. drinks and food"
        )
        return ReferenceValuesData(
            version = 1,
            source = "NASEM DRI",
            bands = listOf("14-18", "19-30", "31-50", "51-70", "70+"),
            nutrients = mapOf("water_g" to waterNutrient),
            macro = MacroReference(emptyMap(), emptyMap(), emptyMap(), ""),
            aminoAcidRdaMgPerKg = emptyMap(),
            aminoAcidPairsMgPerKg = emptyMap(),
            noReferenceValue = emptySet()
        )
    }

    @Test
    fun `adult male 30yo with no food on rest day returns 3700 ml`() {
        val target = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 0.0,
            isTrainingDay = false
        )

        assertEquals(3700, target.targetMl)
        assertEquals(3700, target.referenceMl)
        assertEquals(0, target.foodWaterMl)
        assertEquals(0, target.trainingExtraMl)
        assertFalse(target.isEstimate)
        assertFalse(target.usedFloor)
        assertFalse(target.isTrainingDay)
    }

    @Test
    fun `adult female 30yo with 700g food water on rest day returns 2000 ml`() {
        val target = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.FEMALE,
            ageYears = 30,
            foodWaterMl = 700.0,
            isTrainingDay = false
        )

        assertEquals(2000, target.targetMl)
        assertEquals(2700, target.referenceMl)
        assertEquals(700, target.foodWaterMl)
        assertEquals(2000, target.baseMl)
        assertFalse(target.isEstimate)
        assertFalse(target.usedFloor)
    }

    @Test
    fun `adult male 30yo with 2000g food water hits 50 percent floor of 1850 ml`() {
        val target = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 2000.0,
            isTrainingDay = false
        )

        assertEquals(1850, target.targetMl)
        assertEquals(1850, target.baseMl)
        assertTrue(target.usedFloor)
        assertFalse(target.isEstimate)
    }

    @Test
    fun `training day adds hydration_training_extra_ml on top of base`() {
        val defaultExtra = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 0.0,
            isTrainingDay = true,
            trainingExtraMl = 500
        )
        assertEquals(4200, defaultExtra.targetMl)
        assertEquals(500, defaultExtra.trainingExtraMl)
        assertTrue(defaultExtra.isTrainingDay)

        val floorWithExtra = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 2000.0,
            isTrainingDay = true,
            trainingExtraMl = 500
        )
        assertEquals(2350, floorWithExtra.targetMl)
        assertEquals(1850, floorWithExtra.baseMl)
        assertTrue(floorWithExtra.usedFloor)
        assertEquals(500, floorWithExtra.trainingExtraMl)
    }

    @Test
    fun `AUTO target rounds to nearest 50 ml`() {
        // 3700 - 424 = 3276 -> 3300
        val roundUp = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 424.0,
            isTrainingDay = false
        )
        assertEquals(3300, roundUp.targetMl)

        // 3700 - 426 = 3274 -> 3250
        val roundDown = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 426.0,
            isTrainingDay = false
        )
        assertEquals(3250, roundDown.targetMl)

        // Halfway 3700 - 425 = 3275 -> 3300
        val roundHalfUp = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 425.0,
            isTrainingDay = false
        )
        assertEquals(3300, roundHalfUp.targetMl)
    }

    @Test
    fun `unsaved profile with null sex or age uses neutral 2500 ml flagged as isEstimate`() {
        val noAge = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = null,
            foodWaterMl = 0.0,
            isTrainingDay = false
        )
        assertEquals(2500, noAge.targetMl)
        assertEquals(2500, noAge.referenceMl)
        assertTrue(noAge.isEstimate)

        val noSex = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.AUTO,
            referenceData = testReferenceData(),
            sex = null,
            ageYears = 28,
            foodWaterMl = 0.0,
            isTrainingDay = false
        )
        assertEquals(2500, noSex.targetMl)
        assertTrue(noSex.isEstimate)
    }

    @Test
    fun `CUSTOM mode returns fixed custom target and ignores food water and training day`() {
        val custom = HydrationTargetCalculator.calculate(
            mode = HydrationTargetMode.CUSTOM,
            referenceData = testReferenceData(),
            sex = Sex.MALE,
            ageYears = 30,
            foodWaterMl = 2200.0,
            isTrainingDay = true,
            customTargetMl = 3100,
            trainingExtraMl = 750
        )

        assertEquals(3100, custom.targetMl)
        assertEquals(HydrationTargetMode.CUSTOM, custom.mode)
        assertNull(custom.referenceMl)
        assertEquals(0, custom.foodWaterMl)
        assertEquals(0, custom.trainingExtraMl)
        assertFalse(custom.isTrainingDay)
        assertFalse(custom.isEstimate)
        assertFalse(custom.usedFloor)
    }
}
