package com.example.safety.domain

import com.example.diary.data.MealType
import com.example.settings.domain.Sex
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.calculateNutrientDefault

/**
 * Pure domain evaluator for Phase 49A nutrient and supplement safety notes.
 *
 * Official limits are resolved strictly from `reference_values.json` (never user custom max overrides),
 * falling back to adult (`19-30`, age 25) ULs when sex or age is not saved in the user profile.
 */
object SafetyNotesEngine {

    const val CAUTION_RATIO = 0.5
    const val HIGH_RATIO = 1.0
    const val FALLBACK_ADULT_AGE_YEARS = 25

    data class OfficialLimitInfo(
        val limitAmount: Double?,
        val ulScope: String?,
        val usedFallbackAdultLimit: Boolean
    )

    data class SafetyFoodInput(
        val entryId: Long? = null,
        val foodId: String,
        val mealType: MealType? = null,
        val isSupplement: Boolean,
        val nutrientAmounts: Map<String, Double?>,
        val ingredientTagIds: Set<String> = emptySet()
    )

    enum class SafetyTriggerScope {
        SINGLE_SERVING,
        MEAL,
        DAY_TOTAL,
        INGREDIENT_TAG,
        INFO
    }

    data class TriggeredNutrientNote(
        val entry: SafetyNutrientEntry,
        val catalogKey: String,
        val rawTier: SafetyTier,
        val effectiveTier: SafetyTier,
        val isInfoNote: Boolean,
        val scopes: Set<SafetyTriggerScope>,
        val singleServingMaxPercent: Double?,
        val peakMealType: MealType?,
        val peakMealAmount: Double?,
        val peakMealPercent: Double?,
        val dayTotalAmount: Double?,
        val dayTotalPercent: Double?,
        val officialLimit: Double?,
        val officialLimitUnit: String?,
        val activeConditionNote: String?
    )

    data class TriggeredIngredientNote(
        val entry: SafetyIngredientEntry,
        val effectiveTier: SafetyTier,
        val isInfoNote: Boolean,
        val matchingEntryIds: Set<Long>,
        val matchingFoodIds: Set<String>,
        val activeConditionNote: String?
    )

    data class SafetyDiaryChip(
        val tier: SafetyTier,
        val triggeredNutrientIds: List<String>,
        val triggeredIngredientIds: List<String>,
        val hasRiskIngredient: Boolean
    )

    data class SingleFoodSafetyEvaluation(
        val triggeredNutrients: List<TriggeredNutrientNote>,
        val triggeredIngredients: List<TriggeredIngredientNote>,
        val diaryChip: SafetyDiaryChip?,
        val showWatchSigns: Boolean,
        val watchSigns: String?,
        val watchSignsSources: List<SafetySource>,
        val disclaimer: String
    )

    data class DaySafetyEvaluation(
        val triggeredNutrients: List<TriggeredNutrientNote>,
        val triggeredIngredients: List<TriggeredIngredientNote>,
        val entryChipsByEntryId: Map<Long, SafetyDiaryChip>,
        val showWatchSigns: Boolean,
        val watchSigns: String?,
        val watchSignsSources: List<SafetySource>,
        val disclaimer: String
    )

    fun resolveOfficialDailyLimit(
        catalogKey: String,
        entry: SafetyNutrientEntry,
        referenceData: ReferenceValuesData,
        sex: Sex?,
        ageYears: Int?
    ): OfficialLimitInfo {
        val hasFullProfile = sex != null && ageYears != null
        val effectiveSex = sex ?: Sex.MALE
        val effectiveAge = ageYears ?: FALLBACK_ADULT_AGE_YEARS
        val refDefault = calculateNutrientDefault(
            key = catalogKey,
            referenceData = referenceData,
            sex = effectiveSex,
            ageYears = effectiveAge,
            weightKg = null
        )

        val fallbackUlScope = if (entry.id in SafetyCatalogMapping.SUPPLEMENT_ONLY_ENTRY_IDS) {
            "supplement_only"
        } else {
            null
        }

        if (refDefault != null) {
            return OfficialLimitInfo(
                limitAmount = refDefault.defaultMax,
                ulScope = refDefault.ulScope ?: fallbackUlScope,
                usedFallbackAdultLimit = !hasFullProfile
            )
        }

        // Future extensibility: if a new ESTABLISHED_LIMIT entry with a custom `catalogKey` is added
        // to safety_notes.json before reference_values.json is updated, fall back to its JSON UL.
        val futureLimit = if (
            catalogKey !in referenceData.nutrients &&
            catalogKey != "protein_g" &&
            entry.evidence == SafetyEvidence.ESTABLISHED_LIMIT
        ) {
            entry.ul?.value?.takeIf { it.isFinite() && it > 0.0 }
        } else {
            null
        }

        return OfficialLimitInfo(
            limitAmount = futureLimit,
            ulScope = fallbackUlScope,
            usedFallbackAdultLimit = !hasFullProfile
        )
    }

    fun computeRawNutrientTier(
        amount: Double?,
        limitAmount: Double?
    ): SafetyTier {
        if (amount == null || !amount.isFinite() || amount <= 0.0) return SafetyTier.NONE
        if (limitAmount == null || !limitAmount.isFinite() || limitAmount <= 0.0) return SafetyTier.NONE
        val ratio = amount / limitAmount
        return when {
            ratio >= HIGH_RATIO -> SafetyTier.HIGH
            ratio >= CAUTION_RATIO -> SafetyTier.CAUTION
            else -> SafetyTier.NONE
        }
    }

    fun applyConditionMode(
        tier: SafetyTier,
        conditionModeEnabled: Boolean
    ): SafetyTier {
        return if (conditionModeEnabled && tier == SafetyTier.CAUTION) {
            SafetyTier.HIGH
        } else {
            tier
        }
    }

    /**
     * Pure Diary-chip rule (Condition C3):
     * - Chip only when a nutrient tier is [SafetyTier.CAUTION] or [SafetyTier.HIGH], OR the entry
     *   carries an ingredient with evidence [SafetyEvidence.LIVERTOX_A], [SafetyEvidence.LIVERTOX_B],
     *   or [SafetyEvidence.CASE_REPORTS_LISTING].
     * - [SafetyEvidence.ODS_STATEMENT] and [SafetyEvidence.REASSURANCE] ingredients (caffeine,
     *   creatine, BCAAs) and potassium/protein never produce a chip unless condition mode is ON.
     */
    fun resolveDiaryEntryChip(
        nutrientTiers: Collection<SafetyTier>,
        ingredients: Collection<SafetyIngredientEntry>,
        conditionModeEnabled: Boolean,
        hasConditionSensitiveNutrient: Boolean = false
    ): SafetyDiaryChip? {
        return resolveDiaryEntryChipInternal(
            triggeredNutrientPairs = nutrientTiers.mapIndexed { idx, tier -> idx.toString() to tier },
            ingredients = ingredients,
            conditionModeEnabled = conditionModeEnabled,
            hasConditionSensitiveNutrient = hasConditionSensitiveNutrient
        )
    }

    private fun resolveDiaryEntryChipInternal(
        triggeredNutrientPairs: List<Pair<String, SafetyTier>>,
        ingredients: Collection<SafetyIngredientEntry>,
        conditionModeEnabled: Boolean,
        hasConditionSensitiveNutrient: Boolean
    ): SafetyDiaryChip? {
        val elevatedNutrients = triggeredNutrientPairs.map { (id, tier) ->
            id to applyConditionMode(tier, conditionModeEnabled)
        }
        val flaggedNutrientIds = elevatedNutrients
            .filter { (_, tier) -> tier == SafetyTier.CAUTION || tier == SafetyTier.HIGH }
            .map { (id, _) -> id }
            .distinct()

        val hasHighNutrient = elevatedNutrients.any { (_, tier) -> tier == SafetyTier.HIGH }
        val hasCautionNutrient = elevatedNutrients.any { (_, tier) -> tier == SafetyTier.CAUTION }

        val riskIngredients = ingredients.filter { it.evidence.isDiaryRiskWithoutCondition }
        val hasRiskIngredient = riskIngredients.isNotEmpty()

        val conditionIngredients = if (conditionModeEnabled) {
            ingredients.filter {
                it.evidence.isIngredientInfoInConditionMode ||
                    (it.evidence == SafetyEvidence.INFO && !it.conditionNote.isNullOrBlank())
            }
        } else {
            emptyList()
        }

        val triggeredIngredientIds = (riskIngredients + conditionIngredients)
            .map { it.id }
            .distinct()

        val chipTier = when {
            hasHighNutrient -> SafetyTier.HIGH
            hasRiskIngredient && conditionModeEnabled -> SafetyTier.HIGH
            hasCautionNutrient || hasRiskIngredient -> SafetyTier.CAUTION
            conditionModeEnabled && (conditionIngredients.isNotEmpty() || hasConditionSensitiveNutrient) ->
                SafetyTier.INFO
            else -> return null
        }

        return SafetyDiaryChip(
            tier = chipTier,
            triggeredNutrientIds = flaggedNutrientIds,
            triggeredIngredientIds = triggeredIngredientIds,
            hasRiskIngredient = hasRiskIngredient
        )
    }

    fun evaluateSingleFood(
        input: SafetyFoodInput,
        conditionModeEnabled: Boolean,
        sex: Sex?,
        ageYears: Int?,
        referenceData: ReferenceValuesData,
        safetyDocument: SafetyNotesDocument
    ): SingleFoodSafetyEvaluation {
        val triggeredNutrients = mutableListOf<TriggeredNutrientNote>()
        val nutrientChipPairs = mutableListOf<Pair<String, SafetyTier>>()
        var hasConditionSensitiveNutrient = false

        for (entry in safetyDocument.nutrients) {
            val catalogKey = SafetyCatalogMapping.resolveCatalogKey(entry) ?: continue
            val reportedAmount = input.nutrientAmounts[catalogKey]?.takeIf { it.isFinite() } ?: continue
            val limitInfo = resolveOfficialDailyLimit(catalogKey, entry, referenceData, sex, ageYears)
            val isSupplementOnly = limitInfo.ulScope == "supplement_only" ||
                entry.id in SafetyCatalogMapping.SUPPLEMENT_ONLY_ENTRY_IDS
            if (isSupplementOnly && !input.isSupplement) {
                continue
            }

            if (entry.evidence == SafetyEvidence.INFO) {
                if (reportedAmount > 0.0) {
                    val percent = limitInfo.limitAmount?.takeIf { it > 0.0 }?.let { (reportedAmount / it) * 100.0 }
                    triggeredNutrients.add(
                        TriggeredNutrientNote(
                            entry = entry,
                            catalogKey = catalogKey,
                            rawTier = SafetyTier.INFO,
                            effectiveTier = SafetyTier.INFO,
                            isInfoNote = true,
                            scopes = setOf(SafetyTriggerScope.INFO),
                            singleServingMaxPercent = percent,
                            peakMealType = null,
                            peakMealAmount = null,
                            peakMealPercent = null,
                            dayTotalAmount = reportedAmount,
                            dayTotalPercent = percent,
                            officialLimit = limitInfo.limitAmount,
                            officialLimitUnit = entry.ul?.unit,
                            activeConditionNote = if (conditionModeEnabled) entry.conditionNote else null
                        )
                    )
                }
                continue
            }

            if (limitInfo.limitAmount == null) {
                if (reportedAmount > 0.0) {
                    if (catalogKey in SafetyCatalogMapping.DEFAULT_SAFETY_CATALOG_KEYS || entry.conditionNote != null) {
                        hasConditionSensitiveNutrient = true
                    }
                    if (conditionModeEnabled && entry.evidence == SafetyEvidence.ODS_STATEMENT) {
                        triggeredNutrients.add(
                            TriggeredNutrientNote(
                                entry = entry,
                                catalogKey = catalogKey,
                                rawTier = SafetyTier.INFO,
                                effectiveTier = SafetyTier.INFO,
                                isInfoNote = true,
                                scopes = setOf(SafetyTriggerScope.INFO),
                                singleServingMaxPercent = null,
                                peakMealType = null,
                                peakMealAmount = null,
                                peakMealPercent = null,
                                dayTotalAmount = reportedAmount,
                                dayTotalPercent = null,
                                officialLimit = null,
                                officialLimitUnit = null,
                                activeConditionNote = entry.conditionNote
                            )
                        )
                    }
                }
                continue
            }

            val rawTier = computeRawNutrientTier(reportedAmount, limitInfo.limitAmount)
            if (rawTier == SafetyTier.CAUTION || rawTier == SafetyTier.HIGH) {
                val effectiveTier = applyConditionMode(rawTier, conditionModeEnabled)
                val percent = (reportedAmount / limitInfo.limitAmount) * 100.0
                nutrientChipPairs.add(entry.id to rawTier)
                triggeredNutrients.add(
                    TriggeredNutrientNote(
                        entry = entry,
                        catalogKey = catalogKey,
                        rawTier = rawTier,
                        effectiveTier = effectiveTier,
                        isInfoNote = false,
                        scopes = setOf(SafetyTriggerScope.SINGLE_SERVING),
                        singleServingMaxPercent = percent,
                        peakMealType = null,
                        peakMealAmount = null,
                        peakMealPercent = null,
                        dayTotalAmount = reportedAmount,
                        dayTotalPercent = percent,
                        officialLimit = limitInfo.limitAmount,
                        officialLimitUnit = entry.ul?.unit,
                        activeConditionNote = if (conditionModeEnabled) entry.conditionNote else null
                    )
                )
            }
        }

        val triggeredIngredients = buildTriggeredIngredients(
            entries = listOf(input),
            conditionModeEnabled = conditionModeEnabled,
            safetyDocument = safetyDocument
        )

        val diaryChip = resolveDiaryEntryChipInternal(
            triggeredNutrientPairs = nutrientChipPairs,
            ingredients = triggeredIngredients.map { it.entry },
            conditionModeEnabled = conditionModeEnabled,
            hasConditionSensitiveNutrient = hasConditionSensitiveNutrient
        )

        val showWatchSigns = hasLiverOrganTriggered(triggeredNutrients, triggeredIngredients)

        return SingleFoodSafetyEvaluation(
            triggeredNutrients = sortTriggeredNutrients(triggeredNutrients),
            triggeredIngredients = triggeredIngredients,
            diaryChip = diaryChip,
            showWatchSigns = showWatchSigns,
            watchSigns = if (showWatchSigns) safetyDocument.watchSigns.takeIf { it.isNotBlank() } else null,
            watchSignsSources = if (showWatchSigns) safetyDocument.watchSignsSources else emptyList(),
            disclaimer = safetyDocument.disclaimer
        )
    }

    fun evaluateDay(
        entries: List<SafetyFoodInput>,
        conditionModeEnabled: Boolean,
        sex: Sex?,
        ageYears: Int?,
        referenceData: ReferenceValuesData,
        safetyDocument: SafetyNotesDocument
    ): DaySafetyEvaluation {
        if (entries.isEmpty()) {
            return DaySafetyEvaluation(
                triggeredNutrients = emptyList(),
                triggeredIngredients = emptyList(),
                entryChipsByEntryId = emptyMap(),
                showWatchSigns = false,
                watchSigns = null,
                watchSignsSources = emptyList(),
                disclaimer = safetyDocument.disclaimer
            )
        }

        val triggeredNutrients = mutableListOf<TriggeredNutrientNote>()
        val entryNutrientTiersByIndex = Array(entries.size) { mutableListOf<Pair<String, SafetyTier>>() }
        val entryHasConditionSensitiveNutrient = BooleanArray(entries.size)

        for (safetyEntry in safetyDocument.nutrients) {
            val catalogKey = SafetyCatalogMapping.resolveCatalogKey(safetyEntry) ?: continue
            val limitInfo = resolveOfficialDailyLimit(catalogKey, safetyEntry, referenceData, sex, ageYears)
            val isSupplementOnly = limitInfo.ulScope == "supplement_only" ||
                safetyEntry.id in SafetyCatalogMapping.SUPPLEMENT_ONLY_ENTRY_IDS

            val eligibleIndicesAndAmounts = entries.mapIndexedNotNull { idx, item ->
                if (isSupplementOnly && !item.isSupplement) return@mapIndexedNotNull null
                val amt = item.nutrientAmounts[catalogKey]?.takeIf { it.isFinite() } ?: return@mapIndexedNotNull null
                idx to amt
            }
            if (eligibleIndicesAndAmounts.isEmpty()) continue

            val dayTotal = eligibleIndicesAndAmounts.sumOf { it.second }

            if (safetyEntry.evidence == SafetyEvidence.INFO) {
                if (dayTotal > 0.0) {
                    val percent = limitInfo.limitAmount?.takeIf { it > 0.0 }?.let { (dayTotal / it) * 100.0 }
                    triggeredNutrients.add(
                        TriggeredNutrientNote(
                            entry = safetyEntry,
                            catalogKey = catalogKey,
                            rawTier = SafetyTier.INFO,
                            effectiveTier = SafetyTier.INFO,
                            isInfoNote = true,
                            scopes = setOf(SafetyTriggerScope.INFO),
                            singleServingMaxPercent = null,
                            peakMealType = null,
                            peakMealAmount = null,
                            peakMealPercent = null,
                            dayTotalAmount = dayTotal,
                            dayTotalPercent = percent,
                            officialLimit = limitInfo.limitAmount,
                            officialLimitUnit = safetyEntry.ul?.unit,
                            activeConditionNote = if (conditionModeEnabled) safetyEntry.conditionNote else null
                        )
                    )
                }
                continue
            }

            if (limitInfo.limitAmount == null) {
                eligibleIndicesAndAmounts.forEach { (idx, amt) ->
                    if (amt > 0.0 && (catalogKey in SafetyCatalogMapping.DEFAULT_SAFETY_CATALOG_KEYS || safetyEntry.conditionNote != null)) {
                        entryHasConditionSensitiveNutrient[idx] = true
                    }
                }
                if (conditionModeEnabled && dayTotal > 0.0 && safetyEntry.evidence == SafetyEvidence.ODS_STATEMENT) {
                    triggeredNutrients.add(
                        TriggeredNutrientNote(
                            entry = safetyEntry,
                            catalogKey = catalogKey,
                            rawTier = SafetyTier.INFO,
                            effectiveTier = SafetyTier.INFO,
                            isInfoNote = true,
                            scopes = setOf(SafetyTriggerScope.INFO),
                            singleServingMaxPercent = null,
                            peakMealType = null,
                            peakMealAmount = null,
                            peakMealPercent = null,
                            dayTotalAmount = dayTotal,
                            dayTotalPercent = null,
                            officialLimit = null,
                            officialLimitUnit = null,
                            activeConditionNote = safetyEntry.conditionNote
                        )
                    )
                }
                continue
            }

            val limit = limitInfo.limitAmount
            val mealSums = linkedMapOf<MealType, Double>()
            var maxSingleServingAmt = 0.0
            for ((idx, amt) in eligibleIndicesAndAmounts) {
                if (amt > maxSingleServingAmt) {
                    maxSingleServingAmt = amt
                }
                val mealType = entries[idx].mealType
                if (mealType != null) {
                    mealSums[mealType] = (mealSums[mealType] ?: 0.0) + amt
                }
            }

            val peakMealEntry = mealSums.maxByOrNull { it.value }
            val peakMealTier = computeRawNutrientTier(peakMealEntry?.value, limit)
            val singleServingTier = computeRawNutrientTier(maxSingleServingAmt, limit)
            val dayTotalTier = computeRawNutrientTier(dayTotal, limit)

            val scopes = linkedSetOf<SafetyTriggerScope>()
            if (singleServingTier == SafetyTier.CAUTION || singleServingTier == SafetyTier.HIGH) {
                scopes.add(SafetyTriggerScope.SINGLE_SERVING)
            }
            if (peakMealTier == SafetyTier.CAUTION || peakMealTier == SafetyTier.HIGH) {
                scopes.add(SafetyTriggerScope.MEAL)
            }
            if (dayTotalTier == SafetyTier.HIGH) {
                scopes.add(SafetyTriggerScope.DAY_TOTAL)
            }

            // Record per-entry chip contributor tiers: an entry qualifies if its single serving OR its meal reaches >= 50%.
            for ((idx, amt) in eligibleIndicesAndAmounts) {
                val entrySingleTier = computeRawNutrientTier(amt, limit)
                val mealAmt = entries[idx].mealType?.let { mealSums[it] }
                val entryMealTier = if (amt > 0.0) computeRawNutrientTier(mealAmt, limit) else SafetyTier.NONE
                val combinedEntryTier = maxTier(entrySingleTier, entryMealTier)
                if (combinedEntryTier == SafetyTier.CAUTION || combinedEntryTier == SafetyTier.HIGH) {
                    entryNutrientTiersByIndex[idx].add(safetyEntry.id to combinedEntryTier)
                }
            }

            if (scopes.isNotEmpty()) {
                val highestRawTier = listOf(
                    singleServingTier,
                    peakMealTier,
                    if (dayTotalTier == SafetyTier.HIGH) SafetyTier.HIGH else SafetyTier.NONE
                ).fold(SafetyTier.NONE) { acc, t -> maxTier(acc, t) }

                val effectiveTier = applyConditionMode(highestRawTier, conditionModeEnabled)
                triggeredNutrients.add(
                    TriggeredNutrientNote(
                        entry = safetyEntry,
                        catalogKey = catalogKey,
                        rawTier = highestRawTier,
                        effectiveTier = effectiveTier,
                        isInfoNote = false,
                        scopes = scopes,
                        singleServingMaxPercent = if (maxSingleServingAmt > 0.0) (maxSingleServingAmt / limit) * 100.0 else null,
                        peakMealType = peakMealEntry?.key,
                        peakMealAmount = peakMealEntry?.value,
                        peakMealPercent = peakMealEntry?.let { (it.value / limit) * 100.0 },
                        dayTotalAmount = dayTotal,
                        dayTotalPercent = (dayTotal / limit) * 100.0,
                        officialLimit = limit,
                        officialLimitUnit = safetyEntry.ul?.unit,
                        activeConditionNote = if (conditionModeEnabled) safetyEntry.conditionNote else null
                    )
                )
            }
        }

        val triggeredIngredients = buildTriggeredIngredients(
            entries = entries,
            conditionModeEnabled = conditionModeEnabled,
            safetyDocument = safetyDocument
        )

        val ingredientsById = safetyDocument.ingredients.associateBy { it.id }
        val entryChipsByEntryId = linkedMapOf<Long, SafetyDiaryChip>()
        entries.forEachIndexed { idx, item ->
            val entryId = item.entryId ?: return@forEachIndexed
            val entryIngredients = item.ingredientTagIds.mapNotNull { ingredientsById[it] }
            val chip = resolveDiaryEntryChipInternal(
                triggeredNutrientPairs = entryNutrientTiersByIndex[idx],
                ingredients = entryIngredients,
                conditionModeEnabled = conditionModeEnabled,
                hasConditionSensitiveNutrient = entryHasConditionSensitiveNutrient[idx]
            )
            if (chip != null) {
                entryChipsByEntryId[entryId] = chip
            }
        }

        val showWatchSigns = hasLiverOrganTriggered(triggeredNutrients, triggeredIngredients)

        return DaySafetyEvaluation(
            triggeredNutrients = sortTriggeredNutrients(triggeredNutrients),
            triggeredIngredients = triggeredIngredients,
            entryChipsByEntryId = entryChipsByEntryId,
            showWatchSigns = showWatchSigns,
            watchSigns = if (showWatchSigns) safetyDocument.watchSigns.takeIf { it.isNotBlank() } else null,
            watchSignsSources = if (showWatchSigns) safetyDocument.watchSignsSources else emptyList(),
            disclaimer = safetyDocument.disclaimer
        )
    }

    private fun buildTriggeredIngredients(
        entries: List<SafetyFoodInput>,
        conditionModeEnabled: Boolean,
        safetyDocument: SafetyNotesDocument
    ): List<TriggeredIngredientNote> {
        val ingredientsById = safetyDocument.ingredients.associateBy { it.id }
        val matchingEntriesByTag = linkedMapOf<String, MutableList<SafetyFoodInput>>()
        for (item in entries) {
            for (tagId in item.ingredientTagIds) {
                if (tagId in ingredientsById) {
                    matchingEntriesByTag.getOrPut(tagId) { mutableListOf() }.add(item)
                }
            }
        }

        return safetyDocument.ingredients.mapNotNull { ingredient ->
            val matchedItems = matchingEntriesByTag[ingredient.id] ?: return@mapNotNull null
            val rawTier = when (ingredient.evidence) {
                SafetyEvidence.LIVERTOX_A,
                SafetyEvidence.LIVERTOX_B,
                SafetyEvidence.CASE_REPORTS_LISTING -> SafetyTier.CAUTION
                else -> SafetyTier.INFO
            }
            val effectiveTier = applyConditionMode(rawTier, conditionModeEnabled)
            TriggeredIngredientNote(
                entry = ingredient,
                effectiveTier = effectiveTier,
                isInfoNote = effectiveTier == SafetyTier.INFO,
                matchingEntryIds = matchedItems.mapNotNull { it.entryId }.toSet(),
                matchingFoodIds = matchedItems.map { it.foodId }.toSet(),
                activeConditionNote = if (conditionModeEnabled) ingredient.conditionNote else null
            )
        }.sortedWith(compareBy<TriggeredIngredientNote> { tierRank(it.effectiveTier) }.thenBy { it.entry.name })
    }

    private fun hasLiverOrganTriggered(
        triggeredNutrients: List<TriggeredNutrientNote>,
        triggeredIngredients: List<TriggeredIngredientNote>
    ): Boolean {
        return triggeredNutrients.any { SafetyOrgan.LIVER in it.entry.organs } ||
            triggeredIngredients.any { SafetyOrgan.LIVER in it.entry.organs }
    }

    private fun sortTriggeredNutrients(list: List<TriggeredNutrientNote>): List<TriggeredNutrientNote> {
        return list.sortedWith(
            compareBy<TriggeredNutrientNote> { tierRank(it.effectiveTier) }
                .thenByDescending { it.dayTotalPercent ?: it.singleServingMaxPercent ?: 0.0 }
                .thenBy { it.entry.name }
        )
    }

    private fun tierRank(tier: SafetyTier): Int = when (tier) {
        SafetyTier.HIGH -> 0
        SafetyTier.CAUTION -> 1
        SafetyTier.INFO -> 2
        SafetyTier.NONE -> 3
    }

    private fun maxTier(a: SafetyTier, b: SafetyTier): SafetyTier {
        return if (tierRank(a) <= tierRank(b)) a else b
    }
}
