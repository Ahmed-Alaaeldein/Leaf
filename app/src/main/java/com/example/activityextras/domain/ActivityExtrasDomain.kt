package com.example.activityextras.domain

import java.time.Duration
import java.time.Instant

const val METERS_PER_KILOMETER = 1000.0
const val METERS_PER_MILE = 1609.344
const val MAX_EXERCISE_SESSIONS_PER_DAY = 50
const val EXERCISE_SESSIONS_PAGE_SIZE = 100
const val MAX_RAW_EXERCISE_RECORDS_PER_DAY = 500

enum class ActivityExtraMetric {
    DISTANCE,
    EXERCISE,
    TOTAL_CALORIES
}

enum class ExerciseTypeCategory {
    WALKING,
    RUNNING,
    BIKING,
    STRENGTH_TRAINING,
    HIIT,
    SWIMMING,
    YOGA,
    HIKING,
    ROWING,
    ELLIPTICAL,
    STAIR_CLIMBING,
    DANCING,
    PILATES,
    STRETCHING,
    FOOTBALL_OR_SOCCER,
    OTHER
}

data class RawExerciseSession(
    val startTime: Instant,
    val endTime: Instant,
    val category: ExerciseTypeCategory,
    val title: String? = null,
    val sourcePackage: String
)

data class RawActivityExtrasSnapshot(
    val grantedMetrics: Set<ActivityExtraMetric>,
    val distanceMeters: Double? = null,
    val distanceOrigins: List<String> = emptyList(),
    val exerciseSessions: List<RawExerciseSession> = emptyList(),
    val exerciseSessionsTruncated: Boolean = false,
    val totalCaloriesKcal: Double? = null,
    val totalCaloriesOrigins: List<String> = emptyList(),
    val failedMetrics: Set<ActivityExtraMetric> = emptySet(),
    val revokedMetrics: Set<ActivityExtraMetric> = emptySet()
)

data class DistanceSummary(
    val meters: Double,
    val sourcePackages: List<String>
)

data class ExerciseSessionSummary(
    val startTime: Instant,
    val endTime: Instant,
    val durationMinutes: Long,
    val category: ExerciseTypeCategory,
    val title: String?,
    val sourcePackage: String
)

data class ExerciseDaySummary(
    val sessions: List<ExerciseSessionSummary>,
    val sourcePackage: String,
    val otherSourcesHidden: Boolean,
    val truncated: Boolean
)

data class TotalCaloriesSummary(
    val kcal: Double,
    val sourcePackages: List<String>
)

data class ActivityExtrasDaySummary(
    val distance: DistanceSummary? = null,
    val exercise: ExerciseDaySummary? = null,
    val totalCalories: TotalCaloriesSummary? = null
) {
    fun hasAnyData(): Boolean =
        distance != null ||
            (exercise != null && exercise.sessions.isNotEmpty()) ||
            totalCalories != null
}

fun metersToKilometers(meters: Double): Double =
    if (!meters.isFinite()) Double.NaN else meters / METERS_PER_KILOMETER

fun metersToMiles(meters: Double): Double =
    if (!meters.isFinite()) Double.NaN else meters / METERS_PER_MILE

fun summarizeActivityExtrasDay(
    snapshot: RawActivityExtrasSnapshot,
    dayStart: Instant,
    nextDayStart: Instant,
    now: Instant
): ActivityExtrasDaySummary {
    val windowEnd = minInstant(now, nextDayStart)

    val distanceSummary = if (ActivityExtraMetric.DISTANCE in snapshot.grantedMetrics) {
        val rawMeters = snapshot.distanceMeters
        if (rawMeters != null && rawMeters.isFinite() && rawMeters > 0.0) {
            DistanceSummary(
                meters = rawMeters,
                sourcePackages = snapshot.distanceOrigins
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
            )
        } else {
            null
        }
    } else {
        null
    }

    val exerciseSummary = if (ActivityExtraMetric.EXERCISE in snapshot.grantedMetrics) {
        summarizeExerciseSessions(
            sessions = snapshot.exerciseSessions,
            truncatedByGateway = snapshot.exerciseSessionsTruncated,
            dayStart = dayStart,
            windowEnd = windowEnd
        )
    } else {
        null
    }

    val totalCaloriesSummary = if (ActivityExtraMetric.TOTAL_CALORIES in snapshot.grantedMetrics) {
        val rawKcal = snapshot.totalCaloriesKcal
        if (rawKcal != null && rawKcal.isFinite() && rawKcal > 0.0) {
            TotalCaloriesSummary(
                kcal = rawKcal,
                sourcePackages = snapshot.totalCaloriesOrigins
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
            )
        } else {
            null
        }
    } else {
        null
    }

    return ActivityExtrasDaySummary(
        distance = distanceSummary,
        exercise = exerciseSummary,
        totalCalories = totalCaloriesSummary
    )
}

private data class ExerciseDedupKey(
    val category: ExerciseTypeCategory,
    val startTime: Instant,
    val endTime: Instant
)

private data class OriginExerciseGroup(
    val sourcePackage: String,
    val totalDurationMillis: Long,
    val sessions: List<ExerciseSessionSummary>
)

/**
 * Selects a single exercise origin with the largest total duration (reusing the 23A single-origin
 * pattern). Within that origin, overlapping sessions are NOT merged; only exact duplicates
 * (same category, startTime, endTime) are removed. Results are sorted by startTime and capped at
 * [MAX_EXERCISE_SESSIONS_PER_DAY] per day.
 */
internal fun summarizeExerciseSessions(
    sessions: List<RawExerciseSession>,
    truncatedByGateway: Boolean,
    dayStart: Instant,
    windowEnd: Instant
): ExerciseDaySummary? {
    val eligible = sessions.filter { session ->
        session.sourcePackage.isNotBlank() &&
            session.startTime.isBefore(session.endTime) &&
            !session.startTime.isBefore(dayStart) &&
            session.startTime.isBefore(windowEnd)
    }
    if (eligible.isEmpty()) return null

    val perOrigin = eligible
        .groupBy { it.sourcePackage.trim() }
        .filterKeys { it.isNotEmpty() }
        .map { (origin, originSessions) ->
            val deduped = originSessions
                .groupBy { ExerciseDedupKey(it.category, it.startTime, it.endTime) }
                .values
                .map { duplicates ->
                    val preferred = duplicates.firstOrNull { !it.title.isNullOrBlank() } ?: duplicates.first()
                    val durationMillis = Duration.between(preferred.startTime, preferred.endTime)
                        .toMillis()
                        .coerceAtLeast(1L)
                    val durationMinutes = (durationMillis / 60_000L).coerceAtLeast(1L)
                    ExerciseSessionSummary(
                        startTime = preferred.startTime,
                        endTime = preferred.endTime,
                        durationMinutes = durationMinutes,
                        category = preferred.category,
                        title = preferred.title?.trim()?.takeIf { it.isNotEmpty() },
                        sourcePackage = origin
                    )
                }
                .sortedWith(
                    compareBy<ExerciseSessionSummary> { it.startTime }
                        .thenBy { it.endTime }
                        .thenBy { it.category.ordinal }
                )

            val totalDurationMillis = deduped.sumOf {
                Duration.between(it.startTime, it.endTime).toMillis().coerceAtLeast(0L)
            }
            OriginExerciseGroup(
                sourcePackage = origin,
                totalDurationMillis = totalDurationMillis,
                sessions = deduped
            )
        }

    if (perOrigin.isEmpty()) return null

    val otherSourcesHidden = perOrigin.size > 1
    val winner = perOrigin.maxWith(
        compareBy<OriginExerciseGroup> { it.totalDurationMillis }
            .thenByDescending { it.sourcePackage }
    )

    val wasTruncated = truncatedByGateway || winner.sessions.size > MAX_EXERCISE_SESSIONS_PER_DAY
    return ExerciseDaySummary(
        sessions = winner.sessions.take(MAX_EXERCISE_SESSIONS_PER_DAY),
        sourcePackage = winner.sourcePackage,
        otherSourcesHidden = otherSourcesHidden,
        truncated = wasTruncated
    )
}

private fun minInstant(a: Instant, b: Instant): Instant = if (a.isBefore(b)) a else b
