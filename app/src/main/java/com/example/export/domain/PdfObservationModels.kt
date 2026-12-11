package com.example.export.domain

import com.example.settings.domain.WeightUnit
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.ResolvedNutrientTarget
import com.example.weight.domain.WeightPoint
import com.example.workouts.domain.MuscleRegion

enum class ObservationTone {
    NORMAL,
    ALERT,
    MUTED
}

data class PdfObservationLine(
    val text: String,
    val tone: ObservationTone = ObservationTone.NORMAL,
    val indented: Boolean = false
)

data class PdfObservationBlock(
    val heading: String,
    val lines: List<PdfObservationLine>
)

data class PdfObservationsSection(
    val title: String,
    val blocks: List<PdfObservationBlock>,
    val disclaimer: String
)

enum class FoodSuggestionTier(val order: Int) {
    LOGGED_FREQUENT(0),
    CUSTOM_OR_RECIPE(1),
    USDA(2)
}

data class FoodSuggestionPortion(
    val label: String,
    val gramWeight: Double
)

data class FoodSuggestionCandidate(
    val foodId: String,
    val name: String,
    val category: String,
    val tier: FoodSuggestionTier,
    val isUsda: Boolean,
    val isSupplement: Boolean,
    val loggedCount: Int = 0,
    val defaultPortion: FoodSuggestionPortion? = null,
    val energyKcalPer100g: Double = 0.0,
    val nutrientsPer100g: Map<String, Double> = emptyMap()
)

interface FoodSuggestionSource {
    suspend fun getTier1AndTier2Candidates(gapKeys: List<String>): List<FoodSuggestionCandidate>
    suspend fun getTier3UsdaCandidates(
        gapKeys: List<String>,
        eligibleUsdaCategories: Set<String>
    ): List<FoodSuggestionCandidate>
}

object EmptyFoodSuggestionSource : FoodSuggestionSource {
    override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>): List<FoodSuggestionCandidate> =
        emptyList()

    override suspend fun getTier3UsdaCandidates(
        gapKeys: List<String>,
        eligibleUsdaCategories: Set<String>
    ): List<FoodSuggestionCandidate> = emptyList()
}

data class ObservationNutrientStats(
    val key: String,
    val name: String,
    val unit: String,
    val displayOrder: Int,
    val hasData: Boolean,
    val referenceType: String?,
    val totalIntakeAmount: Double,
    val completeDays: Int,
    val daysOverMax: Int,
    val supplementTotalAmount: Double,
    val supplementReportedDays: Int,
    val supplementDaysOverMax: Int,
    val resolvedTarget: ResolvedNutrientTarget
)

data class ObservationWorkoutsInput(
    val rangeStartEpochDay: Long,
    val rangeEndEpochDay: Long,
    val todayEpochDay: Long,
    val firstLoggedWorkoutEpochDay: Long?,
    val sessionCount: Int,
    val weightedSetsByRegion: Map<MuscleRegion, Double>
)

data class ObservationTrackerEnergySummary(
    val validCompletedDays: Int,
    val totalCompletedLoggedDays: Int,
    val averageActiveKcal: Double
)

data class PdfObservationsInput(
    val isCompletelyEmpty: Boolean,
    val rangeStartEpochDay: Long,
    val rangeEndEpochDay: Long,
    val loggedNutritionDays: Int,
    val avgDailyCalories: Double,
    val hasConfiguredCalorieTarget: Boolean,
    val baseCalorieTargetKcal: Double?,
    val nutrientStats: List<ObservationNutrientStats>,
    val referenceData: ReferenceValuesData?,
    val nonSupplementUlByNutrientKey: Map<String, Double>,
    val workouts: ObservationWorkoutsInput,
    val trackerEnergySummary: ObservationTrackerEnergySummary?,
    val trackerEnergyEnabledAndPermitted: Boolean,
    val completedLoggedDaysCount: Int,
    val allWeightPointsUpToRangeEnd: List<WeightPoint>,
    val weightUnit: WeightUnit
)

interface PdfObservationTextResolver {
    fun nutrientName(nutrientKey: String, englishFallback: String): String = englishFallback
    fun sectionTitle(): String
    fun nutritionHeading(): String
    fun workoutsHeading(): String
    fun energyWeightHeading(): String
    fun disclaimer(): String
    fun nutritionNotEnough(minDays: Int): String
    fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String): String
    fun nutritionAllIncomplete(completePercent: Int): String
    fun incompleteNutrientsLine(count: Int, completePercent: Int): String
    fun gapItem(
        nutrientName: String,
        avgText: String,
        percentOfTarget: Int,
        targetText: String,
        completeDaysText: String
    ): String
    fun suggestionsLine(nutrientName: String, formattedSuggestions: String): String
    fun suggestionEntry(foodName: String, portionText: String): String
    fun fallback100gLabel(): String
    fun ulOverallAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String
    fun ulSupplementAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String
    fun cdrrAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        levelText: String
    ): String
    fun dayCount(days: Int): String
    fun entryCount(entries: Int): String
    fun sessionCount(sessions: Int): String
    fun workoutsNotEnough(minDays: Int, minSessions: Int): String
    fun workoutsUnderThreshold(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String,
        regionsList: String
    ): String
    fun workoutsBalanced(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String
    ): String
    fun workoutsAllUnder(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String
    ): String
    fun workoutRegionStat(regionLabel: String, weeklySetsText: String): String
    fun regionLabel(region: MuscleRegion): String
    fun weightUnitLabel(unit: WeightUnit): String
    fun energyWeightNotEnough(): String
    fun energyIntakeVsTarget(
        avgKcalText: String,
        dayCountText: String,
        targetKcalText: String,
        diffKcalText: String
    ): String
    fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String): String
    fun trackerEnergy(avgKcalText: String, validDays: Int, totalCompletedLoggedDays: Int): String
    fun trackerEnergyUnavailable(completedLoggedDays: Int): String
    fun weightTrendNoRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String
    ): String
    fun weightTrendWithRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String,
        weeklyRateText: String
    ): String
}
