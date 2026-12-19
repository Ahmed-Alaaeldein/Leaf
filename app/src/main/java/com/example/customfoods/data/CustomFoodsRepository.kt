package com.example.customfoods.data

import android.database.sqlite.SQLiteConstraintException
import com.example.customfoods.domain.BarcodeNormalizer
import com.example.customfoods.domain.CUSTOM_FOOD_ID_PREFIX
import com.example.customfoods.domain.CustomFoodDraft
import com.example.customfoods.domain.CustomPortionInput
import com.example.customfoods.domain.DEFAULT_CATEGORY_CUSTOM
import com.example.customfoods.domain.DEFAULT_CATEGORY_SUPPLEMENT
import com.example.customfoods.domain.PORTION_LABEL_ONE_SERVING
import com.example.customfoods.domain.SaveCustomFoodResult
import com.example.customfoods.domain.ServingBasis
import com.example.customfoods.domain.per100g
import com.example.foods.data.FoodMacros
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.util.UUID

class DuplicateBarcodeException(
    val existingFoodId: String,
    val existingFoodName: String,
    val barcode: String
) : IllegalStateException("Duplicate barcode $barcode already used by $existingFoodName ($existingFoodId)")

interface CustomFoodsRepository {
    fun getAllCustomFoods(): Flow<List<CustomFoodEntity>>
    fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>>
    fun getCustomFoodById(id: String): Flow<CustomFoodEntity?>
    suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity?
    suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity>
    fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>>
    suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity>
    fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>>
    suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity>
    suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity>
    suspend fun getNutrientsForFoodIdsByKeys(
        foodIds: List<String>,
        nutrientKeys: Set<String>
    ): List<CustomFoodNutrientEntity> {
        if (foodIds.isEmpty() || nutrientKeys.isEmpty()) return emptyList()
        return getNutrientsForFoodIds(foodIds).filter { it.nutrientKey in nutrientKeys }
    }
    fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>> = kotlinx.coroutines.flow.flowOf(emptyList())
    suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String> = emptyList()
    suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> = emptyMap()
    suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: Collection<String>) {}
    suspend fun deleteSafetyTagsForFood(foodId: String) {}
    suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros>
    suspend fun getSupplementFoodIds(ids: List<String>): Set<String>
    suspend fun getNonSupplementCustomFoodsSync(limit: Int = 100): List<CustomFoodEntity> = emptyList()
    suspend fun getPortionsForFoodIds(foodIds: List<String>): List<CustomFoodPortionEntity> = emptyList()
    suspend fun findByBarcode(barcode: String): CustomFoodEntity? = null
    suspend fun saveCustomFoodWithResult(draft: CustomFoodDraft, existingId: String? = null): SaveCustomFoodResult =
        SaveCustomFoodResult.Success(saveCustomFood(draft, existingId))
    suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String? = null): String
    suspend fun deleteCustomFood(id: String)
}

class DefaultCustomFoodsRepository(
    private val customFoodDao: CustomFoodDao,
    private val clock: Clock = Clock.systemUTC(),
    private val onFoodDeleted: suspend (String) -> Unit = {}
) : CustomFoodsRepository {

    override fun getAllCustomFoods(): Flow<List<CustomFoodEntity>> {
        return customFoodDao.getAllCustomFoods()
    }

    override fun searchCustomFoods(query: String): Flow<List<CustomFoodEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            customFoodDao.getAllCustomFoods()
        } else {
            customFoodDao.searchCustomFoods(trimmed)
        }
    }

    override fun getCustomFoodById(id: String): Flow<CustomFoodEntity?> {
        return customFoodDao.getCustomFoodById(id)
    }

    override suspend fun getCustomFoodByIdDirect(id: String): CustomFoodEntity? {
        return customFoodDao.getCustomFoodByIdDirect(id)
    }

    override suspend fun getCustomFoodsByIds(ids: List<String>): Map<String, CustomFoodEntity> {
        if (ids.isEmpty()) return emptyMap()
        return customFoodDao.getCustomFoodsByIds(ids.distinct()).associateBy { it.id }
    }

    override fun getPortions(foodId: String): Flow<List<CustomFoodPortionEntity>> {
        return customFoodDao.getPortionsForFood(foodId)
    }

    override suspend fun getPortionsDirect(foodId: String): List<CustomFoodPortionEntity> {
        return customFoodDao.getPortionsForFoodDirect(foodId)
    }

    override fun getNutrients(foodId: String): Flow<List<CustomFoodNutrientEntity>> {
        return customFoodDao.getNutrientsForFood(foodId)
    }

    override suspend fun getNutrientsDirect(foodId: String): List<CustomFoodNutrientEntity> {
        return customFoodDao.getNutrientsForFoodDirect(foodId)
    }

    override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<CustomFoodNutrientEntity> {
        val distinct = foodIds.distinct()
        if (distinct.isEmpty()) return emptyList()
        return distinct.chunked(900).flatMap { chunk ->
            customFoodDao.getNutrientsForFoodIds(chunk)
        }
    }

    override suspend fun getNutrientsForFoodIdsByKeys(
        foodIds: List<String>,
        nutrientKeys: Set<String>
    ): List<CustomFoodNutrientEntity> {
        val distinctIds = foodIds.distinct()
        val distinctKeys = nutrientKeys.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        if (distinctIds.isEmpty() || distinctKeys.isEmpty()) return emptyList()
        return distinctKeys.chunked(450).flatMap { keyChunk ->
            val maxIds = (900 - keyChunk.size).coerceAtLeast(1)
            distinctIds.chunked(maxIds).flatMap { idChunk ->
                customFoodDao.getNutrientsForFoodIdsByKeys(idChunk, keyChunk)
            }
        }
    }

    override fun observeSafetyTagIdsForFood(foodId: String): Flow<List<String>> {
        return customFoodDao.observeSafetyTagIdsForFood(foodId)
    }

    override suspend fun getSafetyTagIdsForFoodDirect(foodId: String): List<String> {
        return customFoodDao.getSafetyTagIdsForFoodDirect(foodId)
    }

    override suspend fun getSafetyTagsForFoodIds(foodIds: List<String>): Map<String, Set<String>> {
        val distinct = foodIds.distinct()
        if (distinct.isEmpty()) return emptyMap()
        val rows = distinct.chunked(900).flatMap { chunk ->
            customFoodDao.getSafetyTagsForFoodIds(chunk)
        }
        if (rows.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, LinkedHashSet<String>>()
        for (row in rows) {
            result.getOrPut(row.foodId) { linkedSetOf() }.add(row.tagId)
        }
        return result
    }

    override suspend fun replaceSafetyTagsForFood(foodId: String, tagIds: Collection<String>) {
        customFoodDao.replaceSafetyTagsForFood(foodId, tagIds.toList())
    }

    override suspend fun deleteSafetyTagsForFood(foodId: String) {
        customFoodDao.deleteSafetyTagsForFood(foodId)
    }

    override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> {
        if (foodIds.isEmpty()) return emptyMap()
        val entities = customFoodDao.getMacrosForFoodIds(foodIds.distinct())
        val resultMap = mutableMapOf<String, MutableMap<String, Double>>()

        entities.forEach { entity ->
            val macroMap = resultMap.getOrPut(entity.foodId) { mutableMapOf() }
            macroMap[entity.nutrientKey] = entity.amountPer100g
        }

        return resultMap.mapValues { (_, values) ->
            FoodMacros(
                energyKcal = values["energy_kcal"] ?: 0.0,
                proteinG = values["protein_g"] ?: 0.0,
                carbsG = values["carbs_g"] ?: 0.0,
                fatG = values["fat_g"] ?: 0.0
            )
        }
    }

    override suspend fun getSupplementFoodIds(ids: List<String>): Set<String> {
        if (ids.isEmpty()) return emptySet()
        val distinct = ids.distinct()
        val result = mutableSetOf<String>()
        distinct.chunked(900).forEach { chunk ->
            result.addAll(customFoodDao.getSupplementFoodIds(chunk))
        }
        return result
    }

    override suspend fun getNonSupplementCustomFoodsSync(limit: Int): List<CustomFoodEntity> {
        if (limit <= 0) return emptyList()
        return customFoodDao.getNonSupplementCustomFoodsSync(limit)
    }

    override suspend fun getPortionsForFoodIds(foodIds: List<String>): List<CustomFoodPortionEntity> {
        val distinct = foodIds.distinct()
        if (distinct.isEmpty()) return emptyList()
        return distinct.chunked(900).flatMap { customFoodDao.getPortionsForFoodIds(it) }
    }

    override suspend fun findByBarcode(barcode: String): CustomFoodEntity? {
        val normalized = BarcodeNormalizer.normalize(barcode) ?: return null
        return customFoodDao.findByBarcode(normalized)
    }

    override suspend fun saveCustomFoodWithResult(
        draft: CustomFoodDraft,
        existingId: String?
    ): SaveCustomFoodResult {
        val foodId = existingId ?: (CUSTOM_FOOD_ID_PREFIX + UUID.randomUUID().toString())
        val now = clock.millis()

        val existing = if (existingId != null) customFoodDao.getCustomFoodByIdDirect(existingId) else null
        val createdAt = existing?.createdAt ?: now

        val normalizedBarcode = BarcodeNormalizer.normalize(draft.barcode)
        val defaultCategory = if (draft.isSupplement) DEFAULT_CATEGORY_SUPPLEMENT else DEFAULT_CATEGORY_CUSTOM
        val foodEntity = CustomFoodEntity(
            id = foodId,
            name = draft.name.trim(),
            category = draft.category.trim().ifEmpty { defaultCategory },
            note = draft.note?.trim()?.ifEmpty { null },
            barcode = normalizedBarcode,
            isSupplement = draft.isSupplement,
            supplementForm = if (draft.isSupplement) draft.supplementForm?.trim()?.ifEmpty { null } else null,
            createdAt = createdAt,
            updatedAt = now
        )

        // Convert portions with auto-portion "1 serving" for supplements only in PER_SERVING basis
        val effectivePortions = if (draft.isSupplement && draft.servingBasis == ServingBasis.PER_SERVING && draft.servingGrams > 0.0) {
            val servingLabel = PORTION_LABEL_ONE_SERVING
            val existingIndex = draft.portions.indexOfFirst { it.label.trim().equals(servingLabel, ignoreCase = true) }
            if (existingIndex >= 0) {
                draft.portions.mapIndexed { index, p ->
                    if (index == existingIndex) p.copy(gramWeight = draft.servingGrams) else p
                }
            } else {
                listOf(CustomPortionInput(label = servingLabel, gramWeight = draft.servingGrams)) + draft.portions
            }
        } else {
            draft.portions
        }

        val portions = effectivePortions.mapIndexed { index, p ->
            CustomFoodPortionEntity(
                foodId = foodId,
                label = p.label.trim(),
                gramWeight = p.gramWeight,
                sortOrder = index
            )
        }

        // Convert entered nutrients to per 100g, preserving exact unedited per-100g values if available
        val serving = draft.servingGrams
        val nutrients = draft.enteredNutrients.mapNotNull { (key, amount) ->
            if (amount >= 0.0) {
                val per100gValue = draft.exactPer100gNutrients[key] ?: per100g(amount, serving)
                CustomFoodNutrientEntity(
                    foodId = foodId,
                    nutrientKey = key,
                    amountPer100g = per100gValue
                )
            } else null
        }

        return try {
            customFoodDao.saveCustomFoodWithBarcodeCheck(foodEntity, portions, nutrients)
        } catch (e: SQLiteConstraintException) {
            if (normalizedBarcode != null) {
                val conflict = customFoodDao.findByBarcode(normalizedBarcode)
                if (conflict != null && conflict.id != foodId) {
                    return SaveCustomFoodResult.DuplicateBarcode(
                        existingFoodId = conflict.id,
                        existingFoodName = conflict.name,
                        barcode = normalizedBarcode
                    )
                }
            }
            throw e
        }
    }

    override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?): String {
        return when (val result = saveCustomFoodWithResult(draft, existingId)) {
            is SaveCustomFoodResult.Success -> result.foodId
            is SaveCustomFoodResult.DuplicateBarcode -> throw DuplicateBarcodeException(
                existingFoodId = result.existingFoodId,
                existingFoodName = result.existingFoodName,
                barcode = result.barcode
            )
        }
    }

    override suspend fun deleteCustomFood(id: String) {
        customFoodDao.deleteCustomFood(id)
        onFoodDeleted(id)
    }
}
