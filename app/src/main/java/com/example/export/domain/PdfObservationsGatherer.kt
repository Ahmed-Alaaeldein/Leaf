package com.example.export.domain

import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.diary.data.DiaryRepository
import com.example.diary.data.NutritionTargets
import com.example.energy.data.TrackerEnergyRepository
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.NutrientEntity
import com.example.foods.data.UsdaNutrientSuggestionRow
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.recipes.data.RecipeRepository
import com.example.settings.domain.EffectiveProfile
import com.example.settings.domain.WeightUnit
import com.example.targets.domain.MacroCalculationResult
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.targets.domain.resolveEffectiveNutrientTarget
import com.example.weight.data.WeightEntryRepository
import com.example.weight.domain.WeightPoint
import com.example.weight.domain.WeightTrendCalculator
import com.example.weight.domain.WeightTrendComputer
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.LocalDate

class RoomFoodSuggestionSource(
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val customFoodsRepository: CustomFoodsRepository?,
    private val recipeRepository: RecipeRepository?,
    private val rangeEndEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FoodSuggestionSource {

    constructor(
        diaryRepository: DiaryRepository,
        foodsRepository: FoodsRepository,
        customFoodsRepository: CustomFoodsRepository?,
        recipeRepository: RecipeRepository?,
        rangeEndEpochDay: Long,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ) : this(diaryRepository, foodsRepository, customFoodsRepository, recipeRepository, { rangeEndEpochDay }, ioDispatcher)

    override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>): List<FoodSuggestionCandidate> {
        if (gapKeys.isEmpty()) return emptyList()
        return withContext(ioDispatcher) {
            currentCoroutineContext().ensureActive()
            val maxDay = rangeEndEpochDayProvider()
            val minFrequentDay = maxDay - (FREQUENT_LOOKBACK_DAYS - 1L)
            val frequentTuples = diaryRepository.getFrequentFoodCountsSync(
                minEpochDay = minFrequentDay,
                maxEpochDay = maxDay,
                limit = FREQUENT_FOODS_LIMIT
            )
            val frequentCountById = LinkedHashMap<String, Int>(frequentTuples.size)
            for (tuple in frequentTuples) {
                frequentCountById[tuple.food_id] = tuple.log_count
            }

            currentCoroutineContext().ensureActive()
            val customFoods = customFoodsRepository
                ?.getNonSupplementCustomFoodsSync(limit = CUSTOM_FOODS_LIMIT)
                .orEmpty()
            val customFoodById = HashMap<String, CustomFoodEntity>(customFoods.size)
            for (cf in customFoods) {
                customFoodById[cf.id] = cf
            }

            currentCoroutineContext().ensureActive()
            val recipeIds = recipeRepository?.getAllRecipeFoodIdsSync().orEmpty()

            val orderedIds = (frequentCountById.keys.toList() + customFoods.map { it.id } + recipeIds).distinct()
            if (orderedIds.isEmpty()) return@withContext emptyList()

            val foodsMap = HashMap<String, FoodEntity>(orderedIds.size)
            val supplementIds = HashSet<String>()
            val macroMap = HashMap<String, FoodMacros>(orderedIds.size)
            val nutrientsByFood = HashMap<String, MutableMap<String, Double>>(orderedIds.size)
            val portionsByFood = HashMap<String, FoodSuggestionPortion>()

            for (chunk in orderedIds.chunked(CHUNK_SIZE)) {
                currentCoroutineContext().ensureActive()
                foodsMap.putAll(foodsRepository.getFoodsByIds(chunk))
                supplementIds.addAll(foodsRepository.getSupplementFoodIds(chunk))
                macroMap.putAll(foodsRepository.getMacrosForFoodIds(chunk))
                for (amt in foodsRepository.getNutrientsForFoodIds(chunk)) {
                    nutrientsByFood.getOrPut(amt.foodId) { HashMap() }[amt.nutrientKey] = amt.amountPer100g
                }
                collectBestPortions(foodsRepository.getPortionsForFoodIds(chunk), portionsByFood)
            }

            val candidates = ArrayList<FoodSuggestionCandidate>(orderedIds.size)
            for (foodId in orderedIds) {
                val cf = customFoodById[foodId]
                val food = foodsMap[foodId] ?: cf?.let {
                    FoodEntity(
                        id = it.id,
                        description = it.name,
                        category = it.category,
                        source = SOURCE_CUSTOM
                    )
                } ?: continue
                val nutrients = nutrientsByFood[foodId].orEmpty()
                val kcal = macroMap[foodId]?.energyKcal ?: nutrients[KEY_ENERGY_KCAL] ?: 0.0
                val isFrequent = frequentCountById.containsKey(foodId)
                candidates.add(
                    FoodSuggestionCandidate(
                        foodId = foodId,
                        name = food.description,
                        category = food.category,
                        tier = if (isFrequent) FoodSuggestionTier.LOGGED_FREQUENT else FoodSuggestionTier.CUSTOM_OR_RECIPE,
                        isUsda = food.source in USDA_SOURCES,
                        isSupplement = foodId in supplementIds || cf?.isSupplement == true,
                        loggedCount = frequentCountById[foodId] ?: 0,
                        defaultPortion = portionsByFood[foodId],
                        energyKcalPer100g = kcal,
                        nutrientsPer100g = nutrients
                    )
                )
            }
            candidates
        }
    }

    override suspend fun getTier3UsdaCandidates(
        gapKeys: List<String>,
        eligibleUsdaCategories: Set<String>
    ): List<FoodSuggestionCandidate> {
        if (gapKeys.isEmpty() || eligibleUsdaCategories.isEmpty()) return emptyList()
        return withContext(ioDispatcher) {
            val rowsByFood = LinkedHashMap<String, UsdaNutrientSuggestionRow>()
            val nutrientsByFood = HashMap<String, MutableMap<String, Double>>()

            for (nutrientKey in gapKeys) {
                currentCoroutineContext().ensureActive()
                val rows = foodsRepository.getTopUsdaSuggestionRows(
                    nutrientKey = nutrientKey,
                    eligibleCategories = eligibleUsdaCategories,
                    limit = USDA_PER_GAP_LIMIT
                )
                for (row in rows) {
                    rowsByFood.putIfAbsent(row.foodId, row)
                    nutrientsByFood.getOrPut(row.foodId) { HashMap() }[row.nutrientKey] = row.amountPer100g
                }
            }
            if (rowsByFood.isEmpty()) return@withContext emptyList()

            val portionsByFood = HashMap<String, FoodSuggestionPortion>()
            val foodIds = rowsByFood.keys.toList()
            for (chunk in foodIds.chunked(CHUNK_SIZE)) {
                currentCoroutineContext().ensureActive()
                collectBestPortions(foodsRepository.getPortionsForFoodIds(chunk), portionsByFood)
                for (amt in foodsRepository.getNutrientsForFoodIds(chunk)) {
                    nutrientsByFood.getOrPut(amt.foodId) { HashMap() }[amt.nutrientKey] = amt.amountPer100g
                }
            }

            rowsByFood.values.map { row ->
                FoodSuggestionCandidate(
                    foodId = row.foodId,
                    name = row.description,
                    category = row.category,
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    loggedCount = 0,
                    defaultPortion = portionsByFood[row.foodId],
                    energyKcalPer100g = row.energyKcalPer100g,
                    nutrientsPer100g = nutrientsByFood[row.foodId].orEmpty()
                )
            }
        }
    }

    private fun collectBestPortions(
        portions: List<FoodPortionEntity>,
        target: MutableMap<String, FoodSuggestionPortion>
    ) {
        val sortedByOrder = portions.sortedWith(compareBy<FoodPortionEntity> { it.foodId }.thenBy { it.sortOrder })
        for (portion in sortedByOrder) {
            if (target.containsKey(portion.foodId)) continue
            if (portion.gramWeight > 0.0 && portion.label.isNotBlank()) {
                target[portion.foodId] = FoodSuggestionPortion(
                    label = portion.label,
                    gramWeight = portion.gramWeight
                )
            }
        }
    }

    companion object {
        private const val FREQUENT_LOOKBACK_DAYS = 90L
        private const val FREQUENT_FOODS_LIMIT = 60
        private const val CUSTOM_FOODS_LIMIT = 100
        private const val USDA_PER_GAP_LIMIT = 50
        private const val CHUNK_SIZE = 500
        private const val SOURCE_CUSTOM = "CUSTOM"
        private const val KEY_ENERGY_KCAL = "energy_kcal"
        private val USDA_SOURCES = setOf("USDA_FOUNDATION", "USDA_SR_LEGACY")
    }
}

object PdfObservationsGatherer {

    fun accumulateRangeWorkoutSets(
        sessions: List<com.example.workoutlog.data.WorkoutSessionWithExercises>,
        windowEndEpochDay: Long,
        rangeSetTotals: MutableMap<String, com.example.progress.domain.LoggedExerciseSets>
    ): Int {
        var count = 0
        for (s in sessions) if (s.session.date <= windowEndEpochDay) {
            count++
            for (ex in s.exercises) if (ex.sets.isNotEmpty()) {
                val prev = rangeSetTotals[ex.exercise.exerciseKey]
                rangeSetTotals[ex.exercise.exerciseKey] = com.example.progress.domain.LoggedExerciseSets(
                    ex.exercise.exerciseKey,
                    ex.exercise.exerciseName,
                    (prev?.setCount ?: 0) + ex.sets.size
                )
            }
        }
        return count
    }

    suspend fun gatherOrNull(
        isCompletelyEmpty: Boolean,
        range: ExportDateRange,
        today: LocalDate,
        loggedNutritionDays: Int,
        loggedNutritionEpochDays: List<Long>,
        avgDailyCalories: Double,
        hasConfiguredCalorieTarget: Boolean,
        baseCalorieTargetKcal: Double?,
        effectiveProfile: EffectiveProfile,
        referenceData: ReferenceValuesData?,
        storedTargets: TargetStorageData,
        macroResult: MacroCalculationResult,
        nutrientsForAggregation: List<NutrientEntity>,
        nutrientObsStatsByKey: Map<String, PdfNutrientObsData>,
        workoutSessionCountInRange: Int,
        rangeSetTotals: Map<String, com.example.progress.domain.LoggedExerciseSets> = emptyMap(),
        musclesByKey: Map<String, List<com.example.progress.domain.ExerciseMuscleLink>> = emptyMap(),
        weightedSetsInRangeByRegion: Map<MuscleRegion, Double>? = null,
        weightUnit: WeightUnit,
        trackerEnergyEnabled: Boolean,
        workoutLogRepository: WorkoutLogRepository,
        weightEntryRepository: WeightEntryRepository?,
        trackerEnergyRepository: TrackerEnergyRepository?,
        healthConnectGateway: HealthConnectGateway?,
        textResolver: PdfObservationTextResolver,
        foodSuggestionSource: FoodSuggestionSource,
        weightTrendComputer: WeightTrendComputer = WeightTrendCalculator
    ): PdfObservationsSection? {
        if (isCompletelyEmpty) return null
        return try {
            currentCoroutineContext().ensureActive()
            val todayEpochDay = today.toEpochDay()
            val resolutionCalorieTarget =
                baseCalorieTargetKcal ?: NutritionTargets.DEFAULT_CALORIE_TARGET

            val nutrientStats = ArrayList<ObservationNutrientStats>(nutrientsForAggregation.size)
            val nonSupplementUls = HashMap<String, Double>()
            for (entity in nutrientsForAggregation) {
                val resolved = resolveEffectiveNutrientTarget(
                    key = entity.key,
                    storedTargets = storedTargets,
                    referenceData = referenceData,
                    sex = effectiveProfile.sex,
                    ageYears = effectiveProfile.ageYears,
                    weightKg = effectiveProfile.weightKg,
                    effectiveCalorieTarget = resolutionCalorieTarget,
                    macroResult = macroResult
                )
                val maxVal = resolved.max
                if (maxVal != null && maxVal > 0.0 && resolved.ulScope != "supplement_only") {
                    nonSupplementUls[entity.key] = maxVal
                }
                val refType = when {
                    referenceData?.aminoAcidRdaMgPerKg?.containsKey(entity.key) == true -> "RDA"
                    else -> referenceData?.nutrients?.get(entity.key)?.type?.takeIf { it != "none" }
                }
                val obs = nutrientObsStatsByKey[entity.key]
                nutrientStats.add(
                    ObservationNutrientStats(
                        key = entity.key,
                        name = entity.name,
                        unit = entity.unit,
                        displayOrder = entity.displayOrder,
                        hasData = entity.hasData,
                        referenceType = refType,
                        totalIntakeAmount = obs?.sumAmount ?: 0.0,
                        completeDays = obs?.completeDays ?: 0,
                        daysOverMax = obs?.daysOverMax ?: 0,
                        supplementTotalAmount = obs?.supplementSumAmount ?: 0.0,
                        supplementReportedDays = obs?.supplementReportedDays ?: 0,
                        supplementDaysOverMax = obs?.supplementDaysOverMax ?: 0,
                        resolvedTarget = resolved
                    )
                )
            }

            currentCoroutineContext().ensureActive()
            val firstWorkoutDay = workoutLogRepository.getEarliestSessionEpochDay()
            val resolvedWeightedSets = weightedSetsInRangeByRegion ?: run {
                val windowEnd = minOf(range.endEpochDay, todayEpochDay)
                if (range.startEpochDay <= windowEnd && rangeSetTotals.isNotEmpty()) {
                    com.example.progress.domain.WeeklyMuscleVolumeCalculator.compute(
                        com.example.progress.domain.WeeklyVolumeWindow(range.startEpochDay, windowEnd),
                        rangeSetTotals.values.toList(),
                        musclesByKey
                    ).regionVolumes.associate { it.region to it.weightedSets }
                } else emptyMap()
            }
            val workoutsInput = ObservationWorkoutsInput(
                rangeStartEpochDay = range.startEpochDay,
                rangeEndEpochDay = range.endEpochDay,
                todayEpochDay = todayEpochDay,
                firstLoggedWorkoutEpochDay = firstWorkoutDay,
                sessionCount = workoutSessionCountInRange,
                weightedSetsByRegion = resolvedWeightedSets
            )

            val distinctLoggedDays = loggedNutritionEpochDays.distinct()
            val completedLoggedDaysCount = distinctLoggedDays.count { it < todayEpochDay }
            val trackerPermitted = if (trackerEnergyEnabled && trackerEnergyRepository != null && healthConnectGateway != null) {
                currentCoroutineContext().ensureActive()
                val available = healthConnectGateway.getAvailability() == HealthConnectAvailability.AVAILABLE
                available && healthConnectGateway.activeCaloriesPermission() in healthConnectGateway.getGrantedPermissions()
            } else {
                false
            }
            val trackerSummary = if (
                trackerPermitted &&
                trackerEnergyRepository != null &&
                completedLoggedDaysCount >= PdfObservationsEngine.MIN_TRACKER_DAYS
            ) {
                PdfObservationsEngine.collectCompletedDaysTrackerEnergy(
                    loggedEpochDaysInRange = distinctLoggedDays,
                    todayEpochDay = todayEpochDay
                ) { epochDay ->
                    currentCoroutineContext().ensureActive()
                    trackerEnergyRepository.activeKcalForDay(epochDay)
                }
            } else {
                null
            }

            currentCoroutineContext().ensureActive()
            val weightPoints = weightEntryRepository
                ?.getAllAscSync()
                .orEmpty()
                .asSequence()
                .filter { it.date <= range.endEpochDay }
                .map { WeightPoint(epochDay = it.date, weightKg = it.weightKg) }
                .toList()

            val input = PdfObservationsInput(
                isCompletelyEmpty = isCompletelyEmpty,
                rangeStartEpochDay = range.startEpochDay,
                rangeEndEpochDay = range.endEpochDay,
                loggedNutritionDays = loggedNutritionDays,
                avgDailyCalories = avgDailyCalories,
                hasConfiguredCalorieTarget = hasConfiguredCalorieTarget,
                baseCalorieTargetKcal = baseCalorieTargetKcal,
                nutrientStats = nutrientStats,
                referenceData = referenceData,
                nonSupplementUlByNutrientKey = nonSupplementUls,
                workouts = workoutsInput,
                trackerEnergySummary = trackerSummary,
                trackerEnergyEnabledAndPermitted = trackerPermitted,
                completedLoggedDaysCount = completedLoggedDaysCount,
                allWeightPointsUpToRangeEnd = weightPoints,
                weightUnit = weightUnit
            )

            PdfObservationsEngine.build(
                input = input,
                textResolver = textResolver,
                foodSuggestionSource = foodSuggestionSource,
                weightTrendComputer = weightTrendComputer
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
