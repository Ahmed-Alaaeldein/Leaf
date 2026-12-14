package com.example.settings.ui

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import com.example.healthconnect.nutrition.data.NutritionSyncRepository
import com.example.healthconnect.nutrition.domain.NutritionSyncCoordinator
import com.example.healthconnect.nutrition.domain.NutritionSyncState
import com.example.healthconnect.nutrition.domain.NutritionSyncStateStatus
import com.example.healthconnect.nutrition.domain.NutritionSyncStatus
import com.example.healthconnect.nutrition.domain.NutritionSyncTrigger
import com.example.settings.data.AppSettings
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsNutritionSyncVmTest {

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

        val ui = vm.nutritionExportUiState.value
        assertFalse(ui.writeEnabled)
        assertNull(ui.lastWriteTimeMs)
        assertEquals(NutritionSyncStateStatus.DISABLED, ui.syncStatus.state)
        assertFalse(ui.canSyncNow)
        assertTrue(ui.canRemoveExported)
        assertFalse(ui.showDeniedMessage)
        assertFalse(ui.showPermissionRemovedBanner)
    }

    @Test
    fun `turning ON requests WRITE_NUTRITION keeps switch OFF until granted then enables`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = false)
        val vm = env.createViewModel()

        var launchedPerms: Set<String> = emptySet()
        vm.onNutritionWriteToggled(true) { launchedPerms = it }
        advanceUntilIdle()

        assertEquals(setOf("android.permission.health.WRITE_NUTRITION"), launchedPerms)
        assertFalse(env.settings.hcNutritionWriteEnabled.value)
        assertFalse(vm.nutritionExportUiState.value.writeEnabled)

        // User grants WRITE_NUTRITION in Health Connect permission sheet
        env.gateway.permissionGranted = true
        vm.onHealthConnectPermissionsResult(setOf("android.permission.health.WRITE_NUTRITION"))
        advanceUntilIdle()

        assertTrue(env.settings.hcNutritionWriteEnabled.value)
        assertTrue(vm.nutritionExportUiState.value.writeEnabled)
        assertFalse(vm.nutritionExportUiState.value.showDeniedMessage)
    }

    @Test
    fun `denying WRITE_NUTRITION keeps switch OFF and shows neutral denied message`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = false)
        val vm = env.createViewModel()

        var launchCount = 0
        vm.onNutritionWriteToggled(true) { launchCount++ }
        advanceUntilIdle()
        assertEquals(1, launchCount)

        // User denies
        vm.onHealthConnectPermissionsResult(emptySet())
        advanceUntilIdle()

        assertFalse(env.settings.hcNutritionWriteEnabled.value)
        val ui = vm.nutritionExportUiState.value
        assertFalse(ui.writeEnabled)
        assertTrue(ui.showDeniedMessage)
        assertFalse(ui.showPermissionRemovedBanner)

        // Toggling OFF clears the denied note cleanly
        vm.onNutritionWriteToggled(false) {}
        advanceUntilIdle()
        assertFalse(vm.nutritionExportUiState.value.showDeniedMessage)
    }

    @Test
    fun `turning ON when permission already granted enables immediately without relaunching prompt`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = true)
        val vm = env.createViewModel()

        var launched = false
        vm.onNutritionWriteToggled(true) { launched = true }
        advanceUntilIdle()

        assertFalse(launched)
        assertTrue(env.settings.hcNutritionWriteEnabled.value)
        assertTrue(vm.nutritionExportUiState.value.writeEnabled)
        assertFalse(vm.nutritionExportUiState.value.showDeniedMessage)
    }

    @Test
    fun `turning OFF disables writing without deleting exported records`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        vm.onNutritionWriteToggled(false) {}
        advanceUntilIdle()

        assertFalse(env.settings.hcNutritionWriteEnabled.value)
        assertEquals(0, env.coordinator.removeAllCalls)
    }

    @Test
    fun `Sync now disabled while SYNCING or OFF and calls coordinator when enabled and idle`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        // Currently SYNCING -> disabled and click is ignored
        env.coordinator.mutableStatus.value = NutritionSyncStatus(state = NutritionSyncStateStatus.SYNCING)
        advanceUntilIdle()
        assertFalse(vm.nutritionExportUiState.value.canSyncNow)
        vm.onSyncNutritionNowClick()
        advanceUntilIdle()
        assertEquals(0, env.coordinator.syncNowCalls)

        // Returns to IDLE -> enabled and click triggers syncNow()
        env.coordinator.mutableStatus.value = NutritionSyncStatus(state = NutritionSyncStateStatus.IDLE)
        advanceUntilIdle()
        assertTrue(vm.nutritionExportUiState.value.canSyncNow)
        vm.onSyncNutritionNowClick()
        advanceUntilIdle()
        assertEquals(1, env.coordinator.syncNowCalls)

        // Turned OFF -> disabled
        env.settings.setHcNutritionWriteEnabled(false)
        env.coordinator.mutableStatus.value = NutritionSyncStatus(state = NutritionSyncStateStatus.DISABLED)
        advanceUntilIdle()
        assertFalse(vm.nutritionExportUiState.value.canSyncNow)
        vm.onSyncNutritionNowClick()
        advanceUntilIdle()
        assertEquals(1, env.coordinator.syncNowCalls)
    }

    @Test
    fun `Remove exported records works even when switch OFF without touching setting and triggers no sync`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = true)
        env.settings.setHcNutritionLastWriteMs(1_765_000_000_000L)
        env.repo.syncedCount.value = 12
        env.repo.pendingCount.value = 2
        val vm = env.createViewModel()
        advanceUntilIdle()
        env.events.clear()

        assertTrue(vm.nutritionExportUiState.value.canRemoveExported)
        vm.onRemoveExportedNutritionClick()
        advanceUntilIdle()

        assertEquals(listOf("removeAll"), env.events)
        assertEquals(0, env.settings.setEnabledCalls)
        assertFalse(env.settings.hcNutritionWriteEnabled.value)
        assertEquals(0, env.coordinator.syncNowCalls)
        assertEquals(0, env.coordinator.runCalls)
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
        assertEquals(1, env.coordinator.removeAllCalls)
        assertEquals(NutritionExportSnackbarResult.REMOVED_SUCCESS, vm.nutritionSnackbarResult.value)
        vm.consumeNutritionSnackbarResult()
        assertNull(vm.nutritionSnackbarResult.value)

        // NO_PERMISSION -> REMOVE_NO_PERMISSION
        env.coordinator.nextRemoveResult = NutritionSyncStatus(state = NutritionSyncStateStatus.NO_PERMISSION)
        vm.onRemoveExportedNutritionClick()
        advanceUntilIdle()
        assertEquals(NutritionExportSnackbarResult.REMOVE_NO_PERMISSION, vm.nutritionSnackbarResult.value)
        vm.consumeNutritionSnackbarResult()

        // UNAVAILABLE -> UNAVAILABLE
        env.coordinator.nextRemoveResult = NutritionSyncStatus(state = NutritionSyncStateStatus.UNAVAILABLE)
        vm.onRemoveExportedNutritionClick()
        advanceUntilIdle()
        assertEquals(NutritionExportSnackbarResult.UNAVAILABLE, vm.nutritionSnackbarResult.value)
        vm.consumeNutritionSnackbarResult()

        // ERROR -> REMOVE_ERROR
        env.coordinator.nextRemoveResult = NutritionSyncStatus(state = NutritionSyncStateStatus.ERROR)
        vm.onRemoveExportedNutritionClick()
        advanceUntilIdle()
        assertEquals(NutritionExportSnackbarResult.REMOVE_ERROR, vm.nutritionSnackbarResult.value)
    }

    @Test
    fun `Remove exported records while switch ON disables setting BEFORE removeAll and triggers no sync`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        env.settings.setHcNutritionLastWriteMs(1_765_000_000_000L)
        val vm = env.createViewModel()
        advanceUntilIdle()
        env.events.clear()

        assertTrue(vm.nutritionExportUiState.value.writeEnabled)
        vm.onRemoveExportedNutritionClick()
        advanceUntilIdle()

        assertEquals(listOf("setEnabled(false)", "removeAll"), env.events)
        assertEquals(1, env.settings.setEnabledCalls)
        assertFalse(env.settings.hcNutritionWriteEnabled.value)
        assertFalse(vm.nutritionExportUiState.value.writeEnabled)
        assertEquals(NutritionSyncStateStatus.DISABLED, vm.nutritionExportUiState.value.syncStatus.state)
        assertEquals(1, env.coordinator.removeAllCalls)
        assertEquals(0, env.coordinator.syncNowCalls)
        assertEquals(0, env.coordinator.runCalls)
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
        assertEquals(NutritionExportSnackbarResult.REMOVED_SUCCESS, vm.nutritionSnackbarResult.value)

        // Even resuming Settings afterward triggers no sync because setting is now OFF
        vm.onSettingsResumed()
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.isEmpty())
        assertEquals(0, env.coordinator.syncNowCalls)
        assertEquals(0, env.coordinator.runCalls)
    }

    @Test
    fun `NO_PERMISSION banner shown only when setting ON and status NO_PERMISSION`() = runTest {
        val env = TestEnv(initialEnabled = false, permissionGranted = false)
        val vm = env.createViewModel()
        advanceUntilIdle()

        // OFF + NO_PERMISSION -> banner hidden
        env.coordinator.mutableStatus.value = NutritionSyncStatus(state = NutritionSyncStateStatus.NO_PERMISSION)
        advanceUntilIdle()
        assertFalse(vm.nutritionExportUiState.value.showPermissionRemovedBanner)

        // ON + IDLE / SYNCING / UNAVAILABLE / ERROR -> banner hidden
        env.settings.setHcNutritionWriteEnabled(true)
        for (nonBannerState in listOf(
            NutritionSyncStateStatus.DISABLED,
            NutritionSyncStateStatus.IDLE,
            NutritionSyncStateStatus.SYNCING,
            NutritionSyncStateStatus.UNAVAILABLE,
            NutritionSyncStateStatus.ERROR
        )) {
            env.coordinator.mutableStatus.value = NutritionSyncStatus(state = nonBannerState)
            advanceUntilIdle()
            assertFalse("Banner should be hidden for $nonBannerState", vm.nutritionExportUiState.value.showPermissionRemovedBanner)
        }

        // ON + NO_PERMISSION -> banner shown
        env.coordinator.mutableStatus.value = NutritionSyncStatus(state = NutritionSyncStateStatus.NO_PERMISSION)
        advanceUntilIdle()
        assertTrue(vm.nutritionExportUiState.value.showPermissionRemovedBanner)

        // Re-requesting permission and granting triggers sync request
        var launchedPerms: Set<String> = emptySet()
        vm.onRequestNutritionPermissionClick { launchedPerms = it }
        advanceUntilIdle()
        assertEquals(setOf("android.permission.health.WRITE_NUTRITION"), launchedPerms)

        vm.onHealthConnectPermissionsResult(setOf("android.permission.health.WRITE_NUTRITION"))
        advanceUntilIdle()
        assertTrue(env.coordinator.requestedTriggers.contains(NutritionSyncTrigger.MANUAL))
    }

    @Test
    fun `counts and last write timestamp reflect repository and settings updates`() = runTest {
        val env = TestEnv(initialEnabled = true, permissionGranted = true)
        val vm = env.createViewModel()
        advanceUntilIdle()

        env.repo.syncedCount.value = 18
        env.repo.pendingCount.value = 3
        env.settings.setHcNutritionLastWriteMs(1_765_600_000_000L)
        env.coordinator.mutableStatus.value = NutritionSyncStatus(
            state = NutritionSyncStateStatus.ERROR,
            lastWriteTimeMs = 1_765_600_000_000L,
            pendingCount = 3
        )
        advanceUntilIdle()

        val ui = vm.nutritionExportUiState.value
        assertEquals(18, ui.exportedCount)
        assertEquals(3, ui.pendingCount)
        assertEquals(1_765_600_000_000L, ui.lastWriteTimeMs)
        assertEquals(NutritionSyncStateStatus.ERROR, ui.syncStatus.state)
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
            nutritionSyncCoordinator = coordinator,
            nutritionSyncRepository = repo
        )
    }

    private class FakeSettings(
        initialEnabled: Boolean,
        private val events: MutableList<String>
    ) : AppSettings {
        var setEnabledCalls = 0
        private val _writeEnabled = MutableStateFlow(initialEnabled)
        override val hcNutritionWriteEnabled: StateFlow<Boolean> = _writeEnabled.asStateFlow()
        override fun setHcNutritionWriteEnabled(enabled: Boolean) {
            setEnabledCalls++
            events.add("setEnabled($enabled)")
            _writeEnabled.value = enabled
        }

        private val _lastWriteMs = MutableStateFlow<Long?>(null)
        override val hcNutritionLastWriteMs: StateFlow<Long?> = _lastWriteMs.asStateFlow()
        override fun setHcNutritionLastWriteMs(timestampMs: Long?) {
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
        override fun stepsPermission(): String = "perm.STEPS"
        override fun activeCaloriesPermission(): String = "perm.CALORIES"
        override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
            error("unused")
        override fun createHealthConnectSettingsIntent(): Intent = error("unused")
        override suspend fun getAvailability(): HealthConnectAvailability = availability
        override suspend fun getGrantedPermissions(): Set<String> =
            if (permissionGranted) setOf(nutritionWritePermission()) else emptySet()
        override suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals =
            error("unused")
        override suspend fun hasNutritionWritePermission(): Boolean = permissionGranted
    }

    private class FakeCoordinator(
        initialEnabled: Boolean,
        private val events: MutableList<String>
    ) : NutritionSyncCoordinator {
        val mutableStatus = MutableStateFlow(
            NutritionSyncStatus(
                state = if (initialEnabled) NutritionSyncStateStatus.IDLE else NutritionSyncStateStatus.DISABLED
            )
        )
        override val status: StateFlow<NutritionSyncStatus> = mutableStatus.asStateFlow()

        val requestedTriggers = mutableListOf<NutritionSyncTrigger>()
        var runCalls = 0
        var syncNowCalls = 0
        var removeAllCalls = 0
        var nextRemoveResult = NutritionSyncStatus(state = NutritionSyncStateStatus.DISABLED)

        override fun start() {}
        override fun requestSync(trigger: NutritionSyncTrigger) {
            requestedTriggers.add(trigger)
        }
        override suspend fun run(trigger: NutritionSyncTrigger): NutritionSyncStatus {
            runCalls++
            return mutableStatus.value
        }
        override suspend fun syncNow(): NutritionSyncStatus {
            syncNowCalls++
            return mutableStatus.value
        }
        override suspend fun removeAllExportedRecords(): NutritionSyncStatus {
            removeAllCalls++
            events.add("removeAll")
            mutableStatus.value = nextRemoveResult
            return nextRemoveResult
        }
    }

    private class FakeSyncRepo : NutritionSyncRepository {
        val syncedCount = MutableStateFlow(0)
        val pendingCount = MutableStateFlow(0)

        override fun observeAll(): Flow<List<NutritionSyncState>> = flowOf(emptyList())
        override fun observePendingCount(): Flow<Int> = pendingCount.asStateFlow()
        override fun observeSyncedCount(): Flow<Int> = syncedCount.asStateFlow()
        override suspend fun getAllSync(): List<NutritionSyncState> = emptyList()
        override suspend fun getByEntryIdSync(entryId: Long): NutritionSyncState? = null
        override suspend fun getPendingSync(): List<NutritionSyncState> = emptyList()
        override suspend fun upsert(state: NutritionSyncState) {}
        override suspend fun upsertAll(states: List<NutritionSyncState>) {}
        override suspend fun deleteByEntryId(entryId: Long) {}
        override suspend fun deleteByEntryIds(entryIds: List<Long>) {}
        override suspend fun clearAll() {}
        override suspend fun countAllSync(): Int = 0
    }
}
