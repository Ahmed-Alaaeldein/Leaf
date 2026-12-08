package com.example.export.domain

import android.content.Context
import com.example.R
import com.example.settings.domain.WeightUnit
import com.example.workouts.domain.MuscleRegion

class AndroidPdfObservationTextResolver(
    private val context: Context
) : PdfObservationTextResolver {

    override fun sectionTitle(): String =
        context.getString(R.string.export_pdf_section_observations)

    override fun nutritionHeading(): String =
        context.getString(R.string.export_pdf_obs_nutrition_heading)

    override fun workoutsHeading(): String =
        context.getString(R.string.export_pdf_obs_workouts_heading)

    override fun energyWeightHeading(): String =
        context.getString(R.string.export_pdf_obs_energy_weight_heading)

    override fun disclaimer(): String =
        context.getString(R.string.export_pdf_obs_disclaimer)

    override fun nutritionNotEnough(minDays: Int): String =
        context.getString(R.string.export_pdf_obs_nutrition_not_enough, minDays)

    override fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String): String =
        context.getString(R.string.export_pdf_obs_nutrition_no_gaps, thresholdPercent, dayCountText)

    override fun nutritionAllIncomplete(completePercent: Int): String =
        context.getString(R.string.export_pdf_obs_nutrition_all_incomplete, completePercent)

    override fun incompleteNutrientsLine(count: Int, completePercent: Int): String =
        context.resources.getQuantityString(
            R.plurals.export_pdf_obs_incomplete_nutrients_line,
            count,
            count,
            completePercent
        )

    override fun gapItem(
        nutrientName: String,
        avgText: String,
        percentOfTarget: Int,
        targetText: String,
        completeDaysText: String
    ): String = context.getString(
        R.string.export_pdf_obs_gap_item,
        nutrientName,
        avgText,
        percentOfTarget,
        targetText,
        completeDaysText
    )

    override fun suggestionsLine(nutrientName: String, formattedSuggestions: String): String =
        context.getString(
            R.string.export_pdf_obs_suggestions_line,
            nutrientName,
            formattedSuggestions
        )

    override fun suggestionEntry(foodName: String, portionText: String): String =
        context.getString(R.string.export_pdf_obs_suggestion_entry, foodName, portionText)

    override fun fallback100gLabel(): String =
        context.getString(R.string.export_pdf_obs_portion_100g)

    override fun ulOverallAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String = context.getString(
        R.string.export_pdf_obs_ul_overall_alert,
        nutrientName,
        daysOverText,
        avgText,
        limitText
    )

    override fun ulSupplementAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String = context.getString(
        R.string.export_pdf_obs_ul_supplement_alert,
        nutrientName,
        daysOverText,
        avgText,
        limitText
    )

    override fun cdrrAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        levelText: String
    ): String = context.getString(
        R.string.export_pdf_obs_cdrr_alert,
        nutrientName,
        daysOverText,
        avgText,
        levelText
    )

    override fun dayCount(days: Int): String =
        context.resources.getQuantityString(R.plurals.export_pdf_obs_day_count, days, days)

    override fun entryCount(entries: Int): String =
        context.resources.getQuantityString(R.plurals.export_pdf_obs_entry_count, entries, entries)

    override fun sessionCount(sessions: Int): String =
        context.resources.getQuantityString(
            R.plurals.export_pdf_obs_session_count,
            sessions,
            sessions
        )

    override fun workoutsNotEnough(minDays: Int, minSessions: Int): String =
        context.getString(R.string.export_pdf_obs_workouts_not_enough, minDays, minSessions)

    override fun workoutsUnderThreshold(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String,
        regionsList: String
    ): String = context.getString(
        R.string.export_pdf_obs_workouts_under_threshold,
        dayCountText,
        sessionCountText,
        thresholdSetsText,
        regionsList
    )

    override fun workoutsBalanced(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String
    ): String = context.getString(
        R.string.export_pdf_obs_workouts_balanced,
        dayCountText,
        sessionCountText,
        thresholdSetsText
    )

    override fun workoutsAllUnder(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String
    ): String = context.getString(
        R.string.export_pdf_obs_workouts_all_under,
        dayCountText,
        sessionCountText,
        thresholdSetsText
    )

    override fun workoutRegionStat(regionLabel: String, weeklySetsText: String): String =
        context.getString(R.string.export_pdf_obs_workouts_region_stat, regionLabel, weeklySetsText)

    override fun regionLabel(region: MuscleRegion): String =
        context.getString(region.titleRes)

    override fun weightUnitLabel(unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> context.getString(R.string.unit_kg)
        WeightUnit.LB -> context.getString(R.string.unit_lb)
    }

    override fun energyWeightNotEnough(): String =
        context.getString(R.string.export_pdf_obs_energy_weight_not_enough)

    override fun energyIntakeVsTarget(
        avgKcalText: String,
        dayCountText: String,
        targetKcalText: String,
        diffKcalText: String
    ): String = context.getString(
        R.string.export_pdf_obs_energy_intake_vs_target,
        avgKcalText,
        dayCountText,
        targetKcalText,
        diffKcalText
    )

    override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String): String =
        context.getString(
            R.string.export_pdf_obs_energy_intake_no_target,
            avgKcalText,
            dayCountText
        )

    override fun trackerEnergy(
        avgKcalText: String,
        validDays: Int,
        totalCompletedLoggedDays: Int
    ): String = context.getString(
        R.string.export_pdf_obs_tracker_energy,
        avgKcalText,
        validDays,
        totalCompletedLoggedDays
    )

    override fun trackerEnergyUnavailable(completedLoggedDays: Int): String =
        context.getString(
            R.string.export_pdf_obs_tracker_energy_unavailable,
            completedLoggedDays
        )

    override fun weightTrendNoRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String
    ): String = context.getString(
        R.string.export_pdf_obs_weight_trend_no_rate,
        deltaText,
        unitText,
        entriesCountText,
        spanDaysText
    )

    override fun weightTrendWithRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String,
        weeklyRateText: String
    ): String = context.getString(
        R.string.export_pdf_obs_weight_trend_with_rate,
        deltaText,
        unitText,
        entriesCountText,
        spanDaysText,
        weeklyRateText
    )
}
