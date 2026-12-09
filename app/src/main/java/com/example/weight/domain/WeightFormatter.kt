package com.example.weight.domain

import com.example.settings.domain.EnergyValidationConstants
import com.example.settings.domain.UnitConverters
import com.example.settings.domain.WeightUnit
import com.example.util.PinnedLocaleFormatters
import java.util.Locale
import kotlin.math.abs

object WeightFormatter {

    fun toDisplayValue(weightKg: Double, unit: WeightUnit): Double {
        return when (unit) {
            WeightUnit.KG -> weightKg
            WeightUnit.LB -> UnitConverters.kgToLb(weightKg)
        }
    }

    fun formatWeightNumber(
        weightKg: Double,
        unit: WeightUnit,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String {
        val display = toDisplayValue(weightKg, unit)
        return PinnedLocaleFormatters.formatNumber("%.1f", display)
    }

    fun formatSignedDeltaNumber(
        deltaKg: Double,
        unit: WeightUnit,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String {
        val display = toDisplayValue(deltaKg, unit)
        return when {
            display <= -0.05 -> "\u2212" + PinnedLocaleFormatters.formatNumber("%.1f", abs(display))
            display >= 0.05 -> "+" + PinnedLocaleFormatters.formatNumber("%.1f", display)
            else -> PinnedLocaleFormatters.formatNumber("%.1f", 0.0)
        }
    }

    fun formatMinBound(
        unit: WeightUnit,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String {
        val value = toDisplayValue(EnergyValidationConstants.WEIGHT_KG_MIN, unit)
        return PinnedLocaleFormatters.formatNumber("%.1f", value)
    }

    fun formatMaxBound(
        unit: WeightUnit,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String {
        val value = toDisplayValue(EnergyValidationConstants.WEIGHT_KG_MAX, unit)
        return PinnedLocaleFormatters.formatNumber("%.1f", value)
    }

    fun formatForEditInput(
        weightKg: Double,
        unit: WeightUnit,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String {
        val display = toDisplayValue(weightKg, unit)
        val formatted = PinnedLocaleFormatters.formatNumber("%.2f", display)
        return if (formatted.contains('.')) {
            formatted.trimEnd('0').trimEnd('.')
        } else {
            formatted
        }
    }
}
