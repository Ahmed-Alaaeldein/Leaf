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
import com.example.settings.data.ProfileSettings
import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.BmrFormula
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import com.example.settings.domain.WeightUnit
import com.example.settings.ui.ProfileEnergyViewModel
import com.example.ui.navigation.FoodDiaryNavArgs
import com.example.vitals.data.VitalsDayResult
import com.example.vitals.domain.BloodGlucoseReading
import com.example.vitals.domain.ProgressVitalsUiState
import com.example.vitals.domain.RawReadingsSummary
import com.example.vitals.domain.TemperatureReading
import com.example.vitals.domain.VitalsDaySummary
import com.example.vitals.domain.VitalsMetricType
import com.example.vitals.domain.buildProgressVitalsUiState
import com.example.weight.FakeWeightAppSettings
import com.example.weight.domain.WeightFormatter
import com.example.weight.domain.WeightValidationResult
import com.example.weight.domain.WeightValidator
import com.example.widget.domain.TodayWidgetBuilder
import com.example.workoutlog.domain.parseTolerantDecimal
import com.example.workoutlog.domain.validateSetInput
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

        // U+066C Arabic thousands separator is ALWAYS stripped
        assertEquals("1200", NumberInputNormalizer.normalize("١٬٢٠٠"))
        assertEquals(1200, NumberInputNormalizer.parseIntOrNull("١٬٢٠٠"))
        assertEquals(1200L, NumberInputNormalizer.parseLongOrNull("١٬٢٠٠"))
        assertEquals(1200.0, NumberInputNormalizer.parseDoubleOrNull("١٬٢٠٠")!!, 1e-9)
        assertEquals("1234.5", NumberInputNormalizer.normalize("١٬٢٣٤٫٥"))
        assertEquals(1234.5, NumberInputNormalizer.parseDoubleOrNull("١٬٢٣٤٫٥")!!, 1e-9)

        // U+060C Arabic comma ALWAYS maps to ASCII ',' ; ASCII ',' and '.' stay untouched
        assertEquals("70,5", NumberInputNormalizer.normalize("٧٠،٥"))
        assertEquals("1,200", NumberInputNormalizer.normalize("١،٢٠٠"))
        assertEquals("70,5", NumberInputNormalizer.normalize("70,5"))
        assertEquals("1,5", NumberInputNormalizer.normalize("1,5"))
        assertEquals("70.5", NumberInputNormalizer.normalize("70.5"))
    }

    @Test
    fun commaAcceptingAndRejectingSitesBehaveAsExpected() {
        // "٧٠٫٥" -> 70.5 everywhere
        assertEquals(70.5, NumberInputNormalizer.parseDoubleOrNull("٧٠٫٥")!!, 1e-9)
        assertEquals(WeightValidationResult.Valid(70.5), WeightValidator.validateWeightInput("٧٠٫٥", WeightUnit.KG))
        assertEquals(70.5, parseFlexibleDouble("٧٠٫٥")!!, 1e-9)
        assertEquals(70.5, parseTolerantDecimal("٧٠٫٥")!!, 1e-9)

        // Comma-accepting sites treat "٧٠،٥" and "70,5" identically as 70.5
        assertEquals(WeightValidationResult.Valid(70.5), WeightValidator.validateWeightInput("٧٠،٥", WeightUnit.KG))
        assertEquals(WeightValidationResult.Valid(70.5), WeightValidator.validateWeightInput("70,5", WeightUnit.KG))
        assertEquals(70.5, parseFlexibleDouble("٧٠،٥")!!, 1e-9)
        assertEquals(70.5, parseFlexibleDouble("70,5")!!, 1e-9)
        assertEquals(70.5, parseTolerantDecimal("٧٠،٥")!!, 1e-9)
        assertEquals(70.5, parseTolerantDecimal("70,5")!!, 1e-9)
        val planArabicComma = RoutineValidation.validatePlanInput(null, null, "٧٠،٥", null, WeightUnit.KG, null, true)
        val planAsciiComma = RoutineValidation.validatePlanInput(null, null, "70,5", null, WeightUnit.KG, null, true)
        assertEquals(70.5, planArabicComma.parsedWeightKg!!, 1e-9)
        assertEquals(planAsciiComma, planArabicComma)

        // Comma-rejecting sites reject "٧٠،٥", "70,5", and "1,5" (must NOT become 15)
        assertNull(NumberInputNormalizer.parseDoubleOrNull("٧٠،٥"))
        assertNull(NumberInputNormalizer.parseDoubleOrNull("70,5"))
        assertNull(NumberInputNormalizer.parseDoubleOrNull("1,5"))
        assertNull(NumberInputNormalizer.parseIntOrNull("1,5"))
        assertNull(NumberInputNormalizer.parseLongOrNull("1,5"))
        assertNull(FoodDiaryNavArgs.parseAmount("٧٠،٥"))
        assertNull(FoodDiaryNavArgs.parseAmount("70,5"))
        assertNull(FoodDiaryNavArgs.parseAmount("1,5"))

        val profileVm = ProfileEnergyViewModel(FakeWeightAppSettings())
        profileVm.onWeightChanged("٧٠،٥")
        assertNotNull(profileVm.uiState.value.weightErrorRes)
        profileVm.onWeightChanged("70,5")
        assertNotNull(profileVm.uiState.value.weightErrorRes)
        profileVm.onWeightChanged("1,5")
        assertNotNull(profileVm.uiState.value.weightErrorRes)
        profileVm.onWeightChanged("٧٠٫٥")
        assertNull(profileVm.uiState.value.weightErrorRes)
    }

    @Test
    fun arabicDigitsValidateAgeSetsRepsDuration() {
        val baseProfile = ProfileSettings(
            sex = Sex.MALE,
            ageYears = 30,
            heightCm = 175.0,
            weightKg = 75.0,
            bmrFormula = BmrFormula.MIFFLIN_ST_JEOR,
            activityLevel = ActivityLevel.MODERATELY_ACTIVE,
            goal = WeightGoal.MAINTAIN,
            weightUnit = WeightUnit.KG,
            heightUnit = HeightUnit.CM
        )

        // Age + heightFeet in ProfileEnergyViewModel
        val asciiProfileVm = ProfileEnergyViewModel(FakeWeightAppSettings(baseProfile))
        val arabicProfileVm = ProfileEnergyViewModel(FakeWeightAppSettings(baseProfile))
        asciiProfileVm.onAgeChanged("30")
        arabicProfileVm.onAgeChanged("٣٠")
        assertNull(arabicProfileVm.uiState.value.ageErrorRes)
        assertTrue(arabicProfileVm.uiState.value.isValid)
        assertEquals(asciiProfileVm.uiState.value.calculatedBmr!!, arabicProfileVm.uiState.value.calculatedBmr!!, 1e-6)
        assertEquals(asciiProfileVm.uiState.value.calculatedTarget!!, arabicProfileVm.uiState.value.calculatedTarget!!, 1e-6)

        asciiProfileVm.onAgeChanged("15")
        arabicProfileVm.onAgeChanged("١٥")
        assertEquals(asciiProfileVm.uiState.value.ageErrorRes, arabicProfileVm.uiState.value.ageErrorRes)
        assertNotNull(arabicProfileVm.uiState.value.ageErrorRes)

        // Comma-rejecting integer rejects both "30,5" and "٣٠،٥"
        asciiProfileVm.onAgeChanged("30,5")
        arabicProfileVm.onAgeChanged("٣٠،٥")
        assertEquals(asciiProfileVm.uiState.value.ageErrorRes, arabicProfileVm.uiState.value.ageErrorRes)
        assertNotNull(arabicProfileVm.uiState.value.ageErrorRes)

        // Sets, reps, duration in RoutineValidation
        val asciiPlan = RoutineValidation.validatePlanInput("3", "10", "60", "45", WeightUnit.KG, null, true)
        val arabicPlan = RoutineValidation.validatePlanInput("٣", "١٠", "٦٠", "٤٥", WeightUnit.KG, null, true)
        assertEquals(asciiPlan, arabicPlan)
        assertEquals(3, arabicPlan.parsedSets)
        assertEquals(10, arabicPlan.parsedReps)
        assertEquals(45, arabicPlan.parsedDurationSec)

        val asciiPlanErr = RoutineValidation.validatePlanInput("21", "1000", null, "86401", WeightUnit.KG, null, false)
        val arabicPlanErr = RoutineValidation.validatePlanInput("٢١", "١٠٠٠", null, "٨٦٤٠١", WeightUnit.KG, null, false)
        assertEquals(asciiPlanErr, arabicPlanErr)
        assertFalse(arabicPlanErr.isValid)

        // Reps, duration in WorkoutValidation
        val asciiSet = validateSetInput("62.5", "12", "90", WeightUnit.KG)
        val arabicSet = validateSetInput("٦٢٫٥", "١٢", "٩٠", WeightUnit.KG)
        assertEquals(asciiSet, arabicSet)
        assertEquals(12, arabicSet.parsedReps)
        assertEquals(90, arabicSet.parsedDurationSec)

        val asciiSetErr = validateSetInput(null, "1000", "86401", WeightUnit.KG)
        val arabicSetErr = validateSetInput(null, "١٠٠٠", "٨٦٤٠١", WeightUnit.KG)
        assertEquals(asciiSetErr, arabicSetErr)
        assertFalse(arabicSetErr.isValid)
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
        assertNull(NumberInputNormalizer.parseIntOrNull(""))
        assertNull(NumberInputNormalizer.parseIntOrNull("abc"))
        assertNull(NumberInputNormalizer.parseLongOrNull(""))
        assertNull(NumberInputNormalizer.parseLongOrNull("abc"))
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

    @Test
    fun regexValidationFollowsNormalizer() {
        assertEquals(WeightValidationResult.Valid(70.5), WeightValidator.validateWeightInput("٧٠٫٥", WeightUnit.KG))
        assertEquals(WeightValidationResult.Valid(70.55), WeightValidator.validateWeightInput("٧٠٫٥٥", WeightUnit.KG))
        assertTrue(WeightValidator.validateWeightInput("٧٠٫٥٥٥", WeightUnit.KG) is WeightValidationResult.Invalid)
        assertEquals(70.5, parseFlexibleDouble("٧٠٫٥")!!, 1e-9)
        assertEquals(0.5, parseFlexibleDouble("٫٥")!!, 1e-9)
        assertNull(parseFlexibleDouble("٧٠٫٥٫١"))
    }
}
