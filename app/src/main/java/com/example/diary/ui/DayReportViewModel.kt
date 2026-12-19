package com.example.diary.ui

import com.example.util.PinnedLocaleFormatters
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.data.NutritionTargets
import com.example.diary.domain.FoodNutrientContribution
import com.example.diary.domain.SupplementUlResult
import com.example.diary.domain.aggregateDayMacros
import com.example.diary.domain.aggregateDayNutrients
import com.example.diary.domain.calculateSupplementSubtotal
import com.example.diary.domain.evaluateSupplementUl
import com.example.energy.data.NoOpTrackerEnergyRepository
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.energy.domain.DiaryEnergyStatus
import com.example.energy.domain.DiaryEnergyUi
import com.example.energy.domain.buildDiaryEnergy
import com.example.foods.data.FoodsRepository
import com.example.foods.domain.SaltEquivalent
import com.example.foods.domain.ServingCalculator
import com.example.hydration.domain.HydrationState
import com.example.hydration.domain.HydrationUseCase
import com.example.safety.data.NoOpSafetyNotesRepository
import com.example.safety.data.SafetyNotesRepository
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesEngine
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.resolveEffectiveProfile
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.NutrientEvaluation
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.TargetStorageData
import com.example.targets.domain.RadarAxis
import com.example.targets.domain.RadarAxisState
import com.example.targets.domain.RadarChartData
import com.example.targets.domain.calculateMacroTargets
import com.example.targets.domain.classifyRadarAxisState
import com.example.targets.domain.evaluateNutrient
import com.example.targets.domain.resolveEffectiveNutrientTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DayReportNutrientUi(
    val nutrientKey: String,
    val name: String,
    val unit: String,
    val group: String,
    val displayOrder: Int,
    val totalAmount: Double,
    val reportingEntriesCount: Int,
    val totalAvailableEntriesCount: Int,
    val isHighlighted: Boolean,
    val target: Double?,
    val max: Double?,
    val ulName: String?,
    val ulScope: String?,
    val isDefaultMax: Boolean,
    val evaluation: NutrientEvaluation,
    val supplementSubtotal: Double = 0.0,
    val supplementUlEvaluation: SupplementUlResult? = null,
    val contributions: List<FoodNutrientContribution>,
    val noDataFoodNames: List<String>,
    val saltEquivalentGrams: Double? = null
)

data class DayReportCategoryUi(
    val group: String,
    val nutrients: List<DayReportNutrientUi>
)

data class DayReportUiState(
    val formattedDate: String = "",
    val totalCalories: Double = 0.0,
    val calorieTarget: Double = NutritionTargets.DEFAULT_CALORIE_TARGET,
    val totalProtein: Double = 0.0,
    val proteinTarget: Double = 0.0,
    val totalCarbs: Double = 0.0,
    val carbsTarget: Double = 0.0,
    val totalFat: Double = 0.0,
    val fatTarget: Double = 0.0,
    val categories: List<DayReportCategoryUi> = emptyList(),
    val totalAvailableEntriesCount: Int = 0,
    val orphanEntriesCount: Int = 0,
    val radarChartData: RadarChartData = RadarChartData.NotEnoughAxes,
    val isLoading: Boolean = true,
    val isEmpty: Boolean = true,
    val energy: DiaryEnergyUi? = null,
    val safetyEvaluation: SafetyNotesEngine.DaySafetyEvaluation? = null,
    val safetyAdviceCodes: Map<SafetyAdviceCode, String> = emptyMap(),
    val safetyFoodNamesById: Map<String, String> = emptyMap(),
    val hydrationState: HydrationState = HydrationState.Disabled
)

class DayReportViewModel(
    savedStateHandle: SavedStateHandle,
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val appSettings: AppSettings,
    private val referenceValuesRepository: ReferenceValuesRepository,
    private val nutrientTargetsRepository: NutrientTargetsRepository,
    private val trackerEnergyRepository: TrackerEnergyRepository = NoOpTrackerEnergyRepository,
    private val safetyNotesRepository: SafetyNotesRepository = NoOpSafetyNotesRepository,
    private val hydrationUseCase: HydrationUseCase? = null
) : ViewModel() {

    private val epochDay: Long = savedStateHandle.get<String>("epochDay")?.toLongOrNull()
        ?: LocalDate.now().toEpochDay()
    private val selectedDate: LocalDate = LocalDate.ofEpochDay(epochDay)

    private val _trackerResult = MutableStateFlow<TrackerEnergyResult>(TrackerEnergyResult.Disabled)
    private val _refreshSignal = MutableStateFlow(0L)

    init {
        viewModelScope.launch {
            combine(
                appSettings.trackerEnergyEnabled,
                flowOf(epochDay),
                _refreshSignal
            ) { enabled, day, _ -> enabled to day }
                .collectLatest { (enabled, day) ->
                    if (!enabled) {
                        _trackerResult.value = TrackerEnergyResult.Disabled
                    } else {
                        _trackerResult.value = try {
                            trackerEnergyRepository.activeKcalForDay(day)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            TrackerEnergyResult.Error
                        }
                    }
                }
        }
    }

    fun onScreenResumed() {
        _refreshSignal.value += 1
    }

    private val baseReportState: Flow<DayReportUiState> = combine(
        diaryRepository.getEntriesForDate(selectedDate.toEpochDay()),
        appSettings.calorieTargetKcal,
        appSettings.profileSaved,
        appSettings.profileSettings,
        nutrientTargetsRepository.targetStorageData,
        appSettings.safetyConditionMode,
        appSettings.appLanguage
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val entries = args[0] as List<DiaryEntryEntity>
        val customCalorieTarget = args[1] as Double?
        val profileSaved = args[2] as Boolean
        val profileSettings = args[3] as ProfileSettings
        val targetData = args[4] as TargetStorageData
        val safetyConditionMode = args[5] as Boolean

        val effectiveCalorieTarget = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET
        val effectiveProfile = resolveEffectiveProfile(profileSettings, profileSaved)
        val refData = referenceValuesRepository.getReferenceValues()
        val catalog = referenceValuesRepository.getNutrientCatalog()
        val catalogMap = catalog.associateBy { it.key }

        val macroResult = calculateMacroTargets(
            calorieTarget = effectiveCalorieTarget,
            sex = effectiveProfile.sex,
            ageYears = effectiveProfile.ageYears,
            weightKg = effectiveProfile.weightKg,
            macroSettings = targetData.macro,
            referenceData = refData
        )

        val visibleHighlightedKeys = targetData.highlighted.filter { key ->
            targetData.nutrients[key]?.visible != false
        }

        if (entries.isEmpty()) {
            val radarData = if (visibleHighlightedKeys.size < 3) {
                RadarChartData.NotEnoughAxes
            } else {
                val emptyAxes = visibleHighlightedKeys.map { key ->
                    val cat = catalogMap[key]
                    val resolved = resolveEffectiveNutrientTarget(
                        key = key,
                        storedTargets = targetData,
                        referenceData = refData,
                        sex = effectiveProfile.sex,
                        ageYears = effectiveProfile.ageYears,
                        weightKg = effectiveProfile.weightKg,
                        effectiveCalorieTarget = effectiveCalorieTarget,
                        macroResult = macroResult
                    )
                    RadarAxis(
                        key = key,
                        name = cat?.name ?: key,
                        percentOfTarget = null,
                        rawAmount = 0.0,
                        targetAmount = resolved.target,
                        unit = cat?.unit ?: "",
                        state = if (resolved.target == null || resolved.target <= 0.0) {
                            RadarAxisState.NO_TARGET
                        } else {
                            RadarAxisState.VALUE
                        },
                        isCdrr = resolved.isCdrr,
                        maxAmount = resolved.max
                    )
                }
                RadarChartData.EmptyDay(emptyAxes)
            }

            return@combine DayReportUiState(
                formattedDate = formatDate(selectedDate),
                calorieTarget = effectiveCalorieTarget,
                proteinTarget = macroResult.proteinGrams,
                carbsTarget = macroResult.carbsGrams,
                fatTarget = macroResult.fatGrams,
                radarChartData = radarData,
                isLoading = false,
                isEmpty = true
            )
        }

        val foodIds = entries.map { it.foodId }.distinct()
        val existingFoods = foodsRepository.getFoodsByIds(foodIds)
        val macroMap = foodsRepository.getMacrosForFoodIds(foodIds)
        val amountsByFood = foodsRepository.getNutrientsForFoodIds(foodIds)
        val reportableNutrients = foodsRepository.getAllReportableNutrients()
        val supplementFoodIds = foodsRepository.getSupplementFoodIds(foodIds)
        val safetyTagsByFood = foodsRepository.getSafetyTagsForFoodIds(foodIds)

        val dayMacros = aggregateDayMacros(entries, macroMap)
        val sumCalories = dayMacros.caloriesKcal
        val sumProtein = dayMacros.proteinG
        val sumCarbs = dayMacros.carbsG
        val sumFat = dayMacros.fatG

        val aggregateResult = aggregateDayNutrients(
            entries = entries,
            existingFoods = existingFoods,
            amountsByFood = amountsByFood,
            nutrients = reportableNutrients,
            supplementFoodIds = supplementFoodIds
        )

        val aggregatedByKey = aggregateResult.categories.flatMap { it.nutrients }.associateBy { it.nutrientKey }

        val radarData = if (visibleHighlightedKeys.size < 3) {
            RadarChartData.NotEnoughAxes
        } else {
            val readyAxes = visibleHighlightedKeys.map { key ->
                val cat = catalogMap[key]
                val resolved = resolveEffectiveNutrientTarget(
                    key = key,
                    storedTargets = targetData,
                    referenceData = refData,
                    sex = effectiveProfile.sex,
                    ageYears = effectiveProfile.ageYears,
                    weightKg = effectiveProfile.weightKg,
                    effectiveCalorieTarget = effectiveCalorieTarget,
                    macroResult = macroResult
                )
                val isMacro = key in listOf("energy_kcal", "protein_g", "carbs_g", "fat_g")
                val totalAmount = when (key) {
                    "energy_kcal" -> sumCalories
                    "protein_g" -> sumProtein
                    "carbs_g" -> sumCarbs
                    "fat_g" -> sumFat
                    else -> aggregatedByKey[key]?.totalAmount ?: 0.0
                }
                val reportingCount = if (isMacro) entries.size else (aggregatedByKey[key]?.reportingEntriesCount ?: 0)
                val totalEntriesCount = entries.size
                val maxIsSupplementOnly = resolved.isDefaultMax && resolved.ulScope == "supplement_only"

                val state = classifyRadarAxisState(
                    target = resolved.target,
                    reportingCount = reportingCount,
                    totalEntriesCount = totalEntriesCount,
                    totalAmount = totalAmount,
                    max = resolved.max,
                    maxIsSupplementOnly = maxIsSupplementOnly
                )

                val percent = if (resolved.target != null && resolved.target > 0.0) {
                    (totalAmount / resolved.target) * 100.0
                } else null

                RadarAxis(
                    key = key,
                    name = cat?.name ?: key,
                    percentOfTarget = percent,
                    rawAmount = totalAmount,
                    targetAmount = resolved.target,
                    unit = cat?.unit ?: "",
                    state = state,
                    isCdrr = resolved.isCdrr,
                    maxAmount = resolved.max
                )
            }
            RadarChartData.Ready(readyAxes)
        }

        val categoryUiList = mutableListOf<DayReportCategoryUi>()

        for (category in aggregateResult.categories) {
            val visibleNutrients = category.nutrients.mapNotNull { nutrient ->
                val key = nutrient.nutrientKey
                val setting = targetData.nutrients[key] ?: NutrientTargetSetting(key = key)
                if (!setting.visible) {
                    return@mapNotNull null
                }

                val resolved = resolveEffectiveNutrientTarget(
                    key = key,
                    storedTargets = targetData,
                    referenceData = refData,
                    sex = effectiveProfile.sex,
                    ageYears = effectiveProfile.ageYears,
                    weightKg = effectiveProfile.weightKg,
                    effectiveCalorieTarget = effectiveCalorieTarget,
                    macroResult = macroResult
                )

                val isDefaultMax = resolved.isDefaultMax
                val maxIsSupplementOnly = isDefaultMax && resolved.ulScope == "supplement_only"
                val isPartialCoverage = nutrient.reportingEntriesCount < nutrient.totalAvailableEntriesCount

                val eval = evaluateNutrient(
                    total = nutrient.totalAmount,
                    target = resolved.target,
                    max = resolved.max,
                    maxIsSupplementOnly = maxIsSupplementOnly,
                    partialCoverage = isPartialCoverage
                )

                val isHighlighted = targetData.highlighted.contains(key)
                val supplementSubtotal = calculateSupplementSubtotal(nutrient.contributions, supplementFoodIds)
                val suppEval = evaluateSupplementUl(
                    nutrientKey = key,
                    supplementSubtotal = supplementSubtotal,
                    ulAmount = resolved.max,
                    ulScope = resolved.ulScope,
                    isDefaultMax = isDefaultMax
                )

                DayReportNutrientUi(
                    nutrientKey = key,
                    name = nutrient.name,
                    unit = nutrient.unit,
                    group = nutrient.group,
                    displayOrder = nutrient.displayOrder,
                    totalAmount = nutrient.totalAmount,
                    reportingEntriesCount = nutrient.reportingEntriesCount,
                    totalAvailableEntriesCount = nutrient.totalAvailableEntriesCount,
                    isHighlighted = isHighlighted,
                    target = resolved.target,
                    max = resolved.max,
                    ulName = resolved.ulName,
                    ulScope = resolved.ulScope,
                    isDefaultMax = isDefaultMax,
                    evaluation = eval,
                    supplementSubtotal = supplementSubtotal,
                    supplementUlEvaluation = suppEval,
                    contributions = nutrient.contributions,
                    noDataFoodNames = nutrient.noDataFoodNames,
                    saltEquivalentGrams = if (key == "sodium_mg" && nutrient.reportingEntriesCount > 0) {
                        SaltEquivalent.saltGramsFromSodiumMg(nutrient.totalAmount)
                    } else {
                        null
                    }
                )
            }

            if (visibleNutrients.isNotEmpty()) {
                val sortedNutrients = visibleNutrients.sortedWith(
                    compareByDescending<DayReportNutrientUi> { it.isHighlighted }
                        .thenBy { it.displayOrder }
                )
                categoryUiList.add(
                    DayReportCategoryUi(
                        group = category.group,
                        nutrients = sortedNutrients
                    )
                )
            }
        }

        val safetyDoc = safetyNotesRepository.getSafetyNotesForCurrentLocale()
        val safetyEvaluation = if (
            safetyDoc !== SafetyNotesDocument.EMPTY &&
            (safetyDoc.nutrients.isNotEmpty() || safetyDoc.ingredients.isNotEmpty())
        ) {
            val amountsGrouped = amountsByFood.groupBy { it.foodId }
            val safetyInputs = entries.mapNotNull { entry ->
                if (!existingFoods.containsKey(entry.foodId)) return@mapNotNull null
                val scaledAmounts = linkedMapOf<String, Double?>()
                amountsGrouped[entry.foodId]?.forEach { item ->
                    item.amountPer100g?.let { per100g ->
                        scaledAmounts[item.nutrientKey] = ServingCalculator.nutrientAmount(per100g, entry.grams)
                    }
                }
                SafetyNotesEngine.SafetyFoodInput(
                    entryId = entry.id,
                    foodId = entry.foodId,
                    mealType = MealType.fromName(entry.meal),
                    isSupplement = entry.foodId in supplementFoodIds,
                    nutrientAmounts = scaledAmounts,
                    ingredientTagIds = safetyTagsByFood[entry.foodId] ?: emptySet()
                )
            }
            SafetyNotesEngine.evaluateDay(
                entries = safetyInputs,
                conditionModeEnabled = safetyConditionMode,
                sex = effectiveProfile.sex,
                ageYears = effectiveProfile.ageYears,
                referenceData = refData,
                safetyDocument = safetyDoc
            )
        } else {
            null
        }

        DayReportUiState(
            formattedDate = formatDate(selectedDate),
            totalCalories = sumCalories,
            calorieTarget = effectiveCalorieTarget,
            totalProtein = sumProtein,
            proteinTarget = macroResult.proteinGrams,
            totalCarbs = sumCarbs,
            carbsTarget = macroResult.carbsGrams,
            totalFat = sumFat,
            fatTarget = macroResult.fatGrams,
            categories = categoryUiList,
            totalAvailableEntriesCount = aggregateResult.totalAvailableEntriesCount,
            orphanEntriesCount = aggregateResult.orphanEntriesCount,
            radarChartData = radarData,
            isLoading = false,
            isEmpty = false,
            safetyEvaluation = safetyEvaluation,
            safetyAdviceCodes = safetyDoc.adviceCodes,
            safetyFoodNamesById = existingFoods.mapValues { it.value.description }
        )
    }

    val uiState: StateFlow<DayReportUiState> = combine(
        baseReportState,
        _trackerResult,
        appSettings.trackerEnergyMode,
        appSettings.trackerEnergyEnabled,
        appSettings.calorieTargetKcal,
        appSettings.profileSaved,
        appSettings.profileSettings,
        hydrationUseCase?.observeHydration(selectedDate.toEpochDay()) ?: flowOf(HydrationState.Disabled)
    ) { args: Array<Any?> ->
        val report = args[0] as DayReportUiState
        val trackerResult = args[1] as TrackerEnergyResult
        val trackerMode = args[2] as TrackerEnergyMode
        val trackerEnabled = args[3] as Boolean
        val customCalorieTarget = args[4] as Double?
        val profileSaved = args[5] as Boolean
        val profileSettings = args[6] as ProfileSettings
        val hydration = args[7] as HydrationState

        val reportWithHydration = if (report.isLoading) {
            report.copy(hydrationState = HydrationState.Disabled)
        } else {
            report.copy(hydrationState = hydration)
        }

        if (reportWithHydration.isLoading || reportWithHydration.isEmpty || !trackerEnabled) {
            reportWithHydration.copy(energy = null)
        } else {
            val energyUi = buildDiaryEnergy(
                enabled = trackerEnabled,
                mode = trackerMode,
                trackerResult = trackerResult,
                consumedKcal = reportWithHydration.totalCalories,
                configuredTargetKcal = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET,
                profile = profileSettings.toProfileData(),
                profileSaved = profileSaved
            )
            val exposed = if (energyUi.status == DiaryEnergyStatus.OFF) null else energyUi
            reportWithHydration.copy(energy = exposed)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DayReportUiState(
            formattedDate = formatDate(selectedDate),
            isLoading = true
        )
    )

    private fun formatDate(date: LocalDate): String {
        val formatter = PinnedLocaleFormatters.dateOfPattern("EEEE, MMMM d, yyyy")
        return date.format(formatter)
    }
}
