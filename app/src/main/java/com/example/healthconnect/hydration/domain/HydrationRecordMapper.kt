package com.example.healthconnect.hydration.domain

import com.example.hydration.data.WaterLogEntity
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

object HydrationSyncConstants {
    const val SYNC_WINDOW_DAYS = 30L
    const val CLIENT_RECORD_ID_PREFIX = "fit_water_"

    fun clientRecordIdFor(entryId: Long): String = "$CLIENT_RECORD_ID_PREFIX$entryId"

    fun scopeCutoffEpochDay(todayEpochDay: Long): Long = todayEpochDay - SYNC_WINDOW_DAYS
}

data class MappedHydrationRecord(
    val entryId: Long,
    val epochDay: Long,
    val clientRecordId: String,
    val amountMl: Int,
    val startTime: Instant,
    val endTime: Instant,
    val startZoneOffset: ZoneOffset,
    val endZoneOffset: ZoneOffset,
    val contentHash: String
)

/**
 * Pure Kotlin mapper turning a [WaterLogEntity] into a deterministic Health Connect hydration
 * payload and SHA-256 content hash.
 */
object HydrationRecordMapper {

    fun map(
        entry: WaterLogEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MappedHydrationRecord {
        val interval = resolveTimeInterval(entry = entry, zoneId = zoneId)
        val contentHash = computeContentHash(
            amountMl = entry.amountMl,
            startTime = interval.startTime,
            endTime = interval.endTime,
            startZoneOffset = interval.startZoneOffset,
            endZoneOffset = interval.endZoneOffset
        )
        return MappedHydrationRecord(
            entryId = entry.id,
            epochDay = entry.date,
            clientRecordId = HydrationSyncConstants.clientRecordIdFor(entry.id),
            amountMl = entry.amountMl,
            startTime = interval.startTime,
            endTime = interval.endTime,
            startZoneOffset = interval.startZoneOffset,
            endZoneOffset = interval.endZoneOffset,
            contentHash = contentHash
        )
    }

    /**
     * Uses `entry.loggedAt` when the local date of `loggedAt` in [zoneId] equals
     * `LocalDate.ofEpochDay(entry.date)`; otherwise uses `12:00` local time on `entry.date`.
     * `endTime` is always `startTime.plusSeconds(1L)`.
     */
    internal fun resolveTimeInterval(
        entry: WaterLogEntity,
        zoneId: ZoneId
    ): TimeInterval {
        val targetLocalDate = LocalDate.ofEpochDay(entry.date)
        val loggedInstant = if (entry.loggedAt > 0L) Instant.ofEpochMilli(entry.loggedAt) else null
        val loggedSameLocalDate = loggedInstant != null &&
            loggedInstant.atZone(zoneId).toLocalDate() == targetLocalDate

        val startTime = if (loggedSameLocalDate) {
            loggedInstant!!
        } else {
            targetLocalDate.atTime(LocalTime.NOON).atZone(zoneId).toInstant()
        }
        val endTime = startTime.plusSeconds(1L)
        val rules = zoneId.rules
        return TimeInterval(
            startTime = startTime,
            startZoneOffset = rules.getOffset(startTime),
            endTime = endTime,
            endZoneOffset = rules.getOffset(endTime)
        )
    }

    internal fun computeContentHash(
        amountMl: Int,
        startTime: Instant,
        endTime: Instant,
        startZoneOffset: ZoneOffset,
        endZoneOffset: ZoneOffset
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")

        fun updateLengthPrefixedString(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
            digest.update(bytes)
        }

        fun updateInt(value: Int) {
            digest.update(ByteBuffer.allocate(4).putInt(value).array())
        }

        fun updateLong(value: Long) {
            digest.update(ByteBuffer.allocate(8).putLong(value).array())
        }

        updateInt(amountMl)
        updateLong(startTime.toEpochMilli())
        updateLong(endTime.toEpochMilli())
        updateLengthPrefixedString(startZoneOffset.id)
        updateLengthPrefixedString(endZoneOffset.id)

        val hashBytes = digest.digest()
        val hex = StringBuilder(hashBytes.size * 2)
        for (b in hashBytes) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    internal data class TimeInterval(
        val startTime: Instant,
        val startZoneOffset: ZoneOffset,
        val endTime: Instant,
        val endZoneOffset: ZoneOffset
    )

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
}
