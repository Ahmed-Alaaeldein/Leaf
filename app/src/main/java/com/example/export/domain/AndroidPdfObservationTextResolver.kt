package com.example.export.domain

import android.content.Context
import com.example.R
import com.example.settings.domain.WeightUnit
import com.example.util.LocaleHelper
import com.example.workouts.domain.MuscleRegion

class AndroidPdfObservationTextResolver(
    private val context: Context,
    private val resolvePdfLanguage: () -> PdfLanguage = {
        PdfLocaleResolver.resolveLanguage(
            appLanguage = LocaleHelper.readSavedLanguage(context),
            systemLocale = LocaleHelper.resolveSystemLocale(context),
            arabicPdfEnabled = false
        )
    }
) : PdfObservationTextResolver {

    private fun localized(): Context =
        PdfLocaleResolver.createPdfResourceContext(context, resolvePdfLanguage())

    private fun englishContext(): Context =
        PdfLocaleResolver.createPdfResourceContext(context, PdfLanguage.EN)

    override fun sectionTitle(): String =
        localized().getString(R.string.export_pdf_section_observations)

    override fun nutritionHeading(): String =
        localized().getString(R.string.export_pdf_obs_nutrition_heading)

    override fun workoutsHeading(): String =
        localized().getString(R.string.export_pdf_obs_workouts_heading)

    override fun energyWeightHeading(): String =
        localized().getString(R.string.export_pdf_obs_energy_weight_heading)

    override fun disclaimer(): String =
        localized().getString(R.string.export_pdf_obs_disclaimer)

    override fun nutritionNotEnough(minDays: Int): String =
        localized().getString(R.string.export_pdf_obs_nutrition_not_enough, minDays)

    override fun nutritionNoGaps(thresholdPercent: Int, dayCountText: String): String =
        localized().getString(R.string.export_pdf_obs_nutrition_no_gaps, thresholdPercent, dayCountText)

    override fun nutritionAllIncomplete(completePercent: Int): String =
        localized().getString(R.string.export_pdf_obs_nutrition_all_incomplete, completePercent)

    override fun incompleteNutrientsLine(count: Int, completePercent: Int): String =
        localized().resources.getQuantityString(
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
    ): String = localized().getString(
        R.string.export_pdf_obs_gap_item,
        nutrientName,
        avgText,
        percentOfTarget,
        targetText,
        completeDaysText
    )

    override fun suggestionsLine(nutrientName: String, formattedSuggestions: String): String =
        localized().getString(
            R.string.export_pdf_obs_suggestions_line,
            nutrientName,
            formattedSuggestions
        )

    override fun suggestionEntry(foodName: String, portionText: String): String =
        localized().getString(R.string.export_pdf_obs_suggestion_entry, foodName, portionText)

    override fun fallback100gLabel(): String =
        localized().getString(R.string.export_pdf_obs_portion_100g)

    override fun ulOverallAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String = localized().getString(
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
    ): String = localized().getString(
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
    ): String = localized().getString(
        R.string.export_pdf_obs_cdrr_alert,
        nutrientName,
        daysOverText,
        avgText,
        levelText
    )

    override fun dayCount(days: Int): String =
        localized().resources.getQuantityString(R.plurals.export_pdf_obs_day_count, days, days)

    override fun entryCount(entries: Int): String =
        localized().resources.getQuantityString(R.plurals.export_pdf_obs_entry_count, entries, entries)

    override fun sessionCount(sessions: Int): String =
        localized().resources.getQuantityString(
            R.plurals.export_pdf_obs_session_count,
            sessions,
            sessions
        )

    override fun workoutsNotEnough(minDays: Int, minSessions: Int): String =
        localized().getString(R.string.export_pdf_obs_workouts_not_enough, minDays, minSessions)

    override fun workoutsUnderThreshold(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String,
        regionsList: String
    ): String = localized().getString(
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
    ): String = localized().getString(
        R.string.export_pdf_obs_workouts_balanced,
        dayCountText,
        sessionCountText,
        thresholdSetsText
    )

    override fun workoutsAllUnder(
        dayCountText: String,
        sessionCountText: String,
        thresholdSetsText: String
    ): String = localized().getString(
        R.string.export_pdf_obs_workouts_all_under,
        dayCountText,
        sessionCountText,
        thresholdSetsText
    )

    override fun workoutRegionStat(regionLabel: String, weeklySetsText: String): String =
        localized().getString(R.string.export_pdf_obs_workouts_region_stat, regionLabel, weeklySetsText)

    override fun regionLabel(region: MuscleRegion): String =
        englishContext().getString(region.titleRes)

    override fun weightUnitLabel(unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> localized().getString(R.string.unit_kg)
        WeightUnit.LB -> localized().getString(R.string.unit_lb)
    }

    override fun energyWeightNotEnough(): String =
        localized().getString(R.string.export_pdf_obs_energy_weight_not_enough)

    override fun energyIntakeVsTarget(
        avgKcalText: String,
        dayCountText: String,
        targetKcalText: String,
        diffKcalText: String
    ): String = localized().getString(
        R.string.export_pdf_obs_energy_intake_vs_target,
        avgKcalText,
        dayCountText,
        targetKcalText,
        diffKcalText
    )

    override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String): String =
        localized().getString(
            R.string.export_pdf_obs_energy_intake_no_target,
            avgKcalText,
            dayCountText
        )

    override fun trackerEnergy(
        avgKcalText: String,
        validDays: Int,
        totalCompletedLoggedDays: Int
    ): String = localized().getString(
        R.string.export_pdf_obs_tracker_energy,
        avgKcalText,
        validDays,
        totalCompletedLoggedDays
    )

    override fun trackerEnergyUnavailable(completedLoggedDays: Int): String =
        localized().getString(
            R.string.export_pdf_obs_tracker_energy_unavailable,
            completedLoggedDays
        )

    override fun weightTrendNoRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String
    ): String = localized().getString(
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
    ): String = localized().getString(
        R.string.export_pdf_obs_weight_trend_with_rate,
        deltaText,
        unitText,
        entriesCountText,
        spanDaysText,
        weeklyRateText
    )
}
