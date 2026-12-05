package com.example.activityextras.domain

import com.example.activityextras.data.ActivityExtrasDayResult
import com.example.activityextras.data.DefaultActivityExtrasRepository
import com.example.energy.data.DefaultTrackerEnergyRepository
import com.example.energy.data.TrackerEnergyResult
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.ui.FakeHealthConnectGateway
import com.example.settings.data.AppSettings
import com.example.settings.data.DistanceUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class ActivityExtrasDomainTest {

    private class MutableClock(
        private var currentInstant: Instant,
        private val currentZone: ZoneId = ZoneOffset.UTC
    ) : Clock() {
        fun advanceSeconds(seconds: Long) {
            currentInstant = currentInstant.plusSeconds(seconds)
        }

        override fun getZone(): ZoneId = currentZone
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    private class StubSettings(
        distanceOn: Boolean = true,
        exerciseOn: Boolean = true,
        totalCaloriesOn: Boolean = true,
        trackerEnabled: Boolean = false
    ) : AppSettings {
        private val _distanceEnabled = MutableStateFlow(distanceOn)
        override val activityDistanceEnabled: StateFlow<Boolean> = _distanceEnabled
        override fun setActivityDistanceEnabled(enabled: Boolean) {
            _distanceEnabled.value = enabled
        }

        private val _exerciseEnabled = MutableStateFlow(exerciseOn)
        override val activityExerciseEnabled: StateFlow<Boolean> = _exerciseEnabled
        override fun setActivityExerciseEnabled(enabled: Boolean) {
            _exerciseEnabled.value = enabled
        }

        private val _totalCalEnabled = MutableStateFlow(totalCaloriesOn)
        override val activityTotalCaloriesEnabled: StateFlow<Boolean> = _totalCalEnabled
        override fun setActivityTotalCaloriesEnabled(enabled: Boolean) {
            _totalCalEnabled.value = enabled
        }

        private val _trackerEnabled = MutableStateFlow(trackerEnabled)
        override val trackerEnergyEnabled: StateFlow<Boolean> = _trackerEnabled
        override fun setTrackerEnergyEnabled(enabled: Boolean) {
            _trackerEnabled.value = enabled
        }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(2000.0)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.WORKOUT)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private val dayStart = Instant.parse("2026-06-15T00:00:00Z")
    private val nextDayStart = Instant.parse("2026-06-16T00:00:00Z")
    private val now = Instant.parse("2026-06-15T20:00:00Z")

    @Test
    fun exactKmAndMileConversionConstants() {
        assertEquals(1000.0, METERS_PER_KILOMETER, 0.0)
        assertEquals(1609.344, METERS_PER_MILE, 0.0)

        assertEquals(5.0, metersToKilometers(5000.0), 1e-9)
        assertEquals(5000.0 / 1609.344, metersToMiles(5000.0), 1e-9)
        assertTrue(metersToKilometers(Double.NaN).isNaN())
        assertTrue(metersToMiles(Double.POSITIVE_INFINITY).isNaN())

        assertEquals("5.00", formatDistanceValue(5000.0, DistanceUnit.KILOMETERS, Locale.US))
        assertEquals("3.11", formatDistanceValue(5000.0, DistanceUnit.MILES, Locale.US))
    }

    @Test
    fun singleOriginPicksLargestDurationAndHidesOthers() {
        val snapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
            exerciseSessions = listOf(
                RawExerciseSession(
                    startTime = Instant.parse("2026-06-15T06:00:00Z"),
                    endTime = Instant.parse("2026-06-15T06:20:00Z"),
                    category = ExerciseTypeCategory.WALKING,
                    sourcePackage = "com.small.tracker"
                ),
                RawExerciseSession(
                    startTime = Instant.parse("2026-06-15T07:00:00Z"),
                    endTime = Instant.parse("2026-06-15T07:20:00Z"),
                    category = ExerciseTypeCategory.RUNNING,
                    sourcePackage = "com.small.tracker"
                ),
                RawExerciseSession(
                    startTime = Instant.parse("2026-06-15T17:00:00Z"),
                    endTime = Instant.parse("2026-06-15T18:00:00Z"),
                    category = ExerciseTypeCategory.BIKING,
                    title = "Evening Ride",
                    sourcePackage = "com.big.tracker"
                )
            )
        )

        val summary = summarizeActivityExtrasDay(snapshot, dayStart, nextDayStart, now)
        val ex = summary.exercise
        assertNotNull(ex)
        assertEquals("com.big.tracker", ex!!.sourcePackage)
        assertTrue(ex.otherSourcesHidden)
        assertEquals(1, ex.sessions.size)
        assertEquals(60L, ex.sessions.first().durationMinutes)
    }

    @Test
    fun overlappingSessionsInSameOriginNotMerged() {
        val s1Start = Instant.parse("2026-06-15T08:00:00Z")
        val s1End = Instant.parse("2026-06-15T09:00:00Z")
        val s2Start = Instant.parse("2026-06-15T08:15:00Z")
        val s2End = Instant.parse("2026-06-15T08:45:00Z")
        val snapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
            exerciseSessions = listOf(
                rawSession(s2Start, s2End, ExerciseTypeCategory.STRENGTH_TRAINING, "Core", "com.garmin.android.apps.connectmobile"),
                rawSession(s1Start, s1End, ExerciseTypeCategory.RUNNING, "Morning Run", "com.garmin.android.apps.connectmobile")
            )
        )

        val summary = summarizeActivityExtrasDay(snapshot, dayStart, nextDayStart, now)
        val sessions = summary.exercise!!.sessions
        assertEquals(2, sessions.size)
        assertEquals(s1Start, sessions[0].startTime)
        assertEquals(s2Start, sessions[1].startTime)
        assertFalse(summary.exercise!!.otherSourcesHidden)
    }

    private fun rawSession(
        start: Instant,
        end: Instant,
        cat: ExerciseTypeCategory,
        title: String? = null,
        pkg: String = "com.tracker"
    ) = RawExerciseSession(start, end, cat, title, pkg)

    @Test
    fun exactDuplicateSessionsRemovedKeepingTitle() {
        val t1 = Instant.parse("2026-06-15T10:00:00Z")
        val t2 = Instant.parse("2026-06-15T10:45:00Z")
        val snapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
            exerciseSessions = listOf(
                rawSession(t1, t2, ExerciseTypeCategory.YOGA, "   "),
                rawSession(t1, t2, ExerciseTypeCategory.YOGA, "Vinyasa Flow"),
                rawSession(t1, t2, ExerciseTypeCategory.STRETCHING, "Cooldown")
            )
        )

        val summary = summarizeActivityExtrasDay(snapshot, dayStart, nextDayStart, now)
        val sessions = summary.exercise!!.sessions
        assertEquals(2, sessions.size)
        assertEquals(ExerciseTypeCategory.YOGA, sessions[0].category)
        assertEquals("Vinyasa Flow", sessions[0].title)
        assertEquals(ExerciseTypeCategory.STRETCHING, sessions[1].category)
    }

    @Test
    fun sessionsCappedAtFiftyPerDaySortedByStart() {
        val raw = (59 downTo 0).map { idx ->
            val start = dayStart.plusSeconds(idx * 600L)
            val end = start.plusSeconds(300L)
            rawSession(start, end, ExerciseTypeCategory.WALKING, "Walk $idx")
        }
        val snapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
            exerciseSessions = raw
        )

        val summary = summarizeActivityExtrasDay(snapshot, dayStart, nextDayStart, now)
        val ex = summary.exercise!!
        assertEquals(MAX_EXERCISE_SESSIONS_PER_DAY, ex.sessions.size)
        assertTrue(ex.truncated)
        assertEquals(dayStart, ex.sessions.first().startTime)
        assertEquals(dayStart.plusSeconds(49 * 600L), ex.sessions.last().startTime)
    }

    @Test
    fun zeroAndNonPositiveDistanceAndCaloriesBecomeNull() {
        val t1 = Instant.parse("2026-06-15T07:00:00Z")
        val t2 = Instant.parse("2026-06-15T07:30:00Z")
        val snapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(
                ActivityExtraMetric.DISTANCE,
                ActivityExtraMetric.EXERCISE,
                ActivityExtraMetric.TOTAL_CALORIES
            ),
            distanceMeters = 0.0,
            totalCaloriesKcal = -12.0,
            exerciseSessions = listOf(rawSession(t1, t2, ExerciseTypeCategory.RUNNING))
        )

        val summary = summarizeActivityExtrasDay(snapshot, dayStart, nextDayStart, now)
        assertNull(summary.distance)
        assertNull(summary.totalCalories)
        assertEquals(1, summary.exercise?.sessions?.size)
    }

    @Test
    fun sourceLabelAndWorkoutTitleFallback() {
        assertEquals(
            "Custom Band",
            resolveActivitySourceLabel("com.custom.band") { pkg ->
                if (pkg == "com.custom.band") "Custom Band" else null
            }
        )
        assertEquals("Samsung Health", resolveActivitySourceLabel("com.sec.android.app.shealth"))
        assertEquals("com.unknown.pkg", resolveActivitySourceLabel("com.unknown.pkg"))

        val t1 = Instant.parse("2026-06-15T09:00:00Z")
        val t2 = Instant.parse("2026-06-15T09:40:00Z")
        val result = ActivityExtrasDayResult.Loaded(
            summary = ActivityExtrasDaySummary(
                exercise = ExerciseDaySummary(
                    sessions = listOf(
                        ExerciseSessionSummary(t1, t2, 40L, ExerciseTypeCategory.OTHER, null, "com.sec.android.app.shealth"),
                        ExerciseSessionSummary(t1.plusSeconds(60), t2.plusSeconds(60), 40L, ExerciseTypeCategory.OTHER, "Bouldering", "com.sec.android.app.shealth")
                    ),
                    sourcePackage = "com.sec.android.app.shealth",
                    otherSourcesHidden = false,
                    truncated = false
                )
            ),
            grantedMetrics = setOf(ActivityExtraMetric.EXERCISE),
            missingMetrics = emptySet(),
            readAt = now
        )
        val ui = buildProgressActivityExtrasUiState(
            result = result,
            enabledMetrics = setOf(ActivityExtraMetric.EXERCISE),
            selectedEpochDay = 20_619L,
            todayEpochDay = 20_619L,
            distanceUnit = DistanceUnit.KILOMETERS,
            is24Hour = true,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        ) as ProgressActivityExtrasUiState.Content
        val ex = (ui.exercise as ActivityMetricSlotState.Available).data
        assertEquals("Samsung Health", ex.sourceLabel)
        assertEquals("09:00", ex.sessions[0].startTimeFormatted)
        assertNull(ex.sessions[0].title)
        assertEquals("Bouldering", ex.sessions[1].title)
    }

    @Test
    fun cacheUses60sToday10mPastAndPartialErrorNotCached() = runTest {
        val today = LocalDate.of(2026, 6, 15)
        val yesterday = LocalDate.of(2026, 6, 14)
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeHealthConnectGateway(
            grantedPermissions = HealthConnectGateway.DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS.values.toSet(),
            nextActivitySnapshot = RawActivityExtrasSnapshot(
                grantedMetrics = ActivityExtraMetric.entries.toSet(),
                distanceMeters = 4200.0,
                totalCaloriesKcal = 2150.0
            )
        )
        val repo = DefaultActivityExtrasRepository(StubSettings(), gateway, clock) { ZoneOffset.UTC }

        val r1 = repo.activityForDay(today.toEpochDay()) as ActivityExtrasDayResult.Loaded
        assertEquals(4200.0, r1.summary.distance?.meters ?: -1.0, 0.001)
        clock.advanceSeconds(59)
        repo.activityForDay(today.toEpochDay())
        assertEquals(1, gateway.activityReadCalls)

        clock.advanceSeconds(1)
        repo.activityForDay(today.toEpochDay())
        assertEquals(2, gateway.activityReadCalls)

        // Past complete day uses 10-minute cache TTL
        repo.activityForDay(yesterday.toEpochDay())
        assertEquals(3, gateway.activityReadCalls)
        clock.advanceSeconds(599)
        repo.activityForDay(yesterday.toEpochDay())
        assertEquals(3, gateway.activityReadCalls)
        clock.advanceSeconds(1)
        repo.activityForDay(yesterday.toEpochDay())
        assertEquals(4, gateway.activityReadCalls)

        // Partial failure is not cached
        gateway.nextActivitySnapshot = RawActivityExtrasSnapshot(
            grantedMetrics = setOf(ActivityExtraMetric.DISTANCE),
            distanceMeters = 3000.0,
            failedMetrics = setOf(ActivityExtraMetric.TOTAL_CALORIES)
        )
        val partial = repo.activityForDay(today.toEpochDay(), forceRefresh = true) as ActivityExtrasDayResult.Loaded
        assertEquals(setOf(ActivityExtraMetric.TOTAL_CALORIES), partial.failedMetrics)
        assertEquals(5, gateway.activityReadCalls)
        repo.activityForDay(today.toEpochDay())
        assertEquals(6, gateway.activityReadCalls)

        // CancellationException rethrown
        gateway.activityReadError = CancellationException("cancel")
        var cancelled = false
        try {
            repo.activityForDay(today.toEpochDay(), forceRefresh = true)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }

    @Test
    fun totalCaloriesNeverFeedsTrackerEnergyRepo() = runTest {
        val settings = StubSettings(totalCaloriesOn = true, trackerEnabled = false)
        val clock = MutableClock(Instant.parse("2026-06-15T12:00:00Z"))
        val gateway = FakeHealthConnectGateway(
            grantedPermissions = HealthConnectGateway.DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS.values.toSet() +
                FakeHealthConnectGateway.PERMISSION_READ_ACTIVE_CALORIES_BURNED,
            nextActivitySnapshot = RawActivityExtrasSnapshot(
                grantedMetrics = ActivityExtraMetric.entries.toSet(),
                totalCaloriesKcal = 2450.0
            )
        )
        val activityRepo = DefaultActivityExtrasRepository(settings, gateway, clock) { ZoneOffset.UTC }
        val trackerRepo = DefaultTrackerEnergyRepository(settings, gateway, clock) { ZoneOffset.UTC }

        val day = LocalDate.of(2026, 6, 15).toEpochDay()
        val activityLoaded = activityRepo.activityForDay(day) as ActivityExtrasDayResult.Loaded
        assertEquals(2450.0, activityLoaded.summary.totalCalories?.kcal ?: -1.0, 0.001)
        assertEquals(TrackerEnergyResult.Disabled, trackerRepo.activeKcalForDay(day))

        settings.setTrackerEnergyEnabled(true)
        assertEquals(
            TrackerEnergyResult.NoData(readAt = clock.instant()),
            trackerRepo.activeKcalForDay(day)
        )
    }
}
