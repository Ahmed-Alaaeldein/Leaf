package com.example.export.domain

import com.example.bodymeasurements.data.BodyMeasurementRepository
import com.example.bodymeasurements.domain.BodyMeasurementFormatting
import com.example.bodymeasurements.domain.BodyMeasurementImportStatus
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.BodyMeasurementRecord
import com.example.bodymeasurements.domain.BodyMeasurementSourceType
import com.example.bodymeasurements.domain.MeasurementDisplayUnitConfig
import com.example.settings.data.AppSettings
import com.example.settings.data.CircumferenceUnit
import com.example.settings.domain.HeightUnit
import com.example.settings.domain.WeightUnit
import com.example.util.PinnedLocaleFormatters
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlin.math.max

internal object BodyMeasurementsCsvExporter {

    private const val PROGRESS_BATCH_SIZE = 25
    private val TIME_FORMATTER = PinnedLocaleFormatters.dateOfPattern(
        "HH:mm",
        PinnedLocaleFormatters.NUMBER_LOCALE
    )

    data class Bounds(
        val earliestDate: LocalDate?,
        val latestDate: LocalDate?
    )

    suspend fun loadNonDismissed(
        repository: BodyMeasurementRepository?
    ): List<BodyMeasurementRecord> {
        if (repository == null) return emptyList()
        val adopted = repository.observeAllAdopted().first()
        val pending = repository.getPendingSync()
        val byId = LinkedHashMap<Long, BodyMeasurementRecord>(adopted.size + pending.size)
        for (record in adopted) {
            if (record.importStatus != BodyMeasurementImportStatus.DISMISSED) {
                byId[record.id] = record
            }
        }
        for (record in pending) {
            if (record.importStatus != BodyMeasurementImportStatus.DISMISSED) {
                byId[record.id] = record
            }
        }
        return byId.values.toList()
    }

    fun computeBounds(records: List<BodyMeasurementRecord>): Bounds {
        if (records.isEmpty()) return Bounds(earliestDate = null, latestDate = null)
        var minDay = Long.MAX_VALUE
        var maxDay = Long.MIN_VALUE
        for (record in records) {
            if (record.epochDay < minDay) minDay = record.epochDay
            if (record.epochDay > maxDay) maxDay = record.epochDay
        }
        return Bounds(
            earliestDate = LocalDate.ofEpochDay(minDay),
            latestDate = LocalDate.ofEpochDay(maxDay)
        )
    }

    fun countInRange(
        records: List<BodyMeasurementRecord>,
        startEpochDay: Long,
        endEpochDay: Long
    ): Int {
        if (startEpochDay > endEpochDay) return 0
        return records.count { it.epochDay in startEpochDay..endEpochDay }
    }

    suspend fun export(
        request: PendingExportRequest,
        repository: BodyMeasurementRepository?,
        appSettings: AppSettings,
        clock: Clock,
        csvWriter: CsvWriter,
        onProgress: (ExportProgress) -> Unit
    ): ExportExecutionResult {
        val startEpoch = request.resolvedRange.startEpochDay
        val endEpoch = request.resolvedRange.endEpochDay

        val rows = loadNonDismissed(repository)
            .asSequence()
            .filter { it.epochDay in startEpoch..endEpoch }
            .sortedWith(
                compareBy<BodyMeasurementRecord> { it.epochDay }
                    .thenBy { it.measuredAtMs }
                    .thenBy { it.id }
            )
            .toList()

        val estimatedTotal = rows.size
        onProgress(ExportProgress(request.datasetType, request.suggestedFileName, 0, estimatedTotal))

        csvWriter.writeHeader(ExportCsvConstants.BODY_MEASUREMENTS_HEADER)

        val profile = appSettings.profileSettings.value
        val unitConfig = MeasurementDisplayUnitConfig(
            weightUnit = profile.weightUnit,
            heightUnit = profile.heightUnit,
            circumferenceUnit = appSettings.circumferenceUnit.value
        )

        var exportedRows = 0
        for (record in rows) {
            currentCoroutineContext().ensureActive()
            csvWriter.writeRow(formatRow(record, unitConfig, clock))
            exportedRows++
            if (exportedRows % PROGRESS_BATCH_SIZE == 0 || exportedRows == estimatedTotal) {
                onProgress(
                    ExportProgress(
                        datasetType = request.datasetType,
                        fileName = request.suggestedFileName,
                        processedRows = exportedRows,
                        totalEstimatedRows = max(estimatedTotal, exportedRows)
                    )
                )
            }
        }

        onProgress(
            ExportProgress(
                datasetType = request.datasetType,
                fileName = request.suggestedFileName,
                processedRows = exportedRows,
                totalEstimatedRows = max(estimatedTotal, exportedRows)
            )
        )
        return ExportExecutionResult(exportedRows = exportedRows)
    }

    internal fun formatRow(
        record: BodyMeasurementRecord,
        unitConfig: MeasurementDisplayUnitConfig,
        clock: Clock
    ): List<String> {
        val dateStr = LocalDate.ofEpochDay(record.epochDay).toString()
        val timeStr = if (record.measuredAtMs <= 0L) {
            ""
        } else {
            Instant.ofEpochMilli(record.measuredAtMs)
                .atZone(clock.zone)
                .toLocalTime()
                .format(TIME_FORMATTER)
        }
        val displayValue = BodyMeasurementFormatting.toDisplayNumber(
            metricType = record.metricType,
            canonicalValue = record.valueCanonical,
            unitConfig = unitConfig
        )
        val unitStr = csvUnitLabel(record.metricType, unitConfig)
        val sourceStr = resolveSourceCell(record)

        return listOf(
            dateStr,
            timeStr,
            record.metricType.dbKey,
            CsvWriter.formatDouble(displayValue),
            unitStr,
            sourceStr,
            record.importStatus.dbValue,
            record.isUnusual.toString()
        )
    }

    internal fun csvUnitLabel(
        metricType: BodyMeasurementMetricType,
        unitConfig: MeasurementDisplayUnitConfig
    ): String = when {
        metricType.isMassMetric ->
            if (unitConfig.weightUnit == WeightUnit.LB) "lb" else "kg"
        metricType == BodyMeasurementMetricType.HEIGHT ->
            if (unitConfig.heightUnit == HeightUnit.FT_IN) "in" else "cm"
        metricType.isCircumferenceMetric ->
            if (unitConfig.circumferenceUnit == CircumferenceUnit.IN) "in" else "cm"
        else -> metricType.canonicalUnit.code
    }

    internal fun resolveSourceCell(record: BodyMeasurementRecord): String {
        val label = record.sourceLabel?.trim()?.takeIf { it.isNotEmpty() }
        if (label != null) return label
        return when (record.sourceType) {
            BodyMeasurementSourceType.MANUAL -> "manual"
            BodyMeasurementSourceType.HEALTH_CONNECT ->
                record.sourcePackage?.trim()?.takeIf { it.isNotEmpty() } ?: "Health Connect"
        }
    }
}
