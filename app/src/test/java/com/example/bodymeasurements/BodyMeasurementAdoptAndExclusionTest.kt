package com.example.bodymeasurements

import com.example.bodymeasurements.domain.AdoptSingleOutcome
import com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase
import com.example.bodymeasurements.domain.RawBodyMeasurementRecord
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import com.example.bodymeasurements.domain.WeightConflictChoice
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.MealType
import com.example.diary.domain.FoodCountTuple
import com.example.export.domain.ExportDataGatherer
import com.example.export.domain.ExportDateRange
import com.example.export.domain.PdfObservationTextResolver
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.data.UsdaNutrientSuggestionRow
import com.example.foods.domain.FoodSourceCount
import com.example.settings.data.ProfileSettings
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.BmrFormula
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import com.example.settings.domain.WeightUnit
import com.example.settings.domain.calculateDailyTarget
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.targets.domain.MacroTargetSettings
import com.example.targets.domain.NutrientCatalogItem
import com.example.targets.domain.NutrientTargetSetting
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.weight.data.WeightEntryEntity
import com.example.weight.domain.ProfileTargetMode
import com.example.weight.domain.WeightPoint
import com.example.weight.domain.WeightTrendCalculator
import com.example.workoutlog.data.PreviousSessionSummary
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workouts.data.ExerciseMediaEntity
import com.example.workouts.data.ExerciseMuscleEntity
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.data.ExerciseRepository
import com.example.workouts.data.FilterOption
import com.example.workouts.data.ImportReport
import com.example.workouts.data.SourceFilterOption
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

class BodyMeasurementAdoptAndExclusionTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 12)
    private val todayEpoch: Long = today.toEpochDay()
    private val fixedClock: Clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds(36_000), ZoneOffset.UTC)

    @Test
    fun `adopt non-weight requires confirmation when unusual and never touches profileSettings or calorieTarget`() = runBlocking {
        val profile = ProfileSettings(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 175.0,
            weightKg = 80.0,
            bodyFatPercent = 20.0,
            bmrFormula = BmrFormula.MIFFLIN_ST_JEOR,
            activityLevel = ActivityLevel.MODERATELY_ACTIVE,
            goal = WeightGoal.MAINTAIN
        )
        val initialTarget = calculateDailyTarget(profile.toProfileData())!!.dailyTargetKcal.roundToInt().toDouble()
        val settings = FakeBodyMeasurementAppSettings(
            initialProfile = profile,
            initialProfileSaved = true,
            initialCalorieTarget = initialTarget
        )
        val bodyRepo = FakeBodyMeasurementRepository(
            listOf(
                BodyMeasurementRecord(
                    id = 1L,
                    metricType = BodyMeasurementMetricType.HEIGHT,
                    valueCanonical = 185.0,
                    measuredAtMs = fixedClock.millis(),
                    epochDay = todayEpoch,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "hc-h-1",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    isUnusual = false,
                    createdAt = fixedClock.millis()
                ),
                BodyMeasurementRecord(
                    id = 2L,
                    metricType = BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                    valueCanonical = 750.0,
                    measuredAtMs = fixedClock.millis(),
                    epochDay = todayEpoch,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "hc-bmr-1",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    isUnusual = true,
                    createdAt = fixedClock.millis()
                ),
                BodyMeasurementRecord(
                    id = 3L,
                    metricType = BodyMeasurementMetricType.BODY_FAT,
                    valueCanonical = 14.0,
                    measuredAtMs = fixedClock.millis(),
                    epochDay = todayEpoch,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "hc-bf-1",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    isUnusual = false,
                    createdAt = fixedClock.millis()
                )
            )
        )
        val weightRepo = FakeWeightEntryRepository()
        val manager = BodyMeasurementAdoptionManager(bodyRepo, weightRepo, settings, fixedClock)

        val needsConfirm = manager.adoptSingle(2L, confirmedUnusual = false)
        assertTrue(needsConfirm is AdoptSingleOutcome.NeedsUnusualConfirmation)
        assertEquals(BodyMeasurementImportStatus.PENDING, bodyRepo.getByIdSync(2L)!!.importStatus)

        val bmrAdopted = manager.adoptSingle(2L, confirmedUnusual = true) as AdoptSingleOutcome.Adopted
        assertNull(bmrAdopted.profileWeightPrompt)
        val heightAdopted = manager.adoptSingle(1L) as AdoptSingleOutcome.Adopted
        assertNull(heightAdopted.profileWeightPrompt)
        val bfAdopted = manager.adoptSingle(3L) as AdoptSingleOutcome.Adopted
        assertNull(bfAdopted.profileWeightPrompt)

        assertEquals(profile, settings.profileSettings.value)
        assertEquals(initialTarget, settings.calorieTargetKcal.value!!, 0.001)
        assertEquals(0, weightRepo.upsertCalls)
    }

    @Test
    fun `adopt weight handles same-day conflict, derived calorie link on latest day, and no prompt on backdated weight`() = runBlocking {
        val profile = ProfileSettings(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 178.0,
            weightKg = 80.0,
            activityLevel = ActivityLevel.MODERATELY_ACTIVE,
            goal = WeightGoal.LOSE,
            goalRateKgPerWeek = 0.5
        )
        val derivedTarget = calculateDailyTarget(profile.toProfileData())!!.dailyTargetKcal.roundToInt().toDouble()
        val settings = FakeBodyMeasurementAppSettings(
            initialProfile = profile,
            initialProfileSaved = true,
            initialCalorieTarget = derivedTarget
        )
        val weightRepo = FakeWeightEntryRepository(
            listOf(
                WeightEntryEntity(id = 1L, date = todayEpoch - 2L, weightKg = 80.0),
                WeightEntryEntity(id = 2L, date = todayEpoch - 1L, weightKg = 79.5)
            )
        )
        val bodyRepo = FakeBodyMeasurementRepository(
            listOf(
                BodyMeasurementRecord(
                    id = 10L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 82.0,
                    measuredAtMs = fixedClock.millis() - 5 * 86_400_000L,
                    epochDay = todayEpoch - 5L,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "w-old",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    createdAt = fixedClock.millis()
                ),
                BodyMeasurementRecord(
                    id = 11L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 77.0,
                    measuredAtMs = fixedClock.millis() - 86_400_000L,
                    epochDay = todayEpoch - 1L,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "w-conflict",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    createdAt = fixedClock.millis()
                ),
                BodyMeasurementRecord(
                    id = 12L,
                    metricType = BodyMeasurementMetricType.WEIGHT,
                    valueCanonical = 77.5,
                    measuredAtMs = fixedClock.millis(),
                    epochDay = todayEpoch,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    hcRecordId = "w-latest",
                    importStatus = BodyMeasurementImportStatus.PENDING,
                    createdAt = fixedClock.millis()
                )
            )
        )
        val manager = BodyMeasurementAdoptionManager(bodyRepo, weightRepo, settings, fixedClock)

        val oldOutcome = manager.adoptSingle(10L) as AdoptSingleOutcome.Adopted
        assertNull(oldOutcome.profileWeightPrompt)
        assertEquals(82.0, weightRepo.getByDate(todayEpoch - 5L)!!.weightKg, 0.001)

        val conflict = manager.adoptSingle(11L) as AdoptSingleOutcome.ConflictExistingWeightDay
        assertEquals(79.5, conflict.existingEntry.weightKg, 0.001)
        val kept = manager.resolveWeightConflict(11L, WeightConflictChoice.KEEP_EXISTING)
        assertTrue(kept is AdoptSingleOutcome.DismissedConflict)
        assertEquals(79.5, weightRepo.getByDate(todayEpoch - 1L)!!.weightKg, 0.001)
        assertEquals(BodyMeasurementImportStatus.DISMISSED, bodyRepo.getByIdSync(11L)!!.importStatus)

        val latestOutcome = manager.adoptSingle(12L) as AdoptSingleOutcome.Adopted
        val prompt = latestOutcome.profileWeightPrompt
        assertNotNull(prompt)
        assertEquals(ProfileTargetMode.DERIVED, prompt!!.targetMode)
        assertTrue(prompt.shouldWriteCalorieTargetOnConfirm)
        manager.confirmProfileWeightUpdate(prompt)
        assertEquals(77.5, settings.profileSettings.value.weightKg!!, 0.001)
        assertEquals(prompt.calculatedNewTargetKcal!!.toDouble(), settings.calorieTargetKcal.value!!, 0.001)
    }

    @Test
    fun `adoptAllTypical handles unusual leave-behind, newest per vacant day, existing-day protection, and single prompt`() = runBlocking {
        val profile = ProfileSettings(
            sex = Sex.FEMALE,
            ageYears = 28,
            heightCm = 165.0,
            weightKg = 68.0,
            activityLevel = ActivityLevel.LIGHTLY_ACTIVE,
            goal = WeightGoal.MAINTAIN
        )
        val derivedTarget = calculateDailyTarget(profile.toProfileData())!!.dailyTargetKcal.roundToInt().toDouble()
        val settings = FakeBodyMeasurementAppSettings(
            initialProfile = profile,
            initialProfileSaved = true,
            initialCalorieTarget = derivedTarget
        )
        val weightRepo = FakeWeightEntryRepository(
            listOf(WeightEntryEntity(id = 1L, date = todayEpoch - 1L, weightKg = 68.0))
        )
        val bodyRepo = FakeBodyMeasurementRepository(
            listOf(
                BodyMeasurementRecord(1L, BodyMeasurementMetricType.WEIGHT, 66.2, measuredAtMs = 1_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "w1", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = 1L),
                BodyMeasurementRecord(2L, BodyMeasurementMetricType.WEIGHT, 65.8, measuredAtMs = 2_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "w2", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = 1L),
                BodyMeasurementRecord(3L, BodyMeasurementMetricType.WEIGHT, 64.0, measuredAtMs = 3_000L, epochDay = todayEpoch - 1L, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "w3", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = 1L),
                BodyMeasurementRecord(4L, BodyMeasurementMetricType.WEIGHT, 34.0, measuredAtMs = 4_000L, epochDay = todayEpoch - 3L, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "w4", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = true, createdAt = 1L),
                BodyMeasurementRecord(5L, BodyMeasurementMetricType.BONE_MASS, 2.7, measuredAtMs = 5_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "bm1", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = 1L),
                BodyMeasurementRecord(6L, BodyMeasurementMetricType.BODY_FAT, 3.5, measuredAtMs = 6_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "bf1", importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = true, createdAt = 1L)
            )
        )
        val manager = BodyMeasurementAdoptionManager(bodyRepo, weightRepo, settings, fixedClock)

        val res = manager.adoptAllTypical()
        assertEquals(2, res.adoptedCount)
        assertEquals(2, res.leftPendingAsUnusualCount)
        assertEquals(2, res.dismissedCount)
        assertNotNull(res.profileWeightPrompt)
        assertEquals(65.8, res.profileWeightPrompt!!.newWeightKg, 0.001)

        assertEquals(68.0, weightRepo.getByDate(todayEpoch - 1L)!!.weightKg, 0.001)
        assertEquals(65.8, weightRepo.getByDate(todayEpoch)!!.weightKg, 0.001)
        assertNull(weightRepo.getByDate(todayEpoch - 3L))
    }

    @Test
    fun `deleteRecord keeps hc_record_id as DISMISSED for HC rows and deletes manual rows physically`() = runBlocking {
        val perms = FakeBodyMeasurementGateway().bodyMeasurementPermissionsMap()
        val bodyRepo = FakeBodyMeasurementRepository(
            listOf(
                BodyMeasurementRecord(1L, BodyMeasurementMetricType.BONE_MASS, 2.8, measuredAtMs = 1_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "hc-bone-1", importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = 1L),
                BodyMeasurementRecord(2L, BodyMeasurementMetricType.WAIST_CIRCUMFERENCE, 82.0, measuredAtMs = 2_000L, epochDay = todayEpoch, sourceType = BodyMeasurementSourceType.MANUAL, importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = 1L)
            )
        )
        val weightRepo = FakeWeightEntryRepository()
        val settings = FakeBodyMeasurementAppSettings()
        val manager = BodyMeasurementAdoptionManager(bodyRepo, weightRepo, settings, fixedClock)

        manager.deleteRecord(1L)
        manager.deleteRecord(2L)

        assertEquals(BodyMeasurementImportStatus.DISMISSED, bodyRepo.getByIdSync(1L)!!.importStatus)
        assertNull(bodyRepo.getByIdSync(2L))

        val gateway = FakeBodyMeasurementGateway(
            grantedPermissions = perms.values.toSet(),
            snapshotProvider = { _, _, _ ->
                RawBodyMeasurementSnapshot(
                    grantedMetrics = perms.keys,
                    records = listOf(RawBodyMeasurementRecord(BodyMeasurementMetricType.BONE_MASS, 2.8, Instant.now(fixedClock), "hc-bone-1", "com.scale"))
                )
            }
        )
        val syncResult = BodyMeasurementSyncUseCase(gateway, bodyRepo, weightRepo, settings, clock = fixedClock).sync()
        assertEquals(0, syncResult.importedCount)
        assertEquals(0, bodyRepo.getPendingSync().size)
    }

    @Test
    fun `exclusion proof - PENDING weights do not affect WeightLog, TrendCalculator, PdfObservationsGatherer, or calorie target until Adopt`() = runBlocking {
        val profile = ProfileSettings(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 178.0,
            weightKg = 80.0,
            activityLevel = ActivityLevel.MODERATELY_ACTIVE,
            goal = WeightGoal.MAINTAIN
        )
        val baseTarget = calculateDailyTarget(profile.toProfileData())!!.dailyTargetKcal.roundToInt().toDouble()
        val settings = FakeBodyMeasurementAppSettings(
            initialProfile = profile,
            initialProfileSaved = true,
            initialCalorieTarget = baseTarget
        )
        val weightRepo = FakeWeightEntryRepository(
            listOf(
                WeightEntryEntity(1L, todayEpoch - 20L, 80.0),
                WeightEntryEntity(2L, todayEpoch - 10L, 80.0)
            )
        )
        val perms = FakeBodyMeasurementGateway().bodyMeasurementPermissionsMap()
        val gateway = FakeBodyMeasurementGateway(
            grantedPermissions = perms.values.toSet(),
            snapshotProvider = { _, _, _ ->
                RawBodyMeasurementSnapshot(
                    grantedMetrics = perms.keys,
                    records = listOf(
                        RawBodyMeasurementRecord(
                            BodyMeasurementMetricType.WEIGHT,
                            72.0,
                            today.atStartOfDay(ZoneOffset.UTC).toInstant(),
                            "w-pending-today",
                            "com.scale"
                        ),
                        RawBodyMeasurementRecord(
                            BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                            1950.0,
                            today.atStartOfDay(ZoneOffset.UTC).toInstant(),
                            "bmr-pending-today",
                            "com.scale"
                        )
                    )
                )
            }
        )
        val bodyRepo = FakeBodyMeasurementRepository()
        val syncUseCase = BodyMeasurementSyncUseCase(gateway, bodyRepo, weightRepo, settings, clock = fixedClock)
        val gatherer = buildGatherer(weightRepo, settings)
        val range = ExportDateRange(today.minusDays(20), today)

        val baselinePdfText = gatherer.gatherPdfReportSnapshot(range).observations!!.blocks[2].lines.joinToString("\n") { it.text }
        val baselineTrend = WeightTrendCalculator.calculate7DayMovingAverage(
            weightRepo.getAllAscSync().map { WeightPoint(it.date, it.weightKg) }
        )

        assertEquals(2, syncUseCase.sync().importedCount)
        assertEquals(2, bodyRepo.getPendingSync().size)

        assertEquals(2, weightRepo.getAllAscSync().size)
        val afterSyncTrend = WeightTrendCalculator.calculate7DayMovingAverage(
            weightRepo.getAllAscSync().map { WeightPoint(it.date, it.weightKg) }
        )
        assertEquals(baselineTrend, afterSyncTrend)
        val afterSyncPdfText = gatherer.gatherPdfReportSnapshot(range).observations!!.blocks[2].lines.joinToString("\n") { it.text }
        assertEquals(baselinePdfText, afterSyncPdfText)
        assertEquals(baseTarget, settings.calorieTargetKcal.value!!, 0.001)

        val pendingWeightId = bodyRepo.getPendingSync().first { it.metricType == BodyMeasurementMetricType.WEIGHT }.id
        val manager = BodyMeasurementAdoptionManager(bodyRepo, weightRepo, settings, fixedClock)
        val adopted = manager.adoptSingle(pendingWeightId) as AdoptSingleOutcome.Adopted
        assertNotNull(adopted.profileWeightPrompt)
        assertTrue(adopted.profileWeightPrompt!!.shouldWriteCalorieTargetOnConfirm)

        val afterAdoptPdfText = gatherer.gatherPdfReportSnapshot(range).observations!!.blocks[2].lines.joinToString("\n") { it.text }
        assertFalse(afterAdoptPdfText == baselinePdfText)
        assertTrue(afterAdoptPdfText.contains("Weight -8.0 kg"))
    }

    @Test
    fun `architecture proof - export, diary, targets, and weight packages do not reference body_measurements`() {
        var root: File? = File(System.getProperty("user.dir") ?: ".")
        while (root != null && !File(root, "app/src/main/java").isDirectory) {
            root = root.parentFile
        }
        val mainJava = File(root ?: File("."), "app/src/main/java/com/example")
        assertTrue(mainJava.isDirectory)

        val allowedExportFiles = setOf(
            "BodyMeasurementsCsvExporter.kt",
            "ExportDataGatherer.kt",
            "ExportModels.kt",
            "ExportScreen.kt"
        )
        val forbiddenTokens = listOf("BodyMeasurementRepository", "BodyMeasurementDao", "BodyMeasurementEntity", "body_measurements")
        for (pkg in listOf("export", "diary", "targets", "weight")) {
            val pkgDir = File(mainJava, pkg)
            if (!pkgDir.isDirectory) continue
            pkgDir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" && it.name != "UserDatabase.kt" }
                .filterNot { pkg == "export" && it.name in allowedExportFiles }
                .forEach { ktFile ->
                    val text = ktFile.readText(Charsets.UTF_8)
                    for (token in forbiddenTokens) {
                        assertFalse(
                            "Package '$pkg' file '${ktFile.name}' must not reference '$token'",
                            text.contains(token)
                        )
                    }
                }
        }
    }

    private fun buildGatherer(
        weightRepo: FakeWeightEntryRepository,
        settings: FakeBodyMeasurementAppSettings
    ): ExportDataGatherer {
        val entries = (0L..4L).map { offset ->
            DiaryEntryEntity(offset + 1, todayEpoch - offset, MealType.BREAKFAST.name, "f1", "Oats", 100.0, "g", 100.0)
        }
        val diaryRepo = object : DiaryRepository {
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
                emptyList<FoodCountTuple>()
        }
        val foodsRepo = object : FoodsRepository {
            override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
            override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
            override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
            override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(FoodEntity("f1", "Oats", "Grains", "CUSTOM"))
            override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
            override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
            override suspend fun getMacrosForFoodIds(foodIds: List<String>) =
                mapOf("f1" to FoodMacros(1900.0, 60.0, 250.0, 50.0)).filterKeys { it in foodIds }
            override suspend fun getFoodsByIds(foodIds: List<String>) =
                mapOf("f1" to FoodEntity("f1", "Oats", "Grains", "CUSTOM")).filterKeys { it in foodIds }
            override suspend fun getNutrientsForFoodIds(foodIds: List<String>) =
                listOf(FoodNutrientAmount("f1", "vitamin_c_mg", 100.0)).filter { it.foodId in foodIds }
            override suspend fun getAllReportableNutrients() =
                listOf(NutrientEntity("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 1, true, null))
            override suspend fun getPortionsForFoodIds(foodIds: List<String>) = emptyList<FoodPortionEntity>()
            override suspend fun getTopUsdaSuggestionRows(nutrientKey: String, eligibleCategories: Set<String>, limit: Int) =
                emptyList<UsdaNutrientSuggestionRow>()
            override suspend fun initializeDatabase() {}
            override suspend fun seedIfEmpty() {}
        }
        val workoutRepo = object : WorkoutLogRepository {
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
        val exRepo = object : ExerciseRepository {
            override fun getExercisesFiltered(query: String, source: String, muscle: String, equipment: String, regionMuscles: List<String>, includeSecondary: Boolean): Flow<List<com.example.workouts.data.ExerciseListItem>> = flowOf(emptyList())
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
        val refRepo = object : ReferenceValuesRepository {
            override fun getReferenceValues() = ReferenceValuesData(
                nutrients = mapOf(
                    "vitamin_c_mg" to ReferenceNutrient("vitamin_c_mg", "RDA", mapOf("19-30" to 90.0), mapOf("19-30" to 75.0), mapOf("19-30" to 2000.0), mapOf("19-30" to 2000.0), "UL", null, "")
                )
            )
            override fun getNutrientCatalog() =
                listOf(NutrientCatalogItem("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", true, 1, null))
            override fun isReferenceDataAvailable() = true
        }
        val targetsRepo = object : NutrientTargetsRepository {
            override val targetStorageData: StateFlow<TargetStorageData> = MutableStateFlow(TargetStorageData())
            override fun saveTargetStorageData(data: TargetStorageData) {}
            override fun updateNutrientTarget(key: String, update: (NutrientTargetSetting) -> NutrientTargetSetting) {}
            override fun updateMacroSettings(settings: MacroTargetSettings) {}
            override fun updateHighlightedNutrients(keys: List<String>) {}
            override fun resetAllTargetsToDefaults() {}
        }
        val resolver = object : PdfObservationTextResolver {
            override fun sectionTitle() = "Observations"
            override fun nutritionHeading() = "Nutrition"
            override fun workoutsHeading() = "Workout balance"
            override fun energyWeightHeading() = "Energy and weight"
            override fun disclaimer() = "Informational summary only."
            override fun nutritionNotEnough(minDays: Int) = "Need $minDays logged days."
            override fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String) = "No gaps."
            override fun nutritionAllIncomplete(completePercent: Int) = "Incomplete."
            override fun incompleteNutrientsLine(count: Int, completePercent: Int) = "$count incomplete."
            override fun gapItem(nutrientName: String, avgText: String, percentOfTarget: Int, targetText: String, completeDaysText: String) = ""
            override fun suggestionsLine(nutrientName: String, formattedSuggestions: String) = ""
            override fun suggestionEntry(foodName: String, portionText: String) = ""
            override fun fallback100gLabel() = "100 g"
            override fun ulOverallAlert(nutrientName: String, daysOverText: String, avgText: String, limitText: String) = ""
            override fun ulSupplementAlert(nutrientName: String, daysOverText: String, avgText: String, limitText: String) = ""
            override fun cdrrAlert(nutrientName: String, daysOverText: String, avgText: String, levelText: String) = ""
            override fun dayCount(days: Int) = "$days days"
            override fun entryCount(entries: Int) = "$entries entries"
            override fun sessionCount(sessions: Int) = "$sessions sessions"
            override fun workoutsNotEnough(minDays: Int, minSessions: Int) = ""
            override fun workoutsUnderThreshold(dayCountText: String, sessionCountText: String, thresholdSetsText: String, regionsList: String) = ""
            override fun workoutsBalanced(dayCountText: String, sessionCountText: String, thresholdSetsText: String) = ""
            override fun workoutsAllUnder(dayCountText: String, sessionCountText: String, thresholdSetsText: String) = ""
            override fun workoutRegionStat(regionLabel: String, weeklySetsText: String) = ""
            override fun regionLabel(region: MuscleRegion) = region.name
            override fun weightUnitLabel(unit: WeightUnit) = if (unit == WeightUnit.LB) "lb" else "kg"
            override fun energyWeightNotEnough() = "Not enough data."
            override fun energyIntakeVsTarget(avgKcalText: String, dayCountText: String, targetKcalText: String, diffKcalText: String) =
                "Intake $avgKcalText vs $targetKcalText ($diffKcalText) over $dayCountText."
            override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String) = "Intake $avgKcalText no target."
            override fun trackerEnergy(avgKcalText: String, validDays: Int, totalCompletedLoggedDays: Int) = ""
            override fun trackerEnergyUnavailable(completedLoggedDays: Int) = ""
            override fun weightTrendNoRate(deltaText: String, unitText: String, entriesCountText: String, spanDaysText: String) =
                "Weight $deltaText $unitText ($entriesCountText, $spanDaysText)."
            override fun weightTrendWithRate(deltaText: String, unitText: String, entriesCountText: String, spanDaysText: String, weeklyRateText: String) =
                "Weight $deltaText $unitText ($entriesCountText, $spanDaysText, $weeklyRateText/wk)."
        }

        return ExportDataGatherer(
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            workoutLogRepository = workoutRepo,
            exerciseRepository = exRepo,
            appSettings = settings,
            referenceValuesRepository = refRepo,
            nutrientTargetsRepository = targetsRepo,
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            weightEntryRepository = weightRepo,
            observationTextResolver = resolver
        )
    }
}
