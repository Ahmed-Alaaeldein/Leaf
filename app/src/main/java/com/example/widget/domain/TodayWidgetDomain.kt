package com.example.widget.domain

import com.example.diary.data.DiaryEntryEntity
import com.example.energy.data.TrackerEnergyResult
import com.example.energy.domain.buildDiaryEnergy
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.domain.ServingCalculator
import com.example.settings.data.ProfileSettings
import com.example.settings.data.TrackerEnergyMode
import com.example.diary.data.NutritionTargets
import com.example.util.PinnedLocaleFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

sealed interface TodayWidgetState {
    data class Ready(
        val consumedKcal: Int,
        val targetKcal: Int,
        val remainingOrOverKcal: Int,
        val isOverBudget: Boolean,
        val proteinG: Int,
        val carbsG: Int,
        val fatG: Int,
        val formattedConsumed: String,
        val formattedTarget: String,
        val formattedRemainingOrOver: String,
        val formattedProteinG: String,
        val formattedCarbsG: String,
        val formattedFatG: String
    ) : TodayWidgetState

    data object SetupRequired : TodayWidgetState
}

object TodayWidgetBuilder {

    fun build(
        entries: List<DiaryEntryEntity>,
        existingFoodsMap: Map<String, FoodEntity>,
        macroMap: Map<String, FoodMacros>,
        customCalorieTarget: Double?,
        profileSaved: Boolean,
        profileSettings: ProfileSettings,
        trackerEnergyEnabled: Boolean,
        trackerEnergyMode: TrackerEnergyMode,
        storedTrackerEnergy: StoredTrackerEnergy?,
        todayEpochDay: Long,
        locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): TodayWidgetState {
        if (!profileSaved && customCalorieTarget == null) {
            return TodayWidgetState.SetupRequired
        }

        var dayKcal = 0.0
        var dayProtein = 0.0
        var dayCarbs = 0.0
        var dayFat = 0.0

        for (entry in entries) {
            if (!existingFoodsMap.containsKey(entry.foodId)) continue
            val macros = macroMap[entry.foodId] ?: continue
            dayKcal += ServingCalculator.nutrientAmount(macros.energyKcal, entry.grams)
            dayProtein += ServingCalculator.nutrientAmount(macros.proteinG, entry.grams)
            dayCarbs += ServingCalculator.nutrientAmount(macros.carbsG, entry.grams)
            dayFat += ServingCalculator.nutrientAmount(macros.fatG, entry.grams)
        }

        val effectiveCalorieTarget = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET
        val sameDayTrackerKcal = storedTrackerEnergy
            ?.takeIf {
                it.epochDay == todayEpochDay &&
                    it.activeKcal.isFinite() &&
                    it.activeKcal >= 0.0
            }
            ?.activeKcal

        val trackerResult: TrackerEnergyResult = when {
            !trackerEnergyEnabled -> TrackerEnergyResult.Disabled
            sameDayTrackerKcal != null -> TrackerEnergyResult.Value(kcal = sameDayTrackerKcal, readAt = Instant.EPOCH)
            else -> TrackerEnergyResult.NoData(readAt = Instant.EPOCH)
        }

        val energyUi = buildDiaryEnergy(
            enabled = trackerEnergyEnabled,
            mode = trackerEnergyMode,
            trackerResult = trackerResult,
            consumedKcal = dayKcal,
            configuredTargetKcal = effectiveCalorieTarget,
            profile = profileSettings.toProfileData(),
            profileSaved = profileSaved
        )

        val consumedKcal = dayKcal.roundToInt().coerceAtLeast(0)
        val targetKcal = energyUi.displayTargetKcal.roundToInt().coerceAtLeast(0)
        val isOverBudget = energyUi.isOverBudget
        val remainingOrOverKcal = if (isOverBudget) {
            (-energyUi.remainingKcal).roundToInt().coerceAtLeast(0)
        } else {
            energyUi.remainingKcal.roundToInt().coerceAtLeast(0)
        }

        val proteinG = dayProtein.roundToInt().coerceAtLeast(0)
        val carbsG = dayCarbs.roundToInt().coerceAtLeast(0)
        val fatG = dayFat.roundToInt().coerceAtLeast(0)

        return TodayWidgetState.Ready(
            consumedKcal = consumedKcal,
            targetKcal = targetKcal,
            remainingOrOverKcal = remainingOrOverKcal,
            isOverBudget = isOverBudget,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            formattedConsumed = formatInt(consumedKcal, locale),
            formattedTarget = formatInt(targetKcal, locale),
            formattedRemainingOrOver = formatInt(remainingOrOverKcal, locale),
            formattedProteinG = formatInt(proteinG, locale),
            formattedCarbsG = formatInt(carbsG, locale),
            formattedFatG = formatInt(fatG, locale)
        )
    }

    fun formatInt(
        value: Int,
        @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
    ): String = PinnedLocaleFormatters.formatInteger(value)

    fun nextMidnightTriggerMillis(
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today = now.atZone(zone).toLocalDate()
        val nextMidnight = today.plusDays(1).atStartOfDay(zone).toInstant()
        return nextMidnight.toEpochMilli() + MIDNIGHT_SAFETY_OFFSET_MS
    }

    private const val MIDNIGHT_SAFETY_OFFSET_MS = 1_000L
}
