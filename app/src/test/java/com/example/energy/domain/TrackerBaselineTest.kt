package com.example.energy.domain

import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.BmrFormula
import com.example.settings.domain.ProfileData
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerBaselineTest {

    @Test
    fun needsBaselineForStandardActivityLevels() {
        val nonBaselineLevels = listOf(
            ActivityLevel.SEDENTARY,
            ActivityLevel.LIGHTLY_ACTIVE,
            ActivityLevel.MODERATELY_ACTIVE,
            ActivityLevel.VERY_ACTIVE
        )
        for (level in nonBaselineLevels) {
            assertTrue(
                "Expected true for $level",
                needsNoActivityBaseline(
                    trackerEnabled = true,
                    profileSaved = true,
                    activityLevel = level,
                    customActivityKcal = null
                )
            )
        }
    }

    @Test
    fun needsBaselineFalseForNoActivity() {
        assertFalse(
            needsNoActivityBaseline(
                trackerEnabled = true,
                profileSaved = true,
                activityLevel = ActivityLevel.NO_ACTIVITY,
                customActivityKcal = null
            )
        )
    }

    @Test
    fun needsBaselineForCustomWithPositiveKcal() {
        assertTrue(
            needsNoActivityBaseline(
                trackerEnabled = true,
                profileSaved = true,
                activityLevel = ActivityLevel.CUSTOM,
                customActivityKcal = 300.0
            )
        )
    }

    @Test
    fun needsBaselineFalseForCustomWithNullOrZero() {
        assertFalse(
            needsNoActivityBaseline(
                trackerEnabled = true,
                profileSaved = true,
                activityLevel = ActivityLevel.CUSTOM,
                customActivityKcal = null
            )
        )
        assertFalse(
            needsNoActivityBaseline(
                trackerEnabled = true,
                profileSaved = true,
                activityLevel = ActivityLevel.CUSTOM,
                customActivityKcal = 0.0
            )
        )
    }

    @Test
    fun needsBaselineFalseWhenTrackerDisabled() {
        assertFalse(
            needsNoActivityBaseline(
                trackerEnabled = false,
                profileSaved = true,
                activityLevel = ActivityLevel.MODERATELY_ACTIVE,
                customActivityKcal = 300.0
            )
        )
    }

    @Test
    fun needsBaselineFalseWhenProfileNotSaved() {
        assertFalse(
            needsNoActivityBaseline(
                trackerEnabled = true,
                profileSaved = false,
                activityLevel = ActivityLevel.MODERATELY_ACTIVE,
                customActivityKcal = 300.0
            )
        )
    }

    @Test
    fun profileForTrackerBaselineSetsNoActivityAndNull() {
        val original = ProfileData(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 180.0,
            weightKg = 80.0,
            bodyFatPercent = 15.0,
            bmrFormula = BmrFormula.MIFFLIN_ST_JEOR,
            activityLevel = ActivityLevel.CUSTOM,
            customActivityKcal = 400.0,
            goal = WeightGoal.LOSE,
            goalRateKgPerWeek = 0.5
        )
        val stripped = profileForTrackerBaseline(original)
        assertEquals(ActivityLevel.NO_ACTIVITY, stripped.activityLevel)
        assertNull(stripped.customActivityKcal)
        assertEquals(original.weightKg, stripped.weightKg)
        assertEquals(original.goal, stripped.goal)
    }
}
