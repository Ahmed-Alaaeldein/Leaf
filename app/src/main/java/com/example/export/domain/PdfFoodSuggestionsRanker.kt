package com.example.export.domain

import java.util.Locale
import kotlin.math.max

/**
 * Pure-Kotlin offline food suggestion filter and ranker (Conditions C5, C6, C7).
 * Keeps food allowlist filtering, 15%-target cutoff, UL safety guard, 100 g fallback
 * ordering, and calorie-density ranking isolated from the core observation rules.
 */
internal object PdfFoodSuggestionsRanker {

    const val MAX_SUGGESTIONS_PER_GAP = 3
    const val MIN_SUGGESTION_TARGET_RATIO = 0.15
    const val MAX_SUGGESTION_UL_RATIO = 1.0
    const val CALORIE_DENSITY_FLOOR_KCAL = 25.0
    const val DEFAULT_FALLBACK_GRAMS = 100.0

    /**
     * Explicit USDA FoodData Central category allowlist (Condition C5).
     * Unknown or unlisted USDA categories (e.g., Baked Products, Fats and Oils, Sweets)
     * are never eligible for food suggestions.
     */
    val ELIGIBLE_USDA_CATEGORIES: Set<String> = setOf(
        "Dairy and Egg Products",
        "Poultry Products",
        "Beef Products",
        "Pork Products",
        "Lamb, Veal, and Game Products",
        "Finfish and Shellfish Products",
        "Legumes and Legume Products",
        "Nut and Seed Products",
        "Vegetables and Vegetable Products",
        "Fruits and Fruit Juices",
        "Cereal Grains and Pasta"
    )

    internal data class GapQueryTarget(
        val nutrientKey: String,
        val targetAmount: Double
    )

    internal data class RankedFoodPick(
        val foodId: String,
        val name: String,
        val portionLabel: String,
        val tier: FoodSuggestionTier,
        val hasRealPortion: Boolean,
        val loggedCount: Int,
        val densityPer100Kcal: Double,
        val amountInServing: Double
    )

    suspend fun resolveForGaps(
        gaps: List<GapQueryTarget>,
        nonSupplementUlByNutrientKey: Map<String, Double>,
        textResolver: PdfObservationTextResolver,
        suggestionSource: FoodSuggestionSource
    ): Map<String, List<RankedFoodPick>> {
        if (gaps.isEmpty()) return emptyMap()
        val gapKeys = gaps.map { it.nutrientKey }
        val tier1And2 = suggestionSource.getTier1AndTier2Candidates(gapKeys)
        val picksByGap = LinkedHashMap<String, List<RankedFoodPick>>()

        for (gap in gaps) {
            picksByGap[gap.nutrientKey] = rankCandidatesForGap(
                gap = gap,
                candidates = tier1And2,
                nonSupplementUlByNutrientKey = nonSupplementUlByNutrientKey,
                textResolver = textResolver
            )
        }

        val remainingGapKeys = gaps
            .filter { (picksByGap[it.nutrientKey]?.size ?: 0) < MAX_SUGGESTIONS_PER_GAP }
            .map { it.nutrientKey }

        if (remainingGapKeys.isNotEmpty()) {
            val tier3 = suggestionSource.getTier3UsdaCandidates(remainingGapKeys, ELIGIBLE_USDA_CATEGORIES)
            val combined = tier1And2 + tier3
            for (gap in gaps) {
                if (gap.nutrientKey in remainingGapKeys) {
                    picksByGap[gap.nutrientKey] = rankCandidatesForGap(
                        gap = gap,
                        candidates = combined,
                        nonSupplementUlByNutrientKey = nonSupplementUlByNutrientKey,
                        textResolver = textResolver
                    )
                }
            }
        }

        return picksByGap
    }

    private fun rankCandidatesForGap(
        gap: GapQueryTarget,
        candidates: List<FoodSuggestionCandidate>,
        nonSupplementUlByNutrientKey: Map<String, Double>,
        textResolver: PdfObservationTextResolver
    ): List<RankedFoodPick> {
        val seenFoodIds = HashSet<String>()
        val picks = ArrayList<RankedFoodPick>()

        for (candidate in candidates) {
            if (candidate.isSupplement) continue
            if (candidate.isUsda && candidate.category !in ELIGIBLE_USDA_CATEGORIES) continue
            if (!seenFoodIds.add(candidate.foodId)) continue

            val amountPer100g = candidate.nutrientsPer100g[gap.nutrientKey] ?: continue
            if (!amountPer100g.isFinite() || amountPer100g <= 0.0) continue

            val realPortion = candidate.defaultPortion?.takeIf { it.gramWeight > 0.0 && it.label.isNotBlank() }
            val servingGrams = realPortion?.gramWeight ?: DEFAULT_FALLBACK_GRAMS
            val portionLabel = realPortion?.label ?: textResolver.fallback100gLabel()
            val hasRealPortion = realPortion != null

            val amountInServing = (amountPer100g * servingGrams) / 100.0
            if (amountInServing < MIN_SUGGESTION_TARGET_RATIO * gap.targetAmount) continue

            if (!passesNonSupplementUlSafetyGuard(candidate, servingGrams, nonSupplementUlByNutrientKey)) {
                continue
            }

            val safeKcal = max(
                candidate.energyKcalPer100g.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                CALORIE_DENSITY_FLOOR_KCAL
            )
            val densityPer100Kcal = (amountPer100g / safeKcal) * 100.0

            picks.add(
                RankedFoodPick(
                    foodId = candidate.foodId,
                    name = candidate.name,
                    portionLabel = portionLabel,
                    tier = candidate.tier,
                    hasRealPortion = hasRealPortion,
                    loggedCount = candidate.loggedCount,
                    densityPer100Kcal = densityPer100Kcal,
                    amountInServing = amountInServing
                )
            )
        }

        return picks.sortedWith(
            compareBy<RankedFoodPick> { it.tier.order }
                .thenByDescending { it.hasRealPortion }
                .thenByDescending { if (it.tier == FoodSuggestionTier.LOGGED_FREQUENT) it.loggedCount else 0 }
                .thenByDescending { it.densityPer100Kcal }
                .thenByDescending { it.amountInServing }
                .thenBy { it.name.lowercase(Locale.US) }
        ).take(MAX_SUGGESTIONS_PER_GAP)
    }

    /**
     * Condition C6 safety guard: drops any candidate supplying >= 100% of any UL
     * where ulScope != "supplement_only" (catching retinol preformed vitamin A, iodine, etc.).
     */
    private fun passesNonSupplementUlSafetyGuard(
        candidate: FoodSuggestionCandidate,
        servingGrams: Double,
        nonSupplementUlByNutrientKey: Map<String, Double>
    ): Boolean {
        for ((nutrientKey, amountPer100g) in candidate.nutrientsPer100g) {
            if (!amountPer100g.isFinite() || amountPer100g <= 0.0) continue
            val ul = nonSupplementUlByNutrientKey[nutrientKey] ?: continue
            if (ul <= 0.0) continue
            val amountInServing = (amountPer100g * servingGrams) / 100.0
            if (amountInServing >= ul * MAX_SUGGESTION_UL_RATIO) {
                return false
            }
        }
        return true
    }
}
