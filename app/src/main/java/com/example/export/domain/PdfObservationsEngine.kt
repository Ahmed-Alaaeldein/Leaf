package com.example.export.domain

import com.example.diary.domain.SUPPLEMENT_UL_EXEMPT_KEYS
import com.example.diary.domain.evaluateSupplementUl
import com.example.energy.data.TrackerEnergyResult
import com.example.progress.domain.VolumeBandThresholds
import com.example.targets.domain.NutrientStatus
import com.example.targets.domain.evaluateNutrient
import com.example.weight.domain.SmoothedWeightPoint
import com.example.weight.domain.WeightTrendCalculator
import com.example.weight.domain.WeightTrendComputer
import com.example.workoutlog.domain.kgToDisplay
import com.example.workouts.domain.MuscleRegion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Kotlin rule engine producing neutral, data-backed observations for the PDF report.
 * Zero android.* dependencies; all copy is resolved via [PdfObservationTextResolver].
 */
object PdfObservationsEngine {

    const val MIN_LOGGED_NUTRITION_DAYS = 5
    const val MIN_COMPLETE_DAYS_RATIO = 0.80
    const val COMPLETE_DAYS_THRESHOLD_PERCENT = 80
    const val GAP_THRESHOLD_RATIO = 0.70
    const val GAP_THRESHOLD_PERCENT = 70
    const val MAX_GAP_NUTRIENTS = 3
    const val MAX_UL_ALERTS = 3
    const val MAX_SUGGESTIONS_PER_GAP = PdfFoodSuggestionsRanker.MAX_SUGGESTIONS_PER_GAP
    const val MIN_SUGGESTION_TARGET_RATIO = PdfFoodSuggestionsRanker.MIN_SUGGESTION_TARGET_RATIO
    const val MAX_SUGGESTION_UL_RATIO = PdfFoodSuggestionsRanker.MAX_SUGGESTION_UL_RATIO
    const val CALORIE_DENSITY_FLOOR_KCAL = PdfFoodSuggestionsRanker.CALORIE_DENSITY_FLOOR_KCAL
    const val DEFAULT_FALLBACK_GRAMS = PdfFoodSuggestionsRanker.DEFAULT_FALLBACK_GRAMS

    const val MIN_WORKOUT_WINDOW_DAYS = 7
    const val MIN_WORKOUT_SESSIONS = 2
    const val MAX_WORKOUT_REGIONS_LISTED = 4

    const val MIN_TRACKER_DAYS = 3
    const val MAX_CONSECUTIVE_TRACKER_ERRORS = 3
    const val TRACKER_QUERY_TIME_LIMIT_MS = 3_000L

    const val MIN_WEIGHT_ENTRIES = 3
    const val MIN_WEIGHT_SPAN_DAYS = 7
    const val WEIGHT_WEEKLY_RATE_MIN_SPAN_DAYS = 14

    val GAP_EXCLUDED_KEYS: Set<String> = setOf(
        "water_g",
        "sodium_mg",
        "energy_kcal",
        "protein_g",
        "carbs_g",
        "fat_g"
    )

    val VALID_GAP_REFERENCE_TYPES: Set<String> = setOf("RDA", "AI")

    val ELIGIBLE_USDA_CATEGORIES: Set<String> = PdfFoodSuggestionsRanker.ELIGIBLE_USDA_CATEGORIES

    val EXCLUDED_WORKOUT_REGIONS: Set<MuscleRegion> = setOf(
        MuscleRegion.OBLIQUES,
        MuscleRegion.FOREARM,
        MuscleRegion.ADDUCTORS,
        MuscleRegion.TIBIALIS,
        MuscleRegion.NECK,
        MuscleRegion.HIP_FLEXORS
    )

    val MAJOR_MUSCLE_REGIONS: List<MuscleRegion> =
        MuscleRegion.entries.filter { it !in EXCLUDED_WORKOUT_REGIONS }

    private data class GapCandidate(
        val stats: ObservationNutrientStats,
        val averageAmount: Double,
        val targetAmount: Double,
        val ratio: Double
    )

    private data class UlAlertCandidate(
        val stats: ObservationNutrientStats,
        val isSupplementOnly: Boolean,
        val isCdrr: Boolean,
        val daysOverLimit: Int,
        val averageAmount: Double,
        val limitAmount: Double,
        val severityRatio: Double
    )

    suspend fun build(
        input: PdfObservationsInput,
        textResolver: PdfObservationTextResolver,
        foodSuggestionSource: FoodSuggestionSource = EmptyFoodSuggestionSource,
        weightTrendComputer: WeightTrendComputer = WeightTrendCalculator
    ): PdfObservationsSection? {
        if (input.isCompletelyEmpty) return null

        return PdfObservationsSection(
            title = textResolver.sectionTitle(),
            blocks = listOf(
                buildNutritionBlock(input, textResolver, foodSuggestionSource),
                buildWorkoutsBlock(input.workouts, textResolver),
                buildEnergyWeightBlock(input, textResolver, weightTrendComputer)
            ),
            disclaimer = textResolver.disclaimer()
        )
    }

    private suspend fun buildNutritionBlock(
        input: PdfObservationsInput,
        textResolver: PdfObservationTextResolver,
        suggestionSource: FoodSuggestionSource
    ): PdfObservationBlock {
        val loggedDays = input.loggedNutritionDays
        if (loggedDays < MIN_LOGGED_NUTRITION_DAYS) {
            return PdfObservationBlock(
                heading = textResolver.nutritionHeading(),
                lines = listOf(
                    PdfObservationLine(
                        text = textResolver.nutritionNotEnough(MIN_LOGGED_NUTRITION_DAYS),
                        tone = ObservationTone.MUTED
                    )
                )
            )
        }

        val noRefKeys = input.referenceData?.noReferenceValue.orEmpty()
        val ulAlerts = collectUlAlerts(input.nutrientStats, loggedDays)
        val ulAlertKeys = ulAlerts.mapTo(HashSet()) { it.stats.key }
        val topUlAlerts = ulAlerts
            .sortedWith(
                compareByDescending<UlAlertCandidate> { it.daysOverLimit }
                    .thenByDescending { it.severityRatio }
                    .thenBy { it.stats.displayOrder }
            )
            .take(MAX_UL_ALERTS)

        var evaluatedCount = 0
        var incompleteCount = 0
        val gapCandidates = ArrayList<GapCandidate>()

        for (stat in input.nutrientStats) {
            if (!stat.hasData) continue
            if (stat.key in GAP_EXCLUDED_KEYS || stat.key in noRefKeys) continue
            if (stat.referenceType !in VALID_GAP_REFERENCE_TYPES) continue
            val target = stat.resolvedTarget.target
            if (target == null || target <= 0.0) continue

            if (stat.completeDays.toDouble() / loggedDays.toDouble() < MIN_COMPLETE_DAYS_RATIO) {
                incompleteCount++
                continue
            }

            evaluatedCount++
            if (stat.key in ulAlertKeys) continue

            val avgTotal = stat.totalIntakeAmount / loggedDays.toDouble()
            val ratio = avgTotal / target
            if (ratio < GAP_THRESHOLD_RATIO) {
                gapCandidates.add(GapCandidate(stat, avgTotal, target, ratio))
            }
        }

        val topGaps = gapCandidates
            .sortedWith(compareBy<GapCandidate> { it.ratio }.thenBy { it.stats.displayOrder })
            .take(MAX_GAP_NUTRIENTS)

        val suggestionsByGapKey = PdfFoodSuggestionsRanker.resolveForGaps(
            gaps = topGaps.map { PdfFoodSuggestionsRanker.GapQueryTarget(it.stats.key, it.targetAmount) },
            nonSupplementUlByNutrientKey = input.nonSupplementUlByNutrientKey,
            textResolver = textResolver,
            suggestionSource = suggestionSource
        )

        val lines = formatNutritionLines(
            topGaps = topGaps,
            suggestionsByGapKey = suggestionsByGapKey,
            evaluatedCount = evaluatedCount,
            incompleteCount = incompleteCount,
            loggedDays = loggedDays,
            topUlAlerts = topUlAlerts,
            textResolver = textResolver
        )
        return PdfObservationBlock(heading = textResolver.nutritionHeading(), lines = lines)
    }

    private fun collectUlAlerts(
        stats: List<ObservationNutrientStats>,
        loggedDays: Int
    ): List<UlAlertCandidate> {
        val alerts = ArrayList<UlAlertCandidate>()
        for (stat in stats) {
            val resolved = stat.resolvedTarget
            val maxVal = resolved.max ?: continue
            if (maxVal <= 0.0) continue

            val isSuppOnly = resolved.isDefaultMax && resolved.ulScope == "supplement_only"
            if (isSuppOnly) {
                if (stat.key in SUPPLEMENT_UL_EXEMPT_KEYS) continue
                val avgSupp = if (stat.supplementReportedDays > 0) {
                    stat.supplementTotalAmount / stat.supplementReportedDays.toDouble()
                } else 0.0
                val suppEval = evaluateSupplementUl(
                    nutrientKey = stat.key,
                    supplementSubtotal = avgSupp,
                    ulAmount = maxVal,
                    ulScope = resolved.ulScope,
                    isDefaultMax = resolved.isDefaultMax
                )
                if (stat.supplementDaysOverMax >= 1 || suppEval.isAboveUl) {
                    alerts.add(
                        UlAlertCandidate(
                            stats = stat,
                            isSupplementOnly = true,
                            isCdrr = false,
                            daysOverLimit = max(stat.supplementDaysOverMax, 1),
                            averageAmount = avgSupp,
                            limitAmount = maxVal,
                            severityRatio = avgSupp / maxVal
                        )
                    )
                }
            } else {
                val avgTotal = stat.totalIntakeAmount / loggedDays.toDouble()
                val dayReportEval = evaluateNutrient(
                    total = avgTotal,
                    target = resolved.target,
                    max = maxVal,
                    maxIsSupplementOnly = false,
                    partialCoverage = false
                )
                if (stat.daysOverMax >= 1 || dayReportEval.status == NutrientStatus.OVER_MAX) {
                    alerts.add(
                        UlAlertCandidate(
                            stats = stat,
                            isSupplementOnly = false,
                            isCdrr = resolved.isCdrr,
                            daysOverLimit = max(stat.daysOverMax, 1),
                            averageAmount = avgTotal,
                            limitAmount = maxVal,
                            severityRatio = avgTotal / maxVal
                        )
                    )
                }
            }
        }
        return alerts
    }

    private fun formatNutritionLines(
        topGaps: List<GapCandidate>,
        suggestionsByGapKey: Map<String, List<PdfFoodSuggestionsRanker.RankedFoodPick>>,
        evaluatedCount: Int,
        incompleteCount: Int,
        loggedDays: Int,
        topUlAlerts: List<UlAlertCandidate>,
        textResolver: PdfObservationTextResolver
    ): List<PdfObservationLine> {
        val lines = ArrayList<PdfObservationLine>()
        when {
            topGaps.isNotEmpty() -> {
                for (gap in topGaps) {
                    val localizedNutrientName = textResolver.nutrientName(gap.stats.key, gap.stats.name)
                    val avgText = "${PdfReportFormatter.formatDayReportNumber(gap.averageAmount)} ${gap.stats.unit}"
                    val targetText = "${PdfReportFormatter.formatDayReportNumber(gap.targetAmount)} ${gap.stats.unit}"
                    val pctInt = (gap.ratio * 100.0).roundToInt().coerceAtLeast(0)
                    lines.add(
                        PdfObservationLine(
                            text = textResolver.gapItem(
                                nutrientName = localizedNutrientName,
                                avgText = avgText,
                                percentOfTarget = pctInt,
                                targetText = targetText,
                                completeDaysText = textResolver.dayCount(gap.stats.completeDays)
                            )
                        )
                    )
                    val picks = suggestionsByGapKey[gap.stats.key].orEmpty()
                    if (picks.isNotEmpty()) {
                        val formatted = picks.joinToString(", ") {
                            textResolver.suggestionEntry(it.name, it.portionLabel)
                        }
                        lines.add(
                            PdfObservationLine(
                                text = textResolver.suggestionsLine(localizedNutrientName, formatted),
                                tone = ObservationTone.MUTED,
                                indented = true
                            )
                        )
                    }
                }
            }
            evaluatedCount == 0 -> lines.add(
                PdfObservationLine(
                    text = textResolver.nutritionAllIncomplete(COMPLETE_DAYS_THRESHOLD_PERCENT),
                    tone = ObservationTone.MUTED
                )
            )
            else -> lines.add(
                PdfObservationLine(
                    text = textResolver.nutritionNoGaps(GAP_THRESHOLD_PERCENT, textResolver.dayCount(loggedDays))
                )
            )
        }
        if (incompleteCount > 0) {
            lines.add(
                PdfObservationLine(
                    text = textResolver.incompleteNutrientsLine(incompleteCount, COMPLETE_DAYS_THRESHOLD_PERCENT),
                    tone = ObservationTone.MUTED
                )
            )
        }
        for (alert in topUlAlerts) {
            val localizedNutrientName = textResolver.nutrientName(alert.stats.key, alert.stats.name)
            val daysText = textResolver.dayCount(alert.daysOverLimit)
            val avgText = "${PdfReportFormatter.formatDayReportNumber(alert.averageAmount)} ${alert.stats.unit}"
            val limitText = "${PdfReportFormatter.formatDayReportNumber(alert.limitAmount)} ${alert.stats.unit}"
            val alertText = when {
                alert.isSupplementOnly -> textResolver.ulSupplementAlert(localizedNutrientName, daysText, avgText, limitText)
                alert.isCdrr -> textResolver.cdrrAlert(localizedNutrientName, daysText, avgText, limitText)
                else -> textResolver.ulOverallAlert(localizedNutrientName, daysText, avgText, limitText)
            }
            lines.add(PdfObservationLine(text = alertText, tone = ObservationTone.ALERT))
        }
        return lines
    }

    fun computeEffectiveWorkoutWindowDays(input: ObservationWorkoutsInput): Int? {
        val firstDay = input.firstLoggedWorkoutEpochDay ?: return null
        val start = maxOf(input.rangeStartEpochDay, firstDay)
        val end = minOf(input.rangeEndEpochDay, input.todayEpochDay)
        if (end < start) return null
        return (end - start + 1L).toInt()
    }

    private fun buildWorkoutsBlock(
        workouts: ObservationWorkoutsInput,
        textResolver: PdfObservationTextResolver
    ): PdfObservationBlock {
        val windowDays = computeEffectiveWorkoutWindowDays(workouts)
        if (windowDays == null || windowDays < MIN_WORKOUT_WINDOW_DAYS || workouts.sessionCount < MIN_WORKOUT_SESSIONS) {
            return PdfObservationBlock(
                heading = textResolver.workoutsHeading(),
                lines = listOf(
                    PdfObservationLine(
                        text = textResolver.workoutsNotEnough(MIN_WORKOUT_WINDOW_DAYS, MIN_WORKOUT_SESSIONS),
                        tone = ObservationTone.MUTED
                    )
                )
            )
        }

        val weeks = windowDays.toDouble() / 7.0
        val thresholdSets = VolumeBandThresholds.BAND_2_MIN_SETS
        val thresholdText = formatSetsValue(thresholdSets)
        val dayCountText = textResolver.dayCount(windowDays)
        val sessionCountText = textResolver.sessionCount(workouts.sessionCount)

        val underRegions = ArrayList<Pair<MuscleRegion, Double>>()
        var anyAtOrAboveThreshold = false
        for (region in MAJOR_MUSCLE_REGIONS) {
            val weeklyAvg = (workouts.weightedSetsByRegion[region] ?: 0.0) / weeks
            if (weeklyAvg < thresholdSets) {
                underRegions.add(region to weeklyAvg)
            } else {
                anyAtOrAboveThreshold = true
            }
        }

        val text = when {
            !anyAtOrAboveThreshold -> textResolver.workoutsAllUnder(dayCountText, sessionCountText, thresholdText)
            underRegions.isEmpty() -> textResolver.workoutsBalanced(dayCountText, sessionCountText, thresholdText)
            else -> {
                val listed = underRegions
                    .sortedWith(compareBy<Pair<MuscleRegion, Double>> { it.second }.thenBy { it.first.ordinal })
                    .take(MAX_WORKOUT_REGIONS_LISTED)
                    .joinToString(", ") { (region, weeklyAvg) ->
                        textResolver.workoutRegionStat(textResolver.regionLabel(region), formatSetsValue(weeklyAvg))
                    }
                textResolver.workoutsUnderThreshold(dayCountText, sessionCountText, thresholdText, listed)
            }
        }
        return PdfObservationBlock(
            heading = textResolver.workoutsHeading(),
            lines = listOf(PdfObservationLine(text = text))
        )
    }

    private fun buildEnergyWeightBlock(
        input: PdfObservationsInput,
        textResolver: PdfObservationTextResolver,
        weightTrendComputer: WeightTrendComputer
    ): PdfObservationBlock {
        val lines = ArrayList<PdfObservationLine>()
        if (input.loggedNutritionDays >= MIN_LOGGED_NUTRITION_DAYS) {
            val avgKcalStr = formatWholeNumber(input.avgDailyCalories)
            val daysText = textResolver.dayCount(input.loggedNutritionDays)
            val baseTarget = input.baseCalorieTargetKcal
            if (input.hasConfiguredCalorieTarget && baseTarget != null && baseTarget > 0.0) {
                lines.add(
                    PdfObservationLine(
                        text = textResolver.energyIntakeVsTarget(
                            avgKcalText = avgKcalStr,
                            dayCountText = daysText,
                            targetKcalText = formatWholeNumber(baseTarget),
                            diffKcalText = formatSignedWholeNumber(input.avgDailyCalories - baseTarget)
                        )
                    )
                )
            } else {
                lines.add(PdfObservationLine(text = textResolver.energyIntakeNoTarget(avgKcalStr, daysText)))
            }
        }

        if (input.trackerEnergyEnabledAndPermitted && input.completedLoggedDaysCount >= MIN_TRACKER_DAYS) {
            val summary = input.trackerEnergySummary
            if (summary != null && summary.validCompletedDays >= MIN_TRACKER_DAYS) {
                lines.add(
                    PdfObservationLine(
                        text = textResolver.trackerEnergy(
                            avgKcalText = formatWholeNumber(summary.averageActiveKcal),
                            validDays = summary.validCompletedDays,
                            totalCompletedLoggedDays = summary.totalCompletedLoggedDays
                        )
                    )
                )
            } else {
                lines.add(
                    PdfObservationLine(
                        text = textResolver.trackerEnergyUnavailable(input.completedLoggedDaysCount),
                        tone = ObservationTone.MUTED
                    )
                )
            }
        }

        buildWeightTrendLine(input, textResolver, weightTrendComputer)?.let { lines.add(it) }

        if (lines.isEmpty()) {
            lines.add(PdfObservationLine(text = textResolver.energyWeightNotEnough(), tone = ObservationTone.MUTED))
        }
        return PdfObservationBlock(heading = textResolver.energyWeightHeading(), lines = lines)
    }

    private fun buildWeightTrendLine(
        input: PdfObservationsInput,
        textResolver: PdfObservationTextResolver,
        weightTrendComputer: WeightTrendComputer
    ): PdfObservationLine? {
        val smoothedAll: List<SmoothedWeightPoint> =
            weightTrendComputer.calculate7DayMovingAverage(input.allWeightPointsUpToRangeEnd)
        val inRange = smoothedAll.filter { it.epochDay in input.rangeStartEpochDay..input.rangeEndEpochDay }
        if (inRange.size < MIN_WEIGHT_ENTRIES) return null

        val first = inRange.first()
        val last = inRange.last()
        val spanDays = (last.epochDay - first.epochDay).toInt()
        if (spanDays < MIN_WEIGHT_SPAN_DAYS) return null

        val smoothedDeltaKg = last.smoothedWeightKg - first.smoothedWeightKg
        val displayDelta = kgToDisplay(smoothedDeltaKg, input.weightUnit)
        val unitText = textResolver.weightUnitLabel(input.weightUnit)
        val entriesText = textResolver.entryCount(inRange.size)
        val spanText = textResolver.dayCount(spanDays)
        val deltaText = formatSignedOneDecimal(displayDelta)

        val text = if (spanDays >= WEIGHT_WEEKLY_RATE_MIN_SPAN_DAYS) {
            val weeklyRateKg = smoothedDeltaKg / (spanDays.toDouble() / 7.0)
            val displayRate = kgToDisplay(weeklyRateKg, input.weightUnit)
            textResolver.weightTrendWithRate(deltaText, unitText, entriesText, spanText, formatSignedOneDecimal(displayRate))
        } else {
            textResolver.weightTrendNoRate(deltaText, unitText, entriesText, spanText)
        }
        return PdfObservationLine(text = text)
    }

    suspend fun collectCompletedDaysTrackerEnergy(
        loggedEpochDaysInRange: List<Long>,
        todayEpochDay: Long,
        timeLimitMs: Long = TRACKER_QUERY_TIME_LIMIT_MS,
        nowMillis: () -> Long = { System.currentTimeMillis() },
        readDay: suspend (Long) -> TrackerEnergyResult
    ): ObservationTrackerEnergySummary {
        val completedDaysDesc = loggedEpochDaysInRange
            .asSequence()
            .filter { it < todayEpochDay }
            .distinct()
            .sortedDescending()
            .toList()
        if (completedDaysDesc.isEmpty()) {
            return ObservationTrackerEnergySummary(0, 0, 0.0)
        }

        val startedAtMs = nowMillis()
        var validDays = 0
        var sumKcal = 0.0
        var consecutiveErrors = 0

        for (epochDay in completedDaysDesc) {
            if (nowMillis() - startedAtMs >= timeLimitMs) break
            when (val result = readDay(epochDay)) {
                is TrackerEnergyResult.Value -> {
                    consecutiveErrors = 0
                    if (result.kcal.isFinite() && result.kcal >= 0.0) {
                        validDays++
                        sumKcal += result.kcal
                    }
                }
                is TrackerEnergyResult.Error -> {
                    consecutiveErrors++
                    if (consecutiveErrors >= MAX_CONSECUTIVE_TRACKER_ERRORS) break
                }
                is TrackerEnergyResult.NoData,
                is TrackerEnergyResult.Unavailable,
                is TrackerEnergyResult.NoPermission,
                is TrackerEnergyResult.Disabled -> consecutiveErrors = 0
            }
        }

        val avgKcal = if (validDays > 0) sumKcal / validDays.toDouble() else 0.0
        return ObservationTrackerEnergySummary(validDays, completedDaysDesc.size, avgKcal)
    }

    private fun formatWholeNumber(value: Double): String =
        String.format(Locale.US, "%,.0f", if (value.isFinite()) value else 0.0)

    private fun formatSignedWholeNumber(value: Double): String {
        val rounded = (if (value.isFinite()) value else 0.0).roundToInt()
        return when {
            rounded > 0 -> "+${String.format(Locale.US, "%,d", rounded)}"
            rounded < 0 -> "-${String.format(Locale.US, "%,d", abs(rounded))}"
            else -> "0"
        }
    }

    private fun formatSignedOneDecimal(value: Double): String {
        val roundedTenth = ((if (value.isFinite()) value else 0.0) * 10.0).roundToInt() / 10.0
        return when {
            roundedTenth > 0.0 -> "+${String.format(Locale.US, "%.1f", roundedTenth)}"
            roundedTenth < 0.0 -> "-${String.format(Locale.US, "%.1f", abs(roundedTenth))}"
            else -> "0.0"
        }
    }

    private fun formatSetsValue(value: Double): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded.toDouble()) < 0.001) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }
}
