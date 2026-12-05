package com.example.energy.data

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class TrackerEnergyRepoTest {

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

    private class StubAppSettings(enabled: Boolean = true) : AppSettings {
        private val _trackerEnabled = MutableStateFlow(enabled)
        override val trackerEnergyEnabled: StateFlow<Boolean> = _trackerEnabled
        override fun setTrackerEnergyEnabled(enabled: Boolean) {
            _trackerEnabled.value = enabled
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

    private class FakeHealthConnectGateway : HealthConnectGateway {
        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
        var grantedPermissions: Set<String> = setOf("perm.ACTIVE_CALORIES")
        var activeCaloriesResponse: Double? = 320.0
        var throwOnRead: Throwable? = null
        var availabilityChecks = 0
        var permissionChecks = 0
        var readCalls = 0
        var lastWindow: Pair<Instant, Instant>? = null

        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.ACTIVE_CALORIES"
        override fun distancePermission(): String = "perm.DISTANCE"
        override fun exercisePermission(): String = "perm.EXERCISE"
        override fun totalCaloriesPermission(): String = "perm.TOTAL_CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> {
            error("Unused in pure-JVM repository test")
        }
        override fun createHealthConnectSettingsIntent(): Intent {
            error("Unused in pure-JVM repository test")
        }

        override suspend fun getAvailability(): HealthConnectAvailability {
            availabilityChecks++
            return availability
        }

        override suspend fun getGrantedPermissions(): Set<String> {
            permissionChecks++
            return grantedPermissions
        }

        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals {
            error("Unused in pure-JVM repository test")
        }

        override suspend fun readActiveCaloriesKcal(startTime: Instant, endTime: Instant): Double? {
            readCalls++
            lastWindow = startTime to endTime
            throwOnRead?.let { throw it }
            return activeCaloriesResponse
        }
    }

    private val utc = ZoneOffset.UTC
    private val defaultNow = Instant.parse("2026-04-10T15:30:00Z")
    private val todayEpochDay = LocalDate.of(2026, 4, 10).toEpochDay()
    private val yesterdayEpochDay = LocalDate.of(2026, 4, 9).toEpochDay()

    private fun createRepo(
        enabled: Boolean = true,
        now: Instant = defaultNow,
        zone: ZoneId = utc,
        gateway: FakeHealthConnectGateway = FakeHealthConnectGateway(),
        settings: StubAppSettings = StubAppSettings(enabled),
        clock: MutableClock = MutableClock(now, zone)
    ): Triple<DefaultTrackerEnergyRepository, FakeHealthConnectGateway, MutableClock> {
        val repo = DefaultTrackerEnergyRepository(
            appSettings = settings,
            healthConnectGateway = gateway,
            clock = clock,
            zoneIdProvider = { zone }
        )
        return Triple(repo, gateway, clock)
    }

    @Test
    fun switchOffReturnsDisabledWithoutCheckingHealth() = runTest {
        val (repo, gateway, _) = createRepo(enabled = false)
        assertEquals(TrackerEnergyResult.Disabled, repo.activeKcalForDay(todayEpochDay))
        assertEquals(0, gateway.availabilityChecks)
        assertEquals(0, gateway.permissionChecks)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun unavailableHealthConnectReturnsUnavailable() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.availability = HealthConnectAvailability.UNAVAILABLE
        assertEquals(TrackerEnergyResult.Unavailable, repo.activeKcalForDay(todayEpochDay))
        gateway.availability = HealthConnectAvailability.UPDATE_REQUIRED
        assertEquals(TrackerEnergyResult.Unavailable, repo.activeKcalForDay(todayEpochDay))
        assertEquals(0, gateway.permissionChecks)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun missingActiveCaloriesPermReturnsNoPermission() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.grantedPermissions = setOf(gateway.stepsPermission())
        assertEquals(TrackerEnergyResult.NoPermission, repo.activeKcalForDay(todayEpochDay))
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun pastDayCalculatesFullLocalDayWindow() = runTest {
        val (repo, gateway, _) = createRepo()
        repo.activeKcalForDay(yesterdayEpochDay)
        val (start, end) = gateway.lastWindow!!
        assertEquals(Instant.parse("2026-04-09T00:00:00Z"), start)
        assertEquals(Instant.parse("2026-04-10T00:00:00Z"), end)
        assertEquals(24L, Duration.between(start, end).toHours())
    }

    @Test
    fun todayCalculatesWindowUpToNow() = runTest {
        val (repo, gateway, _) = createRepo()
        repo.activeKcalForDay(todayEpochDay)
        val (start, end) = gateway.lastWindow!!
        assertEquals(Instant.parse("2026-04-10T00:00:00Z"), start)
        assertEquals(defaultNow, end)
    }

    @Test
    fun futureDayReturnsNoData() = runTest {
        val (repo, gateway, _) = createRepo()
        val futureEpochDay = LocalDate.of(2026, 4, 11).toEpochDay()
        val result = repo.activeKcalForDay(futureEpochDay)
        assertEquals(TrackerEnergyResult.NoData(defaultNow), result)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun dstSpringDayHas23HourWindow() = runTest {
        val berlin = ZoneId.of("Europe/Berlin")
        val nowAfter = Instant.parse("2026-03-30T12:00:00Z")
        val (repo, gateway, _) = createRepo(now = nowAfter, zone = berlin)
        val springDay = LocalDate.of(2026, 3, 29).toEpochDay()
        repo.activeKcalForDay(springDay)
        val (start, end) = gateway.lastWindow!!
        assertEquals(23L, Duration.between(start, end).toHours())
    }

    @Test
    fun dstAutumnDayHas25HourWindow() = runTest {
        val berlin = ZoneId.of("Europe/Berlin")
        val nowAfter = Instant.parse("2026-10-26T12:00:00Z")
        val (repo, gateway, _) = createRepo(now = nowAfter, zone = berlin)
        val autumnDay = LocalDate.of(2026, 10, 25).toEpochDay()
        repo.activeKcalForDay(autumnDay)
        val (start, end) = gateway.lastWindow!!
        assertEquals(25L, Duration.between(start, end).toHours())
    }

    @Test
    fun nullActiveCaloriesReturnsNoData() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.activeCaloriesResponse = null
        assertEquals(TrackerEnergyResult.NoData(defaultNow), repo.activeKcalForDay(todayEpochDay))
    }

    @Test
    fun negativeKcalClampedToZeroValue() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.activeCaloriesResponse = -42.5
        assertEquals(TrackerEnergyResult.Value(0.0, defaultNow), repo.activeKcalForDay(todayEpochDay))
        gateway.activeCaloriesResponse = 0.0
        assertEquals(
            TrackerEnergyResult.Value(0.0, defaultNow),
            repo.activeKcalForDay(todayEpochDay, forceRefresh = true)
        )
    }

    @Test
    fun excessiveKcalReturnsError() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.activeCaloriesResponse = 20_000.0
        assertEquals(TrackerEnergyResult.Error, repo.activeKcalForDay(todayEpochDay))
        gateway.activeCaloriesResponse = 25_000.0
        assertEquals(TrackerEnergyResult.Error, repo.activeKcalForDay(todayEpochDay))
    }

    @Test
    fun cancellationExceptionRethrown() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.throwOnRead = CancellationException("cancelled")
        var caught = false
        try {
            repo.activeKcalForDay(todayEpochDay)
        } catch (_: CancellationException) {
            caught = true
        }
        assertTrue("CancellationException must be rethrown", caught)
    }

    @Test
    fun genericExceptionReturnsError() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.throwOnRead = IllegalStateException("ipc crash")
        assertEquals(TrackerEnergyResult.Error, repo.activeKcalForDay(todayEpochDay))
    }

    @Test
    fun validResultCachedWithinTtl() = runTest {
        val (repo, gateway, clock) = createRepo()
        gateway.activeCaloriesResponse = 250.0
        val firstToday = repo.activeKcalForDay(todayEpochDay)
        clock.advanceSeconds(59)
        gateway.activeCaloriesResponse = 999.0
        assertEquals(firstToday, repo.activeKcalForDay(todayEpochDay))
        assertEquals(1, gateway.readCalls)

        gateway.activeCaloriesResponse = 410.0
        val firstPast = repo.activeKcalForDay(yesterdayEpochDay)
        clock.advanceSeconds(540)
        gateway.activeCaloriesResponse = 888.0
        assertEquals(firstPast, repo.activeKcalForDay(yesterdayEpochDay))
        assertEquals(2, gateway.readCalls)
    }

    @Test
    fun expiredCacheFetchesAgain() = runTest {
        val (repo, gateway, clock) = createRepo()
        gateway.activeCaloriesResponse = 200.0
        repo.activeKcalForDay(todayEpochDay)
        clock.advanceSeconds(60)
        gateway.activeCaloriesResponse = 350.0
        assertEquals(
            TrackerEnergyResult.Value(350.0, clock.instant()),
            repo.activeKcalForDay(todayEpochDay)
        )
        assertEquals(2, gateway.readCalls)

        gateway.activeCaloriesResponse = 500.0
        repo.activeKcalForDay(yesterdayEpochDay)
        clock.advanceSeconds(600)
        gateway.activeCaloriesResponse = 525.0
        assertEquals(
            TrackerEnergyResult.Value(525.0, clock.instant()),
            repo.activeKcalForDay(yesterdayEpochDay)
        )
        assertEquals(4, gateway.readCalls)
    }

    @Test
    fun forceRefreshBypassesCache() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.activeCaloriesResponse = 100.0
        repo.activeKcalForDay(todayEpochDay)
        gateway.activeCaloriesResponse = 275.0
        val refreshed = repo.activeKcalForDay(todayEpochDay, forceRefresh = true)
        assertEquals(TrackerEnergyResult.Value(275.0, defaultNow), refreshed)
        assertEquals(2, gateway.readCalls)
    }

    @Test
    fun errorAndNoPermissionNotCached() = runTest {
        val (repo, gateway, _) = createRepo()
        gateway.grantedPermissions = emptySet()
        assertEquals(TrackerEnergyResult.NoPermission, repo.activeKcalForDay(todayEpochDay))

        gateway.grantedPermissions = setOf(gateway.activeCaloriesPermission())
        gateway.throwOnRead = IllegalStateException("transient")
        assertEquals(TrackerEnergyResult.Error, repo.activeKcalForDay(todayEpochDay))

        gateway.throwOnRead = null
        gateway.activeCaloriesResponse = 310.0
        assertEquals(
            TrackerEnergyResult.Value(310.0, defaultNow),
            repo.activeKcalForDay(todayEpochDay)
        )
        assertEquals(2, gateway.readCalls)
    }
}
