package com.example.hydration.ui

import androidx.annotation.StringRes
import com.example.R
import com.example.hydration.data.WaterLogValidation
import com.example.hydration.domain.HydrationPreset
import com.example.hydration.domain.HydrationUnits
import com.example.settings.data.HydrationVolumeUnit
import com.example.util.NumberInputNormalizer
import com.example.util.PinnedLocaleFormatters
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

object HydrationFormatting {

    @StringRes
    fun unitLabelRes(unit: HydrationVolumeUnit): Int = when (unit) {
        HydrationVolumeUnit.ML -> R.string.hydration_unit_ml
        HydrationVolumeUnit.FL_OZ -> R.string.hydration_unit_fl_oz
    }

    fun formatVolumeNumber(ml: Int, unit: HydrationVolumeUnit): String = when (unit) {
        HydrationVolumeUnit.ML -> PinnedLocaleFormatters.formatNumber("%d", ml)
        HydrationVolumeUnit.FL_OZ -> PinnedLocaleFormatters.formatDecimal(
            value = HydrationUnits.mlToFlOz(ml),
            decimals = 1,
            trimTrailingZero = true
        )
    }

    fun formatVolume(ml: Int, unit: HydrationVolumeUnit, unitLabel: String): String =
        "${formatVolumeNumber(ml, unit)} $unitLabel"

    fun formatVolume(ml: Double, unit: HydrationVolumeUnit, unitLabel: String): String {
        val numberStr = when (unit) {
            HydrationVolumeUnit.ML -> PinnedLocaleFormatters.formatNumber("%d", ml.roundToInt())
            HydrationVolumeUnit.FL_OZ -> PinnedLocaleFormatters.formatDecimal(
                value = HydrationUnits.mlToFlOz(ml),
                decimals = 1,
                trimTrailingZero = true
            )
        }
        return "$numberStr $unitLabel"
    }

    fun formatPresetButtonLabel(preset: HydrationPreset, unitLabel: String): String =
        "+${PinnedLocaleFormatters.formatNumber("%d", preset.displayAmount)} $unitLabel"

    fun formatEditableValue(ml: Int, unit: HydrationVolumeUnit): String =
        formatVolumeNumber(ml, unit)

    fun parseVolumeToMl(rawInput: String, unit: HydrationVolumeUnit): Int? {
        val normalized = NumberInputNormalizer.normalize(rawInput)
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (!parsed.isFinite() || parsed < 0.0) return null
        return when (unit) {
            HydrationVolumeUnit.ML -> parsed.roundToInt()
            HydrationVolumeUnit.FL_OZ -> HydrationUnits.flOzToRoundedMl(parsed)
        }
    }

    fun formatBoundForError(
        ml: Int,
        unit: HydrationVolumeUnit,
        unitLabel: String,
        isWaterLogMin: Boolean = false
    ): String {
        return when (unit) {
            HydrationVolumeUnit.ML -> "${PinnedLocaleFormatters.formatNumber("%d", ml)} $unitLabel"
            HydrationVolumeUnit.FL_OZ -> {
                if (isWaterLogMin && ml == WaterLogValidation.MIN_AMOUNT_ML) {
                    val minFlOz = maxOf(0.1, HydrationUnits.mlToFlOz(ml))
                    "${PinnedLocaleFormatters.formatDecimal(minFlOz, decimals = 1, trimTrailingZero = true)} $unitLabel"
                } else {
                    formatVolume(ml, unit, unitLabel)
                }
            }
        }
    }

    fun formatEntryTime(
        loggedAtMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = com.example.util.AppLocaleHolder.current
    ): String {
        val localTime = Instant.ofEpochMilli(loggedAtMs).atZone(zoneId).toLocalTime()
        val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(locale)
            .withDecimalStyle(DecimalStyle.STANDARD)
        return localTime.format(formatter)
    }
}
