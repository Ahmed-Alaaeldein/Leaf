package com.example.healthconnect.hydration.domain

import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Volume

/**
 * Thin Health Connect adapter translating a pure [MappedHydrationRecord] into an Android
 * Health Connect [HydrationRecord] using epoch-millisecond `clientRecordVersion`.
 */
object HydrationRecordHealthConnectAdapter {

    fun toHealthConnectRecord(
        mapped: MappedHydrationRecord,
        clientRecordVersionMs: Long
    ): HydrationRecord {
        require(clientRecordVersionMs > 0L) {
            "clientRecordVersionMs must be a positive epoch millisecond timestamp"
        }
        require(mapped.amountMl > 0) {
            "mapped.amountMl must be positive, got ${mapped.amountMl}"
        }

        return HydrationRecord(
            startTime = mapped.startTime,
            startZoneOffset = mapped.startZoneOffset,
            endTime = mapped.endTime,
            endZoneOffset = mapped.endZoneOffset,
            volume = Volume.milliliters(mapped.amountMl.toDouble()),
            metadata = Metadata.manualEntry(
                clientRecordId = mapped.clientRecordId,
                clientRecordVersion = clientRecordVersionMs
            )
        )
    }
}
