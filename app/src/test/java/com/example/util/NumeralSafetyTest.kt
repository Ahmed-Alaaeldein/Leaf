package com.example.util

import com.example.activityextras.domain.formatActivitySessionTime
import com.example.activityextras.domain.formatDistanceValue
import com.example.activityextras.domain.formatTotalCaloriesValue
import com.example.customfoods.ui.parseFlexibleDouble
import com.example.healthconnect.domain.formatActiveCaloriesNumber
import com.example.healthconnect.domain.formatStepsCount
import com.example.healthconnect.domain.formatUpdatedTime
import com.example.routines.domain.RoutineValidation
import com.example.settings.data.DistanceUnit
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.domain.WeightUnit
import com.example.vitals.data.VitalsDayResult
import com.example.vitals.domain.BloodGlucoseReading
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.RawReadingsSummary
import com.example.vitals.domain.TemperatureReading
import com.example.vitals.domain.VitalsDaySummary
import com.example.vitals.domain.VitalsMetricType
import com.example.vitals.domain.buildProgressVitalsUiState
import com.example.weight.domain.WeightFormatter
import com.example.weight.domain.WeightValidationResult
import com.example.weight.domain.WeightValidator
import com.example.widget.domain.TodayWidgetBuilder
import com.example.workoutlog.domain.parseTolerantDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.FormatStyle
import java.util.Locale

class NumeralSafetyTest {

    private fun hasNonLatinDigitsOrArabicDecimal(text: String): Boolean =
        text.any { ch ->
            ch in '\u0660'..'\u0669' ||
                ch in '\u06F0'..'\u06F9' ||
                ch == '\u066B' ||
                ch == '\u066C'
        }

    @Test
    fun normalizeConvertsArabicIndicDigitsAndDecimal() {
        assertEquals("0123456789", NumberInputNormalizer.normalize("٠١٢٣٤٥٦٧٨٩"))
        assertEquals("70.5", NumberInputNormalizer.normalize("٧٠٫٥"))
        assertEquals(70.5, NumberInputNormalizer.parseDoubleOrNull("٧٠٫٥")!!, 1e-9)
        assertEquals(70.5f, NumberInputNormalizer.parseFloatOrNull("٧٠٫٥")!!, 1e-5f)
    }

    @Test
    fun normalizeConvertsExtendedArabicIndicDigits() {
        assertEquals("0123456789", NumberInputNormalizer.normalize("۰۱۲۳۴۵۶۷۸۹"))
        assertEquals("70.5", NumberInputNormalizer.normalize("۷۰٫۵"))
        assertEquals(70.5, NumberInputNormalizer.parseDoubleOrNull("۷۰٫۵")!!, 1e-9)
    }

    @Test
    fun normalizeConvertsFullwidthDigitsAndTrimsSpaces() {
        assertEquals("0123456789", NumberInputNormalizer.normalize("０１２３４５６７８９"))
        assertEquals("70.5", NumberInputNormalizer.normalize("  \u00A0７０.５\t "))
        assertEquals(70.5, NumberInputNormalizer.parseDoubleOrNull("  ７０.５  ")!!, 1e-9)
    }

    @Test
    fun normalizeHandlesMixedDigitsAndCommaRules() {
        assertEquals("12.34", NumberInputNormalizer.normalize("1٢٫3٤"))
        assertEquals(12.34, NumberInputNormalizer.parseDoubleOrNull("1٢٫3٤")!!, 1e-9)

        // Grouping separators stripped by default for non-comma parsers
        assertEquals("1234.5", NumberInputNormalizer.normalize("١٬٢٣٤٫٥", preserveCommaAsDecimal = false))
        assertEquals("1234.5", NumberInputNormalizer.normalize("١،٢٣٤٫٥", preserveCommaAsDecimal = false))
        assertEquals(1234.5, NumberInputNormalizer.parseDoubleOrNull("١٬٢٣٤٫٥")!!, 1e-9)

        // Converted to ',' when caller already handles ',' as decimal separator
        assertEquals("70,5", NumberInputNormalizer.normalize("٧٠،٥", preserveCommaAsDecimal = true))
        assertEquals("70,5", NumberInputNormalizer.normalize("٧٠٬٥", preserveCommaAsDecimal = true))
    }

    @Test
    fun normalizePreservesEmptyAndGarbageSafely() {
        assertEquals("", NumberInputNormalizer.normalize(""))
        assertEquals("", NumberInputNormalizer.normalize("   \u00A0 "))
        assertEquals("abc", NumberInputNormalizer.normalize("abc"))
        assertEquals("--", NumberInputNormalizer.normalize("--"))
        assertEquals("not-a-number!", NumberInputNormalizer.normalize(" not-a-number! "))
        assertNull(NumberInputNormalizer.parseDoubleOrNull(""))
        assertNull(NumberInputNormalizer.parseDoubleOrNull("   "))
        assertNull(NumberInputNormalizer.parseDoubleOrNull("abc"))
        assertNull(NumberInputNormalizer.parseFloatOrNull("abc"))
    }

    @Test
    fun inputParsersAcceptArabicDigitsUnderArabicLocale() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale("ar", "EG"))
        try {
            val weightRes = WeightValidator.validateWeightInput("٧٠٫٥", WeightUnit.KG)
            assertEquals(WeightValidationResult.Valid(70.5), weightRes)

            val weightArabicComma = WeightValidator.validateWeightInput("٧٠،٥", WeightUnit.KG)
            assertEquals(WeightValidationResult.Valid(70.5), weightArabicComma)

            assertEquals(12.5, parseFlexibleDouble("١٢٫٥")!!, 1e-9)
            assertEquals(12.5, parseFlexibleDouble("١٢،٥")!!, 1e-9)
            assertEquals(62.5, parseTolerantDecimal("٦٢٫٥")!!, 1e-9)
            assertEquals(62.5, parseTolerantDecimal("٦٢،٥")!!, 1e-9)

            val routineRes = RoutineValidation.validatePlanInput(
                setsText = "3",
                repsText = "10",
                weightText = "٨٠٫٥",
                durationText = null,
                unit = WeightUnit.KG,
                originalWeightKg = null,
                isWeightTouched = true
            )
            assertTrue(routineRes.isValid)
            assertEquals(80.5, routineRes.parsedWeightKg!!, 1e-9)
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun outputFormattersEmitLatinDigitsInArabicLocales() {
        val prev = Locale.getDefault()
        val testLocales = listOf(Locale("ar"), Locale("ar", "EG"))
        val sampleInstant = Instant.parse("2026-12-09T14:35:00Z")
        val sampleDate = LocalDate.of(2026, 12, 9)

        try {
            for (loc in testLocales) {
                Locale.setDefault(loc)

                val w = WeightFormatter.formatWeightNumber(70.5, WeightUnit.KG, loc)
                val delta = WeightFormatter.formatSignedDeltaNumber(-1.2, WeightUnit.KG, loc)
                val edit = WeightFormatter.formatForEditInput(70.5, WeightUnit.KG, loc)
                val dist = formatDistanceValue(5250.0, DistanceUnit.KILOMETERS, loc)
                val actKcal = formatTotalCaloriesValue(412.0, loc)
                val sessionTime24 = formatActivitySessionTime(sampleInstant, is24Hour = true, ZoneOffset.UTC, loc)
                val sessionTime12 = formatActivitySessionTime(sampleInstant, is24Hour = false, ZoneOffset.UTC, loc)
                val steps = formatStepsCount(8432L, loc)
                val hcKcal = formatActiveCaloriesNumber(416.0, loc)
                val hcTime = formatUpdatedTime(sampleInstant, ZoneOffset.UTC, loc)
                val widgetInt = TodayWidgetBuilder.formatInt(2150, loc)
                val pinnedNum = PinnedLocaleFormatters.formatNumber("%,.1f", 1234.5)
                val pinnedInt = PinnedLocaleFormatters.formatInteger(9876)
                val dateShort = PinnedLocaleFormatters.localizedDate(FormatStyle.SHORT, loc).format(sampleDate)
                val datePat = PinnedLocaleFormatters.dateOfPattern("EEE, MMM d, yyyy", loc).format(sampleDate)
                val dateTimeFull = PinnedLocaleFormatters.localizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT, loc)
                    .withZone(ZoneOffset.UTC)
                    .format(sampleInstant)

                val vitals = buildProgressVitalsUiState(
                    result = VitalsDayResult.Loaded(
                        summary = VitalsDaySummary(
                            bodyTemperature = RawReadingsSummary(
                                readings = listOf(TemperatureReading(sampleInstant, 36.7, "app")),
                                sourcePackage = "app",
                                multipleSources = false,
                                totalCount = 1
                            ),
                            bloodGlucose = RawReadingsSummary(
                                readings = listOf(BloodGlucoseReading(sampleInstant, 98.0, "app")),
                                sourcePackage = "app",
                                multipleSources = false,
                                totalCount = 1
                            )
                        ),
                        grantedMetrics = setOf(
                            VitalsMetricType.BODY_TEMPERATURE,
                            VitalsMetricType.BLOOD_GLUCOSE
                        ),
                        missingMetrics = emptySet(),
                        readAt = sampleInstant
                    ),
                    selectedEpochDay = sampleDate.toEpochDay(),
                    todayEpochDay = sampleDate.toEpochDay(),
                    tempUnit = VitalsTempUnit.CELSIUS,
                    glucoseUnit = VitalsGlucoseUnit.MG_DL,
                    zoneId = ZoneOffset.UTC,
                    locale = loc
                ) as ProgressVitalsUiState.Content

                val outputs = listOf(
                    w, delta, edit, dist, actKcal, sessionTime24, sessionTime12,
                    steps, hcKcal, hcTime, widgetInt, pinnedNum, pinnedInt,
                    dateShort, datePat, dateTimeFull,
                    vitals.bodyTemperature!!.readings.first().valueFormatted,
                    vitals.bloodGlucose!!.readings.first().valueFormatted
                )

                assertEquals("70.5", w)
                assertEquals("\u22121.2", delta)
                assertEquals("70.5", edit)
                assertEquals("5.25", dist)
                assertEquals("412", actKcal)
                assertEquals("14:35", sessionTime24)
                assertEquals("8,432", steps)
                assertEquals("416", hcKcal)
                assertEquals("14:35", hcTime)
                assertEquals("2,150", widgetInt)
                assertEquals("1,234.5", pinnedNum)
                assertEquals("9,876", pinnedInt)
                assertEquals("36.7", vitals.bodyTemperature!!.readings.first().valueFormatted)
                assertEquals("98", vitals.bloodGlucose!!.readings.first().valueFormatted)

                for (out in outputs) {
                    assertFalse("Non-Latin digit or Arabic decimal in '$out' under $loc", hasNonLatinDigitsOrArabicDecimal(out))
                    assertNotNull(out)
                }
                assertTrue("Date '$datePat' should contain Latin 2026 and 9", datePat.contains("2026") && datePat.contains("9"))
            }
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun outputFormattersKeepEnglishByteIdentical() {
        val sampleInstant = Instant.parse("2026-12-09T14:35:00Z")
        val sampleDate = LocalDate.of(2026, 12, 9)
        assertEquals("70.5", WeightFormatter.formatWeightNumber(70.5, WeightUnit.KG, Locale.US))
        assertEquals("+1.2", WeightFormatter.formatSignedDeltaNumber(1.2, WeightUnit.KG, Locale.US))
        assertEquals("70.5", WeightFormatter.formatForEditInput(70.5, WeightUnit.KG, Locale.US))
        assertEquals("5.00", formatDistanceValue(5000.0, DistanceUnit.KILOMETERS, Locale.US))
        assertEquals("8,432", formatStepsCount(8432L, Locale.US))
        assertEquals("14:35", formatUpdatedTime(sampleInstant, ZoneOffset.UTC, Locale.US))
        assertEquals("2,150", TodayWidgetBuilder.formatInt(2150, Locale.US))
        assertEquals("Wed, Dec 9, 2026", PinnedLocaleFormatters.dateOfPattern("EEE, MMM d, yyyy", Locale.US).format(sampleDate))
    }
}
