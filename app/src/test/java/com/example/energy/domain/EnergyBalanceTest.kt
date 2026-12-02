package com.example.energy.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyBalanceTest {

    @Test
    fun surplusBalanceWhenEatenExceedsBurned() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 2400.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 450.0,
                goalAdjustmentKcal = 0.0
            )
        )!!
        assertEquals(2150.0, result.burnedKcal, 0.001)
        assertEquals(250.0, result.balanceKcal, 0.001)
        assertEquals(2150.0, result.budgetKcal, 0.001)
        assertEquals(-250.0, result.remainingKcal, 0.001)
        assertTrue(result.hasTrackerData)
        assertFalse(result.isBudgetBelowBmr)
    }

    @Test
    fun deficitBalanceWhenBurnedExceedsEaten() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 1800.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 500.0,
                goalAdjustmentKcal = -300.0
            )
        )!!
        assertEquals(2200.0, result.burnedKcal, 0.001)
        assertEquals(-400.0, result.balanceKcal, 0.001)
        assertEquals(1900.0, result.budgetKcal, 0.001)
        assertEquals(100.0, result.remainingKcal, 0.001)
        assertTrue(result.hasTrackerData)
        assertFalse(result.isBudgetBelowBmr)
    }

    @Test
    fun noTrackerDataUsesBmrAsBurned() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 1500.0,
                bmrKcal = 1650.0,
                trackerActiveKcal = null,
                goalAdjustmentKcal = 0.0
            )
        )!!
        assertEquals(1650.0, result.burnedKcal, 0.001)
        assertEquals(1650.0, result.budgetKcal, 0.001)
        assertEquals(-150.0, result.balanceKcal, 0.001)
        assertEquals(150.0, result.remainingKcal, 0.001)
        assertFalse(result.hasTrackerData)
    }

    @Test
    fun negativeEatenAndTrackerValuesAreClamped() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = -200.0,
                bmrKcal = 1600.0,
                trackerActiveKcal = -50.0,
                goalAdjustmentKcal = 0.0
            )
        )!!
        assertEquals(1600.0, result.burnedKcal, 0.001)
        assertEquals(-1600.0, result.balanceKcal, 0.001)
        assertEquals(1600.0, result.remainingKcal, 0.001)
        assertTrue(result.hasTrackerData)
    }

    @Test
    fun bmrZeroOrNegativeReturnsNull() {
        assertNull(
            computeDayEnergy(
                DayEnergyInput(eatenKcal = 1000.0, bmrKcal = 0.0, trackerActiveKcal = 100.0, goalAdjustmentKcal = 0.0)
            )
        )
        assertNull(
            computeDayEnergy(
                DayEnergyInput(eatenKcal = 1000.0, bmrKcal = -10.0, trackerActiveKcal = 100.0, goalAdjustmentKcal = 0.0)
            )
        )
    }

    @Test
    fun nanOrInfiniteInputsReturnNull() {
        val valid = DayEnergyInput(eatenKcal = 1500.0, bmrKcal = 1600.0, trackerActiveKcal = 200.0, goalAdjustmentKcal = 0.0)
        assertNull(computeDayEnergy(valid.copy(eatenKcal = Double.NaN)))
        assertNull(computeDayEnergy(valid.copy(bmrKcal = Double.POSITIVE_INFINITY)))
        assertNull(computeDayEnergy(valid.copy(trackerActiveKcal = Double.NEGATIVE_INFINITY)))
        assertNull(computeDayEnergy(valid.copy(goalAdjustmentKcal = Double.NaN)))
    }

    @Test
    fun loseGoalBelowBmrSetsFlag() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 1200.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 200.0,
                goalAdjustmentKcal = -550.0
            )
        )!!
        assertEquals(1350.0, result.budgetKcal, 0.001)
        assertTrue(result.isBudgetBelowBmr)
    }

    @Test
    fun loseGoalAboveBmrFlagIsFalse() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 1200.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 600.0,
                goalAdjustmentKcal = -550.0
            )
        )!!
        assertEquals(1750.0, result.budgetKcal, 0.001)
        assertFalse(result.isBudgetBelowBmr)
    }

    @Test
    fun gainGoalAddsAdjustment() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 2100.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 300.0,
                goalAdjustmentKcal = 400.0
            )
        )!!
        assertEquals(2000.0, result.burnedKcal, 0.001)
        assertEquals(2400.0, result.budgetKcal, 0.001)
        assertEquals(300.0, result.remainingKcal, 0.001)
        assertFalse(result.isBudgetBelowBmr)
    }

    @Test
    fun maintainGoalHasZeroAdjustment() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 2000.0,
                bmrKcal = 1700.0,
                trackerActiveKcal = 300.0,
                goalAdjustmentKcal = 0.0
            )
        )!!
        assertEquals(2000.0, result.budgetKcal, 0.001)
        assertEquals(0.0, result.remainingKcal, 0.001)
        assertEquals(0.0, result.balanceKcal, 0.001)
    }

    @Test
    fun remainingMathIsBudgetMinusEaten() {
        val result = computeDayEnergy(
            DayEnergyInput(
                eatenKcal = 1725.5,
                bmrKcal = 1600.0,
                trackerActiveKcal = 275.5,
                goalAdjustmentKcal = -250.0
            )
        )!!
        assertEquals(result.budgetKcal - 1725.5, result.remainingKcal, 0.0001)
        assertEquals(-100.0, result.remainingKcal, 0.001)
    }
}
