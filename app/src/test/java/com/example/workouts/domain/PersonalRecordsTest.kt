package com.example.workouts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordsTest {

    @Test
    fun e1rmFormulaComputesCorrectEpley() {
        // 100 kg x 5 reps => 100 * (1 + 5 / 30) = 116.666666...
        val result = calculateEstimated1Rm(100.0, 5)
        assertNotNull(result)
        assertEquals(100.0 * (1.0 + 5.0 / 30.0), result!!, 1e-6)
    }

    @Test
    fun e1rmSingleRepReturnsExactWeight() {
        val result = calculateEstimated1Rm(120.0, 1)
        assertNotNull(result)
        assertEquals(120.0, result!!, 1e-9)
    }

    @Test
    fun e1rmSingleRepNullWeightIsIgnored() {
        assertNull(calculateEstimated1Rm(null, 1))
        assertNull(calculateEstimated1Rm(0.0, 1))
    }

    @Test
    fun e1rmAtTwelveRepsIsCounted() {
        // 100 * (1 + 12 / 30) = 140.0
        val result = calculateEstimated1Rm(100.0, 12)
        assertNotNull(result)
        assertEquals(140.0, result!!, 1e-6)

        val records = computeExercisePersonalRecords(
            listOf(LoggedSet(setId = 1L, date = 19000L, weightKg = 100.0, reps = 12))
        )
        assertNotNull(records.estimated1Rm)
        assertEquals(140.0, records.estimated1Rm!!.value, 1e-6)
    }

    @Test
    fun e1rmAtThirteenRepsIsNull() {
        assertNull(calculateEstimated1Rm(100.0, 13))

        val records = computeExercisePersonalRecords(
            listOf(LoggedSet(setId = 1L, date = 19000L, weightKg = 100.0, reps = 13))
        )
        assertNull(records.estimated1Rm)
        // Still counts for weight and volume
        assertEquals(100.0, records.heaviestWeight!!.value, 1e-6)
        assertEquals(1300.0, records.bestVolume!!.value, 1e-6)
    }

    @Test
    fun zeroOrNullRepsIgnoredForAllRecords() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = 150.0, reps = 0),
                LoggedSet(setId = 2L, date = 19001L, weightKg = 160.0, reps = null),
                LoggedSet(setId = 3L, date = 19002L, weightKg = 0.0, reps = 0),
                LoggedSet(setId = 4L, date = 19003L, weightKg = null, reps = null)
            )
        )
        assertTrue(records.isEmpty)
        assertNull(records.heaviestWeight)
        assertNull(records.estimated1Rm)
        assertNull(records.bestVolume)
        assertNull(records.mostRepsBodyweight)
    }

    @Test
    fun heaviestWeightRecordFindsMax() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = 80.0, reps = 8),
                LoggedSet(setId = 2L, date = 19001L, weightKg = 110.0, reps = 3),
                LoggedSet(setId = 3L, date = 19002L, weightKg = 95.0, reps = 5)
            )
        )
        assertEquals(110.0, records.heaviestWeight!!.value, 1e-6)
        assertEquals(2L, records.heaviestWeight!!.set.setId)
        assertEquals(19001L, records.heaviestWeight!!.date)
    }

    @Test
    fun zeroWeightNeverBecomesHeaviestRecord() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = 0.0, reps = 20),
                LoggedSet(setId = 2L, date = 19001L, weightKg = null, reps = 25)
            )
        )
        assertNull(records.heaviestWeight)
        assertNull(records.estimated1Rm)
        assertNull(records.bestVolume)
        assertEquals(25.0, records.mostRepsBodyweight!!.value, 1e-6)
        assertEquals(2L, records.mostRepsBodyweight!!.set.setId)
    }

    @Test
    fun bestE1rmRecordFindsMaxWithinCap() {
        val records = computeExercisePersonalRecords(
            listOf(
                // e1RM = 120 (within cap)
                LoggedSet(setId = 1L, date = 19000L, weightKg = 100.0, reps = 6),
                // e1RM = 110 * (1 + 8/30) = 139.33 (within cap -> winner)
                LoggedSet(setId = 2L, date = 19001L, weightKg = 110.0, reps = 8),
                // 15 reps excluded from e1RM despite high 105*(1+15/30)=157.5
                LoggedSet(setId = 3L, date = 19002L, weightKg = 105.0, reps = 15)
            )
        )
        assertNotNull(records.estimated1Rm)
        assertEquals(2L, records.estimated1Rm!!.set.setId)
        assertEquals(110.0 * (1.0 + 8.0 / 30.0), records.estimated1Rm!!.value, 1e-6)
    }

    @Test
    fun bestVolumeRecordCalculatesWeightTimesReps() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = 120.0, reps = 3), // 360
                LoggedSet(setId = 2L, date = 19001L, weightKg = 80.0, reps = 10), // 800
                LoggedSet(setId = 3L, date = 19002L, weightKg = 60.0, reps = 15)  // 900
            )
        )
        assertEquals(900.0, records.bestVolume!!.value, 1e-6)
        assertEquals(3L, records.bestVolume!!.set.setId)
    }

    @Test
    fun mostRepsBodyweightFindsMaxForZeroOrNull() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = 0.0, reps = 12),
                LoggedSet(setId = 2L, date = 19001L, weightKg = null, reps = 18),
                LoggedSet(setId = 3L, date = 19002L, weightKg = 10.0, reps = 30) // weighted -> not bodyweight
            )
        )
        assertEquals(18.0, records.mostRepsBodyweight!!.value, 1e-6)
        assertEquals(2L, records.mostRepsBodyweight!!.set.setId)
        assertEquals(10.0, records.heaviestWeight!!.value, 1e-6)
    }

    @Test
    fun tieRuleKeepsEarliestChronologicalSet() {
        // Unordered input to verify tie-breaker uses chronological fields, not input position
        val later = LoggedSet(setId = 20L, date = 19005L, weightKg = 100.0, reps = 5, createdAt = 200L, position = 0)
        val sameDayLater = LoggedSet(setId = 15L, date = 19000L, weightKg = 100.0, reps = 5, createdAt = 300L, position = 0)
        val earliest = LoggedSet(setId = 10L, date = 19000L, weightKg = 100.0, reps = 5, createdAt = 100L, position = 1)

        val records = computeExercisePersonalRecords(listOf(later, sameDayLater, earliest))
        assertEquals(10L, records.heaviestWeight!!.set.setId)
        assertEquals(10L, records.estimated1Rm!!.set.setId)
        assertEquals(10L, records.bestVolume!!.set.setId)
    }

    @Test
    fun emptyHistoryReturnsAllNullRecords() {
        val records = computeExercisePersonalRecords(emptyList())
        assertTrue(records.isEmpty)
        assertNull(records.heaviestWeight)
        assertNull(records.estimated1Rm)
        assertNull(records.bestVolume)
        assertNull(records.mostRepsBodyweight)
    }

    @Test
    fun nanAndNegativeValuesAreIgnoredSafely() {
        val records = computeExercisePersonalRecords(
            listOf(
                LoggedSet(setId = 1L, date = 19000L, weightKg = Double.NaN, reps = 5),
                LoggedSet(setId = 2L, date = 19001L, weightKg = Double.POSITIVE_INFINITY, reps = 5),
                LoggedSet(setId = 3L, date = 19002L, weightKg = -20.0, reps = 8),
                LoggedSet(setId = 4L, date = 19003L, weightKg = 50.0, reps = -3)
            )
        )
        assertTrue(records.isEmpty)
        assertNull(calculateEstimated1Rm(Double.NaN, 5))
        assertNull(calculateEstimated1Rm(-10.0, 5))
        assertNull(calculateEstimated1Rm(50.0, -1))
    }

    @Test
    fun largeHistoryPerformanceSanity5000Sets() {
        val sets = (1..5000).map { idx ->
            LoggedSet(
                setId = idx.toLong(),
                date = 18000L + (idx / 5),
                weightKg = 40.0 + (idx % 120),
                reps = 1 + (idx % 15),
                createdAt = idx.toLong(),
                position = idx % 5
            )
        }
        val startNs = System.nanoTime()
        val records = computeExercisePersonalRecords(sets)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertNotNull(records.heaviestWeight)
        assertNotNull(records.estimated1Rm)
        assertNotNull(records.bestVolume)
        assertTrue("Expected < 2000 ms for 5000 sets, took $elapsedMs ms", elapsedMs < 2000L)
    }

    @Test
    fun prDetectionBreaksHeaviestWeightOnly() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 19000L, weightKg = 80.0, reps = 10) // e1RM=106.67, vol=800
        )
        // 85 kg x 1 => beats heaviest (85 > 80), does not beat e1RM (85 < 106.67) or vol (85 < 800)
        val newSet = LoggedSet(setId = 2L, date = 19001L, weightKg = 85.0, reps = 1)
        val broken = prDetection(history, newSet)
        assertEquals(setOf(PersonalRecordType.HEAVIEST_WEIGHT), broken)
    }

    @Test
    fun prDetectionBreaksMultipleRecordTypes() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 19000L, weightKg = 80.0, reps = 5)
        )
        val newSet = LoggedSet(setId = 2L, date = 19001L, weightKg = 90.0, reps = 6)
        val broken = prDetection(history, newSet)
        assertEquals(
            setOf(
                PersonalRecordType.HEAVIEST_WEIGHT,
                PersonalRecordType.ESTIMATED_1RM,
                PersonalRecordType.BEST_VOLUME
            ),
            broken
        )
    }

    @Test
    fun prDetectionTiesAreNotPersonalRecords() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 19000L, weightKg = 100.0, reps = 5)
        )
        val tieSet = LoggedSet(setId = 2L, date = 19001L, weightKg = 100.0, reps = 5)
        val broken = prDetection(history, tieSet)
        assertTrue(broken.isEmpty())
    }

    @Test
    fun prDetectionIgnoresSetAlreadyInHistory() {
        val existingBest = LoggedSet(setId = 10L, date = 19000L, weightKg = 100.0, reps = 5)
        val tiedEarlier = LoggedSet(setId = 5L, date = 18999L, weightKg = 100.0, reps = 5)
        val broken = prDetection(listOf(tiedEarlier, existingBest), existingBest)
        assertTrue("Re-checking a set already tied in history must not report a PR", broken.isEmpty())

        // Zero-ID in-memory instance already in history is excluded from baseline cleanly
        val zeroIdSet = LoggedSet(setId = 0L, date = 19001L, weightKg = 120.0, reps = 5)
        val prior = LoggedSet(setId = 1L, date = 19000L, weightKg = 100.0, reps = 5)
        val brokenZeroId = prDetection(listOf(prior, zeroIdSet), zeroIdSet)
        assertEquals(
            setOf(
                PersonalRecordType.HEAVIEST_WEIGHT,
                PersonalRecordType.ESTIMATED_1RM,
                PersonalRecordType.BEST_VOLUME
            ),
            brokenZeroId
        )
    }
}
