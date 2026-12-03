package com.example.vitals.domain

import java.time.Duration
import java.time.Instant
import kotlin.math.roundToLong

const val MAX_VITALS_SAMPLES_PER_DAY = 5000
const val MAX_RAW_VITALS_READINGS_PER_DAY = 20
const val GLUCOSE_MG_DL_PER_MMOL_L = 18.0

private const val MAX_PLAUSIBLE_SLEEP_MINUTES = 24L * 60L
private const val MIN_PLAUSIBLE_BPM = 20L
private const val MAX_PLAUSIBLE_BPM = 260L
private const val MIN_PLAUSIBLE_HRV_MS = 1.0
private const val MAX_PLAUSIBLE_HRV_MS = 500.0
private const val MIN_PLAUSIBLE_SPO2_PCT = 50.0
private const val MAX_PLAUSIBLE_SPO2_PCT = 100.0
private const val MIN_PLAUSIBLE_RESP_RATE = 4.0
private const val MAX_PLAUSIBLE_RESP_RATE = 60.0
private const val MIN_PLAUSIBLE_TEMP_C = 30.0
private const val MAX_PLAUSIBLE_TEMP_C = 45.0
private const val MIN_PLAUSIBLE_SYS_MMHG = 40.0
private const val MAX_PLAUSIBLE_SYS_MMHG = 300.0
private const val MIN_PLAUSIBLE_DIA_MMHG = 20.0
private const val MAX_PLAUSIBLE_DIA_MMHG = 200.0
private const val MIN_PLAUSIBLE_GLUCOSE_MG_DL = 10.0
private const val MAX_PLAUSIBLE_GLUCOSE_MG_DL = 1200.0

enum class VitalsMetricType {
    SLEEP,
    HEART_RATE,
    RESTING_HEART_RATE,
    HRV,
    OXYGEN_SATURATION,
    RESPIRATORY_RATE,
    BODY_TEMPERATURE,
    BLOOD_PRESSURE,
    BLOOD_GLUCOSE
}

enum class SleepStageType {
    LIGHT,
    DEEP,
    REM,
    SLEEPING,
    AWAKE,
    AWAKE_IN_BED,
    OUT_OF_BED,
    UNKNOWN
}

data class RawSleepStage(
    val startTime: Instant,
    val endTime: Instant,
    val stage: SleepStageType
)

data class RawSleepSession(
    val startTime: Instant,
    val endTime: Instant,
    val sourcePackage: String,
    val stages: List<RawSleepStage> = emptyList()
)

data class RawHeartRateSample(
    val time: Instant,
    val beatsPerMinute: Long,
    val sourcePackage: String
)

/**
 * Daily aggregate summary read directly from Health Connect.
 * Health Connect's native aggregate de-duplicates overlapping sources according
 * to the user's Health Connect app priority settings.
 */
data class RawHeartRateAggregate(
    val minBpm: Long?,
    val maxBpm: Long?,
    val avgBpm: Long?,
    val count: Long?
)

data class RawScalarSample(
    val time: Instant,
    val value: Double,
    val sourcePackage: String
)

data class RawBloodPressureSample(
    val time: Instant,
    val systolicMmHg: Double,
    val diastolicMmHg: Double,
    val sourcePackage: String
)

data class RawVitalsSnapshot(
    val grantedMetrics: Set<VitalsMetricType>,
    val sleepSessions: List<RawSleepSession> = emptyList(),
    val heartRateSamples: List<RawHeartRateSample> = emptyList(),
    val heartRateAggregate: RawHeartRateAggregate? = null,
    val heartRateSamplesTruncated: Boolean = false,
    val restingHeartRateSamples: List<RawScalarSample> = emptyList(),
    val hrvSamples: List<RawScalarSample> = emptyList(),
    val oxygenSaturationSamples: List<RawScalarSample> = emptyList(),
    val respiratoryRateSamples: List<RawScalarSample> = emptyList(),
    val bodyTemperatureCelsiusSamples: List<RawScalarSample> = emptyList(),
    val bloodPressureSamples: List<RawBloodPressureSample> = emptyList(),
    val bloodGlucoseMgDlSamples: List<RawScalarSample> = emptyList(),
    val failedMetrics: Set<VitalsMetricType> = emptySet()
)

data class SleepSummary(
    val totalAsleepMinutes: Long,
    val lightMinutes: Long?,
    val deepMinutes: Long?,
    val remMinutes: Long?,
    val awakeMinutes: Long?,
    val hasStageBreakdown: Boolean,
    val bedtime: Instant,
    val wakeTime: Instant,
    val sessionCount: Int,
    val sourcePackage: String,
    val multipleSources: Boolean
)

/**
 * Heart rate daily summary.
 *
 * [minBpm], [maxBpm], [avgBpm], and [sampleCount] may use Health Connect's aggregate,
 * which already de-duplicates multiple sources by the user's app priority in Health Connect.
 * [latestBpm], [latestTime], and [sourcePackage] come from the single most recent valid sample.
 */
data class HeartRateSummary(
    val latestBpm: Long,
    val latestTime: Instant,
    val minBpm: Long,
    val maxBpm: Long,
    val avgBpm: Long,
    val sampleCount: Long,
    val sourcePackage: String,
    val multipleSources: Boolean,
    val truncated: Boolean
)

data class ScalarMetricSummary(
    val latestValue: Double,
    val latestTime: Instant,
    val minValue: Double,
    val maxValue: Double,
    val avgValue: Double,
    val sampleCount: Int,
    val sourcePackage: String,
    val multipleSources: Boolean
)

data class TemperatureReading(
    val time: Instant,
    val celsius: Double,
    val sourcePackage: String
)

data class BloodPressureReading(
    val time: Instant,
    val systolicMmHg: Double,
    val diastolicMmHg: Double,
    val sourcePackage: String
)

data class BloodGlucoseReading(
    val time: Instant,
    val mgPerDl: Double,
    val sourcePackage: String
)

data class RawReadingsSummary<T>(
    val readings: List<T>,
    val sourcePackage: String,
    val multipleSources: Boolean,
    val totalCount: Int
)

data class VitalsDaySummary(
    val sleep: SleepSummary? = null,
    val heartRate: HeartRateSummary? = null,
    val restingHeartRate: ScalarMetricSummary? = null,
    val hrv: ScalarMetricSummary? = null,
    val oxygenSaturation: ScalarMetricSummary? = null,
    val respiratoryRate: ScalarMetricSummary? = null,
    val bodyTemperature: RawReadingsSummary<TemperatureReading>? = null,
    val bloodPressure: RawReadingsSummary<BloodPressureReading>? = null,
    val bloodGlucose: RawReadingsSummary<BloodGlucoseReading>? = null
) {
    fun hasAnyData(): Boolean =
        sleep != null ||
            heartRate != null ||
            restingHeartRate != null ||
            hrv != null ||
            oxygenSaturation != null ||
            respiratoryRate != null ||
            bodyTemperature != null ||
            bloodPressure != null ||
            bloodGlucose != null
}

fun celsiusToFahrenheit(celsius: Double): Double =
    if (!celsius.isFinite()) Double.NaN else celsius * 9.0 / 5.0 + 32.0

fun fahrenheitToCelsius(fahrenheit: Double): Double =
    if (!fahrenheit.isFinite()) Double.NaN else (fahrenheit - 32.0) * 5.0 / 9.0

fun mgPerDlToMmolPerL(mgPerDl: Double): Double =
    if (!mgPerDl.isFinite()) Double.NaN else mgPerDl / GLUCOSE_MG_DL_PER_MMOL_L

fun mmolPerLToMgPerDl(mmolPerL: Double): Double =
    if (!mmolPerL.isFinite()) Double.NaN else mmolPerL * GLUCOSE_MG_DL_PER_MMOL_L

fun summarizeVitalsDay(
    snapshot: RawVitalsSnapshot,
    dayStart: Instant,
    nextDayStart: Instant,
    now: Instant
): VitalsDaySummary {
    return VitalsDaySummary(
        sleep = if (VitalsMetricType.SLEEP in snapshot.grantedMetrics) {
            summarizeSleep(
                sessions = snapshot.sleepSessions,
                dayStart = dayStart,
                nextDayStart = nextDayStart,
                now = now
            )
        } else null,
        heartRate = if (VitalsMetricType.HEART_RATE in snapshot.grantedMetrics) {
            summarizeHeartRate(
                samples = snapshot.heartRateSamples,
                aggregate = snapshot.heartRateAggregate,
                truncatedByGateway = snapshot.heartRateSamplesTruncated,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart)
            )
        } else null,
        restingHeartRate = if (VitalsMetricType.RESTING_HEART_RATE in snapshot.grantedMetrics) {
            summarizeScalarMetric(
                samples = snapshot.restingHeartRateSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                isPlausible = { it.isFinite() && it >= MIN_PLAUSIBLE_BPM && it <= MAX_PLAUSIBLE_BPM }
            )
        } else null,
        hrv = if (VitalsMetricType.HRV in snapshot.grantedMetrics) {
            summarizeScalarMetric(
                samples = snapshot.hrvSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                isPlausible = { it.isFinite() && it >= MIN_PLAUSIBLE_HRV_MS && it <= MAX_PLAUSIBLE_HRV_MS }
            )
        } else null,
        oxygenSaturation = if (VitalsMetricType.OXYGEN_SATURATION in snapshot.grantedMetrics) {
            summarizeScalarMetric(
                samples = snapshot.oxygenSaturationSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                isPlausible = { it.isFinite() && it >= MIN_PLAUSIBLE_SPO2_PCT && it <= MAX_PLAUSIBLE_SPO2_PCT }
            )
        } else null,
        respiratoryRate = if (VitalsMetricType.RESPIRATORY_RATE in snapshot.grantedMetrics) {
            summarizeScalarMetric(
                samples = snapshot.respiratoryRateSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                isPlausible = { it.isFinite() && it >= MIN_PLAUSIBLE_RESP_RATE && it <= MAX_PLAUSIBLE_RESP_RATE }
            )
        } else null,
        bodyTemperature = if (VitalsMetricType.BODY_TEMPERATURE in snapshot.grantedMetrics) {
            summarizeRawReadings(
                samples = snapshot.bodyTemperatureCelsiusSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                sourceOf = { it.sourcePackage },
                timeOf = { it.time },
                isPlausible = { it.value.isFinite() && it.value in MIN_PLAUSIBLE_TEMP_C..MAX_PLAUSIBLE_TEMP_C },
                mapItem = { TemperatureReading(time = it.time, celsius = it.value, sourcePackage = it.sourcePackage) }
            )
        } else null,
        bloodPressure = if (VitalsMetricType.BLOOD_PRESSURE in snapshot.grantedMetrics) {
            summarizeRawReadings(
                samples = snapshot.bloodPressureSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                sourceOf = { it.sourcePackage },
                timeOf = { it.time },
                isPlausible = {
                    it.systolicMmHg.isFinite() &&
                        it.diastolicMmHg.isFinite() &&
                        it.systolicMmHg in MIN_PLAUSIBLE_SYS_MMHG..MAX_PLAUSIBLE_SYS_MMHG &&
                        it.diastolicMmHg in MIN_PLAUSIBLE_DIA_MMHG..MAX_PLAUSIBLE_DIA_MMHG &&
                        it.systolicMmHg > it.diastolicMmHg
                },
                mapItem = {
                    BloodPressureReading(
                        time = it.time,
                        systolicMmHg = it.systolicMmHg,
                        diastolicMmHg = it.diastolicMmHg,
                        sourcePackage = it.sourcePackage
                    )
                }
            )
        } else null,
        bloodGlucose = if (VitalsMetricType.BLOOD_GLUCOSE in snapshot.grantedMetrics) {
            summarizeRawReadings(
                samples = snapshot.bloodGlucoseMgDlSamples,
                dayStart = dayStart,
                windowEnd = minInstant(now, nextDayStart),
                sourceOf = { it.sourcePackage },
                timeOf = { it.time },
                isPlausible = { it.value.isFinite() && it.value in MIN_PLAUSIBLE_GLUCOSE_MG_DL..MAX_PLAUSIBLE_GLUCOSE_MG_DL },
                mapItem = { BloodGlucoseReading(time = it.time, mgPerDl = it.value, sourcePackage = it.sourcePackage) }
            )
        } else null
    )
}

/**
 * Summarizes sleep for the target local day `[dayStart, nextDayStart)` without ever mixing origins.
 *
 * Eligibility:
 * - `session.startTime < session.endTime`
 * - `session.endTime >= dayStart && session.endTime < nextDayStart` (midnight boundary belongs to the wake-up day)
 * - `session.endTime <= now` (sessions ending in the future relative to the clock are ignored)
 *
 * Stage rules:
 * - When stages are present: asleep = LIGHT + DEEP + REM + SLEEPING.
 * - AWAKE, AWAKE_IN_BED, and OUT_OF_BED are excluded from asleep and counted in awake minutes.
 * - UNKNOWN stages are NOT counted as asleep because they indicate unclassified/ambiguous segments
 *   (e.g., sensor gaps or off-wrist periods) rather than verified sleep.
 * - When a session has no stages: asleep = `endTime - startTime`.
 *
 * Multi-source rule:
 * - Sessions are grouped per origin, overlapping intervals within that origin are merged, and the
 *   origin with the largest asleep total is chosen (all metrics and bed/wake times come from it).
 */
internal fun summarizeSleep(
    sessions: List<RawSleepSession>,
    dayStart: Instant,
    nextDayStart: Instant,
    now: Instant
): SleepSummary? {
    val eligible = sessions.filter { session ->
        session.sourcePackage.isNotBlank() &&
            session.startTime.isBefore(session.endTime) &&
            !session.endTime.isBefore(dayStart) &&
            session.endTime.isBefore(nextDayStart) &&
            !session.endTime.isAfter(now)
    }
    if (eligible.isEmpty()) return null

    val perOriginSummaries = eligible
        .groupBy { it.sourcePackage }
        .mapNotNull { (origin, originSessions) ->
            buildOriginSleepSummary(origin, originSessions)
        }
    if (perOriginSummaries.isEmpty()) return null

    val multipleSources = perOriginSummaries.size > 1
    val winner = perOriginSummaries.maxWith(
        compareBy<OriginSleepCalc> { it.totalAsleepMinutes }
            .thenBy { it.wakeTime }
            .thenByDescending { it.sourcePackage }
    )

    return SleepSummary(
        totalAsleepMinutes = winner.totalAsleepMinutes,
        lightMinutes = winner.lightMinutes,
        deepMinutes = winner.deepMinutes,
        remMinutes = winner.remMinutes,
        awakeMinutes = winner.awakeMinutes,
        hasStageBreakdown = winner.hasStageBreakdown,
        bedtime = winner.bedtime,
        wakeTime = winner.wakeTime,
        sessionCount = winner.sessionCount,
        sourcePackage = winner.sourcePackage,
        multipleSources = multipleSources
    )
}

private data class TimeSpan(val start: Instant, val end: Instant)

private data class OriginSleepCalc(
    val sourcePackage: String,
    val totalAsleepMinutes: Long,
    val lightMinutes: Long?,
    val deepMinutes: Long?,
    val remMinutes: Long?,
    val awakeMinutes: Long?,
    val hasStageBreakdown: Boolean,
    val bedtime: Instant,
    val wakeTime: Instant,
    val sessionCount: Int
)

private fun buildOriginSleepSummary(
    origin: String,
    sessions: List<RawSleepSession>
): OriginSleepCalc? {
    val asleepSpans = mutableListOf<TimeSpan>()
    val lightSpans = mutableListOf<TimeSpan>()
    val deepSpans = mutableListOf<TimeSpan>()
    val remSpans = mutableListOf<TimeSpan>()
    val awakeSpans = mutableListOf<TimeSpan>()
    var anyDetailedStages = false

    for (session in sessions) {
        if (session.stages.isEmpty()) {
            asleepSpans.add(TimeSpan(session.startTime, session.endTime))
        } else {
            for (stage in session.stages) {
                val clampedStart = maxInstant(stage.startTime, session.startTime)
                val clampedEnd = minInstant(stage.endTime, session.endTime)
                if (!clampedStart.isBefore(clampedEnd)) continue
                val span = TimeSpan(clampedStart, clampedEnd)
                when (stage.stage) {
                    SleepStageType.LIGHT -> {
                        anyDetailedStages = true
                        lightSpans.add(span)
                        asleepSpans.add(span)
                    }
                    SleepStageType.DEEP -> {
                        anyDetailedStages = true
                        deepSpans.add(span)
                        asleepSpans.add(span)
                    }
                    SleepStageType.REM -> {
                        anyDetailedStages = true
                        remSpans.add(span)
                        asleepSpans.add(span)
                    }
                    SleepStageType.SLEEPING -> {
                        asleepSpans.add(span)
                    }
                    SleepStageType.AWAKE,
                    SleepStageType.AWAKE_IN_BED,
                    SleepStageType.OUT_OF_BED -> {
                        awakeSpans.add(span)
                    }
                    SleepStageType.UNKNOWN -> {
                        // Excluded from asleep; unclassified/ambiguous sensor segment.
                    }
                }
            }
        }
    }

    val totalAsleepMillis = mergedDurationMillis(asleepSpans)
    val totalAsleepMinutes = totalAsleepMillis / 60_000L
    if (totalAsleepMinutes <= 0L || totalAsleepMinutes > MAX_PLAUSIBLE_SLEEP_MINUTES) {
        return null
    }

    val hasBreakdown = anyDetailedStages || awakeSpans.isNotEmpty()
    val lightMin = if (anyDetailedStages) mergedDurationMillis(lightSpans) / 60_000L else null
    val deepMin = if (anyDetailedStages) mergedDurationMillis(deepSpans) / 60_000L else null
    val remMin = if (anyDetailedStages) mergedDurationMillis(remSpans) / 60_000L else null
    val awakeMin = if (hasBreakdown) mergedDurationMillis(awakeSpans) / 60_000L else null

    val bedtime = sessions.minOf { it.startTime }
    val wakeTime = sessions.maxOf { it.endTime }

    return OriginSleepCalc(
        sourcePackage = origin,
        totalAsleepMinutes = totalAsleepMinutes,
        lightMinutes = lightMin,
        deepMinutes = deepMin,
        remMinutes = remMin,
        awakeMinutes = awakeMin,
        hasStageBreakdown = anyDetailedStages,
        bedtime = bedtime,
        wakeTime = wakeTime,
        sessionCount = sessions.size
    )
}

private fun mergedDurationMillis(spans: List<TimeSpan>): Long {
    if (spans.isEmpty()) return 0L
    val sorted = spans.sortedBy { it.start }
    var totalMillis = 0L
    var curStart = sorted[0].start
    var curEnd = sorted[0].end
    for (i in 1 until sorted.size) {
        val next = sorted[i]
        if (!next.start.isAfter(curEnd)) {
            if (next.end.isAfter(curEnd)) {
                curEnd = next.end
            }
        } else {
            totalMillis += Duration.between(curStart, curEnd).toMillis().coerceAtLeast(0L)
            curStart = next.start
            curEnd = next.end
        }
    }
    totalMillis += Duration.between(curStart, curEnd).toMillis().coerceAtLeast(0L)
    return totalMillis
}

internal fun summarizeHeartRate(
    samples: List<RawHeartRateSample>,
    aggregate: RawHeartRateAggregate?,
    truncatedByGateway: Boolean,
    dayStart: Instant,
    windowEnd: Instant
): HeartRateSummary? {
    val validSorted = samples
        .asSequence()
        .filter {
            it.sourcePackage.isNotBlank() &&
                !it.time.isBefore(dayStart) &&
                !it.time.isAfter(windowEnd) &&
                it.beatsPerMinute in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM
        }
        .sortedByDescending { it.time }
        .toList()

    if (validSorted.isEmpty()) return null

    val wasTruncated = truncatedByGateway || validSorted.size > MAX_VITALS_SAMPLES_PER_DAY
    val capped = validSorted.take(MAX_VITALS_SAMPLES_PER_DAY)

    val newest = capped.first()
    val chosenOrigin = newest.sourcePackage
    val multipleSources = capped.asSequence().map { it.sourcePackage }.distinct().take(2).count() > 1

    val chosenSamples = capped.filter { it.sourcePackage == chosenOrigin }
    val aggMin = aggregate?.minBpm?.takeIf { it in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM }
    val aggMax = aggregate?.maxBpm?.takeIf { it in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM }
    val aggAvg = aggregate?.avgBpm?.takeIf { it in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM }
    val aggCount = aggregate?.count?.takeIf { it > 0L }

    val useAggregate = aggMin != null && aggMax != null && aggAvg != null && aggCount != null && aggMin <= aggMax

    val minBpm = if (useAggregate) aggMin!! else chosenSamples.minOf { it.beatsPerMinute }
    val maxBpm = if (useAggregate) aggMax!! else chosenSamples.maxOf { it.beatsPerMinute }
    val avgBpm = if (useAggregate) aggAvg!! else chosenSamples.map { it.beatsPerMinute }.average().roundToLong()
    val sampleCount = if (useAggregate) aggCount!! else chosenSamples.size.toLong()

    return HeartRateSummary(
        latestBpm = newest.beatsPerMinute,
        latestTime = newest.time,
        minBpm = minBpm,
        maxBpm = maxBpm,
        avgBpm = avgBpm,
        sampleCount = sampleCount,
        sourcePackage = chosenOrigin,
        multipleSources = multipleSources,
        truncated = wasTruncated
    )
}

private inline fun summarizeScalarMetric(
    samples: List<RawScalarSample>,
    dayStart: Instant,
    windowEnd: Instant,
    crossinline isPlausible: (Double) -> Boolean
): ScalarMetricSummary? {
    val validSorted = samples
        .asSequence()
        .filter {
            it.sourcePackage.isNotBlank() &&
                !it.time.isBefore(dayStart) &&
                !it.time.isAfter(windowEnd) &&
                isPlausible(it.value)
        }
        .sortedByDescending { it.time }
        .take(MAX_VITALS_SAMPLES_PER_DAY)
        .toList()

    if (validSorted.isEmpty()) return null

    val newest = validSorted.first()
    val chosenOrigin = newest.sourcePackage
    val multipleSources = validSorted.asSequence().map { it.sourcePackage }.distinct().take(2).count() > 1
    val originSamples = validSorted.filter { it.sourcePackage == chosenOrigin }

    val minValue = originSamples.minOf { it.value }
    val maxValue = originSamples.maxOf { it.value }
    val avgValue = originSamples.sumOf { it.value } / originSamples.size.toDouble()

    return ScalarMetricSummary(
        latestValue = newest.value,
        latestTime = newest.time,
        minValue = minValue,
        maxValue = maxValue,
        avgValue = avgValue,
        sampleCount = originSamples.size,
        sourcePackage = chosenOrigin,
        multipleSources = multipleSources
    )
}

private inline fun <S, R> summarizeRawReadings(
    samples: List<S>,
    dayStart: Instant,
    windowEnd: Instant,
    crossinline sourceOf: (S) -> String,
    crossinline timeOf: (S) -> Instant,
    crossinline isPlausible: (S) -> Boolean,
    crossinline mapItem: (S) -> R
): RawReadingsSummary<R>? {
    val validSorted = samples
        .asSequence()
        .filter { s ->
            val t = timeOf(s)
            sourceOf(s).isNotBlank() &&
                !t.isBefore(dayStart) &&
                !t.isAfter(windowEnd) &&
                isPlausible(s)
        }
        .sortedByDescending { timeOf(it) }
        .take(MAX_VITALS_SAMPLES_PER_DAY)
        .toList()

    if (validSorted.isEmpty()) return null

    val newest = validSorted.first()
    val chosenOrigin = sourceOf(newest)
    val multipleSources = validSorted.asSequence().map { sourceOf(it) }.distinct().take(2).count() > 1
    val originReadings = validSorted.filter { sourceOf(it) == chosenOrigin }

    return RawReadingsSummary(
        readings = originReadings.take(MAX_RAW_VITALS_READINGS_PER_DAY).map(mapItem),
        sourcePackage = chosenOrigin,
        multipleSources = multipleSources,
        totalCount = originReadings.size
    )
}

private fun minInstant(a: Instant, b: Instant): Instant = if (a.isBefore(b)) a else b
private fun maxInstant(a: Instant, b: Instant): Instant = if (a.isAfter(b)) a else b
