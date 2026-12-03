package com.example.workouts.domain

const val MAX_EPLEY_REPS = 12
const val EPLEY_REPS_DIVISOR = 30.0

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

fun calculateEstimated1Rm(weightKg: Double?, reps: Int?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return null
    if (reps == null || reps < 1 || reps > MAX_EPLEY_REPS) return null
    if (reps == 1) return weightKg
    val estimate = weightKg * (1.0 + reps.toDouble() / EPLEY_REPS_DIVISOR)
    return if (estimate.isFinite()) estimate else null
}

fun computeExercisePersonalRecords(history: List<LoggedSet>): ExercisePersonalRecords {
    var bestWeight: PersonalRecordEntry? = null
    var best1Rm: PersonalRecordEntry? = null
    var bestVolume: PersonalRecordEntry? = null
    var bestBodyweightReps: PersonalRecordEntry? = null

    for (set in history) {
        val reps = set.reps
        if (reps == null || reps < 1) continue

        val weight = set.weightKg
        if (weight != null && (!weight.isFinite() || weight < 0.0)) continue

        if (weight == null || weight == 0.0) {
            val repsValue = reps.toDouble()
            bestBodyweightReps = pickBetterRecord(
                current = bestBodyweightReps,
                type = PersonalRecordType.MOST_REPS_BODYWEIGHT,
                value = repsValue,
                candidate = set
            )
            continue
        }

        bestWeight = pickBetterRecord(
            current = bestWeight,
            type = PersonalRecordType.HEAVIEST_WEIGHT,
            value = weight,
            candidate = set
        )

        val e1rm = calculateEstimated1Rm(weight, reps)
        if (e1rm != null) {
            best1Rm = pickBetterRecord(
                current = best1Rm,
                type = PersonalRecordType.ESTIMATED_1RM,
                value = e1rm,
                candidate = set
            )
        }

        val volume = weight * reps.toDouble()
        if (volume.isFinite() && volume > 0.0) {
            bestVolume = pickBetterRecord(
                current = bestVolume,
                type = PersonalRecordType.BEST_VOLUME,
                value = volume,
                candidate = set
            )
        }
    }

    return ExercisePersonalRecords(
        heaviestWeight = bestWeight,
        estimated1Rm = best1Rm,
        bestVolume = bestVolume,
        mostRepsBodyweight = bestBodyweightReps
    )
}

fun prDetection(history: List<LoggedSet>, newSet: LoggedSet): Set<PersonalRecordType> {
    val reps = newSet.reps
    if (reps == null || reps < 1) return emptySet()

    val weight = newSet.weightKg
    if (weight != null && (!weight.isFinite() || weight < 0.0)) return emptySet()

    val baselineHistory = if (newSet.setId != 0L) {
        history.filter { it.setId != newSet.setId }
    } else {
        history.filter { it !== newSet }
    }
    val baseline = computeExercisePersonalRecords(baselineHistory)

    val broken = LinkedHashSet<PersonalRecordType>()
    if (weight == null || weight == 0.0) {
        val prevBw = baseline.mostRepsBodyweight?.value
        if (prevBw == null || reps.toDouble() > prevBw) {
            broken.add(PersonalRecordType.MOST_REPS_BODYWEIGHT)
        }
        return broken
    }

    val prevWeight = baseline.heaviestWeight?.value
    if (prevWeight == null || weight > prevWeight) {
        broken.add(PersonalRecordType.HEAVIEST_WEIGHT)
    }

    val e1rm = calculateEstimated1Rm(weight, reps)
    if (e1rm != null) {
        val prev1Rm = baseline.estimated1Rm?.value
        if (prev1Rm == null || e1rm > prev1Rm) {
            broken.add(PersonalRecordType.ESTIMATED_1RM)
        }
    }

    val volume = weight * reps.toDouble()
    if (volume.isFinite() && volume > 0.0) {
        val prevVolume = baseline.bestVolume?.value
        if (prevVolume == null || volume > prevVolume) {
            broken.add(PersonalRecordType.BEST_VOLUME)
        }
    }

    return broken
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
    if (value == current.value && isEarlierSet(candidate, current.set)) {
        return PersonalRecordEntry(type = type, value = value, set = candidate, date = candidate.date)
    }
    return current
}

private fun isEarlierSet(a: LoggedSet, b: LoggedSet): Boolean {
    if (a.date != b.date) return a.date < b.date
    if (a.createdAt != b.createdAt) return a.createdAt < b.createdAt
    if (a.position != b.position) return a.position < b.position
    return a.setId < b.setId
}
