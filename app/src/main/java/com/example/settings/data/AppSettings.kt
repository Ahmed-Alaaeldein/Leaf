package com.example.settings.data

import android.content.Context
import android.content.SharedPreferences
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.BmrFormula
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.ProfileData
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import com.example.settings.domain.WeightUnit
import com.example.reminders.domain.RemindersCodec
import com.example.reminders.domain.RemindersConfig
import com.example.ui.glass.GlassForceTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    LIGHT,
    DARK
}

enum class AppVisualTheme {
    CLASSIC,
    EDITORIAL
}

private val DEFAULT_APP_VISUAL_THEME_FLOW: StateFlow<AppVisualTheme> =
    MutableStateFlow(AppVisualTheme.CLASSIC)

enum class MuscleMapLook {
    ORIGINAL,
    STUDIO
}

private val DEFAULT_MUSCLE_MAP_LOOK_FLOW: StateFlow<MuscleMapLook> =
    MutableStateFlow(MuscleMapLook.ORIGINAL)

enum class AppLanguage {
    SYSTEM,
    ENGLISH,
    ARABIC
}

private val DEFAULT_APP_LANGUAGE_FLOW: StateFlow<AppLanguage> =
    MutableStateFlow(AppLanguage.SYSTEM)

enum class WorkoutsTabMode {
    LIBRARY,
    WORKOUT,
    ROUTINES
}

enum class MuscleMapDisplayMode {
    MODE_2D,
    MODE_3D
}

enum class MuscleMappingMode {
    GROUPS,
    DETAILED
}

enum class TrackerEnergyMode {
    EXTRA_ROOM,
    DYNAMIC_BUDGET
}

enum class VitalsTempUnit {
    CELSIUS,
    FAHRENHEIT
}

enum class VitalsGlucoseUnit {
    MG_DL,
    MMOL_L
}

enum class DistanceUnit {
    KILOMETERS,
    MILES
}

enum class CircumferenceUnit {
    CM,
    IN
}

enum class HydrationTargetMode {
    AUTO,
    CUSTOM
}

enum class HydrationVolumeUnit {
    ML,
    FL_OZ
}


data class ProfileSettings(
    val sex: Sex = Sex.MALE,
    val ageYears: Int? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val bmrFormula: BmrFormula = BmrFormula.MIFFLIN_ST_JEOR,
    val activityLevel: ActivityLevel = ActivityLevel.SEDENTARY,
    val customActivityKcal: Double? = null,
    val goal: WeightGoal = WeightGoal.MAINTAIN,
    val goalRateKgPerWeek: Double = 0.5,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val heightUnit: HeightUnit = HeightUnit.CM
) {
    fun toProfileData(): ProfileData {
        return ProfileData(
            sex = sex,
            ageYears = ageYears,
            heightCm = heightCm,
            weightKg = weightKg,
            bodyFatPercent = bodyFatPercent,
            bmrFormula = bmrFormula,
            activityLevel = activityLevel,
            customActivityKcal = customActivityKcal,
            goal = goal,
            goalRateKgPerWeek = goalRateKgPerWeek
        )
    }
}

interface AppSettings {
    val themeMode: StateFlow<ThemeMode>
    fun setThemeMode(mode: ThemeMode)

    val appVisualTheme: StateFlow<AppVisualTheme>
        get() = DEFAULT_APP_VISUAL_THEME_FLOW
    fun setAppVisualTheme(theme: AppVisualTheme) {}

    val muscleMapLook: StateFlow<MuscleMapLook>
        get() = DEFAULT_MUSCLE_MAP_LOOK_FLOW
    fun setMuscleMapLook(look: MuscleMapLook) {}

    val appLanguage: StateFlow<AppLanguage>
        get() = DEFAULT_APP_LANGUAGE_FLOW
    fun setAppLanguage(language: AppLanguage) {}

    val profileSettings: StateFlow<ProfileSettings>
    fun updateProfileSettings(settings: ProfileSettings)

    val profileSaved: StateFlow<Boolean>
    fun setProfileSaved(saved: Boolean)

    val firstRunDone: StateFlow<Boolean>
    fun setFirstRunDone(done: Boolean)
    fun isFirstRunDoneSync(): Boolean

    val calorieTargetKcal: StateFlow<Double?>
    fun setCalorieTargetKcal(target: Double?)

    val energyMigrationPromptDone: StateFlow<Boolean>
    fun setEnergyMigrationPromptDone(done: Boolean)

    val foodSourceFilter: StateFlow<String>
    fun setFoodSourceFilter(source: String)

    val exerciseSourceFilter: StateFlow<String>
    fun setExerciseSourceFilter(source: String)

    val workoutsTabMode: StateFlow<WorkoutsTabMode>
    fun setWorkoutsTabMode(mode: WorkoutsTabMode)

    val muscleMapCollapsed: StateFlow<Boolean>
    fun setMuscleMapCollapsed(collapsed: Boolean)

    val muscleMapDisplayMode: StateFlow<MuscleMapDisplayMode>
        get() = MutableStateFlow(MuscleMapDisplayMode.MODE_2D)
    fun setMuscleMapDisplayMode(mode: MuscleMapDisplayMode) {}

    val onlineBarcodeLookupEnabled: StateFlow<Boolean>
    fun setOnlineBarcodeLookupEnabled(enabled: Boolean)

    val muscleMappingMode: StateFlow<MuscleMappingMode>
        get() = MutableStateFlow(MuscleMappingMode.GROUPS)
    fun setMuscleMappingMode(mode: MuscleMappingMode) {}

    val restTimerAutoStart: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setRestTimerAutoStart(enabled: Boolean) {}

    val restTimerDefaultSeconds: StateFlow<Int>
        get() = MutableStateFlow(DEFAULT_REST_TIMER_SECONDS)
    fun setRestTimerDefaultSeconds(seconds: Int) {}

    val restTimerVibrate: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setRestTimerVibrate(enabled: Boolean) {}

    val trackerEnergyEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setTrackerEnergyEnabled(enabled: Boolean) {}

    val trackerEnergyMode: StateFlow<TrackerEnergyMode>
        get() = MutableStateFlow(TrackerEnergyMode.EXTRA_ROOM)
    fun setTrackerEnergyMode(mode: TrackerEnergyMode) {}

    val vitalsDataEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setVitalsDataEnabled(enabled: Boolean) {}

    val vitalsTempUnit: StateFlow<VitalsTempUnit>
        get() = MutableStateFlow(VitalsTempUnit.CELSIUS)
    fun setVitalsTempUnit(unit: VitalsTempUnit) {}

    val vitalsGlucoseUnit: StateFlow<VitalsGlucoseUnit>
        get() = MutableStateFlow(VitalsGlucoseUnit.MG_DL)
    fun setVitalsGlucoseUnit(unit: VitalsGlucoseUnit) {}

    val activityDistanceEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setActivityDistanceEnabled(enabled: Boolean) {}

    val activityExerciseEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setActivityExerciseEnabled(enabled: Boolean) {}

    val activityTotalCaloriesEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setActivityTotalCaloriesEnabled(enabled: Boolean) {}

    val distanceUnit: StateFlow<DistanceUnit>
        get() = MutableStateFlow(DistanceUnit.KILOMETERS)
    fun setDistanceUnit(unit: DistanceUnit) {}

    val remindersConfig: StateFlow<RemindersConfig>
        get() = MutableStateFlow(RemindersConfig())
    fun setRemindersConfig(config: RemindersConfig) {}

    val developerOptionsUnlocked: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setDeveloperOptionsUnlocked(unlocked: Boolean) {}

    // Deprecated: PDF language is chosen per export (Phase 53F); kept so old backups restore.
    val arabicPdfEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setArabicPdfEnabled(enabled: Boolean) {}

    val bodyMeasurementsHcEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setBodyMeasurementsHcEnabled(enabled: Boolean) {}

    val circumferenceUnit: StateFlow<CircumferenceUnit>
        get() = MutableStateFlow(CircumferenceUnit.CM)
    fun setCircumferenceUnit(unit: CircumferenceUnit) {}

    val bodyMeasurementsLastSyncMs: StateFlow<Long?>
        get() = MutableStateFlow(null)
    fun setBodyMeasurementsLastSyncMs(timestampMs: Long?) {}

    val hcNutritionWriteEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setHcNutritionWriteEnabled(enabled: Boolean) {}

    val hcNutritionLastWriteMs: StateFlow<Long?>
        get() = MutableStateFlow(null)
    fun setHcNutritionLastWriteMs(timestampMs: Long?) {}

    val hcHydrationWriteEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setHcHydrationWriteEnabled(enabled: Boolean) {}

    val hcHydrationLastWriteMs: StateFlow<Long?>
        get() = MutableStateFlow(null)
    fun setHcHydrationLastWriteMs(timestampMs: Long?) {}

    val hydrationEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setHydrationEnabled(enabled: Boolean) {}

    val hydrationTargetMode: StateFlow<HydrationTargetMode>
        get() = MutableStateFlow(HydrationTargetMode.AUTO)
    fun setHydrationTargetMode(mode: HydrationTargetMode) {}

    val hydrationCustomTargetMl: StateFlow<Int>
        get() = MutableStateFlow(DEFAULT_HYDRATION_CUSTOM_TARGET_ML)
    fun setHydrationCustomTargetMl(targetMl: Int) {}

    val hydrationTrainingExtraMl: StateFlow<Int>
        get() = MutableStateFlow(DEFAULT_HYDRATION_TRAINING_EXTRA_ML)
    fun setHydrationTrainingExtraMl(extraMl: Int) {}

    val hydrationVolumeUnit: StateFlow<HydrationVolumeUnit>
        get() = MutableStateFlow(HydrationVolumeUnit.ML)
    fun setHydrationVolumeUnit(unit: HydrationVolumeUnit) {}

    val safetyConditionMode: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setSafetyConditionMode(enabled: Boolean) {}

    val liquidGlassBarEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setLiquidGlassBarEnabled(enabled: Boolean) {}

    val liquidGlassReduceOnPowerSave: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setLiquidGlassReduceOnPowerSave(enabled: Boolean) {}

    val liquidGlassForceTier: StateFlow<GlassForceTier>
        get() = MutableStateFlow(GlassForceTier.NONE)
    fun setLiquidGlassForceTier(tier: GlassForceTier) {}

    val muscle3dTextureViewEnabled: StateFlow<Boolean>
        get() = MutableStateFlow(false)
    fun setMuscle3dTextureViewEnabled(enabled: Boolean) {}

    val composeContentCaptureDisabled: StateFlow<Boolean>
        get() = MutableStateFlow(true)
    fun setComposeContentCaptureDisabled(disabled: Boolean) {}

    companion object {
        const val REST_TIMER_MIN_SECONDS = 15
        const val REST_TIMER_MAX_SECONDS = 600
        const val REST_TIMER_STEP_SECONDS = 15
        const val DEFAULT_REST_TIMER_SECONDS = 90

        const val DEFAULT_HYDRATION_CUSTOM_TARGET_ML = 2500
        const val HYDRATION_CUSTOM_TARGET_MIN_ML = 500
        const val HYDRATION_CUSTOM_TARGET_MAX_ML = 10_000

        const val DEFAULT_HYDRATION_TRAINING_EXTRA_ML = 500
        const val HYDRATION_TRAINING_EXTRA_MIN_ML = 0
        const val HYDRATION_TRAINING_EXTRA_MAX_ML = 3_000

        fun normalizeRestTimerSeconds(rawSeconds: Int): Int {
            val clamped = rawSeconds.coerceIn(REST_TIMER_MIN_SECONDS, REST_TIMER_MAX_SECONDS)
            return (((clamped + 7) / REST_TIMER_STEP_SECONDS) * REST_TIMER_STEP_SECONDS)
                .coerceIn(REST_TIMER_MIN_SECONDS, REST_TIMER_MAX_SECONDS)
        }

        fun normalizeHydrationCustomTargetMl(rawMl: Int): Int {
            return rawMl.coerceIn(HYDRATION_CUSTOM_TARGET_MIN_ML, HYDRATION_CUSTOM_TARGET_MAX_ML)
        }

        fun normalizeHydrationTrainingExtraMl(rawMl: Int): Int {
            return rawMl.coerceIn(HYDRATION_TRAINING_EXTRA_MIN_ML, HYDRATION_TRAINING_EXTRA_MAX_ML)
        }
    }
}

class DefaultAppSettings internal constructor(
    private val prefs: SharedPreferences,
    private val appContext: Context? = null
) : AppSettings {
    constructor(context: Context) : this(
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        appContext = context.applicationContext ?: context
    )

    private val initialTheme: ThemeMode = run {
        val saved = prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
        try {
            ThemeMode.valueOf(saved ?: ThemeMode.LIGHT.name)
        } catch (_: Exception) {
            ThemeMode.LIGHT
        }
    }

    private val _themeMode = MutableStateFlow(initialTheme)
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val initialVisualTheme: AppVisualTheme = run {
        val saved = prefs.getString(KEY_APP_VISUAL_THEME, AppVisualTheme.CLASSIC.name)
        try {
            AppVisualTheme.valueOf(saved ?: AppVisualTheme.CLASSIC.name)
        } catch (_: Exception) {
            AppVisualTheme.CLASSIC
        }
    }
    private val _appVisualTheme = MutableStateFlow(initialVisualTheme)
    override val appVisualTheme: StateFlow<AppVisualTheme> = _appVisualTheme.asStateFlow()

    private val initialMuscleMapLook: MuscleMapLook = run {
        val saved = prefs.getString(KEY_MUSCLE_MAP_LOOK, MuscleMapLook.ORIGINAL.name)
        try {
            MuscleMapLook.valueOf(saved ?: MuscleMapLook.ORIGINAL.name)
        } catch (_: Exception) {
            MuscleMapLook.ORIGINAL
        }
    }
    private val _muscleMapLook = MutableStateFlow(initialMuscleMapLook)
    override val muscleMapLook: StateFlow<MuscleMapLook> = _muscleMapLook.asStateFlow()

    private val initialAppLanguage: AppLanguage = run {
        val saved = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.name)
        try {
            AppLanguage.valueOf(saved ?: AppLanguage.SYSTEM.name)
        } catch (_: Exception) {
            AppLanguage.SYSTEM
        }
    }
    private val _appLanguage = MutableStateFlow(initialAppLanguage)
    override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _profileSettings = MutableStateFlow(loadProfileSettings())
    override val profileSettings: StateFlow<ProfileSettings> = _profileSettings.asStateFlow()

    private val _profileSaved = MutableStateFlow(prefs.getBoolean(KEY_PROFILE_SAVED, false))
    override val profileSaved: StateFlow<Boolean> = _profileSaved.asStateFlow()

    private val _firstRunDone = MutableStateFlow(prefs.getBoolean(KEY_FIRST_RUN_DONE, false))
    override val firstRunDone: StateFlow<Boolean> = _firstRunDone.asStateFlow()

    private val _calorieTargetKcal = MutableStateFlow(loadCalorieTarget())
    override val calorieTargetKcal: StateFlow<Double?> = _calorieTargetKcal.asStateFlow()

    private val _energyMigrationPromptDone = MutableStateFlow(prefs.getBoolean(KEY_ENERGY_MIGRATION_PROMPT_DONE, false))
    override val energyMigrationPromptDone: StateFlow<Boolean> = _energyMigrationPromptDone.asStateFlow()

    private val _foodSourceFilter = MutableStateFlow(prefs.getString(KEY_FOOD_SOURCE_FILTER, "ALL") ?: "ALL")
    override val foodSourceFilter: StateFlow<String> = _foodSourceFilter.asStateFlow()

    override fun setFoodSourceFilter(source: String) {
        prefs.edit().putString(KEY_FOOD_SOURCE_FILTER, source).apply()
        _foodSourceFilter.value = source
    }

    private val _exerciseSourceFilter = MutableStateFlow(prefs.getString(KEY_EXERCISE_SOURCE_FILTER, "ALL") ?: "ALL")
    override val exerciseSourceFilter: StateFlow<String> = _exerciseSourceFilter.asStateFlow()

    override fun setExerciseSourceFilter(source: String) {
        prefs.edit().putString(KEY_EXERCISE_SOURCE_FILTER, source).apply()
        _exerciseSourceFilter.value = source
    }

    private val initialWorkoutsTabMode: WorkoutsTabMode = run {
        val saved = prefs.getString(KEY_WORKOUTS_TAB_MODE, WorkoutsTabMode.LIBRARY.name)
        try {
            WorkoutsTabMode.valueOf(saved ?: WorkoutsTabMode.LIBRARY.name)
        } catch (_: Exception) {
            WorkoutsTabMode.LIBRARY
        }
    }
    private val _workoutsTabMode = MutableStateFlow(initialWorkoutsTabMode)
    override val workoutsTabMode: StateFlow<WorkoutsTabMode> = _workoutsTabMode.asStateFlow()

    override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {
        _workoutsTabMode.value = mode
        prefs.edit().putString(KEY_WORKOUTS_TAB_MODE, mode.name).apply()
    }

    private val _muscleMapCollapsed = MutableStateFlow(prefs.getBoolean(KEY_MUSCLE_MAP_COLLAPSED, false))
    override val muscleMapCollapsed: StateFlow<Boolean> = _muscleMapCollapsed.asStateFlow()

    override fun setMuscleMapCollapsed(collapsed: Boolean) {
        _muscleMapCollapsed.value = collapsed
        prefs.edit().putBoolean(KEY_MUSCLE_MAP_COLLAPSED, collapsed).apply()
    }

    private val initialMuscleMapDisplayMode: MuscleMapDisplayMode = run {
        val saved = prefs.getString(KEY_MUSCLE_MAP_DISPLAY_MODE, MuscleMapDisplayMode.MODE_2D.name)
        try {
            MuscleMapDisplayMode.valueOf(saved ?: MuscleMapDisplayMode.MODE_2D.name)
        } catch (_: Exception) {
            MuscleMapDisplayMode.MODE_2D
        }
    }
    private val _muscleMapDisplayMode = MutableStateFlow(initialMuscleMapDisplayMode)
    override val muscleMapDisplayMode: StateFlow<MuscleMapDisplayMode> = _muscleMapDisplayMode.asStateFlow()

    override fun setMuscleMapDisplayMode(mode: MuscleMapDisplayMode) {
        if (_muscleMapDisplayMode.value == mode) return
        _muscleMapDisplayMode.value = mode
        prefs.edit().putString(KEY_MUSCLE_MAP_DISPLAY_MODE, mode.name).apply()
    }

    private val _onlineBarcodeLookupEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ONLINE_BARCODE_LOOKUP_ENABLED, true)
    )
    override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = _onlineBarcodeLookupEnabled.asStateFlow()

    override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {
        _onlineBarcodeLookupEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ONLINE_BARCODE_LOOKUP_ENABLED, enabled).apply()
    }

    private val initialMuscleMappingMode: MuscleMappingMode = run {
        val saved = prefs.getString(KEY_MUSCLE_MAPPING_MODE, MuscleMappingMode.GROUPS.name)
        try {
            MuscleMappingMode.valueOf(saved ?: MuscleMappingMode.GROUPS.name)
        } catch (_: Exception) {
            MuscleMappingMode.GROUPS
        }
    }
    private val _muscleMappingMode = MutableStateFlow(initialMuscleMappingMode)
    override val muscleMappingMode: StateFlow<MuscleMappingMode> = _muscleMappingMode.asStateFlow()

    override fun setMuscleMappingMode(mode: MuscleMappingMode) {
        if (_muscleMappingMode.value == mode) return
        _muscleMappingMode.value = mode
        prefs.edit().putString(KEY_MUSCLE_MAPPING_MODE, mode.name).apply()
    }

    private val _restTimerAutoStart = MutableStateFlow(
        prefs.getBoolean(KEY_REST_TIMER_AUTO_START, true)
    )
    override val restTimerAutoStart: StateFlow<Boolean> = _restTimerAutoStart.asStateFlow()

    override fun setRestTimerAutoStart(enabled: Boolean) {
        _restTimerAutoStart.value = enabled
        prefs.edit().putBoolean(KEY_REST_TIMER_AUTO_START, enabled).apply()
    }

    private val _restTimerDefaultSeconds = MutableStateFlow(
        AppSettings.normalizeRestTimerSeconds(
            prefs.getInt(KEY_REST_TIMER_DEFAULT_SECONDS, AppSettings.DEFAULT_REST_TIMER_SECONDS)
        )
    )
    override val restTimerDefaultSeconds: StateFlow<Int> = _restTimerDefaultSeconds.asStateFlow()

    override fun setRestTimerDefaultSeconds(seconds: Int) {
        val normalized = AppSettings.normalizeRestTimerSeconds(seconds)
        _restTimerDefaultSeconds.value = normalized
        prefs.edit().putInt(KEY_REST_TIMER_DEFAULT_SECONDS, normalized).apply()
    }

    private val _restTimerVibrate = MutableStateFlow(
        prefs.getBoolean(KEY_REST_TIMER_VIBRATE, true)
    )
    override val restTimerVibrate: StateFlow<Boolean> = _restTimerVibrate.asStateFlow()

    override fun setRestTimerVibrate(enabled: Boolean) {
        _restTimerVibrate.value = enabled
        prefs.edit().putBoolean(KEY_REST_TIMER_VIBRATE, enabled).apply()
    }

    private val _trackerEnergyEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_TRACKER_ENERGY_ENABLED, false)
    )
    override val trackerEnergyEnabled: StateFlow<Boolean> = _trackerEnergyEnabled.asStateFlow()

    override fun setTrackerEnergyEnabled(enabled: Boolean) {
        _trackerEnergyEnabled.value = enabled
        prefs.edit().putBoolean(KEY_TRACKER_ENERGY_ENABLED, enabled).apply()
    }

    private val initialTrackerEnergyMode: TrackerEnergyMode = run {
        val saved = prefs.getString(KEY_TRACKER_ENERGY_MODE, TrackerEnergyMode.EXTRA_ROOM.name)
        try {
            TrackerEnergyMode.valueOf(saved ?: TrackerEnergyMode.EXTRA_ROOM.name)
        } catch (_: Exception) {
            TrackerEnergyMode.EXTRA_ROOM
        }
    }
    private val _trackerEnergyMode = MutableStateFlow(initialTrackerEnergyMode)
    override val trackerEnergyMode: StateFlow<TrackerEnergyMode> = _trackerEnergyMode.asStateFlow()

    override fun setTrackerEnergyMode(mode: TrackerEnergyMode) {
        if (_trackerEnergyMode.value == mode) return
        _trackerEnergyMode.value = mode
        prefs.edit().putString(KEY_TRACKER_ENERGY_MODE, mode.name).apply()
    }

    private val _vitalsDataEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_VITALS_DATA_ENABLED, false)
    )
    override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsDataEnabled.asStateFlow()

    override fun setVitalsDataEnabled(enabled: Boolean) {
        _vitalsDataEnabled.value = enabled
        prefs.edit().putBoolean(KEY_VITALS_DATA_ENABLED, enabled).apply()
    }

    private val initialVitalsTempUnit: VitalsTempUnit = run {
        val saved = prefs.getString(KEY_VITALS_TEMP_UNIT, VitalsTempUnit.CELSIUS.name)
        try {
            VitalsTempUnit.valueOf(saved ?: VitalsTempUnit.CELSIUS.name)
        } catch (_: Exception) {
            VitalsTempUnit.CELSIUS
        }
    }
    private val _vitalsTempUnit = MutableStateFlow(initialVitalsTempUnit)
    override val vitalsTempUnit: StateFlow<VitalsTempUnit> = _vitalsTempUnit.asStateFlow()

    override fun setVitalsTempUnit(unit: VitalsTempUnit) {
        if (_vitalsTempUnit.value == unit) return
        _vitalsTempUnit.value = unit
        prefs.edit().putString(KEY_VITALS_TEMP_UNIT, unit.name).apply()
    }

    private val initialVitalsGlucoseUnit: VitalsGlucoseUnit = run {
        val saved = prefs.getString(KEY_VITALS_GLUCOSE_UNIT, VitalsGlucoseUnit.MG_DL.name)
        try {
            VitalsGlucoseUnit.valueOf(saved ?: VitalsGlucoseUnit.MG_DL.name)
        } catch (_: Exception) {
            VitalsGlucoseUnit.MG_DL
        }
    }
    private val _vitalsGlucoseUnit = MutableStateFlow(initialVitalsGlucoseUnit)
    override val vitalsGlucoseUnit: StateFlow<VitalsGlucoseUnit> = _vitalsGlucoseUnit.asStateFlow()

    override fun setVitalsGlucoseUnit(unit: VitalsGlucoseUnit) {
        if (_vitalsGlucoseUnit.value == unit) return
        _vitalsGlucoseUnit.value = unit
        prefs.edit().putString(KEY_VITALS_GLUCOSE_UNIT, unit.name).apply()
    }

    private val _activityDistanceEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ACTIVITY_DISTANCE_ENABLED, true)
    )
    override val activityDistanceEnabled: StateFlow<Boolean> = _activityDistanceEnabled.asStateFlow()

    override fun setActivityDistanceEnabled(enabled: Boolean) {
        _activityDistanceEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ACTIVITY_DISTANCE_ENABLED, enabled).apply()
    }

    private val _activityExerciseEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ACTIVITY_EXERCISE_ENABLED, true)
    )
    override val activityExerciseEnabled: StateFlow<Boolean> = _activityExerciseEnabled.asStateFlow()

    override fun setActivityExerciseEnabled(enabled: Boolean) {
        _activityExerciseEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ACTIVITY_EXERCISE_ENABLED, enabled).apply()
    }

    private val _activityTotalCaloriesEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ACTIVITY_TOTAL_CALORIES_ENABLED, true)
    )
    override val activityTotalCaloriesEnabled: StateFlow<Boolean> =
        _activityTotalCaloriesEnabled.asStateFlow()

    override fun setActivityTotalCaloriesEnabled(enabled: Boolean) {
        _activityTotalCaloriesEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ACTIVITY_TOTAL_CALORIES_ENABLED, enabled).apply()
    }

    private val initialDistanceUnit: DistanceUnit = run {
        val saved = prefs.getString(KEY_DISTANCE_UNIT, DistanceUnit.KILOMETERS.name)
        try {
            DistanceUnit.valueOf(saved ?: DistanceUnit.KILOMETERS.name)
        } catch (_: Exception) {
            DistanceUnit.KILOMETERS
        }
    }
    private val _distanceUnit = MutableStateFlow(initialDistanceUnit)
    override val distanceUnit: StateFlow<DistanceUnit> = _distanceUnit.asStateFlow()

    override fun setDistanceUnit(unit: DistanceUnit) {
        if (_distanceUnit.value == unit) return
        _distanceUnit.value = unit
        prefs.edit().putString(KEY_DISTANCE_UNIT, unit.name).apply()
    }

    private val initialRemindersConfig: RemindersConfig = run {
        val saved = prefs.getString(KEY_REMINDERS_CONFIG, null)
        RemindersCodec.decode(saved)
    }
    private val _remindersConfig = MutableStateFlow(initialRemindersConfig)
    override val remindersConfig: StateFlow<RemindersConfig> = _remindersConfig.asStateFlow()

    override fun setRemindersConfig(config: RemindersConfig) {
        _remindersConfig.value = config
        prefs.edit().putString(KEY_REMINDERS_CONFIG, RemindersCodec.encode(config)).apply()
    }

    private val _developerOptionsUnlocked = MutableStateFlow(
        prefs.getBoolean(KEY_DEVELOPER_OPTIONS_UNLOCKED, false)
    )
    override val developerOptionsUnlocked: StateFlow<Boolean> = _developerOptionsUnlocked.asStateFlow()

    override fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
        if (_developerOptionsUnlocked.value == unlocked) return
        _developerOptionsUnlocked.value = unlocked
        prefs.edit().putBoolean(KEY_DEVELOPER_OPTIONS_UNLOCKED, unlocked).apply()
    }

    private val _arabicPdfEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ARABIC_PDF_ENABLED, true)
    )
    override val arabicPdfEnabled: StateFlow<Boolean> = _arabicPdfEnabled.asStateFlow()

    override fun setArabicPdfEnabled(enabled: Boolean) {
        if (_arabicPdfEnabled.value == enabled) return
        _arabicPdfEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ARABIC_PDF_ENABLED, enabled).apply()
    }

    private val _bodyMeasurementsHcEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_BODY_MEASUREMENTS_HC_ENABLED, false)
    )
    override val bodyMeasurementsHcEnabled: StateFlow<Boolean> =
        _bodyMeasurementsHcEnabled.asStateFlow()

    override fun setBodyMeasurementsHcEnabled(enabled: Boolean) {
        if (_bodyMeasurementsHcEnabled.value == enabled) return
        _bodyMeasurementsHcEnabled.value = enabled
        prefs.edit().putBoolean(KEY_BODY_MEASUREMENTS_HC_ENABLED, enabled).apply()
    }

    private val initialCircumferenceUnit: CircumferenceUnit = run {
        val saved = prefs.getString(KEY_CIRCUMFERENCE_UNIT, CircumferenceUnit.CM.name)
        try {
            CircumferenceUnit.valueOf(saved ?: CircumferenceUnit.CM.name)
        } catch (_: Exception) {
            CircumferenceUnit.CM
        }
    }
    private val _circumferenceUnit = MutableStateFlow(initialCircumferenceUnit)
    override val circumferenceUnit: StateFlow<CircumferenceUnit> = _circumferenceUnit.asStateFlow()

    override fun setCircumferenceUnit(unit: CircumferenceUnit) {
        if (_circumferenceUnit.value == unit) return
        _circumferenceUnit.value = unit
        prefs.edit().putString(KEY_CIRCUMFERENCE_UNIT, unit.name).apply()
    }

    private val _bodyMeasurementsLastSyncMs = MutableStateFlow(
        prefs.getLong(KEY_BODY_MEASUREMENTS_LAST_SYNC_MS, -1L).let { if (it > 0L) it else null }
    )
    override val bodyMeasurementsLastSyncMs: StateFlow<Long?> =
        _bodyMeasurementsLastSyncMs.asStateFlow()

    override fun setBodyMeasurementsLastSyncMs(timestampMs: Long?) {
        val normalized = timestampMs?.takeIf { it > 0L }
        if (_bodyMeasurementsLastSyncMs.value == normalized) return
        _bodyMeasurementsLastSyncMs.value = normalized
        if (normalized != null) {
            prefs.edit().putLong(KEY_BODY_MEASUREMENTS_LAST_SYNC_MS, normalized).apply()
        } else {
            prefs.edit().remove(KEY_BODY_MEASUREMENTS_LAST_SYNC_MS).apply()
        }
    }

    private val _hcNutritionWriteEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_HC_NUTRITION_WRITE_ENABLED, false)
    )
    override val hcNutritionWriteEnabled: StateFlow<Boolean> =
        _hcNutritionWriteEnabled.asStateFlow()

    override fun setHcNutritionWriteEnabled(enabled: Boolean) {
        if (_hcNutritionWriteEnabled.value == enabled) return
        _hcNutritionWriteEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HC_NUTRITION_WRITE_ENABLED, enabled).apply()
    }

    private val _hcNutritionLastWriteMs = MutableStateFlow(
        prefs.getLong(KEY_HC_NUTRITION_LAST_WRITE_MS, -1L).let { if (it > 0L) it else null }
    )
    override val hcNutritionLastWriteMs: StateFlow<Long?> =
        _hcNutritionLastWriteMs.asStateFlow()

    override fun setHcNutritionLastWriteMs(timestampMs: Long?) {
        val normalized = timestampMs?.takeIf { it > 0L }
        if (_hcNutritionLastWriteMs.value == normalized) return
        _hcNutritionLastWriteMs.value = normalized
        if (normalized != null) {
            prefs.edit().putLong(KEY_HC_NUTRITION_LAST_WRITE_MS, normalized).apply()
        } else {
            prefs.edit().remove(KEY_HC_NUTRITION_LAST_WRITE_MS).apply()
        }
    }

    private val _hcHydrationWriteEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_HC_HYDRATION_WRITE_ENABLED, false)
    )
    override val hcHydrationWriteEnabled: StateFlow<Boolean> =
        _hcHydrationWriteEnabled.asStateFlow()

    override fun setHcHydrationWriteEnabled(enabled: Boolean) {
        if (_hcHydrationWriteEnabled.value == enabled) return
        _hcHydrationWriteEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HC_HYDRATION_WRITE_ENABLED, enabled).apply()
    }

    private val _hcHydrationLastWriteMs = MutableStateFlow(
        prefs.getLong(KEY_HC_HYDRATION_LAST_WRITE_MS, -1L).let { if (it > 0L) it else null }
    )
    override val hcHydrationLastWriteMs: StateFlow<Long?> =
        _hcHydrationLastWriteMs.asStateFlow()

    override fun setHcHydrationLastWriteMs(timestampMs: Long?) {
        val normalized = timestampMs?.takeIf { it > 0L }
        if (_hcHydrationLastWriteMs.value == normalized) return
        _hcHydrationLastWriteMs.value = normalized
        if (normalized != null) {
            prefs.edit().putLong(KEY_HC_HYDRATION_LAST_WRITE_MS, normalized).apply()
        } else {
            prefs.edit().remove(KEY_HC_HYDRATION_LAST_WRITE_MS).apply()
        }
    }

    private val _hydrationEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_HYDRATION_ENABLED, false)
    )
    override val hydrationEnabled: StateFlow<Boolean> = _hydrationEnabled.asStateFlow()

    override fun setHydrationEnabled(enabled: Boolean) {
        if (_hydrationEnabled.value == enabled) return
        _hydrationEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HYDRATION_ENABLED, enabled).apply()
    }

    private val initialHydrationTargetMode: HydrationTargetMode = run {
        val saved = prefs.getString(KEY_HYDRATION_TARGET_MODE, HydrationTargetMode.AUTO.name)
        try {
            HydrationTargetMode.valueOf(saved ?: HydrationTargetMode.AUTO.name)
        } catch (_: Exception) {
            HydrationTargetMode.AUTO
        }
    }
    private val _hydrationTargetMode = MutableStateFlow(initialHydrationTargetMode)
    override val hydrationTargetMode: StateFlow<HydrationTargetMode> = _hydrationTargetMode.asStateFlow()

    override fun setHydrationTargetMode(mode: HydrationTargetMode) {
        if (_hydrationTargetMode.value == mode) return
        _hydrationTargetMode.value = mode
        prefs.edit().putString(KEY_HYDRATION_TARGET_MODE, mode.name).apply()
    }

    private val _hydrationCustomTargetMl = MutableStateFlow(
        AppSettings.normalizeHydrationCustomTargetMl(
            prefs.getInt(KEY_HYDRATION_CUSTOM_TARGET_ML, AppSettings.DEFAULT_HYDRATION_CUSTOM_TARGET_ML)
        )
    )
    override val hydrationCustomTargetMl: StateFlow<Int> = _hydrationCustomTargetMl.asStateFlow()

    override fun setHydrationCustomTargetMl(targetMl: Int) {
        val normalized = AppSettings.normalizeHydrationCustomTargetMl(targetMl)
        if (_hydrationCustomTargetMl.value == normalized) return
        _hydrationCustomTargetMl.value = normalized
        prefs.edit().putInt(KEY_HYDRATION_CUSTOM_TARGET_ML, normalized).apply()
    }

    private val _hydrationTrainingExtraMl = MutableStateFlow(
        AppSettings.normalizeHydrationTrainingExtraMl(
            prefs.getInt(KEY_HYDRATION_TRAINING_EXTRA_ML, AppSettings.DEFAULT_HYDRATION_TRAINING_EXTRA_ML)
        )
    )
    override val hydrationTrainingExtraMl: StateFlow<Int> = _hydrationTrainingExtraMl.asStateFlow()

    override fun setHydrationTrainingExtraMl(extraMl: Int) {
        val normalized = AppSettings.normalizeHydrationTrainingExtraMl(extraMl)
        if (_hydrationTrainingExtraMl.value == normalized) return
        _hydrationTrainingExtraMl.value = normalized
        prefs.edit().putInt(KEY_HYDRATION_TRAINING_EXTRA_ML, normalized).apply()
    }

    private val initialHydrationVolumeUnit: HydrationVolumeUnit = run {
        val saved = prefs.getString(KEY_HYDRATION_VOLUME_UNIT, HydrationVolumeUnit.ML.name)
        try {
            HydrationVolumeUnit.valueOf(saved ?: HydrationVolumeUnit.ML.name)
        } catch (_: Exception) {
            HydrationVolumeUnit.ML
        }
    }
    private val _hydrationVolumeUnit = MutableStateFlow(initialHydrationVolumeUnit)
    override val hydrationVolumeUnit: StateFlow<HydrationVolumeUnit> = _hydrationVolumeUnit.asStateFlow()

    override fun setHydrationVolumeUnit(unit: HydrationVolumeUnit) {
        if (_hydrationVolumeUnit.value == unit) return
        _hydrationVolumeUnit.value = unit
        prefs.edit().putString(KEY_HYDRATION_VOLUME_UNIT, unit.name).apply()
    }

    private val _safetyConditionMode = MutableStateFlow(
        prefs.getBoolean(KEY_SAFETY_CONDITION_MODE, false)
    )
    override val safetyConditionMode: StateFlow<Boolean> = _safetyConditionMode.asStateFlow()

    override fun setSafetyConditionMode(enabled: Boolean) {
        if (_safetyConditionMode.value == enabled) return
        _safetyConditionMode.value = enabled
        prefs.edit().putBoolean(KEY_SAFETY_CONDITION_MODE, enabled).apply()
    }

    private val _liquidGlassBarEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_LIQUID_GLASS_BAR_ENABLED, false)
    )
    override val liquidGlassBarEnabled: StateFlow<Boolean> = _liquidGlassBarEnabled.asStateFlow()

    override fun setLiquidGlassBarEnabled(enabled: Boolean) {
        if (_liquidGlassBarEnabled.value == enabled) return
        _liquidGlassBarEnabled.value = enabled
        prefs.edit().putBoolean(KEY_LIQUID_GLASS_BAR_ENABLED, enabled).apply()
    }

    private val _liquidGlassReduceOnPowerSave = MutableStateFlow(
        prefs.getBoolean(KEY_LIQUID_GLASS_REDUCE_ON_POWER_SAVE, true)
    )
    override val liquidGlassReduceOnPowerSave: StateFlow<Boolean> =
        _liquidGlassReduceOnPowerSave.asStateFlow()

    override fun setLiquidGlassReduceOnPowerSave(enabled: Boolean) {
        if (_liquidGlassReduceOnPowerSave.value == enabled) return
        _liquidGlassReduceOnPowerSave.value = enabled
        prefs.edit().putBoolean(KEY_LIQUID_GLASS_REDUCE_ON_POWER_SAVE, enabled).apply()
    }

    private val initialLiquidGlassForceTier: GlassForceTier = run {
        val saved = prefs.getString(KEY_LIQUID_GLASS_FORCE_TIER, GlassForceTier.NONE.name)
        try {
            GlassForceTier.valueOf(saved ?: GlassForceTier.NONE.name)
        } catch (_: Exception) {
            GlassForceTier.NONE
        }
    }
    private val _liquidGlassForceTier = MutableStateFlow(initialLiquidGlassForceTier)
    override val liquidGlassForceTier: StateFlow<GlassForceTier> = _liquidGlassForceTier.asStateFlow()

    override fun setLiquidGlassForceTier(tier: GlassForceTier) {
        if (_liquidGlassForceTier.value == tier) return
        _liquidGlassForceTier.value = tier
        prefs.edit().putString(KEY_LIQUID_GLASS_FORCE_TIER, tier.name).apply()
    }

    private val _muscle3dTextureViewEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_MUSCLE_3D_TEXTURE_VIEW, false)
    )
    override val muscle3dTextureViewEnabled: StateFlow<Boolean> =
        _muscle3dTextureViewEnabled.asStateFlow()

    override fun setMuscle3dTextureViewEnabled(enabled: Boolean) {
        if (_muscle3dTextureViewEnabled.value == enabled) return
        _muscle3dTextureViewEnabled.value = enabled
        prefs.edit().putBoolean(KEY_MUSCLE_3D_TEXTURE_VIEW, enabled).apply()
    }

    private val _composeContentCaptureDisabled = MutableStateFlow(
        prefs.getBoolean(KEY_COMPOSE_CONTENT_CAPTURE_DISABLED, true)
    )
    override val composeContentCaptureDisabled: StateFlow<Boolean> =
        _composeContentCaptureDisabled.asStateFlow()

    override fun setComposeContentCaptureDisabled(disabled: Boolean) {
        if (_composeContentCaptureDisabled.value == disabled) return
        _composeContentCaptureDisabled.value = disabled
        prefs.edit().putBoolean(KEY_COMPOSE_CONTENT_CAPTURE_DISABLED, disabled).apply()
    }

    override fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode) return
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    override fun setAppVisualTheme(theme: AppVisualTheme) {
        if (_appVisualTheme.value == theme) return
        prefs.edit().putString(KEY_APP_VISUAL_THEME, theme.name).apply()
        _appVisualTheme.value = theme
    }

    override fun setMuscleMapLook(look: MuscleMapLook) {
        if (_muscleMapLook.value == look) return
        prefs.edit().putString(KEY_MUSCLE_MAP_LOOK, look.name).apply()
        _muscleMapLook.value = look
    }

    override fun setAppLanguage(language: AppLanguage) {
        if (_appLanguage.value == language) return
        val systemLocale = appContext?.let { com.example.util.LocaleHelper.resolveSystemLocale(it) }
            ?: java.util.Locale.getDefault()
        com.example.util.AppLocaleHolder.update(language, systemLocale)
        prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
        _appLanguage.value = language
    }

    override fun updateProfileSettings(settings: ProfileSettings) {
        _profileSettings.value = settings
        prefs.edit()
            .putString(KEY_SEX, settings.sex.name)
            .putInt(KEY_AGE, settings.ageYears ?: -1)
            .putFloat(KEY_HEIGHT_CM, settings.heightCm?.toFloat() ?: -1f)
            .putFloat(KEY_WEIGHT_KG, settings.weightKg?.toFloat() ?: -1f)
            .putFloat(KEY_BODY_FAT, settings.bodyFatPercent?.toFloat() ?: -1f)
            .putString(KEY_BMR_FORMULA, settings.bmrFormula.name)
            .putString(KEY_ACTIVITY_LEVEL, settings.activityLevel.name)
            .putFloat(KEY_CUSTOM_ACTIVITY_KCAL, settings.customActivityKcal?.toFloat() ?: -1f)
            .putString(KEY_GOAL, settings.goal.name)
            .putFloat(KEY_GOAL_RATE, settings.goalRateKgPerWeek.toFloat())
            .putString(KEY_WEIGHT_UNIT, settings.weightUnit.name)
            .putString(KEY_HEIGHT_UNIT, settings.heightUnit.name)
            .apply()
    }

    override fun setProfileSaved(saved: Boolean) {
        _profileSaved.value = saved
        prefs.edit().putBoolean(KEY_PROFILE_SAVED, saved).apply()
    }

    override fun setFirstRunDone(done: Boolean) {
        _firstRunDone.value = done
        prefs.edit().putBoolean(KEY_FIRST_RUN_DONE, done).apply()
    }

    override fun isFirstRunDoneSync(): Boolean {
        return prefs.getBoolean(KEY_FIRST_RUN_DONE, false)
    }

    override fun setCalorieTargetKcal(target: Double?) {
        _calorieTargetKcal.value = target
        if (target != null) {
            prefs.edit().putFloat(KEY_CALORIE_TARGET, target.toFloat()).apply()
        } else {
            prefs.edit().remove(KEY_CALORIE_TARGET).apply()
        }
    }

    override fun setEnergyMigrationPromptDone(done: Boolean) {
        _energyMigrationPromptDone.value = done
        prefs.edit().putBoolean(KEY_ENERGY_MIGRATION_PROMPT_DONE, done).apply()
    }

    private fun loadCalorieTarget(): Double? {
        return if (prefs.contains(KEY_CALORIE_TARGET)) {
            val v = prefs.getFloat(KEY_CALORIE_TARGET, -1f)
            if (v > 0f) v.toDouble() else null
        } else {
            null
        }
    }

    private fun loadProfileSettings(): ProfileSettings {
        // Remove legacy activity scale key if still present
        if (prefs.contains(KEY_LEGACY_ACTIVITY_SCALE)) {
            prefs.edit().remove(KEY_LEGACY_ACTIVITY_SCALE).apply()
        }

        val sexStr = prefs.getString(KEY_SEX, Sex.MALE.name)
        val sex = try { Sex.valueOf(sexStr ?: Sex.MALE.name) } catch (_: Exception) { Sex.MALE }

        val age = prefs.getInt(KEY_AGE, -1).let { if (it > 0) it else null }
        val height = prefs.getFloat(KEY_HEIGHT_CM, -1f).let { if (it > 0f) it.toDouble() else null }
        val weight = prefs.getFloat(KEY_WEIGHT_KG, -1f).let { if (it > 0f) it.toDouble() else null }
        val bodyFat = prefs.getFloat(KEY_BODY_FAT, -1f).let { if (it > 0f) it.toDouble() else null }

        val bmrStr = prefs.getString(KEY_BMR_FORMULA, BmrFormula.MIFFLIN_ST_JEOR.name)
        val bmr = try { BmrFormula.valueOf(bmrStr ?: BmrFormula.MIFFLIN_ST_JEOR.name) } catch (_: Exception) { BmrFormula.MIFFLIN_ST_JEOR }

        val levelStr = prefs.getString(KEY_ACTIVITY_LEVEL, ActivityLevel.SEDENTARY.name)
        val level = when (levelStr) {
            "NO_ACTIVITY" -> ActivityLevel.NO_ACTIVITY
            "SEDENTARY" -> ActivityLevel.SEDENTARY
            "LIGHTLY_ACTIVE" -> ActivityLevel.LIGHTLY_ACTIVE
            "MODERATELY_ACTIVE" -> ActivityLevel.MODERATELY_ACTIVE
            "VERY_ACTIVE", "EXTRA_ACTIVE" -> ActivityLevel.VERY_ACTIVE
            "CUSTOM" -> ActivityLevel.CUSTOM
            else -> ActivityLevel.SEDENTARY
        }

        val customKcal = prefs.getFloat(KEY_CUSTOM_ACTIVITY_KCAL, -1f).let { if (it >= 0f) it.toDouble() else null }

        val goalStr = prefs.getString(KEY_GOAL, WeightGoal.MAINTAIN.name)
        val goal = try { WeightGoal.valueOf(goalStr ?: WeightGoal.MAINTAIN.name) } catch (_: Exception) { WeightGoal.MAINTAIN }

        val goalRate = prefs.getFloat(KEY_GOAL_RATE, 0.5f).toDouble()

        val weightUnitStr = prefs.getString(KEY_WEIGHT_UNIT, WeightUnit.KG.name)
        val weightUnit = try { WeightUnit.valueOf(weightUnitStr ?: WeightUnit.KG.name) } catch (_: Exception) { WeightUnit.KG }

        val heightUnitStr = prefs.getString(KEY_HEIGHT_UNIT, HeightUnit.CM.name)
        val heightUnit = try { HeightUnit.valueOf(heightUnitStr ?: HeightUnit.CM.name) } catch (_: Exception) { HeightUnit.CM }

        return ProfileSettings(
            sex = sex,
            ageYears = age,
            heightCm = height,
            weightKg = weight,
            bodyFatPercent = bodyFat,
            bmrFormula = bmr,
            activityLevel = level,
            customActivityKcal = customKcal,
            goal = goal,
            goalRateKgPerWeek = goalRate,
            weightUnit = weightUnit,
            heightUnit = heightUnit
        )
    }

    companion object {
        internal const val PREFS_NAME = "app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_APP_VISUAL_THEME = "app_visual_theme"
        private const val KEY_MUSCLE_MAP_LOOK = "muscle_map_look"
        internal const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_PROFILE_SAVED = "profile_saved"
        private const val KEY_FIRST_RUN_DONE = "first_run_done"
        private const val KEY_CALORIE_TARGET = "calorie_target_kcal"
        private const val KEY_ENERGY_MIGRATION_PROMPT_DONE = "energy_migration_prompt_done"
        private const val KEY_FOOD_SOURCE_FILTER = "food_source_filter"
        private const val KEY_EXERCISE_SOURCE_FILTER = "exercise_source_filter"
        private const val KEY_WORKOUTS_TAB_MODE = "workouts_tab_mode"
        private const val KEY_MUSCLE_MAP_COLLAPSED = "muscle_map_collapsed"
        private const val KEY_MUSCLE_MAP_DISPLAY_MODE = "muscle_map_display_mode"
        private const val KEY_ONLINE_BARCODE_LOOKUP_ENABLED = "online_barcode_lookup_enabled"
        private const val KEY_MUSCLE_MAPPING_MODE = "muscle_mapping_mode"
        private const val KEY_REST_TIMER_AUTO_START = "rest_timer_auto_start"
        private const val KEY_REST_TIMER_DEFAULT_SECONDS = "rest_timer_default_seconds"
        private const val KEY_REST_TIMER_VIBRATE = "rest_timer_vibrate"
        private const val KEY_TRACKER_ENERGY_ENABLED = "tracker_energy_enabled"
        private const val KEY_TRACKER_ENERGY_MODE = "tracker_energy_mode"
        private const val KEY_VITALS_DATA_ENABLED = "vitals_data_enabled"
        private const val KEY_VITALS_TEMP_UNIT = "vitals_temperature_unit"
        private const val KEY_VITALS_GLUCOSE_UNIT = "vitals_glucose_unit"
        private const val KEY_ACTIVITY_DISTANCE_ENABLED = "activity_distance_enabled"
        private const val KEY_ACTIVITY_EXERCISE_ENABLED = "activity_exercise_enabled"
        private const val KEY_ACTIVITY_TOTAL_CALORIES_ENABLED = "activity_total_calories_enabled"
        private const val KEY_DISTANCE_UNIT = "distance_unit"
        private const val KEY_REMINDERS_CONFIG = "reminders_config"
        private const val KEY_DEVELOPER_OPTIONS_UNLOCKED = "developer_options_unlocked"
        private const val KEY_ARABIC_PDF_ENABLED = "arabic_pdf_enabled"
        private const val KEY_BODY_MEASUREMENTS_HC_ENABLED = "body_measurements_hc_enabled"
        private const val KEY_CIRCUMFERENCE_UNIT = "circumference_unit"
        private const val KEY_BODY_MEASUREMENTS_LAST_SYNC_MS = "body_measurements_last_sync_ms"
        private const val KEY_HC_NUTRITION_WRITE_ENABLED = "hc_nutrition_write_enabled"
        private const val KEY_HC_NUTRITION_LAST_WRITE_MS = "hc_nutrition_last_write_ms"
        private const val KEY_HC_HYDRATION_WRITE_ENABLED = "hc_hydration_write_enabled"
        private const val KEY_HC_HYDRATION_LAST_WRITE_MS = "hc_hydration_last_write_ms"
        private const val KEY_HYDRATION_ENABLED = "hydration_enabled"
        private const val KEY_HYDRATION_TARGET_MODE = "hydration_target_mode"
        private const val KEY_HYDRATION_CUSTOM_TARGET_ML = "hydration_custom_target_ml"
        private const val KEY_HYDRATION_TRAINING_EXTRA_ML = "hydration_training_extra_ml"
        private const val KEY_HYDRATION_VOLUME_UNIT = "hydration_volume_unit"
        private const val KEY_SAFETY_CONDITION_MODE = "safety_condition_mode"
        private const val KEY_LIQUID_GLASS_BAR_ENABLED = "liquid_glass_bar_enabled"
        private const val KEY_LIQUID_GLASS_REDUCE_ON_POWER_SAVE = "liquid_glass_reduce_on_power_save"
        private const val KEY_LIQUID_GLASS_FORCE_TIER = "liquid_glass_force_tier"
        private const val KEY_MUSCLE_3D_TEXTURE_VIEW = "muscle_3d_texture_view"
        private const val KEY_COMPOSE_CONTENT_CAPTURE_DISABLED = "compose_content_capture_disabled"

        private const val KEY_SEX = "profile_sex"
        private const val KEY_AGE = "profile_age"
        private const val KEY_HEIGHT_CM = "profile_height_cm"
        private const val KEY_WEIGHT_KG = "profile_weight_kg"
        private const val KEY_BODY_FAT = "profile_body_fat"
        private const val KEY_BMR_FORMULA = "profile_bmr_formula"
        private const val KEY_LEGACY_ACTIVITY_SCALE = "profile_activity_scale"
        private const val KEY_ACTIVITY_LEVEL = "profile_activity_level"
        private const val KEY_CUSTOM_ACTIVITY_KCAL = "profile_custom_activity_kcal"
        private const val KEY_GOAL = "profile_goal"
        private const val KEY_GOAL_RATE = "profile_goal_rate"
        private const val KEY_WEIGHT_UNIT = "profile_weight_unit"
        private const val KEY_HEIGHT_UNIT = "profile_height_unit"
    }
}
