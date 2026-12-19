package com.example.diary.ui

import com.example.util.PinnedLocaleFormatters
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.data.NutritionTargets
import com.example.diary.domain.CopyDayRequest
import com.example.diary.domain.CopyMealRequest
import com.example.diary.domain.CopyUndoSession
import com.example.energy.data.NoOpTrackerEnergyRepository
import com.example.energy.data.TrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.energy.domain.DiaryEnergyStatus
import com.example.energy.domain.DiaryEnergyUi
import com.example.energy.domain.buildDiaryEnergy
import com.example.foods.data.FoodsRepository
import com.example.foods.domain.ServingCalculator
import com.example.hydration.data.NoOpWaterLogRepository
import com.example.hydration.data.WaterLogEntity
import com.example.hydration.data.WaterLogRepository
import com.example.hydration.data.WaterLogValidation
import com.example.hydration.domain.HydrationState
import com.example.hydration.domain.HydrationUseCase
import com.example.safety.data.NoOpSafetyNotesRepository
import com.example.safety.data.SafetyNotesRepository
import com.example.safety.domain.SafetyCatalogMapping
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesEngine
import com.example.savedmeals.data.SavedMealItemEntity
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.TrackerEnergyMode
import com.example.settings.domain.calculateDailyTarget
import com.example.settings.domain.shouldShowEnergyMigrationPrompt
import com.example.settings.domain.resolveEffectiveProfile
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.TargetStorageData
import com.example.targets.domain.calculateMacroTargets
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DiaryEntryUiItem(
    val id: Long,
    val foodId: String,
    val foodName: String,
    val servingLabel: String,
    val servingAmount: Double,
    val grams: Double,
    val caloriesKcal: Double,
    val isAvailable: Boolean = true,
    val displayCalories: String = "",
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val isSupplement: Boolean = false,
    val safetyChip: SafetyNotesEngine.SafetyDiaryChip? = null
)

data class MealSectionUi(
    val mealType: MealType,
    val totalCaloriesKcal: Double,
    val entries: List<DiaryEntryUiItem>,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0
)

data class DiaryUiState(
    val epochDay: Long = LocalDate.now().toEpochDay(),
    val isToday: Boolean = true,
    val formattedDate: String = "",
    val totalCalories: Double = 0.0,
    val calorieTarget: Double = NutritionTargets.DEFAULT_CALORIE_TARGET,
    val isDefaultGoal: Boolean = true,
    val showProfilePromptCard: Boolean = false,
    val totalProtein: Double = 0.0,
    val proteinTarget: Double = 0.0,
    val totalCarbs: Double = 0.0,
    val carbsTarget: Double = 0.0,
    val totalFat: Double = 0.0,
    val fatTarget: Double = 0.0,
    val meals: List<MealSectionUi> = emptyList(),
    val migrationPromptTarget: Double? = null,
    val energy: DiaryEnergyUi? = null,
    val ringCalorieTarget: Double = calorieTarget,
    val ringExtraRoomKcal: Double = 0.0,
    val entrySafetyChips: Map<Long, SafetyNotesEngine.SafetyDiaryChip> = emptyMap()
)

enum class CopySource {
    COPY,
    SAVED_MEAL
}

sealed interface DiaryUiEvent {
    data class ShowMessage(@StringRes val messageResId: Int) : DiaryUiEvent
    data class ShowCopyResult(
        val copiedCount: Int,
        val skippedCount: Int,
        val canUndo: Boolean,
        val source: CopySource = CopySource.COPY
    ) : DiaryUiEvent
    data class ShowWaterAdded(
        val entryId: Long,
        val amountMl: Int
    ) : DiaryUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val appSettings: AppSettings,
    private val referenceValuesRepository: ReferenceValuesRepository,
    private val nutrientTargetsRepository: NutrientTargetsRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val trackerEnergyRepository: TrackerEnergyRepository = NoOpTrackerEnergyRepository,
    private val lastKnownTrackerEnergyStore: com.example.widget.domain.LastKnownTrackerEnergyStore =
        com.example.widget.domain.NoOpLastKnownTrackerEnergyStore,
    private val safetyNotesRepository: SafetyNotesRepository = NoOpSafetyNotesRepository,
    private val waterLogRepository: WaterLogRepository = NoOpWaterLogRepository,
    private val hydrationUseCase: HydrationUseCase? = null
) : ViewModel() {

    constructor(
        diaryRepository: DiaryRepository,
        foodsRepository: FoodsRepository,
        appSettings: AppSettings,
        referenceValuesRepository: ReferenceValuesRepository,
        nutrientTargetsRepository: NutrientTargetsRepository
    ) : this(
        diaryRepository = diaryRepository,
        foodsRepository = foodsRepository,
        appSettings = appSettings,
        referenceValuesRepository = referenceValuesRepository,
        nutrientTargetsRepository = nutrientTargetsRepository,
        clock = Clock.systemDefaultZone(),
        trackerEnergyRepository = NoOpTrackerEnergyRepository,
        lastKnownTrackerEnergyStore = com.example.widget.domain.NoOpLastKnownTrackerEnergyStore,
        safetyNotesRepository = NoOpSafetyNotesRepository,
        waterLogRepository = NoOpWaterLogRepository,
        hydrationUseCase = null
    )

    val importState = foodsRepository.importState

    private val _selectedEpochDay = MutableStateFlow(LocalDate.now(clock).toEpochDay())
    val selectedEpochDay: StateFlow<Long> = _selectedEpochDay.asStateFlow()

    private val _isPromptDismissedThisSession = MutableStateFlow(false)

    private val _trackerResult = MutableStateFlow<TrackerEnergyResult>(TrackerEnergyResult.Disabled)
    private val _refreshSignal = MutableStateFlow(0L)

    init {
        viewModelScope.launch {
            combine(
                _selectedEpochDay,
                appSettings.trackerEnergyEnabled,
                _refreshSignal
            ) { day, _, _ -> day }
                .collectLatest { day ->
                    val result = trackerEnergyRepository.activeKcalForDay(day)
                    _trackerResult.value = result
                    val todayEpochDay = LocalDate.now(clock).toEpochDay()
                    if (day == todayEpochDay) {
                        when (result) {
                            is TrackerEnergyResult.Value ->
                                lastKnownTrackerEnergyStore.save(epochDay = day, activeKcal = result.kcal)
                            is TrackerEnergyResult.Disabled,
                            is TrackerEnergyResult.NoPermission,
                            is TrackerEnergyResult.NoData ->
                                lastKnownTrackerEnergyStore.clear()
                            is TrackerEnergyResult.Unavailable,
                            is TrackerEnergyResult.Error -> Unit
                        }
                    }
                }
        }
    }

    fun onScreenResumed() {
        _refreshSignal.value += 1
    }

    private val _activeUndoSession = MutableStateFlow<CopyUndoSession?>(null)
    val activeUndoSession: StateFlow<CopyUndoSession?> = _activeUndoSession.asStateFlow()

    private val _eventChannel = Channel<DiaryUiEvent>(Channel.BUFFERED)
    val events = _eventChannel.receiveAsFlow()

    val hydrationState: StateFlow<HydrationState> = _selectedEpochDay
        .flatMapLatest { epochDay ->
            hydrationUseCase?.observeHydration(epochDay) ?: flowOf(HydrationState.Disabled)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HydrationState.Disabled
        )

    val hydrationEntries: StateFlow<List<WaterLogEntity>> = combine(
        appSettings.hydrationEnabled,
        _selectedEpochDay
    ) { enabled, epochDay -> enabled to epochDay }
        .flatMapLatest { (enabled, epochDay) ->
            if (!enabled) {
                flowOf(emptyList())
            } else {
                waterLogRepository.observeByDate(epochDay)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private fun formatDate(date: LocalDate): String =
        date.format(PinnedLocaleFormatters.dateOfPattern("EEE, MMM d"))

    val uiState: StateFlow<DiaryUiState> = combine(
        _selectedEpochDay.flatMapLatest { epochDay -> diaryRepository.getEntriesForDate(epochDay) },
        _selectedEpochDay,
        appSettings.calorieTargetKcal,
        appSettings.profileSaved,
        appSettings.profileSettings,
        appSettings.energyMigrationPromptDone,
        _isPromptDismissedThisSession,
        nutrientTargetsRepository.targetStorageData,
        _trackerResult,
        appSettings.trackerEnergyMode,
        appSettings.trackerEnergyEnabled,
        appSettings.safetyConditionMode,
        appSettings.appLanguage
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val entries = args[0] as List<DiaryEntryEntity>
        val epochDay = args[1] as Long
        val customCalorieTarget = args[2] as Double?
        val profileSaved = args[3] as Boolean
        val profileSettings = args[4] as ProfileSettings
        val migrationPromptDone = args[5] as Boolean
        val dismissedThisSession = args[6] as Boolean
        val targetData = args[7] as TargetStorageData
        val trackerResult = args[8] as TrackerEnergyResult
        val trackerMode = args[9] as TrackerEnergyMode
        val trackerEnabled = args[10] as Boolean
        val safetyConditionMode = args[11] as Boolean
        val date = LocalDate.ofEpochDay(epochDay)
        val isToday = date == LocalDate.now(clock)
        val formattedDate = formatDate(date)

        val foodIds = entries.map { it.foodId }.distinct()
        val existingFoodsMap = foodsRepository.getFoodsByIds(foodIds)
        val macroMap = foodsRepository.getMacrosForFoodIds(foodIds)
        val supplementFoodIds = foodsRepository.getSupplementFoodIds(foodIds)
        val effectiveProfile = resolveEffectiveProfile(profileSettings, profileSaved)
        val refData = referenceValuesRepository.getReferenceValues()

        val safetyDoc = safetyNotesRepository.getSafetyNotesForCurrentLocale()
        val availableFoodIds = existingFoodsMap.keys.toList()
        val entrySafetyChips: Map<Long, SafetyNotesEngine.SafetyDiaryChip> = if (
            entries.isNotEmpty() &&
            availableFoodIds.isNotEmpty() &&
            safetyDoc !== SafetyNotesDocument.EMPTY &&
            (safetyDoc.nutrients.isNotEmpty() || safetyDoc.ingredients.isNotEmpty())
        ) {
            val safetyKeys = SafetyCatalogMapping.resolveAllCatalogKeys(safetyDoc)
            val nutrientsByFood = if (safetyKeys.isNotEmpty()) {
                foodsRepository.getNutrientsForFoodIdsByKeys(availableFoodIds, safetyKeys)
                    .groupBy { it.foodId }
            } else {
                emptyMap()
            }
            val safetyTagsByFood = foodsRepository.getSafetyTagsForFoodIds(availableFoodIds)
            val safetyInputs = entries.mapNotNull { entry ->
                if (!existingFoodsMap.containsKey(entry.foodId)) return@mapNotNull null
                val scaledAmounts = linkedMapOf<String, Double?>()
                nutrientsByFood[entry.foodId]?.forEach { item ->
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
            ).entryChipsByEntryId
        } else {
            emptyMap()
        }

        var dayKcal = 0.0
        var dayProtein = 0.0
        var dayCarbs = 0.0
        var dayFat = 0.0

        val entryUiItems = entries.map { entry ->
            val isAvailable = existingFoodsMap.containsKey(entry.foodId)
            val macros = if (isAvailable) macroMap[entry.foodId] else null

            val entryKcal: Double
            val entryProtein: Double
            val entryCarbs: Double
            val entryFat: Double
            val displayCalories: String

            if (isAvailable && macros != null) {
                val energyPer100g = macros.energyKcal
                val proteinPer100g = macros.proteinG
                val carbsPer100g = macros.carbsG
                val fatPer100g = macros.fatG

                entryKcal = ServingCalculator.nutrientAmount(energyPer100g, entry.grams)
                entryProtein = ServingCalculator.nutrientAmount(proteinPer100g, entry.grams)
                entryCarbs = ServingCalculator.nutrientAmount(carbsPer100g, entry.grams)
                entryFat = ServingCalculator.nutrientAmount(fatPer100g, entry.grams)

                dayKcal += entryKcal
                dayProtein += entryProtein
                dayCarbs += entryCarbs
                dayFat += entryFat

                displayCalories = String.format(Locale.US, "%.0f", entryKcal)
            } else {
                // Orphan food: Count as 0 in day totals, display "–"
                entryKcal = 0.0
                entryProtein = 0.0
                entryCarbs = 0.0
                entryFat = 0.0
                displayCalories = "–"
            }

            DiaryEntryUiItem(
                id = entry.id,
                foodId = entry.foodId,
                foodName = entry.foodName,
                servingLabel = entry.servingLabel,
                servingAmount = entry.servingAmount,
                grams = entry.grams,
                caloriesKcal = entryKcal,
                isAvailable = isAvailable,
                displayCalories = displayCalories,
                proteinG = entryProtein,
                carbsG = entryCarbs,
                fatG = entryFat,
                isSupplement = entry.foodId in supplementFoodIds,
                safetyChip = entrySafetyChips[entry.id]
            )
        }

        val entriesByMeal = entryUiItems.groupBy { item ->
            val rawEntry = entries.firstOrNull { it.id == item.id }
            MealType.fromName(rawEntry?.meal ?: "BREAKFAST")
        }

        val mealSections = MealType.entries.map { mealType ->
            val items = entriesByMeal[mealType] ?: emptyList()
            val mealCalories = items.sumOf { it.caloriesKcal }
            val mealProtein = items.sumOf { it.proteinG }
            val mealCarbs = items.sumOf { it.carbsG }
            val mealFat = items.sumOf { it.fatG }
            MealSectionUi(
                mealType = mealType,
                totalCaloriesKcal = mealCalories,
                entries = items,
                totalProteinG = mealProtein,
                totalCarbsG = mealCarbs,
                totalFatG = mealFat
            )
        }

        val effectiveCalorieTarget = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET
        val isDefaultGoal = customCalorieTarget == null || !profileSaved
        val showPrompt = !profileSaved && !dismissedThisSession

        val freshCalculatedTarget = if (profileSaved) {
            calculateDailyTarget(profileSettings.toProfileData())?.dailyTargetKcal
        } else null

        val showMigration = shouldShowEnergyMigrationPrompt(
            migrationAlreadyDone = migrationPromptDone,
            profileSaved = profileSaved,
            savedCalorieTarget = customCalorieTarget,
            freshCalculatedTarget = freshCalculatedTarget
        )
        val migrationPromptTarget = if (showMigration) freshCalculatedTarget else null

        val macroResult = calculateMacroTargets(
            calorieTarget = effectiveCalorieTarget,
            sex = effectiveProfile.sex,
            ageYears = effectiveProfile.ageYears,
            weightKg = effectiveProfile.weightKg,
            macroSettings = targetData.macro,
            referenceData = refData
        )

        val energyUi = buildDiaryEnergy(
            enabled = trackerEnabled,
            mode = trackerMode,
            trackerResult = trackerResult,
            consumedKcal = dayKcal,
            configuredTargetKcal = effectiveCalorieTarget,
            profile = profileSettings.toProfileData(),
            profileSaved = profileSaved
        )
        val exposedEnergy = if (energyUi.status == DiaryEnergyStatus.OFF) null else energyUi
        val ringCalorieTarget = if (
            energyUi.status == DiaryEnergyStatus.ACTIVE &&
            energyUi.mode == TrackerEnergyMode.DYNAMIC_BUDGET
        ) {
            energyUi.displayTargetKcal
        } else {
            effectiveCalorieTarget
        }
        val ringExtraRoomKcal = if (
            energyUi.status == DiaryEnergyStatus.ACTIVE &&
            energyUi.mode == TrackerEnergyMode.EXTRA_ROOM
        ) {
            energyUi.extraRoomKcal
        } else {
            0.0
        }

        DiaryUiState(
            epochDay = epochDay,
            isToday = isToday,
            formattedDate = formattedDate,
            totalCalories = dayKcal,
            calorieTarget = effectiveCalorieTarget,
            isDefaultGoal = isDefaultGoal,
            showProfilePromptCard = showPrompt,
            totalProtein = dayProtein,
            proteinTarget = macroResult.proteinGrams,
            totalCarbs = dayCarbs,
            carbsTarget = macroResult.carbsGrams,
            totalFat = dayFat,
            fatTarget = macroResult.fatGrams,
            meals = mealSections,
            migrationPromptTarget = migrationPromptTarget,
            energy = exposedEnergy,
            ringCalorieTarget = ringCalorieTarget,
            ringExtraRoomKcal = ringExtraRoomKcal,
            entrySafetyChips = entrySafetyChips
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DiaryUiState()
    )

    fun onConfirmEnergyMigration(update: Boolean) {
        val state = uiState.value
        val targetCandidate = state.migrationPromptTarget
        appSettings.setEnergyMigrationPromptDone(true)
        if (update && targetCandidate != null) {
            appSettings.setCalorieTargetKcal(targetCandidate.roundToInt().toDouble())
        }
    }

    fun dismissProfilePromptThisSession() {
        _isPromptDismissedThisSession.value = true
    }

    fun previousDay() {
        _selectedEpochDay.value -= 1
    }

    fun nextDay() {
        _selectedEpochDay.value += 1
    }

    fun goToToday() {
        _selectedEpochDay.value = LocalDate.now(clock).toEpochDay()
    }

    fun currentLocalDate(): LocalDate = LocalDate.now(clock)

    fun logWater(amountMl: Int) {
        if (amountMl !in WaterLogValidation.MIN_AMOUNT_ML..WaterLogValidation.MAX_AMOUNT_ML) return
        val epochDay = _selectedEpochDay.value
        viewModelScope.launch {
            val insertedId = waterLogRepository.insert(
                epochDay = epochDay,
                amountMl = amountMl,
                loggedAtMs = clock.millis()
            )
            if (insertedId > 0L) {
                _eventChannel.send(DiaryUiEvent.ShowWaterAdded(entryId = insertedId, amountMl = amountMl))
            }
        }
    }

    fun undoAddWater(entryId: Long) {
        if (entryId <= 0L) return
        viewModelScope.launch {
            waterLogRepository.deleteById(entryId)
        }
    }

    fun deleteWaterEntry(entryId: Long) {
        if (entryId <= 0L) return
        viewModelScope.launch {
            waterLogRepository.deleteById(entryId)
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            diaryRepository.deleteEntryById(entryId)
        }
    }

    fun updateEntryAmount(entryId: Long, newAmount: Double) {
        viewModelScope.launch {
            val entry = diaryRepository.getEntryById(entryId).first() ?: return@launch
            val newGrams = if (entry.servingAmount > 0.0) entry.grams * (newAmount / entry.servingAmount) else newAmount * 100.0
            val updated = entry.copy(
                servingAmount = newAmount,
                grams = newGrams
            )
            diaryRepository.updateEntry(updated)
        }
    }

    fun retryImport() {
        viewModelScope.launch {
            foodsRepository.initializeDatabase()
        }
    }

    fun onEntryClicked(entry: DiaryEntryUiItem, onEditEntry: (DiaryEntryUiItem) -> Unit) {
        if (!entry.isAvailable) {
            viewModelScope.launch {
                _eventChannel.send(DiaryUiEvent.ShowMessage(R.string.food_no_longer_available))
            }
        } else {
            onEditEntry(entry)
        }
    }

    fun copyMeal(request: CopyMealRequest) {
        viewModelScope.launch {
            val sourceEntries = diaryRepository.getEntriesForDateAndMealSync(
                epochDay = request.sourceDate.toEpochDay(),
                meal = request.sourceMeal.name
            )
            if (sourceEntries.isEmpty()) return@launch
            executeCopy(
                sourceEntries = sourceEntries,
                destEpochDay = request.destDate.toEpochDay(),
                overrideMeal = request.destMeal.name
            )
        }
    }

    fun copyDay(request: CopyDayRequest) {
        viewModelScope.launch {
            val sourceEntries = diaryRepository.getEntriesForDateSync(
                epochDay = request.sourceDate.toEpochDay()
            )
            if (sourceEntries.isEmpty()) return@launch
            executeCopy(
                sourceEntries = sourceEntries,
                destEpochDay = request.destDate.toEpochDay(),
                overrideMeal = null
            )
        }
    }

    fun addSavedMealEntries(mealType: MealType, items: List<SavedMealItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val destEpochDay = _selectedEpochDay.value
            val mappedEntries = items.map { item ->
                DiaryEntryEntity(
                    id = 0L,
                    date = destEpochDay,
                    meal = mealType.name,
                    foodId = item.foodId,
                    foodName = item.foodName,
                    grams = item.grams,
                    servingLabel = item.servingLabel,
                    servingAmount = item.servingAmount,
                    loggedAt = 0L
                )
            }
            executeCopy(
                sourceEntries = mappedEntries,
                destEpochDay = destEpochDay,
                overrideMeal = mealType.name,
                source = CopySource.SAVED_MEAL
            )
        }
    }

    private suspend fun executeCopy(
        sourceEntries: List<DiaryEntryEntity>,
        destEpochDay: Long,
        overrideMeal: String?,
        source: CopySource = CopySource.COPY
    ) {
        val foodIds = sourceEntries.map { it.foodId }.distinct()
        val existingFoods = foodsRepository.getFoodsByIds(foodIds)

        val validEntries = mutableListOf<DiaryEntryEntity>()
        var skippedCount = 0
        val baseTimestamp = clock.millis()

        sourceEntries.forEach { source ->
            val foodEntity = existingFoods[source.foodId]
            if (foodEntity != null) {
                validEntries.add(
                    DiaryEntryEntity(
                        id = 0,
                        date = destEpochDay,
                        meal = overrideMeal ?: source.meal,
                        foodId = source.foodId,
                        foodName = foodEntity.description,
                        grams = source.grams,
                        servingLabel = source.servingLabel,
                        servingAmount = source.servingAmount,
                        loggedAt = baseTimestamp + validEntries.size
                    )
                )
            } else {
                skippedCount++
            }
        }

        if (validEntries.isEmpty()) {
            _activeUndoSession.value = null
            _eventChannel.send(
                DiaryUiEvent.ShowCopyResult(
                    copiedCount = 0,
                    skippedCount = skippedCount,
                    canUndo = false,
                    source = source
                )
            )
            return
        }

        val createdIds = diaryRepository.copyEntries(validEntries)
        val copiedCount = validEntries.size
        _activeUndoSession.value = if (createdIds.isNotEmpty()) {
            CopyUndoSession(
                createdIds = createdIds,
                copiedCount = copiedCount,
                skippedCount = skippedCount
            )
        } else {
            null
        }

        _eventChannel.send(
            DiaryUiEvent.ShowCopyResult(
                copiedCount = copiedCount,
                skippedCount = skippedCount,
                canUndo = createdIds.isNotEmpty(),
                source = source
            )
        )
    }

    fun undoCopy() {
        val session = _activeUndoSession.value ?: return
        _activeUndoSession.value = null
        viewModelScope.launch {
            diaryRepository.deleteEntriesByIds(session.createdIds)
            _eventChannel.send(DiaryUiEvent.ShowMessage(R.string.copy_undo_success))
        }
    }

    fun clearUndoSession() {
        _activeUndoSession.value = null
    }
}
