package com.example.diary.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingBudgetTest {

    @Test
    fun zeroExtraMatchesTargetOnlyBehavior() {
        val under = ringBudgetState(1500.0, 2000.0, 0.0)
        assertEquals(calculateOuterCalorieArc(1500.0, 2000.0).isOverBudget, under.isOverBudget)
        assertFalse(under.isOverBudget)
        assertEquals(500.0, under.signedRemainingKcal, 0.001)

        val exact = ringBudgetState(2000.0, 2000.0, 0.0)
        assertEquals(calculateOuterCalorieArc(2000.0, 2000.0).isOverBudget, exact.isOverBudget)
        assertFalse(exact.isOverBudget)
        assertEquals(0.0, exact.signedRemainingKcal, 0.001)

        val over = ringBudgetState(2200.0, 2000.0, 0.0)
        assertEquals(calculateOuterCalorieArc(2200.0, 2000.0).isOverBudget, over.isOverBudget)
        assertTrue(over.isOverBudget)
        assertEquals(-200.0, over.signedRemainingKcal, 0.001)
    }

    @Test
    fun betweenTargetAndExtraIsNotOverBudget() {
        val state = ringBudgetState(consumedCalories = 2150.0, targetCalories = 2000.0, extraRoomKcal = 300.0)
        val arc = calculateOuterCalorieArc(consumedKcal = 2150.0, targetKcal = 2000.0)

        assertEquals(360f, arc.sweepAngle, 0.01f)
        assertFalse(state.isOverBudget)
        assertEquals(150.0, state.signedRemainingKcal, 0.001)
    }

    @Test
    fun aboveTargetPlusExtraIsOverBudget() {
        val state = ringBudgetState(consumedCalories = 2400.0, targetCalories = 2000.0, extraRoomKcal = 300.0)

        assertTrue(state.isOverBudget)
        assertEquals(-100.0, state.signedRemainingKcal, 0.001)
    }

    @Test
    fun zeroConsumedLeavesFullBudgetAndNotOver() {
        val state = ringBudgetState(consumedCalories = 0.0, targetCalories = 2000.0, extraRoomKcal = 250.0)

        assertFalse(state.isOverBudget)
        assertEquals(2250.0, state.signedRemainingKcal, 0.001)
    }

    @Test
    fun nonFiniteOrNegativeExtraIgnored() {
        val expected = ringBudgetState(2100.0, 2000.0, 0.0)
        assertEquals(expected, ringBudgetState(2100.0, 2000.0, Double.NaN))
        assertEquals(expected, ringBudgetState(2100.0, 2000.0, Double.POSITIVE_INFINITY))
        assertEquals(expected, ringBudgetState(2100.0, 2000.0, -150.0))
    }
}
