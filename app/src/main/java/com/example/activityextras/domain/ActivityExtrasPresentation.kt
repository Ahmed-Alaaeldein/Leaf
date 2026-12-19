package com.example.activityextras.domain

import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.settings.data.DistanceUnit
import com.example.util.PinnedLocaleFormatters
import com.example.vitals.domain.DurationParts
import com.example.vitals.domain.canNavigateVitalsNext
import com.example.vitals.domain.canNavigateVitalsPrevious
import com.example.vitals.domain.friendlyVitalsSourceLabel
import com.example.vitals.domain.splitDurationMinutes
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToLong

sealed interface ActivityMetricSlotState<out T> {
    data object PermissionNeeded : ActivityMetricSlotState<Nothing>
    data object ReadError : ActivityMetricSlotState<Nothing>
    data object NoData : ActivityMetricSlotState<Nothing>
    data class Available<T>(val data: T) : ActivityMetricSlotState<T>
}

data class DistancePresentation(
    val formattedValue: String,
    val unit: DistanceUnit
)

data class ExerciseSessionPresentation(
    val startTime: Instant,
    val startTimeFormatted: String,
    val duration: DurationParts,
    val category: ExerciseTypeCategory,
    val title: String?
)

data class ExerciseListPresentation(
    val sessions: List<ExerciseSessionPresentation>,
    val sourceLabel: String,
    val otherSourcesHidden: Boolean,
    val truncated: Boolean
)

data class TotalCaloriesPresentation(
    val formattedKcal: String
)

sealed interface ProgressActivityExtrasUiState {
    data object Hidden : ProgressActivityExtrasUiState

    data class Unavailable(
        val reason: HealthConnectAvailability
    ) : ProgressActivityExtrasUiState

    data class Loading(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean
    ) : ProgressActivityExtrasUiState

    data class Error(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean
    ) : ProgressActivityExtrasUiState

    data class Content(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean,
        val distance: ActivityMetricSlotState<DistancePresentation>? = null,
        val exercise: ActivityMetricSlotState<ExerciseListPresentation>? = null,
        val totalCalories: ActivityMetricSlotState<TotalCaloriesPresentation>? = null
    ) : ProgressActivityExtrasUiState {
        val hasAnyPermissionNeeded: Boolean
            get() = distance is ActivityMetricSlotState.PermissionNeeded ||
                exercise is ActivityMetricSlotState.PermissionNeeded ||
                totalCalories is ActivityMetricSlotState.PermissionNeeded

        val hasAnyReadError: Boolean
            get() = distance is ActivityMetricSlotState.ReadError ||
                exercise is ActivityMetricSlotState.ReadError ||
                totalCalories is ActivityMetricSlotState.ReadError
    }
}

fun formatDistanceValue(
    meters: Double,
    unit: DistanceUnit,
    @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
): String {
    val converted = when (unit) {
        DistanceUnit.KILOMETERS -> metersToKilometers(meters)
        DistanceUnit.MILES -> metersToMiles(meters)
    }
    return PinnedLocaleFormatters.formatDecimalFixed(converted, "0.00")
}

fun formatTotalCaloriesValue(
    kcal: Double,
    @Suppress("UNUSED_PARAMETER") locale: Locale = PinnedLocaleFormatters.NUMBER_LOCALE
): String = PinnedLocaleFormatters.formatInteger(kcal.roundToLong())

fun formatActivitySessionTime(
    instant: Instant,
    is24Hour: Boolean,
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = com.example.util.AppLocaleHolder.current
): String {
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return PinnedLocaleFormatters.dateOfPattern(pattern, locale).format(instant.atZone(zoneId))
}

fun resolveActivitySourceLabel(
    packageName: String,
    appLabelLookup: (String) -> String? = { null }
): String {
    val trimmed = packageName.trim()
    if (trimmed.isEmpty()) return ""
    val appLabel = try {
        appLabelLookup(trimmed)?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }
    return appLabel ?: friendlyVitalsSourceLabel(trimmed)
}

fun buildActivityExtrasLoadingState(
    selectedEpochDay: Long,
    todayEpochDay: Long
): ProgressActivityExtrasUiState.Loading = ProgressActivityExtrasUiState.Loading(
    selectedEpochDay = selectedEpochDay,
    todayEpochDay = todayEpochDay,
    canGoPrevious = canNavigateVitalsPrevious(selectedEpochDay, todayEpochDay),
    canGoNext = canNavigateVitalsNext(selectedEpochDay, todayEpochDay)
)

fun buildProgressActivityExtrasUiState(
    result: ActivityExtrasDayResult,
    enabledMetrics: Set<ActivityExtraMetric>,
    selectedEpochDay: Long,
    todayEpochDay: Long,
    distanceUnit: DistanceUnit,
    is24Hour: Boolean = true,
    appLabelLookup: (String) -> String? = { null },
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = com.example.util.AppLocaleHolder.current
): ProgressActivityExtrasUiState {
    if (enabledMetrics.isEmpty() || result is ActivityExtrasDayResult.Disabled) {
        return ProgressActivityExtrasUiState.Hidden
    }

    val canPrev = canNavigateVitalsPrevious(selectedEpochDay, todayEpochDay)
    val canNext = canNavigateVitalsNext(selectedEpochDay, todayEpochDay)

    return when (result) {
        ActivityExtrasDayResult.Disabled -> ProgressActivityExtrasUiState.Hidden
        is ActivityExtrasDayResult.Unavailable ->
            ProgressActivityExtrasUiState.Unavailable(reason = result.reason)
        ActivityExtrasDayResult.Error -> ProgressActivityExtrasUiState.Error(
            selectedEpochDay = selectedEpochDay,
            todayEpochDay = todayEpochDay,
            canGoPrevious = canPrev,
            canGoNext = canNext
        )
        is ActivityExtrasDayResult.Loaded -> {
            val distanceSlot: ActivityMetricSlotState<DistancePresentation>? =
                if (ActivityExtraMetric.DISTANCE !in enabledMetrics) {
                    null
                } else {
                    when {
                        ActivityExtraMetric.DISTANCE in result.failedMetrics ->
                            ActivityMetricSlotState.ReadError
                        ActivityExtraMetric.DISTANCE !in result.grantedMetrics ->
                            ActivityMetricSlotState.PermissionNeeded
                        result.summary.distance == null ->
                            ActivityMetricSlotState.NoData
                        else -> ActivityMetricSlotState.Available(
                            DistancePresentation(
                                formattedValue = formatDistanceValue(
                                    meters = result.summary.distance.meters,
                                    unit = distanceUnit,
                                    locale = locale
                                ),
                                unit = distanceUnit
                            )
                        )
                    }
                }

            val exerciseSlot: ActivityMetricSlotState<ExerciseListPresentation>? =
                if (ActivityExtraMetric.EXERCISE !in enabledMetrics) {
                    null
                } else {
                    when {
                        ActivityExtraMetric.EXERCISE in result.failedMetrics ->
                            ActivityMetricSlotState.ReadError
                        ActivityExtraMetric.EXERCISE !in result.grantedMetrics ->
                            ActivityMetricSlotState.PermissionNeeded
                        result.summary.exercise == null || result.summary.exercise.sessions.isEmpty() ->
                            ActivityMetricSlotState.NoData
                        else -> {
                            val ex = result.summary.exercise
                            ActivityMetricSlotState.Available(
                                ExerciseListPresentation(
                                    sessions = ex.sessions.map { item ->
                                        ExerciseSessionPresentation(
                                            startTime = item.startTime,
                                            startTimeFormatted = formatActivitySessionTime(
                                                instant = item.startTime,
                                                is24Hour = is24Hour,
                                                zoneId = zoneId,
                                                locale = locale
                                            ),
                                            duration = splitDurationMinutes(item.durationMinutes),
                                            category = item.category,
                                            title = item.title
                                        )
                                    },
                                    sourceLabel = resolveActivitySourceLabel(
                                        packageName = ex.sourcePackage,
                                        appLabelLookup = appLabelLookup
                                    ),
                                    otherSourcesHidden = ex.otherSourcesHidden,
                                    truncated = ex.truncated
                                )
                            )
                        }
                    }
                }

            val totalCaloriesSlot: ActivityMetricSlotState<TotalCaloriesPresentation>? =
                if (ActivityExtraMetric.TOTAL_CALORIES !in enabledMetrics) {
                    null
                } else {
                    when {
                        ActivityExtraMetric.TOTAL_CALORIES in result.failedMetrics ->
                            ActivityMetricSlotState.ReadError
                        ActivityExtraMetric.TOTAL_CALORIES !in result.grantedMetrics ->
                            ActivityMetricSlotState.PermissionNeeded
                        result.summary.totalCalories == null ->
                            ActivityMetricSlotState.NoData
                        else -> ActivityMetricSlotState.Available(
                            TotalCaloriesPresentation(
                                formattedKcal = formatTotalCaloriesValue(
                                    kcal = result.summary.totalCalories.kcal,
                                    locale = locale
                                )
                            )
                        )
                    }
                }

            ProgressActivityExtrasUiState.Content(
                selectedEpochDay = selectedEpochDay,
                todayEpochDay = todayEpochDay,
                canGoPrevious = canPrev,
                canGoNext = canNext,
                distance = distanceSlot,
                exercise = exerciseSlot,
                totalCalories = totalCaloriesSlot
            )
        }
    }
}
