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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class TrackerCacheCompleteTest {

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

    private class StubSettings : AppSettings {
        override val trackerEnergyEnabled: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setTrackerEnergyEnabled(enabled: Boolean) {}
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

    private class FakeGateway : HealthConnectGateway {
        var activeKcal: Double? = 100.0
        var readCalls = 0
        var lastWindow: Pair<Instant, Instant>? = null

        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.ACTIVE_CALORIES"
        override fun distancePermission(): String = "perm.DISTANCE"
        override fun exercisePermission(): String = "perm.EXERCISE"
        override fun totalCaloriesPermission(): String = "perm.TOTAL_CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
            error("unused")
        override fun createHealthConnectSettingsIntent(): Intent = error("unused")
        override suspend fun getAvailability() = HealthConnectAvailability.AVAILABLE
        override suspend fun getGrantedPermissions() = setOf("perm.ACTIVE_CALORIES")
        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            error("unused")

        override suspend fun readActiveCaloriesKcal(startTime: Instant, endTime: Instant): Double? {
            readCalls++
            lastWindow = startTime to endTime
            return activeKcal
        }
    }

    @Test
    fun incompleteYesterdayRefetchesAfter60Seconds() = runTest {
        val day1 = LocalDate.of(2026, 4, 9).toEpochDay()
        val clock = MutableClock(Instant.parse("2026-04-09T23:55:00Z"))
        val gateway = FakeGateway().apply { activeKcal = 200.0 }
        val repo = DefaultTrackerEnergyRepository(StubSettings(), gateway, clock) { ZoneOffset.UTC }

        // Read before midnight -> incomplete entry
        val first = repo.activeKcalForDay(day1)
        assertEquals(TrackerEnergyResult.Value(200.0, Instant.parse("2026-04-09T23:55:00Z")), first)
        assertEquals(1, gateway.readCalls)

        // Advance past midnight into day2, only 65 seconds after caching -> incomplete uses 60 s TTL!
        clock.advanceSeconds(5 * 60 + 5) // 00:00:05
        gateway.activeKcal = 260.0
        val refreshed = repo.activeKcalForDay(day1)
        assertEquals(TrackerEnergyResult.Value(260.0, Instant.parse("2026-04-10T00:00:05Z")), refreshed)
        assertEquals(2, gateway.readCalls)
        assertEquals(24L, Duration.between(gateway.lastWindow!!.first, gateway.lastWindow!!.second).toHours())
    }

    @Test
    fun completePastDayUsesTenMinuteCacheTtl() = runTest {
        val day1 = LocalDate.of(2026, 4, 9).toEpochDay()
        val clock = MutableClock(Instant.parse("2026-04-10T00:02:00Z"))
        val gateway = FakeGateway().apply { activeKcal = 310.0 }
        val repo = DefaultTrackerEnergyRepository(StubSettings(), gateway, clock) { ZoneOffset.UTC }

        val first = repo.activeKcalForDay(day1)
        assertEquals(1, gateway.readCalls)

        clock.advanceSeconds(540) // 9 minutes later -> still within 10-minute TTL
        gateway.activeKcal = 999.0
        assertEquals(first, repo.activeKcalForDay(day1))
        assertEquals(1, gateway.readCalls)

        clock.advanceSeconds(60) // 10 minutes total -> expired
        val refreshed = repo.activeKcalForDay(day1)
        assertEquals(TrackerEnergyResult.Value(999.0, clock.instant()), refreshed)
        assertEquals(2, gateway.readCalls)
    }

    @Test
    fun midnightCrossTriggersRefreshOfYesterday() = runTest {
        val day1 = LocalDate.of(2026, 4, 9).toEpochDay()
        val clock = MutableClock(Instant.parse("2026-04-09T23:59:30Z"))
        val gateway = FakeGateway().apply { activeKcal = 120.0 }
        val repo = DefaultTrackerEnergyRepository(StubSettings(), gateway, clock) { ZoneOffset.UTC }

        repo.activeKcalForDay(day1)
        assertEquals(1, gateway.readCalls)

        // 40s later on day2: still < 60s -> cached
        clock.advanceSeconds(40) // 00:00:10 on Apr 10
        assertEquals(TrackerEnergyResult.Value(120.0, Instant.parse("2026-04-09T23:59:30Z")), repo.activeKcalForDay(day1))
        assertEquals(1, gateway.readCalls)

        // +25s later (total 65s >= 60s) -> refetched even though it's now a past day!
        clock.advanceSeconds(25) // 00:00:35 on Apr 10
        gateway.activeKcal = 155.0
        val completed = repo.activeKcalForDay(day1)
        assertEquals(TrackerEnergyResult.Value(155.0, Instant.parse("2026-04-10T00:00:35Z")), completed)
        assertEquals(2, gateway.readCalls)

        // Now cached as complete -> 5 minutes later still cached under 10-minute TTL
        clock.advanceSeconds(300)
        gateway.activeKcal = 999.0
        assertEquals(completed, repo.activeKcalForDay(day1))
        assertEquals(2, gateway.readCalls)
    }
}
