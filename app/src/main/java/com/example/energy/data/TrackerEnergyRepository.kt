package com.example.energy.data

import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.settings.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed class TrackerEnergyResult {
    data object Disabled : TrackerEnergyResult()
    data object Unavailable : TrackerEnergyResult()
    data object NoPermission : TrackerEnergyResult()
    data class NoData(val readAt: Instant) : TrackerEnergyResult()
    data class Value(val kcal: Double, val readAt: Instant) : TrackerEnergyResult()
    data object Error : TrackerEnergyResult()
}

interface TrackerEnergyRepository {
    suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean = false): TrackerEnergyResult
}

object NoOpTrackerEnergyRepository : TrackerEnergyRepository {
    override suspend fun activeKcalForDay(epochDay: Long, forceRefresh: Boolean): TrackerEnergyResult =
        TrackerEnergyResult.Disabled
}

class DefaultTrackerEnergyRepository(
    private val appSettings: AppSettings,
    private val healthConnectGateway: HealthConnectGateway,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : TrackerEnergyRepository {

    private data class CacheEntry(
        val result: TrackerEnergyResult,
        val cachedAt: Instant,
        val complete: Boolean
    )

    private val cacheMutex = Mutex()
    private val cache = mutableMapOf<Long, CacheEntry>()

    override suspend fun activeKcalForDay(
        epochDay: Long,
        forceRefresh: Boolean
    ): TrackerEnergyResult {
        if (!appSettings.trackerEnergyEnabled.value) {
            return TrackerEnergyResult.Disabled
        }
        val availability = try {
            healthConnectGateway.getAvailability()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return TrackerEnergyResult.Error
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return TrackerEnergyResult.Unavailable
        }
        val grantedPermissions = try {
            healthConnectGateway.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return TrackerEnergyResult.Error
        }
        if (healthConnectGateway.activeCaloriesPermission() !in grantedPermissions) {
            return TrackerEnergyResult.NoPermission
        }

        val zone = zoneIdProvider()
        val now = clock.instant()
        val targetDate = LocalDate.ofEpochDay(epochDay)
        val dayStart = targetDate.atStartOfDay(zone).toInstant()
        val nextDayStart = targetDate.plusDays(1).atStartOfDay(zone).toInstant()
        val windowEnd = if (now.isBefore(nextDayStart)) now else nextDayStart
        if (!windowEnd.isAfter(dayStart)) {
            return TrackerEnergyResult.NoData(readAt = now)
        }

        val isCompleteDay = windowEnd == nextDayStart
        val todayEpochDay = LocalDate.ofInstant(now, zone).toEpochDay()
        if (!forceRefresh) {
            cacheMutex.withLock {
                val entry = cache[epochDay]
                if (entry != null) {
                    val effectiveTtlMillis = if (entry.complete && epochDay < todayEpochDay) {
                        PAST_DAY_TTL_MILLIS
                    } else {
                        TODAY_TTL_MILLIS
                    }
                    if (Duration.between(entry.cachedAt, now).toMillis() < effectiveTtlMillis) {
                        return entry.result
                    }
                }
            }
        }

        val rawKcal = try {
            healthConnectGateway.readActiveCaloriesKcal(dayStart, windowEnd)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return TrackerEnergyResult.Error
        }

        val readAt = clock.instant()
        val computedResult: TrackerEnergyResult = when {
            rawKcal == null -> TrackerEnergyResult.NoData(readAt = readAt)
            !rawKcal.isFinite() || rawKcal >= MAX_PLAUSIBLE_KCAL -> return TrackerEnergyResult.Error
            else -> TrackerEnergyResult.Value(kcal = rawKcal.coerceAtLeast(0.0), readAt = readAt)
        }

        cacheMutex.withLock {
            cache[epochDay] = CacheEntry(
                result = computedResult,
                cachedAt = readAt,
                complete = isCompleteDay
            )
        }
        return computedResult
    }

    companion object {
        internal const val TODAY_TTL_MILLIS = 60_000L
        internal const val PAST_DAY_TTL_MILLIS = 10 * 60_000L
        internal const val MAX_PLAUSIBLE_KCAL = 20_000.0
    }
}
