package com.example.bodymeasurements.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.bodymeasurements.domain.BodyMeasurementCanonicalUnit
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType

@Entity(
    tableName = "body_measurements",
    indices = [
        Index(value = ["metric_type", "epoch_day"]),
        Index(value = ["import_status", "measured_at_ms"]),
        Index(value = ["metric_type", "hc_record_id"], unique = true)
    ]
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "metric_type")
    val metricType: String,
    @ColumnInfo(name = "value_canonical")
    val valueCanonical: Double,
    @ColumnInfo(name = "unit_code")
    val unitCode: String,
    @ColumnInfo(name = "measured_at_ms")
    val measuredAtMs: Long,
    @ColumnInfo(name = "epoch_day")
    val epochDay: Long,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "source_package")
    val sourcePackage: String? = null,
    @ColumnInfo(name = "source_label")
    val sourceLabel: String? = null,
    @ColumnInfo(name = "hc_record_id")
    val hcRecordId: String? = null,
    @ColumnInfo(name = "import_status")
    val importStatus: String,
    @ColumnInfo(name = "is_unusual")
    val isUnusual: Boolean = false,
    @ColumnInfo(name = "note")
    val note: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
) {
    fun toDomainOrNull(): BodyMeasurementRecord? {
        val metric = BodyMeasurementMetricType.fromDbKey(metricType) ?: return null
        val source = BodyMeasurementSourceType.fromDbValue(sourceType) ?: return null
        val status = BodyMeasurementImportStatus.fromDbValue(importStatus) ?: return null
        val unit = BodyMeasurementCanonicalUnit.fromCode(unitCode) ?: metric.canonicalUnit
        return BodyMeasurementRecord(
            id = id,
            metricType = metric,
            valueCanonical = valueCanonical,
            unitCode = unit,
            measuredAtMs = measuredAtMs,
            epochDay = epochDay,
            sourceType = source,
            sourcePackage = sourcePackage,
            sourceLabel = sourceLabel,
            hcRecordId = hcRecordId,
            importStatus = status,
            isUnusual = isUnusual,
            note = note,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(record: BodyMeasurementRecord): BodyMeasurementEntity =
            BodyMeasurementEntity(
                id = record.id,
                metricType = record.metricType.dbKey,
                valueCanonical = record.valueCanonical,
                unitCode = record.unitCode.code,
                measuredAtMs = record.measuredAtMs,
                epochDay = record.epochDay,
                sourceType = record.sourceType.dbValue,
                sourcePackage = record.sourcePackage,
                sourceLabel = record.sourceLabel,
                hcRecordId = record.hcRecordId,
                importStatus = record.importStatus.dbValue,
                isUnusual = record.isUnusual,
                note = record.note,
                createdAt = record.createdAt
            )
    }
}
