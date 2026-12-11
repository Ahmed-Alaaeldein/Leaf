package com.example.export.domain

import com.example.settings.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM verification for Phase 44A Part 7A/7B:
 * 1. PdfLocaleResolver 2x2 matrix + AppLanguage.SYSTEM resolution.
 * 2. Character-for-character identity between the old hardcoded English PDF strings,
 *    the migrated values/strings.xml entries, and EnglishPdfStringProvider.
 * 3. Ensuring the 49 translatable PDF report keys are placed in values-ar/pdf_report_strings.xml
 *    while the 2 no-letter headers (% and #) stay omitted per skip list.
 */
class ArabicPdfLocaleAndStringsTest {

    @Test
    fun resolveLanguageEnforceAppLanguageAndDeveloperSwitchRule() {
        // 2x2 explicit resolved tags
        assertEquals(PdfLanguage.EN, PdfLocaleResolver.resolveLanguage("en", arabicPdfEnabled = false))
        assertEquals(PdfLanguage.EN, PdfLocaleResolver.resolveLanguage("en", arabicPdfEnabled = true))
        assertEquals(PdfLanguage.EN, PdfLocaleResolver.resolveLanguage("ar", arabicPdfEnabled = false))
        assertEquals(PdfLanguage.AR, PdfLocaleResolver.resolveLanguage("ar", arabicPdfEnabled = true))
        assertEquals(PdfLanguage.AR, PdfLocaleResolver.resolveLanguage("AR", arabicPdfEnabled = true))

        // AppLanguage + systemLocale matrix
        assertEquals(
            PdfLanguage.EN,
            PdfLocaleResolver.resolveLanguage(AppLanguage.ENGLISH, Locale.forLanguageTag("ar-EG"), arabicPdfEnabled = true)
        )
        assertEquals(
            PdfLanguage.EN,
            PdfLocaleResolver.resolveLanguage(AppLanguage.ARABIC, Locale.ENGLISH, arabicPdfEnabled = false)
        )
        assertEquals(
            PdfLanguage.AR,
            PdfLocaleResolver.resolveLanguage(AppLanguage.ARABIC, Locale.ENGLISH, arabicPdfEnabled = true)
        )
        assertEquals(
            PdfLanguage.EN,
            PdfLocaleResolver.resolveLanguage(AppLanguage.SYSTEM, Locale.forLanguageTag("ar-SA"), arabicPdfEnabled = false)
        )
        assertEquals(
            PdfLanguage.AR,
            PdfLocaleResolver.resolveLanguage(AppLanguage.SYSTEM, Locale.forLanguageTag("ar-SA"), arabicPdfEnabled = true)
        )
        assertEquals(
            PdfLanguage.EN,
            PdfLocaleResolver.resolveLanguage(AppLanguage.SYSTEM, Locale.forLanguageTag("fr-FR"), arabicPdfEnabled = true)
        )
    }

    @Test
    fun arabicPdfLocalePinsLatinNumerals() {
        assertEquals("ar", PdfLocaleResolver.ARABIC_PDF_LOCALE.language)
        assertEquals("latn", PdfLocaleResolver.ARABIC_PDF_LOCALE.getUnicodeLocaleType("nu"))
        assertEquals("5 تمارين", String.format(PdfLocaleResolver.ARABIC_PDF_LOCALE, "%d تمارين", 5))
    }

    @Test
    fun migratedPdfStringsInValuesXmlMatchOldEnglishHardcodedLiteralsExactly() {
        val enStrings = loadStringsXml("values/strings.xml")

        val expectedOldEnglishByKey = linkedMapOf(
            "export_pdf_report_title" to "Fitness & Nutrition Report",
            "export_pdf_app_name_footer" to "Workout & Fitness",
            "export_pdf_section_summary" to "Summary",
            "export_pdf_section_nutrition_summary" to "Nutrition Summary",
            "export_pdf_section_workout_summary" to "Workout Summary",
            "export_pdf_section_nutrient_averages" to "Daily Nutrient Averages",
            "export_pdf_section_top_exercises" to "Workouts & Top Exercises",
            "export_pdf_section_muscle_volume" to "Muscle Volume",
            "export_pdf_section_observations" to "Observations",
            "export_pdf_no_data_in_range" to "No data in this range.",
            "export_pdf_no_nutrition_data" to "Nutrition: No data in this range.",
            "export_pdf_no_workout_data" to "Workouts: No data in this range.",
            "export_pdf_no_reportable_nutrients" to "No reportable nutrient data in this range.",
            "export_pdf_no_muscle_sets_window" to "No sets logged in this 7-day window.",
            "export_pdf_supplement_note" to "Totals include supplements; supplement-only upper limits are checked separately on the Day Report.",
            "export_pdf_muscle_heuristic_label" to "Heuristic, not clinical",
            "export_pdf_flag_over_max" to "Over max",
            "export_pdf_flag_above_cdrr" to "Above CDRR",
            "export_pdf_header_metric" to "Metric",
            "export_pdf_header_daily_avg" to "Daily Avg",
            "export_pdf_header_target" to "Target",
            "export_pdf_header_percent" to "%",
            "export_pdf_header_nutrient" to "Nutrient",
            "export_pdf_header_days_over_max" to "Days over max",
            "export_pdf_header_flag" to "Flag",
            "export_pdf_header_number_sign" to "#",
            "export_pdf_header_exercise" to "Exercise",
            "export_pdf_header_sessions" to "Sessions",
            "export_pdf_header_sets" to "Sets",
            "export_pdf_header_volume" to "Volume",
            "export_pdf_header_muscle_region" to "Muscle Region",
            "export_pdf_header_weighted_sets" to "Weighted Sets",
            "export_pdf_header_band" to "Band",
            "export_pdf_macro_calories" to "Calories",
            "export_pdf_macro_protein" to "Protein",
            "export_pdf_macro_carbs" to "Carbs",
            "export_pdf_macro_fat" to "Fat",
            "export_pdf_nutrient_avg_value" to "%1\$s %2\$s (%3\$d d)",
            "export_pdf_days_over_max_format" to "%1\$d of %2\$d days",
            "export_pdf_date_range_to" to "%1\$s to %2\$s",
            "export_pdf_summary_range_subtitle" to "Range: %1\$s",
            "export_pdf_logged_days" to "%1\$d logged days",
            "export_pdf_orphan_entries_warning" to "%1\$d logged entries reference deleted foods and were excluded from nutrition averages.",
            "export_pdf_workout_summary_line" to "%1\$d sessions · %2\$d sets · %3\$s",
            "export_pdf_nutrient_subtitle" to "Daily average per reporting day across logged days",
            "export_pdf_7_day_window" to "7-Day Window (%1\$s to %2\$s)",
            "export_pdf_unattributed_sets" to "%1\$d unattributed sets",
            "export_pdf_date_range_prefix" to "Date range: %1\$s",
            "export_pdf_report_page_number" to "Page %1\$d of %2\$d",
            "export_pdf_figure_front" to "Front",
            "export_pdf_figure_back" to "Back",
            "export_pdf_sets_per_week" to "Sets/wk:"
        )

        assertEquals(52, expectedOldEnglishByKey.size)
        for ((key, expected) in expectedOldEnglishByKey) {
            assertTrue("Missing key '$key' in values/strings.xml", key in enStrings)
            assertEquals("Mismatch for key '$key'", expected, enStrings[key])
        }

        assertEquals("The PDF report is exported in English.", enStrings["export_pdf_english_only_note"])
        assertEquals("Arabic PDF (experimental)", enStrings["developer_setting_arabic_pdf"])
        assertEquals(
            "Export PDF report in Arabic and RTL layout when app language is Arabic.",
            enStrings["developer_setting_arabic_pdf_desc"]
        )
    }

    @Test
    fun englishPdfStringProviderMatchesOldHardcodedLiteralsExactly() {
        val p = EnglishPdfStringProvider
        assertEquals(PdfReportConstants.REPORT_TITLE, p.reportTitle())
        assertEquals(PdfReportConstants.APP_NAME_FOOTER, p.appNameFooter())
        assertEquals(PdfReportConstants.SECTION_SUMMARY, p.sectionSummary())
        assertEquals(PdfReportConstants.SECTION_NUTRITION_SUMMARY, p.sectionNutritionSummary())
        assertEquals(PdfReportConstants.SECTION_WORKOUT_SUMMARY, p.sectionWorkoutSummary())
        assertEquals(PdfReportConstants.SECTION_NUTRIENT_AVERAGES, p.sectionNutrientAverages())
        assertEquals(PdfReportConstants.SECTION_TOP_EXERCISES, p.sectionTopExercises())
        assertEquals(PdfReportConstants.SECTION_MUSCLE_VOLUME, p.sectionMuscleVolume())
        assertEquals(PdfReportConstants.NO_DATA_IN_RANGE, p.noDataInRange())
        assertEquals(PdfReportConstants.NO_NUTRITION_DATA, p.noNutritionData())
        assertEquals(PdfReportConstants.NO_WORKOUT_DATA, p.noWorkoutData())
        assertEquals(PdfReportConstants.NO_REPORTABLE_NUTRIENTS, p.noReportableNutrients())
        assertEquals(PdfReportConstants.NO_MUSCLE_SETS_WINDOW, p.noMuscleSetsWindow())
        assertEquals(PdfReportConstants.SUPPLEMENT_NOTE, p.supplementNote())
        assertEquals(PdfReportConstants.MUSCLE_HEURISTIC_LABEL, p.muscleHeuristicLabel())
        assertEquals(PdfReportConstants.FLAG_OVER_MAX, p.flagOverMax())
        assertEquals(PdfReportConstants.FLAG_ABOVE_CDRR, p.flagAboveCdrr())

        assertEquals(
            PdfReportConstants.MACRO_SUMMARY_HEADERS,
            listOf(p.headerMetric(), p.headerDailyAvg(), p.headerTarget(), p.headerPercent())
        )
        assertEquals(
            PdfReportConstants.NUTRIENT_TABLE_HEADERS,
            listOf(
                p.headerNutrient(),
                p.headerDailyAvg(),
                p.headerTarget(),
                p.headerPercent(),
                p.headerDaysOverMax(),
                p.headerFlag()
            )
        )
        assertEquals(
            PdfReportConstants.EXERCISE_TABLE_HEADERS,
            listOf(p.headerNumberSign(), p.headerExercise(), p.headerSessions(), p.headerSets(), p.headerVolume())
        )
        assertEquals(
            PdfReportConstants.MUSCLE_TABLE_HEADERS,
            listOf(p.headerMuscleRegion(), p.headerWeightedSets(), p.headerBand())
        )

        assertEquals("Calories", p.macroCalories())
        assertEquals("Protein", p.macroProtein())
        assertEquals("Carbs", p.macroCarbs())
        assertEquals("Fat", p.macroFat())

        assertEquals("95.0 mg (2 d)", p.nutrientAvgValue("95.0", "mg", 2))
        assertEquals("1 of 2 days", p.daysOverMaxFormat(1, 2))
        assertEquals("1 of 2 days", p.formatDaysOverMax(1, 2, hasMax = true))
        assertEquals("", p.formatDaysOverMax(1, 2, hasMax = false))
        assertEquals("2026-03-01 to 2026-03-07", p.dateRangeTo("2026-03-01", "2026-03-07"))
        assertEquals("Range: 2026-03-01 to 2026-03-07", p.summaryRangeSubtitle("2026-03-01 to 2026-03-07"))
        assertEquals("5 logged days", p.loggedDays(5))
        assertEquals(
            "3 logged entries reference deleted foods and were excluded from nutrition averages.",
            p.orphanEntriesWarning(3)
        )
        assertEquals("4 sessions · 18 sets · 1200 kg", p.workoutSummaryLine(4, 18, "1200 kg"))
        assertEquals("Daily average per reporting day across logged days", p.nutrientSubtitle())
        assertEquals("7-Day Window (2026-03-01 to 2026-03-07)", p.muscleWindow7Day("2026-03-01", "2026-03-07"))
        assertEquals("2 unattributed sets", p.unattributedSets(2))
        assertEquals("Date range: 2026-03-01 to 2026-03-07", p.dateRangePrefix("2026-03-01 to 2026-03-07"))
        assertEquals("Page 1 of 4", p.pageNumber(1, 4))
        assertEquals("Front", p.figureFront())
        assertEquals("Back", p.figureBack())
        assertEquals("Sets/wk:", p.setsPerWeek())
    }

    @Test
    fun pdfReportKeysAreTranslatedInValuesArAndNoLetterHeadersAreOmitted() {
        val arStrings = loadStringsXml("values-ar/strings.xml")
        val arPdfReport = loadStringsXml("values-ar/pdf_report_strings.xml")
        val arPdfObs = loadStringsXml("values-ar/pdf_observations.xml")
        val arAll = arStrings.keys + arPdfReport.keys + arPdfObs.keys

        // UI / pre-existing keys are in values-ar/strings.xml:
        assertTrue("export_pdf_section_observations" in arStrings)
        assertTrue("export_pdf_english_only_note" in arStrings)
        assertTrue("developer_setting_arabic_pdf" in arStrings)
        assertTrue("developer_setting_arabic_pdf_desc" in arStrings)

        // All 49 translatable report keys are now in values-ar/pdf_report_strings.xml:
        val translatedPdfReportKeys = listOf(
            "export_pdf_report_title",
            "export_pdf_app_name_footer",
            "export_pdf_section_summary",
            "export_pdf_section_nutrition_summary",
            "export_pdf_section_workout_summary",
            "export_pdf_section_nutrient_averages",
            "export_pdf_section_top_exercises",
            "export_pdf_section_muscle_volume",
            "export_pdf_no_data_in_range",
            "export_pdf_no_nutrition_data",
            "export_pdf_no_workout_data",
            "export_pdf_no_reportable_nutrients",
            "export_pdf_no_muscle_sets_window",
            "export_pdf_supplement_note",
            "export_pdf_muscle_heuristic_label",
            "export_pdf_flag_over_max",
            "export_pdf_flag_above_cdrr",
            "export_pdf_header_metric",
            "export_pdf_header_daily_avg",
            "export_pdf_header_target",
            "export_pdf_header_nutrient",
            "export_pdf_header_days_over_max",
            "export_pdf_header_flag",
            "export_pdf_header_exercise",
            "export_pdf_header_sessions",
            "export_pdf_header_sets",
            "export_pdf_header_volume",
            "export_pdf_header_muscle_region",
            "export_pdf_header_weighted_sets",
            "export_pdf_header_band",
            "export_pdf_macro_calories",
            "export_pdf_macro_protein",
            "export_pdf_macro_carbs",
            "export_pdf_macro_fat",
            "export_pdf_nutrient_avg_value",
            "export_pdf_days_over_max_format",
            "export_pdf_date_range_to",
            "export_pdf_summary_range_subtitle",
            "export_pdf_logged_days",
            "export_pdf_orphan_entries_warning",
            "export_pdf_workout_summary_line",
            "export_pdf_nutrient_subtitle",
            "export_pdf_7_day_window",
            "export_pdf_unattributed_sets",
            "export_pdf_date_range_prefix",
            "export_pdf_report_page_number",
            "export_pdf_figure_front",
            "export_pdf_figure_back",
            "export_pdf_sets_per_week"
        )
        assertEquals(49, translatedPdfReportKeys.size)
        assertEquals(49, arPdfReport.size)
        for (key in translatedPdfReportKeys) {
            assertTrue("Missing key '$key' in values-ar/pdf_report_strings.xml", key in arPdfReport)
        }

        // No-letter headers stay omitted in values-ar/:
        assertFalse("export_pdf_header_percent" in arAll)
        assertFalse("export_pdf_header_number_sign" in arAll)
    }

    private fun loadStringsXml(relPath: String): Map<String, String> {
        val file = resolveResFile(relPath)
        assertTrue("Missing ${file.path}", file.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            map[name] = el.textContent ?: ""
        }
        return map
    }

    private fun resolveResFile(relativePath: String): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(userDir, "app/src/main/res/$relativePath"),
            File(userDir, "src/main/res/$relativePath"),
            File(userDir.parentFile ?: userDir, "app/src/main/res/$relativePath")
        )
        return candidates.firstOrNull { it.isFile }
            ?: File(userDir, "app/src/main/res/$relativePath")
    }
}
