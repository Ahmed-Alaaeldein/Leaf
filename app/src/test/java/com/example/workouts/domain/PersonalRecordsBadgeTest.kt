package com.example.workouts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordsBadgeTest {

    @Test
    fun firstSetOfExerciseIsNotPersonalRecord() {
        val singleSet = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 100.0, reps = 5)
        )
        val badges = prBadgesForExercise(singleSet)
        assertTrue("First-ever set must not receive any PR badge", badges.isEmpty())
    }

    @Test
    fun firstE1rmAfterNonEligibleSetsNoBadge() {
        // Set 1: 15 reps (sets heaviest=80 and volume=1200, but NO e1RM because >12 reps)
        // Set 2: 90 kg x 5 reps (first e1RM-eligible set; breaks heaviest=90 > 80, must NOT get ESTIMATED_1RM)
        // Set 3: 95 kg x 5 reps (now beats earlier e1RM baseline and heaviest weight)
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 15),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 90.0, reps = 5),
            LoggedSet(setId = 3L, date = 20002L, weightKg = 95.0, reps = 5)
        )
        val badges = prBadgesForExercise(history)
        assertFalse(badges.containsKey(1L))
        assertEquals(setOf(PersonalRecordType.HEAVIEST_WEIGHT), badges[2L])
        assertEquals(
            setOf(PersonalRecordType.HEAVIEST_WEIGHT, PersonalRecordType.ESTIMATED_1RM),
            badges[3L]
        )
    }

    @Test
    fun firstWeightedAfterBodyweightNoBadge() {
        // Set 1: bodyweight 15 reps (only sets MOST_REPS_BODYWEIGHT baseline)
        // Set 2: first weighted set 20 kg x 8 -> no prior weighted baseline -> NO PR badge
        // Set 3: bodyweight 20 reps -> beats earlier bodyweight baseline -> MOST_REPS_BODYWEIGHT
        // Set 4: weighted 25 kg x 8 -> beats earlier weighted baselines -> HEAVIEST, e1RM, VOLUME
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 0.0, reps = 15),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 20.0, reps = 8),
            LoggedSet(setId = 3L, date = 20002L, weightKg = null, reps = 20),
            LoggedSet(setId = 4L, date = 20003L, weightKg = 25.0, reps = 8)
        )
        val badges = prBadgesForExercise(history)
        assertFalse(badges.containsKey(1L))
        assertFalse("First weighted set after bodyweight-only must get no badge", badges.containsKey(2L))
        assertEquals(setOf(PersonalRecordType.MOST_REPS_BODYWEIGHT), badges[3L])
        assertEquals(
            setOf(
                PersonalRecordType.HEAVIEST_WEIGHT,
                PersonalRecordType.ESTIMATED_1RM,
                PersonalRecordType.BEST_VOLUME
            ),
            badges[4L]
        )
    }

    @Test
    fun strictlyBeforeChronologicalComparison() {
        // Passed out of order: set 2 is actually BEFORE set 1 by date
        val laterSet = LoggedSet(setId = 1L, date = 20005L, weightKg = 100.0, reps = 5)
        val earlierSet = LoggedSet(setId = 2L, date = 20000L, weightKg = 80.0, reps = 5)
        val thirdSetSameDay = LoggedSet(setId = 3L, date = 20005L, weightKg = 90.0, reps = 5, createdAt = 500L)

        val badges = prBadgesForExercise(listOf(laterSet, thirdSetSameDay, earlierSet))
        assertFalse("Chronologically first set (id=2) must have no badge", badges.containsKey(2L))
        assertEquals(
            setOf(
                PersonalRecordType.HEAVIEST_WEIGHT,
                PersonalRecordType.ESTIMATED_1RM,
                PersonalRecordType.BEST_VOLUME
            ),
            badges[1L]
        )
        assertFalse("Set after 100x5 with lower values (id=3) must have no badge", badges.containsKey(3L))
    }

    @Test
    fun tiesAreNotPersonalRecords() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 100.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 100.0, reps = 5)
        )
        val badges = prBadgesForExercise(history)
        assertTrue("Exact ties must not receive any PR badge", badges.isEmpty())
    }

    @Test
    fun multiTypeRecordBadgeDetectedTogether() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 90.0, reps = 6)
        )
        val badges = prBadgesForExercise(history)
        assertEquals(
            setOf(
                PersonalRecordType.HEAVIEST_WEIGHT,
                PersonalRecordType.ESTIMATED_1RM,
                PersonalRecordType.BEST_VOLUME
            ),
            badges[2L]
        )
    }

    @Test
    fun editingHistoryChangesLaterSetBadges() {
        // Before edit: Set 1 (80x5), Set 2 (90x5 -> PR)
        val original = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 90.0, reps = 5)
        )
        assertTrue(prBadgesForExercise(original).containsKey(2L))

        // After editing Set 1 to 100x5: Set 2 (90x5) is no longer a PR
        val edited = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 100.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 90.0, reps = 5)
        )
        assertFalse(prBadgesForExercise(edited).containsKey(2L))
    }

    @Test
    fun badgePerformanceSanityFiveThousandSets() {
        val sets = (1..5000).map { idx ->
            LoggedSet(
                setId = idx.toLong(),
                date = 18000L + (idx / 4),
                weightKg = 50.0 + (idx * 0.05),
                reps = 5,
                createdAt = idx.toLong(),
                position = idx % 4
            )
        }
        val startNs = System.nanoTime()
        val badges = prBadgesForExercise(sets)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertFalse(badges.containsKey(1L))
        assertTrue(badges.containsKey(5000L))
        assertTrue("Expected < 2000 ms for 5000 sets, took $elapsedMs ms", elapsedMs < 2000L)
    }

    @Test
    fun zeroAndNegativeRepsNeverReceiveBadge() {
        val history = listOf(
            LoggedSet(setId = 1L, date = 20000L, weightKg = 80.0, reps = 5),
            LoggedSet(setId = 2L, date = 20001L, weightKg = 200.0, reps = 0),
            LoggedSet(setId = 3L, date = 20002L, weightKg = 200.0, reps = null),
            LoggedSet(setId = 4L, date = 20003L, weightKg = -50.0, reps = 5),
            LoggedSet(setId = 5L, date = 20004L, weightKg = 100.0, reps = -2)
        )
        val badges = prBadgesForExercise(history)
        assertTrue(badges.isEmpty())
    }
}
