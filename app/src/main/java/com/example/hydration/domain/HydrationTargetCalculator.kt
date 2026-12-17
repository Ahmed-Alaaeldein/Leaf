package com.example.hydration.domain

import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.domain.Sex
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.calculateNutrientDefault
import kotlin.math.max
import kotlin.math.roundToInt

data class HydrationTarget(
    val targetMl: Int,
    val mode: HydrationTargetMode,
    val referenceMl: Int?,
    val foodWaterMl: Int,
    val baseMl: Int?,
    val trainingExtraMl: Int,
    val isTrainingDay: Boolean,
    val isEstimate: Boolean,
    val usedFloor: Boolean
)

object HydrationTargetCalculator {
    const val WATER_NUTRIENT_KEY = "water_g"
    const val NEUTRAL_ESTIMATE_TARGET_ML = AppSettings.DEFAULT_HYDRATION_CUSTOM_TARGET_ML
    const val ROUNDING_STEP_ML = 50

    // 50% floor is an app design choice, not an official value
    private const val BASE_FLOOR_FRACTION = 0.5

    fun calculate(
        mode: HydrationTargetMode,
        referenceData: ReferenceValuesData,
        sex: Sex?,
        ageYears: Int?,
        foodWaterMl: Double,
        isTrainingDay: Boolean,
        customTargetMl: Int = AppSettings.DEFAULT_HYDRATION_CUSTOM_TARGET_ML,
        trainingExtraMl: Int = AppSettings.DEFAULT_HYDRATION_TRAINING_EXTRA_ML
    ): HydrationTarget {
        return when (mode) {
            HydrationTargetMode.CUSTOM -> calculateCustom(customTargetMl)
            HydrationTargetMode.AUTO -> calculateAuto(
                referenceData = referenceData,
                sex = sex,
                ageYears = ageYears,
                foodWaterMl = foodWaterMl,
                isTrainingDay = isTrainingDay,
                trainingExtraMl = trainingExtraMl
            )
        }
    }

    fun calculateCustom(customTargetMl: Int): HydrationTarget {
        val clamped = AppSettings.normalizeHydrationCustomTargetMl(customTargetMl)
        return HydrationTarget(
            targetMl = clamped,
            mode = HydrationTargetMode.CUSTOM,
            referenceMl = null,
            foodWaterMl = 0,
            baseMl = null,
            trainingExtraMl = 0,
            isTrainingDay = false,
            isEstimate = false,
            usedFloor = false
        )
    }

    fun calculateAuto(
        referenceData: ReferenceValuesData,
        sex: Sex?,
        ageYears: Int?,
        foodWaterMl: Double,
        isTrainingDay: Boolean,
        trainingExtraMl: Int = AppSettings.DEFAULT_HYDRATION_TRAINING_EXTRA_ML
    ): HydrationTarget {
        val refDefault = calculateNutrientDefault(
            key = WATER_NUTRIENT_KEY,
            referenceData = referenceData,
            sex = sex,
            ageYears = ageYears,
            weightKg = null
        )?.defaultTarget

        val isEstimate: Boolean
        val referenceMl: Int
        if (refDefault != null && refDefault.isFinite() && refDefault > 0.0) {
            // 1 g water = 1 ml
            referenceMl = refDefault.roundToInt()
            isEstimate = false
        } else {
            referenceMl = NEUTRAL_ESTIMATE_TARGET_ML
            isEstimate = true
        }

        val safeFoodWater = if (foodWaterMl.isFinite()) foodWaterMl.coerceAtLeast(0.0) else 0.0
        // 50% floor: app design choice, not an official value
        val floorMl = BASE_FLOOR_FRACTION * referenceMl.toDouble()
        val subtracted = referenceMl.toDouble() - safeFoodWater
        val usedFloor = subtracted < floorMl
        val baseDouble = max(subtracted, floorMl)

        val appliedTrainingExtra = if (isTrainingDay) {
            AppSettings.normalizeHydrationTrainingExtraMl(trainingExtraMl)
        } else {
            0
        }

        val targetMl = roundToNearest50Ml(baseDouble + appliedTrainingExtra.toDouble())
        return HydrationTarget(
            targetMl = targetMl,
            mode = HydrationTargetMode.AUTO,
            referenceMl = referenceMl,
            foodWaterMl = safeFoodWater.roundToInt(),
            baseMl = baseDouble.roundToInt(),
            trainingExtraMl = appliedTrainingExtra,
            isTrainingDay = isTrainingDay,
            isEstimate = isEstimate,
            usedFloor = usedFloor
        )
    }

    fun roundToNearest50Ml(ml: Double): Int {
        if (!ml.isFinite() || ml <= 0.0) return 0
        return (ml / ROUNDING_STEP_ML.toDouble()).roundToInt() * ROUNDING_STEP_ML
    }
}
