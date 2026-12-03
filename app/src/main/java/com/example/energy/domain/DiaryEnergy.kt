package com.example.energy.domain

import com.example.energy.data.TrackerEnergyResult
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.ProfileData
import com.example.settings.domain.calculateEnergy

enum class DiaryEnergyStatus {
    OFF,
    ACTIVE,
    NO_PERMISSION,
    UNAVAILABLE,
    NO_DATA,
    ERROR
}

data class DiaryEnergyUi(
    val status: DiaryEnergyStatus,
    val mode: TrackerEnergyMode,
    val consumedKcal: Double,
    val configuredTargetKcal: Double,
    val alreadyInTargetKcal: Double,
    val trackerActiveKcal: Double,
    val extraRoomKcal: Double,
    val baseDynamicBudgetKcal: Double,
    val dynamicBudgetKcal: Double,
    val displayTargetKcal: Double,
    val remainingKcal: Double,
    val isOverBudget: Boolean
)

/**
 * Pure builder computing the Diary calorie card tracker energy summary ([DiaryEnergyUi]).
 *
 * Why: Static activity multipliers already include exercise energy, whereas Health Connect active
 * calories exclude resting metabolism (BMR). Adding tracker calories directly on top of an active
 * multiplier would count exercise twice, so `alreadyInTargetKcal` is subtracted first.
 *
 * In `DYNAMIC_BUDGET`, when `configuredTargetKcal` is derived from `calculateDailyTarget(profile)`
 * (`bmr + activityKcal + goalAdjustmentKcal`):
 * - `baseDynamicBudgetKcal = configuredTargetKcal - alreadyInTargetKcal = bmr + goalAdjustmentKcal`
 * - `dynamicBudgetKcal = baseDynamicBudgetKcal + trackerActiveKcal = (bmr + trackerActiveKcal) + goalAdjustmentKcal`
 * which equals `computeDayEnergy(DayEnergyInput(...)).budgetKcal`.
 */
fun buildDiaryEnergy(
    enabled: Boolean,
    mode: TrackerEnergyMode,
    trackerResult: TrackerEnergyResult,
    consumedKcal: Double,
    configuredTargetKcal: Double,
    profile: ProfileData,
    profileSaved: Boolean
): DiaryEnergyUi {
    if (!consumedKcal.isFinite() || !configuredTargetKcal.isFinite()) {
        return offFallbackUi(mode = mode, consumedKcal = 0.0, configuredTargetKcal = 0.0)
    }

    val safeConsumed = consumedKcal.coerceAtLeast(0.0)
    val safeConfiguredTarget = configuredTargetKcal.coerceAtLeast(0.0)

    if (!enabled || trackerResult is TrackerEnergyResult.Disabled) {
        return offFallbackUi(
            mode = mode,
            consumedKcal = safeConsumed,
            configuredTargetKcal = safeConfiguredTarget
        )
    }

    val alreadyInTargetKcal = if (profileSaved) {
        calculateEnergy(profile)?.activityKcal?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    } else {
        0.0
    }
    val baseDynamicBudgetKcal = (safeConfiguredTarget - alreadyInTargetKcal).coerceAtLeast(0.0)

    val mappedErrorStatus = when (trackerResult) {
        is TrackerEnergyResult.NoPermission -> DiaryEnergyStatus.NO_PERMISSION
        is TrackerEnergyResult.Unavailable -> DiaryEnergyStatus.UNAVAILABLE
        is TrackerEnergyResult.NoData -> DiaryEnergyStatus.NO_DATA
        is TrackerEnergyResult.Error -> DiaryEnergyStatus.ERROR
        is TrackerEnergyResult.Value -> null
        is TrackerEnergyResult.Disabled -> DiaryEnergyStatus.OFF
    }

    if (mappedErrorStatus != null) {
        return DiaryEnergyUi(
            status = mappedErrorStatus,
            mode = mode,
            consumedKcal = safeConsumed,
            configuredTargetKcal = safeConfiguredTarget,
            alreadyInTargetKcal = alreadyInTargetKcal,
            trackerActiveKcal = 0.0,
            extraRoomKcal = 0.0,
            baseDynamicBudgetKcal = baseDynamicBudgetKcal,
            dynamicBudgetKcal = safeConfiguredTarget,
            displayTargetKcal = safeConfiguredTarget,
            remainingKcal = safeConfiguredTarget - safeConsumed,
            isOverBudget = safeConsumed > safeConfiguredTarget
        )
    }

    val rawTracker = (trackerResult as TrackerEnergyResult.Value).kcal
    if (!rawTracker.isFinite()) {
        return offFallbackUi(
            mode = mode,
            consumedKcal = safeConsumed,
            configuredTargetKcal = safeConfiguredTarget
        )
    }

    val trackerActiveKcal = rawTracker.coerceAtLeast(0.0)
    val extraRoomKcal = maxOf(0.0, trackerActiveKcal - alreadyInTargetKcal)
    val dynamicBudgetKcal = baseDynamicBudgetKcal + trackerActiveKcal

    val displayTargetKcal = when (mode) {
        TrackerEnergyMode.EXTRA_ROOM -> safeConfiguredTarget
        TrackerEnergyMode.DYNAMIC_BUDGET -> dynamicBudgetKcal
    }
    val effectiveBudgetKcal = when (mode) {
        TrackerEnergyMode.EXTRA_ROOM -> safeConfiguredTarget + extraRoomKcal
        TrackerEnergyMode.DYNAMIC_BUDGET -> dynamicBudgetKcal
    }

    return DiaryEnergyUi(
        status = DiaryEnergyStatus.ACTIVE,
        mode = mode,
        consumedKcal = safeConsumed,
        configuredTargetKcal = safeConfiguredTarget,
        alreadyInTargetKcal = alreadyInTargetKcal,
        trackerActiveKcal = trackerActiveKcal,
        extraRoomKcal = extraRoomKcal,
        baseDynamicBudgetKcal = baseDynamicBudgetKcal,
        dynamicBudgetKcal = dynamicBudgetKcal,
        displayTargetKcal = displayTargetKcal,
        remainingKcal = effectiveBudgetKcal - safeConsumed,
        isOverBudget = safeConsumed > effectiveBudgetKcal
    )
}

private fun offFallbackUi(
    mode: TrackerEnergyMode,
    consumedKcal: Double,
    configuredTargetKcal: Double
): DiaryEnergyUi {
    return DiaryEnergyUi(
        status = DiaryEnergyStatus.OFF,
        mode = mode,
        consumedKcal = consumedKcal,
        configuredTargetKcal = configuredTargetKcal,
        alreadyInTargetKcal = 0.0,
        trackerActiveKcal = 0.0,
        extraRoomKcal = 0.0,
        baseDynamicBudgetKcal = configuredTargetKcal,
        dynamicBudgetKcal = configuredTargetKcal,
        displayTargetKcal = configuredTargetKcal,
        remainingKcal = configuredTargetKcal - consumedKcal,
        isOverBudget = consumedKcal > configuredTargetKcal
    )
}
