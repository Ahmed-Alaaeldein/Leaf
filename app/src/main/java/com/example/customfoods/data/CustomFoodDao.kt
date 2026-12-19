package com.example.customfoods.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.example.foods.data.stemSearchToken
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomFoodDao {

    @Query("SELECT COUNT(*) FROM custom_foods")
    suspend fun getFoodCount(): Int

    @Query("SELECT COUNT(*) FROM custom_food_portions")
    suspend fun getPortionCount(): Int

    @Query("SELECT COUNT(*) FROM custom_food_nutrients")
    suspend fun getNutrientCount(): Int

    @Query("SELECT * FROM custom_foods ORDER BY updated_at DESC")
    fun getAllCustomFoods(): Flow<List<CustomFoodEntity>>

    @RawQuery(observedEntities = [CustomFoodEntity::class])
    fun searchCustomFoodsRaw(query: SupportSQLiteQuery): Flow<List<CustomFoodEntity>>

    fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> {
        val tokens = query.trim()
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .map { stemSearchToken(it) }
        if (tokens.isEmpty()) return getAllCustomFoods()

        val whereClause = tokens.joinToString(" AND ") {
            "(name LIKE ? ESCAPE '\\' OR category LIKE ? ESCAPE '\\')"
        }
        val args = Array<Any?>(tokens.size * 2) { index ->
            val escaped = tokens[index / 2]
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            "%$escaped%"
        }
        return searchCustomFoodsRaw(
            SimpleSQLiteQuery(
                "SELECT * FROM custom_foods WHERE $whereClause ORDER BY updated_at DESC",
                args
            )
        )
    }

    @Query("SELECT * FROM custom_foods WHERE id = :id LIMIT 1")
    fun getCustomFoodById(id: String): Flow<CustomFoodEntity?>

    @Query("SELECT * FROM custom_foods WHERE id = :id LIMIT 1")
    suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity?

    @Query("SELECT * FROM custom_foods WHERE id IN (:ids)")
    suspend fun getCustomFoodsByIds(ids: List<String>): List<CustomFoodEntity>

    @Query("SELECT id FROM custom_foods WHERE id IN (:ids) AND is_supplement = 1")
    suspend fun getSupplementFoodIds(ids: List<String>): List<String>

    @Query("SELECT * FROM custom_foods WHERE is_supplement = 0 ORDER BY updated_at DESC LIMIT :limit")
    suspend fun getNonSupplementCustomFoodsSync(limit: Int = 100): List<CustomFoodEntity>

    @Query("SELECT * FROM custom_food_portions WHERE food_id IN (:foodIds) ORDER BY food_id ASC, sort_order ASC")
    suspend fun getPortionsForFoodIds(foodIds: List<String>): List<CustomFoodPortionEntity>

    @Query("SELECT * FROM custom_food_portions WHERE food_id = :foodId ORDER BY sort_order ASC")
    fun getPortionsForFood(foodId: String): Flow<List<CustomFoodPortionEntity>>

    @Query("SELECT * FROM custom_food_portions WHERE food_id = :foodId ORDER BY sort_order ASC")
    suspend fun getPortionsForFoodDirect(foodId: String): List<CustomFoodPortionEntity>

    @Query("SELECT * FROM custom_food_nutrients WHERE food_id = :foodId")
    fun getNutrientsForFood(foodId: String): Flow<List<CustomFoodNutrientEntity>>

    @Query("SELECT * FROM custom_food_nutrients WHERE food_id = :foodId")
    suspend fun getNutrientsForFoodDirect(foodId: String): List<CustomFoodNutrientEntity>

    @Query("SELECT * FROM custom_food_nutrients WHERE food_id IN (:foodIds)")
    suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity>

    @Query("""
        SELECT * FROM custom_food_nutrients 
        WHERE food_id IN (:foodIds)
          AND nutrient_key IN (:nutrientKeys)
    """)
    suspend fun getNutrientsForFoodIdsByKeys(
        foodIds: List<String>,
        nutrientKeys: List<String>
    ): List<CustomFoodNutrientEntity>

    @Query("""
        SELECT * FROM custom_food_nutrients 
        WHERE food_id IN (:foodIds)
          AND nutrient_key IN ('energy_kcal', 'protein_g', 'carbs_g', 'fat_g')
    """)
    suspend fun getMacrosForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity>

    @Query("SELECT COUNT(*) FROM custom_food_safety_tags")
    suspend fun getSafetyTagCount(): Int

    @Query("SELECT tag_id FROM custom_food_safety_tags WHERE food_id = :foodId ORDER BY tag_id ASC")
    fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>>

    @Query("SELECT tag_id FROM custom_food_safety_tags WHERE food_id = :foodId ORDER BY tag_id ASC")
    suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String>

    @Query("SELECT * FROM custom_food_safety_tags WHERE food_id IN (:foodIds) ORDER BY food_id ASC, tag_id ASC")
    suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): List<CustomFoodSafetyTagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSafetyTags(tags: List<CustomFoodSafetyTagEntity>)

    @Query("DELETE FROM custom_food_safety_tags WHERE food_id = :foodId")
    suspend fun deleteSafetyTagsForFood(foodId: String)

    @Transaction
    suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: List<String>) {
        deleteSafetyTagsForFood(foodId)
        val normalized = tagIds.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .map { CustomFoodSafetyTagEntity(foodId = foodId, tagId = it) }
            .toList()
        if (normalized.isNotEmpty()) {
            insertSafetyTags(normalized)
        }
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomFood(food: CustomFoodEntity)

    @androidx.room.Update
    suspend fun updateCustomFood(food: CustomFoodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPortions(portions: List<CustomFoodPortionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNutrients(nutrients: List<CustomFoodNutrientEntity>)

    @Query("DELETE FROM custom_food_portions WHERE food_id = :foodId")
    suspend fun deletePortionsForFood(foodId: String)

    @Query("DELETE FROM custom_food_nutrients WHERE food_id = :foodId")
    suspend fun deleteNutrientsForFood(foodId: String)

    @Query("DELETE FROM custom_foods WHERE id = :foodId")
    suspend fun deleteCustomFood(foodId: String)

    @Query("SELECT * FROM custom_foods WHERE barcode = :normalizedBarcode LIMIT 1")
    suspend fun findByBarcode(normalizedBarcode: String): CustomFoodEntity?

    @Transaction
    suspend fun saveCustomFoodWithDetails(
        food: CustomFoodEntity,
        portions: List<CustomFoodPortionEntity>,
        nutrients: List<CustomFoodNutrientEntity>
    ) {
        if (getCustomFoodByIdDirect(food.id) == null) {
            insertCustomFood(food)
        } else {
            updateCustomFood(food)
        }
        deletePortionsForFood(food.id)
        if (portions.isNotEmpty()) {
            insertPortions(portions)
        }
        deleteNutrientsForFood(food.id)
        if (nutrients.isNotEmpty()) {
            insertNutrients(nutrients)
        }
    }

    @Transaction
    suspend fun saveCustomFoodWithBarcodeCheck(
        food: CustomFoodEntity,
        portions: List<CustomFoodPortionEntity>,
        nutrients: List<CustomFoodNutrientEntity>
    ): com.example.customfoods.domain.SaveCustomFoodResult {
        val barcode = food.barcode
        if (barcode != null) {
            val conflict = findByBarcode(barcode)
            if (conflict != null && conflict.id != food.id) {
                return com.example.customfoods.domain.SaveCustomFoodResult.DuplicateBarcode(
                    existingFoodId = conflict.id,
                    existingFoodName = conflict.name,
                    barcode = barcode
                )
            }
        }
        saveCustomFoodWithDetails(food, portions, nutrients)
        return com.example.customfoods.domain.SaveCustomFoodResult.Success(food.id)
    }
}
