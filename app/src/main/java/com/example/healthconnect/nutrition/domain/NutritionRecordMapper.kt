package com.example.healthconnect.nutrition.domain

import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.foods.data.FoodNutrientAmount
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TreeMap

object NutritionSyncConstants {
    const val SYNC_WINDOW_DAYS = 30L
    const val CLIENT_RECORD_ID_PREFIX = "fit_diary_"

    fun clientRecordIdFor(entryId: Long): String = "$CLIENT_RECORD_ID_PREFIX$entryId"

    fun scopeCutoffEpochDay(todayEpochDay: Long): Long = todayEpochDay - SYNC_WINDOW_DAYS
}

enum class NutritionMealSlot(
    val syntheticLocalTime: LocalTime
) {
    BREAKFAST(LocalTime.of(8, 0)),
    LUNCH(LocalTime.of(12, 30)),
    DINNER(LocalTime.of(19, 0)),
    SNACK(LocalTime.of(15, 30));

    companion object {
        fun fromDiaryMeal(meal: MealType): NutritionMealSlot = when (meal) {
            MealType.BREAKFAST -> BREAKFAST
            MealType.LUNCH -> LUNCH
            MealType.DINNER -> DINNER
            MealType.SNACKS -> SNACK
        }
    }
}

data class MappedNutritionRecord(
    val entryId: Long,
    val epochDay: Long,
    val clientRecordId: String,
    val foodName: String,
    val mealSlot: NutritionMealSlot,
    val startTime: Instant,
    val endTime: Instant,
    val startZoneOffset: ZoneOffset,
    val endZoneOffset: ZoneOffset,
    val nutrients: Map<HcNutritionField, Double>,
    val contentHash: String
)

/**
 * Pure Kotlin mapper turning a [DiaryEntryEntity] + per-100g nutrient amounts into a deterministic
 * Health Connect payload and SHA-256 content hash.
 *
 * Missing nutrients are omitted (never zero-filled). Derived fields (`energyFromFat`,
 * `unsaturatedFat`) are never populated.
 */
object NutritionRecordMapper {

    fun map(
        entry: DiaryEntryEntity,
        nutrientsPer100g: Map<String, Double>,
        meal: MealType = MealType.fromName(entry.meal),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MappedNutritionRecord {
        val mealSlot = NutritionMealSlot.fromDiaryMeal(meal)
        val (startTime, startZoneOffset, endTime, endZoneOffset) = resolveTimeInterval(
            entry = entry,
            mealSlot = mealSlot,
            zoneId = zoneId
        )

        val scaledNutrients = TreeMap<HcNutritionField, Double>()
        if (entry.grams.isFinite() && entry.grams >= 0.0) {
            for ((catalogKey, amountPer100g) in nutrientsPer100g) {
                val field = NutritionNutrientCatalogMapping.fieldForCatalogKey(catalogKey) ?: continue
                if (!amountPer100g.isFinite() || amountPer100g < 0.0) continue
                val rawScaled = amountPer100g * entry.grams / 100.0
                if (!rawScaled.isFinite() || rawScaled < 0.0) continue
                val normalized = (if (rawScaled == 0.0) 0.0 else rawScaled)
                    .coerceAtMost(field.maxInUnit)
                scaledNutrients[field] = normalized
            }
        }

        val canonicalNutrients = scaledNutrients.toMap()
        val contentHash = computeContentHash(
            foodName = entry.foodName,
            mealSlot = mealSlot,
            startTime = startTime,
            endTime = endTime,
            startZoneOffset = startZoneOffset,
            endZoneOffset = endZoneOffset,
            nutrients = canonicalNutrients
        )

        return MappedNutritionRecord(
            entryId = entry.id,
            epochDay = entry.date,
            clientRecordId = NutritionSyncConstants.clientRecordIdFor(entry.id),
            foodName = entry.foodName,
            mealSlot = mealSlot,
            startTime = startTime,
            endTime = endTime,
            startZoneOffset = startZoneOffset,
            endZoneOffset = endZoneOffset,
            nutrients = canonicalNutrients,
            contentHash = contentHash
        )
    }

    fun groupNutrientsByFoodId(amounts: List<FoodNutrientAmount>): Map<String, Map<String, Double>> {
        if (amounts.isEmpty()) return emptyMap()
        val grouped = LinkedHashMap<String, LinkedHashMap<String, Double>>()
        for (item in amounts) {
            if (!item.amountPer100g.isFinite() || item.amountPer100g < 0.0) continue
            grouped.getOrPut(item.foodId) { LinkedHashMap() }[item.nutrientKey] = item.amountPer100g
        }
        return grouped
    }

    /**
     * Uses `entry.loggedAt` when the entry was logged on `entry.date` in [zoneId].
     *
     * Backdated (or forward-dated / synthetic `loggedAt <= 0`) entries appear at deterministic
     * synthetic local meal times on `entry.date` (`08:00`, `12:30`, `15:30`, `19:00`) because
     * `diary_entries.logged_at` records insertion wall-clock time rather than meal clock time.
     * Checking against `entry.date` instead of `today` ensures yesterday's genuinely logged
     * entries keep their real timestamps after midnight rollover without hash churn.
     */
    internal fun resolveTimeInterval(
        entry: DiaryEntryEntity,
        mealSlot: NutritionMealSlot,
        zoneId: ZoneId
    ): TimeInterval {
        val loggedInstant = if (entry.loggedAt > 0L) Instant.ofEpochMilli(entry.loggedAt) else null
        val loggedSameEpochDay = loggedInstant != null &&
            loggedInstant.atZone(zoneId).toLocalDate().toEpochDay() == entry.date

        val startTime = if (loggedSameEpochDay) {
            loggedInstant!!
        } else {
            val localDate = LocalDate.ofEpochDay(entry.date)
            localDate.atTime(mealSlot.syntheticLocalTime).atZone(zoneId).toInstant()
        }
        val endTime = startTime.plusSeconds(1L)
        val rules = zoneId.rules
        return TimeInterval(
            startTime = startTime,
            startZoneOffset = rules.getOffset(startTime),
            endTime = endTime,
            endZoneOffset = rules.getOffset(endTime)
        )
    }

    internal fun computeContentHash(
        foodName: String,
        mealSlot: NutritionMealSlot,
        startTime: Instant,
        endTime: Instant,
        startZoneOffset: ZoneOffset,
        endZoneOffset: ZoneOffset,
        nutrients: Map<HcNutritionField, Double>
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")

        fun updateLengthPrefixedString(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
            digest.update(bytes)
        }

        fun updateLong(value: Long) {
            digest.update(ByteBuffer.allocate(8).putLong(value).array())
        }

        updateLengthPrefixedString(foodName)
        updateLengthPrefixedString(mealSlot.name)
        updateLong(startTime.toEpochMilli())
        updateLong(endTime.toEpochMilli())
        updateLengthPrefixedString(startZoneOffset.id)
        updateLengthPrefixedString(endZoneOffset.id)

        val sorted = nutrients.entries.sortedBy { it.key.name }
        digest.update(ByteBuffer.allocate(4).putInt(sorted.size).array())
        for ((field, value) in sorted) {
            updateLengthPrefixedString(field.name)
            val normalized = if (value == 0.0) 0.0 else value
            updateLong(java.lang.Double.doubleToLongBits(normalized))
        }

        val hashBytes = digest.digest()
        val hex = StringBuilder(hashBytes.size * 2)
        for (b in hashBytes) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    internal data class TimeInterval(
        val startTime: Instant,
        val startZoneOffset: ZoneOffset,
        val endTime: Instant,
        val endZoneOffset: ZoneOffset
    )

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
}
