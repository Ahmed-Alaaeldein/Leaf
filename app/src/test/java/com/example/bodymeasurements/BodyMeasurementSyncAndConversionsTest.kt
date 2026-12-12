package com.example.bodymeasurements

import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Power
import com.example.bodymeasurements.domain.BodyMeasurementHealthConnectConversions
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricPermissionState
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.BodyMeasurementSyncError
import com.example.bodymeasurements.domain.BodyMeasurementSyncUseCase
import com.example.bodymeasurements.domain.RawBodyMeasurementRecord
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.weight.data.WeightEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class BodyMeasurementSyncAndConversionsTest {

    private val nowInstant: Instant = Instant.parse("2026-12-12T10:00:00Z")
    private val fixedClock: Clock = Clock.fixed(nowInstant, ZoneOffset.UTC)

    @Test
    fun `all 7 health connect record unit conversions map accurately to canonical units`() {
        assertEquals(74.2, BodyMeasurementHealthConnectConversions.weightToCanonicalKg(Mass.kilograms(74.2)), 0.0001)
        assertEquals(72.5748, BodyMeasurementHealthConnectConversions.weightToCanonicalKg(Mass.pounds(160.0)), 0.001)
        assertEquals(178.0, BodyMeasurementHealthConnectConversions.heightToCanonicalCm(Length.meters(1.78)), 0.0001)
        assertEquals(18.5, BodyMeasurementHealthConnectConversions.bodyFatToCanonicalPercent(Percentage(18.5)), 0.0001)
        assertEquals(58.4, BodyMeasurementHealthConnectConversions.leanBodyMassToCanonicalKg(Mass.kilograms(58.4)), 0.0001)
        assertEquals(3.1, BodyMeasurementHealthConnectConversions.boneMassToCanonicalKg(Mass.kilograms(3.1)), 0.0001)
        assertEquals(42.7, BodyMeasurementHealthConnectConversions.bodyWaterMassToCanonicalKg(Mass.kilograms(42.7)), 0.0001)
        assertEquals(1680.0, BodyMeasurementHealthConnectConversions.bmrToCanonicalKcalPerDay(Power.kilocaloriesPerDay(1680.0)), 0.001)
        assertEquals(
            80.0 * 86_400.0 / 4_184.0,
            BodyMeasurementHealthConnectConversions.bmrToCanonicalKcalPerDay(Power.watts(80.0)),
            0.05
        )
    }

    @Test
    fun `sync gates on bodyMeasurementsHcEnabled, availability, and permissions without updating lastSyncMs`() = runBlocking {
        val gateway = FakeBodyMeasurementGateway()
        val bodyRepo = FakeBodyMeasurementRepository()
        val weightRepo = FakeWeightEntryRepository()
        val settings = FakeBodyMeasurementAppSettings(initialHcEnabled = false)
        val useCase = BodyMeasurementSyncUseCase(gateway, bodyRepo, weightRepo, settings, clock = fixedClock)

        val disabled = useCase.sync()
        assertEquals(BodyMeasurementSyncError.DISABLED, disabled.errorType)
        assertEquals(0, gateway.readCalls)
        assertNull(settings.bodyMeasurementsLastSyncMs.value)

        settings.setBodyMeasurementsHcEnabled(true)
        gateway.availability = HealthConnectAvailability.UNAVAILABLE
        assertEquals(BodyMeasurementSyncError.HEALTH_CONNECT_UNAVAILABLE, useCase.sync().errorType)

        gateway.availability = HealthConnectAvailability.UPDATE_REQUIRED
        assertEquals(BodyMeasurementSyncError.HEALTH_CONNECT_UPDATE_REQUIRED, useCase.sync().errorType)

        gateway.availability = HealthConnectAvailability.AVAILABLE
        gateway.grantedPermissions = emptySet()
        val noPerms = useCase.sync()
        assertEquals(BodyMeasurementSyncError.NO_PERMISSIONS_GRANTED, noPerms.errorType)
        assertTrue(noPerms.perTypePermissionState.values.all { it == BodyMeasurementMetricPermissionState.DENIED })
        assertNull(settings.bodyMeasurementsLastSyncMs.value)
    }

    @Test
    fun `partial grants and per-type failures keep working types syncing cleanly`() = runBlocking {
        val perms = FakeBodyMeasurementGateway().bodyMeasurementPermissionsMap()
        val gateway = FakeBodyMeasurementGateway(
            grantedPermissions = setOf(
                perms.getValue(BodyMeasurementMetricType.WEIGHT),
                perms.getValue(BodyMeasurementMetricType.BODY_FAT),
                perms.getValue(BodyMeasurementMetricType.HEIGHT)
            ),
            snapshotProvider = { start, end, _ ->
                assertEquals(nowInstant.minus(30, ChronoUnit.DAYS), start)
                assertEquals(nowInstant, end)
                RawBodyMeasurementSnapshot(
                    grantedMetrics = setOf(BodyMeasurementMetricType.WEIGHT, BodyMeasurementMetricType.HEIGHT),
                    records = listOf(
                        RawBodyMeasurementRecord(
                            metricType = BodyMeasurementMetricType.WEIGHT,
                            valueCanonical = 75.0,
                            time = nowInstant.minusSeconds(3600),
                            hcRecordId = "w-1",
                            sourcePackage = "com.withings.app"
                        )
                    ),
                    failedMetrics = setOf(BodyMeasurementMetricType.BODY_FAT)
                )
            }
        )
        val bodyRepo = FakeBodyMeasurementRepository()
        val weightRepo = FakeWeightEntryRepository()
        val settings = FakeBodyMeasurementAppSettings()
        val useCase = BodyMeasurementSyncUseCase(
            gateway = gateway,
            bodyMeasurementRepository = bodyRepo,
            weightEntryRepository = weightRepo,
            appSettings = settings,
            appLabelLookup = { pkg -> if (pkg == "com.withings.app") "Withings" else null },
            clock = fixedClock
        )

        val result = useCase.sync()
        assertEquals(BodyMeasurementSyncError.PARTIAL_READ_FAILURE, result.errorType)
        assertEquals(1, result.importedCount)
        assertEquals(nowInstant.toEpochMilli(), settings.bodyMeasurementsLastSyncMs.value)
        assertEquals(BodyMeasurementMetricPermissionState.GRANTED, result.perTypePermissionState[BodyMeasurementMetricType.WEIGHT])
        assertEquals(BodyMeasurementMetricPermissionState.GRANTED, result.perTypePermissionState[BodyMeasurementMetricType.HEIGHT])
        assertEquals(BodyMeasurementMetricPermissionState.REVOKED_OR_FAILED, result.perTypePermissionState[BodyMeasurementMetricType.BODY_FAT])
        assertEquals(BodyMeasurementMetricPermissionState.DENIED, result.perTypePermissionState[BodyMeasurementMetricType.BONE_MASS])

        val pending = bodyRepo.getPendingSync().single()
        assertEquals("com.withings.app", pending.sourcePackage)
        assertEquals("Withings", pending.sourceLabel)
    }

    @Test
    fun `no single origin rule, sourceLabel fallback, impossible recomputation, and unusual flag work`() = runBlocking {
        val perms = FakeBodyMeasurementGateway().bodyMeasurementPermissionsMap()
        val gateway = FakeBodyMeasurementGateway(
            grantedPermissions = perms.values.toSet(),
            snapshotProvider = { _, _, _ ->
                RawBodyMeasurementSnapshot(
                    grantedMetrics = perms.keys,
                    records = listOf(
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.WEIGHT, 75.0, nowInstant.minusSeconds(7200), "w-origin-a", "com.withings.scale"),
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.WEIGHT, 75.6, nowInstant.minusSeconds(3600), "w-origin-b", "com.unknown.scale"),
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.BODY_FAT, 4.2, nowInstant.minusSeconds(1800), "bf-unusual", "com.withings.scale"),
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.WEIGHT, 12.0, nowInstant.minusSeconds(900), "w-impossible", "com.bad.scale")
                    )
                )
            }
        )
        val bodyRepo = FakeBodyMeasurementRepository()
        val weightRepo = FakeWeightEntryRepository()
        val settings = FakeBodyMeasurementAppSettings()
        val useCase = BodyMeasurementSyncUseCase(
            gateway = gateway,
            bodyMeasurementRepository = bodyRepo,
            weightEntryRepository = weightRepo,
            appSettings = settings,
            appLabelLookup = { pkg -> if (pkg == "com.withings.scale") "Withings Health Mate" else null },
            clock = fixedClock
        )

        val firstSync = useCase.sync()
        assertEquals(BodyMeasurementSyncError.NONE, firstSync.errorType)
        assertEquals(3, firstSync.importedCount)
        assertEquals(1, firstSync.skippedImpossibleCount)

        val pending = bodyRepo.getPendingSync()
        assertEquals(3, pending.size)
        // IMPOSSIBLE never stored
        assertTrue(bodyRepo.allRecords().none { it.hcRecordId == "w-impossible" })
        // All origins imported, labels resolved or fallback to package name
        val fromB = pending.first { it.hcRecordId == "w-origin-b" }
        assertEquals("com.unknown.scale", fromB.sourceLabel)
        val fromA = pending.first { it.hcRecordId == "w-origin-a" }
        assertEquals("Withings Health Mate", fromA.sourceLabel)
        // UNUSUAL stored PENDING with isUnusual = true
        val bf = pending.first { it.hcRecordId == "bf-unusual" }
        assertTrue(bf.isUnusual)

        // Second sync: already-stored PENDING rows are idempotently ignored; IMPOSSIBLE count is recomputed!
        val secondSync = useCase.sync()
        assertEquals(0, secondSync.importedCount)
        assertEquals(1, secondSync.skippedImpossibleCount)
        assertEquals(3, bodyRepo.countAllSync())
    }

    @Test
    fun `idempotency skips ADOPTED and DISMISSED records and suppresses cross-origin, manual, and weight-log duplicates`() = runBlocking {
        val perms = FakeBodyMeasurementGateway().bodyMeasurementPermissionsMap()
        val dayMs = nowInstant.minusSeconds(3600).toEpochMilli()
        val epochDay = nowInstant.atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
        val earlierDayInstant = nowInstant.minus(3, ChronoUnit.DAYS)
        val earlierEpochDay = earlierDayInstant.atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()

        val bodyRepo = FakeBodyMeasurementRepository(
            initialRecords = listOf(
                // Already adopted HC record
                BodyMeasurementRecord(
                    id = 1L,
                    metricType = BodyMeasurementMetricType.HEIGHT,
                    valueCanonical = 178.0,
                    measuredAtMs = dayMs,
                    epochDay = epochDay,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourcePackage = "com.fit.a",
                    sourceLabel = "Fit A",
                    hcRecordId = "h-adopted",
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = dayMs
                ),
                // Already dismissed HC record
                BodyMeasurementRecord(
                    id = 2L,
                    metricType = BodyMeasurementMetricType.BODY_FAT,
                    valueCanonical = 19.0,
                    measuredAtMs = dayMs,
                    epochDay = epochDay,
                    sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                    sourcePackage = "com.fit.a",
                    sourceLabel = "Fit A",
                    hcRecordId = "bf-dismissed",
                    importStatus = BodyMeasurementImportStatus.DISMISSED,
                    createdAt = dayMs
                ),
                // Manual lean body mass entry within +/-60s of an incoming HC reading
                BodyMeasurementRecord(
                    id = 3L,
                    metricType = BodyMeasurementMetricType.LEAN_BODY_MASS,
                    valueCanonical = 60.0,
                    measuredAtMs = dayMs,
                    epochDay = epochDay,
                    sourceType = BodyMeasurementSourceType.MANUAL,
                    importStatus = BodyMeasurementImportStatus.ADOPTED,
                    createdAt = dayMs
                )
            )
        )
        // weight_entries already has 74.2 kg on earlierEpochDay
        val weightRepo = FakeWeightEntryRepository(
            listOf(WeightEntryEntity(id = 10L, date = earlierEpochDay, weightKg = 74.2))
        )

        val gateway = FakeBodyMeasurementGateway(
            grantedPermissions = perms.values.toSet(),
            snapshotProvider = { _, _, _ ->
                RawBodyMeasurementSnapshot(
                    grantedMetrics = perms.keys,
                    records = listOf(
                        // Should be ignored (already ADOPTED)
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.HEIGHT, 178.0, Instant.ofEpochMilli(dayMs), "h-adopted", "com.fit.a"),
                        // Should be ignored (already DISMISSED)
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.BODY_FAT, 19.0, Instant.ofEpochMilli(dayMs), "bf-dismissed", "com.fit.a"),
                        // Should be suppressed (within +30s and same value as MANUAL row) -> stored DISMISSED
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.LEAN_BODY_MASS, 60.02, Instant.ofEpochMilli(dayMs + 30_000L), "lbm-dup-manual", "com.fit.b"),
                        // Two origins logging BONE_MASS 20s apart with same value -> newer becomes PENDING, older suppressed as DISMISSED
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.BONE_MASS, 3.2, Instant.ofEpochMilli(dayMs + 20_000L), "bone-a", "com.fit.a"),
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.BONE_MASS, 3.22, Instant.ofEpochMilli(dayMs), "bone-b", "com.fit.b"),
                        // Weight matching weight_entries 1-decimal on earlierEpochDay (74.24 -> 74.2) -> suppressed as DISMISSED
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.WEIGHT, 74.24, earlierDayInstant, "w-dup-log", "com.fit.a"),
                        // Weight differing from weight_entries on earlierEpochDay (74.6 != 74.2) -> stays PENDING (conflict handled on Adopt)
                        RawBodyMeasurementRecord(BodyMeasurementMetricType.WEIGHT, 74.6, earlierDayInstant.plusSeconds(3600), "w-diff-log", "com.fit.a")
                    )
                )
            }
        )
        val settings = FakeBodyMeasurementAppSettings()
        val useCase = BodyMeasurementSyncUseCase(gateway, bodyRepo, weightRepo, settings, clock = fixedClock)

        val result = useCase.sync()
        assertEquals(BodyMeasurementSyncError.NONE, result.errorType)
        // Imported PENDING: bone-a + w-diff-log = 2
        assertEquals(2, result.importedCount)
        // Suppressed DISMISSED: lbm-dup-manual + bone-b + w-dup-log = 3
        assertEquals(3, result.suppressedDuplicateCount)

        val pendingIds = bodyRepo.getPendingSync().mapNotNull { it.hcRecordId }.toSet()
        assertEquals(setOf("bone-a", "w-diff-log"), pendingIds)

        val dismissedIds = bodyRepo.allRecords()
            .filter { it.importStatus == BodyMeasurementImportStatus.DISMISSED }
            .mapNotNull { it.hcRecordId }
            .toSet()
        assertEquals(setOf("bf-dismissed", "lbm-dup-manual", "bone-b", "w-dup-log"), dismissedIds)

        // Second sync never re-evaluates DISMISSED rows
        val secondResult = useCase.sync()
        assertEquals(0, secondResult.importedCount)
        assertEquals(0, secondResult.suppressedDuplicateCount)
    }
}
