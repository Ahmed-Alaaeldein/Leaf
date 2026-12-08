package com.example.export.domain

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.customfoods.data.CustomFoodEntity
import com.example.customfoods.data.CustomFoodPortionEntity
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.domain.CustomFoodDraft
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.domain.FoodCountTuple
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.data.UsdaNutrientSuggestionRow
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.recipes.data.LoadedRecipe
import com.example.recipes.data.RecipeDraft
import com.example.recipes.data.RecipeRepository
import com.example.recipes.data.SaveRecipeResult
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightUnit
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workouts.data.ExerciseListItem
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.data.ExerciseMuscleEntity
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.data.FilterOption
import com.example.workouts.data.ImportReport
import com.example.workouts.data.SourceFilterOption
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class PdfObservationsGathererTest {

    private val today = LocalDate.of(2026, 4, 20)
    private val todayEpoch = today.toEpochDay()
    private val fixedClock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)

    private val testResolver = object : PdfObservationTextResolver {
        override fun sectionTitle() = PdfReportConstants.SECTION_OBSERVATIONS
        override fun nutritionHeading() = "Nutrition"
        override fun workoutsHeading() = "Workout balance"
        override fun energyWeightHeading() = "Energy and weight"
        override fun disclaimer() = "Informational summary only."
        override fun nutritionNotEnough(minDays: Int) = "Need $minDays logged days."
        override fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String) = "No gaps < $thresholdPercent% over $dayCountText."
        override fun nutritionAllIncomplete(completePercent: Int) = "All incomplete < $completePercent%."
        override fun incompleteNutrientsLine(count: Int, completePercent: Int) = "$count incomplete < $completePercent%."
        override fun gapItem(nutrientName: String, avgText: String, percentOfTarget: Int, targetText: String, completeDaysText: String) =
            "$nutrientName averaged $avgText ($percentOfTarget% of $targetText; $completeDaysText)."
        override fun suggestionsLine(nutrientName: String, formattedSuggestions: String) = "Foods for $nutrientName: $formattedSuggestions."
        override fun suggestionEntry(foodName: String, portionText: String) = "$foodName ($portionText)"
        override fun fallback100gLabel() = "100 g"
        override fun ulOverallAlert(nutrientName: String, daysOverText: String, avgText: String, limitText: String) = "$nutrientName > $limitText."
        override fun ulSupplementAlert(nutrientName: String, daysOverText: String, avgText: String, limitText: String) = "Supp $nutrientName > $limitText."
        override fun cdrrAlert(nutrientName: String, daysOverText: String, avgText: String, levelText: String) = "$nutrientName > CDRR $levelText."
        override fun dayCount(days: Int) = "$days days"
        override fun entryCount(entries: Int) = "$entries entries"
        override fun sessionCount(sessions: Int) = "$sessions sessions"
        override fun workoutsNotEnough(minDays: Int, minSessions: Int) = "Need $minDays days and $minSessions sessions."
        override fun workoutsUnderThreshold(dayCountText: String, sessionCountText: String, thresholdSetsText: String, regionsList: String) =
            "Under $thresholdSetsText in $dayCountText ($sessionCountText): $regionsList."
        override fun workoutsBalanced(dayCountText: String, sessionCountText: String, thresholdSetsText: String) = "Balanced."
        override fun workoutsAllUnder(dayCountText: String, sessionCountText: String, thresholdSetsText: String) = "All under."
        override fun workoutRegionStat(regionLabel: String, weeklySetsText: String) = "$regionLabel ($weeklySetsText/wk)"
        override fun regionLabel(region: MuscleRegion) = region.pdfLabel()
        override fun weightUnitLabel(unit: WeightUnit) = if (unit == WeightUnit.LB) "lb" else "kg"
        override fun energyWeightNotEnough() = "Not enough data."
        override fun energyIntakeVsTarget(avgKcalText: String, dayCountText: String, targetKcalText: String, diffKcalText: String) =
            "Intake $avgKcalText vs $targetKcalText ($diffKcalText) over $dayCountText."
        override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String) = "Intake $avgKcalText no target."
        override fun trackerEnergy(avgKcalText: String, validDays: Int, totalCompletedLoggedDays: Int) =
            "Tracker $avgKcalText kcal across $validDays/$totalCompletedLoggedDays completed days."
        override fun trackerEnergyUnavailable(completedLoggedDays: Int) = "Tracker unavailable ($completedLoggedDays)."
        override fun weightTrendNoRate(deltaText: String, unitText: String, entriesCountText: String, spanDaysText: String) =
            "Weight $deltaText $unitText ($entriesCountText, $spanDaysText)."
        override fun weightTrendWithRate(deltaText: String, unitText: String, entriesCountText: String, spanDaysText: String, weeklyRateText: String) =
            "Weight $deltaText $unitText ($entriesCountText, $spanDaysText, $weeklyRateText/wk)."
    }

    private fun fakeDiaryRepo(entries: List<DiaryEntryEntity>, frequent: List<FoodCountTuple> = emptyList()) = object : DiaryRepository {
        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> = flowOf(emptyList())
        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity) = 0L
        override suspend fun updateEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntryById(id: Long) {}
        override suspend fun countEntriesForFood(foodId: String) = 0
        override suspend fun getEntriesInRange(startEpochDay: Long, endEpochDay: Long) =
            entries.filter { it.date in startEpochDay..endEpochDay }
        override suspend fun getFrequentFoodCountsSync(minEpochDay: Long, maxEpochDay: Long, limit: Int) =
            frequent.take(limit)
    }

    private fun fakeFoodsRepo(
        foods: Map<String, FoodEntity>,
        macros: Map<String, FoodMacros>,
        nutrients: List<FoodNutrientAmount>,
        portions: List<FoodPortionEntity> = emptyList(),
        usdaRowsByKey: Map<String, List<UsdaNutrientSuggestionRow>> = emptyMap(),
        onUsdaQuery: (String, Set<String>) -> Unit = { _, _ -> }
    ) = object : FoodsRepository {
        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts() = flowOf(emptyList<com.example.foods.domain.FoodSourceCount>())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(foods[id])
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(portions.filter { it.foodId == foodId })
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>) = macros.filterKeys { it in foodIds }
        override suspend fun getFoodsByIds(foodIds: List<String>) = foods.filterKeys { it in foodIds }
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>) = nutrients.filter { it.foodId in foodIds }
        override suspend fun getAllReportableNutrients() = listOf(NutrientEntity("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 1, true, null))
        override suspend fun getPortionsForFoodIds(foodIds: List<String>) = portions.filter { it.foodId in foodIds }
        override suspend fun getTopUsdaSuggestionRows(nutrientKey: String, eligibleCategories: Set<String>, limit: Int): List<UsdaNutrientSuggestionRow> {
            onUsdaQuery(nutrientKey, eligibleCategories)
            return usdaRowsByKey[nutrientKey].orEmpty().take(limit)
        }
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private fun fakeSettings(baseCalorieTarget: Double?, trackerEnabled: Boolean): AppSettings = object : AppSettings {
        override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings = MutableStateFlow(ProfileSettings(sex = Sex.MALE, ageYears = 30, weightKg = 75.0))
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync() = true
        override val calorieTargetKcal = MutableStateFlow(baseCalorieTarget)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode = MutableStateFlow(WorkoutsTabMode.WORKOUT)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled = MutableStateFlow(false)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
        override val trackerEnergyEnabled = MutableStateFlow(trackerEnabled)
        override val trackerEnergyMode = MutableStateFlow(TrackerEnergyMode.DYNAMIC_BUDGET)
    }

    private fun emptyWorkoutRepo() = object : WorkoutLogRepository {
        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> = flowOf(null)
        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? = null
        override suspend fun addExerciseToDay(date: Long, exerciseKey: String, exerciseName: String, planSets: Int?, planReps: Int?, planWeightKg: Double?, planDurationSeconds: Int?) = null
        override suspend fun updateExercisePlan(exerciseId: Long, planSets: Int?, planReps: Int?, planWeightKg: Double?, planDurationSeconds: Int?) {}
        override suspend fun deleteExercise(exerciseId: Long) {}
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun setSessionNote(sessionId: Long, note: String?) {}
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) {}
        override suspend fun deleteWorkout(date: Long) {}
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long): PreviousSessionSummary? = null
    }

    private fun emptyExerciseRepo() = object : ExerciseRepository {
        override fun getExercisesFiltered(query: String, source: String, muscle: String, equipment: String, regionMuscles: List<String>, includeSecondary: Boolean): Flow<List<ExerciseListItem>> = flowOf(emptyList())
        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = flowOf(emptyList())
        override suspend fun getSourceCountsList() = emptyList<SourceFilterOption>()
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = null
        override suspend fun getMusclesForExercise(key: String) = emptyList<ExerciseMuscleEntity>()
        override suspend fun getMediaForExercise(key: String) = emptyList<ExerciseMediaEntity>()
        override suspend fun getPackMeta(source: String) = null
        override suspend fun getExerciseCount() = 0
        override suspend fun importAllPacks() = emptyList<ImportReport>()
    }

    private fun fakeRefRepo() = object : ReferenceValuesRepository {
        override fun getReferenceValues() = ReferenceValuesData(
            nutrients = mapOf(
                "vitamin_c_mg" to ReferenceNutrient("vitamin_c_mg", "RDA", mapOf("19-30" to 90.0), mapOf("19-30" to 75.0), mapOf("19-30" to 2000.0), mapOf("19-30" to 2000.0), "UL", null, "")
            )
        )
        override fun getNutrientCatalog() = listOf(NutrientCatalogItem("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", true, 1, null))
        override fun isReferenceDataAvailable() = true
    }

    private fun fakeTargetsRepo() = object : NutrientTargetsRepository {
        override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
        override fun saveTargetStorageData(data: TargetStorageData) {}
        override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
        override fun updateMacroSettings(settings: MacroTargetSettings) {}
        override fun updateHighlightedNutrients(keys: List<String>) {}
        override fun resetAllTargetsToDefaults() {}
    }

    @Test
    fun `failSoftOmitsObsOnSourceThrowAndRethrowsCancel`() = runBlocking {
        val entries = (0L..4L).map { offset ->
            DiaryEntryEntity(offset + 1, todayEpoch - offset, MealType.BREAKFAST.name, "f1", "Rice", 100.0, "g", 100.0)
        }
        val foods = mapOf("f1" to FoodEntity("f1", "Rice", "Cereal Grains and Pasta", "CUSTOM"))
        val macros = mapOf("f1" to FoodMacros(130.0, 2.5, 28.0, 0.3))
        val amounts = listOf(FoodNutrientAmount("f1", "vitamin_c_mg", 5.0))

        val throwingSource = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = throw IllegalStateException("boom")
            override suspend fun getTier3UsdaCandidates(gapKeys: List<String>, eligibleUsdaCategories: Set<String>) = emptyList<FoodSuggestionCandidate>()
        }
        val gatherer = ExportDataGatherer(
            diaryRepository = fakeDiaryRepo(entries),
            foodsRepository = fakeFoodsRepo(foods, macros, amounts),
            workoutLogRepository = emptyWorkoutRepo(),
            exerciseRepository = emptyExerciseRepo(),
            appSettings = fakeSettings(2000.0, false),
            referenceValuesRepository = fakeRefRepo(),
            nutrientTargetsRepository = fakeTargetsRepo(),
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            foodSuggestionSource = throwingSource,
            observationTextResolver = testResolver
        )
        val snapshot = gatherer.gatherPdfReportSnapshot(ExportDateRange(today.minusDays(6), today))
        assertEquals(5, snapshot.loggedNutritionDays)
        assertNull(snapshot.observations)

        val cancelingSource = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = throw CancellationException("cancel")
            override suspend fun getTier3UsdaCandidates(gapKeys: List<String>, eligibleUsdaCategories: Set<String>) = emptyList<FoodSuggestionCandidate>()
        }
        val cancelGatherer = ExportDataGatherer(
            diaryRepository = fakeDiaryRepo(entries),
            foodsRepository = fakeFoodsRepo(foods, macros, amounts),
            workoutLogRepository = emptyWorkoutRepo(),
            exerciseRepository = emptyExerciseRepo(),
            appSettings = fakeSettings(2000.0, false),
            referenceValuesRepository = fakeRefRepo(),
            nutrientTargetsRepository = fakeTargetsRepo(),
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            foodSuggestionSource = cancelingSource,
            observationTextResolver = testResolver
        )
        var cancelled = false
        try {
            cancelGatherer.gatherPdfReportSnapshot(ExportDateRange(today.minusDays(6), today))
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }

    @Test
    fun `gathererUsesBaseTargetCompletedTrackerAndWeight`() = runBlocking {
        val entries = (0L..4L).map { offset ->
            DiaryEntryEntity(offset + 1, todayEpoch - offset, MealType.BREAKFAST.name, "f1", "Oats", 100.0, "g", 100.0)
        }
        val foods = mapOf("f1" to FoodEntity("f1", "Oats", "Cereal Grains and Pasta", "CUSTOM"))
        val macros = mapOf("f1" to FoodMacros(1900.0, 60.0, 250.0, 50.0))
        val amounts = listOf(FoodNutrientAmount("f1", "vitamin_c_mg", 100.0))

        val queriedDays = mutableListOf<Long>()
        val trackerRepo = object : TrackerEnergyRepository {
            override suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean): TrackerEnergyResult {
                if (epochDay >= todayEpoch) throw AssertionError("Must not query today/future: $epochDay")
                queriedDays.add(epochDay)
                return TrackerEnergyResult.Value(600.0, Instant.EPOCH)
            }
        }
        val hcGateway = object : HealthConnectGateway {
            override fun stepsPermission() = "steps"
            override fun activeCaloriesPermission() = "active_kcal"
            override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> = throw UnsupportedOperationException()
            override fun createHealthConnectSettingsIntent(): Intent = throw UnsupportedOperationException()
            override suspend fun getAvailability() = HealthConnectAvailability.AVAILABLE
            override suspend fun getGrantedPermissions() = setOf("active_kcal")
            override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals = throw UnsupportedOperationException()
        }
        val weightRepo = object : WeightEntryRepository {
            override fun observeLatest(): Flow<WeightEntryEntity?> = flowOf(null)
            override fun observeAllAsc(): Flow<List<WeightEntryEntity>> = flowOf(emptyList())
            override fun observeAllDesc(): Flow<List<WeightEntryEntity>> = flowOf(emptyList())
            override suspend fun getAllAscSync() = listOf(
                WeightEntryEntity(1, todayEpoch - 20L, 80.0),
                WeightEntryEntity(2, todayEpoch - 10L, 79.0),
                WeightEntryEntity(3, todayEpoch, 78.0)
            )
            override suspend fun getById(id: Long) = null
            override suspend fun getByDate(epochDay: Long) = null
            override suspend fun getLatestSync() = null
            override suspend fun upsertByDate(date: Long, weightKg: Double, note: String?, createdAt: Long) = 0L
            override suspend fun updateWeightAndNote(id: Long, weightKg: Double, note: String?) = false
            override suspend fun restoreIfDateVacant(entry: WeightEntryEntity) = false
            override suspend fun deleteById(id: Long) {}
        }

        val gatherer = ExportDataGatherer(
            diaryRepository = fakeDiaryRepo(entries),
            foodsRepository = fakeFoodsRepo(foods, macros, amounts),
            workoutLogRepository = emptyWorkoutRepo(),
            exerciseRepository = emptyExerciseRepo(),
            appSettings = fakeSettings(baseCalorieTarget = 2200.0, trackerEnabled = true),
            referenceValuesRepository = fakeRefRepo(),
            nutrientTargetsRepository = fakeTargetsRepo(),
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            weightEntryRepository = weightRepo,
            trackerEnergyRepository = trackerRepo,
            healthConnectGateway = hcGateway,
            observationTextResolver = testResolver
        )
        val snapshot = gatherer.gatherPdfReportSnapshot(ExportDateRange(today.minusDays(20), today))
        val obs = snapshot.observations
        assertNotNull(obs)
        val ewText = obs!!.blocks[2].lines.joinToString("\n") { it.text }
        assertTrue(ewText.contains("2,200"))
        assertTrue(ewText.contains("600 kcal across 4/4"))
        assertTrue(ewText.contains("Weight -2.0 kg"))
        assertEquals(4, queriedDays.size)
        assertTrue(queriedDays.all { it < todayEpoch })
    }

    @Test
    fun `roomSourceSkipsTier3WhenTiers1And2Fill3`() = runBlocking {
        val frequentTuples = listOf(
            FoodCountTuple("u1", 10, 1L, 1L),
            FoodCountTuple("u2", 8, 1L, 2L)
        )
        val customFoods = listOf(CustomFoodEntity("custom_1", "Homemade Smoothie", "Custom", isSupplement = false))
        val foods = mapOf(
            "u1" to FoodEntity("u1", "Orange", "Fruits and Fruit Juices", "USDA_SR_LEGACY"),
            "u2" to FoodEntity("u2", "Bell Pepper", "Vegetables and Vegetable Products", "USDA_FOUNDATION"),
            "custom_1" to FoodEntity("custom_1", "Homemade Smoothie", "Custom", "CUSTOM")
        )
        val macros = mapOf(
            "u1" to FoodMacros(47.0, 0.9, 12.0, 0.1),
            "u2" to FoodMacros(31.0, 1.0, 6.0, 0.3),
            "custom_1" to FoodMacros(60.0, 2.0, 14.0, 0.2)
        )
        val nutrients = listOf(
            FoodNutrientAmount("u1", "vitamin_c_mg", 53.0),
            FoodNutrientAmount("u2", "vitamin_c_mg", 128.0),
            FoodNutrientAmount("custom_1", "vitamin_c_mg", 80.0)
        )
        val portions = listOf(
            FoodPortionEntity(1, "u1", "1 medium", 131.0, 0),
            FoodPortionEntity(2, "u2", "1 cup", 149.0, 0),
            FoodPortionEntity(3, "custom_1", "1 glass", 250.0, 0)
        )
        var tier3Queries = 0
        val foodsRepo = fakeFoodsRepo(foods, macros, nutrients, portions) { _, _ -> tier3Queries++ }
        val customRepo = object : CustomFoodsRepository {
            override fun getAllCustomFoods() = flowOf(emptyList<CustomFoodEntity>())
            override fun searchCustomFoods(query: String) = flowOf(emptyList<CustomFoodEntity>())
            override fun getCustomFoodById(id: String) = flowOf(null)
            override suspend fun getCustomFoodByIdDirect(id: String) = null
            override suspend fun getCustomFoodsByIds(ids: List<String>) = emptyMap<String, CustomFoodEntity>()
            override fun getPortions(foodId: String) = flowOf(emptyList<CustomFoodPortionEntity>())
            override suspend fun getPortionsDirect(foodId: String) = emptyList<CustomFoodPortionEntity>()
            override fun getNutrients(foodId: String) = flowOf(emptyList<com.example.customfoods.data.CustomFoodNutrientEntity>())
            override suspend fun getNutrientsDirect(foodId: String) = emptyList<com.example.customfoods.data.CustomFoodNutrientEntity>()
            override suspend fun getNutrientsForFoodIds(foodIds: List<String>) = emptyList<com.example.customfoods.data.CustomFoodNutrientEntity>()
            override suspend fun getMacrosForFoodIds(foodIds: List<String>) = emptyMap<String, FoodMacros>()
            override suspend fun getSupplementFoodIds(ids: List<String>) = emptySet<String>()
            override suspend fun getNonSupplementCustomFoodsSync(limit: Int) = customFoods
            override suspend fun saveCustomFood(draft: CustomFoodDraft, existingId: String?) = ""
            override suspend fun deleteCustomFood(id: String) {}
        }
        val recipeRepo = object : RecipeRepository {
            override suspend fun saveRecipe(draft: RecipeDraft, existingFoodId: String?) = SaveRecipeResult.RecipeNotFound
            override suspend fun loadRecipe(foodId: String): LoadedRecipe? = null
            override suspend fun deleteRecipe(foodId: String) = false
            override fun observeRecipeFoodIds() = flowOf(emptySet<String>())
        }

        val source = RoomFoodSuggestionSource(
            diaryRepository = fakeDiaryRepo(emptyList(), frequentTuples),
            foodsRepository = foodsRepo,
            customFoodsRepository = customRepo,
            recipeRepository = recipeRepo,
            rangeEndEpochDay = todayEpoch,
            ioDispatcher = Dispatchers.Unconfined
        )
        val picks = PdfFoodSuggestionsRanker.resolveForGaps(
            gaps = listOf(PdfFoodSuggestionsRanker.GapQueryTarget("vitamin_c_mg", 90.0)),
            nonSupplementUlByNutrientKey = emptyMap(),
            textResolver = testResolver,
            suggestionSource = source
        )
        assertEquals(3, picks["vitamin_c_mg"]?.size)
        assertEquals(0, tier3Queries)

        var capturedCategories: Set<String>? = null
        val usdaRepo = fakeFoodsRepo(
            foods = emptyMap(),
            macros = emptyMap(),
            nutrients = listOf(FoodNutrientAmount("u3", "vitamin_c_mg", 93.0)),
            portions = listOf(FoodPortionEntity(4, "u3", "1 kiwi", 75.0, 0)),
            usdaRowsByKey = mapOf("vitamin_c_mg" to listOf(UsdaNutrientSuggestionRow("u3", "Kiwi", "Fruits and Fruit Juices", "vitamin_c_mg", 93.0, 61.0)))
        ) { _, cats -> capturedCategories = cats }
        val fallbackSource = RoomFoodSuggestionSource(fakeDiaryRepo(emptyList()), usdaRepo, null, null, todayEpoch, Dispatchers.Unconfined)
        val fallbackPicks = PdfFoodSuggestionsRanker.resolveForGaps(
            gaps = listOf(PdfFoodSuggestionsRanker.GapQueryTarget("vitamin_c_mg", 90.0)),
            nonSupplementUlByNutrientKey = emptyMap(),
            textResolver = testResolver,
            suggestionSource = fallbackSource
        )
        assertEquals(1, fallbackPicks["vitamin_c_mg"]?.size)
        assertEquals(PdfFoodSuggestionsRanker.ELIGIBLE_USDA_CATEGORIES, capturedCategories)
    }
}
