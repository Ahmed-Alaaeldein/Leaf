package com.example.vitals.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class VitalsDomainTest {

    private val dayStart = Instant.parse("2026-04-10T00:00:00Z")
    private val nextDayStart = Instant.parse("2026-04-11T00:00:00Z")
    private val now = Instant.parse("2026-04-10T20:00:00Z")

    @Test
    fun unitHelpersKnownValuesRoundTripNan() {
        assertEquals(32.0, celsiusToFahrenheit(0.0), 1e-6)
        assertEquals(98.6, celsiusToFahrenheit(37.0), 1e-6)
        assertEquals(212.0, celsiusToFahrenheit(100.0), 1e-6)
        assertEquals(37.5, fahrenheitToCelsius(celsiusToFahrenheit(37.5)), 1e-6)
        assertTrue(celsiusToFahrenheit(Double.NaN).isNaN())
        assertTrue(fahrenheitToCelsius(Double.POSITIVE_INFINITY).isNaN())

        assertEquals(5.0, mgPerDlToMmolPerL(90.0), 1e-6)
        assertEquals(180.0, mmolPerLToMgPerDl(10.0), 1e-6)
        assertEquals(126.4, mmolPerLToMgPerDl(mgPerDlToMmolPerL(126.4)), 1e-6)
        assertTrue(mgPerDlToMmolPerL(Double.NaN).isNaN())
        assertTrue(mmolPerLToMgPerDl(Double.NEGATIVE_INFINITY).isNaN())
    }

    @Test
    fun twoOriginsOneChosenMultipleFlag() {
        val snapshot = RawVitalsSnapshot(
            grantedMetrics = setOf(
                VitalsMetricType.HEART_RATE,
                VitalsMetricType.RESTING_HEART_RATE,
                VitalsMetricType.HRV,
                VitalsMetricType.OXYGEN_SATURATION,
                VitalsMetricType.RESPIRATORY_RATE
            ),
            heartRateSamples = listOf(
                RawHeartRateSample(dayStart.plusSeconds(3600), 120L, "com.band.a"),
                RawHeartRateSample(dayStart.plusSeconds(7200), 68L, "com.watch.b")
            ),
            restingHeartRateSamples = listOf(
                RawScalarSample(dayStart.plusSeconds(1000), 52.0, "com.band.a"),
                RawScalarSample(dayStart.plusSeconds(2000), 60.0, "com.watch.b"),
                RawScalarSample(dayStart.plusSeconds(3000), 62.0, "com.watch.b")
            ),
            hrvSamples = listOf(
                RawScalarSample(dayStart.plusSeconds(5000), 40.0, "com.band.a")
            ),
            oxygenSaturationSamples = listOf(
                RawScalarSample(dayStart.plusSeconds(1000), 95.0, "com.band.a"),
                RawScalarSample(dayStart.plusSeconds(4000), 98.0, "com.watch.b")
            ),
            respiratoryRateSamples = listOf(
                RawScalarSample(dayStart.plusSeconds(1000), 14.0, "com.band.a"),
                RawScalarSample(dayStart.plusSeconds(2000), 16.0, "com.watch.b")
            )
        )

        val summary = summarizeVitalsDay(snapshot, dayStart, nextDayStart, now)

        val hr = summary.heartRate!!
        assertEquals("com.watch.b", hr.sourcePackage)
        assertTrue(hr.multipleSources)
        assertEquals(68L, hr.latestBpm)
        assertEquals(68L, hr.minBpm)
        assertEquals(68L, hr.maxBpm)

        val rhr = summary.restingHeartRate!!
        assertEquals("com.watch.b", rhr.sourcePackage)
        assertTrue(rhr.multipleSources)
        assertEquals(62.0, rhr.latestValue, 1e-6)
        assertEquals(60.0, rhr.minValue, 1e-6) // com.band.a 52.0 not mixed in
        assertEquals(61.0, rhr.avgValue, 1e-6)
        assertEquals(2, rhr.sampleCount)

        val hrv = summary.hrv!!
        assertEquals("com.band.a", hrv.sourcePackage)
        assertFalse(hrv.multipleSources)
        assertEquals(40.0, hrv.latestValue, 1e-6)

        val spo2 = summary.oxygenSaturation!!
        assertEquals("com.watch.b", spo2.sourcePackage)
        assertTrue(spo2.multipleSources)
        assertEquals(98.0, spo2.minValue, 1e-6)

        val rr = summary.respiratoryRate!!
        assertEquals("com.watch.b", rr.sourcePackage)
        assertTrue(rr.multipleSources)
        assertEquals(16.0, rr.latestValue, 1e-6)
    }

    @Test
    fun sleepTwoOriginsStageTotalsConsistent() {
        val originAStart = Instant.parse("2026-04-09T23:00:00Z")
        val originBStart = Instant.parse("2026-04-09T22:30:00Z")

        val sessionA = RawSleepSession(
            startTime = originAStart,
            endTime = Instant.parse("2026-04-10T03:00:00Z"),
            sourcePackage = "com.band.a",
            stages = listOf(
                RawSleepStage(originAStart, originAStart.plusSeconds(180 * 60), SleepStageType.LIGHT),
                RawSleepStage(originAStart.plusSeconds(180 * 60), originAStart.plusSeconds(240 * 60), SleepStageType.DEEP)
            )
        )
        val sessionB = RawSleepSession(
            startTime = originBStart,
            endTime = Instant.parse("2026-04-10T06:00:00Z"),
            sourcePackage = "com.watch.b",
            stages = listOf(
                RawSleepStage(originBStart, originBStart.plusSeconds(200 * 60), SleepStageType.LIGHT),
                RawSleepStage(originBStart.plusSeconds(200 * 60), originBStart.plusSeconds(320 * 60), SleepStageType.DEEP),
                RawSleepStage(originBStart.plusSeconds(320 * 60), originBStart.plusSeconds(420 * 60), SleepStageType.REM),
                RawSleepStage(originBStart.plusSeconds(420 * 60), originBStart.plusSeconds(450 * 60), SleepStageType.AWAKE)
            )
        )

        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(sessionA, sessionB)
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )

        val sleep = summary.sleep!!
        assertEquals("com.watch.b", sleep.sourcePackage)
        assertTrue(sleep.multipleSources)
        assertEquals(420L, sleep.totalAsleepMinutes)
        assertEquals(200L, sleep.lightMinutes)
        assertEquals(120L, sleep.deepMinutes)
        assertEquals(100L, sleep.remMinutes)
        assertEquals(30L, sleep.awakeMinutes)
        assertEquals(
            sleep.totalAsleepMinutes,
            (sleep.lightMinutes ?: 0L) + (sleep.deepMinutes ?: 0L) + (sleep.remMinutes ?: 0L)
        )
        assertEquals(originBStart, sleep.bedtime)
        assertEquals(Instant.parse("2026-04-10T06:00:00Z"), sleep.wakeTime)
        assertEquals(1, sleep.sessionCount)
    }

    @Test
    fun sleepStagesSumLightDeepRemSleepingOnly() {
        val start = Instant.parse("2026-04-10T00:00:00Z")
        val session = RawSleepSession(
            startTime = start,
            endTime = start.plusSeconds(200 * 60),
            sourcePackage = "com.tracker",
            stages = listOf(
                RawSleepStage(start, start.plusSeconds(40 * 60), SleepStageType.LIGHT),
                RawSleepStage(start.plusSeconds(40 * 60), start.plusSeconds(70 * 60), SleepStageType.DEEP),
                RawSleepStage(start.plusSeconds(70 * 60), start.plusSeconds(95 * 60), SleepStageType.REM),
                RawSleepStage(start.plusSeconds(95 * 60), start.plusSeconds(115 * 60), SleepStageType.SLEEPING),
                RawSleepStage(start.plusSeconds(115 * 60), start.plusSeconds(135 * 60), SleepStageType.AWAKE),
                RawSleepStage(start.plusSeconds(135 * 60), start.plusSeconds(150 * 60), SleepStageType.AWAKE_IN_BED),
                RawSleepStage(start.plusSeconds(150 * 60), start.plusSeconds(165 * 60), SleepStageType.OUT_OF_BED),
                RawSleepStage(start.plusSeconds(165 * 60), start.plusSeconds(200 * 60), SleepStageType.UNKNOWN)
            )
        )

        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(session)
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )

        val sleep = summary.sleep!!
        assertEquals(115L, sleep.totalAsleepMinutes)
        assertEquals(40L, sleep.lightMinutes)
        assertEquals(30L, sleep.deepMinutes)
        assertEquals(25L, sleep.remMinutes)
        assertEquals(50L, sleep.awakeMinutes) // 20 + 15 + 15
    }

    @Test
    fun sleepUnknownStageExcludedAsNonAsleep() {
        val start = Instant.parse("2026-04-10T01:00:00Z")
        val session = RawSleepSession(
            startTime = start,
            endTime = start.plusSeconds(60 * 60),
            sourcePackage = "com.tracker",
            stages = listOf(
                RawSleepStage(start, start.plusSeconds(60 * 60), SleepStageType.UNKNOWN)
            )
        )
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(session)
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        assertNull(summary.sleep)
    }

    @Test
    fun sleepWithoutStagesUsesSessionDuration() {
        val start = Instant.parse("2026-04-09T23:15:00Z")
        val end = Instant.parse("2026-04-10T06:45:00Z")
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(RawSleepSession(start, end, "com.tracker", emptyList()))
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        val sleep = summary.sleep!!
        assertEquals(450L, sleep.totalAsleepMinutes)
        assertFalse(sleep.hasStageBreakdown)
        assertNull(sleep.lightMinutes)
        assertNull(sleep.deepMinutes)
        assertNull(sleep.remMinutes)
        assertNull(sleep.awakeMinutes)
    }

    @Test
    fun sleepFutureEndTimeIgnoredForToday() {
        val clockNow = Instant.parse("2026-04-10T08:00:00Z")
        val futureSession = RawSleepSession(
            startTime = Instant.parse("2026-04-10T01:00:00Z"),
            endTime = Instant.parse("2026-04-10T09:30:00Z"),
            sourcePackage = "com.tracker"
        )
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(futureSession)
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = clockNow
        )
        assertNull(summary.sleep)
    }

    @Test
    fun sleepMidnightEdgeEndsAtDayStart() {
        val sessionEndingAtMidnight = RawSleepSession(
            startTime = Instant.parse("2026-04-09T21:00:00Z"),
            endTime = dayStart, // exactly 2026-04-10T00:00:00Z
            sourcePackage = "com.tracker"
        )
        val prevDayStart = Instant.parse("2026-04-09T00:00:00Z")
        val prevSummary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(sessionEndingAtMidnight)
            ),
            dayStart = prevDayStart,
            nextDayStart = dayStart,
            now = now
        )
        assertNull(prevSummary.sleep)

        val currentSummary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(sessionEndingAtMidnight)
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        assertNotNull(currentSummary.sleep)
        assertEquals(180L, currentSummary.sleep!!.totalAsleepMinutes)
    }

    @Test
    fun sleepDstTransitionPreservesRealMinutes() {
        val zone = ZoneId.of("America/New_York")
        val springDate = LocalDate.of(2026, 3, 8)
        val springStart = springDate.atStartOfDay(zone).toInstant()
        val springNext = springDate.plusDays(1).atStartOfDay(zone).toInstant()
        // 23:00 EST -> 07:00 EDT across spring-forward = 7 real hours (420 min), not 8h
        val bed = LocalDate.of(2026, 3, 7).atTime(23, 0).atZone(zone).toInstant()
        val wake = springDate.atTime(7, 0).atZone(zone).toInstant()

        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.SLEEP),
                sleepSessions = listOf(RawSleepSession(bed, wake, "com.tracker"))
            ),
            dayStart = springStart,
            nextDayStart = springNext,
            now = wake.plusSeconds(3600)
        )
        assertEquals(420L, summary.sleep!!.totalAsleepMinutes)
    }

    @Test
    fun capKeepsNewestSamples() {
        // Create 5100 samples intentionally shuffled/oldest-first; newest 5000 start at second 100
        val samples = (0 until 5100).map { idx ->
            RawHeartRateSample(
                time = dayStart.plusSeconds(idx.toLong()),
                beatsPerMinute = if (idx < 100) 200L else 70L,
                sourcePackage = "com.band"
            )
        }
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.HEART_RATE),
                heartRateSamples = samples
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        val hr = summary.heartRate!!
        assertTrue(hr.truncated)
        assertEquals(MAX_VITALS_SAMPLES_PER_DAY.toLong(), hr.sampleCount)
        assertEquals(dayStart.plusSeconds(5099L), hr.latestTime)
        // Oldest 100 samples (with bpm=200) were dropped
        assertEquals(70L, hr.maxBpm)
    }

    @Test
    fun rawListsNewestFirstAndCappedAt20() {
        val tempSamples = (1..25).map { i ->
            RawScalarSample(dayStart.plusSeconds(i * 60L), 36.0 + i * 0.05, "com.therm")
        }
        val bpSamples = (1..25).map { i ->
            RawBloodPressureSample(dayStart.plusSeconds(i * 60L), 110.0 + i, 70.0, "com.cuff")
        }
        val glucoseSamples = (1..25).map { i ->
            RawScalarSample(dayStart.plusSeconds(i * 60L), 90.0 + i, "com.cgm")
        }

        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(
                    VitalsMetricType.BODY_TEMPERATURE,
                    VitalsMetricType.BLOOD_PRESSURE,
                    VitalsMetricType.BLOOD_GLUCOSE
                ),
                bodyTemperatureCelsiusSamples = tempSamples,
                bloodPressureSamples = bpSamples,
                bloodGlucoseMgDlSamples = glucoseSamples
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )

        val temp = summary.bodyTemperature!!
        assertEquals(MAX_RAW_VITALS_READINGS_PER_DAY, temp.readings.size)
        assertEquals(25, temp.totalCount)
        assertEquals(dayStart.plusSeconds(25 * 60L), temp.readings.first().time)
        assertEquals(36.0 + 25 * 0.05, temp.readings.first().celsius, 1e-6)
        assertEquals(dayStart.plusSeconds(6 * 60L), temp.readings.last().time)

        val bp = summary.bloodPressure!!
        assertEquals(MAX_RAW_VITALS_READINGS_PER_DAY, bp.readings.size)
        assertEquals(135.0, bp.readings.first().systolicMmHg, 1e-6)

        val bg = summary.bloodGlucose!!
        assertEquals(MAX_RAW_VITALS_READINGS_PER_DAY, bg.readings.size)
        assertEquals(115.0, bg.readings.first().mgPerDl, 1e-6)
    }

    @Test
    fun plausibilityGuardsRejectBadValues() {
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = VitalsMetricType.entries.toSet(),
                sleepSessions = listOf(
                    RawSleepSession(
                        startTime = dayStart.minusSeconds(25 * 3600L),
                        endTime = dayStart.plusSeconds(3600L), // 26h > 24h cap
                        sourcePackage = "com.band"
                    )
                ),
                heartRateSamples = listOf(
                    RawHeartRateSample(dayStart.plusSeconds(10), 10L, "com.band"),
                    RawHeartRateSample(dayStart.plusSeconds(20), 300L, "com.band")
                ),
                restingHeartRateSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), Double.NaN, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), 19.0, "com.band")
                ),
                hrvSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), 0.0, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), 600.0, "com.band")
                ),
                oxygenSaturationSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), 101.0, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), 40.0, "com.band")
                ),
                respiratoryRateSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), 2.0, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), 80.0, "com.band")
                ),
                bodyTemperatureCelsiusSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), 25.0, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), 47.0, "com.band")
                ),
                bloodPressureSamples = listOf(
                    RawBloodPressureSample(dayStart.plusSeconds(10), 35.0, 20.0, "com.band"),
                    RawBloodPressureSample(dayStart.plusSeconds(20), 320.0, 100.0, "com.band")
                ),
                bloodGlucoseMgDlSamples = listOf(
                    RawScalarSample(dayStart.plusSeconds(10), 5.0, "com.band"),
                    RawScalarSample(dayStart.plusSeconds(20), Double.POSITIVE_INFINITY, "com.band")
                )
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        assertFalse(summary.hasAnyData())
    }

    @Test
    fun plausibilityBloodPressureRequiresSysGtDia() {
        val summary = summarizeVitalsDay(
            snapshot = RawVitalsSnapshot(
                grantedMetrics = setOf(VitalsMetricType.BLOOD_PRESSURE),
                bloodPressureSamples = listOf(
                    RawBloodPressureSample(dayStart.plusSeconds(10), 80.0, 80.0, "com.cuff"),
                    RawBloodPressureSample(dayStart.plusSeconds(20), 75.0, 110.0, "com.cuff"),
                    RawBloodPressureSample(dayStart.plusSeconds(30), 118.0, 76.0, "com.cuff")
                )
            ),
            dayStart = dayStart,
            nextDayStart = nextDayStart,
            now = now
        )
        val bp = summary.bloodPressure!!
        assertEquals(1, bp.readings.size)
        assertEquals(118.0, bp.readings.single().systolicMmHg, 1e-6)
    }
}
