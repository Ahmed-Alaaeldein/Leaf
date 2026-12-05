package com.example.widget

import com.example.diary.data.DiaryEntryEntity
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.reminders.domain.ReminderNavTarget
import com.example.reminders.domain.ReminderNavTargetHolder
import com.example.reminders.domain.ReminderNavTargetType
import com.example.settings.data.ProfileSettings
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.Sex
import com.example.widget.domain.InMemoryLastKnownTrackerEnergyStore
import com.example.widget.domain.StoredTrackerEnergy
import com.example.widget.domain.TodayWidgetBuilder
import com.example.widget.domain.TodayWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class TodayWidgetBuilderTest {

    private val todayEpochDay = LocalDate.of(2026, 6, 15).toEpochDay()
    private val profile = ProfileSettings(
        sex = Sex.MALE,
        ageYears = 30,
        heightCm = 175.0,
        weightKg = 75.0,
        activityLevel = ActivityLevel.SEDENTARY
    )

    private fun food(id: String, kcalPer100g: Double, p: Double, c: Double, f: Double): Pair<FoodEntity, FoodMacros> {
        return FoodEntity(id = id, description = "Food $id", category = "Test") to
            FoodMacros(energyKcal = kcalPer100g, proteinG = p, carbsG = c, fatG = f)
    }

    private fun entry(foodId: String, grams: Double, day: Long = todayEpochDay): DiaryEntryEntity {
        return DiaryEntryEntity(
            id = 1L,
            date = day,
            meal = "BREAKFAST",
            foodId = foodId,
            foodName = "Food $foodId",
            grams = grams,
            servingLabel = "g",
            servingAmount = grams
        )
    }

    @Test
    fun buildsConsumedTargetRemainingAndMacros() {
        val (oats, oatsMacros) = food("oats", 400.0, 15.0, 60.0, 8.0)
        val state = TodayWidgetBuilder.build(
            entries = listOf(entry("oats", 150.0)), // 600 kcal, 22.5 P, 90 C, 12 F
            existingFoodsMap = mapOf(oats.id to oats),
            macroMap = mapOf(oats.id to oatsMacros),
            customCalorieTarget = 2200.0,
            profileSaved = true,
            profileSettings = profile,
            trackerEnergyEnabled = false,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = null,
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertEquals(600, state.consumedKcal)
        assertEquals(2200, state.targetKcal)
        assertEquals(1600, state.remainingOrOverKcal)
        assertFalse(state.isOverBudget)
        assertEquals(23, state.proteinG)
        assertEquals(90, state.carbsG)
        assertEquals(12, state.fatG)
        assertEquals("1,600", state.formattedRemainingOrOver)
    }

    @Test
    fun returnsSetupPromptWhenProfileAndTargetMissing() {
        val state = TodayWidgetBuilder.build(
            entries = emptyList(),
            existingFoodsMap = emptyMap(),
            macroMap = emptyMap(),
            customCalorieTarget = null,
            profileSaved = false,
            profileSettings = profile,
            trackerEnergyEnabled = false,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = null,
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        )
        assertEquals(TodayWidgetState.SetupRequired, state)
    }

    @Test
    fun usesCustomTargetWhenProfileNotSaved() {
        val state = TodayWidgetBuilder.build(
            entries = emptyList(),
            existingFoodsMap = emptyMap(),
            macroMap = emptyMap(),
            customCalorieTarget = 1800.0,
            profileSaved = false,
            profileSettings = profile,
            trackerEnergyEnabled = false,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = null,
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertEquals(1800, state.targetKcal)
        assertEquals(1800, state.remainingOrOverKcal)
        assertFalse(state.isOverBudget)
    }

    @Test
    fun sameDayTrackerUsedInExtraRoomMode() {
        val (rice, riceMacros) = food("rice", 200.0, 4.0, 44.0, 0.5)
        val state = TodayWidgetBuilder.build(
            entries = listOf(entry("rice", 250.0)), // 500 kcal
            existingFoodsMap = mapOf(rice.id to rice),
            macroMap = mapOf(rice.id to riceMacros),
            customCalorieTarget = 2200.0,
            profileSaved = true,
            profileSettings = profile,
            trackerEnergyEnabled = true,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = StoredTrackerEnergy(todayEpochDay, 350.0),
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertEquals(2200, state.targetKcal)
        assertEquals(2050, state.remainingOrOverKcal) // 2200 + 350 - 500
    }

    @Test
    fun sameDayTrackerUsedInDynamicBudgetMode() {
        val (rice, riceMacros) = food("rice", 200.0, 4.0, 44.0, 0.5)
        val state = TodayWidgetBuilder.build(
            entries = listOf(entry("rice", 250.0)), // 500 kcal
            existingFoodsMap = mapOf(rice.id to rice),
            macroMap = mapOf(rice.id to riceMacros),
            customCalorieTarget = 2200.0,
            profileSaved = true,
            profileSettings = profile,
            trackerEnergyEnabled = true,
            trackerEnergyMode = TrackerEnergyMode.DYNAMIC_BUDGET,
            storedTrackerEnergy = StoredTrackerEnergy(todayEpochDay, 350.0),
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertEquals(2550, state.targetKcal) // 2200 + 350
        assertEquals(2050, state.remainingOrOverKcal) // 2550 - 500
    }

    @Test
    fun staleEpochDayIgnoredInBothEnergyModes() {
        val staleStored = StoredTrackerEnergy(epochDay = todayEpochDay - 1L, activeKcal = 600.0)
        for (mode in listOf(TrackerEnergyMode.EXTRA_ROOM, TrackerEnergyMode.DYNAMIC_BUDGET)) {
            val state = TodayWidgetBuilder.build(
                entries = emptyList(),
                existingFoodsMap = emptyMap(),
                macroMap = emptyMap(),
                customCalorieTarget = 2200.0,
                profileSaved = true,
                profileSettings = profile,
                trackerEnergyEnabled = true,
                trackerEnergyMode = mode,
                storedTrackerEnergy = staleStored,
                todayEpochDay = todayEpochDay,
                locale = Locale.US
            ) as TodayWidgetState.Ready

            assertEquals(2200, state.targetKcal)
            assertEquals(2200, state.remainingOrOverKcal)
        }
    }

    @Test
    fun absentTrackerUsesBaseTargetInBothModes() {
        for (mode in listOf(TrackerEnergyMode.EXTRA_ROOM, TrackerEnergyMode.DYNAMIC_BUDGET)) {
            val stateWhenOff = TodayWidgetBuilder.build(
                entries = emptyList(),
                existingFoodsMap = emptyMap(),
                macroMap = emptyMap(),
                customCalorieTarget = 2100.0,
                profileSaved = true,
                profileSettings = profile,
                trackerEnergyEnabled = false,
                trackerEnergyMode = mode,
                storedTrackerEnergy = null,
                todayEpochDay = todayEpochDay,
                locale = Locale.US
            ) as TodayWidgetState.Ready

            val stateWhenAbsent = TodayWidgetBuilder.build(
                entries = emptyList(),
                existingFoodsMap = emptyMap(),
                macroMap = emptyMap(),
                customCalorieTarget = 2100.0,
                profileSaved = true,
                profileSettings = profile,
                trackerEnergyEnabled = true,
                trackerEnergyMode = mode,
                storedTrackerEnergy = null,
                todayEpochDay = todayEpochDay,
                locale = Locale.US
            ) as TodayWidgetState.Ready

            assertEquals(stateWhenOff.targetKcal, stateWhenAbsent.targetKcal)
            assertEquals(stateWhenOff.remainingOrOverKcal, stateWhenAbsent.remainingOrOverKcal)
            assertEquals(2100, stateWhenAbsent.targetKcal)
            assertEquals(2100, stateWhenAbsent.remainingOrOverKcal)
        }
    }

    @Test
    fun treatsOrphanFoodsAsZeroCalorieTotals() {
        val (apple, appleMacros) = food("apple", 52.0, 0.3, 14.0, 0.2)
        val state = TodayWidgetBuilder.build(
            entries = listOf(
                entry("apple", 100.0), // 52 kcal
                entry("deleted_food", 500.0) // orphan: skipped
            ),
            existingFoodsMap = mapOf(apple.id to apple),
            macroMap = mapOf(apple.id to appleMacros, "deleted_food" to FoodMacros(500.0, 20.0, 30.0, 10.0)),
            customCalorieTarget = 2000.0,
            profileSaved = true,
            profileSettings = profile,
            trackerEnergyEnabled = false,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = null,
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertEquals(52, state.consumedKcal)
        assertEquals(1948, state.remainingOrOverKcal)
    }

    @Test
    fun marksOverBudgetAndFormatsLongNumbers() {
        val (oil, oilMacros) = food("oil", 1234.5, 10.0, 20.0, 90.0)
        val state = TodayWidgetBuilder.build(
            entries = listOf(entry("oil", 1000.0)), // 12,345 kcal
            existingFoodsMap = mapOf(oil.id to oil),
            macroMap = mapOf(oil.id to oilMacros),
            customCalorieTarget = 10000.0,
            profileSaved = true,
            profileSettings = profile,
            trackerEnergyEnabled = false,
            trackerEnergyMode = TrackerEnergyMode.EXTRA_ROOM,
            storedTrackerEnergy = null,
            todayEpochDay = todayEpochDay,
            locale = Locale.US
        ) as TodayWidgetState.Ready

        assertTrue(state.isOverBudget)
        assertEquals(12345, state.consumedKcal)
        assertEquals(10000, state.targetKcal)
        assertEquals(2345, state.remainingOrOverKcal)
        assertEquals("12,345", state.formattedConsumed)
        assertEquals("10,000", state.formattedTarget)
        assertEquals("2,345", state.formattedRemainingOrOver)
    }

    @Test
    fun nextMidnightTriggerTargetsLocalNextDay() {
        val zone = ZoneId.of("America/New_York")
        // Fall-back DST transition happens on Nov 1, 2026 in New York
        val beforeMidnight = LocalDate.of(2026, 10, 31)
            .atTime(23, 50)
            .atZone(zone)
            .toInstant()
        val triggerMillis = TodayWidgetBuilder.nextMidnightTriggerMillis(now = beforeMidnight, zone = zone)
        val expectedMillis = LocalDate.of(2026, 11, 1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli() + 1_000L

        assertEquals(expectedMillis, triggerMillis)
    }

    @Test
    fun inMemoryTrackerStoreFiltersByEpochDay() {
        val store = InMemoryLastKnownTrackerEnergyStore()
        store.save(todayEpochDay, 412.5)
        assertEquals(412.5, store.readForDay(todayEpochDay) ?: -1.0, 0.001)
        assertNull(store.readForDay(todayEpochDay + 1L))
        store.clear()
        assertNull(store.readForDay(todayEpochDay))
    }

    @Test
    fun navTargetHolderSupportsWidgetTargets() {
        val holder = ReminderNavTargetHolder()
        for (type in listOf(
            ReminderNavTargetType.DIARY,
            ReminderNavTargetType.FOODS,
            ReminderNavTargetType.PROFILE
        )) {
            holder.setTarget(ReminderNavTarget(type = type))
            assertEquals(type, holder.consume()?.type)
            assertNull(holder.consume())
        }
    }
}
