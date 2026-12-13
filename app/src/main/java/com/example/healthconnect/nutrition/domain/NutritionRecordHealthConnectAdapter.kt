package com.example.healthconnect.nutrition.domain

import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass

/**
 * Thin Health Connect adapter translating a pure [MappedNutritionRecord] into an Android
 * Health Connect [NutritionRecord] using epoch-millisecond `clientRecordVersion`.
 */
object NutritionRecordHealthConnectAdapter {

    fun toHealthConnectRecord(
        mapped: MappedNutritionRecord,
        clientRecordVersionMs: Long
    ): NutritionRecord {
        require(clientRecordVersionMs > 0L) {
            "clientRecordVersionMs must be a positive epoch millisecond timestamp"
        }

        fun mass(field: HcNutritionField): Mass? {
            val value = mapped.nutrients[field] ?: return null
            return when (field.unit) {
                HcNutrientUnit.GRAMS -> Mass.grams(value)
                HcNutrientUnit.MILLIGRAMS -> Mass.milligrams(value)
                HcNutrientUnit.MICROGRAMS -> Mass.micrograms(value)
                HcNutrientUnit.KILOCALORIES -> null
            }
        }

        val energy = mapped.nutrients[HcNutritionField.ENERGY]?.let { Energy.kilocalories(it) }

        return NutritionRecord(
            startTime = mapped.startTime,
            startZoneOffset = mapped.startZoneOffset,
            endTime = mapped.endTime,
            endZoneOffset = mapped.endZoneOffset,
            metadata = Metadata.manualEntry(
                clientRecordId = mapped.clientRecordId,
                clientRecordVersion = clientRecordVersionMs
            ),
            biotin = mass(HcNutritionField.BIOTIN),
            caffeine = mass(HcNutritionField.CAFFEINE),
            calcium = mass(HcNutritionField.CALCIUM),
            energy = energy,
            energyFromFat = null,
            chloride = null,
            cholesterol = mass(HcNutritionField.CHOLESTEROL),
            chromium = mass(HcNutritionField.CHROMIUM),
            copper = mass(HcNutritionField.COPPER),
            dietaryFiber = mass(HcNutritionField.DIETARY_FIBER),
            folate = mass(HcNutritionField.FOLATE),
            folicAcid = null,
            iodine = mass(HcNutritionField.IODINE),
            iron = mass(HcNutritionField.IRON),
            magnesium = mass(HcNutritionField.MAGNESIUM),
            manganese = mass(HcNutritionField.MANGANESE),
            molybdenum = mass(HcNutritionField.MOLYBDENUM),
            monounsaturatedFat = mass(HcNutritionField.MONOUNSATURATED_FAT),
            niacin = mass(HcNutritionField.NIACIN),
            pantothenicAcid = mass(HcNutritionField.PANTOTHENIC_ACID),
            phosphorus = mass(HcNutritionField.PHOSPHORUS),
            polyunsaturatedFat = mass(HcNutritionField.POLYUNSATURATED_FAT),
            potassium = mass(HcNutritionField.POTASSIUM),
            protein = mass(HcNutritionField.PROTEIN),
            riboflavin = mass(HcNutritionField.RIBOFLAVIN),
            saturatedFat = mass(HcNutritionField.SATURATED_FAT),
            selenium = mass(HcNutritionField.SELENIUM),
            sodium = mass(HcNutritionField.SODIUM),
            sugar = mass(HcNutritionField.SUGAR),
            thiamin = mass(HcNutritionField.THIAMIN),
            totalCarbohydrate = mass(HcNutritionField.TOTAL_CARBOHYDRATE),
            totalFat = mass(HcNutritionField.TOTAL_FAT),
            transFat = mass(HcNutritionField.TRANS_FAT),
            unsaturatedFat = null,
            vitaminA = mass(HcNutritionField.VITAMIN_A),
            vitaminB12 = mass(HcNutritionField.VITAMIN_B12),
            vitaminB6 = mass(HcNutritionField.VITAMIN_B6),
            vitaminC = mass(HcNutritionField.VITAMIN_C),
            vitaminD = mass(HcNutritionField.VITAMIN_D),
            vitaminE = mass(HcNutritionField.VITAMIN_E),
            vitaminK = mass(HcNutritionField.VITAMIN_K),
            zinc = mass(HcNutritionField.ZINC),
            name = mapped.foodName,
            mealType = toHcMealType(mapped.mealSlot)
        )
    }

    fun toHcMealType(slot: NutritionMealSlot): Int = when (slot) {
        NutritionMealSlot.BREAKFAST -> MealType.MEAL_TYPE_BREAKFAST
        NutritionMealSlot.LUNCH -> MealType.MEAL_TYPE_LUNCH
        NutritionMealSlot.DINNER -> MealType.MEAL_TYPE_DINNER
        NutritionMealSlot.SNACK -> MealType.MEAL_TYPE_SNACK
    }
}
