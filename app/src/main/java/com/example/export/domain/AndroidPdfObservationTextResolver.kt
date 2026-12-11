package com.example.export.domain

import android.content.Context
import com.example.R
import com.example.settings.domain.WeightUnit
import com.example.util.LocaleHelper
import com.example.util.NutrientDisplayNames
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

    private fun isRtl(): Boolean = resolvePdfLanguage() == PdfLanguage.AR

    private fun localized(): Context =
        PdfLocaleResolver.createPdfResourceContext(context, resolvePdfLanguage())

    private fun englishContext(): Context =
        PdfLocaleResolver.createPdfResourceContext(context, PdfLanguage.EN)

    private fun wrapMixed(text: String): String =
        if (isRtl()) PdfBidiHelper.wrapRtlContext(text) else text

    private fun wrapLtr(text: String): String =
        if (isRtl()) PdfBidiHelper.wrapLtrRun(text) else text

    override fun nutrientName(nutrientKey: String, englishFallback: String): String =
        if (isRtl()) {
            PdfBidiHelper.wrapRtlContext(
                NutrientDisplayNames.nutrientName(localized().resources, nutrientKey, englishFallback)
            )
        } else {
            englishFallback
        }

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
        wrapMixed(nutrientName),
        wrapLtr(avgText),
        percentOfTarget,
        wrapLtr(targetText),
        completeDaysText
    )

    override fun suggestionsLine(nutrientName: String, formattedSuggestions: String): String =
        localized().getString(
            R.string.export_pdf_obs_suggestions_line,
            wrapMixed(nutrientName),
            formattedSuggestions
        )

    override fun suggestionEntry(foodName: String, portionText: String): String =
        localized().getString(
            R.string.export_pdf_obs_suggestion_entry,
            wrapMixed(foodName),
            wrapMixed(portionText)
        )

    override fun fallback100gLabel(): String =
        localized().getString(R.string.export_pdf_obs_portion_100g)

    override fun ulOverallAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String = localized().getString(
        R.string.export_pdf_obs_ul_overall_alert,
        wrapMixed(nutrientName),
        daysOverText,
        wrapLtr(avgText),
        wrapLtr(limitText)
    )

    override fun ulSupplementAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        limitText: String
    ): String = localized().getString(
        R.string.export_pdf_obs_ul_supplement_alert,
        wrapMixed(nutrientName),
        daysOverText,
        wrapLtr(avgText),
        wrapLtr(limitText)
    )

    override fun cdrrAlert(
        nutrientName: String,
        daysOverText: String,
        avgText: String,
        levelText: String
    ): String = localized().getString(
        R.string.export_pdf_obs_cdrr_alert,
        wrapMixed(nutrientName),
        daysOverText,
        wrapLtr(avgText),
        wrapLtr(levelText)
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
        localized().getString(
            R.string.export_pdf_obs_workouts_region_stat,
            wrapMixed(regionLabel),
            weeklySetsText
        )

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
    ): String {
        val raw = localized().getString(
            R.string.export_pdf_obs_energy_intake_vs_target,
            avgKcalText,
            dayCountText,
            targetKcalText,
            diffKcalText
        )
        return if (isRtl()) {
            PdfBidiHelper.wrapLtrRuns(raw, "$avgKcalText kcal", "$targetKcalText kcal", "$diffKcalText kcal")
        } else {
            raw
        }
    }

    override fun energyIntakeNoTarget(avgKcalText: String, dayCountText: String): String {
        val raw = localized().getString(
            R.string.export_pdf_obs_energy_intake_no_target,
            avgKcalText,
            dayCountText
        )
        return if (isRtl()) PdfBidiHelper.wrapLtrRuns(raw, "$avgKcalText kcal") else raw
    }

    override fun trackerEnergy(
        avgKcalText: String,
        validDays: Int,
        totalCompletedLoggedDays: Int
    ): String {
        val raw = localized().getString(
            R.string.export_pdf_obs_tracker_energy,
            avgKcalText,
            validDays,
            totalCompletedLoggedDays
        )
        return if (isRtl()) PdfBidiHelper.wrapLtrRuns(raw, "$avgKcalText kcal") else raw
    }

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
    ): String {
        val raw = localized().getString(
            R.string.export_pdf_obs_weight_trend_no_rate,
            deltaText,
            unitText,
            entriesCountText,
            spanDaysText
        )
        return if (isRtl()) PdfBidiHelper.wrapLtrRuns(raw, "$deltaText $unitText") else raw
    }

    override fun weightTrendWithRate(
        deltaText: String,
        unitText: String,
        entriesCountText: String,
        spanDaysText: String,
        weeklyRateText: String
    ): String {
        val raw = localized().getString(
            R.string.export_pdf_obs_weight_trend_with_rate,
            deltaText,
            unitText,
            entriesCountText,
            spanDaysText,
            weeklyRateText
        )
        return if (isRtl()) {
            PdfBidiHelper.wrapLtrRuns(raw, "$deltaText $unitText", "$weeklyRateText $unitText")
        } else {
            raw
        }
    }
}
