package com.example.export.domain

import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.energy.data.TrackerEnergyResult
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.NutrientEntity
import com.example.progress.domain.WeeklyMuscleVolumeSummary
import com.example.progress.domain.WeeklyVolumeWindow
import com.example.settings.domain.EffectiveProfile
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightUnit
import com.example.targets.domain.MacroCalculationResult
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.ResolvedNutrientTarget
import com.example.targets.domain.TargetStorageData
import com.example.weight.domain.WeightPoint
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

class PdfObservationsEngineTest {

    private val today = LocalDate.of(2026, 4, 20)
    private val todayEpoch = today.toEpochDay()
    private val rangeStartEpoch = today.minusDays(29).toEpochDay()
    private val rangeEndEpoch = todayEpoch

    private val testResolver = object : PdfObservationTextResolver {
        override fun sectionTitle() = "Observations"
        override fun nutritionHeading() = "Nutrition"
        override fun workoutsHeading() = "Workout balance"
        override fun energyWeightHeading() = "Energy and weight"
        override fun disclaimer() =
            "Informational summary of your logged data only; not medical or dietary advice."

        override fun nutritionNotEnough(minDays: Int) =
            "Not enough logged days in this range to evaluate nutrient trends (minimum $minDays logged days)."

        override fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String) =
            "No evaluated nutrients averaged under $thresholdPercent% of target across $dayCountText."

        override fun nutritionAllIncomplete(completePercent: Int) =
            "No nutrients had complete food data on at least $completePercent% of logged days."

        override fun incompleteNutrientsLine(count: Int, completePercent: Int): String =
            if (count == 1) {
                "$count nutrient was not evaluated because food data was complete on under $completePercent% of logged days."
            } else {
                "$count nutrients were not evaluated because food data was complete on under $completePercent% of logged days."
            }

        override fun gapItem(
            nutrientName: String,
            avgText: String,
            percentOfTarget: Int,
            targetText: String,
            completeDaysText: String
        ) = "$nutrientName averaged $avgText ($percentOfTarget% of the $targetText target; complete on $completeDaysText)."

        override fun suggestionsLine(nutrientName: String, formattedSuggestions: String) =
            "Nutrient-dense logged or catalog foods for $nutrientName: $formattedSuggestions."

        override fun suggestionEntry(foodName: String, portionText: String) =
            "$foodName ($portionText)"

        override fun fallback100gLabel() = "100 g"

        override fun ulOverallAlert(
            nutrientName: String,
            daysOverText: String,
            avgText: String,
            limitText: String
        ) = "$nutrientName exceeded its upper limit on $daysOverText (daily average $avgText vs $limitText limit)."

        override fun ulSupplementAlert(
            nutrientName: String,
            daysOverText: String,
            avgText: String,
            limitText: String
        ) = "Supplement $nutrientName exceeded its supplement-only upper limit on $daysOverText (supplement average $avgText vs $limitText limit)."

        override fun cdrrAlert(
            nutrientName: String,
            daysOverText: String,
            avgText: String,
            levelText: String
        ) = "$nutrientName exceeded the CDRR guideline on $daysOverText (daily average $avgText vs $levelText level)."

        override fun dayCount(days: Int) = if (days == 1) "$days day" else "$days days"
        override fun entryCount(entries: Int) = if (entries == 1) "$entries entry" else "$entries entries"
        override fun sessionCount(sessions: Int) = if (sessions == 1) "$sessions session" else "$sessions sessions"

        override fun workoutsNotEnough(minDays: Int, minSessions: Int) =
            "Not enough workout data in this range to assess weekly muscle balance (requires at least $minDays days from first session and $minSessions sessions)."

        override fun workoutsUnderThreshold(
            dayCountText: String,
            sessionCountText: String,
            thresholdSetsText: String,
            regionsList: String
        ) = "Across $dayCountText ($sessionCountText), these major muscle regions averaged under $thresholdSetsText weighted sets per week: $regionsList."

        override fun workoutsBalanced(
            dayCountText: String,
            sessionCountText: String,
            thresholdSetsText: String
        ) = "Across $dayCountText ($sessionCountText), all major muscle regions averaged at least $thresholdSetsText weighted sets per week."

        override fun workoutsAllUnder(
            dayCountText: String,
            sessionCountText: String,
            thresholdSetsText: String
        ) = "Across $dayCountText ($sessionCountText), every major muscle region averaged under $thresholdSetsText weighted sets per week."

        override fun workoutRegionStat(regionLabel: String, weeklySetsText: String) =
            "$regionLabel (${weeklySetsText}/wk)"

        override fun regionLabel(region: MuscleRegion): String = region.pdfLabel()

        override fun weightUnitLabel(unit: WeightUnit): String =
            if (unit == WeightUnit.LB) "lb" else "kg"

        override fun energyWeightNotEnough() =
            "Not enough calorie target, tracker, or weight data in this range to summarize energy and weight trends."

        override fun energyIntakeVsTarget(
            avgKcalText: String,
            dayCountText: String,
            targetKcalText: String,
            diffKcalText: String
        ) = "Daily intake averaged $avgKcalText kcal across $dayCountText compared with a $targetKcalText kcal base target ($diffKcalText kcal)."

        override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String) =
            "Daily intake averaged $avgKcalText kcal across $dayCountText with no configured calorie target."

        override fun trackerEnergy(avgKcalText: String, validDays: Int, totalCompletedLoggedDays: Int) =
            "Tracker active energy averaged $avgKcalText kcal per day across $validDays of $totalCompletedLoggedDays completed logged days."

        override fun trackerEnergyUnavailable(completedLoggedDays: Int) =
            "Tracker active energy was unavailable across $completedLoggedDays completed logged days."

        override fun weightTrendNoRate(
            deltaText: String,
            unitText: String,
            entriesCountText: String,
            spanDaysText: String
        ) = "Smoothed 7-day weight changed $deltaText $unitText across $entriesCountText spanning $spanDaysText."

        override fun weightTrendWithRate(
            deltaText: String,
            unitText: String,
            entriesCountText: String,
            spanDaysText: String,
            weeklyRateText: String
        ) = "Smoothed 7-day weight changed $deltaText $unitText across $entriesCountText spanning $spanDaysText ($weeklyRateText $unitText per week)."
    }

    private fun resolvedTarget(
        @Suppress("UNUSED_PARAMETER") key: String,
        target: Double?,
        max: Double? = null,
        @Suppress("UNUSED_PARAMETER") targetType: String? = "RDA",
        ulScope: String? = null,
        isCdrr: Boolean = false
    ) = ResolvedNutrientTarget(
        target = target,
        max = max,
        ulName = if (max != null) (if (isCdrr) "CDRR" else "UL") else null,
        ulScope = ulScope,
        isDefaultMax = max != null,
        isCdrr = isCdrr
    )

    private fun nutrientStat(
        key: String,
        name: String = key,
        unit: String = "mg",
        displayOrder: Int = 1,
        hasData: Boolean = true,
        totalIntakeAmount: Double,
        completeDays: Int = 10,
        daysOverMax: Int = 0,
        supplementTotalAmount: Double = 0.0,
        supplementReportedDays: Int = 0,
        supplementDaysOverMax: Int = 0,
        referenceType: String? = "RDA",
        target: ResolvedNutrientTarget
    ) = ObservationNutrientStats(
        key = key,
        name = name,
        unit = unit,
        displayOrder = displayOrder,
        hasData = hasData,
        referenceType = referenceType,
        totalIntakeAmount = totalIntakeAmount,
        completeDays = completeDays,
        daysOverMax = daysOverMax,
        supplementTotalAmount = supplementTotalAmount,
        supplementReportedDays = supplementReportedDays,
        supplementDaysOverMax = supplementDaysOverMax,
        resolvedTarget = target
    )

    private fun baseInput(
        isCompletelyEmpty: Boolean = false,
        loggedNutritionDays: Int = 10,
        avgDailyCalories: Double = 2000.0,
        hasConfiguredCalorieTarget: Boolean = true,
        baseCalorieTargetKcal: Double? = 2000.0,
        nutrientStats: List<ObservationNutrientStats> = emptyList(),
        referenceData: ReferenceValuesData? = ReferenceValuesData(),
        nonSupplementUlByNutrientKey: Map<String, Double> = emptyMap(),
        workouts: ObservationWorkoutsInput = ObservationWorkoutsInput(
            rangeStartEpochDay = rangeStartEpoch,
            rangeEndEpochDay = rangeEndEpoch,
            todayEpochDay = todayEpoch,
            firstLoggedWorkoutEpochDay = null,
            sessionCount = 0,
            weightedSetsByRegion = emptyMap()
        ),
        trackerEnergySummary: ObservationTrackerEnergySummary? = null,
        trackerEnergyEnabledAndPermitted: Boolean = false,
        completedLoggedDaysCount: Int = 0,
        allWeightPointsUpToRangeEnd: List<WeightPoint> = emptyList(),
        weightUnit: WeightUnit = WeightUnit.KG
    ) = PdfObservationsInput(
        isCompletelyEmpty = isCompletelyEmpty,
        rangeStartEpochDay = rangeStartEpoch,
        rangeEndEpochDay = rangeEndEpoch,
        loggedNutritionDays = loggedNutritionDays,
        avgDailyCalories = avgDailyCalories,
        hasConfiguredCalorieTarget = hasConfiguredCalorieTarget,
        baseCalorieTargetKcal = baseCalorieTargetKcal,
        nutrientStats = nutrientStats,
        referenceData = referenceData,
        nonSupplementUlByNutrientKey = nonSupplementUlByNutrientKey,
        workouts = workouts,
        trackerEnergySummary = trackerEnergySummary,
        trackerEnergyEnabledAndPermitted = trackerEnergyEnabledAndPermitted,
        completedLoggedDaysCount = completedLoggedDaysCount,
        allWeightPointsUpToRangeEnd = allWeightPointsUpToRangeEnd,
        weightUnit = weightUnit
    )

    @Test
    fun noDataEmptyExportProducesNullObservations() = runBlocking {
        val result = PdfObservationsEngine.build(
            input = baseInput(isCompletelyEmpty = true, loggedNutritionDays = 0),
            textResolver = testResolver
        )
        assertNull(result)
    }

    @Test
    fun nutritionBelowMinDaysEmitsNotEnoughData() = runBlocking {
        val result = PdfObservationsEngine.build(
            input = baseInput(
                loggedNutritionDays = 4,
                workouts = ObservationWorkoutsInput(
                    rangeStartEpochDay = rangeStartEpoch,
                    rangeEndEpochDay = rangeEndEpoch,
                    todayEpochDay = todayEpoch,
                    firstLoggedWorkoutEpochDay = rangeStartEpoch,
                    sessionCount = 3,
                    weightedSetsByRegion = mapOf(MuscleRegion.CHEST to 20.0)
                )
            ),
            textResolver = testResolver
        )
        assertNotNull(result)
        val nutritionBlock = result!!.blocks[0]
        assertTrue(nutritionBlock.lines.single().text.contains("minimum 5 logged days"))
        assertEquals(
            "Informational summary of your logged data only; not medical or dietary advice.",
            result.disclaimer
        )
    }

    @Test
    fun nutrientGapFlagsBelow70PctExcludesNoRef() = runBlocking {
        val input = baseInput(
            loggedNutritionDays = 10,
            referenceData = ReferenceValuesData(noReferenceValue = setOf("saturated_fat_g")),
            nutrientStats = listOf(
                nutrientStat(
                    key = "saturated_fat_g",
                    name = "Saturated Fat",
                    unit = "g",
                    displayOrder = 1,
                    totalIntakeAmount = 10.0,
                    completeDays = 10,
                    target = resolvedTarget("saturated_fat_g", target = 20.0, targetType = "RDA")
                ),
                nutrientStat(
                    key = "vitamin_c_mg",
                    name = "Vitamin C",
                    unit = "mg",
                    displayOrder = 2,
                    totalIntakeAmount = 450.0, // avg 45 / 90 = 50% (<70%)
                    completeDays = 10,
                    target = resolvedTarget("vitamin_c_mg", target = 90.0, targetType = "RDA")
                ),
                nutrientStat(
                    key = "zinc_mg",
                    name = "Zinc",
                    unit = "mg",
                    displayOrder = 3,
                    totalIntakeAmount = 80.0, // avg 8 / 11 = 72.7% (>=70%)
                    completeDays = 10,
                    target = resolvedTarget("zinc_mg", target = 11.0, targetType = "RDA")
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val text = result.blocks[0].lines.joinToString("\n") { it.text }
        assertTrue(text.contains("Vitamin C averaged 45.0 mg (50%"))
        assertFalse(text.contains("Saturated Fat"))
        assertFalse(text.contains("Zinc"))
    }

    @Test
    fun nutrientGapCoverageGuardSkipsUnder80PctDays() = runBlocking {
        val input = baseInput(
            loggedNutritionDays = 10,
            nutrientStats = listOf(
                nutrientStat(
                    key = "vitamin_k_ug",
                    name = "Vitamin K",
                    unit = "ug",
                    displayOrder = 1,
                    totalIntakeAmount = 200.0, // 20 / 120 = 17%, but only 7/10 = 70% (<80%) complete
                    completeDays = 7,
                    referenceType = "AI",
                    target = resolvedTarget("vitamin_k_ug", target = 120.0, targetType = "AI")
                ),
                nutrientStat(
                    key = "calcium_mg",
                    name = "Calcium",
                    unit = "mg",
                    displayOrder = 2,
                    totalIntakeAmount = 10000.0, // 1000 / 1000 = 100%, complete 8/10 = 80%
                    completeDays = 8,
                    target = resolvedTarget("calcium_mg", target = 1000.0, targetType = "RDA")
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val text = result.blocks[0].lines.joinToString("\n") { it.text }
        assertFalse(text.contains("Vitamin K averaged"))
        assertTrue(text.contains("No evaluated nutrients averaged under 70%"))
        assertTrue(text.contains("1 nutrient was not evaluated because food data was complete on under 80% of logged days."))
    }

    @Test
    fun nutrientGapExcludesWaterSodiumAndHasDataFalse() = runBlocking {
        val input = baseInput(
            loggedNutritionDays = 10,
            nutrientStats = listOf(
                nutrientStat(
                    key = "water_g",
                    name = "Water",
                    unit = "g",
                    displayOrder = 1,
                    totalIntakeAmount = 1000.0,
                    completeDays = 10,
                    referenceType = "AI",
                    target = resolvedTarget("water_g", target = 3700.0, targetType = "AI")
                ),
                nutrientStat(
                    key = "sodium_mg",
                    name = "Sodium",
                    unit = "mg",
                    displayOrder = 2,
                    totalIntakeAmount = 4000.0,
                    completeDays = 10,
                    referenceType = "AI",
                    target = resolvedTarget("sodium_mg", target = 1500.0, max = 2300.0, targetType = "AI", isCdrr = true)
                ),
                nutrientStat(
                    key = "iodine_ug",
                    name = "Iodine",
                    unit = "ug",
                    displayOrder = 3,
                    hasData = false,
                    totalIntakeAmount = 0.0,
                    completeDays = 10,
                    target = resolvedTarget("iodine_ug", target = 150.0, targetType = "RDA")
                ),
                nutrientStat(
                    key = "chromium_ug",
                    name = "Chromium",
                    unit = "ug",
                    displayOrder = 4,
                    hasData = false,
                    totalIntakeAmount = 0.0,
                    completeDays = 10,
                    referenceType = "AI",
                    target = resolvedTarget("chromium_ug", target = 35.0, targetType = "AI")
                ),
                nutrientStat(
                    key = "protein_g",
                    name = "Protein",
                    unit = "g",
                    displayOrder = 5,
                    totalIntakeAmount = 200.0,
                    completeDays = 10,
                    target = resolvedTarget("protein_g", target = 150.0, targetType = "RDA")
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val lines = result.blocks[0].lines.joinToString("\n") { it.text }
        assertTrue(lines.contains("No nutrients had complete food data on at least 80% of logged days.") ||
            lines.contains("No evaluated nutrients"))
        assertFalse(lines.contains("Water"))
        assertFalse(lines.contains("Sodium"))
        assertFalse(lines.contains("Iodine"))
        assertFalse(lines.contains("Chromium"))
        assertFalse(lines.contains("Protein"))
    }

    @Test
    fun nutrientGapExcludesNonRdaAiTypeLikeRetinol() = runBlocking {
        val input = baseInput(
            loggedNutritionDays = 10,
            nutrientStats = listOf(
                nutrientStat(
                    key = "retinol_ug",
                    name = "Retinol",
                    unit = "ug",
                    displayOrder = 1,
                    totalIntakeAmount = 50.0,
                    completeDays = 10,
                    referenceType = "none",
                    target = resolvedTarget("retinol_ug", target = 500.0, targetType = "none")
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val text = result.blocks[0].lines.joinToString("\n") { it.text }
        assertFalse(text.contains("Retinol averaged"))
    }

    @Test
    fun nutrientGapPrefersWorstAndTiesByDisplayOrder() = runBlocking {
        val stats = listOf(
            nutrientStat("k4", "Gap Four 40pct", "mg", 1, true, 400.0, 10, target = resolvedTarget("k4", 100.0)),
            nutrientStat("k3", "Gap Three 30pct", "mg", 5, true, 300.0, 10, target = resolvedTarget("k3", 100.0)),
            nutrientStat("k2", "Gap Two 20pct", "mg", 10, true, 200.0, 10, target = resolvedTarget("k2", 100.0)),
            nutrientStat("k1", "Gap One 20pct Earlier", "mg", 3, true, 200.0, 10, target = resolvedTarget("k1", 100.0))
        )
        val result = PdfObservationsEngine.build(baseInput(nutrientStats = stats), testResolver)!!
        val gapLines = result.blocks[0].lines.filter { it.text.contains("averaged") }
        assertEquals(3, gapLines.size)
        assertTrue(gapLines[0].text.startsWith("Gap One 20pct Earlier"))
        assertTrue(gapLines[1].text.startsWith("Gap Two 20pct"))
        assertTrue(gapLines[2].text.startsWith("Gap Three 30pct"))
    }

    @Test
    fun nutrientAboveUlEmitsAlertAndSkipsFood() = runBlocking {
        var queriedSource = false
        val trackingSource = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>): List<FoodSuggestionCandidate> {
                queriedSource = true
                return emptyList()
            }

            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ): List<FoodSuggestionCandidate> {
                queriedSource = true
                return emptyList()
            }
        }
        val stats = listOf(
            nutrientStat(
                key = "sodium_mg",
                name = "Sodium",
                unit = "mg",
                displayOrder = 1,
                totalIntakeAmount = 32000.0,
                completeDays = 10,
                daysOverMax = 6,
                target = resolvedTarget("sodium_mg", 1500.0, max = 2300.0, targetType = "AI", isCdrr = true)
            ),
            nutrientStat(
                key = "iron_mg",
                name = "Iron",
                unit = "mg",
                displayOrder = 2,
                totalIntakeAmount = 550.0,
                completeDays = 10,
                daysOverMax = 4,
                target = resolvedTarget("iron_mg", 8.0, max = 45.0, targetType = "RDA")
            )
        )
        val result = PdfObservationsEngine.build(
            baseInput(nutrientStats = stats),
            testResolver,
            trackingSource
        )!!
        assertFalse("Must not query food suggestions when no gap exists", queriedSource)
        val alerts = result.blocks[0].lines.filter { it.tone == ObservationTone.ALERT }
        assertEquals(2, alerts.size)
        assertTrue(alerts[0].text.contains("CDRR guideline on 6 days"))
        assertTrue(alerts[1].text.contains("upper limit on 4 days"))
        assertFalse(alerts.any { it.text.lowercase(Locale.US).contains("toxic") })
    }

    @Test
    fun supplementOnlyUlUsesSupplementsAndFolatExempt() = runBlocking {
        val stats = listOf(
            nutrientStat(
                key = "magnesium_mg",
                name = "Magnesium",
                unit = "mg",
                displayOrder = 1,
                totalIntakeAmount = 6000.0,
                completeDays = 10,
                daysOverMax = 0,
                supplementTotalAmount = 1000.0,
                supplementReportedDays = 2,
                supplementDaysOverMax = 2,
                target = resolvedTarget("magnesium_mg", 400.0, max = 350.0, ulScope = "supplement_only")
            ),
            nutrientStat(
                key = "folate_ug",
                name = "Vitamin B9 (Folate / Folic acid)",
                unit = "ug",
                displayOrder = 2,
                totalIntakeAmount = 12000.0,
                completeDays = 10,
                supplementTotalAmount = 12000.0,
                supplementReportedDays = 10,
                supplementDaysOverMax = 10,
                target = resolvedTarget("folate_ug", 400.0, max = 1000.0, ulScope = "supplement_only")
            )
        )
        val result = PdfObservationsEngine.build(baseInput(nutrientStats = stats), testResolver)!!
        val alertText = result.blocks[0].lines.filter { it.tone == ObservationTone.ALERT }.joinToString("\n") { it.text }
        assertTrue(alertText.contains("Supplement Magnesium exceeded its supplement-only upper limit on 2 days"))
        assertFalse(alertText.contains("Folate"))
    }

    @Test
    fun suggestionsRankLoggedCustomThenUsda() = runBlocking {
        var tier3Called = false
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = listOf(
                FoodSuggestionCandidate(
                    foodId = "logged_1",
                    name = "Oatmeal",
                    category = "Cereal Grains and Pasta",
                    tier = FoodSuggestionTier.LOGGED_FREQUENT,
                    isUsda = true,
                    isSupplement = false,
                    loggedCount = 8,
                    defaultPortion = FoodSuggestionPortion("1 cup", 234.0),
                    energyKcalPer100g = 68.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 40.0) // 93.6 mg >= 60 mg (15% of 400)
                ),
                FoodSuggestionCandidate(
                    foodId = "custom_1",
                    name = "Homemade Trail Bowl",
                    category = "Custom",
                    tier = FoodSuggestionTier.CUSTOM_OR_RECIPE,
                    isUsda = false,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 bowl", 100.0),
                    energyKcalPer100g = 150.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 90.0)
                )
            )

            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ): List<FoodSuggestionCandidate> {
                tier3Called = true
                return listOf(
                    FoodSuggestionCandidate(
                        foodId = "usda_1",
                        name = "Pumpkin seeds",
                        category = "Nut and Seed Products",
                        tier = FoodSuggestionTier.USDA,
                        isUsda = true,
                        isSupplement = false,
                        defaultPortion = FoodSuggestionPortion("1 oz", 28.35),
                        energyKcalPer100g = 559.0,
                        nutrientsPer100g = mapOf("magnesium_mg" to 592.0)
                    )
                )
            }
        }
        val input = baseInput(
            nutrientStats = listOf(
                nutrientStat(
                    key = "magnesium_mg",
                    name = "Magnesium",
                    totalIntakeAmount = 1200.0, // 120 / 400 = 30%
                    completeDays = 10,
                    target = resolvedTarget("magnesium_mg", 400.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        assertTrue("Tier 3 should run when Tiers 1-2 gave only 2 picks", tier3Called)
        val suggestionLine = result.blocks[0].lines.first { it.indented }.text
        val posLogged = suggestionLine.indexOf("Oatmeal (1 cup)")
        val posCustom = suggestionLine.indexOf("Homemade Trail Bowl (1 bowl)")
        val posUsda = suggestionLine.indexOf("Pumpkin seeds (1 oz)")
        assertTrue(posLogged in 1 until posCustom)
        assertTrue(posCustom < posUsda)
    }

    @Test
    fun suggestionsSkipTier3WhenTiers12FillAllThree() = runBlocking {
        var tier3Called = false
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = (1..3).map { i ->
                FoodSuggestionCandidate(
                    foodId = "custom_$i",
                    name = "Custom Food $i",
                    category = "Custom",
                    tier = FoodSuggestionTier.CUSTOM_OR_RECIPE,
                    isUsda = false,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 serving", 100.0),
                    energyKcalPer100g = 100.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to (100.0 + i * 10.0))
                )
            }

            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ): List<FoodSuggestionCandidate> {
                tier3Called = true
                return emptyList()
            }
        }
        val input = baseInput(
            nutrientStats = listOf(
                nutrientStat(
                    key = "magnesium_mg",
                    name = "Magnesium",
                    totalIntakeAmount = 1000.0,
                    completeDays = 10,
                    target = resolvedTarget("magnesium_mg", 400.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        assertFalse("Tier 3 USDA query must be skipped when Tiers 1-2 already filled 3 picks", tier3Called)
        assertTrue(result.blocks[0].lines.any { it.indented && it.text.contains("Custom Food 3") })
    }

    @Test
    fun suggestionsAllowlistExcludesUnknownAndBadCats() = runBlocking {
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = listOf(
                FoodSuggestionCandidate(
                    foodId = "supp_1",
                    name = "Magnesium Capsule",
                    category = "Supplement",
                    tier = FoodSuggestionTier.LOGGED_FREQUENT,
                    isUsda = false,
                    isSupplement = true,
                    loggedCount = 20,
                    defaultPortion = FoodSuggestionPortion("1 serving", 1.0),
                    energyKcalPer100g = 0.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 40000.0)
                ),
                FoodSuggestionCandidate(
                    foodId = "candy_logged",
                    name = "Chocolate Bar",
                    category = "Sweets",
                    tier = FoodSuggestionTier.LOGGED_FREQUENT,
                    isUsda = true,
                    isSupplement = false,
                    loggedCount = 15,
                    defaultPortion = FoodSuggestionPortion("1 bar", 50.0),
                    energyKcalPer100g = 530.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 200.0)
                ),
                FoodSuggestionCandidate(
                    foodId = "unknown_cat",
                    name = "Mystery Spice",
                    category = "Spices and Herbs",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 tbsp", 10.0),
                    energyKcalPer100g = 100.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 800.0)
                )
            )

            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ) = listOf(
                FoodSuggestionCandidate(
                    foodId = "bad_unknown_tier3",
                    name = "Unlisted Group Food",
                    category = "Brand New Unknown Category",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 cup", 100.0),
                    energyKcalPer100g = 100.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 200.0)
                ),
                FoodSuggestionCandidate(
                    foodId = "spinach_good",
                    name = "Spinach, cooked",
                    category = "Vegetables and Vegetable Products",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 cup", 180.0),
                    energyKcalPer100g = 23.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 87.0) // 156.6 mg >= 60 mg
                )
            )
        }
        val input = baseInput(
            nutrientStats = listOf(
                nutrientStat(
                    key = "magnesium_mg",
                    name = "Magnesium",
                    totalIntakeAmount = 1000.0,
                    completeDays = 10,
                    target = resolvedTarget("magnesium_mg", 400.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        val text = result.blocks[0].lines.joinToString("\n") { it.text }
        assertTrue(text.contains("Spinach, cooked (1 cup)"))
        assertFalse(text.contains("Magnesium Capsule"))
        assertFalse(text.contains("Chocolate Bar"))
        assertFalse(text.contains("Mystery Spice"))
        assertFalse(text.contains("Unlisted Group Food"))
    }

    @Test
    fun suggestionsDropWhenBelow15PercentOfTarget() = runBlocking {
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = emptyList<FoodSuggestionCandidate>()
            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ) = listOf(
                FoodSuggestionCandidate(
                    foodId = "too_small",
                    name = "Apple",
                    category = "Fruits and Fruit Juices",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 medium", 182.0),
                    energyKcalPer100g = 52.0,
                    nutrientsPer100g = mapOf("vitamin_c_mg" to 4.6) // 8.37 mg < 13.5 mg (15% of 90)
                )
            )
        }
        val input = baseInput(
            nutrientStats = listOf(
                nutrientStat(
                    key = "vitamin_c_mg",
                    name = "Vitamin C",
                    totalIntakeAmount = 200.0,
                    completeDays = 10,
                    target = resolvedTarget("vitamin_c_mg", 90.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        assertTrue(result.blocks[0].lines.none { it.indented })
    }

    @Test
    fun suggestionsSafetyGuardDropsHighRetinolOrIodine() = runBlocking {
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = emptyList<FoodSuggestionCandidate>()
            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ) = listOf(
                FoodSuggestionCandidate(
                    foodId = "beef_liver",
                    name = "Beef liver, cooked",
                    category = "Beef Products",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("3 oz", 85.0),
                    energyKcalPer100g = 191.0,
                    nutrientsPer100g = mapOf(
                        "iron_mg" to 6.5, // 5.5 mg >= 15% of 18 mg
                        "retinol_ug" to 9442.0 // 8025 ug >= 3000 ug UL -> MUST DROP
                    )
                ),
                FoodSuggestionCandidate(
                    foodId = "kelp_high_iodine",
                    name = "Seaweed recipe",
                    category = "Custom",
                    tier = FoodSuggestionTier.CUSTOM_OR_RECIPE,
                    isUsda = false,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 serving", 50.0),
                    energyKcalPer100g = 43.0,
                    nutrientsPer100g = mapOf(
                        "iron_mg" to 6.0,
                        "iodine_ug" to 3000.0 // 1500 ug >= 1100 ug UL -> MUST DROP
                    )
                ),
                FoodSuggestionCandidate(
                    foodId = "lentils_safe",
                    name = "Lentils, cooked",
                    category = "Legumes and Legume Products",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 cup", 198.0),
                    energyKcalPer100g = 116.0,
                    nutrientsPer100g = mapOf(
                        "iron_mg" to 3.3, // 6.5 mg >= 15% of 18 mg
                        "magnesium_mg" to 250.0 // 495 mg > 350 mg supplement-only UL -> MUST BE ALLOWED
                    )
                )
            )
        }
        val input = baseInput(
            nonSupplementUlByNutrientKey = mapOf(
                "retinol_ug" to 3000.0,
                "iodine_ug" to 1100.0,
                "iron_mg" to 45.0
                // Note: magnesium_mg is supplement_only so intentionally absent from nonSupplementUlByNutrientKey
            ),
            nutrientStats = listOf(
                nutrientStat(
                    key = "iron_mg",
                    name = "Iron",
                    totalIntakeAmount = 40.0,
                    completeDays = 10,
                    target = resolvedTarget("iron_mg", 18.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        val suggestionText = result.blocks[0].lines.first { it.indented }.text
        assertTrue(suggestionText.contains("Lentils, cooked (1 cup)"))
        assertFalse(suggestionText.contains("Beef liver"))
        assertFalse(suggestionText.contains("Seaweed recipe"))
    }

    @Test
    fun suggestionsFallback100gRanksBelowRealPortion() = runBlocking {
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = emptyList<FoodSuggestionCandidate>()
            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ) = listOf(
                FoodSuggestionCandidate(
                    foodId = "no_portion_ultra_dense",
                    name = "Kale, raw",
                    category = "Vegetables and Vegetable Products",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = null, // 100 g fallback even though higher density
                    energyKcalPer100g = 35.0,
                    nutrientsPer100g = mapOf("vitamin_c_mg" to 93.0)
                ),
                FoodSuggestionCandidate(
                    foodId = "real_portion_lower_density",
                    name = "Orange, raw",
                    category = "Fruits and Fruit Juices",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 fruit", 131.0),
                    energyKcalPer100g = 47.0,
                    nutrientsPer100g = mapOf("vitamin_c_mg" to 53.0)
                )
            )
        }
        val input = baseInput(
            nutrientStats = listOf(
                nutrientStat(
                    key = "vitamin_c_mg",
                    name = "Vitamin C",
                    totalIntakeAmount = 200.0,
                    completeDays = 10,
                    target = resolvedTarget("vitamin_c_mg", 90.0)
                )
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver, source)!!
        val line = result.blocks[0].lines.first { it.indented }.text
        val orangeIdx = line.indexOf("Orange, raw (1 fruit)")
        val kaleIdx = line.indexOf("Kale, raw (100 g)")
        assertTrue(orangeIdx in 1 until kaleIdx)
    }

    @Test
    fun workoutWindowStartsAtFirstLoggedDayAndClamps() {
        val workouts = ObservationWorkoutsInput(
            rangeStartEpochDay = todayEpoch - 89L,
            rangeEndEpochDay = todayEpoch + 10L, // extends into future
            todayEpochDay = todayEpoch,
            firstLoggedWorkoutEpochDay = todayEpoch - 13L, // 14-day effective window ending today
            sessionCount = 4,
            weightedSetsByRegion = emptyMap()
        )
        assertEquals(14, PdfObservationsEngine.computeEffectiveWorkoutWindowDays(workouts))
    }

    @Test
    fun workoutBalanceInsufficientUnder7DaysOr2Sessions() = runBlocking {
        val tooShort = baseInput(
            workouts = ObservationWorkoutsInput(
                rangeStartEpochDay = rangeStartEpoch,
                rangeEndEpochDay = rangeEndEpoch,
                todayEpochDay = todayEpoch,
                firstLoggedWorkoutEpochDay = todayEpoch - 5L, // 6 days (<7)
                sessionCount = 3,
                weightedSetsByRegion = mapOf(MuscleRegion.CHEST to 10.0)
            )
        )
        val resShort = PdfObservationsEngine.build(tooShort, testResolver)!!
        assertTrue(resShort.blocks[1].lines.single().text.contains("requires at least 7 days"))

        val tooFewSessions = baseInput(
            workouts = ObservationWorkoutsInput(
                rangeStartEpochDay = rangeStartEpoch,
                rangeEndEpochDay = rangeEndEpoch,
                todayEpochDay = todayEpoch,
                firstLoggedWorkoutEpochDay = todayEpoch - 20L,
                sessionCount = 1, // <2
                weightedSetsByRegion = mapOf(MuscleRegion.CHEST to 20.0)
            )
        )
        val resFew = PdfObservationsEngine.build(tooFewSessions, testResolver)!!
        assertTrue(resFew.blocks[1].lines.single().text.contains("requires at least 7 days"))
    }

    @Test
    fun workoutBalanceFlagsUnder4SetsMajorRegionsOnly() = runBlocking {
        // 14-day window (2 weeks): major regions at >= 8 total sets (>=4/wk), except 5 major regions at 0..6 sets.
        val sets = mutableMapOf<MuscleRegion, Double>()
        for (region in PdfObservationsEngine.MAJOR_MUSCLE_REGIONS) {
            sets[region] = 12.0 // 6/wk
        }
        sets[MuscleRegion.HAMSTRING] = 0.0   // 0/wk
        sets[MuscleRegion.CALVES] = 2.0      // 1/wk
        sets[MuscleRegion.LOWER_BACK] = 4.0  // 2/wk
        sets[MuscleRegion.ABS] = 5.0         // 2.5/wk
        sets[MuscleRegion.BICEPS] = 6.0      // 3/wk
        // Excluded stabilizer regions at 0 should NOT be listed:
        sets[MuscleRegion.NECK] = 0.0
        sets[MuscleRegion.TIBIALIS] = 0.0

        val input = baseInput(
            workouts = ObservationWorkoutsInput(
                rangeStartEpochDay = todayEpoch - 29L,
                rangeEndEpochDay = todayEpoch,
                todayEpochDay = todayEpoch,
                firstLoggedWorkoutEpochDay = todayEpoch - 13L, // 14 days
                sessionCount = 6,
                weightedSetsByRegion = sets
            )
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val text = result.blocks[1].lines.single().text
        assertTrue(text.contains("Across 14 days (6 sessions)"))
        assertTrue(text.contains("Hamstrings (0/wk)"))
        assertTrue(text.contains("Calves (1/wk)"))
        assertTrue(text.contains("Lower Back (2/wk)"))
        assertTrue(text.contains("Abs (2.5/wk)"))
        assertFalse("Cap at 4 regions", text.contains("Biceps"))
        assertFalse("Excluded stabilizer region", text.contains("Neck"))
        assertFalse("Excluded stabilizer region", text.contains("Tibialis"))
    }

    @Test
    fun workoutBalanceBalancedAndAllUnderVariants() = runBlocking {
        val balancedSets = PdfObservationsEngine.MAJOR_MUSCLE_REGIONS.associateWith { 10.0 }
        val balancedResult = PdfObservationsEngine.build(
            baseInput(
                workouts = ObservationWorkoutsInput(
                    rangeStartEpochDay = todayEpoch - 13L,
                    rangeEndEpochDay = todayEpoch,
                    todayEpochDay = todayEpoch,
                    firstLoggedWorkoutEpochDay = todayEpoch - 13L,
                    sessionCount = 6,
                    weightedSetsByRegion = balancedSets
                )
            ),
            testResolver
        )!!
        assertTrue(
            balancedResult.blocks[1].lines.single().text.contains("all major muscle regions averaged at least 4 weighted sets per week")
        )

        val allUnderSets = PdfObservationsEngine.MAJOR_MUSCLE_REGIONS.associateWith { 2.0 }
        val allUnderResult = PdfObservationsEngine.build(
            baseInput(
                workouts = ObservationWorkoutsInput(
                    rangeStartEpochDay = todayEpoch - 13L,
                    rangeEndEpochDay = todayEpoch,
                    todayEpochDay = todayEpoch,
                    firstLoggedWorkoutEpochDay = todayEpoch - 13L,
                    sessionCount = 2,
                    weightedSetsByRegion = allUnderSets
                )
            ),
            testResolver
        )!!
        assertTrue(
            allUnderResult.blocks[1].lines.single().text.contains("every major muscle region averaged under 4 weighted sets per week")
        )
    }

    @Test
    fun energyIntakeUsesBaseTargetAndWeightMovingAvg() = runBlocking {
        // Weight entries where raw endpoints show 80 -> 80, while smoothed MA shifts cleanly.
        val weights = listOf(
            WeightPoint(rangeStartEpoch + 0L, 80.0),  // smoothed = 80.0
            WeightPoint(rangeStartEpoch + 7L, 79.0),  // smoothed = 79.0
            WeightPoint(rangeStartEpoch + 14L, 78.6)  // smoothed = 78.6 -> change -1.4 kg over 14d = -0.7 kg/wk
        )
        val input = baseInput(
            loggedNutritionDays = 14,
            avgDailyCalories = 1850.0,
            hasConfiguredCalorieTarget = true,
            baseCalorieTargetKcal = 2100.0,
            trackerEnergyEnabledAndPermitted = true,
            completedLoggedDaysCount = 13,
            trackerEnergySummary = ObservationTrackerEnergySummary(
                validCompletedDays = 10,
                totalCompletedLoggedDays = 13,
                averageActiveKcal = 420.0
            ),
            allWeightPointsUpToRangeEnd = weights,
            weightUnit = WeightUnit.KG
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val lines = result.blocks[2].lines.map { it.text }
        assertTrue(lines[0].contains("1,850 kcal across 14 days compared with a 2,100 kcal base target (-250 kcal)."))
        assertTrue(lines[1].contains("420 kcal per day across 10 of 13 completed logged days."))
        assertTrue(lines[2].contains("changed -1.4 kg across 3 entries spanning 14 days (-0.7 kg per week)."))
    }

    @Test
    fun weightSpanUnder14DaysOmitsWeeklyRate() = runBlocking {
        val weights = listOf(
            WeightPoint(rangeStartEpoch + 0L, 80.0),
            WeightPoint(rangeStartEpoch + 5L, 79.5),
            WeightPoint(rangeStartEpoch + 10L, 79.0)
        )
        val input = baseInput(
            loggedNutritionDays = 0,
            hasConfiguredCalorieTarget = false,
            allWeightPointsUpToRangeEnd = weights,
            weightUnit = WeightUnit.KG
        )
        val result = PdfObservationsEngine.build(input, testResolver)!!
        val weightText = result.blocks[2].lines.single().text
        assertTrue(weightText.contains("spanning 10 days."))
        assertFalse(weightText.contains("per week"))
    }

    @Test
    fun trackerStopsAfterThreeConsecutiveErrors() = runBlocking {
        val queriedDays = mutableListOf<Long>()
        val summary = PdfObservationsEngine.collectCompletedDaysTrackerEnergy(
            loggedEpochDaysInRange = listOf(10L, 11L, 12L, 13L, 14L, 15L, 16L, 20L),
            todayEpochDay = 20L, // 20L excluded (not completed); queried desc: 16, 15, 14, 13, 12, 11, 10
            nowMillis = { 100L }
        ) { day ->
            queriedDays.add(day)
            when (day) {
                16L -> TrackerEnergyResult.Value(400.0, Instant.EPOCH)
                15L -> TrackerEnergyResult.NoData(Instant.EPOCH) // resets consecutive errors & not counted as 0
                14L, 13L, 12L -> TrackerEnergyResult.Error // 3 consecutive -> STOP!
                else -> TrackerEnergyResult.Value(999.0, Instant.EPOCH)
            }
        }
        assertEquals(listOf(16L, 15L, 14L, 13L, 12L), queriedDays)
        assertEquals(7, summary.totalCompletedLoggedDays)
        assertEquals(1, summary.validCompletedDays)
        assertEquals(400.0, summary.averageActiveKcal, 0.001)
    }

    @Test
    fun trackerRespectsTimeLimitBudgetAndCoverage() = runBlocking {
        var fakeClock = 0L
        val queriedDays = mutableListOf<Long>()
        val summary = PdfObservationsEngine.collectCompletedDaysTrackerEnergy(
            loggedEpochDaysInRange = listOf(10L, 11L, 12L, 13L, 14L),
            todayEpochDay = 20L,
            timeLimitMs = 3000L,
            nowMillis = { fakeClock }
        ) { day ->
            queriedDays.add(day)
            fakeClock += 1500L
            TrackerEnergyResult.Value(300.0, Instant.EPOCH)
        }
        assertEquals(listOf(14L, 13L), queriedDays)
        assertEquals(5, summary.totalCompletedLoggedDays)
        assertEquals(2, summary.validCompletedDays)
        assertEquals(300.0, summary.averageActiveKcal, 0.001)
    }

    @Test
    fun existingPdfNutrientRowsUnchangedByObservations() {
        val nutrients = listOf(
            NutrientEntity("vitamin_c_mg", "Vitamin C", "mg", "Vitamins", 1, true, null),
            NutrientEntity("magnesium_mg", "Magnesium", "mg", "Minerals", 2, true, null)
        )
        val macroResult = MacroCalculationResult(150.0, 30.0, 200.0, 40.0, 67.0, 30.0, 2000.0, 2000.0, false, emptyList(), false, 130.0)
        val acc = PdfNutritionAccumulator(
            effectiveProfile = EffectiveProfile(true, Sex.MALE, 30, 75.0),
            referenceData = ReferenceValuesData(),
            storedTargets = TargetStorageData(),
            effectiveCalorieTarget = 2000.0,
            macroResult = macroResult,
            hasConfiguredMacroTargets = true
        )
        acc.acceptDay(
            dayEntries = listOf(
                DiaryEntryEntity(1L, todayEpoch - 1L, MealType.BREAKFAST.name, "f1", "Berry", 100.0, "g", 100.0),
                DiaryEntryEntity(2L, todayEpoch - 1L, MealType.SNACKS.name, "s1", "Mag Cap", 1.0, "1 serving", 1.0)
            ),
            existingFoods = mapOf(
                "f1" to FoodEntity("f1", "Berry", "Fruits and Fruit Juices", "USDA_SR_LEGACY"),
                "s1" to FoodEntity("s1", "Mag Cap", "Supplement", "CUSTOM")
            ),
            macroMap = mapOf(
                "f1" to FoodMacros(50.0, 1.0, 12.0, 0.2),
                "s1" to FoodMacros(0.0, 0.0, 0.0, 0.0)
            ),
            amountsByFood = listOf(
                FoodNutrientAmount("f1", "vitamin_c_mg", 45.0),
                FoodNutrientAmount("f1", "magnesium_mg", 20.0),
                FoodNutrientAmount("s1", "magnesium_mg", 40000.0) // 400 mg from 1g supplement
            ),
            supplementFoodIds = setOf("s1"),
            nutrientsForAggregation = nutrients
        )
        val snapshot = PdfReportBuilder.assembleSnapshot(
            range = ExportDateRange(today.minusDays(6), today),
            nutrition = acc.build(),
            workouts = PdfWorkoutAccumulator(WeightUnit.KG).build(emptyMap()),
            profileSex = Sex.MALE,
            muscleVolumeSummary = WeeklyMuscleVolumeSummary.empty(WeeklyVolumeWindow.last7Days(todayEpoch))
        )
        val flatRows = snapshot.nutrientGroups.flatMap { it.rows }
        assertEquals(listOf("vitamin_c_mg", "magnesium_mg"), flatRows.map { it.nutrientKey })
        assertEquals("45.0 mg (1 d)", flatRows[0].dailyAvgText)
        assertEquals("420 mg (1 d)", flatRows[1].dailyAvgText)
    }

    @Test
    fun renderedStringsAvoidAdviceWordsAndFragments() = runBlocking {
        val source = object : FoodSuggestionSource {
            override suspend fun getTier1AndTier2Candidates(gapKeys: List<String>) = listOf(
                FoodSuggestionCandidate(
                    foodId = "spinach",
                    name = "Spinach",
                    category = "Vegetables and Vegetable Products",
                    tier = FoodSuggestionTier.USDA,
                    isUsda = true,
                    isSupplement = false,
                    defaultPortion = FoodSuggestionPortion("1 cup", 180.0),
                    energyKcalPer100g = 23.0,
                    nutrientsPer100g = mapOf("magnesium_mg" to 87.0)
                )
            )

            override suspend fun getTier3UsdaCandidates(
                gapKeys: List<String>,
                eligibleUsdaCategories: Set<String>
            ) = emptyList<FoodSuggestionCandidate>()
        }
        val input = baseInput(
            loggedNutritionDays = 10,
            nutrientStats = listOf(
                nutrientStat("magnesium_mg", "Magnesium", "mg", 1, true, 1200.0, 7, target = resolvedTarget("magnesium_mg", 400.0)),
                nutrientStat("vitamin_c_mg", "Vitamin C", "mg", 2, true, 300.0, 10, target = resolvedTarget("vitamin_c_mg", 90.0)),
                nutrientStat("sodium_mg", "Sodium", "mg", 3, true, 30000.0, 10, daysOverMax = 4, target = resolvedTarget("sodium_mg", 1500.0, max = 2300.0, targetType = "AI", isCdrr = true))
            ),
            workouts = ObservationWorkoutsInput(
                rangeStartEpochDay = rangeStartEpoch,
                rangeEndEpochDay = rangeEndEpoch,
                todayEpochDay = todayEpoch,
                firstLoggedWorkoutEpochDay = rangeStartEpoch,
                sessionCount = 4,
                weightedSetsByRegion = mapOf(MuscleRegion.CHEST to 20.0)
            ),
            allWeightPointsUpToRangeEnd = listOf(
                WeightPoint(rangeStartEpoch, 80.0),
                WeightPoint(rangeStartEpoch + 10, 79.5),
                WeightPoint(rangeStartEpoch + 20, 79.0)
            )
        )
        val section = PdfObservationsEngine.build(input, testResolver, source)!!
        val allText = (listOf(section.title, section.disclaimer) +
            section.blocks.flatMap { listOf(it.heading) + it.lines.map { l -> l.text } })
            .joinToString("\n")
            .lowercase(Locale.US)

        assertFalse(Regex("\\bshould\\b").containsMatchIn(allText))
        assertFalse(allText.contains("recommend"))
        assertFalse(Regex("\\bhigh\\b").containsMatchIn(allText))
        assertFalse(Regex("\\blow\\b").containsMatchIn(allText))
        assertFalse(allText.contains("deficient"))
        assertFalse(allText.contains("toxic"))
    }
}
