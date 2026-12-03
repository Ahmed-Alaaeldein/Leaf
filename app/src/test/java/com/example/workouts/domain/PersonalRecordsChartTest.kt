package com.example.workouts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordsChartTest {

    @Test
    fun chartMetricFallbackOrderEstimated1RmFirst() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 0.0, reps = 20),   // bodyweight
            LoggedSet(setId = 2L, date = 20001L, weightKg = 60.0, reps = 15),  // weighted, >12 reps
            LoggedSet(setId = 3L, date = 20002L, weightKg = 80.0, reps = 6),   // e1RM = 96.0
            LoggedSet(setId = 4L, date = 20003L, weightKg = 90.0, reps = 3)    // e1RM = 99.0
        )
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(ProgressChartMetric.ESTIMATED_1RM, chart!!.metric)
        assertEquals(2, chart.points.size)
        assertEquals(20002L, chart.points[0].epochDay)
        assertEquals(96.0, chart.points[0].value, 1e-6)
        assertEquals(20003L, chart.points[1].epochDay)
        assertEquals(99.0, chart.points[1].value, 1e-6)
    }

    @Test
    fun chartMetricFallbackToHeaviestWhenNo1Rm() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 50.0, reps = 15), // >12 reps -> no e1RM
            LoggedSet(setId = 2L, date = 20001L, weightKg = 55.0, reps = 14)  // >12 reps -> no e1RM
        )
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(ProgressChartMetric.HEAVIEST_WEIGHT, chart!!.metric)
        assertEquals(2, chart.points.size)
        assertEquals(50.0, chart.points[0].value, 1e-6)
        assertEquals(55.0, chart.points[1].value, 1e-6)
    }

    @Test
    fun chartMetricFallbackToRepsWhenBodyweightOnly() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 0.0, reps = 10),
            LoggedSet(setId = 2L, date = 20001L, weightKg = null, reps = 14)
        )
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(ProgressChartMetric.MOST_REPS_BODYWEIGHT, chart!!.metric)
        assertEquals(2, chart.points.size)
        assertEquals(10.0, chart.points[0].value, 1e-6)
        assertEquals(14.0, chart.points[1].value, 1e-6)
    }

    @Test
    fun chartSkipsSessionsWithoutMetricValue() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),   // e1RM = 93.33
            LoggedSet(setId = 2L, date = 20001L, weightKg = 60.0, reps = 15),  // high-rep day: no e1RM
            LoggedSet(setId = 3L, date = 20002L, weightKg = 0.0, reps = 12),   // bodyweight day: no e1RM
            LoggedSet(setId = 4L, date = 20003L, weightKg = 85.0, reps = 5)    // e1RM = 99.17
        )
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(ProgressChartMetric.ESTIMATED_1RM, chart!!.metric)
        assertEquals(2, chart.points.size)
        assertEquals(listOf(20000L, 20003L), chart.points.map { it.epochDay })
        assertTrue(chart.points.none { it.value == 0.0 })
    }

    @Test
    fun chartCapsAtThirtyMostRecentSessions() {
        val history = (1..40).map { dayOffset ->
            LoggedSet(
                setId = dayOffset.toLong(),
                date = 20000L + dayOffset,
                weightKg = 50.0 + dayOffset,
                reps = 5
            )
        }
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(MAX_CHART_SESSIONS, chart!!.points.size)
        assertEquals(20011L, chart.points.first().epochDay)
        assertEquals(20040L, chart.points.last().epochDay)
    }

    @Test
    fun chartReturnsNullWhenUnderTwoSessions() {
        assertNull(computeExerciseProgressChart(emptyList()))

        val singleSessionMultipleSets = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),
            LoggedSet(setId = 2L, date = 20000L, weightKg = 85.0, reps = 5)
        )
        assertNull(computeExerciseProgressChart(singleSessionMultipleSets))

        val onlyOneEligibleSession = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 60.0, reps = 15)
        )
        assertNull(computeExerciseProgressChart(onlyOneEligibleSession))
    }

    @Test
    fun chartEqualValuesScalingAvoidsZeroDivision() {
        val points = listOf(
            ProgressChartPoint(epochDay = 20000L, value = 100.0),
            ProgressChartPoint(epochDay = 20001L, value = 100.0),
            ProgressChartPoint(epochDay = 20002L, value = 100.0)
        )
        val scale = computeProgressChartScale(points)
        assertEquals(100.0, scale.dataMin, 1e-6)
        assertEquals(100.0, scale.dataMax, 1e-6)
        assertTrue(scale.paddedMax > scale.paddedMin)
        assertTrue((scale.paddedMax - scale.paddedMin) >= MIN_CHART_VISIBLE_SPAN)
        assertEquals(4, scale.ticks.size)
        assertEquals(scale.paddedMin, scale.ticks.first(), 1e-6)
        assertEquals(scale.paddedMax, scale.ticks.last(), 1e-6)
    }

    @Test
    fun chartScaleIgnoresNanAndNegativeValues() {
        val points = listOf(
            ProgressChartPoint(epochDay = 20000L, value = Double.NaN),
            ProgressChartPoint(epochDay = 20001L, value = -15.0),
            ProgressChartPoint(epochDay = 20002L, value = 80.0),
            ProgressChartPoint(epochDay = 20003L, value = 100.0),
            ProgressChartPoint(epochDay = 20004L, value = Double.POSITIVE_INFINITY)
        )
        val scale = computeProgressChartScale(points)
        assertEquals(80.0, scale.dataMin, 1e-6)
        assertEquals(100.0, scale.dataMax, 1e-6)
        assertTrue(scale.paddedMin.isFinite() && scale.paddedMax.isFinite())
        assertTrue(scale.paddedMin < 80.0)
        assertTrue(scale.paddedMax > 100.0)
    }

    @Test
    fun chartSingleSessionPerDayPicksDailyBest() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 70.0, reps = 5),  // e1RM = 81.67
            LoggedSet(setId = 2L, date = 20000L, weightKg = 90.0, reps = 5),  // e1RM = 105.0 (best)
            LoggedSet(setId = 3L, date = 20001L, weightKg = 80.0, reps = 5),  // e1RM = 93.33
            LoggedSet(setId = 4L, date = 20001L, weightKg = 95.0, reps = 5)   // e1RM = 110.83 (best)
        )
        val chart = computeExerciseProgressChart(history)
        assertNotNull(chart)
        assertEquals(2, chart!!.points.size)
        assertEquals(105.0, chart.points[0].value, 1e-6)
        assertEquals(95.0 * (1.0 + 5.0 / 30.0), chart.points[1].value, 1e-6)
    }
}
