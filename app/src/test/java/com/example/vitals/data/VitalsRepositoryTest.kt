package com.example.vitals.data

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import com.example.vitals.domain.RawHeartRateSample
import com.example.vitals.domain.RawScalarSample
import com.example.vitals.domain.RawSleepSession
import com.example.vitals.domain.RawVitalsSnapshot
import com.example.vitals.domain.VitalsMetricType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class VitalsRepositoryTest {

    private class MutableClock(
        private var currentInstant: Instant,
        private val currentZone: ZoneId = ZoneOffset.UTC
    ) : Clock() {
        fun advanceSeconds(seconds: Long) {
            currentInstant = currentInstant.plusSeconds(seconds)
        }

        fun setInstant(instant: Instant) {
            currentInstant = instant
        }

        override fun getZone(): ZoneId = currentZone
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    private class StubAppSettings(enabled: Boolean = true) : AppSettings {
        private val _vitalsEnabled = MutableStateFlow(enabled)
        override val vitalsDataEnabled: StateFlow<Boolean> = _vitalsEnabled
        override fun setVitalsDataEnabled(enabled: Boolean) {
            _vitalsEnabled.value = enabled
        }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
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

    private class FakeVitalsGateway : HealthConnectGateway {
        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
        var grantedPermissions: Set<String> = HealthConnectGateway.DEFAULT_VITALS_PERMISSIONS.values.toSet()
        var availabilityError: Throwable? = null
        var permissionError: Throwable? = null
        var readError: Throwable? = null
        var snapshotProvider: ((Set<String>) -> RawVitalsSnapshot?) = { perms ->
            val map = vitalsPermissionsMap()
            val granted = map.filterValues { it in perms }.keys
            RawVitalsSnapshot(grantedMetrics = granted)
        }

        var availabilityCalls = 0
        var permissionCalls = 0
        var readCalls = 0
        var lastGrantedPassed: Set<String> = emptySet()

        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.ACTIVE_CALORIES"
        override fun distancePermission(): String = "perm.DISTANCE"
        override fun exercisePermission(): String = "perm.EXERCISE"
        override fun totalCaloriesPermission(): String = "perm.TOTAL_CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
            error("unused")
        override fun createHealthConnectSettingsIntent(): Intent = error("unused")

        override suspend fun getAvailability(): HealthConnectAvailability {
            availabilityCalls++
            availabilityError?.let { throw it }
            return availability
        }

        override suspend fun getGrantedPermissions(): Set<String> {
            permissionCalls++
            permissionError?.let { throw it }
            return grantedPermissions
        }

        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            error("unused")

        override suspend fun readSleepAndVitals(
            dayStart: Instant,
            windowEnd: Instant,
            sleepSearchStart: Instant,
            grantedPermissions: Set<String>
        ): RawVitalsSnapshot? {
            readCalls++
            lastGrantedPassed = grantedPermissions
            readError?.let { throw it }
            return snapshotProvider(grantedPermissions)
        }
    }

    @Test
    fun resultOrderDisabledBeforeAvailability() = runTest {
        val settings = StubAppSettings(enabled = false)
        val gateway = FakeVitalsGateway()
        val repo = DefaultVitalsRepository(settings, gateway)

        val result = repo.vitalsForDay(LocalDate.of(2026, 4, 10).toEpochDay())
        assertEquals(VitalsDayResult.Disabled, result)
        assertEquals(0, gateway.availabilityCalls)
        assertEquals(0, gateway.permissionCalls)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun unavailableMappingReusesHcAvailability() = runTest {
        val settings = StubAppSettings(enabled = true)
        val gateway = FakeVitalsGateway()
        val repo = DefaultVitalsRepository(settings, gateway)
        val day = LocalDate.of(2026, 4, 10).toEpochDay()

        gateway.availability = HealthConnectAvailability.UNAVAILABLE
        assertEquals(
            VitalsDayResult.Unavailable(HealthConnectAvailability.UNAVAILABLE),
            repo.vitalsForDay(day)
        )

        gateway.availability = HealthConnectAvailability.UPDATE_REQUIRED
        assertEquals(
            VitalsDayResult.Unavailable(HealthConnectAvailability.UPDATE_REQUIRED),
            repo.vitalsForDay(day)
        )
        assertEquals(0, gateway.permissionCalls)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun zeroGrantedReturnsNoPermission() = runTest {
        val settings = StubAppSettings(enabled = true)
        val gateway = FakeVitalsGateway().apply { grantedPermissions = emptySet() }
        val repo = DefaultVitalsRepository(settings, gateway)

        val result = repo.vitalsForDay(LocalDate.of(2026, 4, 10).toEpochDay())
        assertEquals(VitalsDayResult.NoPermission, result)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun partialGrantsQueryOnlyGrantedTypes() = runTest {
        val permMap = HealthConnectGateway.DEFAULT_VITALS_PERMISSIONS
        val partialPerms = setOf(
            permMap.getValue(VitalsMetricType.SLEEP),
            permMap.getValue(VitalsMetricType.HEART_RATE),
            permMap.getValue(VitalsMetricType.OXYGEN_SATURATION)
        )
        val clock = MutableClock(Instant.parse("2026-04-10T10:00:00Z"))
        val gateway = FakeVitalsGateway().apply {
            grantedPermissions = partialPerms
            snapshotProvider = {
                RawVitalsSnapshot(
                    grantedMetrics = setOf(
                        VitalsMetricType.SLEEP,
                        VitalsMetricType.HEART_RATE,
                        VitalsMetricType.OXYGEN_SATURATION
                    ),
                    sleepSessions = listOf(
                        RawSleepSession(
                            startTime = Instant.parse("2026-04-10T00:00:00Z"),
                            endTime = Instant.parse("2026-04-10T07:00:00Z"),
                            sourcePackage = "com.band"
                        )
                    ),
                    heartRateSamples = listOf(
                        RawHeartRateSample(Instant.parse("2026-04-10T08:00:00Z"), 72L, "com.band")
                    ),
                    oxygenSaturationSamples = listOf(
                        RawScalarSample(Instant.parse("2026-04-10T06:00:00Z"), 98.0, "com.band")
                    )
                )
            }
        }
        val repo = DefaultVitalsRepository(StubAppSettings(true), gateway, clock) { ZoneOffset.UTC }
        val result = repo.vitalsForDay(LocalDate.of(2026, 4, 10).toEpochDay())

        assertTrue(result is VitalsDayResult.Loaded)
        val loaded = result as VitalsDayResult.Loaded
        assertEquals(
            setOf(VitalsMetricType.SLEEP, VitalsMetricType.HEART_RATE, VitalsMetricType.OXYGEN_SATURATION),
            loaded.grantedMetrics
        )
        assertTrue(VitalsMetricType.BLOOD_GLUCOSE in loaded.missingMetrics)
        assertNotNull(loaded.summary.sleep)
        assertNotNull(loaded.summary.heartRate)
        assertNotNull(loaded.summary.oxygenSaturation)
        assertNull(loaded.summary.bloodPressure)
    }

    @Test
    fun oneTypeThrowsOthersStillSucceed() = runTest {
        val clock = MutableClock(Instant.parse("2026-04-10T10:00:00Z"))
        val gateway = FakeVitalsGateway().apply {
            snapshotProvider = {
                RawVitalsSnapshot(
                    grantedMetrics = setOf(VitalsMetricType.SLEEP, VitalsMetricType.HEART_RATE),
                    sleepSessions = listOf(
                        RawSleepSession(
                            startTime = Instant.parse("2026-04-10T01:00:00Z"),
                            endTime = Instant.parse("2026-04-10T06:30:00Z"),
                            sourcePackage = "com.band"
                        )
                    ),
                    failedMetrics = setOf(VitalsMetricType.BLOOD_GLUCOSE)
                )
            }
        }
        val repo = DefaultVitalsRepository(StubAppSettings(true), gateway, clock) { ZoneOffset.UTC }
        val day = LocalDate.of(2026, 4, 10).toEpochDay()

        val first = repo.vitalsForDay(day) as VitalsDayResult.Loaded
        assertNotNull(first.summary.sleep)
        assertEquals(setOf(VitalsMetricType.BLOOD_GLUCOSE), first.failedMetrics)
        assertEquals(1, gateway.readCalls)

        // Failed metric means partial failure is not cached across calls
        repo.vitalsForDay(day)
        assertEquals(2, gateway.readCalls)
    }

    @Test
    fun cacheUses60sTodayAnd10mCompletePastDay() = runTest {
        val today = LocalDate.of(2026, 4, 10)
        val yesterday = LocalDate.of(2026, 4, 9)
        val clock = MutableClock(Instant.parse("2026-04-10T12:00:00Z"))
        val gateway = FakeVitalsGateway().apply {
            snapshotProvider = {
                RawVitalsSnapshot(
                    grantedMetrics = setOf(VitalsMetricType.RESTING_HEART_RATE),
                    restingHeartRateSamples = listOf(
                        RawScalarSample(Instant.parse("2026-04-09T09:00:00Z"), 55.0, "com.band"),
                        RawScalarSample(Instant.parse("2026-04-10T09:00:00Z"), 58.0, "com.band")
                    )
                )
            }
        }
        val repo = DefaultVitalsRepository(StubAppSettings(true), gateway, clock) { ZoneOffset.UTC }

        // Today: 60s TTL
        assertTrue(repo.vitalsForDay(today.toEpochDay()) is VitalsDayResult.Loaded)
        clock.advanceSeconds(59)
        repo.vitalsForDay(today.toEpochDay())
        assertEquals(1, gateway.readCalls)
        clock.advanceSeconds(1)
        repo.vitalsForDay(today.toEpochDay())
        assertEquals(2, gateway.readCalls)
        repo.vitalsForDay(today.toEpochDay(), forceRefresh = true)
        assertEquals(3, gateway.readCalls)

        // Past complete day: 10m TTL
        repo.vitalsForDay(yesterday.toEpochDay())
        assertEquals(4, gateway.readCalls)
        clock.advanceSeconds(599)
        repo.vitalsForDay(yesterday.toEpochDay())
        assertEquals(4, gateway.readCalls)
        clock.advanceSeconds(1)
        repo.vitalsForDay(yesterday.toEpochDay())
        assertEquals(5, gateway.readCalls)
    }

    @Test
    fun incompleteYesterdayRefetchesAfter60s() = runTest {
        val day1 = LocalDate.of(2026, 4, 9).toEpochDay()
        val clock = MutableClock(Instant.parse("2026-04-09T23:55:00Z"))
        val gateway = FakeVitalsGateway()
        val repo = DefaultVitalsRepository(StubAppSettings(true), gateway, clock) { ZoneOffset.UTC }

        assertTrue(repo.vitalsForDay(day1) is VitalsDayResult.NoData)
        assertEquals(1, gateway.readCalls)

        clock.setInstant(Instant.parse("2026-04-10T00:01:00Z"))
        repo.vitalsForDay(day1)
        assertEquals(2, gateway.readCalls)

        // Complete now: cached for 10m
        clock.advanceSeconds(120)
        repo.vitalsForDay(day1)
        assertEquals(2, gateway.readCalls)
    }

    @Test
    fun errorAndNoPermNotCachedAndCancelRethrown() = runTest {
        val clock = MutableClock(Instant.parse("2026-04-10T12:00:00Z"))
        val gateway = FakeVitalsGateway()
        val repo = DefaultVitalsRepository(StubAppSettings(true), gateway, clock) { ZoneOffset.UTC }
        val day = LocalDate.of(2026, 4, 10).toEpochDay()

        gateway.readError = IllegalStateException("transient")
        assertEquals(VitalsDayResult.Error, repo.vitalsForDay(day))
        gateway.readError = null
        assertTrue(repo.vitalsForDay(day) is VitalsDayResult.NoData)
        assertEquals(2, gateway.readCalls)

        gateway.readError = CancellationException("cancelled")
        var caughtCancel = false
        try {
            repo.vitalsForDay(day, forceRefresh = true)
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue(caughtCancel)
    }
}
