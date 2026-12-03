package com.example.vitals.domain

import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.formatUpdatedTime
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.vitals.data.VitalsDayResult
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

const val MAX_VITALS_LOOKBACK_DAYS = 30L
const val MAX_DISPLAYED_RAW_READINGS = 3

enum class SleepBarStage {
    DEEP,
    LIGHT,
    REM,
    AWAKE
}

data class SleepBarSegment(
    val stage: SleepBarStage,
    val minutes: Long,
    val fraction: Float
)

data class DurationParts(
    val hours: Long,
    val minutes: Long
)

data class SleepPresentation(
    val totalDuration: DurationParts,
    val bedtimeFormatted: String,
    val wakeTimeFormatted: String,
    val lightDuration: DurationParts?,
    val deepDuration: DurationParts?,
    val remDuration: DurationParts?,
    val awakeDuration: DurationParts?,
    val hasStageBreakdown: Boolean,
    val barSegments: List<SleepBarSegment>,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class HeartRatePresentation(
    val latestBpm: Long,
    val latestTimeFormatted: String,
    val minBpm: Long,
    val maxBpm: Long,
    val avgBpm: Long,
    val sampleCount: Long,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class RestingHeartRatePresentation(
    val latestBpm: Long,
    val latestTimeFormatted: String,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class HrvPresentation(
    val latestMsFormatted: String,
    val latestTimeFormatted: String,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class OxygenSaturationPresentation(
    val latestPctFormatted: String,
    val minPctFormatted: String,
    val avgPctFormatted: String,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class RespiratoryRatePresentation(
    val latestRateFormatted: String,
    val latestTimeFormatted: String,
    val sourceLabel: String,
    val multipleSources: Boolean
)

data class TemperatureReadingItem(
    val valueFormatted: String,
    val timeFormatted: String,
    val unit: VitalsTempUnit
)

data class BloodPressureReadingItem(
    val systolicMmHg: Int,
    val diastolicMmHg: Int,
    val timeFormatted: String
)

data class GlucoseReadingItem(
    val valueFormatted: String,
    val timeFormatted: String,
    val unit: VitalsGlucoseUnit
)

data class RawReadingsPresentation<T>(
    val readings: List<T>,
    val extraNotShownCount: Int,
    val sourceLabel: String,
    val multipleSources: Boolean
)

sealed interface ProgressVitalsUiState {
    data object Hidden : ProgressVitalsUiState

    data class NeedsPermission(
        val selectedEpochDay: Long,
        val todayEpochDay: Long
    ) : ProgressVitalsUiState

    data class Unavailable(
        val reason: HealthConnectAvailability
    ) : ProgressVitalsUiState

    data class Loading(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean
    ) : ProgressVitalsUiState

    data class Error(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean
    ) : ProgressVitalsUiState

    data class Content(
        val selectedEpochDay: Long,
        val todayEpochDay: Long,
        val canGoPrevious: Boolean,
        val canGoNext: Boolean,
        val sleep: SleepPresentation? = null,
        val heartRate: HeartRatePresentation? = null,
        val restingHeartRate: RestingHeartRatePresentation? = null,
        val hrv: HrvPresentation? = null,
        val oxygenSaturation: OxygenSaturationPresentation? = null,
        val respiratoryRate: RespiratoryRatePresentation? = null,
        val bodyTemperature: RawReadingsPresentation<TemperatureReadingItem>? = null,
        val bloodPressure: RawReadingsPresentation<BloodPressureReadingItem>? = null,
        val bloodGlucose: RawReadingsPresentation<GlucoseReadingItem>? = null,
        val missingMetrics: List<VitalsMetricType> = emptyList(),
        val hasFailedMetrics: Boolean = false
    ) : ProgressVitalsUiState {
        val hasAnyMetricData: Boolean
            get() = sleep != null ||
                heartRate != null ||
                restingHeartRate != null ||
                hrv != null ||
                oxygenSaturation != null ||
                respiratoryRate != null ||
                bodyTemperature != null ||
                bloodPressure != null ||
                bloodGlucose != null
    }
}

private val KNOWN_SOURCE_LABELS: Map<String, String> = mapOf(
    "com.google.android.apps.fitness" to "Google Fit",
    "com.sec.android.app.shealth" to "Samsung Health",
    "com.samsung.android.wear.shealth" to "Samsung Health Monitor",
    "com.fitbit.FitbitMobile" to "Fitbit",
    "com.google.android.apps.health" to "Google Health",
    "com.garmin.android.apps.connectmobile" to "Garmin Connect",
    "com.ouraring.oura" to "Oura",
    "com.withings.wiscale2" to "Withings",
    "com.xiaomi.wearable" to "Mi Fitness",
    "com.mi.health" to "Mi Fitness",
    "com.huami.watch.hmwatchmanager" to "Zepp",
    "com.google.android.apps.healthdata" to "Health Connect",
    "com.google.android.healthconnect.controller" to "Health Connect"
)

fun friendlyVitalsSourceLabel(packageName: String): String {
    val trimmed = packageName.trim()
    if (trimmed.isEmpty()) return ""
    return KNOWN_SOURCE_LABELS[trimmed] ?: trimmed
}

fun clampVitalsEpochDay(
    epochDay: Long,
    todayEpochDay: Long,
    maxLookbackDays: Long = MAX_VITALS_LOOKBACK_DAYS
): Long {
    val minEpochDay = todayEpochDay - maxLookbackDays.coerceAtLeast(0L)
    return epochDay.coerceIn(minEpochDay, todayEpochDay)
}

fun canNavigateVitalsPrevious(
    selectedEpochDay: Long,
    todayEpochDay: Long,
    maxLookbackDays: Long = MAX_VITALS_LOOKBACK_DAYS
): Boolean = selectedEpochDay > (todayEpochDay - maxLookbackDays.coerceAtLeast(0L))

fun canNavigateVitalsNext(
    selectedEpochDay: Long,
    todayEpochDay: Long
): Boolean = selectedEpochDay < todayEpochDay

fun buildVitalsLoadingState(
    selectedEpochDay: Long,
    todayEpochDay: Long
): ProgressVitalsUiState.Loading = ProgressVitalsUiState.Loading(
    selectedEpochDay = selectedEpochDay,
    todayEpochDay = todayEpochDay,
    canGoPrevious = canNavigateVitalsPrevious(selectedEpochDay, todayEpochDay),
    canGoNext = canNavigateVitalsNext(selectedEpochDay, todayEpochDay)
)

fun splitDurationMinutes(totalMinutes: Long): DurationParts {
    val safe = totalMinutes.coerceAtLeast(0L)
    return DurationParts(
        hours = safe / 60L,
        minutes = safe % 60L
    )
}

fun computeSleepBarSegments(sleep: SleepSummary): List<SleepBarSegment> {
    if (!sleep.hasStageBreakdown) return emptyList()
    val candidates = listOf(
        SleepBarStage.DEEP to (sleep.deepMinutes ?: 0L).coerceAtLeast(0L),
        SleepBarStage.LIGHT to (sleep.lightMinutes ?: 0L).coerceAtLeast(0L),
        SleepBarStage.REM to (sleep.remMinutes ?: 0L).coerceAtLeast(0L),
        SleepBarStage.AWAKE to (sleep.awakeMinutes ?: 0L).coerceAtLeast(0L)
    ).filter { it.second > 0L }

    if (candidates.isEmpty()) return emptyList()
    val totalMinutes = candidates.sumOf { it.second }
    if (totalMinutes <= 0L) return emptyList()

    val rawFractions = candidates.map { (_, mins) ->
        (mins.toDouble() / totalMinutes.toDouble()).toFloat()
    }
    if (rawFractions.any { !it.isFinite() || it <= 0f }) return emptyList()

    return candidates.mapIndexed { index, (stage, mins) ->
        SleepBarSegment(
            stage = stage,
            minutes = mins,
            fraction = rawFractions[index]
        )
    }
}

/**
 * Distributes [totalWidth] across [fractions.size] sleep segments separated by [gapWidth],
 * enforcing [minSegmentWidth] for tiny non-zero stages without ever overflowing [totalWidth].
 */
fun distributeSleepSegmentWidths(
    fractions: List<Float>,
    totalWidth: Float,
    gapWidth: Float,
    minSegmentWidth: Float
): List<Float> {
    val count = fractions.size
    if (count == 0) return emptyList()
    if (!totalWidth.isFinite() || totalWidth <= 0f) return List(count) { 0f }

    val safeGap = if (gapWidth.isFinite() && gapWidth > 0f) gapWidth else 0f
    val totalGaps = safeGap * (count - 1).coerceAtLeast(0)
    val available = (totalWidth - totalGaps).coerceAtLeast(0f)
    if (available <= 0f) return List(count) { 0f }

    val safeFractions = fractions.map { f -> if (f.isFinite() && f > 0f) f else 0f }
    val fractionSum = safeFractions.sum()
    if (!fractionSum.isFinite() || fractionSum <= 0f) return List(count) { 0f }

    val normalized = safeFractions.map { it / fractionSum }
    val safeMin = if (minSegmentWidth.isFinite() && minSegmentWidth > 0f) {
        minSegmentWidth.coerceAtMost(available / count.toFloat())
    } else {
        0f
    }

    val widths = normalized.map { it * available }.toFloatArray()
    val locked = BooleanArray(count)
    var remainingWidth = available

    while (true) {
        var unlockedFractionSum = 0f
        for (i in 0 until count) {
            if (!locked[i]) unlockedFractionSum += normalized[i]
        }
        if (unlockedFractionSum <= 0f) break

        var newlyLocked = false
        for (i in 0 until count) {
            if (!locked[i]) {
                val tentative = remainingWidth * (normalized[i] / unlockedFractionSum)
                if (tentative < safeMin) {
                    widths[i] = safeMin
                    locked[i] = true
                    remainingWidth = (remainingWidth - safeMin).coerceAtLeast(0f)
                    newlyLocked = true
                }
            }
        }
        if (!newlyLocked) {
            for (i in 0 until count) {
                if (!locked[i]) {
                    widths[i] = remainingWidth * (normalized[i] / unlockedFractionSum)
                }
            }
            break
        }
    }

    return widths.map { it.coerceAtLeast(0f) }
}

fun buildProgressVitalsUiState(
    result: VitalsDayResult,
    selectedEpochDay: Long,
    todayEpochDay: Long,
    tempUnit: VitalsTempUnit,
    glucoseUnit: VitalsGlucoseUnit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault()
): ProgressVitalsUiState {
    val canPrev = canNavigateVitalsPrevious(selectedEpochDay, todayEpochDay)
    val canNext = canNavigateVitalsNext(selectedEpochDay, todayEpochDay)

    return when (result) {
        VitalsDayResult.Disabled -> ProgressVitalsUiState.Hidden
        VitalsDayResult.NoPermission -> ProgressVitalsUiState.NeedsPermission(
            selectedEpochDay = selectedEpochDay,
            todayEpochDay = todayEpochDay
        )
        is VitalsDayResult.Unavailable -> ProgressVitalsUiState.Unavailable(reason = result.reason)
        VitalsDayResult.Error -> ProgressVitalsUiState.Error(
            selectedEpochDay = selectedEpochDay,
            todayEpochDay = todayEpochDay,
            canGoPrevious = canPrev,
            canGoNext = canNext
        )
        is VitalsDayResult.NoData -> {
            val actualNotShared = (result.missingMetrics - result.failedMetrics).sortedBy { it.ordinal }
            ProgressVitalsUiState.Content(
                selectedEpochDay = selectedEpochDay,
                todayEpochDay = todayEpochDay,
                canGoPrevious = canPrev,
                canGoNext = canNext,
                missingMetrics = actualNotShared,
                hasFailedMetrics = result.failedMetrics.isNotEmpty()
            )
        }
        is VitalsDayResult.Loaded -> {
            val actualNotShared = (result.missingMetrics - result.failedMetrics).sortedBy { it.ordinal }
            val s = result.summary
            val sleepUi = s.sleep?.let { mapSleep(it, zoneId, locale) }
            val hrUi = s.heartRate?.let { mapHeartRate(it, zoneId, locale) }
            val rhrUi = s.restingHeartRate?.let { mapRestingHeartRate(it, zoneId, locale) }
            val hrvUi = s.hrv?.let { mapHrv(it, zoneId, locale) }
            val spo2Ui = s.oxygenSaturation?.let { mapOxygenSaturation(it, locale) }
            val respUi = s.respiratoryRate?.let { mapRespiratoryRate(it, zoneId, locale) }
            val tempUi = s.bodyTemperature?.let { mapTemperature(it, tempUnit, zoneId, locale) }
            val bpUi = s.bloodPressure?.let { mapBloodPressure(it, zoneId, locale) }
            val glucoseUi = s.bloodGlucose?.let { mapGlucose(it, glucoseUnit, zoneId, locale) }

            ProgressVitalsUiState.Content(
                selectedEpochDay = selectedEpochDay,
                todayEpochDay = todayEpochDay,
                canGoPrevious = canPrev,
                canGoNext = canNext,
                sleep = sleepUi,
                heartRate = hrUi,
                restingHeartRate = rhrUi,
                hrv = hrvUi,
                oxygenSaturation = spo2Ui,
                respiratoryRate = respUi,
                bodyTemperature = tempUi,
                bloodPressure = bpUi,
                bloodGlucose = glucoseUi,
                missingMetrics = actualNotShared,
                hasFailedMetrics = result.failedMetrics.isNotEmpty()
            )
        }
    }
}

private fun mapSleep(
    sleep: SleepSummary,
    zoneId: ZoneId,
    locale: Locale
): SleepPresentation = SleepPresentation(
    totalDuration = splitDurationMinutes(sleep.totalAsleepMinutes),
    bedtimeFormatted = formatUpdatedTime(sleep.bedtime, zoneId, locale),
    wakeTimeFormatted = formatUpdatedTime(sleep.wakeTime, zoneId, locale),
    lightDuration = sleep.lightMinutes?.takeIf { it > 0L }?.let(::splitDurationMinutes),
    deepDuration = sleep.deepMinutes?.takeIf { it > 0L }?.let(::splitDurationMinutes),
    remDuration = sleep.remMinutes?.takeIf { it > 0L }?.let(::splitDurationMinutes),
    awakeDuration = sleep.awakeMinutes?.takeIf { it > 0L }?.let(::splitDurationMinutes),
    hasStageBreakdown = sleep.hasStageBreakdown,
    barSegments = computeSleepBarSegments(sleep),
    sourceLabel = friendlyVitalsSourceLabel(sleep.sourcePackage),
    multipleSources = sleep.multipleSources
)

private fun mapHeartRate(
    hr: HeartRateSummary,
    zoneId: ZoneId,
    locale: Locale
): HeartRatePresentation = HeartRatePresentation(
    latestBpm = hr.latestBpm,
    latestTimeFormatted = formatUpdatedTime(hr.latestTime, zoneId, locale),
    minBpm = hr.minBpm,
    maxBpm = hr.maxBpm,
    avgBpm = hr.avgBpm,
    sampleCount = hr.sampleCount,
    sourceLabel = friendlyVitalsSourceLabel(hr.sourcePackage),
    multipleSources = hr.multipleSources
)

private fun mapRestingHeartRate(
    rhr: ScalarMetricSummary,
    zoneId: ZoneId,
    locale: Locale
): RestingHeartRatePresentation? {
    if (!rhr.latestValue.isFinite()) return null
    return RestingHeartRatePresentation(
        latestBpm = rhr.latestValue.roundToLong(),
        latestTimeFormatted = formatUpdatedTime(rhr.latestTime, zoneId, locale),
        sourceLabel = friendlyVitalsSourceLabel(rhr.sourcePackage),
        multipleSources = rhr.multipleSources
    )
}

private fun mapHrv(
    hrv: ScalarMetricSummary,
    zoneId: ZoneId,
    locale: Locale
): HrvPresentation? {
    if (!hrv.latestValue.isFinite()) return null
    return HrvPresentation(
        latestMsFormatted = formatDecimalValue(hrv.latestValue, decimals = 1, trimTrailingZero = true, locale = locale),
        latestTimeFormatted = formatUpdatedTime(hrv.latestTime, zoneId, locale),
        sourceLabel = friendlyVitalsSourceLabel(hrv.sourcePackage),
        multipleSources = hrv.multipleSources
    )
}

private fun mapOxygenSaturation(
    spo2: ScalarMetricSummary,
    locale: Locale
): OxygenSaturationPresentation? {
    if (!spo2.latestValue.isFinite() || !spo2.minValue.isFinite() || !spo2.avgValue.isFinite()) {
        return null
    }
    return OxygenSaturationPresentation(
        latestPctFormatted = formatDecimalValue(spo2.latestValue, decimals = 1, trimTrailingZero = true, locale = locale),
        minPctFormatted = formatDecimalValue(spo2.minValue, decimals = 1, trimTrailingZero = true, locale = locale),
        avgPctFormatted = formatDecimalValue(spo2.avgValue, decimals = 1, trimTrailingZero = true, locale = locale),
        sourceLabel = friendlyVitalsSourceLabel(spo2.sourcePackage),
        multipleSources = spo2.multipleSources
    )
}

private fun mapRespiratoryRate(
    resp: ScalarMetricSummary,
    zoneId: ZoneId,
    locale: Locale
): RespiratoryRatePresentation? {
    if (!resp.latestValue.isFinite()) return null
    return RespiratoryRatePresentation(
        latestRateFormatted = formatDecimalValue(resp.latestValue, decimals = 1, trimTrailingZero = true, locale = locale),
        latestTimeFormatted = formatUpdatedTime(resp.latestTime, zoneId, locale),
        sourceLabel = friendlyVitalsSourceLabel(resp.sourcePackage),
        multipleSources = resp.multipleSources
    )
}

private fun mapTemperature(
    raw: RawReadingsSummary<TemperatureReading>,
    unit: VitalsTempUnit,
    zoneId: ZoneId,
    locale: Locale
): RawReadingsPresentation<TemperatureReadingItem>? {
    val items = raw.readings
        .take(MAX_DISPLAYED_RAW_READINGS)
        .mapNotNull { reading ->
            val converted = when (unit) {
                VitalsTempUnit.CELSIUS -> reading.celsius
                VitalsTempUnit.FAHRENHEIT -> celsiusToFahrenheit(reading.celsius)
            }
            if (!converted.isFinite()) return@mapNotNull null
            TemperatureReadingItem(
                valueFormatted = formatDecimalValue(converted, decimals = 1, trimTrailingZero = false, locale = locale),
                timeFormatted = formatUpdatedTime(reading.time, zoneId, locale),
                unit = unit
            )
        }
    if (items.isEmpty()) return null
    return RawReadingsPresentation(
        readings = items,
        extraNotShownCount = (raw.totalCount - items.size).coerceAtLeast(0),
        sourceLabel = friendlyVitalsSourceLabel(raw.sourcePackage),
        multipleSources = raw.multipleSources
    )
}

private fun mapBloodPressure(
    raw: RawReadingsSummary<BloodPressureReading>,
    zoneId: ZoneId,
    locale: Locale
): RawReadingsPresentation<BloodPressureReadingItem>? {
    val items = raw.readings
        .take(MAX_DISPLAYED_RAW_READINGS)
        .mapNotNull { reading ->
            if (!reading.systolicMmHg.isFinite() || !reading.diastolicMmHg.isFinite()) {
                return@mapNotNull null
            }
            BloodPressureReadingItem(
                systolicMmHg = reading.systolicMmHg.roundToInt(),
                diastolicMmHg = reading.diastolicMmHg.roundToInt(),
                timeFormatted = formatUpdatedTime(reading.time, zoneId, locale)
            )
        }
    if (items.isEmpty()) return null
    return RawReadingsPresentation(
        readings = items,
        extraNotShownCount = (raw.totalCount - items.size).coerceAtLeast(0),
        sourceLabel = friendlyVitalsSourceLabel(raw.sourcePackage),
        multipleSources = raw.multipleSources
    )
}

private fun mapGlucose(
    raw: RawReadingsSummary<BloodGlucoseReading>,
    unit: VitalsGlucoseUnit,
    zoneId: ZoneId,
    locale: Locale
): RawReadingsPresentation<GlucoseReadingItem>? {
    val items = raw.readings
        .take(MAX_DISPLAYED_RAW_READINGS)
        .mapNotNull { reading ->
            val converted = when (unit) {
                VitalsGlucoseUnit.MG_DL -> reading.mgPerDl
                VitalsGlucoseUnit.MMOL_L -> mgPerDlToMmolPerL(reading.mgPerDl)
            }
            if (!converted.isFinite()) return@mapNotNull null
            val formatted = when (unit) {
                VitalsGlucoseUnit.MG_DL -> NumberFormat.getIntegerInstance(locale).format(converted.roundToLong())
                VitalsGlucoseUnit.MMOL_L -> formatDecimalValue(converted, decimals = 1, trimTrailingZero = false, locale = locale)
            }
            GlucoseReadingItem(
                valueFormatted = formatted,
                timeFormatted = formatUpdatedTime(reading.time, zoneId, locale),
                unit = unit
            )
        }
    if (items.isEmpty()) return null
    return RawReadingsPresentation(
        readings = items,
        extraNotShownCount = (raw.totalCount - items.size).coerceAtLeast(0),
        sourceLabel = friendlyVitalsSourceLabel(raw.sourcePackage),
        multipleSources = raw.multipleSources
    )
}

private fun formatDecimalValue(
    value: Double,
    decimals: Int,
    trimTrailingZero: Boolean,
    locale: Locale
): String {
    val pattern = if (decimals <= 0) {
        "0"
    } else {
        val frac = if (trimTrailingZero) "#".repeat(decimals) else "0".repeat(decimals)
        "0.$frac"
    }
    return DecimalFormat(pattern, DecimalFormatSymbols(locale)).format(value)
}
