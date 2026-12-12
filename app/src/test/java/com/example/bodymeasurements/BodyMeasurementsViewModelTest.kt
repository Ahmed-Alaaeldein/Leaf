package com.example.bodymeasurements

import com.example.bodymeasurements.domain.BodyMeasurementAdoptionManager
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementInputError
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase
import com.example.bodymeasurements.domain.BodyMeasurementUnitConverter
import com.example.bodymeasurements.domain.RawBodyMeasurementRecord
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import com.example.bodymeasurements.domain.UnitMixupHint
import com.example.bodymeasurements.domain.WeightConflictChoice
import com.example.bodymeasurements.ui.BodyMeasurementsHcBannerState
import com.example.bodymeasurements.ui.BodyMeasurementsUiEvent
import com.example.bodymeasurements.ui.BodyMeasurementsUiState
import com.example.bodymeasurements.ui.BodyMeasurementsViewModel
import com.example.bodymeasurements.ui.ProgressBodyMeasurementsCardViewModel
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.settings.data.CircumferenceUnit
import com.example.settings.data.ProfileSettings
import com.example.settings.domain.ActivityLevel
import com.example.settings.domain.BmrFormula
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightGoal
import com.example.settings.domain.WeightUnit
import com.example.settings.domain.calculateDailyTarget
import com.example.weight.data.WeightEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class BodyMeasurementsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedDate = LocalDate.of(2026, 12, 10)
    private val fixedInstant = fixedDate.atTime(10, 0).toInstant(ZoneOffset.UTC)
    private val fixedClock: Clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createVm(
        initialRecords: List<BodyMeasurementRecord> = emptyList(),
        initialWeights: List<WeightEntryEntity> = emptyList(),
        availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
        grantedPermissions: Set<String> = emptySet(),
        initialProfile: ProfileSettings = ProfileSettings(),
        initialProfileSaved: Boolean = true,
        initialCalorieTarget: Double? = 2200.0,
        initialHcEnabled: Boolean = true,
        snapshotProvider: (Instant, Instant, Set<String>) -> RawBodyMeasurementSnapshot = { _, _, _ ->
            RawBodyMeasurementSnapshot()
        }
    ): Triple<BodyMeasurementsViewModel, FakeBodyMeasurementRepository, FakeWeightEntryRepository> {
        val repo = FakeBodyMeasurementRepository(initialRecords)
        val weightRepo = FakeWeightEntryRepository(initialWeights)
        val gateway = FakeBodyMeasurementGateway(
            availability = availability,
            grantedPermissions = grantedPermissions,
            snapshotProvider = snapshotProvider
        )
        val settings = FakeBodyMeasurementAppSettings(
            initialProfile = initialProfile,
            initialProfileSaved = initialProfileSaved,
            initialCalorieTarget = initialCalorieTarget,
            initialHcEnabled = initialHcEnabled
        )
        val syncUseCase = BodyMeasurementSyncUseCase(
            gateway = gateway,
            bodyMeasurementRepository = repo,
            weightEntryRepository = weightRepo,
            appSettings = settings,
            appLabelLookup = { pkg -> if (pkg == "com.withings.scale") "Withings" else pkg },
            clock = fixedClock,
            zoneIdProvider = { ZoneOffset.UTC }
        )
        val adoptionManager = BodyMeasurementAdoptionManager(
            bodyMeasurementRepository = repo,
            weightEntryRepository = weightRepo,
            appSettings = settings,
            clock = fixedClock
        )
        val vm = BodyMeasurementsViewModel(
            bodyMeasurementRepository = repo,
            weightEntryRepository = weightRepo,
            gateway = gateway,
            syncUseCase = syncUseCase,
            adoptionManager = adoptionManager,
            appSettings = settings,
            clock = fixedClock,
            zoneIdProvider = { ZoneOffset.UTC }
        )
        return Triple(vm, repo, weightRepo)
    }

    @Test
    fun `progress card excludes weight pending dismissed and takes 3 latest distinct non-weight metrics`() =
        runTest(testDispatcher) {
            val today = fixedDate.toEpochDay()
            val t = fixedInstant.toEpochMilli()
            val repo = FakeBodyMeasurementRepository(
                listOf(
                    BodyMeasurementRecord(
                        id = 1, metricType = BodyMeasurementMetricType.WEIGHT, valueCanonical = 75.0,
                        measuredAtMs = t, epochDay = today,
                        sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 2, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 18.0,
                        measuredAtMs = t - 1_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                        importStatus = BodyMeasurementImportStatus.PENDING, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 3, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 16.5,
                        measuredAtMs = t - 2_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 4, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 17.0,
                        measuredAtMs = t - 10_000, epochDay = today - 1,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 5, metricType = BodyMeasurementMetricType.BASAL_METABOLIC_RATE, valueCanonical = 1720.0,
                        measuredAtMs = t - 3_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 6, metricType = BodyMeasurementMetricType.HEIGHT, valueCanonical = 178.0,
                        measuredAtMs = t - 4_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 7, metricType = BodyMeasurementMetricType.BONE_MASS, valueCanonical = 3.2,
                        measuredAtMs = t - 5_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    )
                )
            )
            val settings = FakeBodyMeasurementAppSettings()
            val cardVm = ProgressBodyMeasurementsCardViewModel(repo, settings, fixedClock)
            val collectJob = backgroundScope.launch { cardVm.uiState.collect {} }

            val items = cardVm.uiState.value.recentMetrics
            assertEquals(3, items.size)
            assertEquals(
                listOf(
                    BodyMeasurementMetricType.BODY_FAT,
                    BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                    BodyMeasurementMetricType.HEIGHT
                ),
                items.map { it.metricType }
            )
            assertEquals(16.5, items.first().valueCanonical, 0.001)
            assertFalse(items.any { it.metricType == BodyMeasurementMetricType.WEIGHT })

            collectJob.cancel()
        }

    @Test
    fun `permission banner distinguishes disabled unavailable update partial and denied`() =
        runTest(testDispatcher) {
            val (disabledVm, _, _) = createVm(
                availability = HealthConnectAvailability.AVAILABLE,
                initialHcEnabled = false
            )
            val c0 = backgroundScope.launch { disabledVm.uiState.collect {} }
            disabledVm.onScreenActive()
            assertEquals(BodyMeasurementsHcBannerState.Disabled, disabledVm.uiState.value.hcBannerState)
            c0.cancel()

            val (unavailVm, _, _) = createVm(availability = HealthConnectAvailability.UNAVAILABLE)
            val c1 = backgroundScope.launch { unavailVm.uiState.collect {} }
            unavailVm.onScreenActive()
            assertEquals(BodyMeasurementsHcBannerState.Unavailable, unavailVm.uiState.value.hcBannerState)
            c1.cancel()

            val (updateVm, _, _) = createVm(availability = HealthConnectAvailability.UPDATE_REQUIRED)
            val c2 = backgroundScope.launch { updateVm.uiState.collect {} }
            updateVm.onScreenActive()
            assertEquals(BodyMeasurementsHcBannerState.UpdateRequired, updateVm.uiState.value.hcBannerState)
            c2.cancel()

            val (permVm, _, _) = createVm(availability = HealthConnectAvailability.AVAILABLE, grantedPermissions = emptySet())
            val c3 = backgroundScope.launch { permVm.uiState.collect {} }
            permVm.onScreenActive()
            assertEquals(BodyMeasurementsHcBannerState.NeedsGrant, permVm.uiState.value.hcBannerState)

            // User declines prompt -> DeniedOpenSettings
            permVm.onPermissionResult(emptySet())
            assertTrue(permVm.uiState.value.hcBannerState is BodyMeasurementsHcBannerState.DeniedOpenSettings)

            // Partial grant -> PartialGrant listing exact missing metrics
            permVm.onPermissionResult(
                setOf(
                    "android.permission.health.READ_WEIGHT",
                    "android.permission.health.READ_BODY_FAT"
                )
            )
            val partial = permVm.uiState.value.hcBannerState as BodyMeasurementsHcBannerState.PartialGrant
            assertEquals(
                listOf(
                    BodyMeasurementMetricType.HEIGHT,
                    BodyMeasurementMetricType.LEAN_BODY_MASS,
                    BodyMeasurementMetricType.BONE_MASS,
                    BodyMeasurementMetricType.BODY_WATER_MASS,
                    BodyMeasurementMetricType.BASAL_METABOLIC_RATE
                ),
                partial.missingMetrics
            )

            // Toggle off/on disables and resets properly
            permVm.setHealthConnectEnabled(false)
            assertEquals(BodyMeasurementsHcBannerState.Disabled, permVm.uiState.value.hcBannerState)
            assertFalse(permVm.uiState.value.hcEnabled)
            c3.cancel()
        }

    @Test
    fun `syncNow resets skipped count on subsequent sync and emits sync events`() =
        runTest(testDispatcher) {
            var returnImpossible = true
            val allPerms = FakeBodyMeasurementGateway().bodyMeasurementPermissions()
            val (vm, repo, _) = createVm(
                grantedPermissions = allPerms,
                snapshotProvider = { _, _, _ ->
                    if (returnImpossible) {
                        RawBodyMeasurementSnapshot(
                            grantedMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS.toSet(),
                            records = listOf(
                                RawBodyMeasurementRecord(
                                    metricType = BodyMeasurementMetricType.BODY_FAT,
                                    valueCanonical = 17.5,
                                    time = fixedInstant,
                                    hcRecordId = "hc-bf-1",
                                    sourcePackage = "com.withings.scale"
                                ),
                                RawBodyMeasurementRecord(
                                    metricType = BodyMeasurementMetricType.BODY_FAT,
                                    valueCanonical = 120.0, // IMPOSSIBLE
                                    time = fixedInstant.minusSeconds(60),
                                    hcRecordId = "hc-bf-bad",
                                    sourcePackage = "com.withings.scale"
                                )
                            )
                        )
                    } else {
                        RawBodyMeasurementSnapshot(
                            grantedMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS.toSet(),
                            records = emptyList()
                        )
                    }
                }
            )
            val events = mutableListOf<BodyMeasurementsUiEvent>()
            val c = backgroundScope.launch { vm.uiState.collect {} }
            val ev = backgroundScope.launch { vm.events.collect { events.add(it) } }

            vm.syncNow()
            assertEquals(1, vm.uiState.value.pendingRecords.size)
            assertEquals(1, vm.uiState.value.lastSyncSkippedCount)
            assertNotNull(vm.uiState.value.lastSyncMs)
            assertEquals(BodyMeasurementsUiEvent.SyncImported(1), events.last())

            returnImpossible = false
            vm.syncNow()
            assertEquals(0, vm.uiState.value.lastSyncSkippedCount)
            assertEquals(BodyMeasurementsUiEvent.SyncUpToDate, events.last())
            assertEquals(1, repo.allRecords().count { it.importStatus == BodyMeasurementImportStatus.PENDING })

            c.cancel()
            ev.cancel()
        }

    @Test
    fun `single adopt handles unusual confirmation and weight same-day conflict plus profile prompt`() =
        runTest(testDispatcher) {
            val today = fixedDate.toEpochDay()
            val t = fixedInstant.toEpochMilli()
            val initialRecords = listOf(
                BodyMeasurementRecord(
                    id = 10, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 55.0, // UNUSUAL (>50..60)
                    measuredAtMs = t, epochDay = today,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourceLabel = "Withings", hcRecordId = "hc-10",
                    importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = true, createdAt = t
                ),
                BodyMeasurementRecord(
                    id = 11, metricType = BodyMeasurementMetricType.WEIGHT, valueCanonical = 78.5,
                    measuredAtMs = t, epochDay = today,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourceLabel = "Withings", hcRecordId = "hc-11",
                    importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = t
                )
            )
            val existingWeight = WeightEntryEntity(id = 1, date = today, weightKg = 80.0, note = "manual")
            val profile = ProfileSettings(
                sex = Sex.MALE,
                ageYears = 30,
                heightCm = 178.0,
                weightKg = 80.0,
                weightUnit = WeightUnit.KG,
                bmrFormula = BmrFormula.MIFFLIN_ST_JEOR,
                activityLevel = ActivityLevel.MODERATELY_ACTIVE,
                goal = WeightGoal.MAINTAIN
            )
            val initialTarget = calculateDailyTarget(profile.toProfileData())!!.dailyTargetKcal
            val (vm, repo, weightRepo) = createVm(
                initialRecords = initialRecords,
                initialWeights = listOf(existingWeight),
                initialProfile = profile,
                initialCalorieTarget = initialTarget
            )
            val c = backgroundScope.launch { vm.uiState.collect {} }

            // Unusual adopt requires confirmation
            vm.onAdoptPendingClicked(10L)
            assertEquals(10L, vm.uiState.value.unusualAdoptDialog?.id)
            assertEquals(BodyMeasurementImportStatus.PENDING, repo.getByIdSync(10L)?.importStatus)

            vm.confirmUnusualAdopt()
            assertNull(vm.uiState.value.unusualAdoptDialog)
            assertEquals(BodyMeasurementImportStatus.ADOPTED, repo.getByIdSync(10L)?.importStatus)
            assertEquals(1, vm.uiState.value.adoptedByMetric[BodyMeasurementMetricType.BODY_FAT]?.size)

            // Weight conflict prompts Replace / Keep existing
            vm.onAdoptPendingClicked(11L)
            val conflict = vm.uiState.value.weightConflictDialog
            assertNotNull(conflict)
            assertEquals(80.0, conflict!!.existingEntry.weightKg, 0.001)
            assertEquals(78.5, conflict.importedRecord.valueCanonical, 0.001)

            // Choose Replace -> updates weight_entries, marks ADOPTED, and opens ProfileWeightPrompt
            vm.resolveWeightConflict(WeightConflictChoice.REPLACE)
            assertNull(vm.uiState.value.weightConflictDialog)
            assertEquals(78.5, weightRepo.getByDate(today)!!.weightKg, 0.001)
            assertEquals(BodyMeasurementImportStatus.ADOPTED, repo.getByIdSync(11L)?.importStatus)
            assertNotNull(vm.uiState.value.profileWeightPrompt)

            vm.confirmProfileWeightUpdate()
            assertNull(vm.uiState.value.profileWeightPrompt)

            c.cancel()
        }

    @Test
    fun `adoptAll adopts typical keeps unusual pending and keeps existing weight days`() =
        runTest(testDispatcher) {
            val today = fixedDate.toEpochDay()
            val yesterday = today - 1L
            val t = fixedInstant.toEpochMilli()
            val initialRecords = listOf(
                BodyMeasurementRecord(
                    id = 1, metricType = BodyMeasurementMetricType.LEAN_BODY_MASS, valueCanonical = 60.0,
                    measuredAtMs = t, epochDay = today,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "hc-1",
                    importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = t
                ),
                BodyMeasurementRecord(
                    id = 2, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 55.0,
                    measuredAtMs = t, epochDay = today,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "hc-2",
                    importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = true, createdAt = t
                ),
                BodyMeasurementRecord(
                    id = 3, metricType = BodyMeasurementMetricType.WEIGHT, valueCanonical = 77.0,
                    measuredAtMs = t - 86_400_000L, epochDay = yesterday,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "hc-3",
                    importStatus = BodyMeasurementImportStatus.PENDING, isUnusual = false, createdAt = t
                )
            )
            val existingYesterday = WeightEntryEntity(id = 9, date = yesterday, weightKg = 79.0)
            val (vm, repo, weightRepo) = createVm(
                initialRecords = initialRecords,
                initialWeights = listOf(existingYesterday)
            )
            val events = mutableListOf<BodyMeasurementsUiEvent>()
            val c = backgroundScope.launch { vm.uiState.collect {} }
            val ev = backgroundScope.launch { vm.events.collect { events.add(it) } }

            vm.onAdoptAllClicked()

            assertEquals(BodyMeasurementImportStatus.ADOPTED, repo.getByIdSync(1L)?.importStatus)
            assertEquals(BodyMeasurementImportStatus.PENDING, repo.getByIdSync(2L)?.importStatus)
            assertEquals(BodyMeasurementImportStatus.DISMISSED, repo.getByIdSync(3L)?.importStatus)
            assertEquals(79.0, weightRepo.getByDate(yesterday)!!.weightKg, 0.001)
            val completed = events.filterIsInstance<BodyMeasurementsUiEvent.AdoptAllCompleted>().single()
            assertEquals(1, completed.result.adoptedCount)
            assertEquals(1, completed.result.leftPendingAsUnusualCount)
            assertEquals(1, completed.result.dismissedCount)

            c.cancel()
            ev.cancel()
        }

    @Test
    fun `manual entry excludes weight blocks impossible with mixup hint confirms unusual and handles ft_in height`() =
        runTest(testDispatcher) {
            val (vm, repo, _) = createVm(
                initialProfile = ProfileSettings(heightUnit = HeightUnit.FT_IN)
            )
            val c = backgroundScope.launch { vm.uiState.collect {} }

            assertFalse(BodyMeasurementMetricType.WEIGHT in vm.uiState.value.availableManualMetrics)

            vm.openManualEntryDialog(BodyMeasurementMetricType.WEIGHT)
            // Selecting WEIGHT falls back to BODY_FAT and selectManualMetric(WEIGHT) is ignored
            assertEquals(BodyMeasurementMetricType.BODY_FAT, vm.uiState.value.manualEntryDialog?.selectedMetric)
            vm.selectManualMetric(BodyMeasurementMetricType.WEIGHT)
            assertEquals(BodyMeasurementMetricType.BODY_FAT, vm.uiState.value.manualEntryDialog?.selectedMetric)

            // Mixup hint when entering decimal instead of percent (0.18 -> BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT)
            vm.onManualValueChanged("0.18")
            vm.submitManualEntry(confirmUnusual = false)
            assertEquals(BodyMeasurementInputError.IMPOSSIBLE_RANGE, vm.uiState.value.manualEntryDialog?.inputError)
            assertEquals(UnitMixupHint.BODY_FAT_DECIMAL_INSTEAD_OF_PERCENT, vm.uiState.value.manualEntryDialog?.unitMixupHint)
            assertTrue(repo.allRecords().isEmpty())

            // Future date rejected
            vm.onManualDateSelected(fixedDate.plusDays(1).toEpochDay())
            assertEquals(BodyMeasurementInputError.FUTURE_DATE, vm.uiState.value.manualEntryDialog?.dateError)
            vm.onManualDateSelected(fixedDate.toEpochDay())
            assertNull(vm.uiState.value.manualEntryDialog?.dateError)

            // Unusual value asks for confirmation first, saves only after confirmUnusual = true
            vm.onManualValueChanged("55") // UNUSUAL (>50..60)
            vm.submitManualEntry(confirmUnusual = false)
            assertNotNull(vm.uiState.value.manualEntryDialog?.unusualConfirmCanonicalValue)
            assertTrue(repo.allRecords().isEmpty())

            vm.onManualNoteChanged("  DXA scan  ")
            vm.submitManualEntry(confirmUnusual = true)
            assertNull(vm.uiState.value.manualEntryDialog)
            val savedBf = repo.allRecords().single()
            assertEquals(55.0, savedBf.valueCanonical, 0.001)
            assertTrue(savedBf.isUnusual)
            assertEquals("DXA scan", savedBf.note)
            assertEquals(BodyMeasurementSourceType.MANUAL, savedBf.sourceType)

            // Height in FT_IN mode
            vm.openManualEntryDialog(BodyMeasurementMetricType.HEIGHT)
            vm.onManualFeetChanged("5")
            vm.onManualInchesChanged("10")
            vm.submitManualEntry(confirmUnusual = false)
            assertNull(vm.uiState.value.manualEntryDialog)
            val savedHeight = repo.allRecords().first { it.metricType == BodyMeasurementMetricType.HEIGHT }
            assertEquals(177.8, savedHeight.valueCanonical, 0.2)

            // Circumference unit persistence
            vm.setCircumferenceUnit(CircumferenceUnit.IN)
            assertEquals(CircumferenceUnit.IN, vm.uiState.value.unitConfig.circumferenceUnit)

            // Delete manual record removes row; delete HC record retains hcRecordId as DISMISSED
            val hcAdopted = BodyMeasurementRecord(
                id = 99L, metricType = BodyMeasurementMetricType.BONE_MASS, valueCanonical = 3.1,
                measuredAtMs = fixedInstant.toEpochMilli(), epochDay = fixedDate.toEpochDay(),
                sourceType = BodyMeasurementSourceType.HEALTH_CONNECT, hcRecordId = "hc-99",
                importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = fixedInstant.toEpochMilli()
            )
            repo.insertPendingImportsIgnore(listOf(hcAdopted))
            val insertedHc = repo.allRecords().first { it.hcRecordId == "hc-99" }

            vm.requestDeleteRecord(savedBf)
            vm.confirmDeleteRecord()
            assertNull(repo.getByIdSync(savedBf.id))

            vm.requestDeleteRecord(insertedHc)
            vm.confirmDeleteRecord()
            assertEquals(BodyMeasurementImportStatus.DISMISSED, repo.getByIdSync(insertedHc.id)?.importStatus)

            c.cancel()
        }

    @Test
    fun `manual only metrics include skeletal muscle visceral fat with source label and reset on switch`() =
        runTest(testDispatcher) {
            val (vm, repo, _) = createVm(
                initialProfile = ProfileSettings(weightUnit = WeightUnit.LB)
            )
            val c = backgroundScope.launch { vm.uiState.collect {} }

            assertEquals(BodyMeasurementsUiState.ALL_LOGGABLE_METRICS, vm.uiState.value.availableManualMetrics)
            assertEquals(14, vm.uiState.value.availableManualMetrics.size)
            assertFalse(BodyMeasurementMetricType.WEIGHT in vm.uiState.value.availableManualMetrics)

            vm.openManualEntryDialog(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL)
            vm.onManualValueChanged("12")
            vm.onManualSourceLabelChanged("  InBody 770  ")
            vm.onManualNoteChanged("Morning scan")

            // Switching metrics clears value and sourceLabelInput
            vm.selectManualMetric(BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS)
            assertEquals("", vm.uiState.value.manualEntryDialog?.sourceLabelInput)

            // Skeletal muscle mass in LB converts to canonical kg
            vm.onManualValueChanged("75")
            vm.submitManualEntry(confirmUnusual = false)
            assertNull(vm.uiState.value.manualEntryDialog)
            val muscle = repo.allRecords().single { it.metricType == BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS }
            assertEquals(BodyMeasurementUnitConverter.lbToKg(75.0), muscle.valueCanonical, 0.01)
            assertNull(muscle.sourceLabel)

            // Visceral fat level saves plain value + trimmed sourceLabel and formats without units
            vm.openManualEntryDialog(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL)
            vm.onManualValueChanged("12.5")
            vm.onManualSourceLabelChanged("  InBody 770  ")
            vm.submitManualEntry(confirmUnusual = false)
            val visceral = repo.allRecords().single { it.metricType == BodyMeasurementMetricType.VISCERAL_FAT_LEVEL }
            assertEquals(12.5, visceral.valueCanonical, 0.001)
            assertEquals("InBody 770", visceral.sourceLabel)
            assertEquals(
                "12.5",
                BodyMeasurementFormatting.formatDisplayValue(
                    metricType = BodyMeasurementMetricType.VISCERAL_FAT_LEVEL,
                    canonicalValue = visceral.valueCanonical,
                    unitConfig = vm.uiState.value.unitConfig,
                    unitLabel = "level"
                )
            )

            // Blank source label stores null
            vm.openManualEntryDialog(BodyMeasurementMetricType.VISCERAL_FAT_LEVEL)
            vm.onManualValueChanged("9")
            vm.onManualSourceLabelChanged("   ")
            vm.submitManualEntry(confirmUnusual = false)
            val blankSourceRecord = repo.allRecords()
                .filter { it.metricType == BodyMeasurementMetricType.VISCERAL_FAT_LEVEL }
                .maxBy { it.id }
            assertNull(blankSourceRecord.sourceLabel)

            c.cancel()
        }

    @Test
    fun `circumferences convert cm and in surface mixup hints and compute waist to hip ratio`() =
        runTest(testDispatcher) {
            val (vm, repo, _) = createVm()
            val c = backgroundScope.launch { vm.uiState.collect {} }

            assertNull(vm.uiState.value.waistToHipRatio)

            // Enter waist in CM mode that looks like IN -> mixup hint
            vm.openManualEntryDialog(BodyMeasurementMetricType.WAIST_CIRCUMFERENCE)
            vm.onManualValueChanged("32")
            vm.submitManualEntry(confirmUnusual = false)
            assertEquals(BodyMeasurementInputError.IMPOSSIBLE_RANGE, vm.uiState.value.manualEntryDialog?.inputError)
            assertEquals(
                UnitMixupHint.CIRCUMFERENCE_IN_LIKELY_ENTERED_IN_CM_MODE,
                vm.uiState.value.manualEntryDialog?.unitMixupHint
            )

            // Valid waist in CM -> still no WHR without Hip
            vm.onManualValueChanged("80")
            vm.submitManualEntry(confirmUnusual = false)
            assertNull(vm.uiState.value.waistToHipRatio)

            // Switch to IN mode and enter cm-sized value -> mixup hint
            vm.setCircumferenceUnit(CircumferenceUnit.IN)
            assertEquals(CircumferenceUnit.IN, vm.uiState.value.unitConfig.circumferenceUnit)
            vm.openManualEntryDialog(BodyMeasurementMetricType.HIP_CIRCUMFERENCE)
            vm.onManualValueChanged("100")
            vm.submitManualEntry(confirmUnusual = false)
            assertEquals(BodyMeasurementInputError.IMPOSSIBLE_RANGE, vm.uiState.value.manualEntryDialog?.inputError)
            assertEquals(
                UnitMixupHint.CIRCUMFERENCE_CM_LIKELY_ENTERED_IN_IN_MODE,
                vm.uiState.value.manualEntryDialog?.unitMixupHint
            )

            // Valid Hip in IN (39.37 in ~= 100.0 cm) -> computes WHR ~ 0.80
            vm.onManualValueChanged("39.37")
            vm.submitManualEntry(confirmUnusual = false)
            val hipRecord = repo.allRecords().single { it.metricType == BodyMeasurementMetricType.HIP_CIRCUMFERENCE }
            assertEquals(100.0, hipRecord.valueCanonical, 0.05)
            assertEquals(0.80, vm.uiState.value.waistToHipRatio!!, 0.01)
            assertEquals("0.85", BodyMeasurementFormatting.formatWaistToHipRatio(0.85))

            // Deleting Hip removes WHR again
            vm.requestDeleteRecord(hipRecord)
            vm.confirmDeleteRecord()
            assertNull(vm.uiState.value.waistToHipRatio)

            c.cancel()
        }

    @Test
    fun `progress card includes manual only metrics among up to 3 latest non-weight entries`() =
        runTest(testDispatcher) {
            val today = fixedDate.toEpochDay()
            val t = fixedInstant.toEpochMilli()
            val repo = FakeBodyMeasurementRepository(
                listOf(
                    BodyMeasurementRecord(
                        id = 1, metricType = BodyMeasurementMetricType.WEIGHT, valueCanonical = 75.0,
                        measuredAtMs = t, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 2, metricType = BodyMeasurementMetricType.VISCERAL_FAT_LEVEL, valueCanonical = 10.0,
                        measuredAtMs = t - 1_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        sourceLabel = "InBody",
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 3, metricType = BodyMeasurementMetricType.WAIST_CIRCUMFERENCE, valueCanonical = 81.0,
                        measuredAtMs = t - 2_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 4, metricType = BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS, valueCanonical = 35.0,
                        measuredAtMs = t - 3_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    ),
                    BodyMeasurementRecord(
                        id = 5, metricType = BodyMeasurementMetricType.BODY_FAT, valueCanonical = 18.0,
                        measuredAtMs = t - 4_000, epochDay = today,
                        sourceType = BodyMeasurementSourceType.MANUAL,
                        importStatus = BodyMeasurementImportStatus.ADOPTED, createdAt = t
                    )
                )
            )
            val cardVm = ProgressBodyMeasurementsCardViewModel(repo, FakeBodyMeasurementAppSettings(), fixedClock)
            val job = backgroundScope.launch { cardVm.uiState.collect {} }

            val metrics = cardVm.uiState.value.recentMetrics.map { it.metricType }
            assertEquals(
                listOf(
                    BodyMeasurementMetricType.VISCERAL_FAT_LEVEL,
                    BodyMeasurementMetricType.WAIST_CIRCUMFERENCE,
                    BodyMeasurementMetricType.SKELETAL_MUSCLE_MASS
                ),
                metrics
            )
            job.cancel()
        }
}
