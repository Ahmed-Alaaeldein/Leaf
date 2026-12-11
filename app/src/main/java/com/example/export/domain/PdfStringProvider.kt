package com.example.export.domain

import android.content.Context
import com.example.R
import com.example.util.NutrientDisplayNames

interface PdfStringProvider {
    val isRtl: Boolean get() = false

    fun nutrientName(key: String, fallback: String): String = fallback
    fun nutrientGroupName(group: String, fallback: String = group): String = fallback

    fun reportTitle(): String
    fun appNameFooter(): String

    fun sectionSummary(): String
    fun sectionNutritionSummary(): String
    fun sectionWorkoutSummary(): String
    fun sectionNutrientAverages(): String
    fun sectionTopExercises(): String
    fun sectionMuscleVolume(): String

    fun noDataInRange(): String
    fun noNutritionData(): String
    fun noWorkoutData(): String
    fun noReportableNutrients(): String
    fun noMuscleSetsWindow(): String

    fun supplementNote(): String
    fun muscleHeuristicLabel(): String
    fun flagOverMax(): String
    fun flagAboveCdrr(): String

    fun headerMetric(): String
    fun headerDailyAvg(): String
    fun headerTarget(): String
    fun headerPercent(): String
    fun headerNutrient(): String
    fun headerDaysOverMax(): String
    fun headerFlag(): String
    fun headerNumberSign(): String
    fun headerExercise(): String
    fun headerSessions(): String
    fun headerSets(): String
    fun headerVolume(): String
    fun headerMuscleRegion(): String
    fun headerWeightedSets(): String
    fun headerBand(): String

    fun macroCalories(): String
    fun macroProtein(): String
    fun macroCarbs(): String
    fun macroFat(): String

    fun nutrientAvgValue(amountText: String, unit: String, reportedDays: Int): String
    fun daysOverMaxFormat(daysOverMax: Int, reportedDays: Int): String
    fun dateRangeTo(startText: String, endText: String): String
    fun summaryRangeSubtitle(dateRangeText: String): String
    fun loggedDays(days: Int): String
    fun orphanEntriesWarning(count: Int): String
    fun workoutSummaryLine(sessions: Int, sets: Int, volumeText: String): String
    fun nutrientSubtitle(): String
    fun muscleWindow7Day(startDateText: String, endDateText: String): String
    fun unattributedSets(count: Int): String
    fun dateRangePrefix(dateRangeText: String): String
    fun pageNumber(page: Int, total: Int): String
    fun figureFront(): String
    fun figureBack(): String
    fun setsPerWeek(): String

    fun formatDateRange(range: ExportDateRange): String =
        if (range.startDate == range.endDate) {
            val single = range.startDate.toString()
            if (isRtl) PdfBidiHelper.wrapLtrRun(single) else single
        } else {
            dateRangeTo(range.startDate.toString(), range.endDate.toString())
        }

    fun formatDaysOverMax(daysOverMax: Int, reportedDays: Int, hasMax: Boolean): String =
        if (!hasMax || reportedDays <= 0) "" else daysOverMaxFormat(daysOverMax, reportedDays)
}

object EnglishPdfStringProvider : PdfStringProvider {
    override fun reportTitle(): String = PdfReportConstants.REPORT_TITLE
    override fun appNameFooter(): String = PdfReportConstants.APP_NAME_FOOTER

    override fun sectionSummary(): String = PdfReportConstants.SECTION_SUMMARY
    override fun sectionNutritionSummary(): String = PdfReportConstants.SECTION_NUTRITION_SUMMARY
    override fun sectionWorkoutSummary(): String = PdfReportConstants.SECTION_WORKOUT_SUMMARY
    override fun sectionNutrientAverages(): String = PdfReportConstants.SECTION_NUTRIENT_AVERAGES
    override fun sectionTopExercises(): String = PdfReportConstants.SECTION_TOP_EXERCISES
    override fun sectionMuscleVolume(): String = PdfReportConstants.SECTION_MUSCLE_VOLUME

    override fun noDataInRange(): String = PdfReportConstants.NO_DATA_IN_RANGE
    override fun noNutritionData(): String = PdfReportConstants.NO_NUTRITION_DATA
    override fun noWorkoutData(): String = PdfReportConstants.NO_WORKOUT_DATA
    override fun noReportableNutrients(): String = PdfReportConstants.NO_REPORTABLE_NUTRIENTS
    override fun noMuscleSetsWindow(): String = PdfReportConstants.NO_MUSCLE_SETS_WINDOW

    override fun supplementNote(): String = PdfReportConstants.SUPPLEMENT_NOTE
    override fun muscleHeuristicLabel(): String = PdfReportConstants.MUSCLE_HEURISTIC_LABEL
    override fun flagOverMax(): String = PdfReportConstants.FLAG_OVER_MAX
    override fun flagAboveCdrr(): String = PdfReportConstants.FLAG_ABOVE_CDRR

    override fun headerMetric(): String = "Metric"
    override fun headerDailyAvg(): String = "Daily Avg"
    override fun headerTarget(): String = "Target"
    override fun headerPercent(): String = "%"
    override fun headerNutrient(): String = "Nutrient"
    override fun headerDaysOverMax(): String = "Days over max"
    override fun headerFlag(): String = "Flag"
    override fun headerNumberSign(): String = "#"
    override fun headerExercise(): String = "Exercise"
    override fun headerSessions(): String = "Sessions"
    override fun headerSets(): String = "Sets"
    override fun headerVolume(): String = "Volume"
    override fun headerMuscleRegion(): String = "Muscle Region"
    override fun headerWeightedSets(): String = "Weighted Sets"
    override fun headerBand(): String = "Band"

    override fun macroCalories(): String = "Calories"
    override fun macroProtein(): String = "Protein"
    override fun macroCarbs(): String = "Carbs"
    override fun macroFat(): String = "Fat"

    override fun nutrientAvgValue(amountText: String, unit: String, reportedDays: Int): String =
        "$amountText $unit ($reportedDays d)"

    override fun daysOverMaxFormat(daysOverMax: Int, reportedDays: Int): String =
        "$daysOverMax of $reportedDays days"

    override fun dateRangeTo(startText: String, endText: String): String =
        "$startText to $endText"

    override fun summaryRangeSubtitle(dateRangeText: String): String =
        "Range: $dateRangeText"

    override fun loggedDays(days: Int): String =
        "$days logged days"

    override fun orphanEntriesWarning(count: Int): String =
        "$count logged entries reference deleted foods and were excluded from nutrition averages."

    override fun workoutSummaryLine(sessions: Int, sets: Int, volumeText: String): String =
        "$sessions sessions · $sets sets · $volumeText"

    override fun nutrientSubtitle(): String =
        "Daily average per reporting day across logged days"

    override fun muscleWindow7Day(startDateText: String, endDateText: String): String =
        "7-Day Window ($startDateText to $endDateText)"

    override fun unattributedSets(count: Int): String =
        "$count unattributed sets"

    override fun dateRangePrefix(dateRangeText: String): String =
        "Date range: $dateRangeText"

    override fun pageNumber(page: Int, total: Int): String =
        "Page $page of $total"

    override fun figureFront(): String = "Front"
    override fun figureBack(): String = "Back"
    override fun setsPerWeek(): String = "Sets/wk:"
}

class AndroidPdfStringProvider(
    private val baseContext: Context,
    private val resolvePdfLanguage: () -> PdfLanguage
) : PdfStringProvider {

    override val isRtl: Boolean
        get() = resolvePdfLanguage() == PdfLanguage.AR

    private fun pdfContext(): Context =
        PdfLocaleResolver.createPdfResourceContext(baseContext, resolvePdfLanguage())

    override fun nutrientName(key: String, fallback: String): String =
        if (isRtl) {
            PdfBidiHelper.wrapRtlContext(NutrientDisplayNames.nutrientName(pdfContext().resources, key, fallback))
        } else {
            fallback
        }

    override fun nutrientGroupName(group: String, fallback: String): String =
        if (isRtl) {
            PdfBidiHelper.wrapRtlContext(NutrientDisplayNames.groupName(pdfContext().resources, group, fallback))
        } else {
            fallback
        }

    override fun reportTitle(): String = pdfContext().getString(R.string.export_pdf_report_title)

    override fun appNameFooter(): String {
        val text = pdfContext().getString(R.string.export_pdf_app_name_footer)
        return if (isRtl) PdfBidiHelper.wrapLtrRun(text) else text
    }

    override fun sectionSummary(): String = pdfContext().getString(R.string.export_pdf_section_summary)
    override fun sectionNutritionSummary(): String = pdfContext().getString(R.string.export_pdf_section_nutrition_summary)
    override fun sectionWorkoutSummary(): String = pdfContext().getString(R.string.export_pdf_section_workout_summary)
    override fun sectionNutrientAverages(): String = pdfContext().getString(R.string.export_pdf_section_nutrient_averages)
    override fun sectionTopExercises(): String = pdfContext().getString(R.string.export_pdf_section_top_exercises)
    override fun sectionMuscleVolume(): String = pdfContext().getString(R.string.export_pdf_section_muscle_volume)

    override fun noDataInRange(): String = pdfContext().getString(R.string.export_pdf_no_data_in_range)
    override fun noNutritionData(): String = pdfContext().getString(R.string.export_pdf_no_nutrition_data)
    override fun noWorkoutData(): String = pdfContext().getString(R.string.export_pdf_no_workout_data)
    override fun noReportableNutrients(): String = pdfContext().getString(R.string.export_pdf_no_reportable_nutrients)
    override fun noMuscleSetsWindow(): String = pdfContext().getString(R.string.export_pdf_no_muscle_sets_window)

    override fun supplementNote(): String = pdfContext().getString(R.string.export_pdf_supplement_note)
    override fun muscleHeuristicLabel(): String = pdfContext().getString(R.string.export_pdf_muscle_heuristic_label)
    override fun flagOverMax(): String = pdfContext().getString(R.string.export_pdf_flag_over_max)

    override fun flagAboveCdrr(): String {
        val text = pdfContext().getString(R.string.export_pdf_flag_above_cdrr)
        return if (isRtl) PdfBidiHelper.wrapRtlContext(text) else text
    }

    override fun headerMetric(): String = pdfContext().getString(R.string.export_pdf_header_metric)
    override fun headerDailyAvg(): String = pdfContext().getString(R.string.export_pdf_header_daily_avg)
    override fun headerTarget(): String = pdfContext().getString(R.string.export_pdf_header_target)
    override fun headerPercent(): String = pdfContext().getString(R.string.export_pdf_header_percent)
    override fun headerNutrient(): String = pdfContext().getString(R.string.export_pdf_header_nutrient)
    override fun headerDaysOverMax(): String = pdfContext().getString(R.string.export_pdf_header_days_over_max)
    override fun headerFlag(): String = pdfContext().getString(R.string.export_pdf_header_flag)
    override fun headerNumberSign(): String = pdfContext().getString(R.string.export_pdf_header_number_sign)
    override fun headerExercise(): String = pdfContext().getString(R.string.export_pdf_header_exercise)
    override fun headerSessions(): String = pdfContext().getString(R.string.export_pdf_header_sessions)
    override fun headerSets(): String = pdfContext().getString(R.string.export_pdf_header_sets)
    override fun headerVolume(): String = pdfContext().getString(R.string.export_pdf_header_volume)
    override fun headerMuscleRegion(): String = pdfContext().getString(R.string.export_pdf_header_muscle_region)
    override fun headerWeightedSets(): String = pdfContext().getString(R.string.export_pdf_header_weighted_sets)
    override fun headerBand(): String = pdfContext().getString(R.string.export_pdf_header_band)

    override fun macroCalories(): String = pdfContext().getString(R.string.export_pdf_macro_calories)
    override fun macroProtein(): String = pdfContext().getString(R.string.export_pdf_macro_protein)
    override fun macroCarbs(): String = pdfContext().getString(R.string.export_pdf_macro_carbs)
    override fun macroFat(): String = pdfContext().getString(R.string.export_pdf_macro_fat)

    override fun nutrientAvgValue(amountText: String, unit: String, reportedDays: Int): String {
        val raw = pdfContext().getString(R.string.export_pdf_nutrient_avg_value, amountText, unit, reportedDays)
        return if (isRtl) PdfBidiHelper.wrapLtrRuns(raw, "$amountText $unit") else raw
    }

    override fun daysOverMaxFormat(daysOverMax: Int, reportedDays: Int): String =
        pdfContext().getString(R.string.export_pdf_days_over_max_format, daysOverMax, reportedDays)

    override fun dateRangeTo(startText: String, endText: String): String {
        return if (isRtl) {
            pdfContext().getString(
                R.string.export_pdf_date_range_to,
                PdfBidiHelper.wrapLtrRun(startText),
                PdfBidiHelper.wrapLtrRun(endText)
            )
        } else {
            pdfContext().getString(R.string.export_pdf_date_range_to, startText, endText)
        }
    }

    override fun summaryRangeSubtitle(dateRangeText: String): String {
        val arg = if (isRtl) PdfBidiHelper.wrapRtlContext(dateRangeText) else dateRangeText
        return pdfContext().getString(R.string.export_pdf_summary_range_subtitle, arg)
    }

    override fun loggedDays(days: Int): String =
        pdfContext().getString(R.string.export_pdf_logged_days, days)

    override fun orphanEntriesWarning(count: Int): String =
        pdfContext().getString(R.string.export_pdf_orphan_entries_warning, count)

    override fun workoutSummaryLine(sessions: Int, sets: Int, volumeText: String): String {
        val arg = if (isRtl) PdfBidiHelper.wrapLtrRun(volumeText) else volumeText
        return pdfContext().getString(R.string.export_pdf_workout_summary_line, sessions, sets, arg)
    }

    override fun nutrientSubtitle(): String =
        pdfContext().getString(R.string.export_pdf_nutrient_subtitle)

    override fun muscleWindow7Day(startDateText: String, endDateText: String): String {
        return if (isRtl) {
            pdfContext().getString(
                R.string.export_pdf_7_day_window,
                PdfBidiHelper.wrapLtrRun(startDateText),
                PdfBidiHelper.wrapLtrRun(endDateText)
            )
        } else {
            pdfContext().getString(R.string.export_pdf_7_day_window, startDateText, endDateText)
        }
    }

    override fun unattributedSets(count: Int): String =
        pdfContext().getString(R.string.export_pdf_unattributed_sets, count)

    override fun dateRangePrefix(dateRangeText: String): String {
        val arg = if (isRtl) PdfBidiHelper.wrapRtlContext(dateRangeText) else dateRangeText
        return pdfContext().getString(R.string.export_pdf_date_range_prefix, arg)
    }

    override fun pageNumber(page: Int, total: Int): String =
        pdfContext().getString(R.string.export_pdf_report_page_number, page, total)

    override fun figureFront(): String = pdfContext().getString(R.string.export_pdf_figure_front)
    override fun figureBack(): String = pdfContext().getString(R.string.export_pdf_figure_back)
    override fun setsPerWeek(): String = pdfContext().getString(R.string.export_pdf_sets_per_week)
}
