package com.example.bodymeasurements.domain

import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.settings.data.AppSettings
import com.example.weight.data.WeightEntryEntity
import com.example.weight.data.WeightEntryRepository
import java.time.Clock
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class BodyMeasurementSyncUseCase(
    private val gateway: HealthConnectGateway,
    private val bodyMeasurementRepository: BodyMeasurementRepository,
    private val weightEntryRepository: WeightEntryRepository,
    private val appSettings: AppSettings,
    private val appLabelLookup: (String) -> String? = { it },
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { clock.zone }
) {
    suspend fun sync(): BodyMeasurementSyncResult {
        val hcMetrics = BodyMeasurementMetricType.HEALTH_CONNECT_METRICS
        if (!appSettings.bodyMeasurementsHcEnabled.value) {
            return BodyMeasurementSyncResult(
                perTypePermissionState = hcMetrics.associateWith { BodyMeasurementMetricPermissionState.DENIED },
                errorType = BodyMeasurementSyncError.DISABLED
            )
        }

        when (gateway.getAvailability()) {
            HealthConnectAvailability.UNAVAILABLE -> {
                return BodyMeasurementSyncResult(
                    perTypePermissionState = hcMetrics.associateWith { BodyMeasurementMetricPermissionState.DENIED },
                    errorType = BodyMeasurementSyncError.HEALTH_CONNECT_UNAVAILABLE
                )
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                return BodyMeasurementSyncResult(
                    perTypePermissionState = hcMetrics.associateWith { BodyMeasurementMetricPermissionState.DENIED },
                    errorType = BodyMeasurementSyncError.HEALTH_CONNECT_UPDATE_REQUIRED
                )
            }
            HealthConnectAvailability.AVAILABLE -> Unit
        }

        val grantedPermissions = gateway.getGrantedPermissions()
        val permMap = gateway.bodyMeasurementPermissionsMap()
        val requestedMetrics = permMap
            .filterValues { it in grantedPermissions }
            .keys
            .filter { it in hcMetrics }
            .toSet()

        if (requestedMetrics.isEmpty()) {
            return BodyMeasurementSyncResult(
                perTypePermissionState = hcMetrics.associateWith { BodyMeasurementMetricPermissionState.DENIED },
                errorType = BodyMeasurementSyncError.NO_PERMISSIONS_GRANTED
            )
        }

        val nowInstant = clock.instant()
        val windowStart = nowInstant.minus(BodyMeasurementSyncConstants.SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
        val snapshot = gateway.readBodyMeasurements(
            startTime = windowStart,
            endTime = nowInstant,
            grantedPermissions = grantedPermissions
        )

        val failedOrRevoked = snapshot.failedMetrics + snapshot.revokedMetrics
        val perTypeState = hcMetrics.associateWith { metric ->
            when {
                metric !in requestedMetrics -> BodyMeasurementMetricPermissionState.DENIED
                metric in failedOrRevoked -> BodyMeasurementMetricPermissionState.REVOKED_OR_FAILED
                else -> BodyMeasurementMetricPermissionState.GRANTED
            }
        }

        if (requestedMetrics.all { it in failedOrRevoked }) {
            return BodyMeasurementSyncResult(
                perTypePermissionState = perTypeState,
                errorType = BodyMeasurementSyncError.READ_FAILED
            )
        }

        val zoneId = zoneIdProvider()
        val nowMs = nowInstant.toEpochMilli()

        val existingIdsByMetric: Map<BodyMeasurementMetricType, MutableSet<String>> =
            requestedMetrics.associateWith { metric ->
                bodyMeasurementRepository.getExistingHcRecordIds(metric).toMutableSet()
            }

        val existingWeightByDay: Map<Long, WeightEntryEntity> =
            if (BodyMeasurementMetricType.WEIGHT in requestedMetrics) {
                weightEntryRepository.getAllAscSync().associateBy { it.date }
            } else {
                emptyMap()
            }

        val inRunPendingByMetric = mutableMapOf<BodyMeasurementMetricType, MutableList<BodyMeasurementRecord>>()
        val toInsert = mutableListOf<BodyMeasurementRecord>()
        var skippedImpossibleCount = 0

        val sortedRaw = snapshot.records
            .filter { it.metricType in requestedMetrics && it.metricType !in failedOrRevoked }
            .sortedWith(
                compareByDescending<RawBodyMeasurementRecord> { it.time }
                    .thenBy { it.hcRecordId }
            )

        for (raw in sortedRaw) {
            val metric = raw.metricType
            val knownIds = existingIdsByMetric.getValue(metric)
            if (raw.hcRecordId.isBlank() || raw.hcRecordId in knownIds) {
                continue
            }

            val tier = BodyMeasurementValidator.classifyCanonical(metric, raw.valueCanonical)
            if (tier == PlausibilityTier.IMPOSSIBLE) {
                skippedImpossibleCount++
                continue
            }

            // Record id as seen only for valid (stored PENDING or DISMISSED) items;
            // IMPOSSIBLE records remain unstored so skipped count is recomputed on future syncs.
            knownIds.add(raw.hcRecordId)

            val measuredAtMs = raw.time.toEpochMilli()
            val epochDay = raw.time.atZone(zoneId).toLocalDate().toEpochDay()
            val sourcePkg = raw.sourcePackage.takeIf { it.isNotBlank() }
            val sourceLabel = sourcePkg?.let { pkg ->
                appLabelLookup(pkg)?.trim()?.takeIf { it.isNotEmpty() } ?: pkg
            }

            val nearbyDb = bodyMeasurementRepository.getNearbyNonDismissedSync(
                metricType = metric,
                minTimeMs = measuredAtMs - BodyMeasurementSyncConstants.DUPLICATE_TIME_WINDOW_MS,
                maxTimeMs = measuredAtMs + BodyMeasurementSyncConstants.DUPLICATE_TIME_WINDOW_MS
            )
            val nearbyInRun = inRunPendingByMetric[metric].orEmpty()
            val suppressedByExisting = (nearbyDb + nearbyInRun).any { candidate ->
                val differentOriginOrManual = candidate.sourceType == BodyMeasurementSourceType.MANUAL ||
                    candidate.sourcePackage != sourcePkg
                differentOriginOrManual &&
                    BodyMeasurementDuplicateMatcher.isWithinTimeWindow(candidate.measuredAtMs, measuredAtMs) &&
                    BodyMeasurementDuplicateMatcher.hasSameCanonicalValue(
                        metric,
                        candidate.valueCanonical,
                        raw.valueCanonical
                    )
            }
            val suppressedByWeightLog = metric == BodyMeasurementMetricType.WEIGHT &&
                existingWeightByDay[epochDay]?.let { existingWeight ->
                    BodyMeasurementDuplicateMatcher.isSameWeightOneDecimal(
                        existingWeight.weightKg,
                        raw.valueCanonical
                    )
                } == true

            val isSuppressed = suppressedByExisting || suppressedByWeightLog
            val record = BodyMeasurementRecord(
                metricType = metric,
                valueCanonical = raw.valueCanonical,
                unitCode = metric.canonicalUnit,
                measuredAtMs = measuredAtMs,
                epochDay = epochDay,
                sourceType = BodyMeasurementSourceType.HEALTH_CONNECT,
                sourcePackage = sourcePkg,
                sourceLabel = sourceLabel,
                hcRecordId = raw.hcRecordId,
                importStatus = if (isSuppressed) {
                    BodyMeasurementImportStatus.DISMISSED
                } else {
                    BodyMeasurementImportStatus.PENDING
                },
                isUnusual = tier == PlausibilityTier.UNUSUAL,
                note = null,
                createdAt = nowMs
            )

            if (!isSuppressed) {
                inRunPendingByMetric.getOrPut(metric) { mutableListOf() }.add(record)
            }
            toInsert.add(record)
        }

        var importedCount = 0
        var suppressedDuplicateCount = 0
        if (toInsert.isNotEmpty()) {
            val rowIds = bodyMeasurementRepository.insertPendingImportsIgnore(toInsert)
            toInsert.forEachIndexed { index, record ->
                val rowId = rowIds.getOrElse(index) { -1L }
                if (rowId > 0L) {
                    if (record.importStatus == BodyMeasurementImportStatus.PENDING) {
                        importedCount++
                    } else if (record.importStatus == BodyMeasurementImportStatus.DISMISSED) {
                        suppressedDuplicateCount++
                    }
                }
            }
        }

        appSettings.setBodyMeasurementsLastSyncMs(nowMs)
        val errorType = if (failedOrRevoked.any { it in requestedMetrics }) {
            BodyMeasurementSyncError.PARTIAL_READ_FAILURE
        } else {
            BodyMeasurementSyncError.NONE
        }

        return BodyMeasurementSyncResult(
            importedCount = importedCount,
            skippedImpossibleCount = skippedImpossibleCount,
            suppressedDuplicateCount = suppressedDuplicateCount,
            perTypePermissionState = perTypeState,
            errorType = errorType,
            syncedAtMs = nowMs
        )
    }
}
