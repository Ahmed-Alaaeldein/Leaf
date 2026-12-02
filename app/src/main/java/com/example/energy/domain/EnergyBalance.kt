package com.example.energy.domain

import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.ProfileData

data class DayEnergyInput(
    val eatenKcal: Double,
    val bmrKcal: Double,
    val trackerActiveKcal: Double?,
    val goalAdjustmentKcal: Double
)

data class DayEnergyResult(
    val burnedKcal: Double,
    val budgetKcal: Double,
    val remainingKcal: Double,
    val balanceKcal: Double,
    val hasTrackerData: Boolean,
    val isBudgetBelowBmr: Boolean
)

/**
 * Computes the daily energy balance from eaten calories, BMR, optional Health Connect tracker
 * active calories, and goal calorie adjustment.
 *
 * Why: Static activity multipliers already include exercise energy, whereas Health Connect active
 * calories exclude resting metabolism (BMR). Adding tracker calories on top of a static activity
 * multiplier would count exercise twice, so daily burn here is BMR plus optional tracker kcal.
 */
fun computeDayEnergy(input: DayEnergyInput): DayEnergyResult? {
    if (!input.eatenKcal.isFinite() ||
        !input.bmrKcal.isFinite() ||
        !input.goalAdjustmentKcal.isFinite()
    ) {
        return null
    }
    val rawTracker = input.trackerActiveKcal
    if (rawTracker != null && !rawTracker.isFinite()) {
        return null
    }
    if (input.bmrKcal <= 0.0) {
        return null
    }
    val eaten = input.eatenKcal.coerceAtLeast(0.0)
    val tracker = rawTracker?.coerceAtLeast(0.0)
    val burned = input.bmrKcal + (tracker ?: 0.0)
    val balance = eaten - burned
    val budget = burned + input.goalAdjustmentKcal
    val remaining = budget - eaten
    val isBudgetBelowBmr = input.goalAdjustmentKcal < 0.0 && budget < input.bmrKcal
    return DayEnergyResult(
        burnedKcal = burned,
        budgetKcal = budget,
        remainingKcal = remaining,
        balanceKcal = balance,
        hasTrackerData = tracker != null,
        isBudgetBelowBmr = isBudgetBelowBmr
    )
}

/**
 * Returns a copy of [profile] with [ActivityLevel.NO_ACTIVITY] and null [ProfileData.customActivityKcal]
 * so resting metabolism serves as the baseline when tracker active calories are added.
 *
 * Why: Static activity multipliers already include exercise energy, while Health Connect active
 * calories exclude resting metabolism; using `NO_ACTIVITY` prevents counting exercise twice.
 */
fun profileForTrackerBaseline(profile: ProfileData): ProfileData =
    profile.copy(activityLevel = ActivityLevel.NO_ACTIVITY, customActivityKcal = null)

/**
 * Returns true when tracker energy is enabled for a saved profile that still has a non-baseline
 * static activity level or positive custom activity calories.
 *
 * Why: Because static activity multipliers already include exercise energy and Health Connect active
 * calories exclude resting metabolism, keeping an active multiplier alongside tracker calories would
 * count exercise twice (`CUSTOM` with null or `0.0` adds nothing and does not double-count).
 */
fun needsNoActivityBaseline(
    trackerEnabled: Boolean,
    profileSaved: Boolean,
    activityLevel: ActivityLevel,
    customActivityKcal: Double?
): Boolean {
    if (!trackerEnabled || !profileSaved) return false
    if (activityLevel == ActivityLevel.NO_ACTIVITY) return false
    if (activityLevel == ActivityLevel.CUSTOM && (customActivityKcal == null || customActivityKcal == 0.0)) {
        return false
    }
    return true
}
