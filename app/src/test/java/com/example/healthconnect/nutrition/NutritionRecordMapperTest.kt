package com.example.healthconnect.nutrition

import androidx.health.connect.client.records.MealType as HcMealType
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.foods.data.FoodNutrientAmount
import com.example.healthconnect.nutrition.domain.HcNutritionField
import com.example.healthconnect.nutrition.domain.NutritionMealSlot
import com.example.healthconnect.nutrition.domain.NutritionRecordHealthConnectAdapter
import com.example.healthconnect.nutrition.domain.NutritionRecordMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NutritionRecordMapperTest {

    private val nyZone = ZoneId.of("America/New_York")

    @Test
    fun `scales nutrients per grams over 100 and converts all units to Health Connect NutritionRecord`() {
        val date = LocalDate.of(2026, 12, 10)
        val loggedAt = ZonedDateTime.of(date, LocalTime.of(13, 15, 30), nyZone).toInstant().toEpochMilli()
        val entry = DiaryEntryEntity(
            id = 42L,
            date = date.toEpochDay(),
            meal = MealType.LUNCH.name,
            foodId = "usda_123",
            foodName = "Grilled Chicken Bowl",
            grams = 250.0,
            servingLabel = "bowl",
            servingAmount = 1.0,
            loggedAt = loggedAt
        )

        val per100g = mapOf(
            "energy_kcal" to 160.0,
            "protein_g" to 24.0,
            "carbs_g" to 10.0,
            "fiber_g" to 2.0,
            "sugars_g" to 1.2,
            "fat_g" to 4.0,
            "saturated_fat_g" to 1.0,
            "monounsaturated_fat_g" to 1.6,
            "polyunsaturated_fat_g" to 0.8,
            "trans_fat_g" to 0.04,
            "cholesterol_mg" to 60.0,
            "sodium_mg" to 200.0,
            "potassium_mg" to 320.0,
            "calcium_mg" to 20.0,
            "iron_mg" to 1.2,
            "magnesium_mg" to 30.0,
            "phosphorus_mg" to 180.0,
            "zinc_mg" to 1.5,
            "copper_mg" to 0.08,
            "manganese_mg" to 0.12,
            "caffeine_mg" to 4.0,
            "vitamin_b1_mg" to 0.1,
            "vitamin_b2_mg" to 0.2,
            "vitamin_b3_mg" to 8.0,
            "vitamin_b5_mg" to 1.0,
            "vitamin_b6_mg" to 0.4,
            "vitamin_c_mg" to 12.0,
            "vitamin_e_mg" to 0.6,
            "vitamin_a_ug" to 40.0,
            "vitamin_b12_ug" to 0.4,
            "biotin_ug" to 5.0,
            "folate_ug" to 24.0,
            "vitamin_d_ug" to 0.8,
            "vitamin_k_ug" to 10.0,
            "selenium_ug" to 20.0,
            "chromium_ug" to 2.0,
            "iodine_ug" to 10.0,
            "molybdenum_ug" to 4.0
        )

        val mapped = NutritionRecordMapper.map(entry, per100g, MealType.LUNCH, nyZone)
        val writeMs = 1_765_400_000_000L
        val record = NutritionRecordHealthConnectAdapter.toHealthConnectRecord(mapped, writeMs)

        assertEquals("fit_diary_42", record.metadata.clientRecordId)
        assertEquals(writeMs, record.metadata.clientRecordVersion)
        assertEquals("Grilled Chicken Bowl", record.name)
        assertEquals(HcMealType.MEAL_TYPE_LUNCH, record.mealType)
        assertEquals(Instant.ofEpochMilli(loggedAt), record.startTime)
        assertEquals(Instant.ofEpochMilli(loggedAt).plusSeconds(1), record.endTime)

        // Scaled by 2.5x
        assertEquals(400.0, record.energy!!.inKilocalories, 1e-6)
        assertEquals(60.0, record.protein!!.inGrams, 1e-6)
        assertEquals(25.0, record.totalCarbohydrate!!.inGrams, 1e-6)
        assertEquals(5.0, record.dietaryFiber!!.inGrams, 1e-6)
        assertEquals(3.0, record.sugar!!.inGrams, 1e-6)
        assertEquals(10.0, record.totalFat!!.inGrams, 1e-6)
        assertEquals(2.5, record.saturatedFat!!.inGrams, 1e-6)
        assertEquals(4.0, record.monounsaturatedFat!!.inGrams, 1e-6)
        assertEquals(2.0, record.polyunsaturatedFat!!.inGrams, 1e-6)
        assertEquals(0.1, record.transFat!!.inGrams, 1e-6)

        assertEquals(150.0, record.cholesterol!!.inMilligrams, 1e-6)
        assertEquals(500.0, record.sodium!!.inMilligrams, 1e-6)
        assertEquals(800.0, record.potassium!!.inMilligrams, 1e-6)
        assertEquals(50.0, record.calcium!!.inMilligrams, 1e-6)
        assertEquals(3.0, record.iron!!.inMilligrams, 1e-6)
        assertEquals(75.0, record.magnesium!!.inMilligrams, 1e-6)
        assertEquals(450.0, record.phosphorus!!.inMilligrams, 1e-6)
        assertEquals(3.75, record.zinc!!.inMilligrams, 1e-6)
        assertEquals(0.2, record.copper!!.inMilligrams, 1e-6)
        assertEquals(0.3, record.manganese!!.inMilligrams, 1e-6)
        assertEquals(10.0, record.caffeine!!.inMilligrams, 1e-6)
        assertEquals(0.25, record.thiamin!!.inMilligrams, 1e-6)
        assertEquals(0.5, record.riboflavin!!.inMilligrams, 1e-6)
        assertEquals(20.0, record.niacin!!.inMilligrams, 1e-6)
        assertEquals(2.5, record.pantothenicAcid!!.inMilligrams, 1e-6)
        assertEquals(1.0, record.vitaminB6!!.inMilligrams, 1e-6)
        assertEquals(30.0, record.vitaminC!!.inMilligrams, 1e-6)
        assertEquals(1.5, record.vitaminE!!.inMilligrams, 1e-6)

        assertEquals(100.0, record.vitaminA!!.inMicrograms, 1e-6)
        assertEquals(1.0, record.vitaminB12!!.inMicrograms, 1e-6)
        assertEquals(12.5, record.biotin!!.inMicrograms, 1e-6)
        assertEquals(60.0, record.folate!!.inMicrograms, 1e-6)
        assertEquals(2.0, record.vitaminD!!.inMicrograms, 1e-6)
        assertEquals(25.0, record.vitaminK!!.inMicrograms, 1e-6)
        assertEquals(50.0, record.selenium!!.inMicrograms, 1e-6)
        assertEquals(5.0, record.chromium!!.inMicrograms, 1e-6)
        assertEquals(25.0, record.iodine!!.inMicrograms, 1e-6)
        assertEquals(10.0, record.molybdenum!!.inMicrograms, 1e-6)

        // Derived and uncatalogued fields are never populated
        assertNull(record.energyFromFat)
        assertNull(record.unsaturatedFat)
        assertNull(record.chloride)
        assertNull(record.folicAcid)
    }

    @Test
    fun `missing nutrients stay absent and never write zeros while explicit zero is preserved`() {
        val date = LocalDate.of(2026, 12, 10)
        val loggedAt = ZonedDateTime.of(date, LocalTime.of(9, 0), nyZone).toInstant().toEpochMilli()
        val supplementEntry = DiaryEntryEntity(
            id = 7L,
            date = date.toEpochDay(),
            meal = MealType.BREAKFAST.name,
            foodId = "custom_supp_7",
            foodName = "Vitamin D3 + Zinc",
            grams = 100.0,
            servingLabel = "capsule",
            servingAmount = 1.0,
            loggedAt = loggedAt
        )

        // Only entered nutrients + explicit zero sugar; protein/carbs/fat omitted
        val entered = mapOf(
            "vitamin_d_ug" to 50.0,
            "zinc_mg" to 15.0,
            "sugars_g" to 0.0
        )

        val mapped = NutritionRecordMapper.map(supplementEntry, entered, MealType.BREAKFAST, nyZone)
        val record = NutritionRecordHealthConnectAdapter.toHealthConnectRecord(mapped, 1_765_400_000_000L)

        assertEquals(setOf(HcNutritionField.VITAMIN_D, HcNutritionField.ZINC, HcNutritionField.SUGAR), mapped.nutrients.keys)
        assertEquals(50.0, record.vitaminD!!.inMicrograms, 1e-6)
        assertEquals(15.0, record.zinc!!.inMilligrams, 1e-6)
        assertEquals(0.0, record.sugar!!.inGrams, 1e-6)

        assertNull(record.energy)
        assertNull(record.protein)
        assertNull(record.totalCarbohydrate)
        assertNull(record.totalFat)
        assertNull(record.sodium)
        assertNull(record.energyFromFat)
        assertNull(record.unsaturatedFat)
    }

    @Test
    fun `maps all four diary meal types to Health Connect meal types`() {
        val date = LocalDate.of(2026, 12, 10)
        val baseTime = ZonedDateTime.of(date, LocalTime.of(10, 0), nyZone).toInstant().toEpochMilli()
        val expected = listOf(
            MealType.BREAKFAST to (NutritionMealSlot.BREAKFAST to HcMealType.MEAL_TYPE_BREAKFAST),
            MealType.LUNCH to (NutritionMealSlot.LUNCH to HcMealType.MEAL_TYPE_LUNCH),
            MealType.DINNER to (NutritionMealSlot.DINNER to HcMealType.MEAL_TYPE_DINNER),
            MealType.SNACKS to (NutritionMealSlot.SNACK to HcMealType.MEAL_TYPE_SNACK)
        )

        for ((meal, pair) in expected) {
            val (expectedSlot, expectedHcMeal) = pair
            val entry = DiaryEntryEntity(
                id = 1L,
                date = date.toEpochDay(),
                meal = meal.name,
                foodId = "f1",
                foodName = "Apple",
                grams = 100.0,
                servingLabel = "medium",
                servingAmount = 1.0,
                loggedAt = baseTime
            )
            val mapped = NutritionRecordMapper.map(entry, emptyMap(), meal, nyZone)
            val record = NutritionRecordHealthConnectAdapter.toHealthConnectRecord(mapped, 1_765_400_000_000L)
            assertEquals(expectedSlot, mapped.mealSlot)
            assertEquals(expectedHcMeal, record.mealType)
        }
    }

    @Test
    fun `backdated entries use synthetic local meal times and preserve zone offsets`() {
        val targetDate = LocalDate.of(2026, 7, 15) // EDT (-04:00)
        val loggedTodayMs = ZonedDateTime.of(LocalDate.of(2026, 12, 10), LocalTime.of(16, 0), nyZone)
            .toInstant().toEpochMilli()

        val expectedTimes = mapOf(
            MealType.BREAKFAST to LocalTime.of(8, 0),
            MealType.LUNCH to LocalTime.of(12, 30),
            MealType.SNACKS to LocalTime.of(15, 30),
            MealType.DINNER to LocalTime.of(19, 0)
        )

        for ((meal, localTime) in expectedTimes) {
            val entry = DiaryEntryEntity(
                id = 10L,
                date = targetDate.toEpochDay(),
                meal = meal.name,
                foodId = "f1",
                foodName = "Oatmeal",
                grams = 100.0,
                servingLabel = "g",
                servingAmount = 100.0,
                loggedAt = loggedTodayMs
            )
            val mapped = NutritionRecordMapper.map(entry, mapOf("energy_kcal" to 150.0), meal, nyZone)
            val expectedZonedStart = ZonedDateTime.of(targetDate, localTime, nyZone)
            assertEquals(expectedZonedStart.toInstant(), mapped.startTime)
            assertEquals(expectedZonedStart.toInstant().plusSeconds(1), mapped.endTime)
            assertEquals(expectedZonedStart.offset, mapped.startZoneOffset)
            assertEquals(expectedZonedStart.offset, mapped.endZoneOffset)
        }
    }

    @Test
    fun `content hash changes on mapped content changes and ignores unmapped nutrients`() {
        val date = LocalDate.of(2026, 12, 10)
        val loggedAt = ZonedDateTime.of(date, LocalTime.of(12, 0), nyZone).toInstant().toEpochMilli()
        val entry = DiaryEntryEntity(
            id = 5L,
            date = date.toEpochDay(),
            meal = MealType.LUNCH.name,
            foodId = "recipe_1",
            foodName = "Lentil Soup",
            grams = 300.0,
            servingLabel = "bowl",
            servingAmount = 1.0,
            loggedAt = loggedAt
        )

        val baseNutrients = mapOf("energy_kcal" to 90.0, "protein_g" to 6.0)
        val withUnmapped = baseNutrients + mapOf("water_g" to 80.0, "leucine_g" to 0.5)

        val m1 = NutritionRecordMapper.map(entry, baseNutrients, MealType.LUNCH, nyZone)
        val m2 = NutritionRecordMapper.map(entry, withUnmapped, MealType.LUNCH, nyZone)
        assertEquals(m1.contentHash, m2.contentHash)

        val editedGrams = NutritionRecordMapper.map(entry.copy(grams = 350.0), baseNutrients, MealType.LUNCH, nyZone)
        val editedName = NutritionRecordMapper.map(entry.copy(foodName = "Red Lentil Soup"), baseNutrients, MealType.LUNCH, nyZone)
        val editedMeal = NutritionRecordMapper.map(entry.copy(meal = MealType.DINNER.name), baseNutrients, MealType.DINNER, nyZone)

        assertNotEquals(m1.contentHash, editedGrams.contentHash)
        assertNotEquals(m1.contentHash, editedName.contentHash)
        assertNotEquals(m1.contentHash, editedMeal.contentHash)

        // Grouping helper filters invalid values and groups by foodId
        val grouped = NutritionRecordMapper.groupNutrientsByFoodId(
            listOf(
                FoodNutrientAmount("f1", "energy_kcal", 120.0),
                FoodNutrientAmount("f1", "protein_g", -5.0),
                FoodNutrientAmount("f1", "carbs_g", Double.NaN)
            )
        )
        assertEquals(mapOf("energy_kcal" to 120.0), grouped["f1"])
        assertFalse(grouped["f1"]!!.containsKey("protein_g"))
        assertTrue(grouped["f1"]!!.containsKey("energy_kcal"))
    }
}
