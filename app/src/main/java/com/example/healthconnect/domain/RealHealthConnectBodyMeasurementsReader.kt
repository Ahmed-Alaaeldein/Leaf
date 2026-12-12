package com.example.healthconnect.domain

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.bodymeasurements.domain.BodyMeasurementHealthConnectConversions
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementSyncConstants
import com.example.bodymeasurements.domain.RawBodyMeasurementRecord
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import kotlinx.coroutines.CancellationException
import java.time.Instant

internal object RealHealthConnectBodyMeasurementsReader {

    suspend fun read(
        client: HealthConnectClient,
        startTime: Instant,
        endTime: Instant,
        grantedMetrics: Set<BodyMeasurementMetricType>
    ): RawBodyMeasurementSnapshot {
        if (!endTime.isAfter(startTime) || grantedMetrics.isEmpty()) {
            return RawBodyMeasurementSnapshot(grantedMetrics = grantedMetrics)
        }

        val filter = TimeRangeFilter.between(startTime, endTime)
        val collected = mutableListOf<RawBodyMeasurementRecord>()
        val failedMetrics = mutableSetOf<BodyMeasurementMetricType>()
        val revokedMetrics = mutableSetOf<BodyMeasurementMetricType>()
        val truncatedMetrics = mutableSetOf<BodyMeasurementMetricType>()

        suspend fun <T : Record> collectMetric(
            metric: BodyMeasurementMetricType,
            recordClass: kotlin.reflect.KClass<T>,
            mapper: (T) -> RawBodyMeasurementRecord
        ) {
            if (metric !in grantedMetrics) return
            val records = try {
                readPaginatedNewestFirst(
                    client = client,
                    recordClass = recordClass,
                    filter = filter,
                    metric = metric,
                    truncatedMetrics = truncatedMetrics
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                revokedMetrics.add(metric)
                null
            } catch (_: Exception) {
                failedMetrics.add(metric)
                null
            } ?: return
            records.forEach { collected.add(mapper(it)) }
        }

        collectMetric(BodyMeasurementMetricType.WEIGHT, WeightRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.WEIGHT,
                valueCanonical = BodyMeasurementHealthConnectConversions.weightToCanonicalKg(record.weight),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.HEIGHT, HeightRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.HEIGHT,
                valueCanonical = BodyMeasurementHealthConnectConversions.heightToCanonicalCm(record.height),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.BODY_FAT, BodyFatRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.BODY_FAT,
                valueCanonical = BodyMeasurementHealthConnectConversions.bodyFatToCanonicalPercent(record.percentage),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.LEAN_BODY_MASS, LeanBodyMassRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.LEAN_BODY_MASS,
                valueCanonical = BodyMeasurementHealthConnectConversions.leanBodyMassToCanonicalKg(record.mass),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.BONE_MASS, BoneMassRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.BONE_MASS,
                valueCanonical = BodyMeasurementHealthConnectConversions.boneMassToCanonicalKg(record.mass),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.BODY_WATER_MASS, BodyWaterMassRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.BODY_WATER_MASS,
                valueCanonical = BodyMeasurementHealthConnectConversions.bodyWaterMassToCanonicalKg(record.mass),
                time = record.time,
                record = record
            )
        }
        collectMetric(BodyMeasurementMetricType.BASAL_METABOLIC_RATE, BasalMetabolicRateRecord::class) { record ->
            rawRecord(
                metric = BodyMeasurementMetricType.BASAL_METABOLIC_RATE,
                valueCanonical = BodyMeasurementHealthConnectConversions.bmrToCanonicalKcalPerDay(record.basalMetabolicRate),
                time = record.time,
                record = record
            )
        }

        return RawBodyMeasurementSnapshot(
            grantedMetrics = grantedMetrics - failedMetrics - revokedMetrics,
            records = collected,
            failedMetrics = failedMetrics.toSet(),
            revokedMetrics = revokedMetrics.toSet(),
            truncatedMetrics = truncatedMetrics.toSet()
        )
    }

    private suspend fun <T : Record> readPaginatedNewestFirst(
        client: HealthConnectClient,
        recordClass: kotlin.reflect.KClass<T>,
        filter: TimeRangeFilter,
        metric: BodyMeasurementMetricType,
        truncatedMetrics: MutableSet<BodyMeasurementMetricType>
    ): List<T> {
        val collected = mutableListOf<T>()
        var token: String? = null
        val cap = BodyMeasurementSyncConstants.MAX_RECORDS_PER_TYPE
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordClass,
                    timeRangeFilter = filter,
                    ascendingOrder = false,
                    pageSize = cap,
                    pageToken = token
                )
            )
            collected.addAll(response.records)
            token = response.pageToken
            if (collected.size >= cap) {
                if (token != null || collected.size > cap) {
                    truncatedMetrics.add(metric)
                }
                break
            }
        } while (token != null)
        return collected.take(cap)
    }

    private fun rawRecord(
        metric: BodyMeasurementMetricType,
        valueCanonical: Double,
        time: Instant,
        record: Record
    ): RawBodyMeasurementRecord {
        val origin = record.metadata.dataOrigin.packageName
        val recordId = record.metadata.id.ifBlank {
            "${metric.dbKey}:${origin}:${time.toEpochMilli()}"
        }
        return RawBodyMeasurementRecord(
            metricType = metric,
            valueCanonical = valueCanonical,
            time = time,
            hcRecordId = recordId,
            sourcePackage = origin
        )
    }
}
