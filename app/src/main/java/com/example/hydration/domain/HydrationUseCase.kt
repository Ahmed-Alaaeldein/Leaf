package com.example.hydration.domain

import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.ActivityExtrasRepository
import com.example.activityextras.data.NoOpActivityExtrasRepository
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.DiaryRepository
import com.example.foods.data.FoodsRepository
import com.example.foods.domain.ServingCalculator
import com.example.hydration.data.WaterLogRepository
import com.example.settings.data.AppSettings
import com.example.settings.data.HydrationTargetMode
import com.example.settings.data.HydrationVolumeUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.domain.resolveEffectiveProfile
import com.example.targets.data.ReferenceValuesRepository
import com.example.workoutlog.data.WorkoutLogRepository
import com.example.workoutlog.data.WorkoutSessionWithExercises
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

sealed class HydrationState {
    data object Disabled : HydrationState()

    data class Enabled(
        val epochDay: Long,
        val target: HydrationTarget,
        val progress: HydrationProgress,
        val unit: HydrationVolumeUnit,
        val presets: List<HydrationPreset>,
        val isTrainingDay: Boolean
    ) : HydrationState()
}

object HydrationTrainingDetector {
    fun hasCompletedWorkoutSet(session: WorkoutSessionWithExercises?): Boolean {
        if (session == null) return false
        return session.exercises.any { exerciseWithSets ->
            exerciseWithSets.sets.any { set ->
                (set.reps ?: 0) > 0 || (set.durationSeconds ?: 0) > 0
            }
        }
    }

    fun hasHealthConnectExerciseSession(result: ActivityExtrasDayResult): Boolean {
        return when (result) {
            is ActivityExtrasDayResult.Loaded -> {
                result.summary.exercise?.sessions?.isNotEmpty() == true
            }
            else -> false
        }
    }
}

class HydrationUseCase(
    private val appSettings: AppSettings,
    private val waterLogRepository: WaterLogRepository,
    private val diaryRepository: DiaryRepository,
    private val foodsRepository: FoodsRepository,
    private val referenceValuesRepository: ReferenceValuesRepository,
    private val workoutLogRepository: WorkoutLogRepository,
    private val activityExtrasRepository: ActivityExtrasRepository = NoOpActivityExtrasRepository
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeHydration(epochDay: Long): Flow<HydrationState> {
        return appSettings.hydrationEnabled.flatMapLatest { enabled ->
            if (!enabled) {
                flowOf(HydrationState.Disabled)
            } else {
                observeEnabledHydration(epochDay)
            }
        }.distinctUntilChanged()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeEnabledHydration(epochDay: Long): Flow<HydrationState> {
        return appSettings.hydrationTargetMode.flatMapLatest { mode ->
            when (mode) {
                HydrationTargetMode.CUSTOM -> {
                    combine(
                        waterLogRepository.observeTotalMlByDate(epochDay),
                        appSettings.hydrationCustomTargetMl,
                        appSettings.hydrationVolumeUnit
                    ) { loggedMl, customTargetMl, unit ->
                        val target = HydrationTargetCalculator.calculateCustom(customTargetMl)
                        val progress = HydrationProgress.compute(
                            targetMl = target.targetMl,
                            loggedMl = loggedMl
                        )
                        HydrationState.Enabled(
                            epochDay = epochDay,
                            target = target,
                            progress = progress,
                            unit = unit,
                            presets = HydrationUnits.presetsForUnit(unit),
                            isTrainingDay = false
                        )
                    }
                }
                HydrationTargetMode.AUTO -> {
                    combine(
                        waterLogRepository.observeTotalMlByDate(epochDay),
                        diaryRepository.getEntriesForDate(epochDay),
                        workoutLogRepository.observeWorkout(epochDay),
                        appSettings.profileSettings,
                        appSettings.profileSaved,
                        appSettings.hydrationTrainingExtraMl,
                        appSettings.hydrationVolumeUnit,
                        appSettings.activityExerciseEnabled
                    ) { args: Array<Any?> ->
                        val loggedMl = args[0] as Int
                        @Suppress("UNCHECKED_CAST")
                        val entries = args[1] as List<DiaryEntryEntity>
                        val workoutSession = args[2] as WorkoutSessionWithExercises?
                        val profileSettings = args[3] as ProfileSettings
                        val profileSaved = args[4] as Boolean
                        val trainingExtraMl = args[5] as Int
                        val unit = args[6] as HydrationVolumeUnit
                        val activityExerciseEnabled = args[7] as Boolean

                        val foodWaterMl = computeFoodWaterMl(entries)
                        val isTrainingDay = isTrainingDay(
                            epochDay = epochDay,
                            workoutSession = workoutSession,
                            activityExerciseEnabled = activityExerciseEnabled
                        )

                        val effectiveProfile = resolveEffectiveProfile(profileSettings, profileSaved)
                        val referenceData = referenceValuesRepository.getReferenceValues()

                        val target = HydrationTargetCalculator.calculateAuto(
                            referenceData = referenceData,
                            sex = effectiveProfile.sex,
                            ageYears = effectiveProfile.ageYears,
                            foodWaterMl = foodWaterMl,
                            isTrainingDay = isTrainingDay,
                            trainingExtraMl = trainingExtraMl
                        )
                        val progress = HydrationProgress.compute(
                            targetMl = target.targetMl,
                            loggedMl = loggedMl
                        )
                        HydrationState.Enabled(
                            epochDay = epochDay,
                            target = target,
                            progress = progress,
                            unit = unit,
                            presets = HydrationUnits.presetsForUnit(unit),
                            isTrainingDay = isTrainingDay
                        )
                    }
                }
            }
        }
    }

    private suspend fun computeFoodWaterMl(entries: List<DiaryEntryEntity>): Double {
        if (entries.isEmpty()) return 0.0
        val foodIds = entries.map { it.foodId }.distinct()
        if (foodIds.isEmpty()) return 0.0

        val waterRows = foodsRepository.getNutrientsForFoodIdsByKeys(
            foodIds = foodIds,
            nutrientKeys = WATER_NUTRIENT_KEYS
        )
        val waterPer100gByFoodId = waterRows
            .asSequence()
            .filter { it.nutrientKey == HydrationTargetCalculator.WATER_NUTRIENT_KEY }
            .mapNotNull { row ->
                val amount = row.amountPer100g?.takeIf { it.isFinite() && it > 0.0 }
                amount?.let { row.foodId to it }
            }
            .toMap()

        if (waterPer100gByFoodId.isEmpty()) return 0.0

        return entries.sumOf { entry ->
            val per100g = waterPer100gByFoodId[entry.foodId]
            if (per100g != null && entry.grams.isFinite() && entry.grams > 0.0) {
                ServingCalculator.nutrientAmount(per100g, entry.grams)
            } else {
                0.0
            }
        }
    }

    private suspend fun isTrainingDay(
        epochDay: Long,
        workoutSession: WorkoutSessionWithExercises?,
        activityExerciseEnabled: Boolean
    ): Boolean {
        if (HydrationTrainingDetector.hasCompletedWorkoutSet(workoutSession)) {
            return true
        }
        if (!activityExerciseEnabled) {
            return false
        }
        val hcResult = try {
            activityExtrasRepository.activityForDay(epochDay)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ActivityExtrasDayResult.Error
        }
        return HydrationTrainingDetector.hasHealthConnectExerciseSession(hcResult)
    }

    companion object {
        private val WATER_NUTRIENT_KEYS = setOf(HydrationTargetCalculator.WATER_NUTRIENT_KEY)
    }
}
