package com.example.di

import android.content.Context
import com.example.customfoods.data.CustomFoodDatabase
import com.example.customfoods.data.CustomFoodsRepository
import com.example.customfoods.data.DefaultCustomFoodsRepository
import com.example.diary.data.DefaultDiaryRepository
import com.example.diary.data.DiaryRepository
import com.example.diary.data.UserDatabase
import com.example.foods.data.DefaultFoodsRepository
import com.example.foods.data.FoodDao
import com.example.foods.data.FoodDatabase
import com.example.foods.data.FoodsRepository
import com.example.foods.data.RoutingFoodsRepository
import com.example.settings.data.AppSettings
import com.example.settings.data.DefaultAppSettings
import com.example.targets.data.DefaultNutrientTargetsRepository
import com.example.targets.data.DefaultReferenceValuesRepository
import com.example.targets.data.NutrientTargetsRepository
import com.example.targets.data.ReferenceValuesRepository
import com.example.workouts.data.AndroidAssetPackReader
import com.example.workouts.data.DefaultExerciseRepository
import com.example.workouts.data.ExerciseDatabase
import com.example.workouts.data.ExerciseImporter
import com.example.workouts.data.ExerciseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

interface AppContainer {
    val exerciseRepository: ExerciseRepository
    val foodsRepository: FoodsRepository
    val customFoodsRepository: CustomFoodsRepository
    val diaryRepository: DiaryRepository
    val foodDao: FoodDao
    val appSettings: AppSettings
    val referenceValuesRepository: ReferenceValuesRepository
    val nutrientTargetsRepository: NutrientTargetsRepository
    val workoutLogRepository: com.example.workoutlog.data.WorkoutLogRepository
    val routineRepository: com.example.routines.data.RoutineRepository
    val openFoodFactsClient: com.example.scanner.data.OpenFoodFactsClient
    val barcodeResolver: com.example.scanner.domain.BarcodeResolver
    val glbAssetSource: com.example.muscle3d.domain.GlbAssetSource
    val muscle3dMeshMapProvider: com.example.muscle3d.domain.Muscle3dMeshMapProvider
    val submuscleMapProvider: com.example.muscle3d.domain.SubmuscleMapProvider
    val muscleInfoProvider: com.example.muscle3d.domain.MuscleInfoProvider
    val exportDataGatherer: com.example.export.domain.ExportDataGatherer
    val healthConnectGateway: com.example.healthconnect.domain.HealthConnectGateway
    val backupRestoreRepository: com.example.backup.data.BackupRestoreGateway
    val weightEntryRepository: com.example.weight.data.WeightEntryRepository
    val nutritionTrendRepository: com.example.nutritiontrend.data.NutritionTrendRepository
    val savedMealsRepository: com.example.savedmeals.data.SavedMealsRepository
    val recipeRepository: com.example.recipes.data.RecipeRepository
    val bundledRecipeImporter: com.example.recipes.bundled.data.BundledImporter
    val restTimerController: com.example.workoutlog.timer.RestTimerController
        get() = com.example.workoutlog.timer.DefaultRestTimerController(appSettings = appSettings)
    val launcherIconManager: com.example.settings.icon.LauncherIconManager
        get() = com.example.settings.icon.NoOpLauncherIconManager
    val trackerEnergyRepository: com.example.energy.data.TrackerEnergyRepository
        get() = com.example.energy.data.NoOpTrackerEnergyRepository
    val vitalsRepository: com.example.vitals.data.VitalsRepository
        get() = com.example.vitals.data.NoOpVitalsRepository
    val activityExtrasRepository: com.example.activityextras.data.ActivityExtrasRepository
        get() = com.example.activityextras.data.NoOpActivityExtrasRepository
    val reminderScheduler: com.example.reminders.data.ReminderScheduler
        get() = com.example.reminders.data.NoOpReminderScheduler
    val reminderNavTargetHolder: com.example.reminders.domain.ReminderNavTargetHolder
        get() = com.example.reminders.domain.ReminderNavTargetHolder()
    val lastKnownTrackerEnergyStore: com.example.widget.domain.LastKnownTrackerEnergyStore
        get() = com.example.widget.domain.NoOpLastKnownTrackerEnergyStore
    val bodyMeasurementRepository: com.example.bodymeasurements.data.BodyMeasurementRepository
        get() = com.example.bodymeasurements.data.NoOpBodyMeasurementRepository
    val bodyMeasurementSyncUseCase: com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase
        get() = com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase(
            gateway = healthConnectGateway,
            bodyMeasurementRepository = bodyMeasurementRepository,
            weightEntryRepository = weightEntryRepository,
            appSettings = appSettings
        )
    val bodyMeasurementAdoptionManager: com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager
        get() = com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager(
            bodyMeasurementRepository = bodyMeasurementRepository,
            weightEntryRepository = weightEntryRepository,
            appSettings = appSettings
        )
    val nutritionSyncRepository: com.example.healthconnect.nutrition.data.NutritionSyncRepository
        get() = com.example.healthconnect.nutrition.data.NoOpNutritionSyncRepository
    val nutritionSyncCoordinator: com.example.healthconnect.nutrition.domain.NutritionSyncCoordinator
        get() = com.example.healthconnect.nutrition.domain.NoOpNutritionSyncCoordinator
    val hydrationSyncRepository: com.example.healthconnect.hydration.data.HydrationSyncRepository
        get() = com.example.healthconnect.hydration.data.NoOpHydrationSyncRepository
    val hydrationSyncCoordinator: com.example.healthconnect.hydration.domain.HydrationSyncCoordinator
        get() = com.example.healthconnect.hydration.domain.NoOpHydrationSyncCoordinator
    val waterLogRepository: com.example.hydration.data.WaterLogRepository
        get() = com.example.hydration.data.NoOpWaterLogRepository
    val favoritesRepository: com.example.favorites.data.FavoritesRepository
        get() = com.example.favorites.data.NoOpFavoritesRepository
    val safetyNotesRepository: com.example.safety.data.SafetyNotesRepository
        get() = com.example.safety.data.NoOpSafetyNotesRepository
    val hydrationUseCase: com.example.hydration.domain.HydrationUseCase
        get() = com.example.hydration.domain.HydrationUseCase(
            appSettings = appSettings,
            waterLogRepository = waterLogRepository,
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            referenceValuesRepository = referenceValuesRepository,
            workoutLogRepository = workoutLogRepository,
            activityExtrasRepository = activityExtrasRepository
        )
}

class DefaultAppContainer(private val context: Context) : AppContainer {

    private val nutritionSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hydrationSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val exerciseDatabase: ExerciseDatabase by lazy {
        ExerciseDatabase.getDatabase(context)
    }

    private val foodDatabase: FoodDatabase by lazy {
        FoodDatabase.getDatabase(context)
    }

    private val userDatabase: UserDatabase by lazy {
        UserDatabase.getDatabase(context)
    }

    private val customFoodDatabase: CustomFoodDatabase by lazy {
        CustomFoodDatabase.getDatabase(context)
    }

    private val healthConnectSyncDatabase: com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase by lazy {
        com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase.getDatabase(context)
    }

    override val exerciseRepository: ExerciseRepository by lazy {
        DefaultExerciseRepository(
            exerciseDao = exerciseDatabase.exerciseDao(),
            importer = ExerciseImporter(
                exerciseDao = exerciseDatabase.exerciseDao(),
                assetPackReader = AndroidAssetPackReader(context.assets)
            )
        )
    }

    override val customFoodsRepository: CustomFoodsRepository by lazy {
        DefaultCustomFoodsRepository(
            customFoodDao = customFoodDatabase.customFoodDao(),
            onFoodDeleted = { foodId -> favoritesRepository.removeFavorite(foodId) }
        )
    }

    override val foodDao: FoodDao by lazy {
        foodDatabase.foodDao()
    }

    private val defaultFoodsRepository: FoodsRepository by lazy {
        DefaultFoodsRepository(context, foodDatabase)
    }

    override val foodsRepository: FoodsRepository by lazy {
        RoutingFoodsRepository(
            defaultFoodsRepository = defaultFoodsRepository,
            customFoodsRepository = customFoodsRepository,
            foodDao = foodDao
        )
    }

    override val diaryRepository: DiaryRepository by lazy {
        DefaultDiaryRepository(userDatabase.diaryDao(), userDatabase)
    }

    override val appSettings: AppSettings by lazy {
        DefaultAppSettings(context)
    }

    override val referenceValuesRepository: ReferenceValuesRepository by lazy {
        DefaultReferenceValuesRepository(context)
    }

    override val nutrientTargetsRepository: NutrientTargetsRepository by lazy {
        DefaultNutrientTargetsRepository(context)
    }

    override val workoutLogRepository: com.example.workoutlog.data.WorkoutLogRepository by lazy {
        com.example.workoutlog.data.DefaultWorkoutLogRepository(userDatabase.workoutLogDao())
    }

    override val routineRepository: com.example.routines.data.RoutineRepository by lazy {
        com.example.routines.data.DefaultRoutineRepository(
            database = userDatabase,
            dao = userDatabase.routineDao(),
            workoutLogRepository = workoutLogRepository
        )
    }

    override val openFoodFactsClient: com.example.scanner.data.OpenFoodFactsClient by lazy {
        com.example.scanner.data.HttpsOpenFoodFactsClient()
    }

    override val barcodeResolver: com.example.scanner.domain.BarcodeResolver by lazy {
        com.example.scanner.domain.ChainedBarcodeResolver(
            localRepository = foodsRepository,
            openFoodFactsClient = openFoodFactsClient,
            isOnlineLookupEnabled = { appSettings.onlineBarcodeLookupEnabled.value }
        )
    }

    override val glbAssetSource: com.example.muscle3d.domain.GlbAssetSource by lazy {
        com.example.muscle3d.domain.AssetManagerGlbAssetSource(context)
    }

    override val muscle3dMeshMapProvider: com.example.muscle3d.domain.Muscle3dMeshMapProvider by lazy {
        com.example.muscle3d.domain.CachedMuscle3dMeshMapProvider(
            source = com.example.muscle3d.domain.AssetManagerMeshMapSource(context)
        )
    }

    override val submuscleMapProvider: com.example.muscle3d.domain.SubmuscleMapProvider by lazy {
        com.example.muscle3d.domain.CachedSubmuscleMapProvider(
            source = com.example.muscle3d.domain.AssetManagerSubmuscleMapSource(context)
        )
    }

    override val muscleInfoProvider: com.example.muscle3d.domain.MuscleInfoProvider by lazy {
        com.example.muscle3d.domain.CachedMuscleInfoProvider(
            source = com.example.muscle3d.domain.AssetManagerMuscleInfoSource(context)
        )
    }

    override val exportDataGatherer: com.example.export.domain.ExportDataGatherer by lazy {
        val resolvePdfLanguage = {
            com.example.export.domain.PdfLocaleResolver.resolveLanguage(
                appLanguage = appSettings.appLanguage.value,
                systemLocale = com.example.util.LocaleHelper.resolveSystemLocale(context),
                arabicPdfEnabled = appSettings.arabicPdfEnabled.value
            )
        }
        com.example.export.domain.ExportDataGatherer(
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            workoutLogRepository = workoutLogRepository,
            exerciseRepository = exerciseRepository,
            appSettings = appSettings,
            referenceValuesRepository = referenceValuesRepository,
            nutrientTargetsRepository = nutrientTargetsRepository,
            weightEntryRepository = weightEntryRepository,
            trackerEnergyRepository = trackerEnergyRepository,
            healthConnectGateway = healthConnectGateway,
            customFoodsRepository = customFoodsRepository,
            recipeRepository = recipeRepository,
            foodSuggestionSource = com.example.export.domain.RoomFoodSuggestionSource(
                diaryRepository, foodsRepository, customFoodsRepository, recipeRepository
            ),
            observationTextResolver = com.example.export.domain.AndroidPdfObservationTextResolver(
                context = context,
                resolvePdfLanguage = resolvePdfLanguage
            ),
            pdfStringProvider = com.example.export.domain.AndroidPdfStringProvider(
                baseContext = context,
                resolvePdfLanguage = resolvePdfLanguage
            ),
            englishObservationTextResolver = com.example.export.domain.AndroidPdfObservationTextResolver(
                context = context,
                resolvePdfLanguage = { com.example.export.domain.PdfLanguage.EN }
            ),
            englishPdfStringProvider = com.example.export.domain.AndroidPdfStringProvider(
                baseContext = context,
                resolvePdfLanguage = { com.example.export.domain.PdfLanguage.EN }
            ),
            pdfFontLoader = { com.example.export.domain.PdfArabicFonts.loadOrNull(context) },
            bodyMeasurementRepository = bodyMeasurementRepository,
            arabicObservationTextResolver = com.example.export.domain.AndroidPdfObservationTextResolver(
                context = context,
                resolvePdfLanguage = { com.example.export.domain.PdfLanguage.AR }
            ),
            arabicPdfStringProvider = com.example.export.domain.AndroidPdfStringProvider(
                baseContext = context,
                resolvePdfLanguage = { com.example.export.domain.PdfLanguage.AR }
            )
        )
    }

    override val healthConnectGateway: com.example.healthconnect.domain.HealthConnectGateway by lazy {
        com.example.healthconnect.domain.RealHealthConnectGateway(context = context)
    }

    override val backupRestoreRepository: com.example.backup.data.BackupRestoreGateway by lazy {
        com.example.backup.data.BackupRestoreEngine(context = context)
    }

    override val weightEntryRepository: com.example.weight.data.WeightEntryRepository by lazy {
        com.example.weight.data.DefaultWeightEntryRepository(userDatabase.weightEntryDao())
    }

    override val nutritionTrendRepository: com.example.nutritiontrend.data.NutritionTrendRepository by lazy {
        com.example.nutritiontrend.data.DefaultNutritionTrendRepository(
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository
        )
    }

    override val savedMealsRepository: com.example.savedmeals.data.SavedMealsRepository by lazy {
        com.example.savedmeals.data.DefaultSavedMealsRepository(
            dao = userDatabase.savedMealDao()
        )
    }

    override val recipeRepository: com.example.recipes.data.RecipeRepository by lazy {
        com.example.recipes.data.DefaultRecipeRepository(
            database = customFoodDatabase,
            recipeDao = customFoodDatabase.recipeDao(),
            customFoodsRepository = customFoodsRepository,
            foodsRepository = foodsRepository
        )
    }

    override val bundledRecipeImporter: com.example.recipes.bundled.data.BundledImporter by lazy {
        com.example.recipes.bundled.data.BundledImporter(
            assetManager = context.assets,
            database = customFoodDatabase,
            recipeDao = customFoodDatabase.recipeDao(),
            bundledRecipeDao = customFoodDatabase.bundledRecipeDao(),
            customFoodsRepository = customFoodsRepository,
            foodsRepository = foodsRepository
        )
    }

    override val restTimerController: com.example.workoutlog.timer.RestTimerController by lazy {
        com.example.workoutlog.timer.DefaultRestTimerController(
            appSettings = appSettings,
            timeSource = com.example.workoutlog.timer.SystemTimeSource,
            vibrator = com.example.workoutlog.timer.AndroidRestTimerVibrator(context)
        )
    }

    override val launcherIconManager: com.example.settings.icon.LauncherIconManager by lazy {
        com.example.settings.icon.DefaultLauncherIconManager(context = context)
    }

    override val trackerEnergyRepository: com.example.energy.data.TrackerEnergyRepository by lazy {
        com.example.energy.data.DefaultTrackerEnergyRepository(
            appSettings = appSettings,
            healthConnectGateway = healthConnectGateway
        )
    }

    override val vitalsRepository: com.example.vitals.data.VitalsRepository by lazy {
        com.example.vitals.data.DefaultVitalsRepository(
            appSettings = appSettings,
            healthConnectGateway = healthConnectGateway
        )
    }

    override val activityExtrasRepository: com.example.activityextras.data.ActivityExtrasRepository by lazy {
        com.example.activityextras.data.DefaultActivityExtrasRepository(
            appSettings = appSettings,
            healthConnectGateway = healthConnectGateway
        )
    }

    override val reminderNavTargetHolder: com.example.reminders.domain.ReminderNavTargetHolder by lazy {
        com.example.reminders.domain.ReminderNavTargetHolder()
    }

    override val reminderScheduler: com.example.reminders.data.ReminderScheduler by lazy {
        com.example.reminders.data.AndroidReminderScheduler(
            context = context,
            appSettings = appSettings
        )
    }

    override val lastKnownTrackerEnergyStore: com.example.widget.domain.LastKnownTrackerEnergyStore by lazy {
        com.example.widget.domain.SharedPrefsLastKnownTrackerEnergyStore(context)
    }

    override val bodyMeasurementRepository: com.example.bodymeasurements.data.BodyMeasurementRepository by lazy {
        com.example.bodymeasurements.data.DefaultBodyMeasurementRepository(
            dao = userDatabase.bodyMeasurementDao()
        )
    }

    override val bodyMeasurementSyncUseCase: com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase by lazy {
        val pm = context.packageManager
        com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase(
            gateway = healthConnectGateway,
            bodyMeasurementRepository = bodyMeasurementRepository,
            weightEntryRepository = weightEntryRepository,
            appSettings = appSettings,
            appLabelLookup = { pkg ->
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (_: Exception) {
                    null
                }
            }
        )
    }

    override val bodyMeasurementAdoptionManager: com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager by lazy {
        com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager(
            bodyMeasurementRepository = bodyMeasurementRepository,
            weightEntryRepository = weightEntryRepository,
            appSettings = appSettings
        )
    }

    override val nutritionSyncRepository: com.example.healthconnect.nutrition.data.NutritionSyncRepository by lazy {
        com.example.healthconnect.nutrition.data.DefaultNutritionSyncRepository(
            dao = healthConnectSyncDatabase.nutritionSyncDao()
        )
    }

    override val nutritionSyncCoordinator: com.example.healthconnect.nutrition.domain.NutritionSyncCoordinator by lazy {
        com.example.healthconnect.nutrition.domain.DefaultNutritionSyncCoordinator(
            gateway = healthConnectGateway,
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            nutritionSyncRepository = nutritionSyncRepository,
            appSettings = appSettings,
            scope = nutritionSyncScope
        )
    }

    override val hydrationSyncRepository: com.example.healthconnect.hydration.data.HydrationSyncRepository by lazy {
        com.example.healthconnect.hydration.data.DefaultHydrationSyncRepository(
            dao = healthConnectSyncDatabase.hydrationSyncDao()
        )
    }

    override val hydrationSyncCoordinator: com.example.healthconnect.hydration.domain.HydrationSyncCoordinator by lazy {
        com.example.healthconnect.hydration.domain.DefaultHydrationSyncCoordinator(
            gateway = healthConnectGateway,
            waterLogRepository = waterLogRepository,
            hydrationSyncRepository = hydrationSyncRepository,
            appSettings = appSettings,
            scope = hydrationSyncScope
        )
    }

    override val waterLogRepository: com.example.hydration.data.WaterLogRepository by lazy {
        com.example.hydration.data.DefaultWaterLogRepository(
            dao = userDatabase.waterLogDao()
        )
    }

    override val favoritesRepository: com.example.favorites.data.FavoritesRepository by lazy {
        com.example.favorites.data.DefaultFavoritesRepository(
            dao = userDatabase.favoriteFoodDao()
        )
    }

    override val safetyNotesRepository: com.example.safety.data.SafetyNotesRepository by lazy {
        com.example.safety.data.DefaultSafetyNotesRepository(context)
    }

    override val hydrationUseCase: com.example.hydration.domain.HydrationUseCase by lazy {
        com.example.hydration.domain.HydrationUseCase(
            appSettings = appSettings,
            waterLogRepository = waterLogRepository,
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            referenceValuesRepository = referenceValuesRepository,
            workoutLogRepository = workoutLogRepository,
            activityExtrasRepository = activityExtrasRepository
        )
    }
}
