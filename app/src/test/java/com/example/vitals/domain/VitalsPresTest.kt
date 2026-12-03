package com.example.vitals.domain

import com.example.settings.data.VitalsGlucoseUnit
import com.example.settings.data.VitalsTempUnit
import com.example.vitals.data.VitalsDayResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class VitalsPresTest {

    private val t1 = Instant.parse("2026-06-15T06:30:00Z")
    private val t2 = Instant.parse("2026-06-15T12:00:00Z")
    private val t3 = Instant.parse("2026-06-15T15:00:00Z")
    private val t4 = Instant.parse("2026-06-15T18:00:00Z")

    @Test
    fun celsiusAndFahrenheitConversionFormatsCorrectly() {
        val tempSummary = RawReadingsSummary(
            readings = listOf(TemperatureReading(t1, 37.0, "com.withings.wiscale2")),
            sourcePackage = "com.withings.wiscale2",
            multipleSources = false,
            totalCount = 1
        )
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(bodyTemperature = tempSummary),
            grantedMetrics = setOf(VitalsMetricType.BODY_TEMPERATURE),
            missingMetrics = emptySet(),
            readAt = t2
        )

        val celsiusUi = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content
        assertEquals("37.0", celsiusUi.bodyTemperature?.readings?.first()?.valueFormatted)
        assertEquals(VitalsTempUnit.CELSIUS, celsiusUi.bodyTemperature?.readings?.first()?.unit)

        val fahrenheitUi = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.FAHRENHEIT,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content
        assertEquals("98.6", fahrenheitUi.bodyTemperature?.readings?.first()?.valueFormatted)
        assertEquals(VitalsTempUnit.FAHRENHEIT, fahrenheitUi.bodyTemperature?.readings?.first()?.unit)
    }

    @Test
    fun glucoseMgDlAndMmolConversionFormatsCorrectly() {
        val glucoseSummary = RawReadingsSummary(
            readings = listOf(BloodGlucoseReading(t1, 108.0, "com.google.android.apps.healthdata")),
            sourcePackage = "com.google.android.apps.healthdata",
            multipleSources = false,
            totalCount = 1
        )
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(bloodGlucose = glucoseSummary),
            grantedMetrics = setOf(VitalsMetricType.BLOOD_GLUCOSE),
            missingMetrics = emptySet(),
            readAt = t2
        )

        val mgUi = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content
        assertEquals("108", mgUi.bloodGlucose?.readings?.first()?.valueFormatted)

        val mmolUi = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MMOL_L,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content
        assertEquals("6.0", mmolUi.bloodGlucose?.readings?.first()?.valueFormatted)
    }

    @Test
    fun rawReadingsCappedAtThreeNewestFirst() {
        val bpSummary = RawReadingsSummary(
            readings = listOf(
                BloodPressureReading(t4, 124.0, 82.0, "com.withings.wiscale2"),
                BloodPressureReading(t3, 121.0, 80.0, "com.withings.wiscale2"),
                BloodPressureReading(t2, 118.0, 78.0, "com.withings.wiscale2"),
                BloodPressureReading(t1, 115.0, 75.0, "com.withings.wiscale2")
            ),
            sourcePackage = "com.withings.wiscale2",
            multipleSources = false,
            totalCount = 5
        )
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(bloodPressure = bpSummary),
            grantedMetrics = setOf(VitalsMetricType.BLOOD_PRESSURE),
            missingMetrics = emptySet(),
            readAt = t4
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        val bp = ui.bloodPressure!!
        assertEquals(MAX_DISPLAYED_RAW_READINGS, bp.readings.size)
        assertEquals(124, bp.readings[0].systolicMmHg)
        assertEquals(118, bp.readings[2].systolicMmHg)
        assertEquals(2, bp.extraNotShownCount)
    }

    @Test
    fun loadedWithEmptySummariesMapsToNoData() {
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(),
            grantedMetrics = VitalsMetricType.entries.toSet(),
            missingMetrics = emptySet(),
            readAt = t2
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        assertFalse(ui.hasAnyMetricData)
        assertTrue(ui.missingMetrics.isEmpty())
        assertFalse(ui.hasFailedMetrics)
    }

    @Test
    fun partialMissingAndFailedLinesPreserveLoaded() {
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(
                heartRate = HeartRateSummary(64L, t2, 52L, 128L, 71L, 120L, "com.mi.health", false, false)
            ),
            grantedMetrics = setOf(VitalsMetricType.HEART_RATE),
            missingMetrics = setOf(VitalsMetricType.SLEEP, VitalsMetricType.BLOOD_PRESSURE),
            failedMetrics = setOf(VitalsMetricType.BLOOD_PRESSURE),
            readAt = t2
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        assertNotNull(ui.heartRate)
        assertTrue(ui.hasFailedMetrics)
        assertEquals(listOf(VitalsMetricType.SLEEP), ui.missingMetrics)
    }

    @Test
    fun noDataWithAllGrantedShowsSimpleEmptyState() {
        val result = VitalsDayResult.NoData(
            grantedMetrics = VitalsMetricType.entries.toSet(),
            missingMetrics = emptySet(),
            failedMetrics = emptySet(),
            readAt = t2
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        assertFalse(ui.hasAnyMetricData)
        assertTrue(ui.missingMetrics.isEmpty())
        assertFalse(ui.hasFailedMetrics)
    }

    @Test
    fun sparseSummaryOmitsEmptyMetricsWithNoDashes() {
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(
                oxygenSaturation = ScalarMetricSummary(98.0, t1, 95.0, 99.0, 97.5, 4, "com.mi.health", false)
            ),
            grantedMetrics = setOf(VitalsMetricType.OXYGEN_SATURATION),
            missingMetrics = emptySet(),
            readAt = t2
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        assertTrue(ui.hasAnyMetricData)
        assertNotNull(ui.oxygenSaturation)
        assertNull(ui.sleep)
        assertNull(ui.heartRate)
        assertNull(ui.restingHeartRate)
        assertNull(ui.hrv)
        assertNull(ui.respiratoryRate)
        assertNull(ui.bodyTemperature)
        assertNull(ui.bloodPressure)
        assertNull(ui.bloodGlucose)
    }

    @Test
    fun knownPackageNamesMapToFriendlyAppLabels() {
        assertEquals("Google Fit", friendlyVitalsSourceLabel("com.google.android.apps.fitness"))
        assertEquals("Samsung Health", friendlyVitalsSourceLabel("com.sec.android.app.shealth"))
        assertEquals("Fitbit", friendlyVitalsSourceLabel("com.fitbit.FitbitMobile"))
        assertEquals("Garmin Connect", friendlyVitalsSourceLabel("com.garmin.android.apps.connectmobile"))
        assertEquals("Oura", friendlyVitalsSourceLabel("com.ouraring.oura"))
        assertEquals("Withings", friendlyVitalsSourceLabel("com.withings.wiscale2"))
        assertEquals("Mi Fitness", friendlyVitalsSourceLabel("com.mi.health"))
        assertEquals("Mi Fitness", friendlyVitalsSourceLabel("com.xiaomi.wearable"))
        assertEquals("Zepp", friendlyVitalsSourceLabel("com.huami.watch.hmwatchmanager"))
        assertEquals("Health Connect", friendlyVitalsSourceLabel("com.google.android.apps.healthdata"))
    }

    @Test
    fun unknownPackageFallsBackToRawPackageName() {
        assertEquals("com.vendor.sleepband", friendlyVitalsSourceLabel("com.vendor.sleepband"))
        assertEquals("", friendlyVitalsSourceLabel("   "))
    }

    @Test
    fun multipleSourcesFlagProducesSeveralAppsNote() {
        val result = VitalsDayResult.Loaded(
            summary = VitalsDaySummary(
                sleep = SleepSummary(
                    totalAsleepMinutes = 420L,
                    lightMinutes = 240L,
                    deepMinutes = 90L,
                    remMinutes = 90L,
                    awakeMinutes = 15L,
                    hasStageBreakdown = true,
                    bedtime = Instant.parse("2026-06-14T23:00:00Z"),
                    wakeTime = t1,
                    sessionCount = 1,
                    sourcePackage = "com.mi.health",
                    multipleSources = true
                )
            ),
            grantedMetrics = setOf(VitalsMetricType.SLEEP),
            missingMetrics = emptySet(),
            readAt = t2
        )

        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content

        assertEquals("Mi Fitness", ui.sleep?.sourceLabel)
        assertTrue(ui.sleep?.multipleSources == true)
    }

    @Test
    fun sleepBarDistributionGuardsZeroNanAndOverflow() {
        assertEquals(emptyList<Float>(), distributeSleepSegmentWidths(emptyList(), 300f, 4f, 8f))
        assertEquals(
            listOf(0f, 0f),
            distributeSleepSegmentWidths(listOf(0.5f, 0.5f), 0f, 4f, 8f)
        )
        assertEquals(
            listOf(0f, 0f),
            distributeSleepSegmentWidths(listOf(Float.NaN, 0f), 300f, 4f, 8f)
        )
        val widths = distributeSleepSegmentWidths(
            fractions = listOf(0.4f, 0.3f, 0.2f, 0.1f),
            totalWidth = 280f,
            gapWidth = 4f,
            minSegmentWidth = 8f
        )
        assertEquals(4, widths.size)
        val totalDrawn = widths.sum() + 3f * 4f
        assertTrue(totalDrawn <= 280.01f)
        assertTrue(widths.all { it >= 8f })
    }

    @Test
    fun sleepBarTinySegmentGetsMinimumVisibleWidth() {
        val widths = distributeSleepSegmentWidths(
            fractions = listOf(0.985f, 0.01f, 0.005f),
            totalWidth = 260f,
            gapWidth = 4f,
            minSegmentWidth = 10f
        )
        assertTrue(widths[1] >= 10f - 1e-3f)
        assertTrue(widths[2] >= 10f - 1e-3f)
        assertEquals(260f, widths.sum() + 2f * 4f, 0.05f)
    }

    @Test
    fun failedMetricExcludedFromNotSharedMissingList() {
        val result = VitalsDayResult.NoData(
            grantedMetrics = setOf(VitalsMetricType.HEART_RATE),
            missingMetrics = setOf(VitalsMetricType.SLEEP, VitalsMetricType.HEART_RATE),
            failedMetrics = setOf(VitalsMetricType.HEART_RATE),
            readAt = t2
        )
        val ui = buildProgressVitalsUiState(
            result = result,
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            tempUnit = VitalsTempUnit.CELSIUS,
            glucoseUnit = VitalsGlucoseUnit.MG_DL,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressVitalsUiState.Content
        assertEquals(listOf(VitalsMetricType.SLEEP), ui.missingMetrics)
        assertTrue(ui.hasFailedMetrics)
    }
}
