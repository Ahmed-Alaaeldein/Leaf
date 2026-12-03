package com.example.workouts.domain

import kotlin.math.max

const val MAX_EPLEY_REPS = 12
const val EPLEY_REPS_DIVISOR = 30.0
const val MAX_CHART_SESSIONS = 30
const val MIN_CHART_VISIBLE_SPAN = 1.0
private const val CHART_DEFAULT_TICK_COUNT = 4
private const val CHART_DEFAULT_PADDING_FRACTION = 0.10

data class LoggedSet(
    val setId: Long,
    val date: Long,
    val weightKg: Double?,
    val reps: Int?,
    val createdAt: Long = 0L,
    val position: Int = 0
)

enum class PersonalRecordType {
    HEAVIEST_WEIGHT,
    ESTIMATED_1RM,
    BEST_VOLUME,
    MOST_REPS_BODYWEIGHT
}

data class PersonalRecordEntry(
    val type: PersonalRecordType,
    val value: Double,
    val set: LoggedSet,
    val date: Long
)

data class ExercisePersonalRecords(
    val heaviestWeight: PersonalRecordEntry? = null,
    val estimated1Rm: PersonalRecordEntry? = null,
    val bestVolume: PersonalRecordEntry? = null,
    val mostRepsBodyweight: PersonalRecordEntry? = null
) {
    val isEmpty: Boolean
        get() = heaviestWeight == null &&
            estimated1Rm == null &&
            bestVolume == null &&
            mostRepsBodyweight == null
}

enum class ProgressChartMetric {
    ESTIMATED_1RM,
    HEAVIEST_WEIGHT,
    MOST_REPS_BODYWEIGHT
}

data class ProgressChartPoint(
    val epochDay: Long,
    val value: Double
)

data class ExerciseProgressChartData(
    val metric: ProgressChartMetric,
    val points: List<ProgressChartPoint>,
    val minVal: Double,
    val maxVal: Double
)

data class ProgressChartScale(
    val dataMin: Double,
    val dataMax: Double,
    val paddedMin: Double,
    val paddedMax: Double,
    val ticks: List<Double>
)

private val CHRONOLOGICAL_SET_COMPARATOR = Comparator<LoggedSet> { a, b ->
    when {
        a.date != b.date -> a.date.compareTo(b.date)
        a.createdAt != b.createdAt -> a.createdAt.compareTo(b.createdAt)
        a.position != b.position -> a.position.compareTo(b.position)
        else -> a.setId.compareTo(b.setId)
    }
}

fun calculateEstimated1Rm(weightKg: Double?, reps: Int?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return null
    if (reps == null || reps < 1 || reps > MAX_EPLEY_REPS) return null
    if (reps == 1) return weightKg
    val estimate = weightKg * (1.0 + reps.toDouble() / EPLEY_REPS_DIVISOR)
    return if (estimate.isFinite()) estimate else null
}

fun computeExercisePersonalRecords(history: List<LoggedSet>): ExercisePersonalRecords {
    var acc = ExercisePersonalRecords()
    for (set in history) {
        acc = advanceRecordsWithSet(acc, set)
    }
    return acc
}

fun prDetection(history: List<LoggedSet>, newSet: LoggedSet): Set<PersonalRecordType> {
    if (!isValidRecordCandidate(newSet)) return emptySet()

    val baselineHistory = if (newSet.setId != 0L) {
        history.filter { it.setId != newSet.setId }
    } else {
        history.filter { it !== newSet }
    }
    val baseline = computeExercisePersonalRecords(baselineHistory)
    return brokenTypesAgainstBaseline(baseline, newSet, requireExistingBaseline = false)
}

/**
 * Computes which personal record types each set broke at the time it was logged, in O(N) single pass
 * after ensuring chronological order (date ASC, createdAt ASC, position ASC, setId ASC).
 *
 * Per-type baseline rules:
 * - A first-ever set of an exercise is NEVER a personal record (there is nothing to beat).
 * - A record type can be broken only if an earlier valid value of THAT SAME record type exists:
 *   - The first e1RM-eligible set after earlier non-eligible sets (e.g. >12-rep sets) receives no e1RM badge.
 *   - The first weighted set after earlier bodyweight-only sets receives no heaviest-weight, e1RM, or volume badge.
 *   - The first bodyweight set after earlier weighted-only sets receives no bodyweight-reps badge.
 * - Ties with an earlier record value are NOT personal records (strictly greater required).
 */
fun prBadgesForExercise(history: List<LoggedSet>): Map<Long, Set<PersonalRecordType>> {
    if (history.size < 2) return emptyMap()

    val ordered = ensureChronologicalOrder(history)
    val badges = LinkedHashMap<Long, Set<PersonalRecordType>>()
    var running = ExercisePersonalRecords()

    for (set in ordered) {
        if (!isValidRecordCandidate(set)) continue
        val broken = brokenTypesAgainstBaseline(running, set, requireExistingBaseline = true)
        if (broken.isNotEmpty()) {
            badges[set.setId] = broken
        }
        running = advanceRecordsWithSet(running, set)
    }

    return badges
}

/**
 * Computes up to [maxSessions] chronological session points (one per unique workout date) for the
 * exercise progress chart. Metric is selected ONCE across the full history in priority order:
 * 1. ESTIMATED_1RM (if any set in history is e1RM-eligible: weight > 0 and 1 <= reps <= 12)
 * 2. HEAVIEST_WEIGHT (if any weighted set with weight > 0 and reps >= 1 exists)
 * 3. MOST_REPS_BODYWEIGHT (if only bodyweight sets exist)
 *
 * Sessions that do not contain any valid set for the chosen exercise metric are skipped (no zero points).
 * Returns null if fewer than 2 session points exist.
 */
fun computeExerciseProgressChart(
    history: List<LoggedSet>,
    maxSessions: Int = MAX_CHART_SESSIONS
): ExerciseProgressChartData? {
    if (history.isEmpty() || maxSessions < 2) return null

    val ordered = ensureChronologicalOrder(history)
    val metric = selectChartMetric(ordered) ?: return null

    val dailyBest = LinkedHashMap<Long, Double>()
    for (set in ordered) {
        val value = metricValueForSet(set, metric) ?: continue
        val existing = dailyBest[set.date]
        if (existing == null || value > existing) {
            dailyBest[set.date] = value
        }
    }

    if (dailyBest.size < 2) return null

    val allPoints = dailyBest.entries.map { (day, value) ->
        ProgressChartPoint(epochDay = day, value = value)
    }
    val visiblePoints = if (allPoints.size > maxSessions) {
        allPoints.takeLast(maxSessions)
    } else {
        allPoints
    }
    if (visiblePoints.size < 2) return null

    var minVal = Double.POSITIVE_INFINITY
    var maxVal = Double.NEGATIVE_INFINITY
    for (pt in visiblePoints) {
        if (pt.value < minVal) minVal = pt.value
        if (pt.value > maxVal) maxVal = pt.value
    }

    return ExerciseProgressChartData(
        metric = metric,
        points = visiblePoints,
        minVal = minVal,
        maxVal = maxVal
    )
}

/**
 * Pure vertical axis scaling for the exercise progress chart.
 * Ignores non-finite or negative values and enforces [minVisibleSpan] so equal values never
 * produce a zero denominator.
 */
fun computeProgressChartScale(
    points: List<ProgressChartPoint>,
    tickCount: Int = CHART_DEFAULT_TICK_COUNT,
    verticalPaddingFraction: Double = CHART_DEFAULT_PADDING_FRACTION,
    minVisibleSpan: Double = MIN_CHART_VISIBLE_SPAN
): ProgressChartScale {
    val safeTicks = tickCount.coerceAtLeast(2)
    val safeMinSpan = if (minVisibleSpan.isFinite() && minVisibleSpan > 0.0) minVisibleSpan else MIN_CHART_VISIBLE_SPAN
    val safePadFraction = if (verticalPaddingFraction.isFinite() && verticalPaddingFraction >= 0.0) verticalPaddingFraction else 0.0

    var dataMin = Double.POSITIVE_INFINITY
    var dataMax = Double.NEGATIVE_INFINITY
    for (pt in points) {
        val v = pt.value
        if (v.isFinite() && v >= 0.0) {
            if (v < dataMin) dataMin = v
            if (v > dataMax) dataMax = v
        }
    }

    if (dataMin == Double.POSITIVE_INFINITY) {
        val defaultMin = 0.0
        val defaultMax = safeMinSpan
        return ProgressChartScale(
            dataMin = defaultMin,
            dataMax = defaultMax,
            paddedMin = defaultMin,
            paddedMax = defaultMax,
            ticks = buildChartTicks(defaultMin, defaultMax, safeTicks, safeMinSpan)
        )
    }

    val rawSpan = (dataMax - dataMin).coerceAtLeast(0.0)
    val effectiveSpan = max(rawSpan, safeMinSpan)
    val midpoint = (dataMin + dataMax) / 2.0
    val baseMin = midpoint - (effectiveSpan / 2.0)
    val baseMax = midpoint + (effectiveSpan / 2.0)
    val pad = effectiveSpan * safePadFraction

    val paddedMin = (baseMin - pad).coerceAtLeast(0.0)
    val paddedMax = max(baseMax + pad, paddedMin + safeMinSpan)

    return ProgressChartScale(
        dataMin = dataMin,
        dataMax = dataMax,
        paddedMin = paddedMin,
        paddedMax = paddedMax,
        ticks = buildChartTicks(paddedMin, paddedMax, safeTicks, safeMinSpan)
    )
}

private fun buildChartTicks(
    minValue: Double,
    maxValue: Double,
    tickCount: Int,
    minVisibleSpan: Double
): List<Double> {
    val span = (maxValue - minValue).coerceAtLeast(minVisibleSpan)
    return (0 until tickCount).map { idx ->
        minValue + (span * idx.toDouble() / (tickCount - 1).toDouble())
    }
}

private fun selectChartMetric(history: List<LoggedSet>): ProgressChartMetric? {
    var hasWeighted = false
    var hasBodyweight = false

    for (set in history) {
        if (!isValidRecordCandidate(set)) continue
        val weight = set.weightKg
        if (weight != null && weight > 0.0) {
            if (calculateEstimated1Rm(weight, set.reps) != null) {
                return ProgressChartMetric.ESTIMATED_1RM
            }
            hasWeighted = true
        } else {
            hasBodyweight = true
        }
    }

    return when {
        hasWeighted -> ProgressChartMetric.HEAVIEST_WEIGHT
        hasBodyweight -> ProgressChartMetric.MOST_REPS_BODYWEIGHT
        else -> null
    }
}

private fun metricValueForSet(set: LoggedSet, metric: ProgressChartMetric): Double? {
    if (!isValidRecordCandidate(set)) return null
    val weight = set.weightKg
    val reps = set.reps ?: return null
    return when (metric) {
        ProgressChartMetric.ESTIMATED_1RM -> calculateEstimated1Rm(weight, reps)
        ProgressChartMetric.HEAVIEST_WEIGHT -> if (weight != null && weight > 0.0) weight else null
        ProgressChartMetric.MOST_REPS_BODYWEIGHT -> if (weight == null || weight == 0.0) reps.toDouble() else null
    }
}

private fun isValidRecordCandidate(set: LoggedSet): Boolean {
    val reps = set.reps
    if (reps == null || reps < 1) return false
    val weight = set.weightKg
    if (weight != null && (!weight.isFinite() || weight < 0.0)) return false
    return true
}

private fun ensureChronologicalOrder(history: List<LoggedSet>): List<LoggedSet> {
    for (i in 1 until history.size) {
        if (CHRONOLOGICAL_SET_COMPARATOR.compare(history[i], history[i - 1]) < 0) {
            return history.sortedWith(CHRONOLOGICAL_SET_COMPARATOR)
        }
    }
    return history
}

private fun brokenTypesAgainstBaseline(
    baseline: ExercisePersonalRecords,
    candidate: LoggedSet,
    requireExistingBaseline: Boolean
): Set<PersonalRecordType> {
    val reps = candidate.reps ?: return emptySet()
    val weight = candidate.weightKg
    val broken = LinkedHashSet<PersonalRecordType>()

    if (weight == null || weight == 0.0) {
        val prevBw = baseline.mostRepsBodyweight?.value
        val beats = if (prevBw == null) !requireExistingBaseline else reps.toDouble() > prevBw
        if (beats) {
            broken.add(PersonalRecordType.MOST_REPS_BODYWEIGHT)
        }
        return broken
    }

    val prevWeight = baseline.heaviestWeight?.value
    if (if (prevWeight == null) !requireExistingBaseline else weight > prevWeight) {
        broken.add(PersonalRecordType.HEAVIEST_WEIGHT)
    }

    val e1rm = calculateEstimated1Rm(weight, reps)
    if (e1rm != null) {
        val prev1Rm = baseline.estimated1Rm?.value
        if (if (prev1Rm == null) !requireExistingBaseline else e1rm > prev1Rm) {
            broken.add(PersonalRecordType.ESTIMATED_1RM)
        }
    }

    val volume = weight * reps.toDouble()
    if (volume.isFinite() && volume > 0.0) {
        val prevVolume = baseline.bestVolume?.value
        if (if (prevVolume == null) !requireExistingBaseline else volume > prevVolume) {
            broken.add(PersonalRecordType.BEST_VOLUME)
        }
    }

    return broken
}

private fun advanceRecordsWithSet(
    current: ExercisePersonalRecords,
    set: LoggedSet
): ExercisePersonalRecords {
    if (!isValidRecordCandidate(set)) return current
    val reps = set.reps!!
    val weight = set.weightKg

    if (weight == null || weight == 0.0) {
        return current.copy(
            mostRepsBodyweight = pickBetterRecord(
                current = current.mostRepsBodyweight,
                type = PersonalRecordType.MOST_REPS_BODYWEIGHT,
                value = reps.toDouble(),
                candidate = set
            )
        )
    }

    val nextWeight = pickBetterRecord(
        current = current.heaviestWeight,
        type = PersonalRecordType.HEAVIEST_WEIGHT,
        value = weight,
        candidate = set
    )
    val e1rm = calculateEstimated1Rm(weight, reps)
    val next1Rm = if (e1rm != null) {
        pickBetterRecord(
            current = current.estimated1Rm,
            type = PersonalRecordType.ESTIMATED_1RM,
            value = e1rm,
            candidate = set
        )
    } else {
        current.estimated1Rm
    }
    val volume = weight * reps.toDouble()
    val nextVolume = if (volume.isFinite() && volume > 0.0) {
        pickBetterRecord(
            current = current.bestVolume,
            type = PersonalRecordType.BEST_VOLUME,
            value = volume,
            candidate = set
        )
    } else {
        current.bestVolume
    }

    return current.copy(
        heaviestWeight = nextWeight,
        estimated1Rm = next1Rm,
        bestVolume = nextVolume
    )
}

private fun pickBetterRecord(
    current: PersonalRecordEntry?,
    type: PersonalRecordType,
    value: Double,
    candidate: LoggedSet
): PersonalRecordEntry {
    if (current == null || value > current.value) {
        return PersonalRecordEntry(type = type, value = value, set = candidate, date = candidate.date)
    }
    if (value == current.value && CHRONOLOGICAL_SET_COMPARATOR.compare(candidate, current.set) < 0) {
        return PersonalRecordEntry(type = type, value = value, set = candidate, date = candidate.date)
    }
    return current
}
