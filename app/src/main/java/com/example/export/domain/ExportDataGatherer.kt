package com.example.export.domain

import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.data.NutritionTargets
import com.example.diary.domain.aggregateDayMacros
import com.example.diary.domain.aggregateDayNutrients
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodsRepository
import com.example.foods.data.NutrientEntity
import com.example.settings.data.AppLanguage
import com.example.settings.data.AppSettings
import com.example.settings.domain.WeightUnit
import com.example.settings.domain.resolveEffectiveProfile
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroMode
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.calculateMacroTargets
import com.example.progress.domain.ExerciseMuscleLink
import com.example.progress.domain.LoggedExerciseSets
import com.example.progress.domain.WeeklyMuscleVolumeCalculator
import com.example.progress.domain.WeeklyVolumeWindow
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.customfoods.data.CustomFoodsRepository
import com.example.energy.data.TrackerEnergyRepository
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.recipes.data.RecipeRepository
import com.example.weight.data.WeightEntryRepository
import com.example.workoutlog.domain.calculateWorkoutSummary
import com.example.workoutlog.domain.formatWeightDisplay
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.domain.FigureGender
import com.example.workouts.domain.FigureSide
import com.example.workouts.domain.toDisplayExerciseName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.Clock
import java.time.LocalDate
import kotlin.math.max

data class ExportExecutionResult(
    val exportedRows: Int,
    val missingFoodEntriesCount: Int = 0
)

class ExportDataGatherer(
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val workoutLogRepository: WorkoutLogRepository,
    private val exerciseRepository: ExerciseRepository,
    private val appSettings: AppSettings,
    private val referenceValuesRepository: ReferenceValuesRepository,
    private val nutrientTargetsRepository: NutrientTargetsRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val weightEntryRepository: WeightEntryRepository? = null,
    private val trackerEnergyRepository: TrackerEnergyRepository? = null,
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val customFoodsRepository: CustomFoodsRepository? = null,
    private val recipeRepository: RecipeRepository? = null,
    private val foodSuggestionSource: FoodSuggestionSource? = null,
    private val observationTextResolver: PdfObservationTextResolver? = null,
    private val pdfStringProvider: PdfStringProvider = EnglishPdfStringProvider,
    private val englishObservationTextResolver: PdfObservationTextResolver? = null,
    private val englishPdfStringProvider: PdfStringProvider = EnglishPdfStringProvider,
    private val pdfFontLoader: (() -> PdfTypefaceSet?)? = null,
    private val bodyMeasurementRepository: BodyMeasurementRepository? = null,
    private val arabicObservationTextResolver: PdfObservationTextResolver? = null,
    private val arabicPdfStringProvider: PdfStringProvider? = null
) {

    val appLanguageFlow: StateFlow<AppLanguage> get() = appSettings.appLanguage
    val arabicPdfEnabledFlow: StateFlow<Boolean> get() = appSettings.arabicPdfEnabled

    fun today(): LocalDate = LocalDate.now(clock)

    fun resolveFixedPresetRange(
        preset: ExportDatePreset,
        customStart: LocalDate,
        customEnd: LocalDate
    ): ExportDateRange {
        val currentToday = today()
        return when (preset) {
            ExportDatePreset.TODAY -> ExportDateRange(currentToday, currentToday)
            ExportDatePreset.LAST_7_DAYS -> ExportDateRange(currentToday.minusDays(6), currentToday)
            ExportDatePreset.LAST_30_DAYS -> ExportDateRange(currentToday.minusDays(29), currentToday)
            ExportDatePreset.ALL_TIME -> ExportDateRange(currentToday, currentToday)
            ExportDatePreset.CUSTOM -> ExportDateRange(customStart, customEnd)
        }
    }

    fun resolveDatasetRange(
        datasetType: ExportDatasetType,
        preset: ExportDatePreset,
        customStart: LocalDate,
        customEnd: LocalDate,
        availability: ExportAvailability
    ): ExportDateRange {
        if (preset != ExportDatePreset.ALL_TIME) {
            return resolveFixedPresetRange(preset, customStart, customEnd)
        }
        val currentToday = today()
        val earliest = when {
            datasetType.isPdf -> listOfNotNull(
                availability.earliestNutritionDate,
                availability.earliestWorkoutDate
            ).minOrNull()
            datasetType.isNutrition -> availability.earliestNutritionDate
            datasetType.isBodyMeasurement -> availability.earliestBodyMeasurementDate
            datasetType.isWeightLog -> availability.earliestWeightDate
            else -> availability.earliestWorkoutDate
        }
        val latest = when {
            datasetType.isPdf -> listOfNotNull(
                availability.latestNutritionDate,
                availability.latestWorkoutDate
            ).maxOrNull()
            datasetType.isNutrition -> availability.latestNutritionDate
            datasetType.isBodyMeasurement -> availability.latestBodyMeasurementDate
            datasetType.isWeightLog -> availability.latestWeightDate
            else -> availability.latestWorkoutDate
        }
        val startDate = earliest ?: currentToday
        val endDate = when {
            latest != null && latest.isAfter(currentToday) -> latest
            startDate.isAfter(currentToday) -> startDate
            else -> currentToday
        }
        return ExportDateRange(startDate = startDate, endDate = endDate)
    }

    suspend fun checkAvailability(
        preset: ExportDatePreset,
        customStart: LocalDate,
        customEnd: LocalDate
    ): ExportAvailability = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()
        val earliestNutrition = diaryRepository.getEarliestEntryEpochDay()?.let(LocalDate::ofEpochDay)
        val latestNutrition = diaryRepository.getLatestEntryEpochDay()?.let(LocalDate::ofEpochDay)
        val earliestWorkout = workoutLogRepository.getEarliestSessionEpochDay()?.let(LocalDate::ofEpochDay)
        val latestWorkout = workoutLogRepository.getLatestSessionEpochDay()?.let(LocalDate::ofEpochDay)

        currentCoroutineContext().ensureActive()
        val bodyMeasurementRecords = BodyMeasurementsCsvExporter.loadNonDismissed(bodyMeasurementRepository)
        val bodyMeasurementBounds = BodyMeasurementsCsvExporter.computeBounds(bodyMeasurementRecords)

        currentCoroutineContext().ensureActive()
        val weightEntries = WeightLogCsvExporter.loadEntries(weightEntryRepository)
        val weightBounds = WeightLogCsvExporter.computeBounds(weightEntries)

        currentCoroutineContext().ensureActive()
        val baseAvailability = ExportAvailability(
            earliestNutritionDate = earliestNutrition,
            latestNutritionDate = latestNutrition,
            earliestWorkoutDate = earliestWorkout,
            latestWorkoutDate = latestWorkout,
            earliestBodyMeasurementDate = bodyMeasurementBounds.earliestDate,
            latestBodyMeasurementDate = bodyMeasurementBounds.latestDate,
            earliestWeightDate = weightBounds.earliestDate,
            latestWeightDate = weightBounds.latestDate,
            isLoading = false
        )

        val nutritionRange = resolveDatasetRange(
            datasetType = ExportDatasetType.NUTRITION_ENTRIES,
            preset = preset,
            customStart = customStart,
            customEnd = customEnd,
            availability = baseAvailability
        )
        val workoutRange = resolveDatasetRange(
            datasetType = ExportDatasetType.WORKOUT_SESSIONS,
            preset = preset,
            customStart = customStart,
            customEnd = customEnd,
            availability = baseAvailability
        )
        val bodyMeasurementRange = resolveDatasetRange(
            datasetType = ExportDatasetType.BODY_MEASUREMENTS,
            preset = preset,
            customStart = customStart,
            customEnd = customEnd,
            availability = baseAvailability
        )
        val weightRange = resolveDatasetRange(
            datasetType = ExportDatasetType.WEIGHT_LOG,
            preset = preset,
            customStart = customStart,
            customEnd = customEnd,
            availability = baseAvailability
        )

        val nutritionCount = if (nutritionRange.isValid && (preset != ExportDatePreset.ALL_TIME || earliestNutrition != null)) {
            diaryRepository.countEntriesInRange(
                startEpochDay = nutritionRange.startEpochDay,
                endEpochDay = nutritionRange.endEpochDay
            )
        } else {
            0
        }

        currentCoroutineContext().ensureActive()
        val (sessionCount, setCount) = if (workoutRange.isValid && (preset != ExportDatePreset.ALL_TIME || earliestWorkout != null)) {
            val sessions = workoutLogRepository.countSessionsInRange(
                startEpochDay = workoutRange.startEpochDay,
                endEpochDay = workoutRange.endEpochDay
            )
            currentCoroutineContext().ensureActive()
            val sets = workoutLogRepository.countSetsInRange(
                startEpochDay = workoutRange.startEpochDay,
                endEpochDay = workoutRange.endEpochDay
            )
            sessions to sets
        } else {
            0 to 0
        }

        val bodyMeasurementCount = if (bodyMeasurementRange.isValid && (preset != ExportDatePreset.ALL_TIME || bodyMeasurementBounds.earliestDate != null)) {
            BodyMeasurementsCsvExporter.countInRange(
                records = bodyMeasurementRecords,
                startEpochDay = bodyMeasurementRange.startEpochDay,
                endEpochDay = bodyMeasurementRange.endEpochDay
            )
        } else {
            0
        }

        val weightEntryCount = if (weightRange.isValid && (preset != ExportDatePreset.ALL_TIME || weightBounds.earliestDate != null)) {
            WeightLogCsvExporter.countInRange(
                entries = weightEntries,
                startEpochDay = weightRange.startEpochDay,
                endEpochDay = weightRange.endEpochDay
            )
        } else {
            0
        }

        baseAvailability.copy(
            nutritionEntryCount = nutritionCount,
            workoutSessionCount = sessionCount,
            workoutSetCount = setCount,
            bodyMeasurementCount = bodyMeasurementCount,
            weightEntryCount = weightEntryCount,
            isLoading = false
        )
    }

    suspend fun export(
        request: PendingExportRequest,
        outputStream: OutputStream,
        onProgress: (ExportProgress) -> Unit = {}
    ): ExportExecutionResult = export(
        request = request,
        outputStream = outputStream,
        figureJsonLoader = { _, _ -> null },
        pdfTargetFactory = null,
        onProgress = onProgress
    )

    suspend fun export(
        request: PendingExportRequest,
        outputStream: OutputStream,
        figureJsonLoader: (FigureGender, FigureSide) -> String?,
        pdfTargetFactory: (() -> PdfDocumentTarget)? = null,
        onProgress: (ExportProgress) -> Unit = {}
    ): ExportExecutionResult = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()
        if (request.datasetType == ExportDatasetType.PRINTABLE_PDF_REPORT) {
            return@withContext exportPdfReport(
                request = request,
                outputStream = outputStream,
                figureJsonLoader = figureJsonLoader,
                pdfTargetFactory = pdfTargetFactory,
                onProgress = onProgress
            )
        }
        val csvWriter = CsvWriter(outputStream)
        val result = when (request.datasetType) {
            ExportDatasetType.NUTRITION_ENTRIES -> exportNutritionEntries(request, csvWriter, onProgress)
            ExportDatasetType.NUTRITION_DAILY_TOTALS -> exportNutritionDailyTotals(request, csvWriter, onProgress)
            ExportDatasetType.WORKOUT_SESSIONS -> exportWorkoutSessions(request, csvWriter, onProgress)
            ExportDatasetType.WORKOUT_SETS -> exportWorkoutSets(request, csvWriter, onProgress)
            ExportDatasetType.BODY_MEASUREMENTS -> BodyMeasurementsCsvExporter.export(
                request = request,
                repository = bodyMeasurementRepository,
                appSettings = appSettings,
                clock = clock,
                csvWriter = csvWriter,
                onProgress = onProgress
            )
            ExportDatasetType.WEIGHT_LOG -> WeightLogCsvExporter.export(
                request = request,
                repository = weightEntryRepository,
                clock = clock,
                csvWriter = csvWriter,
                onProgress = onProgress
            )
            ExportDatasetType.PRINTABLE_PDF_REPORT -> error("Handled above")
        }
        csvWriter.flush()
        result
    }

    suspend fun gatherPdfReportSnapshot(
        range: ExportDateRange
    ): PdfReportSnapshot = gatherPdfReportSnapshot(
        range = range,
        strings = pdfStringProvider,
        obsResolver = observationTextResolver
    )

    private suspend fun gatherPdfReportSnapshot(
        range: ExportDateRange,
        strings: PdfStringProvider,
        obsResolver: PdfObservationTextResolver?
    ): PdfReportSnapshot = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()
        val customCalorieTarget = appSettings.calorieTargetKcal.value
        val profileSaved = appSettings.profileSaved.value
        val profileSettings = appSettings.profileSettings.value
        val targetData = nutrientTargetsRepository.targetStorageData.value

        val hasConfiguredMacroTargets = profileSaved ||
            customCalorieTarget != null ||
            targetData.macro.mode == MacroMode.GRAMS
        val effectiveCalorieTarget = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET
        val effectiveProfile = resolveEffectiveProfile(profileSettings, profileSaved)
        val refData = referenceValuesRepository.getReferenceValues()
        val macroResult = calculateMacroTargets(
            calorieTarget = effectiveCalorieTarget,
            sex = effectiveProfile.sex,
            ageYears = effectiveProfile.ageYears,
            weightKg = effectiveProfile.weightKg,
            macroSettings = targetData.macro,
            referenceData = refData
        )

        val reportableNutrientsRaw = foodsRepository.getAllReportableNutrients()
        val nutrientsForAggregation: List<NutrientEntity> = if (reportableNutrientsRaw.isNotEmpty()) {
            reportableNutrientsRaw.sortedBy { it.displayOrder }
        } else {
            referenceValuesRepository.getNutrientCatalog().sortedBy { it.displayOrder }.map { item ->
                NutrientEntity(
                    key = item.key,
                    name = item.name,
                    unit = item.unit,
                    group = item.group,
                    displayOrder = item.displayOrder,
                    hasData = item.hasData,
                    note = item.note
                )
            }
        }

        val nutritionAccum = PdfNutritionAccumulator(
            effectiveProfile = effectiveProfile,
            referenceData = refData,
            storedTargets = targetData,
            effectiveCalorieTarget = effectiveCalorieTarget,
            macroResult = macroResult,
            hasConfiguredMacroTargets = hasConfiguredMacroTargets,
            strings = strings
        )

        val loggedNutritionEpochDays = ArrayList<Long>()
        forEachDayChunk(range.startEpochDay, range.endEpochDay) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val chunkEntries = diaryRepository.getEntriesInRange(chunkStart, chunkEnd)
            if (chunkEntries.isEmpty()) return@forEachDayChunk

            val distinctFoodIds = chunkEntries.map { it.foodId }.distinct()
            val existingFoods = fetchFoodsChunked(distinctFoodIds)
            val macroMap = fetchMacrosChunked(distinctFoodIds)
            val amountsByFood = fetchNutrientsChunked(distinctFoodIds)
            val supplementIds = fetchSupplementIdsChunked(distinctFoodIds)

            val entriesByDay = chunkEntries.groupBy { it.date }
            for (epochDay in entriesByDay.keys.sorted()) {
                currentCoroutineContext().ensureActive()
                val dayEntries = entriesByDay[epochDay].orEmpty()
                if (dayEntries.any { existingFoods.containsKey(it.foodId) }) loggedNutritionEpochDays.add(epochDay)
                nutritionAccum.acceptDay(
                    dayEntries = dayEntries,
                    existingFoods = existingFoods,
                    macroMap = macroMap,
                    amountsByFood = amountsByFood,
                    supplementFoodIds = supplementIds,
                    nutrientsForAggregation = nutrientsForAggregation
                )
            }
        }

        val currentToday = today()
        val windowEndEpochDay = PdfReportBuilder.resolveClampedMuscleWindowEnd(range, currentToday)
        var rangeWorkoutSessionsCount = 0
        val rangeSetTotals = LinkedHashMap<String, LoggedExerciseSets>()
        val workoutAccum = PdfWorkoutAccumulator(weightUnit = profileSettings.weightUnit)
        forEachDayChunk(range.startEpochDay, range.endEpochDay) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val sessions = workoutLogRepository.getSessionsWithExercisesInRange(chunkStart, chunkEnd)
            if (sessions.isNotEmpty()) {
                workoutAccum.acceptSessions(sessions)
                rangeWorkoutSessionsCount += PdfObservationsGatherer.accumulateRangeWorkoutSets(sessions, windowEndEpochDay, rangeSetTotals)
            }
        }
        val exerciseNamesByKey = fetchExercisesChunked(workoutAccum.exerciseKeys())
            .mapValues { (_, record) -> record.name }

        // F3: 7-day muscle figure window ends at min(range end, today), never in the future.
        val muscleWindow = WeeklyVolumeWindow.last7Days(windowEndEpochDay)
        currentCoroutineContext().ensureActive()
        val muscleSessions = workoutLogRepository.getSessionsWithExercisesInRange(
            muscleWindow.startEpochDay,
            muscleWindow.endEpochDay
        )
        val loggedSetTotals = LinkedHashMap<String, LoggedExerciseSets>()
        for (session in muscleSessions) {
            for (exWithSets in session.exercises) {
                val ex = exWithSets.exercise
                val count = exWithSets.sets.size
                if (count <= 0) continue
                val existing = loggedSetTotals[ex.exerciseKey]
                if (existing == null) {
                    loggedSetTotals[ex.exerciseKey] = LoggedExerciseSets(
                        exerciseKey = ex.exerciseKey,
                        exerciseName = ex.exerciseName,
                        setCount = count
                    )
                } else {
                    loggedSetTotals[ex.exerciseKey] = existing.copy(
                        setCount = existing.setCount + count
                    )
                }
            }
        }
        val muscleRows = exerciseRepository.getAllExerciseMuscles()
        val musclesByKey = muscleRows
            .groupBy { it.exerciseKey }
            .mapValues { (_, list) ->
                list.map { ExerciseMuscleLink(muscle = it.muscle, role = it.role) }
            }
        val muscleSummary = WeeklyMuscleVolumeCalculator.compute(
            window = muscleWindow,
            loggedExercises = loggedSetTotals.values.toList(),
            musclesByExerciseKey = musclesByKey
        )

        val nutritionResult = nutritionAccum.build()
        val workoutResult = workoutAccum.build(exerciseNamesByKey)
        val observations = obsResolver?.let { resolver ->
            PdfObservationsGatherer.gatherOrNull(
                isCompletelyEmpty = nutritionResult.loggedNutritionDays == 0 && workoutResult.workoutSessionCount == 0 && nutritionResult.totalNutritionEntries == 0,
                range = range, today = currentToday, loggedNutritionDays = nutritionResult.loggedNutritionDays,
                loggedNutritionEpochDays = loggedNutritionEpochDays, avgDailyCalories = nutritionResult.avgDailyCalories,
                hasConfiguredCalorieTarget = customCalorieTarget != null, baseCalorieTargetKcal = customCalorieTarget,
                effectiveProfile = effectiveProfile, referenceData = refData, storedTargets = targetData,
                macroResult = macroResult, nutrientsForAggregation = nutrientsForAggregation,
                nutrientObsStatsByKey = nutritionResult.nutrientObsStatsByKey, workoutSessionCountInRange = rangeWorkoutSessionsCount,
                rangeSetTotals = rangeSetTotals, musclesByKey = musclesByKey, weightUnit = profileSettings.weightUnit,
                trackerEnergyEnabled = appSettings.trackerEnergyEnabled.value, workoutLogRepository = workoutLogRepository,
                weightEntryRepository = weightEntryRepository, trackerEnergyRepository = trackerEnergyRepository,
                healthConnectGateway = healthConnectGateway, textResolver = resolver,
                foodSuggestionSource = foodSuggestionSource ?: RoomFoodSuggestionSource(diaryRepository, foodsRepository, customFoodsRepository, recipeRepository, windowEndEpochDay, ioDispatcher)
            )
        }
        PdfReportBuilder.assembleSnapshot(range, nutritionResult, workoutResult, profileSettings.sex, muscleSummary, observations)
    }

    private suspend fun exportPdfReport(
        request: PendingExportRequest,
        outputStream: OutputStream,
        figureJsonLoader: (FigureGender, FigureSide) -> String?,
        pdfTargetFactory: (() -> PdfDocumentTarget)?,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = 0,
                totalEstimatedRows = 0
            )
        )
        val requestedStrings = when (request.pdfLanguage) {
            PdfLanguage.AR -> arabicPdfStringProvider ?: pdfStringProvider
            PdfLanguage.EN -> englishPdfStringProvider
            null -> pdfStringProvider
        }
        val requestedObsResolver = when (request.pdfLanguage) {
            PdfLanguage.AR -> arabicObservationTextResolver ?: observationTextResolver
            PdfLanguage.EN -> englishObservationTextResolver ?: observationTextResolver
            null -> observationTextResolver
        }
        val requestedRtl = when (request.pdfLanguage) {
            PdfLanguage.AR -> requestedStrings.isRtl
            PdfLanguage.EN -> false
            null -> pdfStringProvider.isRtl
        }
        val arabicFonts: PdfTypefaceSet? = if (requestedRtl) {
            pdfFontLoader?.invoke()
        } else {
            null
        }
        val effectiveLanguage = PdfArabicFonts.resolveEffectiveLanguage(
            requested = if (requestedRtl) PdfLanguage.AR else PdfLanguage.EN,
            fontsAvailable = arabicFonts != null
        )
        val useArabicPdf = effectiveLanguage == PdfLanguage.AR
        val fellBackToEnglish = requestedRtl && !useArabicPdf
        if (fellBackToEnglish) {
            android.util.Log.w(
                PdfArabicFonts.TAG,
                "Arabic PDF requested but Noto Sans Arabic fonts could not be loaded; falling back to English PDF."
            )
        }
        val effectiveStrings = if (fellBackToEnglish) englishPdfStringProvider else requestedStrings
        val effectiveObsResolver = if (fellBackToEnglish) {
            englishObservationTextResolver ?: requestedObsResolver
        } else {
            requestedObsResolver
        }

        val snapshot = gatherPdfReportSnapshot(
            range = request.resolvedRange,
            strings = effectiveStrings,
            obsResolver = effectiveObsResolver
        )
        val resolvedTargetFactory = pdfTargetFactory ?: {
            AndroidPdfDocumentTarget(
                figureRenderer = PdfMuscleFigureRenderer(figureJsonLoader),
                isRtl = useArabicPdf,
                typefaces = arabicFonts
            )
        }
        val writer = PdfReportWriter(
            measurer = AndroidPdfTextMeasurer(
                isRtl = useArabicPdf,
                typefaces = arabicFonts
            ),
            targetFactory = resolvedTargetFactory,
            strings = effectiveStrings
        )
        val pageCount = writer.write(snapshot, outputStream) { currentPage, totalPages ->
            onProgress(
                ExportProgress(
                    datasetType = request.datasetType,
                    fileName = request.suggestedFileName,
                    processedRows = currentPage,
                    totalEstimatedRows = totalPages
                )
            )
        }
        return ExportExecutionResult(
            exportedRows = pageCount,
            missingFoodEntriesCount = snapshot.orphanNutritionEntries
        )
    }

    private suspend fun exportNutritionEntries(
        request: PendingExportRequest,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay
        val estimatedTotal = diaryRepository.countEntriesInRange(startEpoch, endEpoch)
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, estimatedTotal))

        csvWriter.writeHeader(ExportCsvConstants.NUTRITION_ENTRIES_HEADER)

        var exportedRows = 0
        var missingFoodCount = 0

        forEachDayChunk(startEpoch, endEpoch) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val entries = diaryRepository.getEntriesInRange(chunkStart, chunkEnd)
                .sortedWith(
                    compareBy<DiaryEntryEntity> { it.date }
                        .thenBy { MealType.fromName(it.meal).sortOrder }
                        .thenBy { it.loggedAt }
                        .thenBy { it.id }
                )
            if (entries.isEmpty()) return@forEachDayChunk

            val distinctFoodIds = entries.map { it.foodId }.distinct()
            val existingFoods = fetchFoodsChunked(distinctFoodIds)
            val macroMap = fetchMacrosChunked(distinctFoodIds)
            val supplementIds = fetchSupplementIdsChunked(distinctFoodIds)

            for (entry in entries) {
                currentCoroutineContext().ensureActive()
                val food = existingFoods[entry.foodId]
                val macros = if (food != null) macroMap[entry.foodId] else null
                if (food == null) {
                    missingFoodCount++
                }

                val kcalCell = macros?.let { CsvWriter.formatDouble(it.energyKcal * entry.grams / 100.0) } ?: ""
                val proteinCell = macros?.let { CsvWriter.formatDouble(it.proteinG * entry.grams / 100.0) } ?: ""
                val carbsCell = macros?.let { CsvWriter.formatDouble(it.carbsG * entry.grams / 100.0) } ?: ""
                val fatCell = macros?.let { CsvWriter.formatDouble(it.fatG * entry.grams / 100.0) } ?: ""

                csvWriter.writeRow(
                    listOf(
                        LocalDate.ofEpochDay(entry.date).toString(),
                        fixedEnglishMealName(entry.meal),
                        entry.foodName,
                        food?.source?.let(::fixedEnglishFoodSource) ?: "",
                        CsvWriter.formatDouble(entry.grams),
                        entry.servingLabel,
                        CsvWriter.formatDouble(entry.servingAmount),
                        kcalCell,
                        proteinCell,
                        carbsCell,
                        fatCell,
                        (entry.foodId in supplementIds).toString()
                    )
                )
                exportedRows++
                if (exportedRows % PROGRESS_BATCH_SIZE == 0 || exportedRows == estimatedTotal) {
                    onProgress(
                        ExportProgress(
                            datasetType = request.datasetType,
                            fileName = request.suggestedFileName,
                            processedRows = exportedRows,
                            totalEstimatedRows = max(estimatedTotal, exportedRows)
                        )
                    )
                }
            }
        }

        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = exportedRows,
                totalEstimatedRows = max(estimatedTotal, exportedRows)
            )
        )
        return ExportExecutionResult(
            exportedRows = exportedRows,
            missingFoodEntriesCount = missingFoodCount
        )
    }

    private suspend fun exportNutritionDailyTotals(
        request: PendingExportRequest,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay

        val catalogRaw = referenceValuesRepository.getNutrientCatalog()
        val reportableNutrientsRaw = foodsRepository.getAllReportableNutrients()

        val catalogColumns: List<NutrientCatalogItem> = if (catalogRaw.isNotEmpty()) {
            catalogRaw.sortedBy { it.displayOrder }
        } else {
            reportableNutrientsRaw.sortedBy { it.displayOrder }.map { nutrient ->
                NutrientCatalogItem(
                    key = nutrient.key,
                    name = nutrient.name,
                    unit = nutrient.unit,
                    group = nutrient.group,
                    hasData = nutrient.hasData,
                    displayOrder = nutrient.displayOrder,
                    note = nutrient.note
                )
            }
        }

        val nutrientsForAggregation: List<NutrientEntity> = if (reportableNutrientsRaw.isNotEmpty()) {
            reportableNutrientsRaw.sortedBy { it.displayOrder }
        } else {
            catalogColumns.map { item ->
                NutrientEntity(
                    key = item.key,
                    name = item.name,
                    unit = item.unit,
                    group = item.group,
                    displayOrder = item.displayOrder,
                    hasData = item.hasData,
                    note = item.note
                )
            }
        }

        val targetCells = resolveCurrentTargetCells()
        val header = ExportCsvConstants.nutritionDailyTotalsBaseHeaders() +
            catalogColumns.map { "${it.name} (${it.unit})" }
        csvWriter.writeHeader(header)

        val totalRangeDays = (endEpoch - startEpoch + 1L).coerceAtLeast(1L).toInt()
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, totalRangeDays))

        var exportedRows = 0
        var missingFoodCount = 0
        var lastReportedDays = 0

        forEachDayChunk(startEpoch, endEpoch) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val chunkEntries = diaryRepository.getEntriesInRange(chunkStart, chunkEnd)
            val entriesByDay = chunkEntries.groupBy { it.date }

            val daysToEmit: List<Long> = if (request.includeEmptyDays) {
                (chunkStart..chunkEnd).toList()
            } else {
                entriesByDay.keys.sorted()
            }

            if (daysToEmit.isEmpty()) {
                val chunkCompletedDays = (chunkEnd - startEpoch + 1L).toInt().coerceAtMost(totalRangeDays)
                if (chunkCompletedDays > lastReportedDays) {
                    lastReportedDays = chunkCompletedDays
                    onProgress(
                        ExportProgress(
                            datasetType = request.datasetType,
                            fileName = request.suggestedFileName,
                            processedRows = lastReportedDays,
                            totalEstimatedRows = totalRangeDays
                        )
                    )
                }
                return@forEachDayChunk
            }

            val distinctFoodIds = chunkEntries.map { it.foodId }.distinct()
            val existingFoods = fetchFoodsChunked(distinctFoodIds)
            val macroMap = fetchMacrosChunked(distinctFoodIds)
            val amountsByFood = fetchNutrientsChunked(distinctFoodIds)

            for (epochDay in daysToEmit) {
                currentCoroutineContext().ensureActive()
                val dayEntries = entriesByDay[epochDay].orEmpty()
                val dayMissingCount = dayEntries.count { !existingFoods.containsKey(it.foodId) }
                missingFoodCount += dayMissingCount

                val hasAvailableEntries = dayEntries.size > dayMissingCount
                val nutrientCells: List<String> = if (!hasAvailableEntries) {
                    List(catalogColumns.size) { "" }
                } else {
                    val dayMacros = aggregateDayMacros(dayEntries, macroMap)
                    val aggregateResult = aggregateDayNutrients(
                        entries = dayEntries,
                        existingFoods = existingFoods,
                        amountsByFood = amountsByFood,
                        nutrients = nutrientsForAggregation
                    )
                    val aggregatedByKey = aggregateResult.categories
                        .asSequence()
                        .flatMap { it.nutrients.asSequence() }
                        .associateBy { it.nutrientKey }

                    catalogColumns.map { col ->
                        val amount: Double? = when (col.key) {
                            "energy_kcal" -> if (aggregatedByKey.containsKey(col.key) || dayMacros.caloriesKcal != 0.0) {
                                dayMacros.caloriesKcal
                            } else {
                                null
                            }
                            "protein_g" -> if (aggregatedByKey.containsKey(col.key) || dayMacros.proteinG != 0.0) {
                                dayMacros.proteinG
                            } else {
                                null
                            }
                            "carbs_g" -> if (aggregatedByKey.containsKey(col.key) || dayMacros.carbsG != 0.0) {
                                dayMacros.carbsG
                            } else {
                                null
                            }
                            "fat_g" -> if (aggregatedByKey.containsKey(col.key) || dayMacros.fatG != 0.0) {
                                dayMacros.fatG
                            } else {
                                null
                            }
                            else -> aggregatedByKey[col.key]?.totalAmount
                        }
                        CsvWriter.formatDouble(amount)
                    }
                }

                val row = ArrayList<String>(1 + targetCells.size + nutrientCells.size)
                row.add(LocalDate.ofEpochDay(epochDay).toString())
                row.addAll(targetCells)
                row.addAll(nutrientCells)
                csvWriter.writeRow(row)

                exportedRows++
                val dayProgress = (epochDay - startEpoch + 1L).toInt().coerceAtMost(totalRangeDays)
                if (dayProgress > lastReportedDays && (dayProgress - lastReportedDays >= PROGRESS_BATCH_SIZE || dayProgress == totalRangeDays)) {
                    lastReportedDays = dayProgress
                    onProgress(
                        ExportProgress(
                            datasetType = request.datasetType,
                            fileName = request.suggestedFileName,
                            processedRows = lastReportedDays,
                            totalEstimatedRows = totalRangeDays
                        )
                    )
                }
            }

            val chunkCompletedDays = (chunkEnd - startEpoch + 1L).toInt().coerceAtMost(totalRangeDays)
            if (chunkCompletedDays > lastReportedDays) {
                lastReportedDays = chunkCompletedDays
                onProgress(
                    ExportProgress(
                        datasetType = request.datasetType,
                        fileName = request.suggestedFileName,
                        processedRows = lastReportedDays,
                        totalEstimatedRows = totalRangeDays
                    )
                )
            }
        }

        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = totalRangeDays,
                totalEstimatedRows = totalRangeDays
            )
        )
        return ExportExecutionResult(
            exportedRows = exportedRows,
            missingFoodEntriesCount = missingFoodCount
        )
    }

    private suspend fun exportWorkoutSessions(
        request: PendingExportRequest,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay
        val estimatedTotal = workoutLogRepository.countSessionsInRange(startEpoch, endEpoch)
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, estimatedTotal))

        csvWriter.writeHeader(ExportCsvConstants.WORKOUT_SESSIONS_HEADER)

        var exportedRows = 0

        forEachDayChunk(startEpoch, endEpoch) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val sessions = workoutLogRepository.getSessionsWithExercisesInRange(chunkStart, chunkEnd)
                .sortedBy { it.session.date }

            for (sessionWithExercises in sessions) {
                currentCoroutineContext().ensureActive()
                val summary = calculateWorkoutSummary(sessionWithExercises.exercises)
                csvWriter.writeRow(
                    listOf(
                        LocalDate.ofEpochDay(sessionWithExercises.session.date).toString(),
                        sessionWithExercises.session.note ?: "",
                        CsvWriter.formatInt(summary.totalSets),
                        CsvWriter.formatDouble(summary.totalVolumeKg)
                    )
                )
                exportedRows++
                if (exportedRows % PROGRESS_BATCH_SIZE == 0 || exportedRows == estimatedTotal) {
                    onProgress(
                        ExportProgress(
                            datasetType = request.datasetType,
                            fileName = request.suggestedFileName,
                            processedRows = exportedRows,
                            totalEstimatedRows = max(estimatedTotal, exportedRows)
                        )
                    )
                }
            }
        }

        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = exportedRows,
                totalEstimatedRows = max(estimatedTotal, exportedRows)
            )
        )
        return ExportExecutionResult(exportedRows = exportedRows)
    }

    private suspend fun exportWorkoutSets(
        request: PendingExportRequest,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay
        val weightUnit = appSettings.profileSettings.value.weightUnit
        val displayUnitLabel = if (weightUnit == WeightUnit.LB) "lb" else "kg"

        val estimatedTotal = workoutLogRepository.countSetsInRange(startEpoch, endEpoch)
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, estimatedTotal))

        csvWriter.writeHeader(ExportCsvConstants.workoutSetsHeader(displayUnitLabel))

        val packMetaMap = exerciseRepository.getAllPackMeta().associateBy { it.source }
        var exportedRows = 0

        forEachDayChunk(startEpoch, endEpoch) { chunkStart, chunkEnd ->
            currentCoroutineContext().ensureActive()
            val sessions = workoutLogRepository.getSessionsWithExercisesInRange(chunkStart, chunkEnd)
                .sortedBy { it.session.date }
            if (sessions.isEmpty()) return@forEachDayChunk

            val distinctExerciseKeys = sessions
                .flatMap { s -> s.exercises.map { it.exercise.exerciseKey } }
                .distinct()
            val exerciseMap = fetchExercisesChunked(distinctExerciseKeys)

            for (sessionWithExercises in sessions) {
                val dateStr = LocalDate.ofEpochDay(sessionWithExercises.session.date).toString()
                val sortedExercises = sessionWithExercises.exercises
                    .sortedWith(compareBy({ it.exercise.position }, { it.exercise.id }))

                for (exerciseWithSets in sortedExercises) {
                    val exEntity = exerciseWithSets.exercise
                    val record = exerciseMap[exEntity.exerciseKey]
                    val rawName = record?.name?.takeIf { it.isNotBlank() }
                        ?: exEntity.exerciseName.takeIf { it.isNotBlank() }
                    val exerciseName = if (rawName != null) {
                        toDisplayExerciseName(rawName)
                    } else {
                        exEntity.exerciseKey.substringAfter(':', exEntity.exerciseKey)
                    }

                    val sourceKey = record?.source
                        ?: exEntity.exerciseKey.substringBefore(':', "").takeIf { it.isNotEmpty() }
                    val exerciseSource = sourceKey?.let { key ->
                        packMetaMap[key]?.displayName?.takeIf { it.isNotBlank() } ?: key
                    } ?: ""

                    val sortedSets = exerciseWithSets.sets
                        .sortedWith(compareBy({ it.position }, { it.id }))

                    sortedSets.forEachIndexed { index, set ->
                        currentCoroutineContext().ensureActive()
                        csvWriter.writeRow(
                            listOf(
                                dateStr,
                                exerciseName,
                                exerciseSource,
                                CsvWriter.formatInt(index + 1),
                                CsvWriter.formatInt(set.reps),
                                CsvWriter.formatDouble(set.weightKg),
                                formatWeightDisplay(set.weightKg, weightUnit),
                                CsvWriter.formatInt(set.durationSeconds)
                            )
                        )
                        exportedRows++
                        if (exportedRows % PROGRESS_BATCH_SIZE == 0 || exportedRows == estimatedTotal) {
                            onProgress(
                                ExportProgress(
                                    datasetType = request.datasetType,
                                    fileName = request.suggestedFileName,
                                    processedRows = exportedRows,
                                    totalEstimatedRows = max(estimatedTotal, exportedRows)
                                )
                            )
                        }
                    }
                }
            }
        }

        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = exportedRows,
                totalEstimatedRows = max(estimatedTotal, exportedRows)
            )
        )
        return ExportExecutionResult(exportedRows = exportedRows)
    }

    private fun resolveCurrentTargetCells(): List<String> {
        val customCalorieTarget = appSettings.calorieTargetKcal.value
        val profileSaved = appSettings.profileSaved.value
        val profileSettings = appSettings.profileSettings.value
        val targetData = nutrientTargetsRepository.targetStorageData.value

        val hasConfiguredTargets = profileSaved ||
            customCalorieTarget != null ||
            targetData.macro.mode == MacroMode.GRAMS
        if (!hasConfiguredTargets) {
            return listOf("", "", "", "")
        }

        val effectiveCalorieTarget = customCalorieTarget ?: NutritionTargets.DEFAULT_CALORIE_TARGET
        val effectiveProfile = resolveEffectiveProfile(profileSettings, profileSaved)
        val refData = referenceValuesRepository.getReferenceValues()
        val macroResult = calculateMacroTargets(
            calorieTarget = effectiveCalorieTarget,
            sex = effectiveProfile.sex,
            ageYears = effectiveProfile.ageYears,
            weightKg = effectiveProfile.weightKg,
            macroSettings = targetData.macro,
            referenceData = refData
        )
        return listOf(
            CsvWriter.formatDouble(effectiveCalorieTarget),
            CsvWriter.formatDouble(macroResult.proteinGrams),
            CsvWriter.formatDouble(macroResult.carbsGrams),
            CsvWriter.formatDouble(macroResult.fatGrams)
        )
    }

    private suspend inline fun forEachDayChunk(
        startEpochDay: Long,
        endEpochDay: Long,
        block: (chunkStart: Long, chunkEnd: Long) -> Unit
    ) {
        if (startEpochDay > endEpochDay) return
        var cursor = startEpochDay
        while (cursor <= endEpochDay) {
            val chunkEnd = minOf(cursor + CHUNK_DAYS - 1L, endEpochDay)
            block(cursor, chunkEnd)
            cursor = chunkEnd + 1L
        }
    }

    private suspend fun fetchFoodsChunked(foodIds: List<String>): Map<String, FoodEntity> {
        if (foodIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, FoodEntity>()
        for (chunk in foodIds.chunked(SQL_BIND_CHUNK_SIZE)) {
            result.putAll(foodsRepository.getFoodsByIds(chunk))
        }
        return result
    }

    private suspend fun fetchMacrosChunked(foodIds: List<String>): Map<String, FoodMacros> {
        if (foodIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, FoodMacros>()
        for (chunk in foodIds.chunked(SQL_BIND_CHUNK_SIZE)) {
            result.putAll(foodsRepository.getMacrosForFoodIds(chunk))
        }
        return result
    }

    private suspend fun fetchNutrientsChunked(foodIds: List<String>): List<FoodNutrientAmount> {
        if (foodIds.isEmpty()) return emptyList()
        val result = mutableListOf<FoodNutrientAmount>()
        for (chunk in foodIds.chunked(SQL_BIND_CHUNK_SIZE)) {
            result.addAll(foodsRepository.getNutrientsForFoodIds(chunk))
        }
        return result
    }

    private suspend fun fetchSupplementIdsChunked(foodIds: List<String>): Set<String> {
        if (foodIds.isEmpty()) return emptySet()
        val result = mutableSetOf<String>()
        for (chunk in foodIds.chunked(SQL_BIND_CHUNK_SIZE)) {
            result.addAll(foodsRepository.getSupplementFoodIds(chunk))
        }
        return result
    }

    private suspend fun fetchExercisesChunked(keys: List<String>): Map<String, ExerciseRecordEntity> {
        if (keys.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, ExerciseRecordEntity>()
        for (chunk in keys.chunked(SQL_BIND_CHUNK_SIZE)) {
            for (entity in exerciseRepository.getExercisesByKeys(chunk)) {
                result[entity.key] = entity
            }
        }
        return result
    }

    companion object {
        private const val CHUNK_DAYS = 30L
        private const val SQL_BIND_CHUNK_SIZE = 500
        private const val PROGRESS_BATCH_SIZE = 25

        fun fixedEnglishMealName(rawMeal: String): String {
            return when (MealType.fromName(rawMeal)) {
                MealType.BREAKFAST -> "Breakfast"
                MealType.LUNCH -> "Lunch"
                MealType.DINNER -> "Dinner"
                MealType.SNACKS -> "Snacks"
            }
        }

        fun fixedEnglishFoodSource(rawSource: String): String {
            return when (rawSource.uppercase()) {
                "USDA_SR_LEGACY" -> "USDA SR Legacy"
                "USDA_FOUNDATION" -> "USDA Foundation"
                "CUSTOM" -> "Custom"
                else -> rawSource
            }
        }
    }
}
