package com.example.settings.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.healthconnect.hydration.data.HydrationSyncRepository
import com.example.healthconnect.hydration.domain.DefaultHydrationSyncCoordinator
import com.example.healthconnect.hydration.domain.HydrationDeleteResult
import com.example.healthconnect.hydration.domain.HydrationSyncCoordinator
import com.example.healthconnect.hydration.domain.HydrationSyncState
import com.example.healthconnect.hydration.domain.HydrationSyncStateStatus
import com.example.healthconnect.hydration.domain.HydrationSyncStatus
import com.example.healthconnect.hydration.domain.HydrationSyncTrigger
import com.example.healthconnect.hydration.domain.HydrationWriteResult
import com.example.healthconnect.hydration.domain.MappedHydrationRecord
import com.example.hydration.data.NoOpWaterLogRepository
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsHydrationSyncVmTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `defaults OFF with Sync now disabled and Remove exported available`() = runTest {
        val env = TestEnv()
        val vm = env.createViewModel()
        advanceUntilIdle()

        val ui = vm.hydrationExportUiState.value
        assertFalse(ui.writeEnabled)
        assertNull(ui.lastWriteTimeMs)
        assertEquals(HydrationSyncStateStatus.DISABLED, ui.syncStatus.state)
        assertFalse(ui.canSyncNow)
        assertTrue(ui.canRemoveExported)
        assertFalse(ui.showDeniedMessage)
        assertFalse(ui.showPermissionRemovedBanner)
    }

    @Test
    fun `toggle ON without permission stays OFF and requests only WRITE_HYDRATION then grant turns ON and triggers sync`() = runTest {
        val events = mutableListOf<String>()
        val settings = FakeSettings(initialEnabled = false, events = events)
        val gateway = FakeGateway(permissionGranted = false)
        val repo = FakeSyncRepo()
        val coordScope = TestScope(testDispatcher + SupervisorJob())
        val realCoordinator = DefaultHydrationSyncCoordinator(
            gateway = gateway,
            waterLogRepository = NoOpWaterLogRepository,
            hydrationSyncRepository = repo,
            appSettings = settings,
            scope = coordScope,
            clock = Clock.fixed(Instant.parse("2026-03-08T12:00:00Z"), ZoneOffset.UTC),
            zoneIdProvider = { ZoneOffset.UTC },
            waterLogChangeDebounceMs = 0L
        )
        realCoordinator.start()
        advanceUntilIdle()
        gateway.writeCalls = 0
        gateway.permissionCheckCalls = 0

        val vm = SettingsViewModel(
            appSettings = settings,
            healthConnectGateway = gateway,
            hydrationSyncCoordinator = realCoordinator,
            hydrationSyncRepository = repo
        )

        var launchedPerms: Set<String> = emptySet()
        vm.onHydrationWriteToggled(true) { launchedPerms = it }
        advanceUntilIdle()

        assertEquals(setOf("android.permission.health.WRITE_HYDRATION"), launchedPerms)
        assertFalse(settings.hcHydrationWriteEnabled.value)
        assertFalse(vm.hydrationExportUiState.value.writeEnabled)

        // User grants WRITE_HYDRATION in Health Connect permission sheet
        gateway.permissionGranted = true
        gateway.permissionCheckCalls = 0
        vm.onHealthConnectPermissionsResult(setOf("android.permission.health.WRITE_HYDRATION"))
        advanceUntilIdle()

        assertTrue(settings.hcHydrationWriteEnabled.value)
        assertTrue(vm.hydrationExportUiState.value.writeEnabled)
        assertFalse(vm.hydrationExportUiState.value.showDeniedMessage)
        assertTrue(
            "Granting WRITE_HYDRATION should enable coordinator sync",
            gateway.permissionCheckCalls >= 1
        )
        assertEquals(HydrationSyncStateStatus.IDLE, vm.hydrationExportUiState.value.syncStatus.state)

        coordScope.cancel()
    }

    @Test
    fun `denying WRITE_HYDRATION keeps switch OFF and shows neutral denied message`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = false)
        val vm = env.createViewModel()

        var launchCount = 0
        vm.onHydrationWriteToggled(true) { launchCount++ }
        advanceUntilIdle()
        assertEquals(1, launchCount)

        vm.onHealthConnectPermissionsResult(emptySet())
        advanceUntilIdle()

        assertFalse(env.settings.hcHydrationWriteEnabled.value)
        val ui = vm.hydrationExportUiState.value
        assertFalse(ui.writeEnabled)
        assertTrue(ui.showDeniedMessage)
        assertFalse(ui.showPermissionRemovedBanner)

        // Toggling OFF clears the denied note cleanly
        vm.onHydrationWriteToggled(false) {}
        advanceUntilIdle()
        assertFalse(vm.hydrationExportUiState.value.showDeniedMessage)
    }

    @Test
    fun `turning ON when permission already granted enables immediately without relaunching prompt`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = true)
        val vm = env.createViewModel()

        var launched = false
        vm.onHydrationWriteToggled(true) { launched = true }
        advanceUntilIdle()

        assertFalse(launched)
        assertTrue(env.settings.hcHydrationWriteEnabled.value)
        assertTrue(vm.hydrationExportUiState.value.writeEnabled)
        assertFalse(vm.hydrationExportUiState.value.showDeniedMessage)
    }

    @Test
    fun `turning OFF disables writing without deleting exported records`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        vm.onHydrationWriteToggled(false) {}
        advanceUntilIdle()

        assertFalse(env.settings.hcHydrationWriteEnabled.value)
        assertEquals(0, env.coordinator.removeAllCalls)
    }

    @Test
    fun `Sync now disabled while SYNCING or OFF and calls coordinator when enabled and idle`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.SYNCING)
        advanceUntilIdle()
        assertFalse(vm.hydrationExportUiState.value.canSyncNow)
        vm.onSyncHydrationNowClick()
        advanceUntilIdle()
        assertEquals(0, env.coordinator.syncNowCalls)

        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.IDLE)
        advanceUntilIdle()
        assertTrue(vm.hydrationExportUiState.value.canSyncNow)
        vm.onSyncHydrationNowClick()
        advanceUntilIdle()
        assertEquals(1, env.coordinator.syncNowCalls)

        env.settings.setHcHydrationWriteEnabled(false)
        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.DISABLED)
        advanceUntilIdle()
        assertFalse(vm.hydrationExportUiState.value.canSyncNow)
        vm.onSyncHydrationNowClick()
        advanceUntilIdle()
        assertEquals(1, env.coordinator.syncNowCalls)
    }

    @Test
    fun `Remove exported records works when switch OFF without touching setting and maps snackbar results`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = true)
        env.settings.setHcHydrationLastWriteMs(1_765_000_000_000L)
        env.repo.syncedCount.value = 12
        env.repo.pendingCount.value = 2
        val vm = env.createViewModel()
        advanceUntilIdle()
        env.events.clear()

        assertTrue(vm.hydrationExportUiState.value.canRemoveExported)
        vm.onRemoveExportedHydrationClick()
        advanceUntilIdle()

        assertEquals(listOf("removeAll"), env.events)
        assertEquals(0, env.settings.setEnabledCalls)
        assertFalse(env.settings.hcHydrationWriteEnabled.value)
        assertEquals(0, env.coordinator.syncNowCalls)
        assertEquals(0, env.coordinator.runCalls)
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
        assertEquals(1, env.coordinator.removeAllCalls)
        assertEquals(HydrationExportSnackbarResult.REMOVED_SUCCESS, vm.hydrationSnackbarResult.value)
        vm.consumeHydrationSnackbarResult()
        assertNull(vm.hydrationSnackbarResult.value)

        env.coordinator.nextRemoveResult = HydrationSyncStatus(state = HydrationSyncStateStatus.NO_PERMISSION)
        vm.onRemoveExportedHydrationClick()
        advanceUntilIdle()
        assertEquals(HydrationExportSnackbarResult.REMOVE_NO_PERMISSION, vm.hydrationSnackbarResult.value)
        vm.consumeHydrationSnackbarResult()

        env.coordinator.nextRemoveResult = HydrationSyncStatus(state = HydrationSyncStateStatus.UNAVAILABLE)
        vm.onRemoveExportedHydrationClick()
        advanceUntilIdle()
        assertEquals(HydrationExportSnackbarResult.UNAVAILABLE, vm.hydrationSnackbarResult.value)
        vm.consumeHydrationSnackbarResult()

        env.coordinator.nextRemoveResult = HydrationSyncStatus(state = HydrationSyncStateStatus.ERROR)
        vm.onRemoveExportedHydrationClick()
        advanceUntilIdle()
        assertEquals(HydrationExportSnackbarResult.REMOVE_ERROR, vm.hydrationSnackbarResult.value)
    }

    @Test
    fun `Remove exported records while switch ON disables setting BEFORE removeAll and triggers no sync`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        env.settings.setHcHydrationLastWriteMs(1_765_000_000_000L)
        val vm = env.createViewModel()
        advanceUntilIdle()
        env.events.clear()

        assertTrue(vm.hydrationExportUiState.value.writeEnabled)
        vm.onRemoveExportedHydrationClick()
        advanceUntilIdle()

        assertEquals(listOf("setEnabled(false)", "removeAll"), env.events)
        assertEquals(1, env.settings.setEnabledCalls)
        assertFalse(env.settings.hcHydrationWriteEnabled.value)
        assertFalse(vm.hydrationExportUiState.value.writeEnabled)
        assertEquals(HydrationSyncStateStatus.DISABLED, vm.hydrationExportUiState.value.syncStatus.state)
        assertEquals(1, env.coordinator.removeAllCalls)
        assertEquals(0, env.coordinator.syncNowCalls)
        assertEquals(0, env.coordinator.runCalls)
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
        assertEquals(HydrationExportSnackbarResult.REMOVED_SUCCESS, vm.hydrationSnackbarResult.value)

        // Resuming Settings afterward triggers no sync because setting is now OFF
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
    }

    @Test
    fun `NO_PERMISSION banner shown only when setting ON and status NO_PERMISSION`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = false)
        val vm = env.createViewModel()
        advanceUntilIdle()

        // OFF + NO_PERMISSION -> banner hidden
        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.NO_PERMISSION)
        advanceUntilIdle()
        assertFalse(vm.hydrationExportUiState.value.showPermissionRemovedBanner)

        // ON + non-NO_PERMISSION states -> banner hidden
        env.settings.setHcHydrationWriteEnabled(true)
        for (nonBannerState in listOf(
            HydrationSyncStateStatus.DISABLED,
            HydrationSyncStateStatus.IDLE,
            HydrationSyncStateStatus.SYNCING,
            HydrationSyncStateStatus.UNAVAILABLE,
            HydrationSyncStateStatus.ERROR
        )) {
            env.coordinator.mutableStatus.value = HydrationSyncStatus(state = nonBannerState)
            advanceUntilIdle()
            assertFalse("Banner should be hidden for $nonBannerState", vm.hydrationExportUiState.value.showPermissionRemovedBanner)
        }

        // ON + NO_PERMISSION -> banner shown
        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.NO_PERMISSION)
        advanceUntilIdle()
        assertTrue(vm.hydrationExportUiState.value.showPermissionRemovedBanner)

        // Re-requesting permission and granting triggers sync request
        var launchedPerms: Set<String> = emptySet()
        vm.onRequestHydrationPermissionClick { launchedPerms = it }
        advanceUntilIdle()
        assertEquals(setOf("android.permission.health.WRITE_HYDRATION"), launchedPerms)

        vm.onHealthConnectPermissionsResult(setOf("android.permission.health.WRITE_HYDRATION"))
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.contains(HydrationSyncTrigger.MANUAL))
    }

    @Test
    fun `resume triggers APP_RESUME sync only when enabled and not currently syncing`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        // Disabled -> resume triggers no sync
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.isEmpty())

        // Enabled + SYNCING -> resume skips duplicate trigger
        env.settings.setHcHydrationWriteEnabled(true)
        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.SYNCING)
        advanceUntilIdle()
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.isEmpty())

        // Enabled + IDLE -> resume triggers APP_RESUME
        env.coordinator.mutableStatus.value = HydrationSyncStatus(state = HydrationSyncStateStatus.IDLE)
        advanceUntilIdle()
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertEquals(listOf(HydrationSyncTrigger.APP_RESUME), env.coordinator.requestedTriggers)
    }

    @Test
    fun `counts and last write timestamp reflect repository and settings updates`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        env.repo.syncedCount.value = 18
        env.repo.pendingCount.value = 3
        env.settings.setHcHydrationLastWriteMs(1_765_600_000_000L)
        env.coordinator.mutableStatus.value = HydrationSyncStatus(
            state = HydrationSyncStateStatus.ERROR,
            lastWriteTimeMs = 1_765_600_000_000L,
            pendingCount = 3
        )
        advanceUntilIdle()

        val ui = vm.hydrationExportUiState.value
        assertEquals(18, ui.exportedCount)
        assertEquals(3, ui.pendingCount)
        assertEquals(1_765_600_000_000L, ui.lastWriteTimeMs)
        assertEquals(HydrationSyncStateStatus.ERROR, ui.syncStatus.state)
    }

    private class TestEnv(
        initialEnabled: Boolean = false,
        permissionGranted: Boolean = false
    ) {
        val events = mutableListOf<String>()
        val settings = FakeSettings(initialEnabled, events)
        val gateway = FakeGateway(permissionGranted)
        val coordinator = FakeCoordinator(initialEnabled, events)
        val repo = FakeSyncRepo()

        fun createViewModel(): SettingsViewModel = SettingsViewModel(
            appSettings = settings,
            healthConnectGateway = gateway,
            hydrationSyncCoordinator = coordinator,
            hydrationSyncRepository = repo
        )
    }

    private class FakeSettings(
        initialEnabled: Boolean,
        private val events: MutableList<String>
    ) : AppSettings {
        var setEnabledCalls = 0
        private val _writeEnabled = MutableStateFlow(initialEnabled)
        override val hcHydrationWriteEnabled: StateFlow<Boolean> = _writeEnabled.asStateFlow()
        override fun setHcHydrationWriteEnabled(enabled: Boolean) {
            setEnabledCalls++
            events.add("setEnabled($enabled)")
            _writeEnabled.value = enabled
        }

        private val _lastWriteMs = MutableStateFlow<Long?>(null)
        override val hcHydrationLastWriteMs: StateFlow<Long?> = _lastWriteMs.asStateFlow()
        override fun setHcHydrationLastWriteMs(timestampMs: Long?) {
            _lastWriteMs.value = timestampMs
        }

        override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun setThemeMode(mode: ThemeMode) {}
        override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
        override fun updateProfileSettings(settings: ProfileSettings) {}
        override val profileSaved: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setProfileSaved(saved: Boolean) {}
        override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(true)
        override fun setFirstRunDone(done: Boolean) {}
        override fun isFirstRunDoneSync(): Boolean = true
        override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
        override fun setCalorieTargetKcal(target: Double?) {}
        override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setEnergyMigrationPromptDone(done: Boolean) {}
        override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setFoodSourceFilter(source: String) {}
        override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
        override fun setExerciseSourceFilter(source: String) {}
        override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
        override fun setWorkoutsTabMode(mode: WorkoutsTabMode) {}
        override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuscleMapCollapsed(collapsed: Boolean) {}
        override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) {}
    }

    private class FakeGateway(
        var permissionGranted: Boolean,
        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
    ) : HealthConnectGateway {
        var permissionCheckCalls = 0
        var writeCalls = 0

        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
            error("unused")
        override fun createHealthConnectSettingsIntent(): Intent = error("unused")
        override suspend fun getAvailability(): HealthConnectAvailability = availability
        override suspend fun getGrantedPermissions(): Set<String> =
            if (permissionGranted) setOf(hydrationWritePermission()) else emptySet()
        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            error("unused")
        override suspend fun hasHydrationWritePermission(): Boolean {
            permissionCheckCalls++
            return permissionGranted
        }
        override suspend fun writeHydrationRecords(
            records: List<MappedHydrationRecord>,
            versions: Map<Long, Long>
        ): HydrationWriteResult {
            writeCalls++
            return HydrationWriteResult.Completed(emptyList())
        }
        override suspend fun deleteHydrationByClientIds(clientRecordIds: List<String>): HydrationDeleteResult =
            HydrationDeleteResult.Completed(emptyList())
        override suspend fun deleteAllOwnHydrationRecords(): HydrationDeleteResult =
            HydrationDeleteResult.Completed(emptyList())
    }

    private class FakeCoordinator(
        initialEnabled: Boolean,
        private val events: MutableList<String>
    ) : HydrationSyncCoordinator {
        val mutableStatus = MutableStateFlow(
            HydrationSyncStatus(
                state = if (initialEnabled) HydrationSyncStateStatus.IDLE else HydrationSyncStateStatus.DISABLED
            )
        )
        override val status: StateFlow<HydrationSyncStatus> = mutableStatus.asStateFlow()

        val requestedTriggers = mutableListOf<HydrationSyncTrigger>()
        var runCalls = 0
        var syncNowCalls = 0
        var removeAllCalls = 0
        var nextRemoveResult = HydrationSyncStatus(state = HydrationSyncStateStatus.DISABLED)

        override fun start() {}
        override fun requestSync(trigger: HydrationSyncTrigger) {
            requestedTriggers.add(trigger)
        }
        override suspend fun run(trigger: HydrationSyncTrigger): HydrationSyncStatus {
            runCalls++
            return mutableStatus.value
        }
        override suspend fun syncNow(): HydrationSyncStatus {
            syncNowCalls++
            return mutableStatus.value
        }
        override suspend fun removeAllExportedRecords(): HydrationSyncStatus {
            removeAllCalls++
            events.add("removeAll")
            mutableStatus.value = nextRemoveResult
            return nextRemoveResult
        }
    }

    private class FakeSyncRepo : HydrationSyncRepository {
        val syncedCount = MutableStateFlow(0)
        val pendingCount = MutableStateFlow(0)

        override fun observeAll(): Flow<List<HydrationSyncState>> = flowOf(emptyList())
        override fun observePendingCount(): Flow<Int> = pendingCount.asStateFlow()
        override fun observeSyncedCount(): Flow<Int> = syncedCount.asStateFlow()
        override suspend fun getAllSync(): List<HydrationSyncState> = emptyList()
        override suspend fun getByEntryIdSync(entryId: Long): HydrationSyncState? = null
        override suspend fun getPendingSync(): List<HydrationSyncState> = emptyList()
        override suspend fun upsert(state: HydrationSyncState) {}
        override suspend fun upsertAll(states: List<HydrationSyncState>) {}
        override suspend fun deleteByEntryId(entryId: Long) {}
        override suspend fun deleteByEntryIds(entryIds: List<Long>) {}
        override suspend fun clearAll() {}
        override suspend fun countAllSync(): Int = 0
    }
}
