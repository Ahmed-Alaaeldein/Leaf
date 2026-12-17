package com.example.hydration.domain

import com.example.settings.data.HydrationVolumeUnit
import kotlin.math.roundToInt

data class HydrationPreset(
    val displayAmount: Int,
    val unit: HydrationVolumeUnit,
    val amountMl: Int
)

object HydrationUnits {
    const val ML_PER_US_FL_OZ: Double = 29.5735

    private val ML_PRESET_AMOUNTS = listOf(250, 500, 750)
    private val FL_OZ_PRESET_AMOUNTS = listOf(8, 16, 24)

    fun mlToFlOz(ml: Int): Double = ml.toDouble() / ML_PER_US_FL_OZ

    fun mlToFlOz(ml: Double): Double = ml / ML_PER_US_FL_OZ

    fun flOzToMl(flOz: Double): Double = flOz * ML_PER_US_FL_OZ

    fun flOzToRoundedMl(flOz: Double): Int = (flOz * ML_PER_US_FL_OZ).roundToInt()

    fun presetsForUnit(unit: HydrationVolumeUnit): List<HydrationPreset> {
        return when (unit) {
            HydrationVolumeUnit.ML -> ML_PRESET_AMOUNTS.map { amount ->
                HydrationPreset(
                    displayAmount = amount,
                    unit = HydrationVolumeUnit.ML,
                    amountMl = amount
                )
            }
            HydrationVolumeUnit.FL_OZ -> FL_OZ_PRESET_AMOUNTS.map { flOz ->
                HydrationPreset(
                    displayAmount = flOz,
                    unit = HydrationVolumeUnit.FL_OZ,
                    amountMl = flOzToRoundedMl(flOz.toDouble())
                )
            }
        }
    }

    fun presetAmountsMl(unit: HydrationVolumeUnit): List<Int> =
        presetsForUnit(unit).map { it.amountMl }
}
