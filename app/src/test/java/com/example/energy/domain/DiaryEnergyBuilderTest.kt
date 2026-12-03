package com.example.energy.domain

import com.example.energy.data.TrackerEnergyResult
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.ProfileData
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import com.example.settings.domain.calculateDailyTarget
import com.example.settings.domain.calculateEnergy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DiaryEnergyBuilderTest {

    private val now = Instant.parse("2026-04-10T12:00:00Z")

    private val sedentaryProfile = ProfileData(
        sex = Sex.MALE,
        ageYears = 30,
        heightCm = 175.0,
        weightKg = 75.0,
        activityLevel = ActivityLevel.SEDENTARY,
        goal = WeightGoal.LOSE,
        goalRateKgPerWeek = 0.5
    )

    @Test
    fun offStatusReturnsConfiguredTargetZeroExtra() {
        val result = buildDiaryEnergy(
            enabled = false,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(400.0, now),
            consumedKcal = 1500.0,
            configuredTargetKcal = 2000.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.OFF, result.status)
        assertEquals(2000.0, result.displayTargetKcal, 0.001)
        assertEquals(0.0, result.extraRoomKcal, 0.001)
        assertEquals(500.0, result.remainingKcal, 0.001)
        assertFalse(result.isOverBudget)
    }

    @Test
    fun extraRoomSubtractsActivityInTarget() {
        val expectedActivity = calculateEnergy(sedentaryProfile)!!.activityKcal
        val derivedTarget = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(500.0, now),
            consumedKcal = 2100.0,
            configuredTargetKcal = derivedTarget,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.ACTIVE, result.status)
        assertEquals(expectedActivity, result.alreadyInTargetKcal, 0.001)
        assertEquals(500.0 - expectedActivity, result.extraRoomKcal, 0.001)
        assertEquals(derivedTarget, result.displayTargetKcal, 0.001)
        assertEquals(derivedTarget + result.extraRoomKcal - 2100.0, result.remainingKcal, 0.001)
    }

    @Test
    fun extraRoomNeverNegativeWhenTrackerLower() {
        val derivedTarget = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val expectedActivity = calculateEnergy(sedentaryProfile)!!.activityKcal
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(80.0, now),
            consumedKcal = derivedTarget - 200.0,
            configuredTargetKcal = derivedTarget,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.ACTIVE, result.status)
        assertEquals(expectedActivity, result.alreadyInTargetKcal, 0.001)
        assertEquals(0.0, result.extraRoomKcal, 0.001)
        assertEquals(200.0, result.remainingKcal, 0.001)
    }

    @Test
    fun noActivityProfileSubtractsZeroActivity() {
        val profile = sedentaryProfile.copy(activityLevel = ActivityLevel.NO_ACTIVITY)
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(320.0, now),
            consumedKcal = 1200.0,
            configuredTargetKcal = 1800.0,
            profile = profile,
            profileSaved = true
        )
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(320.0, result.extraRoomKcal, 0.001)
        assertEquals(920.0, result.remainingKcal, 0.001)
    }

    @Test
    fun unsavedProfileSubtractsZeroActivity() {
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(250.0, now),
            consumedKcal = 1500.0,
            configuredTargetKcal = 2000.0,
            profile = sedentaryProfile,
            profileSaved = false
        )
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(250.0, result.extraRoomKcal, 0.001)
        assertEquals(750.0, result.remainingKcal, 0.001)
    }

    @Test
    fun dynamicBudgetMatchesComputeDayEnergy() {
        val dailyTarget = calculateDailyTarget(sedentaryProfile)!!
        val trackerKcal = 425.0
        val eatenKcal = 1400.0

        val dayEnergy = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = eatenKcal,
                bmrKcal = dailyTarget.bmr,
                trackerActiveKcal = trackerKcal,
                goalAdjustmentKcal = dailyTarget.goalAdjustmentKcal
            )
        )!!

        val diaryUi = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(trackerKcal, now),
            consumedKcal = eatenKcal,
            configuredTargetKcal = dailyTarget.dailyTargetKcal,
            profile = sedentaryProfile,
            profileSaved = true
        )

        assertEquals(DiaryEnergyStatus.ACTIVE, diaryUi.status)
        assertEquals(dayEnergy.budgetKcal, diaryUi.dynamicBudgetKcal, 0.001)
        assertEquals(dayEnergy.budgetKcal, diaryUi.displayTargetKcal, 0.001)
        assertEquals(dayEnergy.remainingKcal, diaryUi.remainingKcal, 0.001)
        assertFalse(diaryUi.isOverBudget)
    }

    @Test
    fun errorStatesKeepConfiguredTarget() {
        val cases = listOf(
            TrackerEnergyResult.NoPermission to DiaryEnergyStatus.NO_PERMISSION,
            TrackerEnergyResult.Unavailable to DiaryEnergyStatus.UNAVAILABLE,
            TrackerEnergyResult.NoData(now) to DiaryEnergyStatus.NO_DATA,
            TrackerEnergyResult.Error to DiaryEnergyStatus.ERROR
        )
        for ((trackerResult, expectedStatus) in cases) {
            val result = buildDiaryEnergy(
                enabled = true,
                mode = TrackerEnergyMode.DYNAMIC_BUDGET,
                trackerResult = trackerResult,
                consumedKcal = 2100.0,
                configuredTargetKcal = 2000.0,
                profile = sedentaryProfile,
                profileSaved = true
            )
            assertEquals(expectedStatus, result.status)
            assertEquals(2000.0, result.displayTargetKcal, 0.001)
            assertEquals(0.0, result.extraRoomKcal, 0.001)
            assertTrue(result.isOverBudget)
        }
    }

    @Test
    fun nonFiniteInputsFallbackToZeroSafely() {
        val nanConsumed = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(100.0, now),
            consumedKcal = Double.NaN,
            configuredTargetKcal = 2000.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.OFF, nanConsumed.status)
        assertTrue(nanConsumed.displayTargetKcal.isFinite())
        assertEquals(0.0, nanConsumed.displayTargetKcal, 0.001)

        val infTracker = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(Double.POSITIVE_INFINITY, now),
            consumedKcal = 1200.0,
            configuredTargetKcal = 2000.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.OFF, infTracker.status)
        assertTrue(infTracker.displayTargetKcal.isFinite())
        assertEquals(2000.0, infTracker.displayTargetKcal, 0.001)
    }

    @Test
    fun customTargetSubtractsNothingExtraRoom() {
        val customActProfile = sedentaryProfile.copy(
            activityLevel = ActivityLevel.CUSTOM,
            customActivityKcal = 400.0
        )
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1500.0,
            configuredTargetKcal = 2200.0,
            profile = customActProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.ACTIVE, result.status)
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(300.0, result.extraRoomKcal, 0.001)
        assertEquals(2200.0, result.displayTargetKcal, 0.001)
        assertEquals(1000.0, result.remainingKcal, 0.001)
    }

    @Test
    fun customTargetDynamicBaseIsConfigured() {
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1800.0,
            configuredTargetKcal = 2200.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.ACTIVE, result.status)
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(2200.0, result.baseDynamicBudgetKcal, 0.001)
        assertEquals(2500.0, result.dynamicBudgetKcal, 0.001)
        assertEquals(2500.0, result.displayTargetKcal, 0.001)
    }

    @Test
    fun derivedTargetWithinOneKcalIsDerived() {
        val derived = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val expectedActivity = calculateEnergy(sedentaryProfile)!!.activityKcal
        val baseline = calculateDailyTarget(profileForTrackerBaseline(sedentaryProfile))!!.dailyTargetKcal

        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(400.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = derived + 0.5,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(expectedActivity, result.alreadyInTargetKcal, 0.001)
        assertEquals(baseline, result.baseDynamicBudgetKcal, 0.001)
        assertEquals(baseline + 400.0, result.dynamicBudgetKcal, 0.001)
    }

    @Test
    fun derivedTargetOffByOneKcalIsCustom() {
        val derived = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val plusOne = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = derived + 1.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(0.0, plusOne.alreadyInTargetKcal, 0.001)
        assertEquals(300.0, plusOne.extraRoomKcal, 0.001)
        assertEquals(derived + 1.0, plusOne.baseDynamicBudgetKcal, 0.001)

        val minusOne = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = derived - 1.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(0.0, minusOne.alreadyInTargetKcal, 0.001)
        assertEquals(300.0, minusOne.extraRoomKcal, 0.001)
    }

    @Test
    fun derivedTargetOffByTwoKcalIsCustom() {
        val derived = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = derived + 2.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(derived + 2.0, result.baseDynamicBudgetKcal, 0.001)
        assertEquals(derived + 302.0, result.dynamicBudgetKcal, 0.001)
    }

    @Test
    fun customLevelActivityProfileCustomTarget() {
        val customLevelProfile = sedentaryProfile.copy(
            activityLevel = ActivityLevel.CUSTOM,
            customActivityKcal = 400.0
        )
        val customTargetResult = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = 2200.0,
            profile = customLevelProfile,
            profileSaved = true
        )
        assertEquals(0.0, customTargetResult.alreadyInTargetKcal, 0.001)
        assertEquals(300.0, customTargetResult.extraRoomKcal, 0.001)

        val derivedForCustomLevel = calculateDailyTarget(customLevelProfile)!!.dailyTargetKcal
        val derivedTargetResult = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(500.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = derivedForCustomLevel,
            profile = customLevelProfile,
            profileSaved = true
        )
        assertEquals(400.0, derivedTargetResult.alreadyInTargetKcal, 0.001)
        assertEquals(100.0, derivedTargetResult.extraRoomKcal, 0.001)
    }

    @Test
    fun derivedDynamicEqualsBaselineRecompute() {
        val daily = calculateDailyTarget(sedentaryProfile)!!
        val baseline = calculateDailyTarget(profileForTrackerBaseline(sedentaryProfile))!!.dailyTargetKcal
        val trackerKcal = 350.0
        val eatenKcal = 1200.0

        val dayEnergy = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = eatenKcal,
                bmrKcal = daily.bmr,
                trackerActiveKcal = trackerKcal,
                goalAdjustmentKcal = daily.goalAdjustmentKcal
            )
        )!!
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(trackerKcal, now),
            consumedKcal = eatenKcal,
            configuredTargetKcal = daily.dailyTargetKcal + 0.5,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(baseline, result.baseDynamicBudgetKcal, 0.001)
        assertEquals(baseline + trackerKcal, result.dynamicBudgetKcal, 0.001)
        assertEquals(dayEnergy.budgetKcal, result.dynamicBudgetKcal, 0.001)
    }

    @Test
    fun nanTrackerFallsBackToOff() {
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.EXTRA_ROOM,
            trackerResult = TrackerEnergyResult.Value(Double.NaN, now),
            consumedKcal = 900.0,
            configuredTargetKcal = 2000.0,
            profile = sedentaryProfile,
            profileSaved = true
        )
        assertEquals(DiaryEnergyStatus.OFF, result.status)
        assertEquals(0.0, result.trackerActiveKcal, 0.001)
        assertEquals(0.0, result.extraRoomKcal, 0.001)
        assertEquals(2000.0, result.displayTargetKcal, 0.001)
    }

    @Test
    fun unsavedProfileMatchingComputedIsCustom() {
        val computedTarget = calculateDailyTarget(sedentaryProfile)!!.dailyTargetKcal
        val result = buildDiaryEnergy(
            enabled = true,
            mode = TrackerEnergyMode.DYNAMIC_BUDGET,
            trackerResult = TrackerEnergyResult.Value(300.0, now),
            consumedKcal = 1000.0,
            configuredTargetKcal = computedTarget,
            profile = sedentaryProfile,
            profileSaved = false
        )
        assertEquals(0.0, result.alreadyInTargetKcal, 0.001)
        assertEquals(computedTarget, result.baseDynamicBudgetKcal, 0.001)
        assertEquals(computedTarget + 300.0, result.dynamicBudgetKcal, 0.001)
        assertEquals(300.0, result.extraRoomKcal, 0.001)
    }
}
