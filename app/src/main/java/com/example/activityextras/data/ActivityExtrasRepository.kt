package com.example.activityextras.data

import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.ActivityExtrasDaySummary
import com.example.activityextras.domain.summarizeActivityExtrasDay
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthDayCacheSupport
import com.example.settings.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

sealed class ActivityExtrasDayResult {
    data object Disabled : ActivityExtrasDayResult()
    data class Unavailable(val reason: HealthConnectAvailability) : ActivityExtrasDayResult()
    data class Loaded(
        val summary: ActivityExtrasDaySummary,
        val grantedMetrics: Set<ActivityExtraMetric>,
        val missingMetrics: Set<ActivityExtraMetric>,
        val failedMetrics: Set<ActivityExtraMetric> = emptySet(),
        val readAt: Instant
    ) : ActivityExtrasDayResult()
    data object Error : ActivityExtrasDayResult()
}

interface ActivityExtrasRepository {
    suspend fun activityForDay(epochDay: Long, forceRefresh: Boolean = false): ActivityExtrasDayResult
}

object NoOpActivityExtrasRepository : ActivityExtrasRepository {
    override suspend fun activityForDay(
        epochDay: Long,
        forceRefresh: Boolean
    ): ActivityExtrasDayResult = ActivityExtrasDayResult.Disabled
}

class DefaultActivityExtrasRepository(
    private val appSettings: AppSettings,
    private val healthConnectGateway: HealthConnectGateway,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : ActivityExtrasRepository {

    private data class CacheEntry(
        val result: ActivityExtrasDayResult,
        val requestedMetrics: Set<ActivityExtraMetric>,
        val cachedAt: Instant,
        val complete: Boolean
    )

    private val cacheMutex = Mutex()
    private val cache = mutableMapOf<Long, CacheEntry>()

    override suspend fun activityForDay(
        epochDay: Long,
        forceRefresh: Boolean
    ): ActivityExtrasDayResult {
        val enabledMetrics = currentEnabledMetrics()
        if (enabledMetrics.isEmpty()) {
            return ActivityExtrasDayResult.Disabled
        }

        val availability = try {
            healthConnectGateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return ActivityExtrasDayResult.Error
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return ActivityExtrasDayResult.Unavailable(reason = availability)
        }

        val grantedPermissions = try {
            healthConnectGateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            emptySet()
        } catch (_: Exception) {
            return ActivityExtrasDayResult.Error
        }

        val permMap = healthConnectGateway.activityExtrasPermissionsMap()
        val grantedEnabledMetrics = enabledMetrics.filter { metric ->
            permMap[metric]?.let { it in grantedPermissions } == true
        }.toSet()

        val now = clock.instant()
        if (grantedEnabledMetrics.isEmpty()) {
            return ActivityExtrasDayResult.Loaded(
                summary = ActivityExtrasDaySummary(),
                grantedMetrics = emptySet(),
                missingMetrics = enabledMetrics,
                readAt = now
            )
        }

        val zone = zoneIdProvider()
        val dayWindow = HealthDayCacheSupport.computeDayWindow(
            epochDay = epochDay,
            now = now,
            zone = zone
        )
        val dayStart = dayWindow.dayStart
        val windowEnd = dayWindow.windowEnd
        if (!windowEnd.isAfter(dayStart)) {
            return ActivityExtrasDayResult.Loaded(
                summary = ActivityExtrasDaySummary(),
                grantedMetrics = grantedEnabledMetrics,
                missingMetrics = enabledMetrics - grantedEnabledMetrics,
                readAt = now
            )
        }

        if (!forceRefresh) {
            cacheMutex.withLock {
                val entry = cache[epochDay]
                if (entry != null &&
                    entry.requestedMetrics == grantedEnabledMetrics &&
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

        val requestedPermStrings = grantedEnabledMetrics.mapNotNull { permMap[it] }.toSet()
        val rawSnapshot = try {
            healthConnectGateway.readActivityExtras(
                dayStart = dayStart,
                windowEnd = windowEnd,
                grantedPermissions = requestedPermStrings
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            return ActivityExtrasDayResult.Loaded(
                summary = ActivityExtrasDaySummary(),
                grantedMetrics = emptySet(),
                missingMetrics = enabledMetrics,
                readAt = clock.instant()
            )
        } catch (_: Exception) {
            return ActivityExtrasDayResult.Error
        } ?: return ActivityExtrasDayResult.Error

        val effectiveGranted = (rawSnapshot.grantedMetrics intersect grantedEnabledMetrics) -
            rawSnapshot.failedMetrics -
            rawSnapshot.revokedMetrics
        val readAt = clock.instant()
        val missingMetrics = enabledMetrics - effectiveGranted - rawSnapshot.failedMetrics
        val summary = summarizeActivityExtrasDay(
            snapshot = rawSnapshot.copy(grantedMetrics = effectiveGranted),
            dayStart = dayStart,
            nextDayStart = dayWindow.nextDayStart,
            now = now
        )

        val computedResult = ActivityExtrasDayResult.Loaded(
            summary = summary,
            grantedMetrics = effectiveGranted,
            missingMetrics = missingMetrics,
            failedMetrics = rawSnapshot.failedMetrics intersect enabledMetrics,
            readAt = readAt
        )

        if (rawSnapshot.failedMetrics.isEmpty() && rawSnapshot.revokedMetrics.isEmpty()) {
            cacheMutex.withLock {
                cache[epochDay] = CacheEntry(
                    result = computedResult,
                    requestedMetrics = grantedEnabledMetrics,
                    cachedAt = readAt,
                    complete = dayWindow.isCompleteDay
                )
            }
        }

        return computedResult
    }

    private fun currentEnabledMetrics(): Set<ActivityExtraMetric> = buildSet {
        if (appSettings.activityDistanceEnabled.value) add(ActivityExtraMetric.DISTANCE)
        if (appSettings.activityExerciseEnabled.value) add(ActivityExtraMetric.EXERCISE)
        if (appSettings.activityTotalCaloriesEnabled.value) add(ActivityExtraMetric.TOTAL_CALORIES)
    }

    companion object {
        internal const val TODAY_TTL_MILLIS = HealthDayCacheSupport.TODAY_TTL_MILLIS
        internal const val PAST_DAY_TTL_MILLIS = HealthDayCacheSupport.PAST_DAY_TTL_MILLIS
    }
}
