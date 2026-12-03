package com.example.vitals.data

import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthDayCacheSupport
import com.example.settings.data.AppSettings
import com.example.vitals.domain.VitalsDaySummary
import com.example.vitals.domain.VitalsMetricType
import com.example.vitals.domain.summarizeVitalsDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

sealed class VitalsDayResult {
    data object Disabled : VitalsDayResult()
    data class Unavailable(val reason: HealthConnectAvailability) : VitalsDayResult()
    data object NoPermission : VitalsDayResult()
    data class NoData(
        val grantedMetrics: Set<VitalsMetricType>,
        val missingMetrics: Set<VitalsMetricType>,
        val failedMetrics: Set<VitalsMetricType> = emptySet(),
        val readAt: Instant
    ) : VitalsDayResult()
    data class Loaded(
        val summary: VitalsDaySummary,
        val grantedMetrics: Set<VitalsMetricType>,
        val missingMetrics: Set<VitalsMetricType>,
        val failedMetrics: Set<VitalsMetricType> = emptySet(),
        val readAt: Instant
    ) : VitalsDayResult()
    data object Error : VitalsDayResult()
}

interface VitalsRepository {
    suspend fun vitalsForDay(epochDay: Long, forceRefresh: Boolean = false): VitalsDayResult
}

object NoOpVitalsRepository : VitalsRepository {
    override suspend fun vitalsForDay(epochDay: Long, forceRefresh: Boolean): VitalsDayResult =
        VitalsDayResult.Disabled
}

class DefaultVitalsRepository(
    private val appSettings: AppSettings,
    private val healthConnectGateway: HealthConnectGateway,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : VitalsRepository {

    private data class CacheEntry(
        val result: VitalsDayResult,
        val requestedMetrics: Set<VitalsMetricType>,
        val cachedAt: Instant,
        val complete: Boolean
    )

    private val cacheMutex = Mutex()
    private val cache = mutableMapOf<Long, CacheEntry>()

    override suspend fun vitalsForDay(
        epochDay: Long,
        forceRefresh: Boolean
    ): VitalsDayResult {
        if (!appSettings.vitalsDataEnabled.value) {
            return VitalsDayResult.Disabled
        }

        val availability = try {
            healthConnectGateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return VitalsDayResult.Error
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return VitalsDayResult.Unavailable(reason = availability)
        }

        val grantedPermissions = try {
            healthConnectGateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            return VitalsDayResult.NoPermission
        } catch (_: Exception) {
            return VitalsDayResult.Error
        }

        val permMap = healthConnectGateway.vitalsPermissionsMap()
        val grantedMetrics = permMap
            .filterValues { it in grantedPermissions }
            .keys
        if (grantedMetrics.isEmpty()) {
            return VitalsDayResult.NoPermission
        }

        val zone = zoneIdProvider()
        val now = clock.instant()
        val dayWindow = HealthDayCacheSupport.computeDayWindow(
            epochDay = epochDay,
            now = now,
            zone = zone
        )
        val dayStart = dayWindow.dayStart
        val windowEnd = dayWindow.windowEnd
        if (!windowEnd.isAfter(dayStart)) {
            return VitalsDayResult.NoData(
                grantedMetrics = grantedMetrics,
                missingMetrics = VitalsMetricType.entries.toSet() - grantedMetrics,
                readAt = now
            )
        }

        if (!forceRefresh) {
            cacheMutex.withLock {
                val entry = cache[epochDay]
                if (entry != null &&
                    entry.requestedMetrics == grantedMetrics &&
                    HealthDayCacheSupport.isCacheEntryFresh(
                        cachedAt = entry.cachedAt,
                        complete = entry.complete,
                        epochDay = epochDay,
                        now = now,
                        todayEpochDay = dayWindow.todayEpochDay,
                        todayTtlMillis = TODAY_TTL_MILLIS,
                        pastDayTtlMillis = PAST_DAY_TTL_MILLIS
                    )
                ) {
                    return entry.result
                }
            }
        }

        val sleepSearchStart = dayStart.minusSeconds(SLEEP_LOOKBACK_SECONDS)
        val rawSnapshot = try {
            healthConnectGateway.readSleepAndVitals(
                dayStart = dayStart,
                windowEnd = windowEnd,
                sleepSearchStart = sleepSearchStart,
                grantedPermissions = grantedPermissions
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            return VitalsDayResult.NoPermission
        } catch (_: Exception) {
            return VitalsDayResult.Error
        } ?: return VitalsDayResult.Error

        val effectiveGranted = rawSnapshot.grantedMetrics - rawSnapshot.failedMetrics
        if (effectiveGranted.isEmpty() && rawSnapshot.failedMetrics.isNotEmpty()) {
            return VitalsDayResult.Error
        }

        val readAt = clock.instant()
        val missingMetrics = VitalsMetricType.entries.toSet() - effectiveGranted
        val summary = summarizeVitalsDay(
            snapshot = rawSnapshot.copy(grantedMetrics = effectiveGranted),
            dayStart = dayStart,
            nextDayStart = dayWindow.nextDayStart,
            now = now
        )

        val computedResult: VitalsDayResult = if (summary.hasAnyData()) {
            VitalsDayResult.Loaded(
                summary = summary,
                grantedMetrics = effectiveGranted,
                missingMetrics = missingMetrics,
                failedMetrics = rawSnapshot.failedMetrics,
                readAt = readAt
            )
        } else {
            VitalsDayResult.NoData(
                grantedMetrics = effectiveGranted,
                missingMetrics = missingMetrics,
                failedMetrics = rawSnapshot.failedMetrics,
                readAt = readAt
            )
        }

        if (rawSnapshot.failedMetrics.isEmpty()) {
            cacheMutex.withLock {
                cache[epochDay] = CacheEntry(
                    result = computedResult,
                    requestedMetrics = grantedMetrics,
                    cachedAt = readAt,
                    complete = dayWindow.isCompleteDay
                )
            }
        }

        return computedResult
    }

    companion object {
        internal const val TODAY_TTL_MILLIS = HealthDayCacheSupport.TODAY_TTL_MILLIS
        internal const val PAST_DAY_TTL_MILLIS = HealthDayCacheSupport.PAST_DAY_TTL_MILLIS
        internal const val SLEEP_LOOKBACK_SECONDS = 12L * 3600L
    }
}
