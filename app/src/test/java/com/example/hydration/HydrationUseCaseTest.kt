package com.example.hydration

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.ActivityExtrasRepository
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.ActivityExtrasDaySummary
import com.example.activityextras.domain.ExerciseDaySummary
import com.example.activityextras.domain.ExerciseSessionSummary
import com.example.activityextras.domain.ExerciseTypeCategory
import com.example.activityextras.domain.TotalCaloriesSummary
import com.example.di.DefaultAppContainer
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.diary.data.UserDatabase
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.FoodNutrientDetail
import com.example.foods.data.FoodPortionEntity
import com.example.foods.data.FoodsRepository
import com.example.foods.data.ImportState
import com.example.foods.data.NutrientEntity
import com.example.foods.domain.FoodSourceCount
import com.example.hydration.data.DefaultWaterLogRepository
import com.example.hydration.data.WaterLogEntity
import com.example.hydration.data.WaterLogRepository
import com.example.hydration.domain.HydrationState
import com.example.hydration.domain.HydrationUseCase
import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.settings.domain.Sex
import com.example.targets.data.DefaultReferenceValuesRepository
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutExerciseWithSets
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSessionWithExercises
import com.example.workoutlog.data.WorkoutSetEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class HydrationUseCaseTest {

    private lateinit var context: Context
    private lateinit var userDb: UserDatabase
    private lateinit var realWaterLogRepo: WaterLogRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        userDb = Room.inMemoryDatabaseBuilder(context, UserDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        realWaterLogRepo = DefaultWaterLogRepository(userDb.waterLogDao())
    }

    @After
    fun tearDown() {
        userDb.close()
    }

    private class FakeHydrationSettings(
        enabled: Boolean = true,
        mode: HydrationTargetMode = HydrationTargetMode.AUTO,
        customTargetMl: Int = 2500,
        trainingExtraMl: Int = 500,
        unit: HydrationVolumeUnit = HydrationVolumeUnit.ML,
        profileSaved: Boolean = true,
        profileSettings: ProfileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30),
        activityExerciseEnabled: Boolean = true
    ) : AppSettings {
        private val _hydrationEnabled = MutableStateFlow(enabled)
        override val hydrationEnabled: StateFlow<Boolean> = _hydrationEnabled
        override fun setHydrationEnabled(enabled: Boolean) {
            _hydrationEnabled.value = enabled
        }

        private val _hydrationTargetMode = MutableStateFlow(mode)
        override val hydrationTargetMode: StateFlow<HydrationTargetMode> = _hydrationTargetMode
        override fun setHydrationTargetMode(mode: HydrationTargetMode) {
            _hydrationTargetMode.value = mode
        }

        private val _hydrationCustomTargetMl = MutableStateFlow(customTargetMl)
        override val hydrationCustomTargetMl: StateFlow<Int> = _hydrationCustomTargetMl
        override fun setHydrationCustomTargetMl(targetMl: Int) {
            _hydrationCustomTargetMl.value = AppSettings.normalizeHydrationCustomTargetMl(targetMl)
        }

        private val _hydrationTrainingExtraMl = MutableStateFlow(trainingExtraMl)
        override val hydrationTrainingExtraMl: StateFlow<Int> = _hydrationTrainingExtraMl
        override fun setHydrationTrainingExtraMl(extraMl: Int) {
            _hydrationTrainingExtraMl.value = AppSettings.normalizeHydrationTrainingExtraMl(extraMl)
        }

        private val _hydrationVolumeUnit = MutableStateFlow(unit)
        override val hydrationVolumeUnit: StateFlow<HydrationVolumeUnit> = _hydrationVolumeUnit
        override fun setHydrationVolumeUnit(unit: HydrationVolumeUnit) {
            _hydrationVolumeUnit.value = unit
        }

        private val _profileSettings = MutableStateFlow(profileSettings)
        override val profileSettings: StateFlow<ProfileSettings> = _profileSettings
        override fun updateProfileSettings(settings: ProfileSettings) {
            _profileSettings.value = settings
        }

        private val _profileSaved = MutableStateFlow(profileSaved)
        override val profileSaved: StateFlow<Boolean> = _profileSaved
        override fun setProfileSaved(saved: Boolean) {
            _profileSaved.value = saved
        }

        private val _activityExerciseEnabled = MutableStateFlow(activityExerciseEnabled)
        override val activityExerciseEnabled: StateFlow<Boolean> = _activityExerciseEnabled
        override fun setActivityExerciseEnabled(enabled: Boolean) {
            _activityExerciseEnabled.value = enabled
        }

        override val themeMode = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val firstRunDone = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync() = true
        override val calorieTargetKcal = MutableStateFlow<Double?>(null)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone = MutableStateFlow(false)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled = MutableStateFlow(true)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class TrackingDiaryRepository : DiaryRepository {
        var getEntriesForDateCalls = 0
        private val entriesByDate = mutableMapOf<Long, MutableStateFlow<List<DiaryEntryEntity>>>()

        fun setEntries(epochDay: Long, entries: List<DiaryEntryEntity>) {
            entriesByDate.getOrPut(epochDay) { MutableStateFlow(emptyList()) }.value = entries
        }

        override fun getEntriesForDate(epochDay: Long): Flow<List<DiaryEntryEntity>> {
            getEntriesForDateCalls++
            return entriesByDate.getOrPut(epochDay) { MutableStateFlow(emptyList()) }
        }

        override fun getEntryById(id: Long): Flow<DiaryEntryEntity?> = flowOf(null)
        override fun getRecentFoodIds(minEpochDay: Long): Flow<List<String>> = flowOf(emptyList())
        override suspend fun insertEntry(entry: DiaryEntryEntity): Long = 0L
        override suspend fun updateEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntry(entry: DiaryEntryEntity) {}
        override suspend fun deleteEntryById(id: Long) {}
        override suspend fun countEntriesForFood(foodId: String): Int = 0
    }

    private class TrackingFoodsRepository(
        private val nutrientRows: List<FoodNutrientAmount> = emptyList()
    ) : FoodsRepository {
        var getNutrientsByKeysCalls = 0
        var lastRequestedKeys: Set<String> = emptySet()

        override val importState: StateFlow<ImportState> = MutableStateFlow(ImportState.Success)
        override fun searchFoods(query: String, sourceFilter: String?): Flow<List<FoodEntity>> = flowOf(emptyList())
        override fun getFoodSourceCounts(): Flow<List<FoodSourceCount>> = flowOf(emptyList())
        override fun getFoodById(id: String): Flow<FoodEntity?> = flowOf(null)
        override fun getPortions(foodId: String): Flow<List<FoodPortionEntity>> = flowOf(emptyList())
        override fun getNutrients(foodId: String): Flow<List<FoodNutrientDetail>> = flowOf(emptyList())
        override suspend fun getMacrosForFoodIds(foodIds: List<String>): Map<String, FoodMacros> = emptyMap()
        override suspend fun getFoodsByIds(foodIds: List<String>): Map<String, FoodEntity> = emptyMap()
        override suspend fun getNutrientsForFoodIds(foodIds: List<String>): List<FoodNutrientAmount> = nutrientRows

        override suspend fun getNutrientsForFoodIdsByKeys(
            foodIds: List<String>,
            nutrientKeys: Set<String>
        ): List<FoodNutrientAmount> {
            getNutrientsByKeysCalls++
            lastRequestedKeys = nutrientKeys
            return nutrientRows.filter { it.foodId in foodIds && it.nutrientKey in nutrientKeys }
        }

        override suspend fun getAllReportableNutrients(): List<NutrientEntity> = emptyList()
        override suspend fun initializeDatabase() {}
        override suspend fun seedIfEmpty() {}
    }

    private class TrackingWorkoutLogRepository : WorkoutLogRepository {
        var observeWorkoutCalls = 0
        private val sessionsByDate = mutableMapOf<Long, MutableStateFlow<WorkoutSessionWithExercises?>>()

        fun setWorkout(epochDay: Long, session: WorkoutSessionWithExercises?) {
            sessionsByDate.getOrPut(epochDay) { MutableStateFlow(null) }.value = session
        }

        override fun observeWorkout(date: Long): Flow<WorkoutSessionWithExercises?> {
            observeWorkoutCalls++
            return sessionsByDate.getOrPut(date) { MutableStateFlow(null) }
        }

        override suspend fun getWorkout(date: Long): WorkoutSessionWithExercises? =
            sessionsByDate[date]?.value
        override suspend fun addExerciseToDay(
            date: Long,
            exerciseKey: String,
            exerciseName: String,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ): Long? = null
        override suspend fun updateExercisePlan(
            exerciseId: Long,
            planSets: Int?,
            planReps: Int?,
            planWeightKg: Double?,
            planDurationSeconds: Int?
        ) {}
        override suspend fun deleteExercise(exerciseId: Long) {}
        override suspend fun addSet(exerciseId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?): Long = 0L
        override suspend fun editSet(setId: Long, weightKg: Double?, reps: Int?, durationSeconds: Int?) {}
        override suspend fun deleteSet(setId: Long) {}
        override suspend fun setSessionNote(sessionId: Long, note: String?) {}
        override suspend fun setExerciseNote(exerciseId: Long, note: String?) {}
        override suspend fun deleteWorkout(date: Long) {}
        override suspend fun findPreviousSessionSets(exerciseKey: String, beforeDate: Long) = null
    }

    private class TrackingActivityExtrasRepository(
        private var result: ActivityExtrasDayResult = ActivityExtrasDayResult.Disabled
    ) : ActivityExtrasRepository {
        var callCount = 0

        fun setResult(newResult: ActivityExtrasDayResult) {
            result = newResult
        }

        override suspend fun activityForDay(epochDay: Long, forceRefresh: Boolean): ActivityExtrasDayResult {
            callCount++
            return result
        }
    }

    private class TrackingWaterLogRepository(
        private val delegate: WaterLogRepository
    ) : WaterLogRepository by delegate {
        var observeTotalCalls = 0
        override fun observeTotalMlByDate(epochDay: Long): Flow<Int> {
            observeTotalCalls++
            return delegate.observeTotalMlByDate(epochDay)
        }
    }

    private fun buildUseCase(
        settings: AppSettings,
        waterRepo: WaterLogRepository = realWaterLogRepo,
        diaryRepo: DiaryRepository = TrackingDiaryRepository(),
        foodsRepo: FoodsRepository = TrackingFoodsRepository(),
        workoutRepo: WorkoutLogRepository = TrackingWorkoutLogRepository(),
        activityRepo: ActivityExtrasRepository = TrackingActivityExtrasRepository()
    ): HydrationUseCase {
        return HydrationUseCase(
            appSettings = settings,
            waterLogRepository = waterRepo,
            diaryRepository = diaryRepo,
            foodsRepository = foodsRepo,
            referenceValuesRepository = DefaultReferenceValuesRepository(context),
            workoutLogRepository = workoutRepo,
            activityExtrasRepository = activityRepo
        )
    }

    @Test
    fun `disabled state returns Disabled and never reads diary, workout, water log, or Health Connect`() = runBlocking {
        val settings = FakeHydrationSettings(enabled = false)
        val waterRepo = TrackingWaterLogRepository(realWaterLogRepo)
        val diaryRepo = TrackingDiaryRepository()
        val foodsRepo = TrackingFoodsRepository()
        val workoutRepo = TrackingWorkoutLogRepository()
        val activityRepo = TrackingActivityExtrasRepository()

        val useCase = buildUseCase(
            settings = settings,
            waterRepo = waterRepo,
            diaryRepo = diaryRepo,
            foodsRepo = foodsRepo,
            workoutRepo = workoutRepo,
            activityRepo = activityRepo
        )

        val state = useCase.observeHydration(20050L).first()
        assertEquals(HydrationState.Disabled, state)
        assertEquals(0, waterRepo.observeTotalCalls)
        assertEquals(0, diaryRepo.getEntriesForDateCalls)
        assertEquals(0, foodsRepo.getNutrientsByKeysCalls)
        assertEquals(0, workoutRepo.observeWorkoutCalls)
        assertEquals(0, activityRepo.callCount)
    }

    @Test
    fun `water logs sum for target date only including 23_59 and 00_01 logs on neighbouring days`() = runBlocking {
        val targetDate = LocalDate.of(2026, 6, 15)
        val targetDay = targetDate.toEpochDay()
        val prevDay = targetDate.minusDays(1).toEpochDay()
        val nextDay = targetDate.plusDays(1).toEpochDay()

        val prev2359Ms = targetDate.minusDays(1).atTime(23, 59).toInstant(ZoneOffset.UTC).toEpochMilli()
        val today0001Ms = targetDate.atTime(0, 1).toInstant(ZoneOffset.UTC).toEpochMilli()
        val today2359Ms = targetDate.atTime(23, 59).toInstant(ZoneOffset.UTC).toEpochMilli()
        val next0001Ms = targetDate.plusDays(1).atTime(0, 1).toInstant(ZoneOffset.UTC).toEpochMilli()

        // Neighbouring-day logs right across midnight must NOT bleed into targetDay
        realWaterLogRepo.insert(epochDay = prevDay, amountMl = 900, loggedAtMs = prev2359Ms)
        realWaterLogRepo.insert(epochDay = targetDay, amountMl = 350, loggedAtMs = today0001Ms)
        realWaterLogRepo.insert(epochDay = targetDay, amountMl = 650, loggedAtMs = today2359Ms)
        realWaterLogRepo.insert(epochDay = nextDay, amountMl = 800, loggedAtMs = next0001Ms)

        val settings = FakeHydrationSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            profileSaved = true,
            profileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30)
        )
        val useCase = buildUseCase(settings = settings)

        val state = useCase.observeHydration(targetDay).first() as HydrationState.Enabled
        assertEquals(targetDay, state.epochDay)
        assertEquals(3700, state.target.targetMl)
        assertEquals(1000, state.progress.loggedMl)
        assertEquals(2700, state.progress.remainingMl)
        assertEquals(27, state.progress.percent)
        assertFalse(state.progress.exceeded)
    }

    @Test
    fun `food water scales water_g by diary serving grams and ignores missing nutrients`() = runBlocking {
        val epochDay = 20050L
        val diaryRepo = TrackingDiaryRepository().apply {
            setEntries(
                epochDay,
                listOf(
                    DiaryEntryEntity(
                        id = 1L,
                        date = epochDay,
                        meal = "BREAKFAST",
                        foodId = "USDA:1001",
                        foodName = "Apple",
                        grams = 200.0, // 85.5 g / 100g -> 171.0 ml
                        servingLabel = "g",
                        servingAmount = 200.0
                    ),
                    DiaryEntryEntity(
                        id = 2L,
                        date = epochDay,
                        meal = "LUNCH",
                        foodId = "CUSTOM:2",
                        foodName = "Soup",
                        grams = 300.0, // 90.0 g / 100g -> 270.0 ml
                        servingLabel = "g",
                        servingAmount = 300.0
                    ),
                    DiaryEntryEntity(
                        id = 3L,
                        date = epochDay,
                        meal = "DINNER",
                        foodId = "USDA:NO_WATER",
                        foodName = "Oil",
                        grams = 50.0, // missing water_g -> 0 ml
                        servingLabel = "g",
                        servingAmount = 50.0
                    )
                )
            )
        }
        val foodsRepo = TrackingFoodsRepository(
            nutrientRows = listOf(
                FoodNutrientAmount(foodId = "USDA:1001", nutrientKey = "water_g", amountPer100g = 85.5),
                FoodNutrientAmount(foodId = "CUSTOM:2", nutrientKey = "water_g", amountPer100g = 90.0)
            )
        )
        val settings = FakeHydrationSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            profileSaved = true,
            profileSettings = ProfileSettings(sex = Sex.FEMALE, ageYears = 30)
        )

        val useCase = buildUseCase(
            settings = settings,
            diaryRepo = diaryRepo,
            foodsRepo = foodsRepo
        )
        val state = useCase.observeHydration(epochDay).first() as HydrationState.Enabled

        // Total food water = 171 + 270 = 441 ml
        // Female 19-30 AI = 2700 ml -> 2700 - 441 = 2259 -> rounds to nearest 50 = 2250 ml
        assertEquals(setOf("water_g"), foodsRepo.lastRequestedKeys)
        assertEquals(441, state.target.foodWaterMl)
        assertEquals(2250, state.target.targetMl)
    }

    @Test
    fun `training day detects logged set with reps or duration gt 0 and ignores zero or null sets`() = runBlocking {
        val epochDay = 20050L
        val settings = FakeHydrationSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            trainingExtraMl = 500,
            profileSaved = true,
            profileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30)
        )
        val workoutRepo = TrackingWorkoutLogRepository()
        val useCase = buildUseCase(settings = settings, workoutRepo = workoutRepo)

        // Planned exercise with 0 reps and null duration -> NOT a training day
        workoutRepo.setWorkout(
            epochDay,
            WorkoutSessionWithExercises(
                session = WorkoutSessionEntity(id = 1L, date = epochDay),
                exercises = listOf(
                    WorkoutExerciseWithSets(
                        exercise = WorkoutExerciseEntity(
                            id = 10L,
                            sessionId = 1L,
                            exerciseKey = "squat",
                            exerciseName = "Squat",
                            position = 0
                        ),
                        sets = listOf(
                            WorkoutSetEntity(id = 100L, workoutExerciseId = 10L, position = 0, reps = 0, durationSeconds = null)
                        )
                    )
                )
            )
        )
        val restState = useCase.observeHydration(epochDay).first() as HydrationState.Enabled
        assertFalse(restState.isTrainingDay)
        assertEquals(3700, restState.target.targetMl)

        // Set with reps > 0 -> IS a training day
        workoutRepo.setWorkout(
            epochDay,
            WorkoutSessionWithExercises(
                session = WorkoutSessionEntity(id = 1L, date = epochDay),
                exercises = listOf(
                    WorkoutExerciseWithSets(
                        exercise = WorkoutExerciseEntity(
                            id = 10L,
                            sessionId = 1L,
                            exerciseKey = "squat",
                            exerciseName = "Squat",
                            position = 0
                        ),
                        sets = listOf(
                            WorkoutSetEntity(id = 101L, workoutExerciseId = 10L, position = 0, reps = 5, durationSeconds = null)
                        )
                    )
                )
            )
        )
        val repsTrainingState = useCase.observeHydration(epochDay).first() as HydrationState.Enabled
        assertTrue(repsTrainingState.isTrainingDay)
        assertEquals(4200, repsTrainingState.target.targetMl)

        // Set with durationSeconds > 0 (and null reps) -> IS a training day
        workoutRepo.setWorkout(
            epochDay,
            WorkoutSessionWithExercises(
                session = WorkoutSessionEntity(id = 1L, date = epochDay),
                exercises = listOf(
                    WorkoutExerciseWithSets(
                        exercise = WorkoutExerciseEntity(
                            id = 11L,
                            sessionId = 1L,
                            exerciseKey = "plank",
                            exerciseName = "Plank",
                            position = 0
                        ),
                        sets = listOf(
                            WorkoutSetEntity(id = 102L, workoutExerciseId = 11L, position = 0, reps = null, durationSeconds = 60)
                        )
                    )
                )
            )
        )
        val durationTrainingState = useCase.observeHydration(epochDay).first() as HydrationState.Enabled
        assertTrue(durationTrainingState.isTrainingDay)
        assertEquals(4200, durationTrainingState.target.targetMl)
    }

    @Test
    fun `training day uses Health Connect exercise session and ignores active or total calories`() = runBlocking {
        val epochDay = 20050L
        val settings = FakeHydrationSettings(
            enabled = true,
            mode = HydrationTargetMode.AUTO,
            trainingExtraMl = 500,
            profileSaved = true,
            profileSettings = ProfileSettings(sex = Sex.MALE, ageYears = 30),
            activityExerciseEnabled = true
        )
        val activityRepo = TrackingActivityExtrasRepository()
        val useCase = buildUseCase(settings = settings, activityRepo = activityRepo)

        // Calories present, no exercise sessions -> NOT a training day
        activityRepo.setResult(
            ActivityExtrasDayResult.Loaded(
                summary = ActivityExtrasDaySummary(
                    exercise = null,
                    totalCalories = TotalCaloriesSummary(kcal = 2800.0, sourcePackages = listOf("com.fit"))
                ),
                grantedMetrics = setOf(ActivityExtraMetric.TOTAL_CALORIES),
                missingMetrics = emptySet(),
                readAt = Instant.now()
            )
        )
        val caloriesOnlyState = useCase.observeHydration(epochDay).first() as HydrationState.Enabled
        assertFalse(caloriesOnlyState.isTrainingDay)
        assertEquals(3700, caloriesOnlyState.target.targetMl)

        // Exercise session present -> IS a training day
        activityRepo.setResult(
            ActivityExtrasDayResult.Loaded(
                summary = ActivityExtrasDaySummary(
                    exercise = ExerciseDaySummary(
                        sessions = listOf(
                            ExerciseSessionSummary(
                                startTime = Instant.ofEpochSecond(1_700_000_000),
                                endTime = Instant.ofEpochSecond(1_700_002_400),
                                durationMinutes = 40,
                                category = ExerciseTypeCategory.RUNNING,
                                title = "Evening Run",
                                sourcePackage = "com.fit"
                            )
                        ),
                        sourcePackage = "com.fit",
                        otherSourcesHidden = false,
                        truncated = false
                    )
                ),
                grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
                missingMetrics = emptySet(),
                readAt = Instant.now()
            )
        )
        val hcTrainingState = useCase.observeHydration(epochDay).first() as HydrationState.Enabled
        assertTrue(hcTrainingState.isTrainingDay)
        assertEquals(4200, hcTrainingState.target.targetMl)
    }

    @Test
    fun `AppContainer resolves hydrationUseCase and respects unsaved profile estimate`() = runBlocking {
        val container = DefaultAppContainer(context)
        container.appSettings.setHydrationEnabled(true)
        container.appSettings.setHydrationTargetMode(HydrationTargetMode.AUTO)
        container.appSettings.setProfileSaved(false)
        container.appSettings.setHydrationVolumeUnit(HydrationVolumeUnit.FL_OZ)

        val state = container.hydrationUseCase.observeHydration(20050L).first() as HydrationState.Enabled
        assertEquals(2500, state.target.targetMl)
        assertTrue(state.target.isEstimate)
        assertEquals(HydrationVolumeUnit.FL_OZ, state.unit)
        assertEquals(listOf(237, 473, 710), state.presets.map { it.amountMl })
    }
}
